package com.kobrix.code.core.network

import com.kobrix.code.core.model.AiProviderSpec
import com.kobrix.code.core.model.ProviderKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.util.concurrent.TimeUnit

data class LlmToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String
)

data class LlmTurnResult(
    val assistantText: String,
    val thinkingText: String,
    val toolCalls: List<LlmToolCall>,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0
)

sealed interface LlmStreamEvent {
    data class ThinkingDelta(val text: String) : LlmStreamEvent
    data class TextDelta(val text: String) : LlmStreamEvent
}

data class WireMessage(
    val role: String,
    val content: String? = null,
    val toolCalls: List<LlmToolCall> = emptyList(),
    val toolCallId: String? = null,
    val toolName: String? = null
)

data class WireToolDef(
    val name: String,
    val description: String,
    val parametersSchema: JsonObject
)

class LlmStreamingClient {

    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun streamTurn(
        provider: AiProviderSpec,
        baseUrlOverride: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        messages: List<WireMessage>,
        tools: List<WireToolDef>,
        onEvent: suspend (LlmStreamEvent) -> Unit
    ): LlmTurnResult = withContext(Dispatchers.IO) {
        val baseUrl = (baseUrlOverride.ifBlank { provider.api }).trimEnd('/')
        when (provider.providerKind) {
            ProviderKind.ANTHROPIC -> streamAnthropic(baseUrl, modelId, apiKey, systemPrompt, messages, tools, onEvent)
            ProviderKind.OPENAI -> streamOpenAi(baseUrl, modelId, apiKey, systemPrompt, messages, tools, onEvent)
        }
    }

