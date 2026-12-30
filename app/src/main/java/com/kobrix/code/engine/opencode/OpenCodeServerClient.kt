package com.kobrix.code.engine.opencode

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable
data class OpenCodeServerProfile(
    val serverUrl: String = "http://127.0.0.1:4096",
    val password: String = ""
)

data class OpenCodeRemoteSession(
    val id: String,
    val title: String
)

/**
 * Optional client for connecting to an external OpenCode server (`opencode serve --port 4096`).
 * Uses OpenCode's exact Basic auth (`opencode:<password>`) and `/api/...` + SSE `/api/event` endpoints.
 */
class OpenCodeServerClient {

    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    suspend fun ping(profile: OpenCodeServerProfile): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = get(profile, "/api/info")
            val obj = json.parseToJsonElement(raw).jsonObject
            "OpenCode v${obj["version"]?.jsonPrimitive?.content ?: "?"}"
        }
    }

    suspend fun listSessions(profile: OpenCodeServerProfile): Result<List<OpenCodeRemoteSession>> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = get(profile, "/api/session?limit=30&order=desc")
            val arr = json.parseToJsonElement(raw).jsonArray
            arr.mapNotNull { el ->
                val o = el.jsonObject
                val id = o["id"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val title = o["title"]?.jsonPrimitive?.content ?: id
                OpenCodeRemoteSession(id, title)
            }
        }
    }

    suspend fun createSession(profile: OpenCodeServerProfile, title: String = "Kobrix Mobile"): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = buildJsonObject { put("title", title) }
            val raw = post(profile, "/api/session", body)
            json.parseToJsonElement(raw).jsonObject["id"]?.jsonPrimitive?.content ?: error("No session id returned")
        }
    }

    suspend fun sendPromptAndStream(
        profile: OpenCodeServerProfile,
        sessionId: String,
        promptText: String,
        onDelta: suspend (String) -> Unit
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            post(profile, "/api/session/$sessionId/prompt", buildJsonObject { put("text", promptText) })

            val req = buildRequest(profile, "/api/event")
                .header("Accept", "text/event-stream")
                .get()
                .build()

            val acc = StringBuilder()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("SSE HTTP ${resp.code}")
                val reader = resp.body?.charStream()?.buffered() ?: error("Empty SSE stream")
                while (true) {
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty()) continue
                    val ev = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
                    val evSession = ev["sessionID"]?.jsonPrimitive?.content
                    if (evSession != null && evSession != sessionId) continue
                    val type = ev["type"]?.jsonPrimitive?.content ?: ""
                    val deltaText = ev["text"]?.jsonPrimitive?.content ?: ev["delta"]?.jsonPrimitive?.content
                    if (!deltaText.isNullOrEmpty() && (type.contains("text") || type.contains("message") || type.contains("part"))) {
                        acc.append(deltaText)
                        onDelta(deltaText)
                    }
                    if (type == "session.idle" || type == "done" || type == "error") break
                }
            }
            acc.toString().ifBlank {
                fetchLastAssistantMessage(profile, sessionId)
            }
        }
    }

    private fun fetchLastAssistantMessage(profile: OpenCodeServerProfile, sessionId: String): String {
        val raw = get(profile, "/api/session/$sessionId/message?order=desc&limit=5")
        val arr = runCatching { json.parseToJsonElement(raw).jsonArray }.getOrNull() ?: return raw.take(500)
        for (el in arr) {
            val o = el.jsonObject
            if (o["role"]?.jsonPrimitive?.content == "assistant") {
                return o["text"]?.jsonPrimitive?.content ?: o["content"]?.jsonPrimitive?.content ?: o.toString()
            }
        }
        return "Prompt sent to OpenCode server (session $sessionId)."
    }

    private fun get(profile: OpenCodeServerProfile, path: String): String {
        val req = buildRequest(profile, path).get().build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string() ?: ""
            if (!resp.isSuccessful) error("HTTP ${resp.code}: ${body.take(200)}")
            return body
        }
    }

    private fun post(profile: OpenCodeServerProfile, path: String, jsonBody: JsonObject): String {
        val req = buildRequest(profile, path)
            .post(jsonBody.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string() ?: ""
            if (!resp.isSuccessful) error("HTTP ${resp.code}: ${body.take(200)}")
            return body
        }
    }

    private fun buildRequest(profile: OpenCodeServerProfile, path: String): Request.Builder {
        val base = profile.serverUrl.trim().trimEnd('/').let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "http://$it"
        }
        val builder = Request.Builder()
            .url("$base$path")
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .header("User-Agent", "kobrix-opencode/1.0")
        if (profile.password.isNotBlank()) {
            val creds = Base64.encodeToString("opencode:${profile.password}".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            builder.header("Authorization", "Basic $creds")
        }
        return builder
    }
}
