package com.kobrix.code.engine.core

import com.kobrix.code.core.model.AgentMode
import kotlinx.serialization.Serializable

/**
 * Kobrix Core (`PermissionEngine.kt`):
 * Exact + glob matching plus strict shell chaining/substitution detector so commands with `;`, `&&`, `||`,
 * `|`, redirects, or `$(...)` cannot silently bypass approval rules.
 */
enum class PermissionDecision { ALLOW, ASK, DENY }

@Serializable
data class PermissionRule(
    val tool: String = "*",
    val action: String = "ask",
    val pattern: String = "*"
)

object PermissionEngine {
    const val EXACT_PREFIX = "exact:"

    fun decideTool(
        toolName: String,
        target: String,
        autoApproveAll: Boolean,
        customRules: List<PermissionRule> = emptyList()
    ): PermissionDecision {
        for (rule in customRules.asReversed()) {
            val matchesTool = rule.tool == "*" ||
                rule.tool.equals(toolName, true) ||
                (rule.tool.equals("edit", true) && toolName in listOf("write_file", "edit_file")) ||
                (rule.tool.equals("read", true) && toolName in listOf("read_file", "list_files", "find_files", "grep_search")) ||
                (rule.tool.equals("webfetch", true) && toolName == "web_fetch") ||
                (rule.tool.equals("mcp", true) && toolName == "mcp_call")
            if (!matchesTool) continue
            if (matchesWildcard(rule.pattern, target)) {
                return when (rule.action.lowercase()) {
                    "deny" -> PermissionDecision.DENY
                    "allow" -> PermissionDecision.ALLOW
                    else -> PermissionDecision.ASK
                }
            }
        }
        return if (autoApproveAll) PermissionDecision.ALLOW else PermissionDecision.ASK
    }

    fun decideShell(
        command: String,
        mode: AgentMode,
        autoApproveSafe: Boolean,
        customRules: List<PermissionRule> = defaultRules()
    ): PermissionDecision {
        if (mode == AgentMode.PLAN) return PermissionDecision.DENY
        val unsafe = hasUnsafeShellConstruct(command)
        val parts = if (unsafe) splitCommandParts(command) else listOf(command.trim())

        // 1. Always enforce DENY rules first (safety never bypassed).
        for (rule in customRules) {
            if (rule.tool != "*" && !rule.tool.equals("run_shell", true)) continue
            if (rule.action.equals("deny", true)) {
                if (parts.any { matchesWildcard(rule.pattern, it) } || matchesWildcard(rule.pattern, command)) {
                    return PermissionDecision.DENY
                }
            }
        }

        // 2. If user explicitly granted "Always Allow" (rule `*` / `allow` / `*`), honor it even for chained commands.
        val explicitAllowAll = customRules.any {
            (it.tool == "*" || it.tool.equals("run_shell", true)) &&
                it.action.equals("allow", true) &&
                (it.pattern.isBlank() || it.pattern == "*" || it.pattern == "**")
        }
        if (explicitAllowAll) return PermissionDecision.ALLOW

        // 3. Evaluate remaining specific allow/ask rules.
        for (rule in customRules) {
            if (rule.tool != "*" && !rule.tool.equals("run_shell", true)) continue
            when (rule.action.lowercase()) {
                "allow" -> if (!unsafe && matchesWildcard(rule.pattern, command)) {
                    return PermissionDecision.ALLOW
                }
                "ask" -> if (parts.any { matchesWildcard(rule.pattern, it) } || matchesWildcard(rule.pattern, command)) {
                    return PermissionDecision.ASK
                }
            }
        }

        if (unsafe) {
            // Allow pure read-only pipelines (e.g. `ls -la dir && ls -la other | head -20`)
            // only if there are no redirects, command substitutions, or backticks.
            val hasDangerMeta = command.contains('>') || command.contains('<') ||
                command.contains("$(") || command.contains('`') || command.contains(';')
            if (autoApproveSafe && !hasDangerMeta && parts.isNotEmpty() && parts.all { part ->
                val t = part.trim()
                t.isNotEmpty() && SAFE_READONLY_CMDS.any { t == it.trim() || t.startsWith("$it ") || t.startsWith("$it\t") }
            }) {
                return PermissionDecision.ALLOW
            }
            return PermissionDecision.ASK
        }
        if (autoApproveSafe && SAFE_READONLY_CMDS.any { command.trim().startsWith(it) }) {
            return PermissionDecision.ALLOW
        }
        return PermissionDecision.ASK
    }