    private suspend fun streamOpenAi(
        baseUrl: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        messages: List<WireMessage>,
        tools: List<WireToolDef>,
        onEvent: suspend (LlmStreamEvent) -> Unit
    ): LlmTurnResult {
        val payload = buildJsonObject {
            put("model", modelId)
            put("stream", true)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                for (m in messages) {
                    add(buildJsonObject {
                        put("role", m.role)
                        if (m.toolCallId != null) put("tool_call_id", m.toolCallId)
                        if (m.content != null) put("content", m.content)
                        if (m.toolCalls.isNotEmpty()) {
                            put("tool_calls", buildJsonArray {
                                for (tc in m.toolCalls) {
                                    add(buildJsonObject {
                                        put("id", tc.id)
                                        put("type", "function")
                                        put("function", buildJsonObject {
                                            put("name", tc.name)
                                            put("arguments", tc.argumentsJson)
                                        })
                                    })
                                }
                            })
                        }
                    })
                }
            })
            if (tools.isNotEmpty()) {
                put("tools", buildJsonArray {
                    for (t in tools) {
                        add(buildJsonObject {
                            put("type", "function")
                            put("function", buildJsonObject {
                                put("name", t.name)
                                put("description", t.description)
                                put("parameters", t.parametersSchema)
                            })
                        })
                    }
                })
            }
        }

        val reqBuilder = Request.Builder()
            .url("$baseUrl/chat/completions")
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))

        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }
        if (baseUrl.contains("openrouter.ai")) {
            reqBuilder.header("HTTP-Referer", "https://kobrix.code")
            reqBuilder.header("X-Title", "Kobrix Code")
        }

        val textAcc = StringBuilder()
        val thinkAcc = StringBuilder()
        val toolBuilders = linkedMapOf<Int, Triple<StringBuilder, StringBuilder, StringBuilder>>()
        var inTok = 0
        var outTok = 0

        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string()?.take(500) ?: ""
                error("HTTP ${resp.code}: $errBody")
            }
            val reader: BufferedReader = resp.body?.charStream()?.buffered() ?: error("Empty response stream")
            while (true) {
                val line = reader.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]") break
                if (data.isEmpty()) continue

                val obj = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
                obj["usage"]?.jsonObject?.let { u ->
                    inTok = u["prompt_tokens"]?.jsonPrimitive?.content?.toIntOrNull() ?: inTok
                    outTok = u["completion_tokens"]?.jsonPrimitive?.content?.toIntOrNull() ?: outTok
                }
                val choices = obj["choices"]?.jsonArray ?: continue
                val delta = choices.firstOrNull()?.jsonObject?.get("delta")?.jsonObject ?: continue

                delta["reasoning_content"]?.jsonPrimitive?.content?.let { r ->
                    if (r.isNotEmpty()) {
                        thinkAcc.append(r)
                        onEvent(LlmStreamEvent.ThinkingDelta(r))
                    }
                }
                delta["content"]?.jsonPrimitive?.content?.let { c ->
                    if (c.isNotEmpty()) {
                        textAcc.append(c)
                        onEvent(LlmStreamEvent.TextDelta(c))
                    }
                }
                delta["tool_calls"]?.jsonArray?.forEach { tcEl ->
                    val tc = tcEl.jsonObject
                    val idx = tc["index"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                    val entry = toolBuilders.getOrPut(idx) {
                        Triple(StringBuilder(), StringBuilder(), StringBuilder())
                    }
                    tc["id"]?.jsonPrimitive?.content?.let { entry.first.append(it) }
                    tc["function"]?.jsonObject?.let { fn ->
                        fn["name"]?.jsonPrimitive?.content?.let { entry.second.append(it) }
                        fn["arguments"]?.jsonPrimitive?.content?.let { entry.third.append(it) }
                    }
                }
            }
        }

        val parsedCalls = toolBuilders.values.mapIndexed { idx, (idB, nameB, argsB) ->
            LlmToolCall(
                id = idB.toString().ifBlank { "call_$idx" },
                name = nameB.toString(),
                argumentsJson = argsB.toString().ifBlank { "{}" }
            )
        }.filter { it.name.isNotBlank() }

        return LlmTurnResult(
            assistantText = textAcc.toString(),
            thinkingText = thinkAcc.toString(),
            toolCalls = parsedCalls,
            inputTokens = inTok,
            outputTokens = outTok
        )
    }

    private suspend fun streamAnthropic(
        baseUrl: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        messages: List<WireMessage>,
        tools: List<WireToolDef>,
        onEvent: suspend (LlmStreamEvent) -> Unit
    ): LlmTurnResult {
        val payload = buildJsonObject {
            put("model", modelId)
            put("max_tokens", 8192)
            put("stream", true)
            put("system", systemPrompt)
            put("messages", buildJsonArray {
                for (m in messages) {
                    if (m.role == "tool") {
                        add(buildJsonObject {
                            put("role", "user")
                            put("content", buildJsonArray {
                                add(buildJsonObject {
                                    put("type", "tool_result")
                                    put("tool_use_id", m.toolCallId ?: "")
                                    put("content", m.content ?: "")
                                })
                            })
                        })
                    } else if (m.role == "assistant" && m.toolCalls.isNotEmpty()) {
                        add(buildJsonObject {
                            put("role", "assistant")
                            put("content", buildJsonArray {
                                if (!m.content.isNullOrBlank()) {
                                    add(buildJsonObject {
                                        put("type", "text")
                                        put("text", m.content)
                                    })
                                }
                                for (tc in m.toolCalls) {
                                    add(buildJsonObject {
                                        put("type", "tool_use")
                                        put("id", tc.id)
                                        put("name", tc.name)
                                        put("input", runCatching { json.parseToJsonElement(tc.argumentsJson) }.getOrElse { buildJsonObject {} })
                                    })
                                }
                            })
                        })
                    } else {
                        add(buildJsonObject {
                            put("role", m.role)
                            put("content", m.content ?: "")
                        })
                    }
                }
            })
            if (tools.isNotEmpty()) {
                put("tools", buildJsonArray {
                    for (t in tools) {
                        add(buildJsonObject {
                            put("name", t.name)
                            put("description", t.description)
                            put("input_schema", t.parametersSchema)
                        })
                    }
                })
            }
        }

        val req = Request.Builder()
            .url("$baseUrl/messages")
            .header("Content-Type", "application/json")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val textAcc = StringBuilder()
        val thinkAcc = StringBuilder()
        val activeTools = linkedMapOf<Int, Triple<String, String, StringBuilder>>()
        var inTok = 0
        var outTok = 0

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string()?.take(500) ?: ""
                error("HTTP ${resp.code}: $errBody")
            }
            val reader = resp.body?.charStream()?.buffered() ?: error("Empty response stream")
            while (true) {
                val line = reader.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                val obj = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
                when (obj["type"]?.jsonPrimitive?.content) {
                    "message_start" -> {
                        inTok = obj["message"]?.jsonObject?.get("usage")?.jsonObject?.get("input_tokens")?.jsonPrimitive?.content?.toIntOrNull() ?: inTok
                    }
                    "message_delta" -> {
                        outTok = obj["usage"]?.jsonObject?.get("output_tokens")?.jsonPrimitive?.content?.toIntOrNull() ?: outTok
                    }
                    "content_block_start" -> {
                        val idx = obj["index"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                        val cb = obj["content_block"]?.jsonObject
                        if (cb?.get("type")?.jsonPrimitive?.content == "tool_use") {
                            val id = cb["id"]?.jsonPrimitive?.content ?: "tool_$idx"
                            val name = cb["name"]?.jsonPrimitive?.content ?: ""
                            activeTools[idx] = Triple(id, name, StringBuilder())
                        }
                    }
                    "content_block_delta" -> {
                        val idx = obj["index"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                        val delta = obj["delta"]?.jsonObject ?: continue
                        when (delta["type"]?.jsonPrimitive?.content) {
                            "text_delta" -> {
                                val t = delta["text"]?.jsonPrimitive?.content ?: ""
                                textAcc.append(t)
                                onEvent(LlmStreamEvent.TextDelta(t))
                            }
                            "thinking_delta" -> {
                                val th = delta["thinking"]?.jsonPrimitive?.content ?: ""
                                thinkAcc.append(th)
                                onEvent(LlmStreamEvent.ThinkingDelta(th))
                            }
                            "input_json_delta" -> {
                                val partial = delta["partial_json"]?.jsonPrimitive?.content ?: ""
                                activeTools[idx]?.third?.append(partial)
                            }
                        }
                    }
                }
            }
        }

        val calls = activeTools.values.map { (id, name, sb) ->
            LlmToolCall(id = id, name = name, argumentsJson = sb.toString().ifBlank { "{}" })
        }

        return LlmTurnResult(
            assistantText = textAcc.toString(),
            thinkingText = thinkAcc.toString(),
            toolCalls = calls,
            inputTokens = inTok,
            outputTokens = outTok
        )
    }
}
