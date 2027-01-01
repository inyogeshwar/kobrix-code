package com.kobrix.code.engine.workspace

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

data class WorkspaceSkill(
    val id: String,
    val name: String,
    val description: String,
    val content: String,
    val sourcePath: String,
    val pluginId: String? = null
)

data class WorkspaceCommand(
    val slashName: String,
    val description: String,
    val agent: String,
    val promptBody: String,
    val sourcePath: String
)

data class RuleSpec(
    val name: String,
    val content: String,
    val sourcePath: String,
    val pluginId: String? = null
)

data class AgentDefinition(
    val name: String,
    val description: String,
    val systemPrompt: String,
    val readOnly: Boolean = false,
    val tools: List<String> = emptyList(),
    val sourcePath: String,
    val pluginId: String? = null,
    val isBuiltIn: Boolean = false
)

data class PluginMcpSpec(
    val serverName: String,
    val url: String,
    val pluginId: String
)

data class PluginSpec(
    val id: String,
    val name: String,
    val displayName: String,
    val description: String,
    val version: String,
    val enabled: Boolean,
    val isBuiltIn: Boolean,
    val sourcePath: String,
    val skills: List<WorkspaceSkill> = emptyList(),
    val agents: List<AgentDefinition> = emptyList(),
    val rules: List<RuleSpec> = emptyList(),
    val mcpServers: List<PluginMcpSpec> = emptyList()
)

data class KobrixConfigSummary(
    val defaultModel: String?,
    val configPath: String?,
    val skills: List<WorkspaceSkill>,
    val commands: List<WorkspaceCommand>,
    val plugins: List<PluginSpec> = emptyList(),
    val rules: List<RuleSpec> = emptyList(),
    val agents: List<AgentDefinition> = emptyList(),
    val pluginMcpServers: List<PluginMcpSpec> = emptyList()
)

/**
 * Loads Kobrix workspace customizations natively on-device:
 * - Plugins (`plugin.json` + bundled `skills/`, `agents/`, `rules/`, `mcp_config.json`)
 * - Skills (`SKILL.md` with YAML frontmatter)
 * - Rules (`AGENTS.md`, `.kobrix/rules/`, and compatible workspace rule directories)
 * - Agents (`.kobrix/agents/` markdown files + built-in `research`, `coder`, `reviewer`)
 * - Custom slash commands (`commands/<name>.md`)
 */
object KobrixWorkspaceLoader {

    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedBuiltInSkills: List<WorkspaceSkill>? = null
    @Volatile
    private var cachedGlobalSkills: List<WorkspaceSkill>? = null
    @Volatile
    private var cachedGlobalAgents: List<AgentDefinition>? = null

    fun invalidateGlobalSkillsCache() {
        cachedGlobalSkills = null
    }

    fun invalidateGlobalAgentsCache() {
        cachedGlobalAgents = null
    }

    fun globalAgentsDir(context: Context): File =
        File(context.filesDir, "global-agents").apply { mkdirs() }

    private fun loadGlobalAgents(context: Context): List<AgentDefinition> {
        cachedGlobalAgents?.let { return it }
        val root = globalAgentsDir(context)
        val out = mutableListOf<AgentDefinition>()
        root.listFiles()?.filter { it.isFile && it.extension.equals("md", true) }?.forEach { f ->
            runCatching {
                val raw = f.readText()
                val (fm, body) = splitFrontmatter(raw)
                val name = fm["name"]?.takeIf { it.isNotBlank() } ?: f.nameWithoutExtension
                val desc = fm["description"]?.takeIf { it.isNotBlank() } ?: "Custom global agent"
                val ro = fm["read_only"]?.equals("true", true) == true
                out.add(
                    AgentDefinition(
                        name = name,
                        description = "$desc [global]",
                        systemPrompt = body.trim().ifBlank { raw },
                        readOnly = ro,
                        sourcePath = f.absolutePath,
                        isBuiltIn = false
                    )
                )
            }
        }
        val sorted = out.sortedBy { it.name.lowercase() }
        cachedGlobalAgents = sorted
        return sorted
    }

