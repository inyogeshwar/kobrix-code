package com.kobrix.code.engine

import android.content.Context
import com.kobrix.code.core.model.DiffStats
import com.kobrix.code.core.model.WorkspaceFileNode
import java.io.File

class WorkspaceManager(private val context: Context) {

    private val workspacesRoot = File(context.filesDir, "workspaces").apply { mkdirs() }
    private val checkpointsRoot = File(context.filesDir, "checkpoints").apply { mkdirs() }

    var activeWorkspaceName: String = "starter-app"
        private set

    private var activeExternalRoot: File? = null

    init {
        ensureStarterWorkspace()
    }

    fun isUsingExternalFolder(): Boolean = activeExternalRoot != null

    fun activeDir(): File = activeExternalRoot ?: File(workspacesRoot, activeWorkspaceName).apply { mkdirs() }

    fun listWorkspaces(): List<String> =
        workspacesRoot.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted() ?: listOf("starter-app")

    fun switchWorkspace(name: String, externalPath: String? = null) {
        val clean = name.replace(Regex("[^a-zA-Z0-9._-]"), "-").ifBlank { "starter-app" }
        activeWorkspaceName = clean
        val extCandidate = externalPath?.trim()?.takeIf { it.startsWith("/") }?.let { File(it) }
        activeExternalRoot = if (extCandidate != null && extCandidate.exists() && extCandidate.isDirectory) {
            extCandidate.canonicalFile
        } else {
            null
        }
        activeDir()
    }

    fun copyWorkspace(fromName: String, toName: String) {
        val src = File(workspacesRoot, fromName)
        val cleanTo = toName.replace(Regex("[^a-zA-Z0-9._-]"), "-").ifBlank { return }
        val dst = File(workspacesRoot, cleanTo).apply { mkdirs() }
        if (src.exists() && src.isDirectory && src != dst) {
            src.copyRecursively(dst, overwrite = true)
        }
    }

    private fun ensureStarterWorkspace() {
        val dir = File(workspacesRoot, "starter-app")
        if (!dir.exists()) {
            dir.mkdirs()
            File(dir, "README.md").writeText(
                """
                # Starter Project (Kobrix Code)
                
                Welcome to **Kobrix Code**! Ask the AI agent to:
                - Create scripts, web apps, Python tools, or Kotlin modules here
                - Inspect and edit files with instant 1-tap diff checkpoints
                - Run shell commands directly inside this workspace
                """.trimIndent()
            )
            File(dir, "hello.py").writeText(
                """
                def greet(name: str) -> str:
                    return f"Hello from Kobrix Code, {name}!"

                if __name__ == "__main__":
                    print(greet("Developer"))
                """.trimIndent()
            )
        }
    }

    fun resolveSafe(relativePath: String): File {
        val root = activeDir().canonicalFile
        val target = File(root, relativePath.trimStart('/')).canonicalFile
        require(target.path == root.path || target.path.startsWith(root.path + File.separator)) {
            "Path escapes active workspace: $relativePath"
        }
        return target
    }

