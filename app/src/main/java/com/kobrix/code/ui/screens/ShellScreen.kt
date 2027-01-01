package com.kobrix.code.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.TerminalLine
import com.kobrix.code.ui.theme.LocalKobrixPalette

@Composable
fun ShellScreen(
    lines: List<TerminalLine>,
    onRunCommand: (String) -> Unit
) {
    val p = LocalKobrixPalette.current
    val clipboard = LocalClipboardManager.current
    var cmd by remember { mutableStateOf("") }
    var termFontSize by remember { mutableStateOf(12.2f) }
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.darkTerminalBg)
            .statusBarsPadding()
    ) {
        // Clean Terminal Header Bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = p.darkTerminalBg,
            border = BorderStroke(1.dp, p.darkTerminalBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = p.emeraldSoft,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = p.emeraldBadge, modifier = Modifier.size(16.dp))
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Kobrix Terminal", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = Color(0xFFF4F4F6))
                    Text("${lines.size} lines · shell ready", fontSize = 11.sp, color = Color(0xFF9CA3AF), fontFamily = FontFamily.Monospace)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF232630),
                        border = BorderStroke(1.dp, p.darkTerminalBorder),
                        modifier = Modifier.clickable { termFontSize = (termFontSize - 1.5f).coerceAtLeast(8.5f) }
                    ) {
                        Text("A-", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFD1D5DB), modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF232630),
                        border = BorderStroke(1.dp, p.darkTerminalBorder),
                        modifier = Modifier.clickable { termFontSize = (termFontSize + 1.5f).coerceAtMost(24f) }
                    ) {
                        Text("A+", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFD1D5DB), modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp))
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF232630),
                        border = BorderStroke(1.dp, p.darkTerminalBorder),
                        modifier = Modifier.clickable { onRunCommand("clear") }
                    ) {
                        Text(
                            com.kobrix.code.engine.core.KobrixI18n.trState("terminal_clear", "Clear"),
                            fontSize = 11.5.sp,
                            color = Color(0xFFD1D5DB),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) {
                            termFontSize = (termFontSize * zoom).coerceIn(8.5f, 24f)
                        }
                    }
                },
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(lines, key = { it.id }) { line ->
                val color = when {
                    line.isCommand -> p.crimsonBright
                    line.isError -> Color(0xFFF87171)
                    else -> Color(0xFFE5E7EB)
                }
                Text(
                    line.text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = termFontSize.sp,
                    lineHeight = (termFontSize * 1.42f).sp,
                    color = color
                )
            }
        }

        // Mobile Quick-Keys Bar (with one-tap Clipboard Paste)
        val quickTokens = listOf("Paste", "ls -la", "pwd", "uname -a", "env", "clear", "|", "~/", "./")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickTokens.forEach { tok ->
                val isPaste = tok == "Paste"
                Surface(
                    modifier = Modifier.clickable {
                        when {
                            isPaste -> {
                                val clip = clipboard.getText()?.text.orEmpty()
                                if (clip.isNotEmpty()) cmd += clip
                            }
                            tok in listOf("ls -la", "pwd", "uname -a", "env", "clear") -> onRunCommand(tok)
                            else -> cmd += tok
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isPaste) p.crimsonSoft else Color(0xFF1E2029),
                    border = BorderStroke(1.dp, if (isPaste) p.crimsonPrimary.copy(alpha = 0.5f) else p.darkTerminalBorder)
                ) {
                    Text(
                        tok,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = if (isPaste) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isPaste) p.crimsonBright else p.emeraldBadge
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF1E2029),
            border = BorderStroke(1.dp, p.darkTerminalBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$", fontFamily = FontFamily.Monospace, fontSize = 16.sp, color = p.emeraldBadge)
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = cmd,
                    onValueChange = { cmd = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Enter shell command…", fontSize = 13.sp, color = Color(0xFF71717A)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        onRunCommand(cmd)
                        cmd = ""
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color(0xFFF4F4F6),
                        unfocusedTextColor = Color(0xFFF4F4F6)
                    )
                )
                FilledIconButton(
                    onClick = {
                        onRunCommand(cmd)
                        cmd = ""
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = p.emeraldBadge)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Run", tint = Color(0xFF041A11))
                }
            }
        }
    }
}
