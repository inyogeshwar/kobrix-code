package com.kobrix.code.core.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.kobrix.code.core.model.AccentPreset
import com.kobrix.code.core.model.AiModelSpec
import com.kobrix.code.core.model.AiProviderSpec
import com.kobrix.code.core.model.BrowserBookmark
import com.kobrix.code.core.model.BrowserDownloadItem
import com.kobrix.code.core.model.BrowserExtensionItem
import com.kobrix.code.core.model.BrowserHistoryEntry
import com.kobrix.code.core.model.BrowserLoginCredential
import com.kobrix.code.core.model.ChatMessageUi
import com.kobrix.code.core.model.ChatSessionSummary
import com.kobrix.code.core.model.ConfiguredProviderEntry
import com.kobrix.code.core.model.McpServerConfig
import com.kobrix.code.core.model.McpToolInfo
import com.kobrix.code.core.model.ReasoningEffort
import com.kobrix.code.engine.workspace.KobrixBridgeProfile
import com.kobrix.code.engine.ssh.SshProfile
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class ProviderCatalogRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val sessionsDir = File(context.filesDir, "sessions").apply { mkdirs() }

    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "kobrix_secure_vault",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            context.getSharedPreferences("kobrix_vault_fallback", Context.MODE_PRIVATE)
        }
    }

    @Volatile
    private var cachedBuiltInProviders: List<AiProviderSpec>? = null

    @Volatile
    private var cachedConfiguredProviders: List<ConfiguredProviderEntry>? = null

    private val apiKeyCache = ConcurrentHashMap<String, String>()
    private val baseUrlCache = ConcurrentHashMap<String, String>()

    fun loadProviders(): List<AiProviderSpec> {
        val builtIn = cachedBuiltInProviders ?: run {
            val raw = context.assets.open("providers.json").bufferedReader().use { it.readText() }
            val root = json.parseToJsonElement(raw).jsonArray
            root.map { el ->
                val obj = el.jsonObject
                val models = obj["models"]?.jsonArray?.mapNotNull { mEl ->
                    val tuple = mEl.jsonArray
                    if (tuple.size < 9) return@mapNotNull null
                    AiModelSpec(
                        id = tuple[0].jsonPrimitive.content,
                        displayName = tuple[1].jsonPrimitive.content,
                        contextWindow = tuple[2].jsonPrimitive.intOrNull ?: 32768,
                        supportsReasoning = (tuple[3].jsonPrimitive.intOrNull ?: 0) == 1,
                        inputPricePer1M = tuple[4].jsonPrimitive.doubleOrNull ?: 0.0,
                        outputPricePer1M = tuple[5].jsonPrimitive.doubleOrNull ?: 0.0,
                        cacheReadPricePer1M = tuple[6].jsonPrimitive.doubleOrNull ?: 0.0,
                        cacheWritePricePer1M = tuple[7].jsonPrimitive.doubleOrNull ?: 0.0,
                        maxOutputTokens = tuple[8].jsonPrimitive.intOrNull ?: 8192
                    )
                } ?: emptyList()

                AiProviderSpec(
                    id = obj["id"]!!.jsonPrimitive.content,
                    name = obj["name"]!!.jsonPrimitive.content,
                    kind = obj["kind"]!!.jsonPrimitive.content,
                    api = obj["api"]!!.jsonPrimitive.content,
                    env = obj["env"]?.jsonPrimitive?.content ?: "",
                    models = models
                )
            }.also { cachedBuiltInProviders = it }
        }

        val configured = loadConfiguredProviders()
        val extraCustom = configured
            .filter { custom -> builtIn.none { it.id == custom.id } }
            .map { custom ->
                AiProviderSpec(
                    id = custom.id,
                    name = custom.name,
                    kind = custom.kind,
                    api = custom.baseUrl,
                    env = "API_KEY",
                    models = custom.fetchedModels.ifEmpty {
                        listOf(
                            AiModelSpec(
                                id = "default-model",
                                displayName = "${custom.name} Default",
                                contextWindow = 128000,
                                supportsReasoning = true,
                                inputPricePer1M = 0.0,
                                outputPricePer1M = 0.0,
                                cacheReadPricePer1M = 0.0,
                                cacheWritePricePer1M = 0.0,
                                maxOutputTokens = 8192
                            )
                        )
                    }
                )
            }

        return extraCustom + builtIn.map { spec ->
            val match = configured.firstOrNull { it.id == spec.id }
            val csvModels = match?.customModelsCsv
                ?.split(',', '\n')
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.map { id ->
                    AiModelSpec(
                        id = id,
                        displayName = id,
                        contextWindow = 128000,
                        supportsReasoning = id.contains("reason", true) || id.contains("r1", true) || id.contains("thinking", true),
                        inputPricePer1M = 0.0,
                        outputPricePer1M = 0.0,
                        cacheReadPricePer1M = 0.0,
                        cacheWritePricePer1M = 0.0,
                        maxOutputTokens = 8192
                    )
                }.orEmpty()
            val customBase = match?.baseUrl?.takeIf { it.isNotBlank() } ?: spec.api
            val customKind = match?.kind?.takeIf { it.isNotBlank() } ?: spec.kind
            val mergedModels = if (match != null && (match.fetchedModels.isNotEmpty() || csvModels.isNotEmpty())) {
                (csvModels + match.fetchedModels + spec.models).distinctBy { it.id }
            } else spec.models
            spec.copy(api = customBase, kind = customKind, models = mergedModels)
        }
    }

    fun loadConfiguredProviders(): List<ConfiguredProviderEntry> {
        cachedConfiguredProviders?.let { return it }
        val raw = prefs.getString("configured_providers_json", null)
        val parsed = if (!raw.isNullOrBlank()) {
            runCatching { json.decodeFromString<List<ConfiguredProviderEntry>>(raw) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        cachedConfiguredProviders = parsed
        return parsed
    }

    fun saveConfiguredProviders(entries: List<ConfiguredProviderEntry>) {
        cachedConfiguredProviders = entries
        prefs.edit().putString("configured_providers_json", json.encodeToString(entries)).apply()
    }

    fun getApiKey(providerId: String): String =
        apiKeyCache.getOrPut(providerId) { prefs.getString("key_$providerId", "") ?: "" }

    fun setApiKey(providerId: String, apiKey: String) {
        val trimmed = apiKey.trim()
        if (apiKeyCache[providerId] == trimmed) return
        apiKeyCache[providerId] = trimmed
        prefs.edit().putString("key_$providerId", trimmed).apply()
    }

    fun getCustomBaseUrl(providerId: String): String =
        baseUrlCache.getOrPut(providerId) { prefs.getString("url_$providerId", "") ?: "" }

    fun setCustomBaseUrl(providerId: String, url: String) {
        val trimmed = url.trim()
        if (baseUrlCache[providerId] == trimmed) return
        baseUrlCache[providerId] = trimmed
        prefs.edit().putString("url_$providerId", trimmed).apply()
    }

    fun getSelectedProviderId(): String =
        prefs.getString("selected_provider", "") ?: ""

    fun setSelectedProviderId(id: String) {
        prefs.edit().putString("selected_provider", id).apply()
    }

    fun getSelectedModelId(): String =
        prefs.getString("selected_model", "") ?: ""

    fun setSelectedModelId(id: String) {
        prefs.edit().putString("selected_model", id).apply()
    }

    fun getLastReportedExitMs(): Long = prefs.getLong("last_reported_exit_ms", 0L)

    fun setLastReportedExitMs(ms: Long) {
        prefs.edit().putLong("last_reported_exit_ms", ms).apply()
    }

    fun getReasoningEffort(): ReasoningEffort {
        val raw = prefs.getString("reasoning_effort", ReasoningEffort.AUTO.name)
        return runCatching { ReasoningEffort.valueOf(raw ?: "AUTO") }.getOrDefault(ReasoningEffort.AUTO)
    }

    fun setReasoningEffort(effort: ReasoningEffort) {
        prefs.edit().putString("reasoning_effort", effort.name).apply()
    }

    fun isDarkTheme(): Boolean = prefs.getBoolean("dark_theme", false)

    fun setDarkTheme(dark: Boolean) {
        prefs.edit().putBoolean("dark_theme", dark).apply()
    }

    fun getThemeMode(): String =
        prefs.getString("theme_mode", if (isDarkTheme()) "dark" else "light") ?: "light"

    fun setThemeMode(mode: String) {
        prefs.edit().putString("theme_mode", mode).apply()
        if (mode == "dark") setDarkTheme(true) else if (mode == "light") setDarkTheme(false)
    }

    fun isDynamicColor(): Boolean = prefs.getBoolean("dynamic_color", false)

    fun setDynamicColor(enabled: Boolean) {
        prefs.edit().putBoolean("dynamic_color", enabled).apply()
    }

    fun getAccentPreset(): AccentPreset {
        val raw = prefs.getString("accent_preset", AccentPreset.CRIMSON_ROSE.name)
        return runCatching { AccentPreset.valueOf(raw ?: AccentPreset.CRIMSON_ROSE.name) }
            .getOrDefault(AccentPreset.CRIMSON_ROSE)
    }

    fun setAccentPreset(preset: AccentPreset) {
        prefs.edit().putString("accent_preset", preset.name).apply()
    }

    fun isShowMascot(): Boolean = prefs.getBoolean("show_mascot", true)

    fun setShowMascot(show: Boolean) {
        prefs.edit().putBoolean("show_mascot", show).apply()
    }

    fun getFontScale(): Float = prefs.getFloat("app_font_scale", 1.0f).coerceIn(0.85f, 1.30f)

    fun setFontScale(scale: Float) {
        prefs.edit().putFloat("app_font_scale", scale.coerceIn(0.85f, 1.30f)).apply()
    }

    fun isAutoApproveReadsAndSafe(): Boolean = prefs.getBoolean("auto_approve_safe", true)

    fun setAutoApproveReadsAndSafe(value: Boolean) {
        prefs.edit().putBoolean("auto_approve_safe", value).apply()
    }

    fun isBrowserAiAccessEnabled(): Boolean = prefs.getBoolean("browser_ai_access", true)

    fun setBrowserAiAccessEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("browser_ai_access", enabled).apply()
    }

    fun loadBrowserLogins(): List<BrowserLoginCredential> {
        val raw = prefs.getString("browser_logins_json", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<BrowserLoginCredential>>(raw) }.getOrDefault(emptyList())
    }

    fun saveBrowserLogins(list: List<BrowserLoginCredential>) {
        prefs.edit().putString("browser_logins_json", json.encodeToString(list)).apply()
    }

    fun loadBrowserHistory(): List<BrowserHistoryEntry> {
        val raw = prefs.getString("browser_history_json", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<BrowserHistoryEntry>>(raw) }.getOrDefault(emptyList())
    }

    fun saveBrowserHistory(list: List<BrowserHistoryEntry>) {
        prefs.edit().putString("browser_history_json", json.encodeToString(list.take(250))).apply()
    }

    fun loadBrowserBookmarks(): List<BrowserBookmark> {
        val raw = prefs.getString("browser_bookmarks_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching { return json.decodeFromString<List<BrowserBookmark>>(raw) }
        }
        return listOf(
            BrowserBookmark("bm-gh", "GitHub", "https://github.com"),
            BrowserBookmark("bm-godot", "Godot 4 Docs", "https://docs.godotengine.org"),
            BrowserBookmark("bm-mdn", "MDN Web Docs", "https://developer.mozilla.org")
        )
    }

    fun saveBrowserBookmarks(list: List<BrowserBookmark>) {
        prefs.edit().putString("browser_bookmarks_json", json.encodeToString(list)).apply()
    }

    fun loadBrowserDownloads(): List<BrowserDownloadItem> {
        val raw = prefs.getString("browser_downloads_json", null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<BrowserDownloadItem>>(raw) }.getOrDefault(emptyList())
    }

    fun saveBrowserDownloads(list: List<BrowserDownloadItem>) {
        prefs.edit().putString("browser_downloads_json", json.encodeToString(list.take(150))).apply()
    }

    fun loadBrowserExtensions(): List<BrowserExtensionItem> {
        val raw = prefs.getString("browser_extensions_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching { return json.decodeFromString<List<BrowserExtensionItem>>(raw) }
        }
        return defaultBrowserExtensions()
    }

    fun saveBrowserExtensions(list: List<BrowserExtensionItem>) {
        prefs.edit().putString("browser_extensions_json", json.encodeToString(list)).apply()
    }

    private fun defaultBrowserExtensions(): List<BrowserExtensionItem> = listOf(
        BrowserExtensionItem(
            id = "ext-adshield",
            name = "Ad & Tracker Shield",
            description = "Blocks common ad networks, telemetry & popups on-device",
            version = "2.1",
            enabled = true,
            isBuiltIn = true
        ),
        BrowserExtensionItem(
            id = "ext-darkreader",
            name = "Dark Reader",
            description = "Applies smart inverted dark theme to bright web pages",
            version = "1.4",
            enabled = false,
            isBuiltIn = true,
            scriptJs = "(function(){if(document.getElementById('kobrix-dark-ext'))return;var s=document.createElement('style');s.id='kobrix-dark-ext';s.textContent='html{filter:invert(0.92) hue-rotate(180deg)!important;background:#111!important;}img,video,picture,canvas{filter:invert(1) hue-rotate(180deg)!important;}';document.head.appendChild(s);})();"
        ),
        BrowserExtensionItem(
            id = "ext-devtools",
            name = "Mobile DevTools Floating Pill",
            description = "Injects live DOM element outline & console overlay button",
            version = "1.2",
            enabled = false,
            isBuiltIn = true,
            scriptJs = "(function(){if(document.getElementById('kobrix-dt-pill'))return;var b=document.createElement('div');b.id='kobrix-dt-pill';b.textContent='DOM';b.style.cssText='position:fixed;bottom:14px;right:14px;z-index:999999;background:#1a73e8;color:#fff;font:600 11px monospace;padding:6px 10px;border-radius:18px;box-shadow:0 3px 10px rgba(0,0,0,.3)';b.onclick=function(){var on=window.__kdt=!window.__kdt;document.querySelectorAll('*').forEach(function(e){e.style.outline=on?'1px solid rgba(26,115,232,0.35)':''});};document.body.appendChild(b);})();"
        ),
        BrowserExtensionItem(
            id = "ext-reader",
            name = "Clean Reader Font",
            description = "Boosts article typography contrast & removes sticky banners",
            version = "1.0",
            enabled = false,
            isBuiltIn = true,
            scriptJs = "(function(){document.querySelectorAll('[class*=\"cookie\"],[id*=\"cookie\"],[class*=\"banner\"]').forEach(function(el){if(el.offsetHeight<260)el.style.display='none';});})();"
        )
    )

    fun loadSessions(): List<ChatSessionSummary> {
        val raw = prefs.getString("chat_sessions_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching {
                return json.decodeFromString<List<ChatSessionSummary>>(raw)
                    .sortedByDescending { it.updatedAtMs }
            }
        }
        return emptyList()
    }

    fun saveSessions(sessions: List<ChatSessionSummary>) {
        prefs.edit().putString("chat_sessions_json", json.encodeToString(sessions)).apply()
    }

    fun loadSessionMessages(sessionId: String): List<ChatMessageUi> {
        val file = File(sessionsDir, "$sessionId.json")
        if (!file.exists()) return emptyList()
        return runCatching {
            json.decodeFromString<List<ChatMessageUi>>(file.readText())
                .map { it.copy(isStreaming = false) }
        }.getOrDefault(emptyList())
    }

    fun saveSessionMessages(sessionId: String, messages: List<ChatMessageUi>) {
        val file = File(sessionsDir, "$sessionId.json")
        file.writeText(json.encodeToString(messages))
    }

    fun deleteSessionMessages(sessionId: String) {
        File(sessionsDir, "$sessionId.json").delete()
    }

    fun loadMcpServers(): List<McpServerConfig> {
        val saved = prefs.getString("mcp_servers_json", null)
        if (!saved.isNullOrBlank()) {
            runCatching { return json.decodeFromString<List<McpServerConfig>>(saved) }
        }
        return listOf(
            McpServerConfig(
                id = "exa-search",
                name = "Exa Web Search MCP",
                url = "https://mcp.exa.ai/mcp",
                description = "Live web & code documentation search via Streamable HTTP MCP",
                enabled = true
            ),
            McpServerConfig(
                id = "local-bridge",
                name = "Kobrix Local / PC Bridge",
                url = "http://127.0.0.1:4096/mcp",
                description = "Connect to your PC or VPS agent / Craft / REA MCP server",
                enabled = false
            )
        )
    }

    fun saveMcpServers(servers: List<McpServerConfig>) {
        prefs.edit().putString("mcp_servers_json", json.encodeToString(servers)).apply()
    }

    fun defaultConnectorPresets(): List<McpServerConfig> = listOf(
        McpServerConfig(
            id = "context7",
            name = "Context7 Docs MCP",
            url = "https://mcp.context7.com/mcp",
            description = "Up-to-date library & framework documentation (Godot, Kotlin, React, Next.js)",
            enabled = false
        ),
        McpServerConfig(
            id = "deepwiki",
            name = "DeepWiki GitHub Repo MCP",
            url = "https://mcp.deepwiki.com/mcp",
            description = "Architecture & code Q&A for any public GitHub repository",
            enabled = false
        ),
        McpServerConfig(
            id = "exa-search",
            name = "Exa Web Search MCP",
            url = "https://mcp.exa.ai/mcp",
            description = "Live web & code documentation search via Streamable HTTP MCP",
            enabled = true
        ),
        McpServerConfig(
            id = "cloudflare-docs",
            name = "Cloudflare Docs MCP",
            url = "https://docs.mcp.cloudflare.com/mcp",
            description = "Cloudflare Workers, Pages, D1, R2, and Turnstile docs",
            enabled = false
        ),
        McpServerConfig(
            id = "supabase",
            name = "Supabase MCP",
            url = "https://mcp.supabase.com/mcp",
            description = "Supabase SQL, tables, edge functions & advisors (requires Bearer token)",
            enabled = false
        ),
        McpServerConfig(
            id = "vercel",
            name = "Vercel MCP",
            url = "https://mcp.vercel.com",
            description = "Vercel projects, deployments & runtime logs (requires Bearer token)",
            enabled = false
        ),
        McpServerConfig(
            id = "linear",
            name = "Linear MCP",
            url = "https://mcp.linear.app/mcp",
            description = "Linear issues, projects & cycles (requires Bearer token)",
            enabled = false
        ),
        McpServerConfig(
            id = "notion",
            name = "Notion MCP",
            url = "https://mcp.notion.com/mcp",
            description = "Notion pages, databases & workspace search (requires Bearer token)",
            enabled = false
        ),
        McpServerConfig(
            id = "local-bridge",
            name = "Kobrix Local / PC Bridge",
            url = "http://127.0.0.1:4096/mcp",
            description = "Connect to your local PC, VPS, or Kobrix Bridge MCP server",
            enabled = false
        )
    )

    fun loadPluginEnabledMap(): Map<String, Boolean> {
        val raw = prefs.getString("plugin_enabled_map_json", null) ?: return emptyMap()
        return runCatching { json.decodeFromString<Map<String, Boolean>>(raw) }.getOrDefault(emptyMap())
    }

    fun setPluginEnabled(pluginId: String, enabled: Boolean) {
        val updated = loadPluginEnabledMap().toMutableMap()
        updated[pluginId] = enabled
        prefs.edit().putString("plugin_enabled_map_json", json.encodeToString(updated)).apply()
    }

    fun loadSshProfile(): SshProfile {
        val raw = prefs.getString("ssh_profile_json", null) ?: return SshProfile()
        return runCatching { json.decodeFromString<SshProfile>(raw) }.getOrDefault(SshProfile())
    }

    fun saveSshProfile(profile: SshProfile) {
        prefs.edit().putString("ssh_profile_json", json.encodeToString(profile)).apply()
    }

    fun loadSshProfiles(): List<SshProfile> {
        val raw = prefs.getString("ssh_profiles_list_json", null)
        if (!raw.isNullOrBlank()) {
            runCatching { return json.decodeFromString<List<SshProfile>>(raw) }
        }
        val single = loadSshProfile()
        return if (single.host.isNotBlank()) listOf(single) else emptyList()
    }

    fun saveSshProfiles(list: List<SshProfile>) {
        prefs.edit().putString("ssh_profiles_list_json", json.encodeToString(list)).apply()
    }

    fun loadBridgeProfile(): KobrixBridgeProfile {
        val raw = prefs.getString("kobrix_bridge_profile_json", null)
            ?: prefs.getString("opencode_profile_json", null)
            ?: return KobrixBridgeProfile()
        return runCatching { json.decodeFromString<KobrixBridgeProfile>(raw) }.getOrDefault(KobrixBridgeProfile())
    }

    fun saveBridgeProfile(profile: KobrixBridgeProfile) {
        prefs.edit().putString("kobrix_bridge_profile_json", json.encodeToString(profile)).apply()
    }

    fun isDoneVoiceEnabled(): Boolean = prefs.getBoolean("done_voice_enabled", true)

    fun setDoneVoiceEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("done_voice_enabled", enabled).apply()
    }

    fun getVaultSecret(key: String): String? = prefs.getString("vault_$key", null)

    fun putVaultSecret(key: String, value: String) {
        prefs.edit().putString("vault_$key", value).apply()
    }

    // --- Search Engine Keys (BYOK + Free Fallback) ---
    fun getSearchEngineMode(): String =
        prefs.getString("search_engine_mode", "auto") ?: "auto"

    fun setSearchEngineMode(mode: String) {
        prefs.edit().putString("search_engine_mode", mode.trim().lowercase().ifBlank { "auto" }).apply()
    }

    fun getSearchApiKey(engine: String): String =
        prefs.getString("search_key_${engine.lowercase()}", "") ?: ""

    fun setSearchApiKey(engine: String, apiKey: String) {
        prefs.edit().putString("search_key_${engine.lowercase()}", apiKey.trim()).apply()
    }

    fun loadSearchEngineKeys(): com.kobrix.code.engine.core.SearchEngineKeys =
        com.kobrix.code.engine.core.SearchEngineKeys(
            preferredEngine = getSearchEngineMode(),
            tavilyKey = getSearchApiKey("tavily"),
            exaKey = getSearchApiKey("exa"),
            firecrawlKey = getSearchApiKey("firecrawl"),
            braveKey = getSearchApiKey("brave")
        )

    // --- Image Generation (OpenAI-compatible /v1/images/generations) ---
    fun getImageGenBaseUrl(): String =
        prefs.getString("image_gen_base_url", "https://api.openai.com/v1") ?: "https://api.openai.com/v1"

    fun setImageGenBaseUrl(url: String) {
        prefs.edit().putString("image_gen_base_url", url.trim().ifBlank { "https://api.openai.com/v1" }).apply()
    }

    fun getImageGenApiKey(): String =
        prefs.getString("image_gen_api_key", "") ?: ""

    fun setImageGenApiKey(apiKey: String) {
        prefs.edit().putString("image_gen_api_key", apiKey.trim()).apply()
    }

    fun getImageGenModel(): String =
        prefs.getString("image_gen_model", "gpt-image-1") ?: "gpt-image-1"

    fun setImageGenModel(model: String) {
        prefs.edit().putString("image_gen_model", model.trim().ifBlank { "gpt-image-1" }).apply()
    }

    fun isImageGenEnabled(): Boolean =
        prefs.getBoolean("image_gen_enabled", true)

    fun setImageGenEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("image_gen_enabled", enabled).apply()
    }

    // --- Runtime Language Packs (kobrix-languages) ---
    fun getAppLanguage(): String =
        prefs.getString("app_language_code", "en") ?: "en"

    fun setAppLanguage(code: String) {
        prefs.edit().putString("app_language_code", code.trim().ifBlank { "en" }).apply()
    }

    fun hasSeenOnboarding(): Boolean =
        prefs.getBoolean("onboarding_seen_v1", false)

    fun setOnboardingSeen(seen: Boolean = true) {
        prefs.edit().putBoolean("onboarding_seen_v1", seen).apply()
    }

    // --- Opt-In Anonymous Analytics (kobrix-analytics, OFF by default) ---
    fun isAnalyticsOptIn(): Boolean =
        prefs.getBoolean("analytics_opt_in", true)

    fun setAnalyticsOptIn(enabled: Boolean) {
        prefs.edit().putBoolean("analytics_opt_in", enabled).apply()
    }

    fun getAnalyticsEndpoint(): String =
        prefs.getString("analytics_endpoint", null)?.takeIf { it.isNotBlank() }
            ?: com.kobrix.code.engine.core.KobrixAnalytics.DEFAULT_ENDPOINT

    fun setAnalyticsEndpoint(url: String) {
        prefs.edit().putString("analytics_endpoint", url.trim()).apply()
    }

    fun getLastAnalyticsDay(): String =
        prefs.getString("analytics_last_day", "") ?: ""

    fun setLastAnalyticsDay(day: String) {
        prefs.edit().putString("analytics_last_day", day).apply()
    }

    fun getAnonymousDeviceHash(): String {
        val existing = prefs.getString("analytics_device_hash", null)
        if (!existing.isNullOrBlank()) return existing
        val raw = java.util.UUID.randomUUID().toString()
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
        prefs.edit().putString("analytics_device_hash", hex).apply()
        return hex
    }

    fun removeVaultSecret(key: String) {
        prefs.edit().remove("vault_$key").apply()
    }

    fun listVaultSecretKeys(): List<String> =
        prefs.all.keys.filter { it.startsWith("vault_") }.map { it.removePrefix("vault_") }

    fun listAllNonUserSecretValues(): List<String> =
        prefs.all.entries
            .filter { !it.key.startsWith("vault_user.secret.") && (it.key.startsWith("key_") || it.key.contains("password")) }
            .mapNotNull { it.value as? String }
            .filter { it.length >= 6 }

    fun loadPermissionRules(): List<com.kobrix.code.engine.core.PermissionRule> {
        val raw = prefs.getString("permission_rules_json", null) ?: return emptyList()
        return runCatching {
            json.decodeFromString<List<com.kobrix.code.engine.core.PermissionRule>>(raw)
        }.getOrDefault(emptyList())
    }

    fun savePermissionRules(rules: List<com.kobrix.code.engine.core.PermissionRule>) {
        prefs.edit().putString("permission_rules_json", json.encodeToString(rules)).apply()
    }

    fun exportProvidersBundle(): String {
        val configured = loadConfiguredProviders()
        val obj = kotlinx.serialization.json.buildJsonObject {
            put("version", kotlinx.serialization.json.JsonPrimitive(1))
            put("selectedProviderId", kotlinx.serialization.json.JsonPrimitive(getSelectedProviderId()))
            put("selectedModelId", kotlinx.serialization.json.JsonPrimitive(getSelectedModelId()))
            put("configured", json.parseToJsonElement(json.encodeToString(configured)))
            put("keys", kotlinx.serialization.json.buildJsonObject {
                configured.forEach { entry ->
                    val k = getApiKey(entry.id)
                    if (k.isNotBlank()) put(entry.id, kotlinx.serialization.json.JsonPrimitive(k))
                }
            })
        }
        return obj.toString()
    }

    fun importProvidersBundle(rawJson: String): Int {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val importedList = root["configured"]?.let {
            json.decodeFromString<List<ConfiguredProviderEntry>>(it.toString())
        } ?: return 0
        val current = loadConfiguredProviders().associateBy { it.id }.toMutableMap()
        importedList.forEach { entry -> current[entry.id] = entry }
        saveConfiguredProviders(current.values.toList())
        root["keys"]?.jsonObject?.forEach { (pid, v) ->
            val key = v.jsonPrimitive.content
            if (key.isNotBlank()) setApiKey(pid, key)
        }
        return importedList.size
    }
}
