package com.kobrix.code.engine.core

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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Privacy-first anonymous analytics reporter for Kobrix Code.
 * Never sends prompts, code, workspace paths, or API keys.
 */
object KobrixAnalytics {

    const val DEFAULT_ENDPOINT = "https://kobrix-analytics.yogeshwar853202.workers.dev"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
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
     * `web_search`, `mcp_call`, `terminal_used`, `skill_installed`).
     */
    fun trackEvent(repo: ProviderCatalogRepository, eventName: String) {
        if (!repo.isAnalyticsOptIn()) return
        val endpoint = repo.getAnalyticsEndpoint().trim().trimEnd('/')
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) return
        scope.launch {
            postReport(repo, endpoint, eventName)
        }
    }

    private val crashClient = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.SECONDS)
        .writeTimeout(2, TimeUnit.SECONDS)
        .build()

    /**
     * Best-effort synchronous crash report fired from Thread.setDefaultUncaughtExceptionHandler.
     * Sends only version, Android release, exception class, short message, and top stack frames.
     */
    fun reportCrashBlocking(repo: ProviderCatalogRepository, throwable: Throwable) {
        if (!repo.isAnalyticsOptIn()) return
        val endpoint = repo.getAnalyticsEndpoint().trim().trimEnd('/')
        if (!endpoint.startsWith("https://") && !endpoint.startsWith("http://")) return
        runCatching {
            val topFrames = throwable.stackTrace.take(5).joinToString(" | ") {
                "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}"
            }
            val payload = buildJsonObject {
                put("app_version", JsonPrimitive(BuildConfig.VERSION_NAME))
                put("android_ver", JsonPrimitive(android.os.Build.VERSION.RELEASE ?: ""))
                put("error_type", JsonPrimitive(throwable.javaClass.simpleName.take(80)))
                put("message", JsonPrimitive((throwable.message ?: "").take(380)))
                put("stack_top", JsonPrimitive(topFrames.take(580)))
            }.toString()
            val req = Request.Builder()
                .url("$endpoint/api/crash")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            crashClient.newCall(req).execute().use { }
        }
    }

    private fun postReport(repo: ProviderCatalogRepository, endpoint: String, eventName: String): Boolean =
        runCatching {
            val payload = buildJsonObject {
                put("device_hash", JsonPrimitive(repo.getAnonymousDeviceHash()))
                put("app_version", JsonPrimitive(BuildConfig.VERSION_NAME))
                put("platform", JsonPrimitive("android"))
                put("lang", JsonPrimitive(KobrixI18n.activeCode.value))
                if (eventName.isNotBlank()) put("event", JsonPrimitive(eventName))
            }.toString()
            val req = Request.Builder()
                .url("$endpoint/api/report")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
}
