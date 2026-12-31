package com.kobrix.code.engine.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

@Serializable
data class ExecutionEvent(
    val timestampMs: Long = System.currentTimeMillis(),
    val phase: String, // "agent" | "tool" | "error" | "verification"
    val toolName: String? = null,
    val ok: Boolean = true,
    val durationMs: Long = 0L,
    val retryCount: Int = 0,
    val errorCategory: String? = null,
    val tokenDelta: Int = 0,
    val summary: String = ""
)

@Serializable
data class ObservabilitySnapshot(
    val totalEvents: Int,
    val toolCalls: Int,
    val failedCalls: Int,
    val totalDurationMs: Long,
    val totalTokens: Int
)

/**
 * Lightweight, secret-safe ring buffer for execution observability and diagnostics.
 */
class AgentObservability(private val maxEvents: Int = 250) {

    private val buffer = ArrayDeque<ExecutionEvent>(maxEvents)
    private val lock = Any()

    private val _events = MutableStateFlow<List<ExecutionEvent>>(emptyList())
    val events: StateFlow<List<ExecutionEvent>> = _events.asStateFlow()

    fun record(event: ExecutionEvent) {
        val sanitized = event.copy(summary = redactSecrets(event.summary).take(300))
        synchronized(lock) {
            if (buffer.size >= maxEvents) buffer.removeFirst()
            buffer.addLast(sanitized)
            _events.value = buffer.toList()
        }
    }

    fun snapshot(): ObservabilitySnapshot = synchronized(lock) {
        val tools = buffer.filter { it.phase == "tool" }
        ObservabilitySnapshot(
            totalEvents = buffer.size,
            toolCalls = tools.size,
            failedCalls = tools.count { !it.ok },
            totalDurationMs = tools.sumOf { it.durationMs },
            totalTokens = buffer.sumOf { it.tokenDelta }
        )
    }

    fun clear() = synchronized(lock) {
        buffer.clear()
        _events.value = emptyList()
    }

    companion object {
        private val SECRET_PATTERNS = listOf(
            Regex("""sk-[A-Za-z0-9_-]{12,}"""),
            Regex("""ghp_[A-Za-z0-9]{16,}"""),
            Regex("""gho_[A-Za-z0-9]{16,}"""),
            Regex("""AIza[0-9A-Za-z_-]{20,}"""),
            Regex("""Bearer\s+[A-Za-z0-9._-]{12,}""", RegexOption.IGNORE_CASE)
        )

        fun redactSecrets(text: String): String {
            var out = text
            SECRET_PATTERNS.forEach { rx ->
                out = rx.replace(out, "[REDACTED]")
            }
            return out
        }
    }
}