    fun listFiles(subPath: String = ""): List<WorkspaceFileNode> {
        val dir = if (subPath.isBlank()) activeDir() else resolveSafe(subPath)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val rootPath = activeDir().canonicalPath
        return dir.listFiles()
            ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            ?.map { f ->
                val rel = f.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar).replace('\\', '/')
                WorkspaceFileNode(
                    name = f.name,
                    relativePath = rel,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isFile) f.length() else 0L,
                    modifiedMs = f.lastModified()
                )
            } ?: emptyList()
    }

    fun readFile(relativePath: String): String {
        val f = resolveSafe(relativePath)
        require(f.exists() && f.isFile) { "File not found: $relativePath" }
        if (!isLikelyTextFile(f)) {
            return "[Binary file: ${f.name} (${f.length()} bytes)]"
        }
        if (f.length() > 2_000_000L) {
            return f.inputStream().bufferedReader().use { r ->
                val buf = CharArray(120_000)
                val n = r.read(buf)
                (if (n > 0) String(buf, 0, n) else "") + "\n\n[Truncated — file size ${f.length()} bytes]"
            }
        }
        return f.readText()
    }

    fun writeWithCheckpoint(checkpointId: String, relativePath: String, newContent: String): DiffStats {
        val f = resolveSafe(relativePath)
        val existed = f.exists()
        val canReadOld = existed && f.isFile && f.length() <= 512_000L && isLikelyTextFile(f)
        val oldContent = if (canReadOld) f.readText() else ""
        if (!existed || canReadOld) {
            saveCheckpoint(checkpointId, relativePath, existed, oldContent)
        }
        f.parentFile?.mkdirs()
        f.writeText(newContent)
        return computeDiff(relativePath, oldContent, newContent, canRevert = !existed || canReadOld)
    }

    fun editWithCheckpoint(
        checkpointId: String,
        relativePath: String,
        target: String,
        replacement: String
    ): DiffStats {
        val f = resolveSafe(relativePath)
        require(f.exists() && f.isFile) { "File not found: $relativePath" }
        val oldContent = f.readText()
        require(oldContent.contains(target)) { "Target snippet not found in $relativePath" }
        val newContent = oldContent.replaceFirst(target, replacement)
        saveCheckpoint(checkpointId, relativePath, existed = true, oldContent = oldContent)
        f.writeText(newContent)
        return computeDiff(relativePath, oldContent, newContent, canRevert = true)
    }

    fun editBatchWithCheckpoint(
        checkpointId: String,
        relativePath: String,
        edits: List<Pair<String, String>>
    ): DiffStats {
        val f = resolveSafe(relativePath)
        require(f.exists() && f.isFile) { "File not found: $relativePath" }
        val oldContent = f.readText()
        var working = oldContent
        edits.forEachIndexed { idx, (target, replacement) ->
            require(target.isNotEmpty()) { "Edit #${idx + 1} has empty target in $relativePath" }
            require(working.contains(target)) { "Edit #${idx + 1} target not found in $relativePath: ${target.take(80)}" }
            working = working.replaceFirst(target, replacement)
        }
        saveCheckpoint(checkpointId, relativePath, existed = true, oldContent = oldContent)
        f.writeText(working)
        return computeDiff(relativePath, oldContent, working, canRevert = true)
    }

    fun deleteWithCheckpoint(checkpointId: String, relativePath: String): DiffStats {
        val f = resolveSafe(relativePath)
        require(f.exists() && f.isFile) { "File not found: $relativePath" }
        val isSmallText = f.length() <= 512_000L && isLikelyTextFile(f)
        if (!isSmallText) {
            f.delete()
            return DiffStats(filePath = relativePath, addedLines = 0, removedLines = 0, previewLines = listOf("Deleted binary or large file (${f.name})"), canRevert = false)
        }
        val oldContent = f.readText()
        saveCheckpoint(checkpointId, relativePath, existed = true, oldContent = oldContent)
        f.delete()
        return computeDiff(relativePath, oldContent, "", canRevert = true)
    }

    private fun isLikelyTextFile(file: File): Boolean = runCatching {
        val ext = file.extension.lowercase()
        val binaryExts = setOf(
            "png", "jpg", "jpeg", "webp", "gif", "bmp", "ico",
            "mp4", "mkv", "mov", "avi", "webm", "mp3", "wav", "ogg", "m4a",
            "apk", "zip", "tar", "gz", "xz", "7z", "rar", "jar", "aar",
            "pdf", "dex", "so", "wasm", "class", "bin", "db", "sqlite", "ttf", "otf", "woff", "woff2"
        )
        if (ext in binaryExts) return false
        val sample = ByteArray(512)
        val n = file.inputStream().use { it.read(sample) }
        if (n <= 0) return true
        for (i in 0 until n) {
            if (sample[i].toInt() == 0) return false
        }
        true
    }.getOrDefault(false)

    fun moveWithCheckpoint(checkpointId: String, fromPath: String, toPath: String): DiffStats {
        val src = resolveSafe(fromPath)
        require(src.exists() && src.isFile) { "Source file not found: $fromPath" }
        val dst = resolveSafe(toPath)
        val oldSrc = src.readText()
        val dstExisted = dst.exists() && dst.isFile
        val oldDst = if (dstExisted) dst.readText() else ""
        saveCheckpoint(checkpointId, fromPath, existed = true, oldContent = oldSrc)
        saveCheckpoint(checkpointId, toPath, existed = dstExisted, oldContent = oldDst)
        dst.parentFile?.mkdirs()
        dst.writeText(oldSrc)
        src.delete()
        return computeDiff(toPath, oldDst, oldSrc, canRevert = true)
    }

    /**
     * Fuzzy replacement fallback inspired by Cline / Aider / Kilo Code:
     * tries exact match first, then normalized line-ending / trimmed-trailing-space line block match.
     */
    fun editSmartWithCheckpoint(
        checkpointId: String,
        relativePath: String,
        target: String,
        replacement: String
    ): DiffStats {
        val f = resolveSafe(relativePath)
        require(f.exists() && f.isFile) { "File not found: $relativePath" }
        val oldContent = f.readText()
        val newContent = if (oldContent.contains(target)) {
            oldContent.replaceFirst(target, replacement)
        } else {
            replaceWithLineFallback(oldContent, target, replacement)
                ?: error("Target snippet not found in $relativePath")
        }
        saveCheckpoint(checkpointId, relativePath, existed = true, oldContent = oldContent)
        f.writeText(newContent)
        return computeDiff(relativePath, oldContent, newContent, canRevert = true)
    }

    private fun replaceWithLineFallback(source: String, target: String, replacement: String): String? {
        val srcLines = source.replace("\r\n", "\n").lines()
        val tgtLines = target.replace("\r\n", "\n").lines()
        if (tgtLines.isEmpty() || tgtLines.size > srcLines.size) return null
        // Match ignoring trailing whitespace per line
        for (start in 0..(srcLines.size - tgtLines.size)) {
            var matched = true
            for (j in tgtLines.indices) {
                if (srcLines[start + j].trimEnd() != tgtLines[j].trimEnd()) {
                    matched = false
                    break
                }
            }
            if (matched) {
                val before = srcLines.subList(0, start)
                val after = srcLines.subList(start + tgtLines.size, srcLines.size)
                val repLines = replacement.replace("\r\n", "\n").lines()
                return (before + repLines + after).joinToString("\n")
            }
        }
        // Match ignoring leading & trailing indentation if unique
        val trimmedMatches = mutableListOf<Int>()
        for (start in 0..(srcLines.size - tgtLines.size)) {
            var matched = true
            for (j in tgtLines.indices) {
                if (srcLines[start + j].trim() != tgtLines[j].trim()) {
                    matched = false
                    break
                }
            }
            if (matched) trimmedMatches += start
        }
        if (trimmedMatches.size == 1) {
            val start = trimmedMatches.first()
            val before = srcLines.subList(0, start)
            val after = srcLines.subList(start + tgtLines.size, srcLines.size)
            val repLines = replacement.replace("\r\n", "\n").lines()
            return (before + repLines + after).joinToString("\n")
        }
        return null
    }

    fun listTree(subPath: String = "", maxDepth: Int = 3, maxEntries: Int = 160): List<String> {
        val base = if (subPath.isBlank()) activeDir() else resolveSafe(subPath)
        if (!base.exists() || !base.isDirectory) return emptyList()
        val rootPath = activeDir().canonicalPath
        val out = mutableListOf<String>()
        fun walk(dir: File, depth: Int) {
            if (depth > maxDepth || out.size >= maxEntries) return
            val children = dir.listFiles()
                ?.filter { !it.name.startsWith(".") && it.name != "build" && it.name != "node_modules" }
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                ?: return
            for (f in children) {
                if (out.size >= maxEntries) break
                val rel = f.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar).replace('\\', '/')
                if (f.isDirectory) {
                    out += "[DIR]  $rel/"
                    walk(f, depth + 1)
                } else {
                    out += "[FILE] $rel (${f.length()} B)"
                }
            }
        }
        walk(base, 1)
        return out
    }

    fun findFiles(pattern: String, subPath: String = "", limit: Int = 80): List<String> {
        val base = if (subPath.isBlank()) activeDir() else resolveSafe(subPath)
        if (!base.exists() || !base.isDirectory) return emptyList()
        val rootPath = activeDir().canonicalPath
        val cleanPat = pattern.trim()
        val regex = if (cleanPat.isBlank() || cleanPat == "*") {
            null
        } else {
            val escaped = Regex.escape(cleanPat)
                .replace("\\*\\*", ".*")
                .replace("\\*", "[^/]*")
                .replace("\\?", ".")
            Regex("(?i).*$escaped.*")
        }
        return base.walkTopDown()
            .onEnter { dir -> !dir.name.startsWith(".") && dir.name != "build" && dir.name != "node_modules" }
            .filter { it.isFile }
            .map { it.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar).replace('\\', '/') }
            .filter { rel -> regex == null || regex.matches(rel) }
            .take(limit)
            .toList()
    }

    fun revertCheckpoint(checkpointId: String, relativePath: String): Boolean {
        val cpDir = File(checkpointsRoot, checkpointId)
        val meta = File(cpDir, "${relativePath.hashCode()}.meta")
        val snap = File(cpDir, "${relativePath.hashCode()}.bak")
        if (!meta.exists()) return false
        val target = resolveSafe(relativePath)
        return if (meta.readText() == "NEW") {
            target.delete()
        } else {
            target.parentFile?.mkdirs()
            target.writeText(if (snap.exists()) snap.readText() else "")
            true
        }
    }

    private fun saveCheckpoint(checkpointId: String, relativePath: String, existed: Boolean, oldContent: String) {
        val cpDir = File(checkpointsRoot, checkpointId).apply { mkdirs() }
        val key = relativePath.hashCode().toString()
        File(cpDir, "$key.meta").writeText(if (existed) "MOD" else "NEW")
        if (existed) File(cpDir, "$key.bak").writeText(oldContent)
    }

    private fun computeDiff(path: String, oldText: String, newText: String, canRevert: Boolean): DiffStats {
        val oldLines = if (oldText.isEmpty()) emptyList() else oldText.lines()
        val newLines = if (newText.isEmpty()) emptyList() else newText.lines()
        val oldSet = oldLines.toSet()
        val newSet = newLines.toSet()
        val removed = oldLines.filterNot { it in newSet }
        val added = newLines.filterNot { it in oldSet }
        val preview = buildList {
            removed.take(4).forEach { add("- $it") }
            added.take(6).forEach { add("+ $it") }
        }
        return DiffStats(
            filePath = path,
            addedLines = added.size,
            removedLines = removed.size,
            previewLines = preview,
            canRevert = canRevert
        )
    }
}
