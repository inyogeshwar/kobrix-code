package com.kobrix.code.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.kobrix.code.core.model.ChatSessionSummary
import com.kobrix.code.engine.ExecutionTarget
import com.kobrix.code.engine.backup.BackupArchiveInfo
import com.kobrix.code.ui.theme.KobrixAuraBackground
import com.kobrix.code.ui.theme.LocalKobrixPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsHomeScreen(
    sessions: List<ChatSessionSummary>,
    runningSessionIds: Set<String> = emptySet(),
    workspaces: List<String>,
    executionTarget: ExecutionTarget,
    activeEngineName: String,
    backups: List<BackupArchiveInfo>,
    backupStatus: String?,
    onOpenSession: (ChatSessionSummary) -> Unit,
    onCreateSession: (folderName: String, projectName: String, copyFromWorkspace: String?) -> Unit,
    onRenameSession: (String, String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onShareSession: (ChatSessionSummary) -> Unit = {},
    onExportSession: (ChatSessionSummary, Uri) -> Unit = { _, _ -> },
    onRefresh: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFilesDrawer: () -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreBackup: (String) -> Unit
) {
    val p = LocalKobrixPalette.current
    var searchQuery by remember { mutableStateOf("") }
    var showNewSessionModal by remember { mutableStateOf(false) }
    var showBackupSheet by remember { mutableStateOf(false) }
    var renamingSession by remember { mutableStateOf<ChatSessionSummary?>(null) }
    var deletingSession by remember { mutableStateOf<ChatSessionSummary?>(null) }
    var pendingExportSession by remember { mutableStateOf<ChatSessionSummary?>(null) }

    val exportDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        val sess = pendingExportSession
        pendingExportSession = null
        if (uri != null && sess != null) {
            onExportSession(sess, uri)
        }
    }

    val filtered = remember(sessions, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) sessions else sessions.filter {
            it.title.lowercase().contains(q) ||
                it.workspaceName.lowercase().contains(q) ||
                it.engineLabel.lowercase().contains(q)
        }
    }

    KobrixAuraBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Top Header Bar (Kobrix Code Chats header)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 10.dp, top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = com.kobrix.code.engine.core.KobrixI18n.trState("nav_chats", "Chats"),
                        fontSize = 27.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.crimsonPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showBackupSheet = true }) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = "Backup & Restore", tint = p.textPrimary.copy(alpha = 0.78f))
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = p.textPrimary.copy(alpha = 0.78f))
                    }
                    IconButton(onClick = onOpenBrowser) {
                        Icon(Icons.Rounded.Language, contentDescription = "Browser", tint = p.textPrimary.copy(alpha = 0.78f))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = p.textPrimary.copy(alpha = 0.78f))
                    }
                }

                // Rounded Search Bar Pill
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(26.dp),
                    color = p.inputPillBg,
                    border = BorderStroke(1.dp, p.cardStroke),
                    shadowElevation = 2.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                com.kobrix.code.engine.core.KobrixI18n.trState("home_search_chats", "Search chats"),
                                color = p.textMuted,
                                fontSize = 15.sp
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = p.textPrimary, fontSize = 15.sp),
                            cursorBrush = SolidColor(p.crimsonPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Live CLI Status Pill
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke),
                        shadowElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(p.emeraldBadge, CircleShape)
                            )
                            Spacer(Modifier.width(7.dp))
                            val targetTag = when (executionTarget) {
                                ExecutionTarget.LOCAL_SANDBOX -> "Kobrix CLI agent"
                                ExecutionTarget.PROOT_CLI -> "Kobrix PRoot CLI"
                                ExecutionTarget.REMOTE_SSH -> "SSH remote agent"
                            }
                            Text(
                                text = buildString {
                                    append("live · $targetTag ($activeEngineName)")
                                    if (runningSessionIds.isNotEmpty()) {
                                        append(" · ${runningSessionIds.size} running")
                                    }
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (runningSessionIds.isNotEmpty()) p.crimsonPrimary else p.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Sessions List
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Surface(
                                shape = CircleShape,
                                color = p.crimsonSoft,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Bolt, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(30.dp))
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "No sessions yet",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = p.textPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Tap + New session below to start coding with Kobrix.",
                                fontSize = 13.5.sp,
                                color = p.textSecondary
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 98.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { item ->
                            SessionCard(
                                session = item,
                                isRunning = item.id in runningSessionIds,
                                onClick = { onOpenSession(item) },
                                onRename = { renamingSession = item },
                                onShare = { onShareSession(item) },
                                onExport = {
                                    pendingExportSession = item
                                    val safeName = item.title.lowercase().replace(Regex("[^a-z0-9._-]+"), "").ifBlank { "session" }
                                    exportDocLauncher.launch("$safeName.kobrixchat.zip")
                                },
                                onDelete = { deletingSession = item }
                            )
                        }
                    }
                }
            }

            // Floating + New session Pill CTA
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 18.dp)
                    .clickable { showNewSessionModal = true },
                shape = CircleShape,
                color = p.crimsonPrimary,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        com.kobrix.code.engine.core.KobrixI18n.trState("home_new_session", "New session"),
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp
                    )
                }
            }
        }
    }

    if (showNewSessionModal) {
        NewSessionModal(
            workspaces = workspaces,
            onDismiss = { showNewSessionModal = false },
            onStart = { folder, name, copyFrom ->
                showNewSessionModal = false
                onCreateSession(folder, name, copyFrom)
            }
        )
    }

    renamingSession?.let { target ->
        var draft by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renamingSession = null },
            containerColor = p.cardBg,
            title = { Text("Rename session", fontWeight = FontWeight.Bold, color = p.textPrimary) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    label = { Text("Session title") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (draft.isNotBlank()) onRenameSession(target.id, draft.trim())
                    renamingSession = null
                }) {
                    Text("Save", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingSession = null }) {
                    Text("Cancel", color = p.textSecondary)
                }
            }
        )
    }

    deletingSession?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingSession = null },
            containerColor = p.cardBg,
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = p.crimsonPrimary) },
            title = { Text("Delete session?", fontWeight = FontWeight.Bold, color = p.textPrimary) },
            text = { Text(target.title, color = p.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteSession(target.id)
                    deletingSession = null
                }) {
                    Text("Delete", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingSession = null }) {
                    Text("Cancel", color = p.textSecondary)
                }
            }
        )
    }

    if (showBackupSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBackupSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.bgCanvas,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Backup, Restore & Files",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary
                )
                Text(
                    text = "Export all chats and workspace projects to a portable ZIP archive (saves in app backups and Download/KobrixCode/backups when writable).",
                    fontSize = 13.sp,
                    color = p.textSecondary
                )
                if (!backupStatus.isNullOrBlank()) {
                    Text(
                        text = backupStatus,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.crimsonPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onCreateBackup,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                    ) {
                        Text("Backup Now (ZIP)", color = Color.White, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            showBackupSheet = false
                            onOpenFilesDrawer()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Browse Files", color = p.textPrimary, fontSize = 13.sp)
                    }
                }
                if (backups.isNotEmpty()) {
                    Text("Saved Backups (${backups.size})", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = p.textPrimary)
                    LazyColumn(
                        modifier = Modifier.height(210.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(backups, key = { it.absolutePath }) { b ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = p.cardBg,
                                border = BorderStroke(1.dp, p.cardStroke)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(b.fileName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${(b.sizeBytes / 1024).coerceAtLeast(1)} KB", fontSize = 11.5.sp, color = p.textMuted)
                                    }
                                    TextButton(onClick = { onRestoreBackup(b.absolutePath) }) {
                                        Text("Restore", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionCard(
    session: ChatSessionSummary,
    isRunning: Boolean = false,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    val p = LocalKobrixPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke),
        shadowElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = if (isRunning) p.crimsonPrimary.copy(alpha = 0.14f) else p.crimsonSoft
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.4.dp,
                            color = p.crimsonPrimary
                        )
                    } else if (session.isLiveCli) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Text(
                            text = session.title.firstOrNull()?.uppercase() ?: "K",
                            color = p.crimsonPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (session.isLiveCli) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        text = session.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.5.sp,
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${session.workspaceName} · ${session.engineLabel}",
                    fontSize = 12.5.sp,
                    color = p.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            if (isRunning) {
                Surface(
                    shape = CircleShape,
                    color = p.crimsonPrimary.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, p.crimsonPrimary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .background(p.crimsonPrimary, CircleShape)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Running",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.crimsonPrimary
                        )
                    }
                }
            } else {
                Text(
                    text = formatRelativeTime(session.updatedAtMs),
                    fontSize = 12.sp,
                    color = p.textMuted
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = p.textSecondary, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = p.cardBg
                ) {
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(18.dp)) },
                        text = { Text("Rename", color = p.textPrimary) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(18.dp)) },
                        text = { Text("Share chat", color = p.textPrimary) },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, tint = p.textPrimary, modifier = Modifier.size(18.dp)) },
                        text = { Text("Export to file", color = p.textPrimary) },
                        onClick = {
                            menuExpanded = false
                            onExport()
                        }
                    )
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp)) },
                        text = { Text("Delete", color = p.crimsonPrimary) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NewSessionModal(
    workspaces: List<String>,
    onDismiss: () -> Unit,
    onStart: (folderName: String, projectName: String, copyFromWorkspace: String?) -> Unit
) {
    val p = LocalKobrixPalette.current
    var folderPath by remember { mutableStateOf("") }
    var projectName by remember { mutableStateOf("") }
    var showCopyPicker by remember { mutableStateOf(false) }
    var copySource by remember { mutableStateOf<String?>(null) }
    var copySourceFolder by remember { mutableStateOf("") }
    var copyWhat by remember { mutableStateOf("") }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val resolved = resolveSafTreePath(uri)
            folderPath = resolved
            if (projectName.isBlank()) {
                projectName = resolved.trimEnd('/').substringAfterLast('/').ifBlank { "my-project" }
            }
        }
    }

    val sourcePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val resolved = resolveSafTreePath(uri)
            copySourceFolder = resolved
            copySource = resolved.trimEnd('/').substringAfterLast('/')
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = p.cardBg,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Text(
                    text = com.kobrix.code.engine.core.KobrixI18n.trState("home_new_session", "New session"),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textPrimary
                )
                Spacer(Modifier.height(14.dp))

                // Native Android Folder Picker Pill (matches 244186.mp4)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { folderPickerLauncher.launch(null) },
                    shape = CircleShape,
                    color = p.crimsonSoft
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Choose project folder",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.crimsonPrimary
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = folderPath,
                    onValueChange = { folderPath = it },
                    label = { Text("Project folder (optional)", fontSize = 12.sp) },
                    placeholder = { Text("/storage/emulated/0/Documents/...", fontSize = 12.5.sp, color = p.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.crimsonPrimary,
                        unfocusedBorderColor = p.cardStroke,
                        focusedLabelColor = p.crimsonPrimary,
                        unfocusedLabelColor = p.textMuted
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Project name", fontSize = 12.sp) },
                    placeholder = { Text("e.g. chai-simulator-3d", fontSize = 13.sp, color = p.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.crimsonPrimary,
                        unfocusedBorderColor = p.cardStroke,
                        focusedLabelColor = p.crimsonPrimary,
                        unfocusedLabelColor = p.textMuted
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = if (copySource == null && copySourceFolder.isBlank()) {
                        "Copy from another project (optional)"
                    } else {
                        "Copying from: ${copySource ?: copySourceFolder}"
                    },
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = p.crimsonPrimary,
                    modifier = Modifier.clickable { showCopyPicker = !showCopyPicker }
                )

                AnimatedVisibility(visible = showCopyPicker) {
                    Column(
                        modifier = Modifier.padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (copySource != null || copySourceFolder.isNotBlank()) {
                            Text(
                                text = "Do not copy from another project",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.crimsonPrimary,
                                modifier = Modifier.clickable {
                                    copySource = null
                                    copySourceFolder = ""
                                    copyWhat = ""
                                }
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { sourcePickerLauncher.launch(null) },
                            shape = CircleShape,
                            color = p.crimsonSoft
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Choose source project",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = p.crimsonPrimary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            workspaces.forEach { ws ->
                                val selected = copySource == ws
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) p.crimsonSoft else p.cardElevated,
                                    border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke),
                                    modifier = Modifier.clickable {
                                        copySource = if (selected) null else ws
                                        if (!selected) copySourceFolder = ""
                                    }
                                ) {
                                    Text(
                                        text = ws,
                                        fontSize = 12.sp,
                                        color = if (selected) p.crimsonPrimary else p.textPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = copySourceFolder,
                            onValueChange = { copySourceFolder = it },
                            label = { Text("Source project folder", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = copyWhat,
                            onValueChange = { copyWhat = it },
                            label = { Text("What to copy (empty = everything)", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "The agent studies this project (read-only), then rebuilds the features, UI and logic inside the current project, following the current project's structure, naming, theme and dependencies.",
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = p.textMuted
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { onStart(folderPath.trim(), projectName.trim(), copySource) }) {
                        Text("Start", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                    }
                }
            }
        }
    }
}

private fun resolveSafTreePath(uri: Uri): String {
    val lastSeg = uri.lastPathSegment ?: return uri.toString()
    if (lastSeg.startsWith("primary:")) {
        return "/storage/emulated/0/" + lastSeg.removePrefix("primary:").trimStart('/')
    }
    return uri.toString()
}

private fun formatRelativeTime(timestampMs: Long): String {
    val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val mins = diff / 60_000L
    val hours = mins / 60L
    val days = hours / 24L
    return when {
        mins < 2 -> "Just now"
        mins < 60 -> "${mins}m ago"
        hours < 24 -> if (hours == 1L) "1 hour ago" else "$hours hours ago"
        days == 1L -> "Yesterday"
        else -> "$days days ago"
    }
}
