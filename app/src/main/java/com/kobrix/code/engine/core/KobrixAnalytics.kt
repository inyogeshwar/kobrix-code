package com.kobrix.code.engine.core

import com.kobrix.code.BuildConfig
import com.kobrix.code.core.storage.ProviderCatalogRepository
import kotlinx.coroutines.Dispatchers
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
 * Opt-in, privacy-first anonymous analytics reporter for Kobrix Code.
 * Disabled by default. Never sends prompts, code, workspace paths, or API keys.
 */
object KobrixAnalytics {

    const val DEFAULT_ENDPOINT = "https://kobrix-analytics.yogeshwar853202.workers.dev"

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

        runCatching {
            val payload = buildJsonObject {
                put("device_hash", JsonPrimitive(repo.getAnonymousDeviceHash()))
                put("app_version", JsonPrimitive(BuildConfig.VERSION_NAME))
                put("platform", JsonPrimitive("android"))
                put("lang", JsonPrimitive(KobrixI18n.activeCode.value))
            }.toString()
            val req = Request.Builder()
                .url("$endpoint/api/report")
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    repo.setLastAnalyticsDay(today)
                    true
                } else false
            }
        }.getOrDefault(false)
    }
}
