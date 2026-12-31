package com.kobrix.code.core.network

import com.kobrix.code.core.model.AiProviderSpec
import com.kobrix.code.core.model.ProviderKind
import com.kobrix.code.core.model.ReasoningEffort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

sealed interface LlmStreamEvent {
    data class TextDelta(val text: String) : LlmStreamEvent
    data class ThinkingDelta(val text: String) : LlmStreamEvent
}

data class LlmToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String
)

data class WireToolDef(
    val name: String,
    val description: String,
    val parametersSchema: JsonObject
)

data class WireImage(
    val mimeType: String,
    val base64Data: String
)

data class WireMessage(
    val role: String,
    val content: String? = null,
    val toolCalls: List<LlmToolCall> = emptyList(),
    val toolCallId: String? = null,
    val toolName: String? = null,
    val images: List<WireImage> = emptyList()
)

data class LlmTurnResult(
    val assistantText: String,
    val thinkingText: String,
    val toolCalls: List<LlmToolCall>,
    val inputTokens: Int = 0,
    val outputTokens: Int = 0
)

class LlmStreamingClient {

    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(45, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun streamTurn(
        provider: AiProviderSpec,
        baseUrlOverride: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        messages: List<WireMessage>,
        tools: List<WireToolDef>,
        reasoningEffort: ReasoningEffort = ReasoningEffort.AUTO,
        onEvent: suspend (LlmStreamEvent) -> Unit
    ): LlmTurnResult = withContext(Dispatchers.IO) {
        val rawBase = baseUrlOverride.ifBlank { provider.api }.trim().trimEnd('/')
        if (rawBase.isBlank()) {
            error("Base URL is empty for provider '${provider.name}'. Configure it in AI models & providers.")
        }

        try {
            when (provider.providerKind) {
                ProviderKind.ANTHROPIC -> streamAnthropic(
                    endpointUrl = resolveAnthropicMessagesUrl(rawBase),
                    modelId = modelId,
                    apiKey = apiKey,
                    systemPrompt = systemPrompt,
                    messages = messages,
                    tools = tools,
                    onEvent = onEvent
                )
                ProviderKind.OPENAI_RESPONSES -> streamOpenAiResponses(
                    endpointUrl = resolveOpenAiResponsesUrl(rawBase),
                    modelId = modelId,
                    apiKey = apiKey,
                    systemPrompt = systemPrompt,
                    messages = messages,
                    tools = tools,
                    reasoningEffort = reasoningEffort,
                    onEvent = onEvent
                )
                ProviderKind.OPENAI -> streamOpenAi(
                    endpointUrl = resolveOpenAiChatUrl(rawBase),
                    baseUrl = rawBase,
                    modelId = modelId,
                    apiKey = apiKey,
                    systemPrompt = systemPrompt,
                    messages = messages,
                    tools = tools,
                    reasoningEffort = reasoningEffort,
                    onEvent = onEvent
                )
            }
        } catch (t: SocketTimeoutException) {
            error("Request timed out talking to ${provider.name} ($rawBase). Check your network/VPN or try a faster model.")
        } catch (t: UnknownHostException) {
            error("Cannot reach ${provider.name} ($rawBase). Check internet connection or verify the endpoint URL.")
        }
    }

    private suspend fun streamOpenAi(
        endpointUrl: String,
        baseUrl: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        messages: List<WireMessage>,
        tools: List<WireToolDef>,
        reasoningEffort: ReasoningEffort = ReasoningEffort.AUTO,
        onEvent: suspend (LlmStreamEvent) -> Unit
    ): LlmTurnResult {
        val payload = buildJsonObject {
            put("model", modelId)
            put("stream", true)
            if (reasoningEffort != ReasoningEffort.AUTO &&
                (baseUrl.contains("openai.com", true) || baseUrl.contains("openrouter.ai", true))
            ) {
                put("reasoning_effort", reasoningEffort.name.lowercase())
            }
            put("messages", buildJsonArray {
                if (systemPrompt.isNotBlank()) {
                    add(buildJsonObject {
                        put("role", "system")
                        put("content", systemPrompt)
                    })
                }
                for (m in messages) {
                    add(buildJsonObject {
                        put("role", m.role)
                        when {
                            m.role == "tool" -> {
                                put("tool_call_id", m.toolCallId ?: "")
                                if (!m.toolName.isNullOrBlank()) put("name", m.toolName)
                                put("content", m.content ?: "")
                            }
                            m.role == "assistant" && m.toolCalls.isNotEmpty() -> {
                                put("content", m.content ?: "")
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
                            m.images.isNotEmpty() && m.role == "user" -> {
                                put("content", buildJsonArray {
                                    add(buildJsonObject {
                                        put("type", "text")
                                        put("text", m.content ?: "")
                                    })
                                    for (img in m.images) {
                                        add(buildJsonObject {
                                            put("type", "image_url")
                                            put("image_url", buildJsonObject {
                                                put("url", "data:${img.mimeType};base64,${img.base64Data}")
                                            })
                                        })
                                    }
                                })
                            }
                            else -> put("content", m.content ?: "")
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
                put("tool_choice", "auto")
            }
        }

        val reqBuilder = Request.Builder()
            .url(endpointUrl)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream, application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))

        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }
        if (baseUrl.contains("openrouter.ai", ignoreCase = true)) {
            reqBuilder.header("HTTP-Referer", "https://kobrix.code")
            reqBuilder.header("X-Title", "Kobrix Code")
        }

        val textAcc = StringBuilder()
        val thinkAcc = StringBuilder()
        val rawFallback = StringBuilder()
        val toolBuilders = linkedMapOf<Int, Triple<StringBuilder, StringBuilder, StringBuilder>>()
        var inTok = 0
        var outTok = 0
        var sawSse = false

        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty()
                error("HTTP ${resp.code} from $endpointUrl: ${extractHttpErrorMessage(errBody)}")
            }
            val reader: BufferedReader = resp.body?.charStream()?.buffered() ?: error("Empty response stream")
            while (true) {
                val line = reader.readLine() ?: break
                if (!sawSse && rawFallback.length < 32_768) {
                    rawFallback.appendLine(line)
                }
                if (!line.startsWith("data:")) continue
                sawSse = true
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]") break
                if (data.isEmpty()) continue

                val obj = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
                obj["error"]?.let { errEl ->
                    val errMsg = errEl.jsonObject["message"]?.jsonPrimitive?.contentOrNull ?: errEl.toString()
                    error(errMsg)
                }
                obj["usage"]?.jsonObject?.let { u ->
                    inTok = u["prompt_tokens"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: inTok
                    outTok = u["completion_tokens"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: outTok
                }
                val choices = obj["choices"]?.jsonArray ?: continue
                val firstChoice = choices.firstOrNull()?.jsonObject ?: continue
                val delta = firstChoice["delta"]?.jsonObject ?: firstChoice["message"]?.jsonObject ?: continue

                val reasoningChunk = delta["reasoning_content"]?.jsonPrimitive?.contentOrNull
                    ?: delta["reasoning"]?.jsonPrimitive?.contentOrNull
                if (!reasoningChunk.isNullOrEmpty()) {
                    thinkAcc.append(reasoningChunk)
                    onEvent(LlmStreamEvent.ThinkingDelta(reasoningChunk))
                }
                delta["content"]?.jsonPrimitive?.contentOrNull?.let { c ->
                    if (c.isNotEmpty()) {
                        textAcc.append(c)
                        onEvent(LlmStreamEvent.TextDelta(c))
                    }
                }
                delta["tool_calls"]?.jsonArray?.forEach { tcEl ->
                    val tc = tcEl.jsonObject
                    val idx = tc["index"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
                    val entry = toolBuilders.getOrPut(idx) {
                        Triple(StringBuilder(), StringBuilder(), StringBuilder())
                    }
                    tc["id"]?.jsonPrimitive?.contentOrNull?.let { entry.first.append(it) }
                    tc["function"]?.jsonObject?.let { fn ->
                        fn["name"]?.jsonPrimitive?.contentOrNull?.let { entry.second.append(it) }
                        fn["arguments"]?.jsonPrimitive?.contentOrNull?.let { entry.third.append(it) }
                    }
                }
            }
        }

        // Non-streaming JSON fallback for custom proxies that ignore stream=true
        if (!sawSse && rawFallback.isNotBlank()) {
            val obj = runCatching { json.parseToJsonElement(rawFallback.toString().trim()).jsonObject }.getOrNull()
            if (obj != null) {
                obj["error"]?.let { errEl ->
                    error(errEl.jsonObject["message"]?.jsonPrimitive?.contentOrNull ?: errEl.toString())
                }
                val msg = obj["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")?.jsonObject
                if (msg != null) {
                    val r = msg["reasoning_content"]?.jsonPrimitive?.contentOrNull
                        ?: msg["reasoning"]?.jsonPrimitive?.contentOrNull
                    if (!r.isNullOrEmpty()) {
                        thinkAcc.append(r)
                        onEvent(LlmStreamEvent.ThinkingDelta(r))
                    }
                    msg["content"]?.jsonPrimitive?.contentOrNull?.let { c ->
                        if (c.isNotEmpty()) {
                            textAcc.append(c)
                            onEvent(LlmStreamEvent.TextDelta(c))
                        }
                    }
                    msg["tool_calls"]?.jsonArray?.forEachIndexed { i, tcEl ->
                        val tc = tcEl.jsonObject
                        val fn = tc["function"]?.jsonObject ?: return@forEachIndexed
                        val entry = toolBuilders.getOrPut(i) { Triple(StringBuilder(), StringBuilder(), StringBuilder()) }
                        tc["id"]?.jsonPrimitive?.contentOrNull?.let { entry.first.append(it) }
                        fn["name"]?.jsonPrimitive?.contentOrNull?.let { entry.second.append(it) }
                        fn["arguments"]?.jsonPrimitive?.contentOrNull?.let { entry.third.append(it) }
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

    private suspend fun streamOpenAiResponses(
        endpointUrl: String,
        modelId: String,
        apiKey: String,
        systemPrompt: String,
        messages: List<WireMessage>,
        tools: List<WireToolDef>,
        reasoningEffort: ReasoningEffort = ReasoningEffort.AUTO,
        onEvent: suspend (LlmStreamEvent) -> Unit
    ): LlmTurnResult {
        val inputItems = buildJsonArray {
            for (m in messages) {
                when {
                    m.role == "tool" -> {
                        add(buildJsonObject {
                            put("type", "function_call_output")
                            put("call_id", m.toolCallId ?: "")
                            put("output", m.content ?: "")
                        })
                    }
                    m.role == "assistant" && m.toolCalls.isNotEmpty() -> {
                        if (!m.content.isNullOrBlank()) {
                            add(buildJsonObject {
                                put("role", "assistant")
                                put("content", m.content)
                            })
                        }
                        for (tc in m.toolCalls) {
                            add(buildJsonObject {
                                put("type", "function_call")
                                put("call_id", tc.id)
                                put("name", tc.name)
                                put("arguments", tc.argumentsJson)
                            })
                        }
                    }
                    m.images.isNotEmpty() && m.role == "user" -> {
                        add(buildJsonObject {
                            put("role", "user")
                            put("content", buildJsonArray {
                                add(buildJsonObject {
                                    put("type", "input_text")
                                    put("text", m.content ?: "")
                                })
                                for (img in m.images) {
                                    add(buildJsonObject {
                                        put("type", "input_image")
                                        put("image_url", "data:${img.mimeType};base64,${img.base64Data}")
                                    })
                                }
                            })
                        })
                    }
                    else -> {
                        add(buildJsonObject {
                            put("role", m.role)
                            put("content", m.content ?: "")
                        })
                    }
                }
            }
        }
        val payload = buildJsonObject {
            put("model", modelId)
            put("stream", true)
            if (reasoningEffort != ReasoningEffort.AUTO) {
                put("reasoning", buildJsonObject { put("effort", reasoningEffort.name.lowercase()) })
            }
            if (systemPrompt.isNotBlank()) put("instructions", systemPrompt)
            put("input", inputItems)
            if (tools.isNotEmpty()) {
                put("tools", buildJsonArray {
                    for (t in tools) {
                        add(buildJsonObject {
                            put("type", "function")
                            put("name", t.name)
                            put("description", t.description)
                            put("parameters", t.parametersSchema)
                        })
                    }
                })
            }
        }

        val reqBuilder = Request.Builder()
            .url(endpointUrl)
            .header("Content-Type", "application/json")
            .header("Accept", "text/event-stream, application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
        if (apiKey.isNotBlank()) reqBuilder.header("Authorization", "Bearer $apiKey")

        val textAcc = StringBuilder()
        val thinkAcc = StringBuilder()
        val callBuilders = linkedMapOf<String, Triple<String, String, StringBuilder>>()
        var inTok = 0
        var outTok = 0

        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty()
                error("HTTP ${resp.code} from $endpointUrl: ${extractHttpErrorMessage(errBody)}")
            }
            val reader = resp.body?.charStream()?.buffered() ?: error("Empty response stream")
            while (true) {
                val line = reader.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                if (data == "[DONE]" || data.isEmpty()) continue
                val obj = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
                when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                    "response.output_text.delta" -> {
                        val d = obj["delta"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (d.isNotEmpty()) {
                            textAcc.append(d)
                            onEvent(LlmStreamEvent.TextDelta(d))
                        }
                    }
                    "response.reasoning_summary_text.delta", "response.reasoning.delta" -> {
                        val d = obj["delta"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        if (d.isNotEmpty()) {
                            thinkAcc.append(d)
                            onEvent(LlmStreamEvent.ThinkingDelta(d))
                        }
                    }
                    "response.output_item.added" -> {
                        val item = obj["item"]?.jsonObject
                        if (item?.get("type")?.jsonPrimitive?.contentOrNull == "function_call") {
                            val itemId = item["id"]?.jsonPrimitive?.contentOrNull ?: "fc_${callBuilders.size}"
                            val callId = item["call_id"]?.jsonPrimitive?.contentOrNull ?: itemId
                            val name = item["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            callBuilders[itemId] = Triple(callId, name, StringBuilder())
                        }
                    }
                    "response.function_call_arguments.delta" -> {
                        val itemId = obj["item_id"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val d = obj["delta"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        callBuilders[itemId]?.third?.append(d)
                    }
                    "response.completed" -> {
                        obj["response"]?.jsonObject?.get("usage")?.jsonObject?.let { u ->
                            inTok = u["input_tokens"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: inTok
                            outTok = u["output_tokens"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: outTok
                        }
                    }
                    "error" -> {
                        val msg = obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull ?: data
                        error(msg)
                    }
                }
            }
        }

        val parsedCalls = callBuilders.values.map { (cid, name, sb) ->
            LlmToolCall(id = cid, name = name, argumentsJson = sb.toString().ifBlank { "{}" })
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
        endpointUrl: String,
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
            if (systemPrompt.isNotBlank()) put("system", systemPrompt)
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
                    } else if (m.images.isNotEmpty() && m.role == "user") {
                        add(buildJsonObject {
                            put("role", "user")
                            put("content", buildJsonArray {
                                for (img in m.images) {
                                    add(buildJsonObject {
                                        put("type", "image")
                                        put("source", buildJsonObject {
                                            put("type", "base64")
                                            put("media_type", img.mimeType)
                                            put("data", img.base64Data)
                                        })
                                    })
                                }
                                add(buildJsonObject {
                                    put("type", "text")
                                    put("text", m.content ?: "")
                                })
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
            .url(endpointUrl)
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
                val errBody = resp.body?.string().orEmpty()
                error("HTTP ${resp.code} from $endpointUrl: ${extractHttpErrorMessage(errBody)}")
            }
            val reader = resp.body?.charStream()?.buffered() ?: error("Empty response stream")
            while (true) {
                val line = reader.readLine() ?: break
                if (!line.startsWith("data:")) continue
                val data = line.removePrefix("data:").trim()
                val obj = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
                when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                    "error" -> {
                        val msg = obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull ?: data
                        error(msg)
                    }
                    "message_start" -> {
                        inTok = obj["message"]?.jsonObject?.get("usage")?.jsonObject?.get("input_tokens")?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: inTok
                    }
                    "message_delta" -> {
                        outTok = obj["usage"]?.jsonObject?.get("output_tokens")?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: outTok
                    }
                    "content_block_start" -> {
                        val idx = obj["index"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
                        val cb = obj["content_block"]?.jsonObject
                        if (cb?.get("type")?.jsonPrimitive?.contentOrNull == "tool_use") {
                            val id = cb["id"]?.jsonPrimitive?.contentOrNull ?: "tool_$idx"
                            val name = cb["name"]?.jsonPrimitive?.contentOrNull ?: ""
                            activeTools[idx] = Triple(id, name, StringBuilder())
                        }
                    }
                    "content_block_delta" -> {
                        val idx = obj["index"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
                        val delta = obj["delta"]?.jsonObject ?: continue
                        when (delta["type"]?.jsonPrimitive?.contentOrNull) {
                            "text_delta" -> {
                                val t = delta["text"]?.jsonPrimitive?.contentOrNull ?: ""
                                textAcc.append(t)
                                onEvent(LlmStreamEvent.TextDelta(t))
                            }
                            "thinking_delta" -> {
                                val th = delta["thinking"]?.jsonPrimitive?.contentOrNull ?: ""
                                thinkAcc.append(th)
                                onEvent(LlmStreamEvent.ThinkingDelta(th))
                            }
                            "input_json_delta" -> {
                                val partial = delta["partial_json"]?.jsonPrimitive?.contentOrNull ?: ""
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

    private fun extractHttpErrorMessage(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return "Empty error response"
        val parsed = runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull()
        val msg = parsed?.get("error")?.let { err ->
            if (err is JsonObject) err["message"]?.jsonPrimitive?.contentOrNull else err.jsonPrimitive.contentOrNull
        } ?: parsed?.get("message")?.jsonPrimitive?.contentOrNull
            ?: parsed?.get("detail")?.jsonPrimitive?.contentOrNull
        return (msg ?: trimmed).take(300)
    }

    companion object {
        fun resolveOpenAiChatUrl(rawBase: String): String {
            val clean = rawBase.trim().trimEnd('/')
            if (clean.endsWith("/chat/completions") || clean.endsWith("/responses") || clean.endsWith("/completions")) {
                return clean
            }
            val path = runCatching { URI(clean).path.orEmpty().trimEnd('/') }.getOrDefault("")
            return if (path.isEmpty()) "$clean/v1/chat/completions" else "$clean/chat/completions"
        }

        fun resolveOpenAiResponsesUrl(rawBase: String): String {
            val clean = rawBase.trim().trimEnd('/')
            if (clean.endsWith("/responses")) return clean
            val trimmed = clean.removeSuffix("/chat/completions").trimEnd('/')
            val path = runCatching { URI(trimmed).path.orEmpty().trimEnd('/') }.getOrDefault("")
            return if (path.isEmpty()) "$trimmed/v1/responses" else "$trimmed/responses"
        }

        fun resolveAnthropicMessagesUrl(rawBase: String): String {
            val clean = rawBase.trim().trimEnd('/')
            if (clean.endsWith("/messages")) return clean
            val path = runCatching { URI(clean).path.orEmpty().trimEnd('/') }.getOrDefault("")
            return if (path.isEmpty()) "$clean/v1/messages" else "$clean/messages"
        }

        fun resolveModelsUrl(rawBase: String): String {
            return resolveModelsCandidateUrls(rawBase).first()
        }

        fun resolveModelsCandidateUrls(rawBase: String): List<String> {
            var clean = rawBase.trim().trimEnd('/')
            clean = clean
                .removeSuffix("/chat/completions")
                .removeSuffix("/responses")
                .removeSuffix("/completions")
                .removeSuffix("/messages")
                .trimEnd('/')
            if (clean.endsWith("/models")) return listOf(clean)
            val path = runCatching { URI(clean).path.orEmpty().trimEnd('/') }.getOrDefault("")
            val candidates = linkedSetOf<String>()
            if (path.isEmpty()) {
                candidates.add("$clean/v1/models")
                candidates.add("$clean/models")
            } else {
                candidates.add("$clean/models")
                if (!path.endsWith("/v1")) {
                    candidates.add("$clean/v1/models")
                }
            }
            return candidates.toList()
        }
    }
}