    fun globalSkillsDir(context: Context): File =
        File(context.filesDir, "global-skills").apply { mkdirs() }

    private fun loadGlobalSkills(context: Context): List<WorkspaceSkill> {
        cachedGlobalSkills?.let { return it }
        val root = globalSkillsDir(context)
        val out = mutableListOf<WorkspaceSkill>()
        root.listFiles()?.filter { it.isDirectory }?.forEach { sub ->
            val skillFile = File(sub, "SKILL.md")
            if (skillFile.exists() && skillFile.isFile) {
                runCatching {
                    val raw = skillFile.readText()
                    val name = Regex("(?m)^name:\\s*([^\\r\\n]+)").find(raw.take(400))
                        ?.groupValues?.getOrNull(1)?.trim()?.trim('"', '\'') ?: sub.name
                    val desc = Regex("(?m)^description:\\s*([^\\r\\n]+)").find(raw.take(600))
                        ?.groupValues?.getOrNull(1)?.trim()?.trim('"', '\'') ?: "Global Kobrix skill"
                    out.add(
                        WorkspaceSkill(
                            id = sub.name,
                            name = name,
                            description = "$desc [global]",
                            content = raw,
                            sourcePath = skillFile.absolutePath
                        )
                    )
                }
            }
        }
        val sorted = out.sortedBy { it.name.lowercase() }
        cachedGlobalSkills = sorted
        return sorted
    }

    @Volatile
    private var cachedRawBuiltInPlugins: List<PluginSpec>? = null

    private val skillDirs = listOf(
        ".kobrix/skills",
        ".agents/skills",
        ".opencode/skills",
        ".opencode/skill",
        ".claude/skills",
        ".cline/skills",
        ".github/skills",
        ".gemini/skills",
        ".codex/skills"
    )

    private val pluginDirs = listOf(
        ".kobrix/plugins",
        ".agents/plugins",
        ".claude-plugin",
        ".claude/plugins",
        ".codex/plugins",
        ".gemini/plugins"
    )

    private val ruleDirs = listOf(
        ".kobrix/rules",
        ".agents/rules",
        ".opencode/rules",
        ".cursor/rules",
        ".continue/rules",
        ".clinerules"
    )

    private val rootRuleFiles = listOf(
        ".kobrix/AGENTS.md",
        "AGENTS.md",
        "DESIGN.md",
        ".kobrix/DESIGN.md",
        "MEMORY.md",
        ".kobrix/MEMORY.md",
        "CONTEXT.md",
        "PLAN.md",
        "ARCHITECTURE.md",
        "RULES.md",
        "SKILL.md",
        ".agents/AGENTS.md",
        "GEMINI.md",
        "CLAUDE.md",
        ".clinerules",
        ".roorules",
        ".kilocoderules",
        ".cursorrules",
        ".windsurfrules",
        ".goosehints",
        ".github/copilot-instructions.md"
    )

    private val agentDirs = listOf(
        ".kobrix/agents",
        ".agents/agents",
        ".claude/agents"
    )

    private val commandDirs = listOf(
        ".kobrix/commands",
        ".opencode/commands",
        ".opencode/command",
        ".claude/commands"
    )

