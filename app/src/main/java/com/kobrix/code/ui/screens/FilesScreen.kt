package com.kobrix.code.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.kobrix.code.ui.components.MarkdownText
import com.kobrix.code.ui.components.SyntaxHighlighter
import com.kobrix.code.ui.components.isImagePath
import com.kobrix.code.ui.components.isVideoPath
import com.kobrix.code.ui.theme.LocalKobrixPalette
import java.io.File

private fun isMarkdownFile(path: String): Boolean {
    val ext = path.substringAfterLast('.', "").lowercase()
    return ext in setOf("md", "mdx", "markdown", "mdown", "mdc")
}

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
    onCreateFolder: (String) -> Unit = {},
    onOpenPreview: (String) -> Unit
) {
    val p = LocalKobrixPalette.current
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("") }
    var createAsFolder by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<WorkspaceFileNode?>(null) }

    // Acode-style multi-tab open files bar
    val openTabs = remember { mutableStateListOf<String>() }
    LaunchedEffect(openedFilePath) {
        if (openedFilePath != null && openedFilePath !in openTabs) {
            openTabs.add(openedFilePath)
            if (openTabs.size > 8) openTabs.removeAt(0)
        }
    }

    if (openedFilePath != null) {
        val isMedia = isImagePath(openedFilePath) || isVideoPath(openedFilePath)
        val isMd = isMarkdownFile(openedFilePath)
        var editMode by remember(openedFilePath) { mutableStateOf(false) }
        var draft by remember(openedFilePath, openedFileContent) { mutableStateOf(openedFileContent) }
        var savedNotice by remember(openedFilePath) { mutableStateOf(false) }
        var codeFontSize by remember { mutableStateOf(12.5f) }
        val isDirty = draft != openedFileContent

        Column(modifier = Modifier.fillMaxSize()) {
            // Acode-style horizontal open-file tabs bar
            if (openTabs.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(p.cardElevated)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    openTabs.forEach { tabPath ->
                        val active = tabPath == openedFilePath
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) p.crimsonSoft else p.cardBg,
                            border = BorderStroke(1.dp, if (active) p.crimsonPrimary else p.cardStroke),
                            modifier = Modifier.clickable {
                                if (!active) {
                                    onOpenNode(
                                        WorkspaceFileNode(
                                            name = tabPath.substringAfterLast('/'),
                                            relativePath = tabPath,
                                            isDirectory = false,
                                            sizeBytes = 0L,
                                            modifiedMs = 0L
                                        )
                                    )
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tabPath.substringAfterLast('/'),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) p.crimsonPrimary else p.textSecondary,
                                    maxLines = 1
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Close tab",
                                    tint = if (active) p.crimsonPrimary else p.textMuted,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable {
                                            openTabs.remove(tabPath)
                                            if (active) {
                                                val fallback = openTabs.lastOrNull()
                                                if (fallback != null) {
                                                    onOpenNode(
                                                        WorkspaceFileNode(
                                                            name = fallback.substringAfterLast('/'),
                                                            relativePath = fallback,
                                                            isDirectory = false,
                                                            sizeBytes = 0L,
                                                            modifiedMs = 0L
                                                        )
                                                    )
                                                } else {
                                                    onCloseFile()
                                                }
                                            }
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // Editor Toolbar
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
                                isMd && !editMode -> "Markdown Preview"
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
                    if (!isMedia) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = p.cardElevated,
                                border = BorderStroke(1.dp, p.dividerHairline),
                                modifier = Modifier.clickable { codeFontSize = (codeFontSize - 1.5f).coerceAtLeast(8.5f) }
                            ) {
                                Text("A-", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = p.cardElevated,
                                border = BorderStroke(1.dp, p.dividerHairline),
                                modifier = Modifier.clickable { codeFontSize = (codeFontSize + 1.5f).coerceAtMost(26f) }
                            ) {
                                Text("A+", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = p.textSecondary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp))
                            }
                        }
                        Spacer(Modifier.width(4.dp))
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
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    codeFontSize = (codeFontSize * zoom).coerceIn(8.5f, 26f)
                                }
                            }
                        }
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
                                    fontSize = codeFontSize.sp,
                                    lineHeight = (codeFontSize * 1.5f).sp,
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
                                fontSize = codeFontSize.sp,
                                lineHeight = (codeFontSize * 1.5f).sp,
                                color = Color(0xFFF1F5F9)
                            ),
                            cursorBrush = SolidColor(p.crimsonBright),
                            modifier = Modifier.fillMaxWidth().padding(end = 32.dp)
                        )
                    }
                }
            } else if (isMd) {
                // Rendered Markdown preview for AGENTS.md, DESIGN.md, SKILL.md, README.md, etc.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(p.bgCanvas)
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp)
                ) {
                    MarkdownText(markdown = draft)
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
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    codeFontSize = (codeFontSize * zoom).coerceIn(8.5f, 26f)
                                }
                            }
                        }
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
                                    fontSize = codeFontSize.sp,
                                    lineHeight = (codeFontSize * 1.5f).sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = highlighted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = codeFontSize.sp,
                            lineHeight = (codeFontSize * 1.5f).sp,
                            color = Color(0xFFEAECEF)
                        )
                    }
                }
            }
        }
        return
    }

    // Acode-style File Manager Header + Quick Filter
    val filteredFiles = remember(files, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) files else files.filter { it.name.lowercase().contains(q) }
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

        // Quick search filter pill
        if (files.size > 4 || searchQuery.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                color = p.cardBg,
                border = BorderStroke(1.dp, p.cardStroke)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text("Filter files…", fontSize = 13.sp, color = p.textMuted)
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, color = p.textPrimary),
                            cursorBrush = SolidColor(p.crimsonPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear",
                            tint = p.textMuted,
                            modifier = Modifier.size(16.dp).clickable { searchQuery = "" }
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        if (filteredFiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(44.dp))
                    Text(
                        if (searchQuery.isBlank()) "No files in this folder yet" else "No matching files",
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary
                    )
                    Text("Tap + above to create a file (including AGENTS.md or DESIGN.md).", fontSize = 12.5.sp, color = p.textMuted)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredFiles, key = { it.relativePath }) { node ->
                    val isMd = isMarkdownFile(node.name)
                    val icon = when {
                        node.isDirectory -> Icons.Rounded.Folder
                        isImagePath(node.name) -> Icons.Rounded.Image
                        isVideoPath(node.name) -> Icons.Rounded.Videocam
                        isMd -> Icons.Rounded.Description
                        else -> Icons.Rounded.Code
                    }
                    val iconTint = when {
                        node.isDirectory -> p.amberBadge
                        isImagePath(node.name) || isVideoPath(node.name) -> p.emeraldBadge
                        isMd -> p.crimsonPrimary
                        else -> p.textSecondary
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
                            if (isMd && !node.isDirectory) {
                                Surface(shape = CircleShape, color = p.crimsonSoft) {
                                    Text("MD", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = p.crimsonPrimary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                            }
                            if (!node.isDirectory) {
                                Text("${node.sizeBytes} B", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
                                Spacer(Modifier.width(2.dp))
                            }
                            IconButton(
                                onClick = { pendingDelete = node },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = if (node.isDirectory) "Delete folder" else "Delete file",
                                    tint = p.crimsonPrimary.copy(alpha = 0.78f),
                                    modifier = Modifier.size(18.dp)
                                )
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
            title = { Text(if (createAsFolder) "Create Folder" else "Create File", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to "File", true to "Folder").forEach { (isFolder, label) ->
                            val selected = createAsFolder == isFolder
                            Surface(
                                shape = CircleShape,
                                color = if (selected) p.crimsonSoft else p.cardElevated,
                                border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { createAsFolder = isFolder }
                            ) {
                                Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) p.crimsonPrimary else p.textPrimary
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = newFileName,
                        onValueChange = { newFileName = it },
                        placeholder = {
                            Text(
                                if (createAsFolder) "e.g., src/components/ui"
                                else "e.g., main.py, src/App.tsx, AGENTS.md",
                                fontSize = 12.5.sp
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!createAsFolder) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(".kt", ".py", ".js", ".ts", ".tsx", ".html", ".css", ".json", ".md", ".sql", ".sh").forEach { ext ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = p.cardElevated,
                                    border = BorderStroke(1.dp, p.cardStroke),
                                    modifier = Modifier.clickable {
                                        val base = newFileName.trim().substringBeforeLast('.', newFileName.trim()).ifBlank { "file" }
                                        newFileName = base + ext
                                    }
                                ) {
                                    Text(ext, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textSecondary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = newFileName.trim()
                    if (trimmed.isNotEmpty()) {
                        if (createAsFolder) onCreateFolder(trimmed) else onCreateFile(trimmed)
                    }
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
            title = { Text(if (node.isDirectory) "Delete folder & contents?" else "Delete file?", fontWeight = FontWeight.Bold) },
            text = { Text(node.relativePath, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    if (node.isDirectory) {
                        openTabs.removeAll { it == node.relativePath || it.startsWith("${node.relativePath}/") }
                    } else {
                        openTabs.remove(node.relativePath)
                    }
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
