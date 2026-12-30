package com.kobrix.code.engine.core

import com.kobrix.code.core.model.DiffStats
import com.kobrix.code.engine.WorkspaceManager

/**
 * Applies Codex / OpenAI-style multi-file patches:
 *
 * *** Begin Patch
 * *** Add File: path/to/new.txt
 * +line1
 * *** Update File: path/to/file.kt
 * @@ optional context
 *  unchanged
 * -old
 * +new
 * *** Delete File: path/to/old.txt
 * *** End Patch
 */
object PatchApplier {

    data class PatchResult(
        val summary: String,
        val diffs: List<DiffStats>
    )

    fun apply(
        patchText: String,
        execId: String,
        workspace: WorkspaceManager,
        turnSnapshots: MutableMap<String, FileSnapshot>
    ): PatchResult {
        val normalized = patchText.replace("\r\n", "\n").lines()
        val body = normalized
            .dropWhile { !it.startsWith("*** Begin Patch") }
            .let { if (it.isEmpty()) normalized else it.drop(1) }
            .takeWhile { !it.startsWith("*** End Patch") }

        val diffs = mutableListOf<DiffStats>()
        val actions = mutableListOf<String>()
        var i = 0

        fun capture(path: String) {
            val abs = workspace.resolveSafe(path).absolutePath
            turnSnapshots.putIfAbsent(path, FileSnapshot.captureCurrent(abs, path))
        }

        while (i < body.size) {
            val line = body[i]
            when {
                line.startsWith("*** Add File:") -> {
                    val path = line.removePrefix("*** Add File:").trim()
                    i++
                    val contentLines = mutableListOf<String>()
                    while (i < body.size && !body[i].startsWith("*** ")) {
                        val l = body[i]
                        contentLines += if (l.startsWith("+")) l.substring(1) else l
                        i++
                    }
                    capture(path)
                    diffs += workspace.writeWithCheckpoint(execId, path, contentLines.joinToString("\n"))
                    actions += "Added $path"
                }
                line.startsWith("*** Delete File:") -> {
                    val path = line.removePrefix("*** Delete File:").trim()
                    i++
                    capture(path)
                    diffs += workspace.deleteWithCheckpoint(execId, path)
                    actions += "Deleted $path"
                }
                line.startsWith("*** Update File:") -> {
                    val path = line.removePrefix("*** Update File:").trim()
                    i++
                    var moveTo: String? = null
                    if (i < body.size && body[i].startsWith("*** Move to:")) {
                        moveTo = body[i].removePrefix("*** Move to:").trim()
                        i++
                    }
                    val hunkLines = mutableListOf<String>()
                    while (i < body.size && !body[i].startsWith("*** ")) {
                        hunkLines += body[i]
                        i++
                    }
                    capture(path)
                    val existing = workspace.readFile(path)
                    val updated = applyHunks(existing, hunkLines, path)
                    diffs += workspace.writeWithCheckpoint(execId, path, updated)
                    if (!moveTo.isNullOrBlank() && moveTo != path) {
                        capture(moveTo)
                        diffs += workspace.moveWithCheckpoint(execId, path, moveTo)
                        actions += "Updated & moved $path -> $moveTo"
                    } else {
                        actions += "Updated $path"
                    }
                }
                else -> i++
            }
        }

        require(actions.isNotEmpty()) {
            "Patch contained no file operations (`*** Add File:`, `*** Update File:`, `*** Delete File:`)."
        }
        return PatchResult(actions.joinToString("; "), diffs)
    }

    private fun applyHunks(existing: String, hunkLines: List<String>, path: String): String {
        val hunks = mutableListOf<Pair<List<String>, List<String>>>()
        var oldBuf = mutableListOf<String>()
        var newBuf = mutableListOf<String>()

        fun flushHunk() {
            if (oldBuf.isNotEmpty() || newBuf.isNotEmpty()) {
                hunks += oldBuf.toList() to newBuf.toList()
                oldBuf = mutableListOf()
                newBuf = mutableListOf()
            }
        }

        for (raw in hunkLines) {
            when {
                raw.startsWith("@@") -> flushHunk()
                raw.startsWith("\\ No newline") -> Unit
                raw.startsWith("-") -> oldBuf += raw.substring(1)
                raw.startsWith("+") -> newBuf += raw.substring(1)
                raw.startsWith(" ") -> {
                    val ctx = raw.substring(1)
                    oldBuf += ctx
                    newBuf += ctx
                }
                raw.isEmpty() -> {
                    oldBuf += ""
                    newBuf += ""
                }
                else -> {
                    oldBuf += raw
                    newBuf += raw
                }
            }
        }
        flushHunk()

        var srcLines = existing.replace("\r\n", "\n").lines()
        for ((idx, hunk) in hunks.withIndex()) {
            val (oldSeg, newSeg) = hunk
            if (oldSeg.isEmpty()) {
                srcLines = srcLines + newSeg
                continue
            }
            val pos = findSublistIndex(srcLines, oldSeg)
            require(pos >= 0) {
                "Patch hunk #${idx + 1} did not match $path (first expected line: '${oldSeg.firstOrNull().orEmpty()}')"
            }
            srcLines = srcLines.subList(0, pos) + newSeg + srcLines.subList(pos + oldSeg.size, srcLines.size)
        }
        return srcLines.joinToString("\n")
    }

    private fun findSublistIndex(haystack: List<String>, needle: List<String>): Int {
        if (needle.size > haystack.size) return -1
        for (start in 0..(haystack.size - needle.size)) {
            if ((needle.indices).all { j -> haystack[start + j] == needle[j] }) return start
        }
        for (start in 0..(haystack.size - needle.size)) {
            if ((needle.indices).all { j -> haystack[start + j].trimEnd() == needle[j].trimEnd() }) return start
        }
        return -1
    }
}
