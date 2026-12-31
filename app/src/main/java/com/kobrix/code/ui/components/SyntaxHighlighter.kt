package com.kobrix.code.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * VS Code-inspired language-aware syntax highlighter (Dark+ palette).
 * Covers Python, Kotlin/Java, JS/TS/TSX/JSX, HTML/XML, CSS, JSON, YAML/TOML,
 * SQL, Bash/Shell, Rust/Go/C/C++, and Markdown.
 */
object SyntaxHighlighter {

    private val kwColor = Color(0xFFC586C0)         // Control/keywords (VS Code violet)
    private val declColor = Color(0xFF569CD6)       // Storage/types/booleans (VS Code blue)
    private val typeColor = Color(0xFF4EC9B0)       // Classes/Types (VS Code teal)
    private val fnColor = Color(0xFFDCDCAA)         // Functions/methods (VS Code warm yellow)
    private val strColor = Color(0xFFCE9178)        // Strings (VS Code terracotta)
    private val numColor = Color(0xFFB5CEA8)        // Numbers (VS Code sage)
    private val commentColor = Color(0xFF6A9955)    // Comments (VS Code green)
    private val attrColor = Color(0xFF9CDCFE)       // JSON keys / HTML attrs / CSS props
    private val tagColor = Color(0xFF569CD6)        // HTML/XML tags
    private val decoratorColor = Color(0xFFD7BA7D)  // Python @decorators / Kotlin @annotations
    private val mdHeadingColor = Color(0xFF569CD6)  // Markdown headings
    private val mdLinkColor = Color(0xFF4EC9B0)     // Markdown links/code

    private val commonControl = setOf(
        "if", "else", "elif", "when", "switch", "case", "default", "for", "while", "do",
        "return", "break", "continue", "try", "catch", "except", "finally", "throw", "raise",
        "import", "from", "export", "package", "use", "include", "async", "await", "yield",
        "match", "defer", "go", "with", "pass", "lambda", "in", "is", "as", "and", "or", "not"
    )

    private val commonDecl = setOf(
        "fun", "fn", "func", "def", "function", "val", "var", "let", "const", "class", "data",
        "interface", "object", "struct", "enum", "sealed", "trait", "impl", "type", "mod",
        "public", "private", "protected", "internal", "pub", "static", "final", "override",
        "suspend", "lateinit", "mut", "new", "this", "self", "super", "extends", "implements",
        "true", "false", "null", "nil", "None", "True", "False", "undefined", "void",
        "int", "long", "double", "float", "boolean", "bool", "string", "String", "Int", "Boolean",
        "then", "fi", "esac", "done", "local", "echo"
    )

    private val sqlKeywords = setOf(
        "select", "from", "where", "insert", "into", "values", "update", "set", "delete",
        "create", "table", "alter", "drop", "index", "join", "left", "right", "inner", "outer",
        "on", "group", "by", "order", "asc", "desc", "limit", "offset", "having", "as",
        "distinct", "union", "all", "and", "or", "not", "null", "primary", "key", "foreign"
    )

    private val htmlRegex = Regex(
        """(<!--[\s\S]*?-->|</?[A-Za-z][A-Za-z0-9:_-]*|/?\s*>|\b[A-Za-z_:][A-Za-z0-9_.:-]*(?=\s*=)|"[^"]*"|'[^']*')"""
    )
    private val cssRegex = Regex(
        """(/\*[\s\S]*?\*/|"[^"]*"|'[^']*'|#[0-9A-Fa-f]{3,8}\b|[a-z-]+(?=\s*:)|@[a-z-]+|\b\d+(?:\.\d+)?(?:px|dp|sp|em|rem|%|vh|vw|s|ms)?\b)"""
    )
    private val jsonRegex = Regex(
        """("(?:\\.|[^"\\])*"(?=\s*:)|"(?:\\.|[^"\\])*"|\b(?:true|false|null)\b|-?\b\d+(?:\.\d+)?(?:[eE][+-]?\d+)?\b)"""
    )
    private val mdRegex = Regex(
        """(^#{1,6}\s.*$|`[^`]+`|\[[^\]]+\]\([^)]+\)|\*\*[^*]+\*\*|\*[^*]+\*|^>\s.*$)""",
        setOf(RegexOption.MULTILINE)
    )
    private val codeRegex = Regex(
        """(/\*[\s\S]*?\*/|//[^\n]*|#[^\n]*|--[^\n]*|"{3}[\s\S]*?"{3}|'{3}[\s\S]*?'{3}|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`(?:\\.|[^`\\])*`|@[A-Za-z_][A-Za-z0-9_]*|\b\d+(?:\.\d+)?(?:[fFLuU])?\b|\b[A-Za-z_][A-Za-z0-9_]*\b)"""
    )

    fun highlight(code: String, language: String = ""): AnnotatedString {
        if (code.length > 40_000) return AnnotatedString(code)
        val lang = language.lowercase().trim()
        return when (lang) {
            "html", "htm", "xml", "svg" -> highlightHtml(code)
            "css", "scss", "less" -> highlightCss(code)
            "json", "jsonc" -> highlightJson(code)
            "md", "mdx", "mdc", "markdown" -> highlightMarkdown(code)
            else -> highlightCode(code, lang)
        }
    }

