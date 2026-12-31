package com.kobrix.code.engine.core

import java.io.File

/**
 * Saves oversized tool outputs to `<workspace>/.kobrix/outputs/` and returns a compact
 * head + tail preview so large shell/file outputs never blow up context or stop the agent loop.
 */
object KobrixOutputTruncator {

    private const val MAX_INLINE_CHARS = 6_000
    private const val HEAD_CHARS = 3_800
    private const val TAIL_CHARS = 1_600

    fun truncate(raw: String, toolName: String, workspaceDir: File): String {
        if (raw.length <= MAX_INLINE_CHARS) return raw
        val safeTool = toolName.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
        val outDir = File(workspaceDir, ".kobrix/outputs").apply { mkdirs() }
        val file = File(outDir, "$safeTool-${System.currentTimeMillis()}.log")
        val savedNote = runCatching {
            file.writeText(raw)
            ".kobrix/outputs/${file.name}"
        }.getOrNull()

        val head = raw.take(HEAD_CHARS)
        val tail = raw.takeLast(TAIL_CHARS)
        val omitted = raw.length - HEAD_CHARS - TAIL_CHARS
        return buildString {
            append(head)
            append("\n\n... [$omitted chars omitted for context safety")
            if (savedNote != null) append(" · full output saved to $savedNote")
            append("] ...\n\n")
            append(tail)
        }
    }
}
