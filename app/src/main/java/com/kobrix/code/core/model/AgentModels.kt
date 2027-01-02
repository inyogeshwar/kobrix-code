package com.kobrix.code.core.model

import kotlinx.serialization.Serializable

enum class AgentMode(val label: String, val badge: String, val description: String) {
    PLAN("Plan", "PLAN", "Read-only exploration, architecture & task planning"),
    AGENT("Build", "BUILD", "Full autonomous read, write, patch, shell & subagents"),
    DEBUG("Debug", "DEBUG", "Systematic root-cause diagnosis, logs & surgical fixes"),
    VERIFY("Test", "TEST", "Inspect diffs, run tests & audit before shipping")
}

enum class ReasoningEffort(val label: String, val recommended: Boolean = false) {
    AUTO("Auto", recommended = true),
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

enum class MascotState {
    IDLE, THINKING, CODING, CELEBRATING
}

enum class AccentPreset(val label: String) {
    CRIMSON_ROSE("Crimson Rose"),
    WARM_TERRACOTTA("Warm Terracotta"),
    OCEAN_INDIGO("Ocean Indigo")
}

enum class ProviderKind {
    OPENAI, OPENAI_RESPONSES, ANTHROPIC
}

@Serializable
data class AiModelSpec(
    val id: String,
    val displayName: String,
    val contextWindow: Int,
    val supportsReasoning: Boolean,
    val inputPricePer1M: Double,
    val outputPricePer1M: Double,
    val cacheReadPricePer1M: Double,
    val cacheWritePricePer1M: Double,
    val maxOutputTokens: Int
) {
    val isFree: Boolean
        get() = FREE_MODEL_REGEX.containsMatchIn(id) || FREE_MODEL_REGEX.containsMatchIn(displayName)
}

private val FREE_MODEL_REGEX = Regex("(?i)(?:^|[:\\-_\\s(/])free(?:$|[\\-_\\s)/])")

@Serializable
data class AiProviderSpec(
    val id: String,
    val name: String,
    val kind: String,
    val api: String,
    val env: String,
    val models: List<AiModelSpec>
) {
    val providerKind: ProviderKind
        get() = when {
            kind.equals("anthropic", ignoreCase = true) -> ProviderKind.ANTHROPIC
            kind.equals("responses", ignoreCase = true) || kind.equals("openai-responses", ignoreCase = true) -> ProviderKind.OPENAI_RESPONSES
            else -> ProviderKind.OPENAI
        }
}

@Serializable
data class ConfiguredProviderEntry(
    val id: String,
    val name: String,
    val baseUrl: String,
    val kind: String = "openai",
    val isCustom: Boolean = false,
    val enabled: Boolean = true,
    val fetchedModels: List<AiModelSpec> = emptyList(),
    val customModelsCsv: String = ""
)

enum class ToolStatus {
    RUNNING, AWAITING_APPROVAL, SUCCESS, REJECTED, ERROR
}

@Serializable
data class DiffStats(
    val filePath: String,
    val addedLines: Int,
    val removedLines: Int,
    val previewLines: List<String>,
    val canRevert: Boolean = false,
    val reverted: Boolean = false
)

@Serializable
data class ToolExecutionItem(
    val id: String,
    val toolName: String,
    val summary: String,
    val argumentsPreview: String,
    val outputPreview: String = "",
    val status: ToolStatus = ToolStatus.RUNNING,
    val durationMs: Long = 0L,
    val diff: DiffStats? = null
)

data class PendingApproval(
    val id: String,
    val toolName: String,
    val commandOrPath: String,
    val reason: String
)

data class PendingQuestion(
    val id: String,
    val question: String,
    val options: List<String> = emptyList()
)

enum class MessageRole {
    USER, ASSISTANT, SYSTEM
}

@Serializable
data class ChatMessageUi(
    val id: String,
    val role: MessageRole,
    val text: String,
    val thinking: String = "",
    val thinkingDurationMs: Long = 0L,
    val toolExecutions: List<ToolExecutionItem> = emptyList(),
    val isStreaming: Boolean = false,
    val tokensUsed: TokenUsage? = null,
    val modelTag: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
data class TokenUsage(
    val inputTokens: Int = 0,
    val outputTokens: Int = 0
)

@Serializable
data class ChatSessionSummary(
    val id: String,
    val title: String,
    val workspaceName: String,
    val folderPath: String,
    val engineLabel: String = "kobrix",
    val modelId: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val isLiveCli: Boolean = true
)

@Serializable
data class BrowserLoginCredential(
    val id: String,
    val domain: String,
    val username: String,
    val password: String
)

data class BrowserTabState(
    val id: String,
    val title: String = "New Tab",
    val url: String = "kobrix://newtab",
    val isDesktop: Boolean = false,
    val isIncognito: Boolean = false,
    val isAgent: Boolean = false,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

@Serializable
data class BrowserHistoryEntry(
    val id: String,
    val title: String,
    val url: String,
    val visitedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class BrowserBookmark(
    val id: String,
    val title: String,
    val url: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class BrowserDownloadItem(
    val id: String,
    val fileName: String,
    val url: String,
    val filePath: String,
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val status: String = "Completed",
    val downloadedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class BrowserExtensionItem(
    val id: String,
    val name: String,
    val description: String,
    val version: String = "1.0",
    val enabled: Boolean = false,
    val isBuiltIn: Boolean = false,
    val scriptJs: String = "",
    val unpackedDirPath: String = ""
)

@Serializable
data class McpToolInfo(
    val name: String,
    val description: String = ""
)

@Serializable
data class McpServerConfig(
    val id: String,
    val name: String,
    val url: String,
    val description: String,
    val enabled: Boolean = true,
    val authHeader: String = "",
    val lastStatus: String = "Idle",
    val discoveredTools: List<String> = emptyList(),
    val toolSchemas: List<McpToolInfo> = emptyList()
)

enum class AgentStepStatus(val symbol: String) {
    PENDING("○"),
    IN_PROGRESS("◐"),
    DONE("✓"),
    SKIPPED("—"),
    FAILED("✕")
}

@Serializable
data class AgentStepItem(
    val title: String,
    val status: AgentStepStatus = AgentStepStatus.PENDING
)

enum class SubagentStatus {
    RUNNING, DONE, ERROR, KILLED
}

@Serializable
data class SubagentState(
    val id: String,
    val typeName: String,
    val role: String,
    val status: SubagentStatus = SubagentStatus.RUNNING,
    val summary: String = "",
    val output: String = "",
    val startedAtMs: Long = System.currentTimeMillis(),
    val finishedAtMs: Long? = null
)

data class ToolchainItem(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: String,
    val installed: Boolean = false,
    val installing: Boolean = false,
    val currentStep: Int = 0,
    val totalSteps: Int = 0,
    val stepTitle: String = "",
    val statusMessage: String = "Ready to install"
)

data class WorkspaceFileNode(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val modifiedMs: Long
)

data class TerminalLine(
    val id: String,
    val text: String,
    val isCommand: Boolean = false,
    val isError: Boolean = false
)
