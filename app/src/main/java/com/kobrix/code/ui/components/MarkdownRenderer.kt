package com.kobrix.code.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.ui.theme.KobrixPalette
import com.kobrix.code.ui.theme.LocalKobrixPalette

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class CodeBlock(val lang: String, val code: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Alert(val kind: String, val text: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
    data class NumberedItem(val number: String, val text: String) : MdBlock
    data class TaskItem(val checked: Boolean, val text: String) : MdBlock
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MdBlock
    data object HorizontalRule : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalKobrixPalette.current
    val context = LocalContext.current
    val blocks = remember(markdown) { parseMarkdown(markdown) }
    val openUrl: (String) -> Unit = remember(context) {
        { url ->
            val safeUrl = if (url.startsWith("http://", true) || url.startsWith("https://", true) || url.startsWith("mailto:", true)) {
                url
            } else null
            if (safeUrl != null) {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val size = when (block.level) {
                        1 -> 19.sp
                        2 -> 17.sp
                        3 -> 15.5.sp
                        else -> 14.5.sp
                    }
                    RichMdText(
                        text = block.text,
                        palette = palette,
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontSize = size,
                            lineHeight = size * 1.32f,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        ),
                        onOpenUrl = openUrl
                    )
                }
                is MdBlock.CodeBlock -> {
                    FencedCodeCard(lang = block.lang, code = block.code)
                }
                is MdBlock.Alert -> {
                    GfmAlertCard(kind = block.kind, body = block.text, palette = palette, onOpenUrl = openUrl)
                }
                is MdBlock.Quote -> {
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(palette.crimsonPrimary, RoundedCornerShape(2.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        RichMdText(
                            text = block.text,
                            palette = palette,
                            style = TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.sp,
                                lineHeight = 20.5.sp,
                                color = palette.textSecondary
                            ),
                            onOpenUrl = openUrl
                        )
                    }
                }
                is MdBlock.TaskItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (block.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = null,
                            tint = if (block.checked) palette.emeraldBadge else palette.textMuted,
                            modifier = Modifier.padding(top = 2.dp).size(17.dp)
                        )
                        RichMdText(
                            text = block.text,
                            palette = palette,
                            style = TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.5.sp,
                                lineHeight = 21.sp,
                                color = if (block.checked) palette.textMuted else palette.textPrimary,
                                textDecoration = if (block.checked) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            onOpenUrl = openUrl,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            "${block.number}.",
                            color = palette.crimsonPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            modifier = Modifier.widthIn(min = 22.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        RichMdText(
                            text = block.text,
                            palette = palette,
                            style = TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.5.sp,
                                lineHeight = 21.5.sp,
                                color = palette.textPrimary
                            ),
                            onOpenUrl = openUrl,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.Bullet -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text("•", color = palette.crimsonPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                        Spacer(Modifier.width(8.dp))
                        RichMdText(
                            text = block.text,
                            palette = palette,
                            style = TextStyle(
                                fontFamily = FontFamily.SansSerif,
                                fontSize = 14.5.sp,
                                lineHeight = 21.5.sp,
                                color = palette.textPrimary
                            ),
                            onOpenUrl = openUrl,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MdBlock.Table -> {
                    GfmTableCard(headers = block.headers, rows = block.rows, palette = palette, onOpenUrl = openUrl)
                }
                MdBlock.HorizontalRule -> {
                    HorizontalDivider(
                        color = palette.dividerHairline,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                is MdBlock.Paragraph -> {
                    RichMdText(
                        text = block.text,
                        palette = palette,
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 14.5.sp,
                            lineHeight = 21.5.sp,
                            color = palette.textPrimary
                        ),
                        onOpenUrl = openUrl
                    )
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun RichMdText(
    text: String,
    palette: KobrixPalette,
    style: TextStyle,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val annotated = remember(text, palette.isDark, palette.crimsonPrimary, palette.textPrimary) {
        parseInlineMarkdown(text, palette)
    }
    ClickableText(
        text = annotated,
        style = style,
        modifier = modifier,
        onClick = { offset ->
            annotated.getStringAnnotations(tag = "URL", start = offset, end = offset)
                .firstOrNull()?.let { onOpenUrl(it.item) }
        }
    )
}

@Composable
private fun GfmAlertCard(
    kind: String,
    body: String,
    palette: KobrixPalette,
    onOpenUrl: (String) -> Unit
) {
    val accent = when (kind.uppercase()) {
        "TIP" -> palette.emeraldBadge
        "WARNING" -> Color(0xFFD97706)
        "CAUTION" -> Color(0xFFDC2626)
        "IMPORTANT" -> Color(0xFF7C3AED)
        else -> Color(0xFF2563EB)
    }
    val icon = when (kind.uppercase()) {
        "TIP" -> Icons.Rounded.Lightbulb
        "WARNING", "CAUTION" -> Icons.Rounded.Warning
        else -> Icons.Rounded.Info
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (palette.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(
                    kind.uppercase(),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
            if (body.isNotBlank()) {
                RichMdText(
                    text = body,
                    palette = palette,
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        fontSize = 13.8.sp,
                        lineHeight = 20.sp,
                        color = palette.textPrimary
                    ),
                    onOpenUrl = onOpenUrl
                )
            }
        }
    }
}

@Composable
private fun GfmTableCard(
    headers: List<String>,
    rows: List<List<String>>,
    palette: KobrixPalette,
    onOpenUrl: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.cardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Row(
                modifier = Modifier
                    .background(palette.cardElevated)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                headers.forEach { cell ->
                    RichMdText(
                        text = cell,
                        palette = palette,
                        style = TextStyle(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        ),
                        onOpenUrl = onOpenUrl,
                        modifier = Modifier.widthIn(min = 72.dp, max = 220.dp)
                    )
                }
            }
            rows.forEachIndexed { rIdx, row ->
                HorizontalDivider(color = palette.dividerHairline)
                Row(
                    modifier = Modifier
                        .background(if (rIdx % 2 == 1) palette.cardElevated.copy(alpha = 0.45f) else Color.Transparent)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    headers.indices.forEach { cIdx ->
                        val cell = row.getOrNull(cIdx).orEmpty()
                        RichMdText(
                            text = cell,
                            palette = palette,
                            style = TextStyle(
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp,
                                color = palette.textSecondary
                            ),
                            onOpenUrl = onOpenUrl,
                            modifier = Modifier.widthIn(min = 72.dp, max = 220.dp)
                        )
                    }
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
    val isDiff = lang.equals("diff", ignoreCase = true) || lang.equals("patch", ignoreCase = true)
    val highlighted = remember(code, lang) {
        if (isDiff) highlightDiff(code) else SyntaxHighlighter.highlight(code, lang)
    }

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

private fun highlightDiff(code: String): AnnotatedString = buildAnnotatedString {
    val lines = code.lines()
    lines.forEachIndexed { idx, line ->
        val style = when {
            line.startsWith("+++") || line.startsWith("---") || line.startsWith("@@") ->
                SpanStyle(color = Color(0xFF93C5FD), fontWeight = FontWeight.SemiBold)
            line.startsWith("+") ->
                SpanStyle(color = Color(0xFF6EE7B7), background = Color(0x2210B981))
            line.startsWith("-") ->
                SpanStyle(color = Color(0xFFFCA5A5), background = Color(0x22EF4444))
            else ->
                SpanStyle(color = Color(0xFFEAECEF))
        }
        pushStyle(style)
        append(line)
        pop()
        if (idx < lines.lastIndex) append('\n')
    }
}

private val numberedListRegex = Regex("""^(\d{1,3})\.\s+(.*)$""")
private val taskListRegex = Regex("""^[-*+]\s+\[([ xX])\]\s+(.*)$""")
private val alertStartRegex = Regex("""^>\s*\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\]\s*(.*)$""", RegexOption.IGNORE_CASE)
private val hrRegex = Regex("""^(\*{3,}|-{3,}|_{3,})$""")
private val tableSepRegex = Regex("""^\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)+\|?$""")

private fun splitTableRow(line: String): List<String> =
    line.trim().removePrefix("|").removeSuffix("|").split('|').map { it.trim() }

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

        val alertMatch = alertStartRegex.matchEntire(trimmed)
        val taskMatch = taskListRegex.matchEntire(trimmed)
        val numMatch = numberedListRegex.matchEntire(trimmed)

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
            trimmed.contains('|') && i + 1 < lines.size && tableSepRegex.matches(lines[i + 1].trim()) -> {
                flushPara()
                val headers = splitTableRow(trimmed)
                i += 2
                val rows = mutableListOf<List<String>>()
                while (i < lines.size && lines[i].trim().contains('|') && lines[i].trim().isNotBlank()) {
                    rows.add(splitTableRow(lines[i].trim()))
                    i++
                }
                result.add(MdBlock.Table(headers, rows))
                continue
            }
            hrRegex.matches(trimmed) -> {
                flushPara()
                result.add(MdBlock.HorizontalRule)
            }
            alertMatch != null -> {
                flushPara()
                val kind = alertMatch.groupValues[1].uppercase()
                val bodyBuf = StringBuilder()
                val firstRest = alertMatch.groupValues[2].trim()
                if (firstRest.isNotEmpty()) bodyBuf.append(firstRest)
                i++
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    val qLine = lines[i].trim().removePrefix(">").trim()
                    if (bodyBuf.isNotEmpty()) bodyBuf.append('\n')
                    bodyBuf.append(qLine)
                    i++
                }
                result.add(MdBlock.Alert(kind, bodyBuf.toString()))
                continue
            }
            trimmed.startsWith("#### ") -> {
                flushPara()
                result.add(MdBlock.Heading(4, trimmed.removePrefix("#### ")))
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
            taskMatch != null -> {
                flushPara()
                val checked = taskMatch.groupValues[1].equals("x", ignoreCase = true)
                result.add(MdBlock.TaskItem(checked, taskMatch.groupValues[2]))
            }
            numMatch != null -> {
                flushPara()
                result.add(MdBlock.NumberedItem(numMatch.groupValues[1], numMatch.groupValues[2]))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") -> {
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

private val inlineTokenRegex = Regex("""(\[[^\]]+\]\([^)\s]+\)|`[^`]+`|\*\*[^*]+\*\*|~~[^~]+~~|\*[^*]+\*|https?://[^\s<>)\]]+)""")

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
                        textDecoration = TextDecoration.Underline
                    )
                )
                pushStringAnnotation(tag = "URL", annotation = url)
                append(label)
                pop()
                pop()
            }
            tok.startsWith("http://") || tok.startsWith("https://") -> {
                pushStyle(
                    SpanStyle(
                        color = palette.crimsonPrimary,
                        textDecoration = TextDecoration.Underline
                    )
                )
                pushStringAnnotation(tag = "URL", annotation = tok)
                append(tok)
                pop()
                pop()
            }
            tok.startsWith("`") && tok.endsWith("`") -> {
                val inner = tok.substring(1, tok.length - 1)
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.8.sp,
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
                append(parseInlineMarkdown(inner, palette))
                pop()
            }
            tok.startsWith("~~") && tok.endsWith("~~") -> {
                val inner = tok.substring(2, tok.length - 2)
                pushStyle(
                    SpanStyle(
                        color = palette.textMuted,
                        textDecoration = TextDecoration.LineThrough
                    )
                )
                append(parseInlineMarkdown(inner, palette))
                pop()
            }
            tok.startsWith("*") && tok.endsWith("*") -> {
                val inner = tok.substring(1, tok.length - 1)
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(parseInlineMarkdown(inner, palette))
                pop()
            }
        }
        idx = m.range.last + 1
    }
    if (idx < text.length) append(text.substring(idx))
}
