package com.kobrix.code.engine.opencode

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * Parses OpenCode-compatible configuration files (`opencode.json`, `opencode.jsonc`,
 * `.opencode/opencode.json`, `kobrix.json`, `kobrix.jsonc`, `.kobrix/config.json`).
 */
object OpenCodeConfigParser {

    private val json = Json { ignoreUnknownKeys = true }

    private val candidateFiles = listOf(
        ".kobrix/config.json",
        "kobrix.json",
        "kobrix.jsonc",
        "opencode.json",
        "opencode.jsonc",
        ".opencode/opencode.json",
        ".opencode/opencode.jsonc"
    )

    fun loadFromWorkspace(workspaceDir: File): OpenCodeConfig {
        for (rel in candidateFiles) {
            val file = File(workspaceDir, rel)
            if (file.isFile) {
                val parsed = runCatching { parse(file.readText(), rel) }.getOrNull()
                if (parsed != null) return parsed
            }
        }
        return OpenCodeConfig()
    }

    fun parse(rawContent: String, sourcePath: String? = null): OpenCodeConfig {
        val clean = stripJsonComments(rawContent)
        val root = json.parseToJsonElement(clean).jsonObject

        val model = root["model"]?.jsonPrimitive?.contentOrNull
        val smallModel = root["small_model"]?.jsonPrimitive?.contentOrNull
            ?: root["smallModel"]?.jsonPrimitive?.contentOrNull

        val instructions = when (val el = root["instructions"]) {
            is JsonArray -> el.mapNotNull { it.jsonPrimitive.contentOrNull }
            else -> listOfNotNull(el?.jsonPrimitive?.contentOrNull)
        }

        val mcpServers = parseMcpEntries(root)
        val permissions = parseStringMap(root["permission"] as? JsonObject)
        val customAgents = parseAgentPrompts(root["agent"] as? JsonObject)

        return OpenCodeConfig(
            sourcePath = sourcePath,
            model = model,
            smallModel = smallModel,
            instructions = instructions,
            mcpServers = mcpServers,
            permissions = permissions,
            customAgentPrompts = customAgents
        )
    }

    private fun parseMcpEntries(root: JsonObject): List<OpenCodeMcpEntry> {
        val obj = (root["mcp"] as? JsonObject)
            ?: (root["mcpServers"] as? JsonObject)
            ?: (root["servers"] as? JsonObject)
            ?: return emptyList()

        return obj.entries.mapNotNull { (name, el) ->
            val entry = el as? JsonObject ?: return@mapNotNull null
            val type = entry["type"]?.jsonPrimitive?.contentOrNull ?: "remote"
            val url = entry["url"]?.jsonPrimitive?.contentOrNull
                ?: entry["serverUrl"]?.jsonPrimitive?.contentOrNull
            val cmd = runCatching {
                entry["command"]?.jsonArray?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
            }.getOrDefault(emptyList())
            val enabled = entry["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
            OpenCodeMcpEntry(
                name = name,
                type = type,
                url = url,
                command = cmd,
                enabled = enabled
            )
        }
    }

    private fun parseStringMap(obj: JsonObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val out = linkedMapOf<String, String>()
        obj.forEach { (k, v) ->
            runCatching { v.jsonPrimitive.contentOrNull }.getOrNull()?.let { out[k] = it }
        }
        return out
    }

    private fun parseAgentPrompts(obj: JsonObject?): Map<String, String> {
        if (obj == null) return emptyMap()
        val out = linkedMapOf<String, String>()
        obj.forEach { (k, v) ->
            val agentObj = v as? JsonObject ?: return@forEach
            val prompt = agentObj["prompt"]?.jsonPrimitive?.contentOrNull
            if (!prompt.isNullOrBlank()) {
                out[k] = prompt
            }
        }
        return out
    }

    fun stripJsonComments(input: String): String {
        val sb = StringBuilder(input.length)
        var inString = false
        var escaped = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            val next = if (i + 1 < input.length) input[i + 1] else '\u0000'
            if (inString) {
                sb.append(c)
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
                i++
            } else if (c == '"') {
                inString = true
                sb.append(c)
                i++
            } else if (c == '/' && next == '/') {
                i += 2
                while (i < input.length && input[i] != '\n') i++
            } else if (c == '/' && next == '*') {
                i += 2
                while (i + 1 < input.length && !(input[i] == '*' && input[i + 1] == '/')) i++
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }
}
