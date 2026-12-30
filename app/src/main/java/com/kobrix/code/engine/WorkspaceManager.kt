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

    init {
        ensureStarterWorkspace()
    }

    fun activeDir(): File = File(workspacesRoot, activeWorkspaceName).apply { mkdirs() }

    fun listWorkspaces(): List<String> =
        workspacesRoot.listFiles()?.filter { it.isDirectory }?.map { it.name }?.sorted() ?: listOf("starter-app")

    fun switchWorkspace(name: String) {
        val clean = name.replace(Regex("[^a-zA-Z0-9._-]"), "-").ifBlank { "starter-app" }
        activeWorkspaceName = clean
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
        return f.readText()
    }

    fun writeWithCheckpoint(checkpointId: String, relativePath: String, newContent: String): DiffStats {
        val f = resolveSafe(relativePath)
        val existed = f.exists()
        val oldContent = if (existed) f.readText() else ""
        saveCheckpoint(checkpointId, relativePath, existed, oldContent)
        f.parentFile?.mkdirs()
        f.writeText(newContent)
        return computeDiff(relativePath, oldContent, newContent, canRevert = true)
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