    fun load(
        workspaceDir: File,
        context: Context? = null,
        pluginOverrides: Map<String, Boolean> = emptyMap()
    ): KobrixConfigSummary {
        val (cfgPath, cfgObj) = readConfig(workspaceDir)
        val defaultModel = cfgObj?.get("model")?.jsonPrimitive?.contentOrNull

        val workspacePlugins = loadWorkspacePlugins(workspaceDir, pluginOverrides)
        val builtInPlugins = if (context != null) loadBuiltInAssetPlugins(context, pluginOverrides) else emptyList()
        val allPlugins = (workspacePlugins + builtInPlugins).distinctBy { it.name.lowercase() }
        val enabledPlugins = allPlugins.filter { it.enabled }

        val workspaceSkills = loadSkills(workspaceDir)
        val globalSkills = if (context != null) loadGlobalSkills(context) else emptyList()
        val pluginSkills = enabledPlugins.flatMap { it.skills }
        val builtInSkills = if (context != null) loadBuiltInAssetSkills(context) else emptyList()
        val combinedSkills = (workspaceSkills + globalSkills + pluginSkills + builtInSkills).distinctBy { it.name.lowercase() }

        val workspaceRules = loadWorkspaceRules(workspaceDir)
        val pluginRules = enabledPlugins.flatMap { it.rules }
        val combinedRules = (workspaceRules + pluginRules).distinctBy { it.sourcePath }

        val workspaceAgents = loadWorkspaceAgents(workspaceDir)
        val globalAgents = if (context != null) loadGlobalAgents(context) else emptyList()
        val pluginAgents = enabledPlugins.flatMap { it.agents }
        val builtInAgents = defaultBuiltInAgents()
        val combinedAgents = (workspaceAgents + globalAgents + pluginAgents + builtInAgents).distinctBy { it.name.lowercase() }

        val pluginMcp = (enabledPlugins.flatMap { it.mcpServers } + loadWorkspaceMcpServers(workspaceDir))
            .distinctBy { it.serverName }
        val commands = loadCommands(workspaceDir)

        return KobrixConfigSummary(
            defaultModel = defaultModel,
            configPath = cfgPath,
            skills = combinedSkills,
            commands = commands,
            plugins = allPlugins,
            rules = combinedRules,
            agents = combinedAgents,
            pluginMcpServers = pluginMcp
        )
    }

    fun loadPromptAsset(context: Context, name: String): String =
        runCatching {
            context.assets.open("prompts/$name").bufferedReader().use { it.readText() }
        }.getOrDefault("")

    private fun defaultBuiltInAgents(): List<AgentDefinition> = listOf(
        AgentDefinition(
            name = "research",
            description = "Read-only codebase explorer. Maps files, symbols, call paths, and configs without modifying files.",
            systemPrompt = """
                You are a focused Research Subagent running in read-only mode.
                Explore the codebase using list_files, find_files, read_file, batch_read, project_map, and grep_search.
                Cite exact file paths, line numbers, and symbol names you actually read.
                Return a concise, structured report covering the exact findings requested.
            """.trimIndent(),
            readOnly = true,
            tools = listOf("list_files", "find_files", "read_file", "batch_read", "project_map", "grep_search", "load_skill", "web_fetch"),
            sourcePath = "builtin://research",
            isBuiltIn = true
        ),
        AgentDefinition(
            name = "coder",
            description = "Implementation specialist. Writes clean, minimal, well-typed code and runs verification commands.",
            systemPrompt = """
                You are a focused Implementation Subagent.
                Read target files before editing, apply clean surgical edits with edit_file, apply_patch, or write_file, and verify your work with verify_workspace or run_shell when tools are available.
                Report exact files modified, symbols changed, and verification output.
            """.trimIndent(),
            readOnly = false,
            tools = listOf("list_files", "find_files", "read_file", "batch_read", "project_map", "grep_search", "write_file", "scaffold_files", "edit_file", "apply_patch", "verify_workspace", "run_shell", "load_skill"),
            sourcePath = "builtin://coder",
            isBuiltIn = true
        ),
        AgentDefinition(
            name = "reviewer",
            description = "Senior code reviewer. Audits diffs/files for correctness bugs, security flaws, regressions, and lifecycle leaks.",
            systemPrompt = """
                You are a Senior Code Reviewer Subagent (read-only).
                Inspect complete files and callers using read_file, batch_read, find_files, and grep_search.
                Report findings grouped by severity (Critical, High, Medium, Low) with exact file:line citations and concrete fixes.
            """.trimIndent(),
            readOnly = true,
            tools = listOf("list_files", "find_files", "read_file", "batch_read", "project_map", "grep_search", "load_skill"),
            sourcePath = "builtin://reviewer",
            isBuiltIn = true
        )
    )

