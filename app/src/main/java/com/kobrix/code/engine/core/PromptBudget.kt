package com.kobrix.code.engine.core

import com.kobrix.code.core.model.McpServerConfig
import com.kobrix.code.engine.workspace.AgentDefinition
import com.kobrix.code.engine.workspace.PluginMcpSpec
import com.kobrix.code.engine.workspace.RuleSpec
import com.kobrix.code.engine.workspace.WorkspaceSkill

/**
 * Keeps per-turn context lean and structured:
 * injects active rules (capped), progressive skill/agent indices, and MCP connector tool catalogs.
 */
object PromptBudget {
    private val ALL_MCP = Regex("""\bmcp\b|sab server|all server|every server""")

    fun filterMcpServerIds(
        enabledServerIds: List<String>,
        recentUserText: String,
        usedTools: Set<String>
    ): Set<String> {
        if (enabledServerIds.isEmpty()) return emptySet()
        val lower = recentUserText.lowercase()
        if (ALL_MCP.containsMatchIn(lower)) return enabledServerIds.toSet()
        return enabledServerIds.filter { id ->
            usedTools.any { it.contains(id, ignoreCase = true) } ||
                id.split('-', '_').any { part -> part.length > 2 && part in lower }
        }.toSet()
    }

    fun skillNote(skills: List<WorkspaceSkill>, max: Int = 48, descChars: Int = 140): String {
        if (skills.isEmpty()) return ""
        val shown = skills.take(max)
        return buildString {
            appendLine("# Available Skills (call `load_skill` before specialized workflows):")
            shown.forEach { sk ->
                val clean = sk.description.replace(Regex("""\s+"""), " ").trim()
                append("- ").append(sk.name)
                if (clean.isNotEmpty()) {
                    append(": ").append(if (clean.length > descChars) clean.take(descChars - 1) + "…" else clean)
                }
                append('\n')
            }
            if (skills.size > shown.size) {
                appendLine("(+${skills.size - shown.size} more; call load_skill by name)")
            }
            appendLine()
        }
    }

    fun ruleNote(rules: List<RuleSpec>, maxTotalChars: Int = 12_000): String {
        if (rules.isEmpty()) return ""
        return buildString {
            appendLine("# Active Workspace & Plugin Rules")
            var used = 0
            for (rule in rules) {
                val block = "## Rule: ${rule.name} (${rule.sourcePath})\n${rule.content}\n\n"
                if (used + block.length > maxTotalChars) {
                    appendLine("- [Truncated rule '${rule.name}' due to budget — read `${rule.sourcePath}` if relevant]")
                    continue
                }
                append(block)
                used += block.length
            }
        }
    }

    fun agentNote(agents: List<AgentDefinition>, descChars: Int = 130): String {
        if (agents.isEmpty()) return ""
        return buildString {
            appendLine("# Available Subagent Types (call `invoke_subagent` to parallelize or specialize):")
            agents.forEach { ag ->
                val clean = ag.description.replace(Regex("""\s+"""), " ").trim()
                val modeTag = if (ag.readOnly) "read-only" else "read/write"
                append("- ").append(ag.name).append(" (").append(modeTag).append("): ")
                append(if (clean.length > descChars) clean.take(descChars - 1) + "…" else clean)
                append('\n')
            }
            appendLine()
        }
    }

    fun mcpNote(
        servers: List<McpServerConfig>,
        pluginServers: List<PluginMcpSpec> = emptyList()
    ): String {
        if (servers.isEmpty() && pluginServers.isEmpty()) return ""
        return buildString {
            appendLine("# Enabled MCP Connectors (call via `mcp_call`)")
            servers.forEach { srv ->
                append("- server_id=`").append(srv.id).append("` (").append(srv.name).append(")")
                if (srv.toolSchemas.isNotEmpty()) {
                    append(": tools=[")
                    append(srv.toolSchemas.take(18).joinToString(", ") { t ->
                        if (t.description.isNotBlank()) "${t.name} (${t.description.take(55)})" else t.name
                    })
                    if (srv.toolSchemas.size > 18) append(", +${srv.toolSchemas.size - 18} more")
                    append("]")
                } else if (srv.discoveredTools.isNotEmpty()) {
                    append(": tools=").append(srv.discoveredTools.take(18).joinToString(", "))
                } else {
                    append(": ").append(srv.url)
                }
                append('\n')
            }
            pluginServers.forEach { ps ->
                append("- plugin_mcp=`").append(ps.serverName).append("` (from ").append(ps.pluginId).append("): ").append(ps.url).append('\n')
            }
            appendLine()
        }
    }

    fun memoryNote(memoryText: String, maxChars: Int = 3500): String {
        if (memoryText.isBlank()) return ""
        val trimmed = memoryText.trim()
        val body = if (trimmed.length > maxChars) trimmed.takeLast(maxChars) else trimmed
        return "# Project Persistent Memory (.kobrix/MEMORY.md)\n$body\n\n"
    }
}
