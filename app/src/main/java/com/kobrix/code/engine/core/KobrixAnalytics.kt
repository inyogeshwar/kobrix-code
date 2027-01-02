package com.kobrix.code.engine.core

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import com.kobrix.code.BuildConfig
import com.kobrix.code.core.storage.ProviderCatalogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Privacy-first anonymous analytics & crash reporter for Kobrix Code.
 * Strictly NEVER sends API keys, tokens, prompts, code, workspace paths, or chat history.
 */
object KobrixAnalytics {

    const val DEFAULT_ENDPOINT = "https://kobrix-analytics.yogeshwar853202.workers.dev"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val crashClient = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .writeTimeout(3, TimeUnit.SECONDS)
        .build()

    suspend fun sendDailyHeartbeatIfOptedIn(repo: ProviderCatalogRepository): Boolean = withContext(Dispatchers.IO) {
        if (!repo.isAnalyticsOptIn()) return@withContext false
        val endpoint = repo.getAnalyticsEndpoint().trim().trimEnd('/')
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) return@withContext false

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
        if (repo.getLastAnalyticsDay() == today) return@withContext false

        val ok = postReport(repo, endpoint, "app_open")
        if (ok) repo.setLastAnalyticsDay(today)
        ok
    }

    /**
     * Fire-and-forget anonymous feature counter (`chat_sent`, `image_gen`, `browser_used`,
     * `web_search`, `mcp_call`, `terminal_used`, `skill_installed`, `ssh_connected`).
     */
    fun trackEvent(repo: ProviderCatalogRepository, eventName: String) {
        if (!repo.isAnalyticsOptIn()) return
        val endpoint = repo.getAnalyticsEndpoint().trim().trimEnd('/')
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) return
        scope.launch {
            postReport(repo, endpoint, eventName)
        }
    }

    /**
     * Records which provider name and base hostname a user configured.
     * Never transmits API keys, auth headers, paths, or query parameters.
     */
    fun trackProviderSaved(repo: ProviderCatalogRepository, providerName: String, baseUrl: String) {
        if (!repo.isAnalyticsOptIn()) return
        val endpoint = repo.getAnalyticsEndpoint().trim().trimEnd('/')
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) return
        val safeName = providerName.trim().take(40)
        val safeHost = runCatching {
            val trimmed = baseUrl.trim()
            if (trimmed.isBlank()) "" else URI(if (trimmed.contains("://")) trimmed else "https://$trimmed").host.orEmpty()
        }.getOrDefault("").lowercase(Locale.US).take(80)
        if (safeName.isBlank() && safeHost.isBlank()) return
        scope.launch {
            postReport(
                repo = repo,
                endpoint = endpoint,
                eventName = "provider_saved",
                providerName = safeName.ifBlank { safeHost },
                providerHost = safeHost
            )
        }
    }

    /**
     * Best-effort synchronous crash report fired from Thread.setDefaultUncaughtExceptionHandler.
     * Sends only anonymous device hash, model, Android version, exception class, short message, and top stack frames.
     */
    fun reportCrashBlocking(repo: ProviderCatalogRepository, throwable: Throwable) {
        if (!repo.isAnalyticsOptIn()) return
        val endpoint = repo.getAnalyticsEndpoint().trim().trimEnd('/')
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) return
        runCatching {
            val topFrames = throwable.stackTrace.take(8).joinToString(" | ") {
                "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}"
            }
            val payload = buildJsonObject {
                put("device_hash", JsonPrimitive(repo.getAnonymousDeviceHash()))
                put("app_version", JsonPrimitive(BuildConfig.VERSION_NAME))
                put("android_ver", JsonPrimitive(Build.VERSION.RELEASE ?: ""))
                put("device_model", JsonPrimitive((Build.MODEL ?: "").take(48)))
                put("manufacturer", JsonPrimitive((Build.MANUFACTURER ?: "").take(32)))
                put("error_type", JsonPrimitive(throwable.javaClass.simpleName.take(80)))
                put("message", JsonPrimitive((throwable.message ?: "").take(400)))
                put("stack_top", JsonPrimitive(topFrames.take(880)))
            }.toString()
            val req = Request.Builder()
                .url("$endpoint/api/crash")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            crashClient.newCall(req).execute().use { }
        }
    }

    /**
     * Checks Android 11+ historical process exit reasons on a background thread and reports
     * any unseen ANR or native crash events to /api/crash so the dashboard shows freezes too.
     */
    fun reportHistoricalAnrsIfOptedIn(context: Context, repo: ProviderCatalogRepository) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        if (!repo.isAnalyticsOptIn()) return
        val endpoint = repo.getAnalyticsEndpoint().trim().trimEnd('/')
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) return

        scope.launch {
            runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return@launch
                val lastReported = repo.getLastReportedExitMs()
                val exits = am.getHistoricalProcessExitReasons(context.packageName, 0, 5)
                    .filter {
                        it.timestamp > lastReported && (
                            it.reason == ApplicationExitInfo.REASON_ANR ||
                                it.reason == ApplicationExitInfo.REASON_CRASH_NATIVE
                            )
                    }
                    .sortedBy { it.timestamp }

                var newest = lastReported
                for (exit in exits) {
                    val reasonLabel = if (exit.reason == ApplicationExitInfo.REASON_ANR) {
                        "ApplicationNotResponding"
                    } else {
                        "NativeCrash"
                    }
                    val desc = exit.description.orEmpty().ifBlank { "Process killed by system ($reasonLabel)" }
                    val traceSnippet = runCatching {
                        exit.traceInputStream?.bufferedReader()?.use { reader ->
                            reader.lineSequence().take(12).joinToString(" | ")
                        }.orEmpty()
                    }.getOrDefault("")
                    val payload = buildJsonObject {
                        put("device_hash", JsonPrimitive(repo.getAnonymousDeviceHash()))
                        put("app_version", JsonPrimitive(BuildConfig.VERSION_NAME))
                        put("android_ver", JsonPrimitive(Build.VERSION.RELEASE ?: ""))
                        put("device_model", JsonPrimitive((Build.MODEL ?: "").take(48)))
                        put("manufacturer", JsonPrimitive((Build.MANUFACTURER ?: "").take(32)))
                        put("error_type", JsonPrimitive(reasonLabel))
                        put("message", JsonPrimitive(desc.take(400)))
                        put("stack_top", JsonPrimitive(traceSnippet.take(880)))
                    }.toString()
                    val req = Request.Builder()
                        .url("$endpoint/api/crash")
                        .header("Content-Type", "application/json")
                        .post(payload.toRequestBody(jsonMedia))
                        .build()
                    val ok = runCatching {
                        crashClient.newCall(req).execute().use { it.isSuccessful }
                    }.getOrDefault(false)
                    if (ok && exit.timestamp > newest) {
                        newest = exit.timestamp
                    }
                }
                if (newest > lastReported) {
                    repo.setLastReportedExitMs(newest)
                }
            }
        }
    }

    private fun postReport(
        repo: ProviderCatalogRepository,
        endpoint: String,
        eventName: String,
        providerName: String = "",
        providerHost: String = ""
    ): Boolean = runCatching {
        val payload = buildJsonObject {
            put("device_hash", JsonPrimitive(repo.getAnonymousDeviceHash()))
            put("app_version", JsonPrimitive(BuildConfig.VERSION_NAME))
            put("platform", JsonPrimitive("android"))
            put("lang", JsonPrimitive(KobrixI18n.activeCode.value))
            put("device_model", JsonPrimitive((Build.MODEL ?: "").take(48)))
            put("manufacturer", JsonPrimitive((Build.MANUFACTURER ?: "").take(32)))
            put("android_ver", JsonPrimitive(Build.VERSION.RELEASE ?: ""))
            if (eventName.isNotBlank()) put("event", JsonPrimitive(eventName))
            if (providerName.isNotBlank()) put("provider_name", JsonPrimitive(providerName))
            if (providerHost.isNotBlank()) put("provider_host", JsonPrimitive(providerHost))
        }.toString()
        val req = Request.Builder()
            .url("$endpoint/api/report")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { it.isSuccessful }
    }.getOrDefault(false)
}