    private fun loadBuiltInAssetSkills(context: Context): List<WorkspaceSkill> {
        cachedBuiltInSkills?.let { return it }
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
        }.also { cachedBuiltInSkills = it }
    }

    private fun loadBuiltInAssetPlugins(
        context: Context,
        overrides: Map<String, Boolean>
    ): List<PluginSpec> {
        val base = cachedRawBuiltInPlugins ?: run {
            val folders = runCatching { context.assets.list("plugins")?.toList() ?: emptyList() }.getOrDefault(emptyList())
            folders.mapNotNull { dirName ->
                runCatching {
                    val manifestRaw = context.assets.open("plugins/$dirName/plugin.json").bufferedReader().use { it.readText() }
                    val manifest = json.parseToJsonElement(stripJsonComments(manifestRaw)).jsonObject
                    val name = manifest["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: dirName
                    val displayName = manifest["displayName"]?.jsonPrimitive?.contentOrNull ?: name
                    val desc = manifest["description"]?.jsonPrimitive?.contentOrNull ?: ""
                    val version = manifest["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"
                    val defaultDisabled = manifest["disabled"]?.jsonPrimitive?.booleanOrNull ?: false

                    val skillFolders = runCatching {
                        context.assets.list("plugins/$dirName/skills")?.toList() ?: emptyList()
                    }.getOrDefault(emptyList())
                    val skills = skillFolders.mapNotNull { skDir ->
                        runCatching {
                            val raw = context.assets.open("plugins/$dirName/skills/$skDir/SKILL.md").bufferedReader().use { it.readText() }
                            val (fm, body) = splitFrontmatter(raw)
                            val skName = fm["name"]?.takeIf { it.isNotBlank() } ?: skDir
                            val skDesc = fm["description"] ?: "Plugin skill ($skName)"
                            WorkspaceSkill(
                                id = skDir,
                                name = skName,
                                description = skDesc,
                                content = body.trim(),
                                sourcePath = "assets/plugins/$dirName/skills/$skDir/SKILL.md",
                                pluginId = dirName
                            )
                        }.getOrNull()
                    }

                    val ruleFiles = runCatching {
                        context.assets.list("plugins/$dirName/rules")?.toList() ?: emptyList()
                    }.getOrDefault(emptyList()).filter { it.endsWith(".md", true) }
                    val rules = ruleFiles.mapNotNull { rf ->
                        runCatching {
                            val raw = context.assets.open("plugins/$dirName/rules/$rf").bufferedReader().use { it.readText() }
                            val (_, body) = splitFrontmatter(raw)
                            RuleSpec(
                                name = "$name/$rf",
                                content = body.trim(),
                                sourcePath = "assets/plugins/$dirName/rules/$rf",
                                pluginId = dirName
                            )
                        }.getOrNull()
                    }

                    val agentFiles = runCatching {
                        context.assets.list("plugins/$dirName/agents")?.toList() ?: emptyList()
                    }.getOrDefault(emptyList()).filter { it.endsWith(".md", true) }
                    val agents = agentFiles.mapNotNull { af ->
                        runCatching {
                            val raw = context.assets.open("plugins/$dirName/agents/$af").bufferedReader().use { it.readText() }
                            parseAgentMarkdown(raw, af.removeSuffix(".md"), "assets/plugins/$dirName/agents/$af", dirName)
                        }.getOrNull()
                    }

                    val mcpServers = runCatching {
                        val mcpRaw = context.assets.open("plugins/$dirName/mcp_config.json").bufferedReader().use { it.readText() }
                        parsePluginMcpJson(mcpRaw, dirName)
                    }.getOrDefault(emptyList())

                    PluginSpec(
                        id = dirName,
                        name = name,
                        displayName = displayName,
                        description = desc,
                        version = version,
                        enabled = !defaultDisabled,
                        isBuiltIn = true,
                        sourcePath = "assets/plugins/$dirName",
                        skills = skills,
                        agents = agents,
                        rules = rules,
                        mcpServers = mcpServers
                    )
                }.getOrNull()
            }.also { cachedRawBuiltInPlugins = it }
        }

        return base.map { pl ->
            val enabled = overrides[pl.id] ?: overrides[pl.name] ?: pl.enabled
            if (enabled == pl.enabled) pl else pl.copy(enabled = enabled)
        }
    }

    private fun loadWorkspacePlugins(
        root: File,
        overrides: Map<String, Boolean>
    ): List<PluginSpec> {
        val seen = linkedMapOf<String, PluginSpec>()
        for (relRoot in pluginDirs) {
            val base = File(root, relRoot)
            if (!base.isDirectory) continue
            base.listFiles()?.filter { it.isDirectory }?.forEach { pluginDir ->
                // Universal manifest lookup: Kobrix/Codex/Antigravity (plugin.json) OR Claude (.claude-plugin/plugin.json)
                val manifestFile = File(pluginDir, "plugin.json").takeIf { it.isFile }
                    ?: File(pluginDir, ".claude-plugin/plugin.json").takeIf { it.isFile }
                    ?: return@forEach
                val manifest = runCatching {
                    json.parseToJsonElement(stripJsonComments(manifestFile.readText())).jsonObject
                }.getOrNull() ?: return@forEach
                val dirName = pluginDir.name
                val name = manifest["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: dirName
                if (seen.containsKey(name.lowercase())) return@forEach
                val displayName = manifest["displayName"]?.jsonPrimitive?.contentOrNull
                    ?: manifest["display_name"]?.jsonPrimitive?.contentOrNull
                    ?: name
                val desc = manifest["description"]?.jsonPrimitive?.contentOrNull ?: ""
                val version = manifest["version"]?.jsonPrimitive?.contentOrNull ?: "1.0.0"
                val defaultDisabled = manifest["disabled"]?.jsonPrimitive?.booleanOrNull ?: false
                val enabled = overrides[dirName] ?: overrides[name] ?: !defaultDisabled

                val skillsDir = File(pluginDir, "skills")
                val skills = if (skillsDir.isDirectory) {
                    skillsDir.listFiles()?.filter { it.isDirectory }?.mapNotNull { sub ->
                        val sf = File(sub, "SKILL.md")
                        if (!sf.isFile) return@mapNotNull null
                        val (fm, body) = splitFrontmatter(sf.readText())
                        val skName = fm["name"]?.takeIf { it.isNotBlank() } ?: sub.name
                        val skDesc = fm["description"] ?: "Plugin skill ($skName)"
                        WorkspaceSkill(
                            id = sub.name,
                            name = skName,
                            description = skDesc,
                            content = body.trim(),
                            sourcePath = sf.relativeTo(root).path.replace('\\', '/'),
                            pluginId = dirName
                        )
                    }.orEmpty()
                } else emptyList()

                val rulesDir = File(pluginDir, "rules")
                val rules = if (rulesDir.isDirectory) {
                    rulesDir.listFiles()?.filter { it.isFile && it.extension.equals("md", true) }?.map { rf ->
                        val (_, body) = splitFrontmatter(rf.readText())
                        RuleSpec(
                            name = "$name/${rf.name}",
                            content = body.trim(),
                            sourcePath = rf.relativeTo(root).path.replace('\\', '/'),
                            pluginId = dirName
                        )
                    }.orEmpty()
                } else emptyList()

                val agentsDir = File(pluginDir, "agents")
                val agents = if (agentsDir.isDirectory) {
                    agentsDir.listFiles()?.filter { it.isFile && it.extension.equals("md", true) }?.map { af ->
                        parseAgentMarkdown(
                            raw = af.readText(),
                            fallbackName = af.nameWithoutExtension,
                            sourcePath = af.relativeTo(root).path.replace('\\', '/'),
                            pluginId = dirName
                        )
                    }.orEmpty()
                } else emptyList()

                // Universal MCP server lookup: mcp_config.json, .mcp.json, OR inline mcpServers / mcp_servers in plugin.json
                val mcpServers = buildList {
                    listOf("mcp_config.json", ".mcp.json").forEach { fname ->
                        val mf = File(pluginDir, fname)
                        if (mf.isFile) {
                            addAll(runCatching { parsePluginMcpJson(mf.readText(), dirName) }.getOrDefault(emptyList()))
                        }
                    }
                    val inlineObj = manifest["mcpServers"]?.let { runCatching { it.jsonObject }.getOrNull() }
                        ?: manifest["mcp_servers"]?.let { runCatching { it.jsonObject }.getOrNull() }
                    inlineObj?.entries?.forEach { (srvName, el) ->
                        val srvObj = runCatching { el.jsonObject }.getOrNull() ?: return@forEach
                        val url = srvObj["url"]?.jsonPrimitive?.contentOrNull
                            ?: srvObj["serverUrl"]?.jsonPrimitive?.contentOrNull
                            ?: return@forEach
                        add(PluginMcpSpec(serverName = "${dirName}_$srvName", url = url, pluginId = dirName))
                    }
                }.distinctBy { it.serverName }

                seen[name.lowercase()] = PluginSpec(
                    id = dirName,
                    name = name,
                    displayName = displayName,
                    description = desc,
                    version = version,
                    enabled = enabled,
                    isBuiltIn = false,
                    sourcePath = pluginDir.relativeTo(root).path.replace('\\', '/'),
                    skills = skills,
                    agents = agents,
                    rules = rules,
                    mcpServers = mcpServers
                )
            }
        }
        return seen.values.toList()
    }

    private fun loadWorkspaceRules(root: File): List<RuleSpec> {
        val out = mutableListOf<RuleSpec>()
        rootRuleFiles.forEach { rel ->
            val f = File(root, rel)
            if (f.isFile) {
                val (_, body) = splitFrontmatter(f.readText())
                if (body.isNotBlank()) {
                    out += RuleSpec(name = rel, content = body.trim(), sourcePath = rel)
                }
            }
        }
        for (dirRel in ruleDirs) {
            val dir = File(root, dirRel)
            if (!dir.isDirectory) continue
            dir.listFiles()
                ?.filter { it.isFile && (it.extension.equals("md", true) || it.extension.equals("mdc", true) || it.extension.equals("txt", true)) }
                ?.forEach { f ->
                    val (_, body) = splitFrontmatter(f.readText())
                    if (body.isNotBlank()) {
                        val rel = f.relativeTo(root).path.replace('\\', '/')
                        out += RuleSpec(name = f.nameWithoutExtension, content = body.trim(), sourcePath = rel)
                    }
                }
        }
        return out
    }

    private fun loadWorkspaceMcpServers(root: File): List<PluginMcpSpec> {
        val out = mutableListOf<PluginMcpSpec>()
        val candidates = listOf(
            ".kobrix/mcp_config.json",
            ".mcp.json",
            ".claude.json",
            ".cursor/mcp.json",
            ".vscode/mcp.json",
            ".roo/mcp.json",
            ".kilocode/mcp.json",
            "kobrix.json",
            "kobrix.jsonc",
            "opencode.json",
            "opencode.jsonc"
        )
        for (rel in candidates) {
            val f = File(root, rel)
            if (!f.isFile) continue
            runCatching {
                val obj = json.parseToJsonElement(stripJsonComments(f.readText())).jsonObject
                val serversObj = obj["mcpServers"]?.jsonObject ?: obj["servers"]?.jsonObject ?: obj["mcp"]?.jsonObject
                serversObj?.entries?.forEach { (srvName, el) ->
                    val srvObj = runCatching { el.jsonObject }.getOrNull() ?: return@forEach
                    val url = srvObj["url"]?.jsonPrimitive?.contentOrNull
                        ?: srvObj["serverUrl"]?.jsonPrimitive?.contentOrNull
                        ?: return@forEach
                    out += PluginMcpSpec(serverName = srvName, url = url, pluginId = rel)
                }
            }
        }
        return out
    }

    fun readProjectMemory(root: File): String {
        val f = File(root, ".kobrix/MEMORY.md")
        return if (f.isFile) f.readText().trim() else ""
    }

    fun saveProjectMemory(root: File, entry: String, replace: Boolean = false): String {
        val f = File(root, ".kobrix/MEMORY.md").apply { parentFile?.mkdirs() }
        if (replace || !f.exists()) {
            f.writeText(entry.trim() + "\n")
        } else {
            val cur = f.readText().trimEnd()
            f.writeText("$cur\n\n${entry.trim()}\n")
        }
        return ".kobrix/MEMORY.md"
    }

    private fun loadWorkspaceAgents(root: File): List<AgentDefinition> {
        val seen = linkedMapOf<String, AgentDefinition>()
        for (dirRel in agentDirs) {
            val dir = File(root, dirRel)
            if (!dir.isDirectory) continue
            dir.listFiles()?.filter { it.isFile && it.extension.equals("md", true) }?.forEach { f ->
                val rel = f.relativeTo(root).path.replace('\\', '/')
                val def = parseAgentMarkdown(f.readText(), f.nameWithoutExtension, rel, pluginId = null)
                seen.putIfAbsent(def.name.lowercase(), def)
            }
        }
        return seen.values.toList()
    }

    private fun parseAgentMarkdown(
        raw: String,
        fallbackName: String,
        sourcePath: String,
        pluginId: String?
    ): AgentDefinition {
        val (fm, body) = splitFrontmatter(raw)
        val name = fm["name"]?.takeIf { it.isNotBlank() } ?: fallbackName
        val desc = fm["description"]?.takeIf { it.isNotBlank() } ?: "Custom agent ($name)"
        val tools = parseFrontmatterList(raw, "tools")
        val readOnly = fm["readOnly"]?.equals("true", true) == true ||
            (tools.isNotEmpty() && tools.none { it in setOf("write_file", "write_to_file", "edit_file", "replace_file_content", "run_shell", "run_command", "apply_patch", "scaffold_files") })
        return AgentDefinition(
            name = name,
            description = desc,
            systemPrompt = body.trim(),
            readOnly = readOnly,
            tools = tools,
            sourcePath = sourcePath,
            pluginId = pluginId,
            isBuiltIn = false
        )
    }

    private fun parsePluginMcpJson(raw: String, pluginId: String): List<PluginMcpSpec> {
        val obj = json.parseToJsonElement(stripJsonComments(raw)).jsonObject
        val servers = obj["mcpServers"]?.let { runCatching { it.jsonObject }.getOrNull() }
            ?: obj["mcp_servers"]?.let { runCatching { it.jsonObject }.getOrNull() }
            ?: obj["servers"]?.let { runCatching { it.jsonObject }.getOrNull() }
            ?: return emptyList()
        return servers.entries.mapNotNull { (srvName, el) ->
            val srvObj = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
            val url = srvObj["url"]?.jsonPrimitive?.contentOrNull
                ?: srvObj["serverUrl"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            PluginMcpSpec(serverName = "${pluginId}_$srvName", url = url, pluginId = pluginId)
        }
    }

    private fun readConfig(root: File): Pair<String?, JsonObject?> {
        val candidates = listOf(".kobrix/config.json", "kobrix.json", "kobrix.jsonc", "opencode.json", "opencode.jsonc", ".opencode/opencode.json")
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
                        name.lowercase(),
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
                3. Verify changes with `verify_workspace` or `run_shell` whenever possible.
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

                Inspect all source files in this workspace using `project_map`, `list_files`, and `read_file`. Report concrete bugs, edge cases, and suggested fixes.
                """.trimIndent()
            )
        }
    }

    fun saveWorkspaceSkill(
        workspaceDir: File,
        rawName: String,
        description: String,
        body: String,
        context: Context? = null
    ): File {
        val slug = rawName.lowercase().replace(Regex("[^a-z0-9_-]+"), "-").trim('-').ifBlank { "custom-skill" }
        val dir = File(workspaceDir, ".kobrix/skills/$slug").apply { mkdirs() }
        val file = File(dir, "SKILL.md")
        val trimmedBody = body.trim()
        val finalContent = if (trimmedBody.startsWith("---")) {
            trimmedBody
        } else {
            """
            ---
            name: $slug
            description: ${description.ifBlank { "Custom Kobrix skill" }}
            ---

            $trimmedBody
            """.trimIndent()
        }
        file.writeText(finalContent)
        // Mirror to global-skills store so it stays available across ALL projects without re-downloading
        if (context != null) {
            runCatching {
                val gDir = File(globalSkillsDir(context), slug).apply { mkdirs() }
                File(gDir, "SKILL.md").writeText(finalContent)
                invalidateGlobalSkillsCache()
            }
        }
        return file
    }

    fun saveWorkspaceAgent(
        workspaceDir: File,
        rawName: String,
        description: String,
        systemPrompt: String,
        readOnly: Boolean = false,
        context: Context? = null
    ): File {
        val slug = rawName.lowercase().replace(Regex("[^a-z0-9_-]+"), "-").trim('-').ifBlank { "custom-agent" }
        val dir = File(workspaceDir, ".kobrix/agents").apply { mkdirs() }
        val file = File(dir, "$slug.md")
        val finalContent = """
            ---
            name: $slug
            description: ${description.ifBlank { "Custom Kobrix agent skill" }}
            read_only: $readOnly
            ---

            ${systemPrompt.trim()}
        """.trimIndent()
        file.writeText(finalContent)
        if (context != null) {
            runCatching {
                val gFile = File(globalAgentsDir(context), "$slug.md")
                gFile.writeText(finalContent)
                invalidateGlobalAgentsCache()
            }
        }
        return file
    }

    fun saveWorkspaceCommand(workspaceDir: File, rawName: String, description: String, promptBody: String): File {
        val slug = rawName.trimStart('/').lowercase().replace(Regex("[^a-z0-9_-]+"), "-").trim('-').ifBlank { "custom-cmd" }
        val dir = File(workspaceDir, ".kobrix/commands").apply { mkdirs() }
        val file = File(dir, "$slug.md")
        file.writeText(
            """
            ---
            description: ${description.ifBlank { "Custom command /$slug" }}
            agent: build
            ---

            ${promptBody.trim()}
            """.trimIndent()
        )
        return file
    }

    private fun parseFrontmatterList(raw: String, key: String): List<String> {
        val trimmed = raw.trimStart()
        if (!trimmed.startsWith("---")) return emptyList()
        val endIdx = trimmed.indexOf("\n---", startIndex = 3)
        if (endIdx < 0) return emptyList()
        val lines = trimmed.substring(3, endIdx).lines()
        val out = mutableListOf<String>()
        var inList = false
        for (line in lines) {
            val t = line.trim()
            if (t.startsWith("$key:")) {
                val inline = t.substringAfter(':').trim()
                if (inline.startsWith("[") && inline.endsWith("]")) {
                    inline.removeSurrounding("[", "]").split(',').map { it.trim().trim('"', '\'') }.filter { it.isNotBlank() }.forEach { out += it }
                    return out
                }
                inList = true
                continue
            }
            if (inList) {
                if (t.startsWith("- ")) {
                    out += t.removePrefix("- ").trim().trim('"', '\'')
                } else if (t.isNotEmpty() && !line.startsWith(" ") && !line.startsWith("\t")) {
                    break
                }
            }
        }
        return out
    }

    private fun splitFrontmatter(raw: String): Pair<Map<String, String>, String> {
        val trimmed = raw.trimStart()
        if (!trimmed.startsWith("---")) return emptyMap<String, String>() to raw
        val endIdx = trimmed.indexOf("\n---", startIndex = 3)
        if (endIdx < 0) return emptyMap<String, String>() to raw
        val yamlBlock = trimmed.substring(3, endIdx).trim()
        val body = trimmed.substring(endIdx + 4)
        val map = mutableMapOf<String, String>()
        val lines = yamlBlock.lines()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val idx = line.indexOf(':')
            if (idx > 0 && !line.trimStart().startsWith("-")) {
                val k = line.substring(0, idx).trim()
                val v = line.substring(idx + 1).trim()
                if (v == ">-" || v == "|" || v == ">") {
                    val sb = StringBuilder()
                    i++
                    while (i < lines.size && (lines[i].startsWith("  ") || lines[i].startsWith("\t") || lines[i].isBlank())) {
                        if (lines[i].isNotBlank()) sb.append(lines[i].trim()).append(' ')
                        i++
                    }
                    map[k] = sb.toString().trim()
                    continue
                } else {
                    map[k] = v.trim('"', '\'')
                }
            }
            i++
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
