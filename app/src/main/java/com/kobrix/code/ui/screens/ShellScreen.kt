package com.kobrix.code.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.TerminalLine
import com.kobrix.code.ui.theme.KobrixColors

@Composable
fun ShellScreen(
    lines: List<TerminalLine>,
    onRunCommand: (String) -> Unit
) {
    var cmd by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(KobrixColors.ObsidianBg)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(lines, key = { it.id }) { line ->
                val color = when {
                    line.isCommand -> KobrixColors.CyanAccent
                    line.isError -> KobrixColors.CoralError
                    else -> KobrixColors.TextPrimary
                }
                Text(line.text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = color)
            }
        }

        // Mobile Quick-Keys Bar
        val quickTokens = listOf("ls -la", "pwd", "uname -a", "env", "clear", "|", "~/", "./")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickTokens.forEach { tok ->
                Surface(
                    modifier = Modifier.clickable {
                        if (tok in listOf("ls -la", "pwd", "uname -a", "env", "clear")) {
                            onRunCommand(tok)
                        } else {
                            cmd += tok
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = KobrixColors.CardSurface,
                    border = BorderStroke(1.dp, KobrixColors.BorderSubtle)
                ) {
                    Text(
                        tok,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = KobrixColors.CyanAccent
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            shape = RoundedCornerShape(14.dp),
            color = KobrixColors.CardSurface,
            border = BorderStroke(1.dp, KobrixColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("$", fontFamily = FontFamily.Monospace, fontSize = 16.sp, color = KobrixColors.EmeraldOk)
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = cmd,
                    onValueChange = { cmd = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Enter shell command…", fontSize = 13.sp, color = KobrixColors.TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        onRunCommand(cmd)
                        cmd = ""
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = KobrixColors.TextPrimary,
                        unfocusedTextColor = KobrixColors.TextPrimary
                    )
                )
                FilledIconButton(
                    onClick = {
                        onRunCommand(cmd)
                        cmd = ""
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = KobrixColors.EmeraldOk)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Run", tint = Color(0xFF041A11))
                }
            }
        }
    }
}
