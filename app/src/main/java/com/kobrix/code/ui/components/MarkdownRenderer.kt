package com.kobrix.code.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.ui.theme.KobrixColors
import com.kobrix.code.ui.theme.KobrixPalette
import com.kobrix.code.ui.theme.LocalKobrixPalette

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class CodeBlock(val lang: String, val code: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalKobrixPalette.current
    val blocks = remember(markdown) { parseMarkdown(markdown) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> 18.5.sp
                        2 -> 16.5.sp
                        else -> 15.5.sp
                    }
                    Text(
                        text = parseInlineMarkdown(block.text, palette),
                        fontFamily = FontFamily.Serif,
                        fontSize = size,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                is MdBlock.CodeBlock -> {
                    FencedCodeCard(lang = block.lang, code = block.code)
                }
                is MdBlock.Quote -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(20.dp)
                                .background(palette.crimsonPrimary)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = parseInlineMarkdown(block.text, palette),
                            fontFamily = FontFamily.Serif,
                            fontSize = 14.5.sp,
                            lineHeight = 22.sp,
                            color = palette.textSecondary
                        )
                    }
                }
                is MdBlock.Bullet -> {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text("•", color = palette.crimsonPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = parseInlineMarkdown(block.text, palette),
                            fontFamily = FontFamily.Serif,
                            fontSize = 15.sp,
                            lineHeight = 22.5.sp,
                            color = palette.textPrimary
                        )
                    }
                }
                is MdBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text, palette),
                        fontFamily = FontFamily.Serif,
                        fontSize = 15.sp,
                        lineHeight = 22.5.sp,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun FencedCodeCard(lang: String, code: String) {
    val palette = LocalKobrixPalette.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    val highlighted = remember(code, lang) { SyntaxHighlighter.highlight(code, lang) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = palette.darkTerminalBg,
        border = BorderStroke(1.dp, palette.darkTerminalBorder)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF22242C))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    lang.ifBlank { "code" },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = Color(0xFFA1A1AA),
                    modifier = Modifier.weight(1f)
                )
                Row(
                    modifier = Modifier.clickable {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "Copy",
                        tint = if (copied) palette.emeraldBadge else Color(0xFFA1A1AA),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (copied) "Copied" else "Copy",
                        fontSize = 11.sp,
                        color = if (copied) palette.emeraldBadge else Color(0xFFA1A1AA)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = highlighted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Color(0xFFEAECEF)
                )
            }
        }
    }
}

private fun parseMarkdown(md: String): List<MdBlock> {
    val lines = md.lines()
    val result = mutableListOf<MdBlock>()
    var i = 0
    val para = StringBuilder()

    fun flushPara() {
        val text = para.toString().trim()
        if (text.isNotEmpty()) result.add(MdBlock.Paragraph(text))
        para.clear()
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                flushPara()
                val lang = trimmed.removePrefix("```").trim()
                val codeBuf = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (codeBuf.isNotEmpty()) codeBuf.append('\n')
                    codeBuf.append(lines[i])
                    i++
                }
                result.add(MdBlock.CodeBlock(lang, codeBuf.toString()))
            }
            trimmed.startsWith("#### ") -> {
                flushPara()
                result.add(MdBlock.Heading(3, trimmed.removePrefix("#### ")))
            }
            trimmed.startsWith("### ") -> {
                flushPara()
                result.add(MdBlock.Heading(3, trimmed.removePrefix("### ")))
            }
            trimmed.startsWith("## ") -> {
                flushPara()
                result.add(MdBlock.Heading(2, trimmed.removePrefix("## ")))
            }
            trimmed.startsWith("# ") -> {
                flushPara()
                result.add(MdBlock.Heading(1, trimmed.removePrefix("# ")))
            }
            trimmed.startsWith("> ") -> {
                flushPara()
                result.add(MdBlock.Quote(trimmed.removePrefix("> ")))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                flushPara()
                result.add(MdBlock.Bullet(trimmed.drop(2)))
            }
            trimmed.isEmpty() -> {
                flushPara()
            }
            else -> {
                if (para.isNotEmpty()) para.append('\n')
                para.append(line)
            }
        }
        i++
    }
    flushPara()
    return result
}

private val inlineTokenRegex = Regex("""(\[[^\]]+\]\([^)\s]+\)|`[^`]+`|\*\*[^*]+\*\*|~~[^~]+~~|\*[^*]+\*)""")

private fun parseInlineMarkdown(text: String, palette: KobrixPalette): AnnotatedString = buildAnnotatedString {
    val inlineBg = if (palette.isDark) Color(0xFF262936) else Color(0xFFECEEF3)
    var idx = 0
    for (m in inlineTokenRegex.findAll(text)) {
        if (m.range.first > idx) {
            append(text.substring(idx, m.range.first))
        }
        val tok = m.value
        when {
            tok.startsWith("[") && tok.contains("](") && tok.endsWith(")") -> {
                val closeBracket = tok.indexOf("](")
                val label = tok.substring(1, closeBracket)
                val url = tok.substring(closeBracket + 2, tok.length - 1)
                pushStyle(
                    SpanStyle(
                        color = palette.crimsonPrimary,
                        fontWeight = FontWeight.Medium,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                    )
                )
                pushStringAnnotation(tag = "URL", annotation = url)
                append(label)
                pop()
                pop()
            }
            tok.startsWith("`") && tok.endsWith("`") -> {
                val inner = tok.substring(1, tok.length - 1)
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        background = inlineBg,
                        color = palette.textPrimary
                    )
                )
                append(" $inner ")
                pop()
            }
            tok.startsWith("**") && tok.endsWith("**") -> {
                val inner = tok.substring(2, tok.length - 2)
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = palette.textPrimary))
                append(inner)
                pop()
            }
            tok.startsWith("~~") && tok.endsWith("~~") -> {
                val inner = tok.substring(2, tok.length - 2)
                pushStyle(
                    SpanStyle(
                        color = palette.textMuted,
                        textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                    )
                )
                append(inner)
                pop()
            }
            tok.startsWith("*") && tok.endsWith("*") -> {
                val inner = tok.substring(1, tok.length - 1)
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(inner)
                pop()
            }
        }
        idx = m.range.last + 1
    }
    if (idx < text.length) append(text.substring(idx))
}
