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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.WorkspaceFileNode
import com.kobrix.code.ui.components.InlineMediaCard
import com.kobrix.code.ui.components.SyntaxHighlighter
import com.kobrix.code.ui.components.isImagePath
import com.kobrix.code.ui.components.isVideoPath
import com.kobrix.code.ui.theme.LocalKobrixPalette
import java.io.File

@Composable
fun FilesScreen(
    workspaceName: String,
    workspaceRootPath: String = "",
    currentFolder: String,
    files: List<WorkspaceFileNode>,
    openedFilePath: String?,
    openedFileContent: String,
    onOpenNode: (WorkspaceFileNode) -> Unit,
    onCloseFile: () -> Unit,
    onSaveFile: (relativePath: String, content: String) -> Unit = { _, _ -> },
    onDeleteFile: (relativePath: String) -> Unit = {},
    onNavigateUp: () -> Unit,
    onRefresh: () -> Unit,
    onCreateFile: (String) -> Unit,
    onOpenPreview: (String) -> Unit
) {
    val p = LocalKobrixPalette.current
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<WorkspaceFileNode?>(null) }

    if (openedFilePath != null) {
        val isMedia = isImagePath(openedFilePath) || isVideoPath(openedFilePath)
        var editMode by remember(openedFilePath) { mutableStateOf(false) }
        var draft by remember(openedFilePath, openedFileContent) { mutableStateOf(openedFileContent) }
        var savedNotice by remember(openedFilePath) { mutableStateOf(false) }
        val isDirty = draft != openedFileContent

        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = p.cardBg, modifier = Modifier.fillMaxWidth(), border = BorderStroke(1.dp, p.cardStroke)) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCloseFile) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = p.crimsonPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            openedFilePath.substringAfterLast('/'),
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = p.textPrimary,
                            fontSize = 13.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            when {
                                isDirty -> "Unsaved changes"
                                savedNotice -> "Saved ✓"
                                else -> openedFilePath
                            },
                            fontSize = 10.5.sp,
                            color = when {
                                isDirty -> p.crimsonPrimary
                                savedNotice -> p.emeraldBadge
                                else -> p.textMuted
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!isMedia) {
                        IconButton(onClick = { editMode = !editMode }) {
                            Icon(
                                if (editMode) Icons.Rounded.Visibility else Icons.Rounded.Edit,
                                contentDescription = if (editMode) "Preview" else "Edit",
                                tint = p.textPrimary
                            )
                        }
                        if (editMode || isDirty) {
                            Surface(
                                shape = CircleShape,
                                color = if (isDirty) p.crimsonPrimary else p.cardElevated,
                                modifier = Modifier.clickable {
                                    onSaveFile(openedFilePath, draft)
                                    savedNotice = true
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Save, contentDescription = "Save", tint = if (isDirty) Color.White else p.textSecondary, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (isDirty) Color.White else p.textSecondary)
                                }
                            }
                        }
                    }
                    if (openedFilePath.endsWith(".html", ignoreCase = true) || openedFilePath.endsWith(".htm", ignoreCase = true)) {
                        IconButton(onClick = { onOpenPreview(openedFilePath) }) {
                            Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Live Preview", tint = p.emeraldBadge)
                        }
                    }
                }
            }

            if (isMedia && workspaceRootPath.isNotBlank()) {
                val mediaFile = File(workspaceRootPath, openedFilePath)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (mediaFile.exists()) {
                        InlineMediaCard(file = mediaFile)
                    } else {
                        Text("Media file not found: $openedFilePath", color = p.textMuted)
                    }
                }
            } else if (editMode) {
                val lineCount = draft.lines().size.coerceAtLeast(1)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF14161D))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Row {
                        Column {
                            for (idx in 1..lineCount) {
                                Text(
                                    idx.toString().padStart(4, ' '),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.5.sp,
                                    lineHeight = 19.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        BasicTextField(
                            value = draft,
                            onValueChange = {
                                draft = it
                                savedNotice = false
                            },
                            textStyle = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                color = Color(0xFFF1F5F9)
                            ),
                            cursorBrush = SolidColor(p.crimsonBright),
                            modifier = Modifier.fillMaxWidth().padding(end = 32.dp)
                        )
                    }
                }
            } else {
                val ext = openedFilePath.substringAfterLast('.', "")
                val highlighted = remember(draft, ext) {
                    SyntaxHighlighter.highlight(draft, ext)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF14161D))
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Row {
                        val lineCount = draft.lines().size
                        Column {
                            for (idx in 1..lineCount) {
                                Text(
                                    idx.toString().padStart(4, ' '),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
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
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up", tint = p.crimsonPrimary)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(workspaceName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = p.textPrimary)
                Text(
                    text = buildString {
                        append(workspaceRootPath.ifBlank { "/workspace" })
                        if (currentFolder.isNotBlank()) append("/$currentFolder")
                    },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    color = p.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = p.textSecondary)
            }
            IconButton(onClick = { showNewFileDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "New File", tint = p.crimsonPrimary)
            }
        }

        if (files.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(44.dp))
                    Text("No files in this folder yet", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                    Text("Tap + above to create a file or ask the agent to generate code.", fontSize = 12.5.sp, color = p.textMuted)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(files, key = { it.relativePath }) { node ->
                    val icon = when {
                        node.isDirectory -> Icons.Rounded.Folder
                        isImagePath(node.name) -> Icons.Rounded.Image
                        isVideoPath(node.name) -> Icons.Rounded.Videocam
                        else -> Icons.Rounded.Description
                    }
                    val iconTint = when {
                        node.isDirectory -> p.amberBadge
                        isImagePath(node.name) || isVideoPath(node.name) -> p.emeraldBadge
                        else -> p.crimsonPrimary
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenNode(node) },
                        colors = CardDefaults.cardColors(containerColor = p.cardBg),
                        border = BorderStroke(1.dp, p.cardStroke),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(node.name, fontSize = 14.sp, color = p.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (!node.isDirectory) {
                                Text("${node.sizeBytes} B", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
                                Spacer(Modifier.width(4.dp))
                                IconButton(onClick = { pendingDelete = node }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = p.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            containerColor = p.cardBg,
            title = { Text("Create File", fontWeight = FontWeight.Bold) },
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
                }) { Text("Create", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingDelete?.let { node ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = p.cardBg,
            title = { Text("Delete file?", fontWeight = FontWeight.Bold) },
            text = { Text(node.relativePath, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteFile(node.relativePath)
                    pendingDelete = null
                }) { Text("Delete", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}
