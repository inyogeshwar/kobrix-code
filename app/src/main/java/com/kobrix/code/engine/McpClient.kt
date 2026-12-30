package com.kobrix.code.engine

import com.kobrix.code.core.model.McpServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
import java.util.concurrent.atomic.AtomicInteger

class McpClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val idGen = AtomicInteger(1)
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun listTools(server: McpServerConfig): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val initPayload = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", idGen.getAndIncrement())
                put("method", "initialize")
                put("params", buildJsonObject {
                    put("protocolVersion", "2025-03-26")
                    put("capabilities", buildJsonObject {})
                    put("clientInfo", buildJsonObject {
                        put("name", "KobrixCode")
                        put("version", "1.0.0")
                    })
                })
            }
            val sessionId = executeRpc(server, initPayload, null).second

            val listPayload = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", idGen.getAndIncrement())
                put("method", "tools/list")
                put("params", buildJsonObject {})
            }
            val (body, _) = executeRpc(server, listPayload, sessionId)
            val parsed = parseJsonOrSse(body)
            val toolsArr = parsed["result"]?.jsonObject?.get("tools")?.jsonArray ?: return@runCatching emptyList()
            toolsArr.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }
        }
    }

    suspend fun callTool(
        server: McpServerConfig,
        toolName: String,
        arguments: JsonObject
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", idGen.getAndIncrement())
                put("method", "tools/call")
                put("params", buildJsonObject {
                    put("name", toolName)
                    put("arguments", arguments)
                })
            }
            val (body, _) = executeRpc(server, payload, null)
            val parsed = parseJsonOrSse(body)
            val content = parsed["result"]?.jsonObject?.get("content")?.jsonArray
            if (content != null && content.isNotEmpty()) {
                content.joinToString("\n") { item ->
                    item.jsonObject["text"]?.jsonPrimitive?.content ?: item.toString()
                }
            } else {
                parsed.toString()
            }
        }
    }

    private fun executeRpc(
        server: McpServerConfig,
        payload: JsonObject,
        sessionId: String?
    ): Pair<String, String?> {
        val req = Request.Builder()
            .url(server.url)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json, text/event-stream")
            .apply {
                if (!sessionId.isNullOrBlank()) header("Mcp-Session-Id", sessionId)
                if (server.authHeader.isNotBlank()) header("Authorization", server.authHeader)
            }
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string() ?: ""
            if (!resp.isSuccessful) error("MCP HTTP ${resp.code}: ${raw.take(250)}")
            val sid = resp.header("Mcp-Session-Id") ?: sessionId
            return raw to sid
        }
    }

    private fun parseJsonOrSse(raw: String): JsonObject {
        val trimmed = raw.trim()
        if (trimmed.startsWith("{")) return json.parseToJsonElement(trimmed).jsonObject
        val dataLines = trimmed.lines()
            .filter { it.startsWith("data:") }
            .map { it.removePrefix("data:").trim() }
            .filter { it.startsWith("{") }
        val last = dataLines.lastOrNull() ?: error("Unexpected MCP response: ${trimmed.take(200)}")
        return json.parseToJsonElement(last).jsonObject
    }
}
