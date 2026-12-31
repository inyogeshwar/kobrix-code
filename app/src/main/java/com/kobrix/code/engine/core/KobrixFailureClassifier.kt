package com.kobrix.code.engine.core

import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

enum class KobrixFailureKind {
    RATE_LIMIT, NO_CREDIT, AUTH, SERVER, NETWORK, TIMEOUT, CONTEXT, BAD_REQUEST, OTHER
}

data class KobrixClassifiedFailure(
    val kind: KobrixFailureKind,
    val code: Int?,
    val message: String,
    val cooldownMs: Long,
    val shouldFallback: Boolean
) {
    val label: String
        get() = when (kind) {
            KobrixFailureKind.RATE_LIMIT -> "rate limited"
            KobrixFailureKind.NO_CREDIT -> "out of credit"
            KobrixFailureKind.AUTH -> "key rejected"
            KobrixFailureKind.SERVER -> "server error"
            KobrixFailureKind.NETWORK -> "unreachable"
            KobrixFailureKind.TIMEOUT -> "timed out"
            KobrixFailureKind.CONTEXT -> "context too long"
            KobrixFailureKind.BAD_REQUEST -> "request rejected"
            KobrixFailureKind.OTHER -> "failed"
        }
}

/**
 * Classifies LLM/HTTP errors into actionable failure kinds with smart cooldowns
 * so Kobrix Code can retry or fail over instead of stopping prematurely.
 */
object KobrixFailureClassifier {

    private const val RATE_COOLDOWN_MS = 60_000L
    private const val QUOTA_COOLDOWN_MS = 60 * 60_000L
    private const val CREDIT_COOLDOWN_MS = 6 * 60 * 60_000L
    private const val SERVER_COOLDOWN_MS = 20_000L
    private const val NETWORK_COOLDOWN_MS = 15_000L

    fun classifyHttp(code: Int, rawMessage: String): KobrixClassifiedFailure {
        val msg = rawMessage.take(300)
        val low = msg.lowercase()
        return when {
            code == 429 -> {
                val daily = listOf("per day", "daily", "quota", "exceeded your current quota").any { it in low }
                KobrixClassifiedFailure(
                    KobrixFailureKind.RATE_LIMIT, 429, msg,
                    if (daily) QUOTA_COOLDOWN_MS else RATE_COOLDOWN_MS, true
                )
            }
            code == 402 || "insufficient credit" in low || "insufficient_quota" in low || "credit balance" in low ->
                KobrixClassifiedFailure(KobrixFailureKind.NO_CREDIT, code, msg, CREDIT_COOLDOWN_MS, true)
            code == 401 || code == 403 ->
                KobrixClassifiedFailure(KobrixFailureKind.AUTH, code, msg, 0L, true)
            code == 413 || "context length" in low || "too many tokens" in low || "maximum context" in low ->
                KobrixClassifiedFailure(KobrixFailureKind.CONTEXT, code, msg, 0L, true)
            code == 408 ->
                KobrixClassifiedFailure(KobrixFailureKind.TIMEOUT, code, msg, SERVER_COOLDOWN_MS, true)
            code >= 500 ->
                KobrixClassifiedFailure(KobrixFailureKind.SERVER, code, msg, SERVER_COOLDOWN_MS, true)
            code in 400..499 ->
                KobrixClassifiedFailure(KobrixFailureKind.BAD_REQUEST, code, msg, 0L, code == 404)
            else ->
                KobrixClassifiedFailure(KobrixFailureKind.OTHER, code, msg, 0L, false)
        }
    }

    fun classifyThrowable(e: Throwable): KobrixClassifiedFailure {
        val msg = (e.message ?: e.javaClass.simpleName).take(300)
        Regex("""HTTP\s+(\d{3})""").find(msg)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { code ->
            return classifyHttp(code, msg)
        }
        return when (e) {
            is SocketTimeoutException, is InterruptedIOException ->
                KobrixClassifiedFailure(KobrixFailureKind.TIMEOUT, null, msg, SERVER_COOLDOWN_MS, true)
            is UnknownHostException, is IOException ->
                KobrixClassifiedFailure(KobrixFailureKind.NETWORK, null, msg, NETWORK_COOLDOWN_MS, true)
            else ->
                KobrixClassifiedFailure(KobrixFailureKind.OTHER, null, msg, 0L, false)
        }
    }
}
