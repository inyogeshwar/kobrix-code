package com.kobrix.code.engine.core

/**
 * Lightweight prompt classifier to skip sending heavy tool schemas on simple greetings / small talk,
 * reducing token usage and speeding up first-token latency.
 */
object KobrixToolGate {

    private val smallTalkRegex = Regex(
        """^(?:hi+|hello+|hey+|yo+|namaste|thanks|thank you|thx|ok|okay|nice|good morning|good night|good evening|happy new year|kya haal|kaise ho|who are you|what can you do)[\s!?.]*$""",
        RegexOption.IGNORE_CASE
    )

    private val codeKeywords = listOf(
        "file", "code", "bug", "fix", "edit", "write", "create", "build", "run", "test",
        "search", "browse", "open", "delete", "read", "folder", "html", "css", "js", "kt",
        "py", "json", "md", "git", "apk", "image", "logo", "mcp", "skill", "terminal", "shell",
        "error", "crash", "explain", "project", "install", "update", "todo", "subagent", "http",
        "/", "."
    )

    fun isSmallTalk(prompt: String): Boolean {
        val clean = prompt.trim()
        if (clean.isEmpty() || clean.length > 48) return false
        if (codeKeywords.any { clean.contains(it, ignoreCase = true) }) return false
        return smallTalkRegex.matches(clean)
    }
}
