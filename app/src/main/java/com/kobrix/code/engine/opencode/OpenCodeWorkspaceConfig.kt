package com.kobrix.code.engine.opencode

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

data class WorkspaceSkill(
    val id: String,
    val name: String,
    val description: String,
    val content: String,
    val sourcePath: String
)

data class WorkspaceCommand(
    val slashName: String,
    val description: String,
    val agent: String,
    val promptBody: String,
    val sourcePath: String
)

data class OpenCodeConfigSummary(
    val defaultModel: String?,
    val configPath: String?,
    val skills: List<WorkspaceSkill>,
    val commands: List<WorkspaceCommand>
)

/**
 * Loads OpenCode / Claude / Kobrix workspace configs (`opencode.json`, `opencode.jsonc`,
 * `.opencode/opencode.json`), skills (`SKILL.md`), and custom slash commands (`commands/<name>.md`)
 * directly on-device.
 */
object OpenCodeWorkspaceLoader {

    private val json = Json { ignoreUnknownKeys = true }

    private val skillDirs = listOf(
        ".kobrix/skills",
        ".opencode/skills",
        ".opencode/skill",
        ".claude/skills",
        ".agents/skills"
    )

    private val commandDirs = listOf(
        ".kobrix/commands",
        ".opencode/commands",
        ".opencode/command",
        ".claude/commands"
    )

    fun load(workspaceDir: File, context: Context? = null): OpenCodeConfigSummary {
        val (cfgPath, cfgObj) = readConfig(workspaceDir)
        val defaultModel = cfgObj?.get("model")?.jsonPrimitive?.content
        val workspaceSkills = loadSkills(workspaceDir)
        val builtInSkills = if (context != null) loadBuiltInAssetSkills(context) else emptyList()
        val combinedSkills = (workspaceSkills + builtInSkills).distinctBy { it.name.lowercase() }
        val commands = loadCommands(workspaceDir)
        return OpenCodeConfigSummary(defaultModel, cfgPath, combinedSkills, commands)
    }

    fun loadPromptAsset(context: Context, name: String): String =
        runCatching {
            context.assets.open("prompts/$name").bufferedReader().use { it.readText() }
        }.getOrDefault("")

    private fun loadBuiltInAssetSkills(context: Context): List<WorkspaceSkill> {
        val folders = runCatching { context.assets.list("skills")?.toList() ?: emptyList() }.getOrDefault(emptyList())
        return folders.mapNotNull { folder ->
            runCatching {
                val raw = context.assets.open("skills/$folder/SKILL.md").bufferedReader().use { it.readText() }
                val (fm, body) = splitFrontmatter(raw)
                val name = fm["name"]?.takeIf { it.isNotBlank() } ?: folder
                val desc = fm["description"] ?: "Built-in Kobrix skill ($name)"
                WorkspaceSkill(
                    id = folder,
                    name = name,
                    description = desc,
                    content = body.trim(),
                    sourcePath = "assets/skills/$folder/SKILL.md"
                )
            }.getOrNull()
        }
    }

    private fun readConfig(root: File): Pair<String?, JsonObject?> {
        val candidates = listOf("opencode.json", "opencode.jsonc", ".opencode/opencode.json", ".kobrix/config.json")
        for (rel in candidates) {
            val f = File(root, rel)
            if (f.isFile) {
                val clean = stripJsonComments(f.readText())
                val obj = runCatching { json.parseToJsonElement(clean).jsonObject }.getOrNull()
                if (obj != null) return rel to obj
            }
        }
        return null to null
    }

    private fun loadSkills(root: File): List<WorkspaceSkill> {
        val seen = linkedMapOf<String, WorkspaceSkill>()
        for (dirRel in skillDirs) {
            val dir = File(root, dirRel)
            if (!dir.isDirectory) continue
            dir.listFiles()?.filter { it.isDirectory }?.forEach { sub ->
                val skillFile = File(sub, "SKILL.md")
                if (skillFile.isFile) {
                    val raw = skillFile.readText()
                    val (fm, body) = splitFrontmatter(raw)
                    val name = fm["name"]?.takeIf { it.isNotBlank() } ?: sub.name
                    val desc = fm["description"] ?: "Workspace skill ($name)"
                    val rel = skillFile.relativeTo(root).path.replace('\\', '/')
                    seen.putIfAbsent(
                        name,
                        WorkspaceSkill(id = sub.name, name = name, description = desc, content = body.trim(), sourcePath = rel)
                    )
                }
            }
        }
        return seen.values.toList()
    }

