package com.kobrix.code.engine.core

import java.io.File

/**
 * Fast regex-based workspace stack & symbol indexer (AST-free, zero-dependency, mobile-optimized).
 * Generates a compact Repo Map so the agent immediately sees files, entry points, and symbols
 * without burning round trips on broad searches.
 */
object ProjectIndexer {

    private val IGNORE_DIRS = setOf(
        ".git", ".gradle", ".kotlin", ".idea", ".godot", ".kobrix",
        "build", "dist", "out", "target", "node_modules", "__pycache__", ".venv", "venv"
    )

    private val CODE_EXTENSIONS = setOf(
        "kt", "kts", "java", "py", "ts", "tsx", "js", "jsx", "gd",
        "rs", "go", "cpp", "cc", "c", "h", "hpp", "cs", "dart", "swift", "rb", "php", "gdshader"
    )

    private val SYMBOL_REGEX = Regex(
        """^\s*(?:export\s+(?:default\s+)?)?(?:public\s+|private\s+|internal\s+|protected\s+|open\s+|abstract\s+|sealed\s+|data\s+|suspend\s+|async\s+|static\s+)*(class|object|interface|struct|enum|trait|protocol|fun|def|func|function|signal|class_name)\s+([A-Za-z_][A-Za-z0-9_]*)"""
    )

    private val GDCLASS_REGEX = Regex("""GDCLASS\(\s*([A-Za-z_][A-Za-z0-9_]*)\s*,\s*([A-Za-z_][A-Za-z0-9_]*)\s*\)""")

    data class StackProfile(
        val stacks: List<String>,
        val totalFiles: Int,
        val keyManifests: List<String>
    )

    fun detectStack(root: File): StackProfile {
        if (!root.exists() || !root.isDirectory) return StackProfile(emptyList(), 0, emptyList())
        val manifests = mutableListOf<String>()
        val stacks = linkedSetOf<String>()
        var fileCount = 0

        root.walkTopDown()
            .onEnter { dir -> dir.name !in IGNORE_DIRS && !dir.name.startsWith(".") }
            .forEach { f ->
                if (!f.isFile) return@forEach
                fileCount++
                val name = f.name
                val rel = f.relativeTo(root).path.replace('\\', '/')
                when {
                    name == "project.godot" -> { stacks += "Godot 4"; manifests += rel }
                    name == "SConstruct" -> { stacks += "SCons / C++ Engine"; manifests += rel }
                    name.endsWith(".gdextension") -> { stacks += "GDExtension"; manifests += rel }
                    name == "build.gradle.kts" || name == "build.gradle" -> { stacks += "Gradle / Android / Kotlin"; manifests += rel }
                    name == "package.json" -> { stacks += "Node.js / Web"; manifests += rel }
                    name == "pyproject.toml" || name == "requirements.txt" -> { stacks += "Python"; manifests += rel }
                    name == "Cargo.toml" -> { stacks += "Rust"; manifests += rel }
                    name == "go.mod" -> { stacks += "Go"; manifests += rel }
                    name == "pubspec.yaml" -> { stacks += "Flutter / Dart"; manifests += rel }
                    name == "index.html" -> { stacks += "Web HTML/JS"; manifests += rel }
                }
            }
        return StackProfile(stacks.toList(), fileCount, manifests.take(10))
    }

    fun buildRepoMap(
        root: File,
        subPath: String = "",
        maxFiles: Int = 55,
        maxChars: Int = 3600
    ): String {
        val base = if (subPath.isBlank()) root else File(root, subPath.trimStart('/')).canonicalFile
        if (!base.exists() || !base.isDirectory) return "(directory not found)"

        val stack = detectStack(root)
        val sb = StringBuilder()
        sb.append("# Workspace Map")
        if (stack.stacks.isNotEmpty()) {
            sb.append(" [").append(stack.stacks.joinToString(", ")).append("]")
        }
        sb.append(" (").append(stack.totalFiles).append(" files)\n")
        if (stack.keyManifests.isNotEmpty()) {
            sb.append("Manifests: ").append(stack.keyManifests.joinToString(", ")).append('\n')
        }

        val codeFiles = base.walkTopDown()
            .onEnter { dir -> dir.name !in IGNORE_DIRS && !dir.name.startsWith(".") }
            .filter { it.isFile && it.extension.lowercase() in CODE_EXTENSIONS && it.length() < 256_000 }
            .sortedBy { it.relativeTo(root).path.length }
            .take(maxFiles)
            .toList()

        for (file in codeFiles) {
            if (sb.length >= maxChars) {
                sb.append("... (map truncated; call `project_map` on a subdirectory for more)\n")
                break
            }
            val rel = file.relativeTo(root).path.replace('\\', '/')
            val symbols = extractSymbols(file)
            sb.append("- ").append(rel)
            if (symbols.isNotEmpty()) {
                sb.append(": ").append(symbols.take(10).joinToString(", "))
                if (symbols.size > 10) sb.append(" (+${symbols.size - 10})")
            }
            sb.append('\n')
        }
        return sb.toString().trimEnd()
    }

    private fun extractSymbols(file: File): List<String> {
        val out = linkedSetOf<String>()
        runCatching {
            file.bufferedReader().useLines { lines ->
                var count = 0
                for (line in lines) {
                    count++
                    if (count > 500) break
                    SYMBOL_REGEX.find(line)?.let { m ->
                        val kind = m.groupValues[1]
                        val name = m.groupValues[2]
                        out += if (kind in setOf("class", "object", "interface", "struct", "enum", "class_name")) {
                            "$kind $name"
                        } else {
                            "$name()"
                        }
                    }
                    GDCLASS_REGEX.find(line)?.let { m ->
                        out += "GDCLASS ${m.groupValues[1]}:${m.groupValues[2]}"
                    }
                    if (out.size >= 16) break
                }
            }
        }
        return out.toList()
    }
}
