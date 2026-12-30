package com.kobrix.code.engine.core

import com.kobrix.code.engine.opencode.WorkspaceSkill

/**
 * Ported from AgentMT core (`PromptBudget.kt`):
 * Keeps per-turn context lean by capping skill summaries and pruning irrelevant MCP tools.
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

    fun skillNote(skills: List<WorkspaceSkill>, max: Int = 40, descChars: Int = 120): String {
        if (skills.isEmpty()) return ""
        val shown = skills.take(max)
        return buildString {
            appendLine("# Available Skills (call `load_skill` when matching):")
            shown.forEach { sk ->
                val clean = sk.description.replace(Regex("""\s+"""), " ").trim()
                append("- ").append(sk.name)
                if (clean.isNotEmpty()) {
                    append(": ").append(if (clean.length > descChars) clean.take(descChars - 1) + "…" else clean)
                }
                append('\n')
            }
            if (skills.size > shown.size) {
                appendLine("(+${skills.size - shown.size} more; ask load_skill by name)")
            }
        }
    }
}
