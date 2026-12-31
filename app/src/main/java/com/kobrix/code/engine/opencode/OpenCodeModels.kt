package com.kobrix.code.engine.opencode

import kotlinx.serialization.Serializable

/**
 * OpenCode / EnumaElish compatible protocol models implemented natively in Kotlin.
 * Shared by both the in-process [OpenCodeEngine] and remote `:4096` Bridge servers.
 */
@Serializable
data class OpenCodeServerInfo(
    val version: String = "1.4.0-kobrix",
    val engine: String = "kobrix-opencode-kotlin",
    val runtime: String = "android-jvm",
    val bootstrapReady: Boolean = false,
    val glibcReady: Boolean = false,
    val prootReady: Boolean = false,
    val bridgePort: Int = 4096,
    val supportedTools: List<String> = DEFAULT_TOOL_NAMES
) {
    companion object {
        val DEFAULT_TOOL_NAMES = listOf(
            "bash",
            "read",
            "write",
            "edit",
            "glob",
            "grep",
            "list",
            "todowrite",
            "skill"
        )
    }
}

@Serializable
data class OpenCodeSession(
    val id: String,
    val title: String,
    val directory: String,
    val parentId: String? = null,
    val model: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class OpenCodePart(
    val id: String,
    val type: String, // "text" | "reasoning" | "tool" | "patch" | "step-finish"
    val text: String = "",
    val toolName: String? = null,
    val toolCallId: String? = null,
    val state: String? = null, // "pending" | "running" | "completed" | "error"
    val inputJson: String? = null,
    val output: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class OpenCodeMessage(
    val id: String,
    val sessionId: String,
    val role: String, // "user" | "assistant" | "system"
    val parts: List<OpenCodePart> = emptyList(),
    val model: String? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class OpenCodeEvent(
    val type: String,
    val sessionId: String? = null,
    val messageId: String? = null,
    val partId: String? = null,
    val delta: String? = null,
    val toolName: String? = null,
    val status: String? = null,
    val error: String? = null,
    val timestampMs: Long = System.currentTimeMillis()
) {
    companion object {
        const val SESSION_CREATED = "session.created"
        const val SESSION_UPDATED = "session.updated"
        const val SESSION_IDLE = "session.idle"
        const val MESSAGE_PART_DELTA = "message.part.delta"
        const val TOOL_STARTED = "tool.started"
        const val TOOL_COMPLETED = "tool.completed"
        const val ERROR = "error"
    }
}

@Serializable
data class OpenCodeMcpEntry(
    val name: String,
    val type: String = "remote",
    val url: String? = null,
    val command: List<String> = emptyList(),
    val enabled: Boolean = true
)

@Serializable
data class OpenCodeConfig(
    val sourcePath: String? = null,
    val model: String? = null,
    val smallModel: String? = null,
    val instructions: List<String> = emptyList(),
    val mcpServers: List<OpenCodeMcpEntry> = emptyList(),
    val permissions: Map<String, String> = emptyMap(),
    val customAgentPrompts: Map<String, String> = emptyMap()
) {
    fun splitModel(): Pair<String?, String?> {
        val raw = model?.trim()?.takeIf { it.isNotEmpty() } ?: return null to null
        val slash = raw.indexOf('/')
        return if (slash > 0 && slash < raw.lastIndex) {
            raw.substring(0, slash) to raw.substring(slash + 1)
        } else {
            null to raw
        }
    }
}

data class OpenCodeToolResult(
    val toolName: String,
    val ok: Boolean,
    val output: String
)
