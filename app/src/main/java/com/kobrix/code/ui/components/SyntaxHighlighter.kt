package com.kobrix.code.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.kobrix.code.ui.theme.KobrixColors

object SyntaxHighlighter {

    private val keywordColor = Color(0xFFC084FC)   // Violet
    private val typeColor = Color(0xFF38BDF8)      // Cyan
    private val stringColor = Color(0xFF34D399)    // Emerald
    private val numberColor = Color(0xFFFBBF24)    // Amber
    private val commentColor = Color(0xFF64748B)   // Muted slate
    private val functionColor = Color(0xFF60A5FA)  // Sky blue

    private val keywords = setOf(
        "fun", "val", "var", "class", "interface", "object", "data", "enum", "sealed",
        "if", "else", "when", "for", "while", "return", "import", "package", "private",
        "public", "internal", "override", "suspend", "lateinit", "by", "true", "false", "null",
        "def", "async", "await", "from", "as", "with", "try", "except", "finally", "raise",
        "None", "True", "False", "lambda", "yield", "pass", "elif",
        "const", "let", "function", "export", "default", "switch", "case", "break", "new",
        "struct", "impl", "fn", "pub", "use", "mod", "match", "mut",
        "func", "type", "go", "defer", "chan", "select", "range",
        "then", "fi", "esac", "done", "do", "echo", "export", "local"
    )

    private val tokenRegex = Regex(
        pattern = """(#[^\n]*|//[^\n]*|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\b\d+(?:\.\d+)?\b|\b[A-Z][A-Za-z0-9_]*\b|\b[a-z_][A-Za-z0-9_]*(?=\s*\()|\b[a-zA-Z_][A-Za-z0-9_]*\b)"""
    )

    fun highlight(code: String, language: String = ""): AnnotatedString {
        if (code.length > 35_000) return AnnotatedString(code)
        val lang = language.lowercase()
        return buildAnnotatedString {
            append(code)
            for (match in tokenRegex.findAll(code)) {
                val tok = match.value
                val start = match.range.first
                val end = match.range.last + 1
                val style = when {
                    tok.startsWith("//") || (tok.startsWith("#") && lang !in listOf("xml", "html", "css")) ->
                        SpanStyle(color = commentColor)
                    tok.startsWith("\"") || tok.startsWith("'") ->
                        SpanStyle(color = stringColor)
                    tok[0].isDigit() ->
                        SpanStyle(color = numberColor)
                    tok in keywords ->
                        SpanStyle(color = keywordColor, fontWeight = FontWeight.SemiBold)
                    tok[0].isUpperCase() ->
                        SpanStyle(color = typeColor)
                    end < code.length && code[end] == '(' ->
                        SpanStyle(color = functionColor)
                    else -> null
                }
                if (style != null) {
                    addStyle(style, start, end)
                }
            }
        }
    }
}