    fun defaultRules(): List<PermissionRule> = listOf(
        PermissionRule("run_shell", "deny", "*rm -rf /*"),
        PermissionRule("run_shell", "deny", "*mkfs*"),
        PermissionRule("run_shell", "deny", "*dd if=*"),
        PermissionRule("run_shell", "ask", "*curl *"),
        PermissionRule("run_shell", "ask", "*wget *"),
        PermissionRule("run_shell", "ask", "*rm *"),
        PermissionRule("run_shell", "ask", "*chmod *"),
        PermissionRule("run_shell", "allow", "ls*"),
        PermissionRule("run_shell", "allow", "pwd"),
        PermissionRule("run_shell", "allow", "cat *"),
        PermissionRule("run_shell", "allow", "git status*"),
        PermissionRule("run_shell", "allow", "git diff*"),
        PermissionRule("run_shell", "allow", "python3 --version*"),
        PermissionRule("run_shell", "allow", "node -v*")
    )

    private val SAFE_READONLY_CMDS = listOf(
        "ls", "pwd", "whoami", "uname", "git status", "git log", "which ",
        "head", "tail", "wc", "stat", "file", "echo"
    )

    private fun matchesWildcard(pattern: String, target: String): Boolean {
        if (pattern.startsWith(EXACT_PREFIX)) return pattern.removePrefix(EXACT_PREFIX) == target
        if (pattern.isBlank() || pattern == "*" || pattern == "**") return true
        val regex = Regex("^" + pattern.split("*").joinToString(".*") { Regex.escape(it) } + "$", RegexOption.IGNORE_CASE)
        return regex.matches(target.trim())
    }

    fun hasUnsafeShellConstruct(cmd: String): Boolean {
        var inSingle = false
        var inDouble = false
        var escaped = false
        for (i in cmd.indices) {
            val ch = cmd[i]
            if (inSingle) {
                if (ch == '\'') inSingle = false
                continue
            }
            if (escaped) {
                escaped = false
                continue
            }
            if (ch == '\\') {
                escaped = true
                continue
            }
            if (inDouble) {
                when (ch) {
                    '"' -> inDouble = false
                    '`' -> return true
                    '$' -> if (i + 1 < cmd.length && cmd[i + 1] == '(') return true
                }
                continue
            }
            when (ch) {
                '\'' -> inSingle = true
                '"' -> inDouble = true
                ';', '|', '&', '>', '<', '`', '\n', '\r' -> return true
                '$' -> if (i + 1 < cmd.length && cmd[i + 1] == '(') return true
            }
        }
        return false
    }

    fun splitCommandParts(cmd: String): List<String> {
        val parts = mutableListOf<String>()
        val buf = StringBuilder()
        var inSingle = false
        var inDouble = false
        var escaped = false
        var i = 0
        fun flush() {
            val p = buf.toString().trim()
            if (p.isNotEmpty()) parts += p
            buf.setLength(0)
        }
        while (i < cmd.length) {
            val ch = cmd[i]
            if (inSingle) {
                buf.append(ch)
                if (ch == '\'') inSingle = false
                i++; continue
            }
            if (escaped) {
                buf.append(ch)
                escaped = false
                i++; continue
            }
            if (ch == '\\') {
                buf.append(ch)
                escaped = true
                i++; continue
            }
            if (inDouble) {
                buf.append(ch)
                if (ch == '"') inDouble = false
                i++; continue
            }
            when (ch) {
                '\'' -> { inSingle = true; buf.append(ch); i++ }
                '"' -> { inDouble = true; buf.append(ch); i++ }
                ';', '\n', '\r' -> { flush(); i++ }
                '|' -> { flush(); i += if (i + 1 < cmd.length && cmd[i + 1] == '|') 2 else 1 }
                '&' -> { flush(); i += if (i + 1 < cmd.length && cmd[i + 1] == '&') 2 else 1 }
                else -> { buf.append(ch); i++ }
            }
        }
        flush()
        return parts.filter { it.isNotBlank() }
    }
}
