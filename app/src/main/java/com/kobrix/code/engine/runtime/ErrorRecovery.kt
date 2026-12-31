package com.kobrix.code.engine.runtime

import java.util.concurrent.ConcurrentHashMap

enum class ErrorCategory {
    INVALID_ARGS,
    MISSING_FILE,
    PERMISSION_DENIED,
    TIMEOUT,
    NETWORK,
    PROVIDER_ERROR,
    CONTEXT_OVERFLOW,
    BUILD_FAILURE,
    TEST_FAILURE,
    CONFLICTING_EDIT,
    MCP_DISCONNECTED,
    PROCESS_TERMINATED,
    UNKNOWN
}

data class RecoveryPlan(
    val category: ErrorCategory,
    val shouldRetry: Boolean,
    val backoffMs: Long,
    val strategy: String,
    val askUser: Boolean = false
)

/**
 * Classifies tool and runtime failures into structured categories and prevents
 * infinite retry loops by capping repeated identical failures per tool.
 */
class ErrorRecovery(private val maxConsecutiveFailures: Int = 3) {

    private val failureCounts = ConcurrentHashMap<String, Int>()

    fun recordSuccess(toolName: String) {
        failureCounts.remove(toolName.lowercase())
    }

    fun classify(rawError: String): ErrorCategory {
        val lower = rawError.lowercase()
        return when {
            "missing required parameter" in lower || "invalid argument" in lower || "expects " in lower -> ErrorCategory.INVALID_ARGS
            "no such file" in lower || "file not found" in lower || "does not exist" in lower -> ErrorCategory.MISSING_FILE
            "permission denied" in lower || "access denied" in lower || "escapes workspace" in lower -> ErrorCategory.PERMISSION_DENIED
            "timed out" in lower || "timeout" in lower -> ErrorCategory.TIMEOUT
            "context length" in lower || "token limit" in lower || "prompt is too long" in lower -> ErrorCategory.CONTEXT_OVERFLOW
            "rate limit" in lower || "429" in lower || "quota" in lower || "503" in lower -> ErrorCategory.PROVIDER_ERROR
            "mcp" in lower && ("disconnect" in lower || "closed" in lower || "unreachable" in lower) -> ErrorCategory.MCP_DISCONNECTED
            "oldstring not found" in lower || "patch failed" in lower || "conflict" in lower -> ErrorCategory.CONFLICTING_EDIT
            "compile" in lower && ("error:" in lower || "failed" in lower) -> ErrorCategory.BUILD_FAILURE
            "assertionerror" in lower || "tests failed" in lower || "test failed" in lower -> ErrorCategory.TEST_FAILURE
            "killed" in lower || "sigterm" in lower || "sigkill" in lower || "terminated" in lower -> ErrorCategory.PROCESS_TERMINATED
            "unknown host" in lower || "connection refused" in lower || "network" in lower || "socket" in lower -> ErrorCategory.NETWORK
            else -> ErrorCategory.UNKNOWN
        }
    }

    fun planRecovery(toolName: String, rawError: String, retryPolicy: RetryPolicy = RetryPolicy()): RecoveryPlan {
        val key = toolName.lowercase()
        val count = failureCounts.merge(key, 1) { old, one -> old + one } ?: 1
        val category = classify(rawError)

        if (count >= maxConsecutiveFailures) {
            return RecoveryPlan(
                category = category,
                shouldRetry = false,
                backoffMs = 0L,
                strategy = "Stopped retrying '$toolName' after $count consecutive failures ($category). Request user guidance or pick a different tool.",
                askUser = true
            )
        }

        val retryableByPolicy = category.name in retryPolicy.retryableCategories
        val backoff = if (retryableByPolicy) retryPolicy.initialBackoffMs * (1L shl (count - 1).coerceAtMost(4)) else 0L

        return when (category) {
            ErrorCategory.INVALID_ARGS -> RecoveryPlan(category, false, 0L, "Correct the tool arguments to match the JSON schema before calling again.")
            ErrorCategory.MISSING_FILE -> RecoveryPlan(category, false, 0L, "Verify the path with list_files or find_files before reading/editing.")
            ErrorCategory.PERMISSION_DENIED -> RecoveryPlan(category, false, 0L, "Do not bypass permission boundaries; ask user for approval or use an allowed path.", askUser = true)
            ErrorCategory.CONFLICTING_EDIT -> RecoveryPlan(category, false, 0L, "Re-read the latest file contents before retrying the surgical edit.")
            ErrorCategory.CONTEXT_OVERFLOW -> RecoveryPlan(category, true, 0L, "Compact older conversation history and retry with a leaner prompt.")
            ErrorCategory.TIMEOUT -> RecoveryPlan(category, retryableByPolicy && count <= retryPolicy.maxRetries, backoff, "Run long commands as background tasks or increase timeout cautiously.")
            ErrorCategory.NETWORK, ErrorCategory.PROVIDER_ERROR, ErrorCategory.MCP_DISCONNECTED ->
                RecoveryPlan(category, retryableByPolicy && count <= retryPolicy.maxRetries, backoff, "Transient $category error; backoff ${backoff}ms and retry or switch fallback provider.")
            ErrorCategory.BUILD_FAILURE -> RecoveryPlan(category, false, 0L, "Inspect compiler diagnostics, fix the reported source lines, then re-run verification.")
            ErrorCategory.TEST_FAILURE -> RecoveryPlan(category, false, 0L, "Inspect failing assertions and stack trace, fix root cause, then re-run tests.")
            ErrorCategory.PROCESS_TERMINATED -> RecoveryPlan(category, false, 0L, "Process terminated externally; confirm whether the command should be restarted.")
            ErrorCategory.UNKNOWN -> RecoveryPlan(category, false, 0L, "Inspect full output and choose an alternate diagnostic step.")
        }
    }

    fun reset() {
        failureCounts.clear()
    }
}