    private fun loadCommands(root: File): List<WorkspaceCommand> {
        val seen = linkedMapOf<String, WorkspaceCommand>()
        for (dirRel in commandDirs) {
            val dir = File(root, dirRel)
            if (!dir.isDirectory) continue
            dir.listFiles()?.filter { it.isFile && it.extension.equals("md", ignoreCase = true) }?.forEach { f ->
                val raw = f.readText()
                val (fm, body) = splitFrontmatter(raw)
                val slash = "/" + f.nameWithoutExtension.lowercase().replace(Regex("[^a-z0-9_-]+"), "-")
                val desc = fm["description"] ?: "Custom workspace command"
                val agent = fm["agent"] ?: "build"
                val rel = f.relativeTo(root).path.replace('\\', '/')
                seen.putIfAbsent(
                    slash,
                    WorkspaceCommand(slashName = slash, description = desc, agent = agent, promptBody = body.trim(), sourcePath = rel)
                )
            }
        }
        return seen.values.toList()
    }

    fun createStarterBundle(workspaceDir: File) {
        val skillDir = File(workspaceDir, ".kobrix/skills/clean-code").apply { mkdirs() }
        val skillFile = File(skillDir, "SKILL.md")
        if (!skillFile.exists()) {
            skillFile.writeText(
                """
                ---
                name: clean-code
                description: Keep functions small, modular, well-typed, and verify edits in workspace.
                ---

                When editing code in this workspace:
                1. Read target files before modifying them.
                2. Reuse existing helpers instead of duplicating logic.
                3. Verify changes with `run_shell` whenever possible.
                """.trimIndent()
            )
        }
        val androidSkillDir = File(workspaceDir, ".kobrix/skills/android-build").apply { mkdirs() }
        val androidSkillFile = File(androidSkillDir, "SKILL.md")
        if (!androidSkillFile.exists()) {
            androidSkillFile.writeText(
                """
                ---
                name: android-build
                description: Compile and verify Android APKs on-device using Gradle 8.9 + ARM64 aapt2.
                ---

                Use `run_shell` to check `kobrix doctor`, inspect `build.gradle.kts`, and build APKs cleanly on-device with `./gradlew assembleRelease --no-daemon`.
                """.trimIndent()
            )
        }
        val cmdDir = File(workspaceDir, ".kobrix/commands").apply { mkdirs() }
        val cmdFile = File(cmdDir, "audit.md")
        if (!cmdFile.exists()) {
            cmdFile.writeText(
                """
                ---
                description: Audit workspace files for bugs, security issues, and improvements
                agent: plan
                ---

                Inspect all source files in this workspace using `list_files` and `read_file`. Report concrete bugs, edge cases, and suggested fixes.
                """.trimIndent()
            )
        }
    }

    fun saveWorkspaceSkill(workspaceDir: File, rawName: String, description: String, body: String): File {
        val slug = rawName.lowercase().replace(Regex("[^a-z0-9_-]+"), "-").trim('-').ifBlank { "custom-skill" }
        val dir = File(workspaceDir, ".kobrix/skills/$slug").apply { mkdirs() }
        val file = File(dir, "SKILL.md")
        file.writeText(
            """
            ---
            name: $slug
            description: ${description.ifBlank { "Custom Kobrix skill" }}
            ---

            ${body.trim()}
            """.trimIndent()
        )
        return file
    }

    private fun splitFrontmatter(raw: String): Pair<Map<String, String>, String> {
        val trimmed = raw.trimStart()
        if (!trimmed.startsWith("---")) return emptyMap<String, String>() to raw
        val endIdx = trimmed.indexOf("\n---", startIndex = 3)
        if (endIdx < 0) return emptyMap<String, String>() to raw
        val yamlBlock = trimmed.substring(3, endIdx).trim()
        val body = trimmed.substring(endIdx + 4)
        val map = mutableMapOf<String, String>()
        yamlBlock.lines().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val k = line.substring(0, idx).trim()
                val v = line.substring(idx + 1).trim().trim('"', '\'')
                map[k] = v
            }
        }
        return map to body
    }

    private fun stripJsonComments(input: String): String {
        val sb = StringBuilder(input.length)
        var inString = false
        var escaped = false
        var i = 0
        while (i < input.length) {
            val c = input[i]
            val next = if (i + 1 < input.length) input[i + 1] else '\u0000'
            if (inString) {
                sb.append(c)
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
                i++
            } else if (c == '"') {
                inString = true
                sb.append(c)
                i++
            } else if (c == '/' && next == '/') {
                i += 2
                while (i < input.length && input[i] != '\n') i++
            } else if (c == '/' && next == '*') {
                i += 2
                while (i + 1 < input.length && !(input[i] == '*' && input[i + 1] == '/')) i++
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }
}