    private fun highlightHtml(code: String): AnnotatedString = buildAnnotatedString {
        append(code)
        for (m in htmlRegex.findAll(code)) {
            val tok = m.value
            val style = when {
                tok.startsWith("<!--") -> SpanStyle(color = commentColor, fontStyle = FontStyle.Italic)
                tok.startsWith("<") || tok.endsWith(">") -> SpanStyle(color = tagColor, fontWeight = FontWeight.SemiBold)
                tok.startsWith("\"") || tok.startsWith("'") -> SpanStyle(color = strColor)
                else -> SpanStyle(color = attrColor)
            }
            addStyle(style, m.range.first, m.range.last + 1)
        }
    }

    private fun highlightCss(code: String): AnnotatedString = buildAnnotatedString {
        append(code)
        for (m in cssRegex.findAll(code)) {
            val tok = m.value
            val style = when {
                tok.startsWith("/*") -> SpanStyle(color = commentColor, fontStyle = FontStyle.Italic)
                tok.startsWith("\"") || tok.startsWith("'") -> SpanStyle(color = strColor)
                tok.startsWith("#") -> SpanStyle(color = numColor, fontWeight = FontWeight.SemiBold)
                tok.startsWith("@") -> SpanStyle(color = kwColor, fontWeight = FontWeight.SemiBold)
                tok[0].isDigit() -> SpanStyle(color = numColor)
                else -> SpanStyle(color = attrColor)
            }
            addStyle(style, m.range.first, m.range.last + 1)
        }
    }

    private fun highlightJson(code: String): AnnotatedString = buildAnnotatedString {
        append(code)
        for (m in jsonRegex.findAll(code)) {
            val tok = m.value
            val after = m.range.last + 1
            val isKey = tok.startsWith("\"") && code.drop(after).trimStart().startsWith(":")
            val style = when {
                isKey -> SpanStyle(color = attrColor)
                tok.startsWith("\"") -> SpanStyle(color = strColor)
                tok in setOf("true", "false", "null") -> SpanStyle(color = declColor, fontWeight = FontWeight.SemiBold)
                else -> SpanStyle(color = numColor)
            }
            addStyle(style, m.range.first, after)
        }
    }

    private fun highlightMarkdown(code: String): AnnotatedString = buildAnnotatedString {
        append(code)
        for (m in mdRegex.findAll(code)) {
            val tok = m.value
            val style = when {
                tok.startsWith("#") -> SpanStyle(color = mdHeadingColor, fontWeight = FontWeight.Bold)
                tok.startsWith("`") -> SpanStyle(color = strColor)
                tok.startsWith("[") -> SpanStyle(color = mdLinkColor)
                tok.startsWith("**") -> SpanStyle(fontWeight = FontWeight.Bold)
                tok.startsWith("*") -> SpanStyle(fontStyle = FontStyle.Italic)
                tok.startsWith(">") -> SpanStyle(color = commentColor)
                else -> null
            }
            if (style != null) addStyle(style, m.range.first, m.range.last + 1)
        }
    }

    private fun highlightCode(code: String, lang: String): AnnotatedString = buildAnnotatedString {
        append(code)
        val isSql = lang == "sql"
        val isPy = lang in setOf("py", "python")
        val isShell = lang in setOf("sh", "bash", "zsh", "shell")
        val isYaml = lang in setOf("yaml", "yml", "toml")
        for (m in codeRegex.findAll(code)) {
            val tok = m.value
            val start = m.range.first
            val end = m.range.last + 1
            val style = when {
                tok.startsWith("/*") || tok.startsWith("//") ||
                    (tok.startsWith("#") && (isPy || isShell || isYaml || lang.isEmpty())) ||
                    (tok.startsWith("--") && isSql) ->
                    SpanStyle(color = commentColor, fontStyle = FontStyle.Italic)
                tok.startsWith("\"") || tok.startsWith("'") || tok.startsWith("`") ->
                    SpanStyle(color = strColor)
                tok.startsWith("@") ->
                    SpanStyle(color = decoratorColor)
                tok[0].isDigit() ->
                    SpanStyle(color = numColor)
                isSql && tok.lowercase() in sqlKeywords ->
                    SpanStyle(color = declColor, fontWeight = FontWeight.SemiBold)
                tok in commonControl ->
                    SpanStyle(color = kwColor, fontWeight = FontWeight.SemiBold)
                tok in commonDecl ->
                    SpanStyle(color = declColor, fontWeight = FontWeight.SemiBold)
                tok[0].isUpperCase() ->
                    SpanStyle(color = typeColor)
                end < code.length && code[end] == '(' ->
                    SpanStyle(color = fnColor)
                isYaml && code.drop(end).trimStart().startsWith(":") ->
                    SpanStyle(color = attrColor)
                else -> null
            }
            if (style != null) addStyle(style, start, end)
        }
    }
}
