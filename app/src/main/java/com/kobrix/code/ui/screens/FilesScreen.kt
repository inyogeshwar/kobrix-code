package com.kobrix.code.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.WorkspaceFileNode
import com.kobrix.code.ui.components.SyntaxHighlighter
import com.kobrix.code.ui.theme.KobrixColors

@Composable
fun FilesScreen(
    workspaceName: String,
    currentFolder: String,
    files: List<WorkspaceFileNode>,
    openedFilePath: String?,
    openedFileContent: String,
    onOpenNode: (WorkspaceFileNode) -> Unit,
    onCloseFile: () -> Unit,
    onNavigateUp: () -> Unit,
    onRefresh: () -> Unit,
    onCreateFile: (String) -> Unit,
    onOpenPreview: (String) -> Unit
) {
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("") }

    if (openedFilePath != null) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = KobrixColors.SurfaceDark, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCloseFile) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = KobrixColors.CyanAccent)
                    }
                    Text(
                        openedFilePath,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = KobrixColors.TextPrimary,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (openedFilePath.endsWith(".html", ignoreCase = true) || openedFilePath.endsWith(".htm", ignoreCase = true)) {
                        IconButton(onClick = { onOpenPreview(openedFilePath) }) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Live Preview", tint = KobrixColors.EmeraldOk)
                        }
                    }
                }
            }
            val ext = openedFilePath.substringAfterLast('.', "")
            val highlighted = remember(openedFileContent, ext) {
                SyntaxHighlighter.highlight(openedFileContent, ext)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color(0xFF191A1F))
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Row {
                    val lineCount = openedFileContent.lines().size
                    Column {
                        for (idx in 1..lineCount) {
                            Text(
                                idx.toString().padStart(4, ' '),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = androidx.compose.ui.graphics.Color(0xFF6B7280)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = highlighted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = androidx.compose.ui.graphics.Color(0xFFEAECEF)
                    )
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (currentFolder.isNotBlank()) {
                IconButton(onClick = onNavigateUp) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up", tint = KobrixColors.CyanAccent)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(workspaceName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = KobrixColors.TextPrimary)
                Text(
                    if (currentFolder.isBlank()) "/workspace" else "/workspace/$currentFolder",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = KobrixColors.TextMuted
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = KobrixColors.TextSecondary)
            }
            IconButton(onClick = { showNewFileDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "New File", tint = KobrixColors.CyanAccent)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(files, key = { it.relativePath }) { node ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenNode(node) },
                    colors = CardDefaults.cardColors(containerColor = KobrixColors.CardSurface),
                    border = BorderStroke(1.dp, KobrixColors.BorderSubtle),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (node.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                            contentDescription = null,
                            tint = if (node.isDirectory) KobrixColors.AmberWarn else KobrixColors.CyanAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(node.name, fontSize = 14.sp, color = KobrixColors.TextPrimary, modifier = Modifier.weight(1f))
                        if (!node.isDirectory) {
                            Text("${node.sizeBytes} B", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = KobrixColors.TextMuted)
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create File") },
            text = {
                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    placeholder = { Text("e.g., main.py or notes.md") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCreateFile(newFileName)
                    newFileName = ""
                    showNewFileDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }
}
