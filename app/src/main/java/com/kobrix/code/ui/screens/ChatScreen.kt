package com.kobrix.code.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.AgentMode
import com.kobrix.code.core.model.AgentStepItem
import com.kobrix.code.core.model.AgentStepStatus
import com.kobrix.code.core.model.ChatMessageUi
import com.kobrix.code.core.model.ChatSessionSummary
import com.kobrix.code.core.model.MascotState
import com.kobrix.code.core.model.MessageRole
import com.kobrix.code.core.model.PendingApproval
import com.kobrix.code.core.model.PendingQuestion
import com.kobrix.code.core.model.ReasoningEffort
import com.kobrix.code.core.model.SubagentState
import com.kobrix.code.core.model.SubagentStatus
import com.kobrix.code.core.model.TokenUsage
import com.kobrix.code.core.model.ToolExecutionItem
import com.kobrix.code.core.model.ToolStatus
import com.kobrix.code.engine.workspace.WorkspaceCommand
import com.kobrix.code.ui.components.InlineMediaCard
import com.kobrix.code.ui.components.KobrixEmblem
import com.kobrix.code.ui.components.KobrixMascot
import com.kobrix.code.ui.components.MarkdownText
import com.kobrix.code.ui.components.resolveInlineMediaFiles
import com.kobrix.code.ui.theme.KobrixAuraBackground
import com.kobrix.code.ui.theme.LocalKobrixPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    session: ChatSessionSummary,
    messages: List<ChatMessageUi>,
    isBusy: Boolean,
    activeFocus: String? = null,
    agentSteps: List<AgentStepItem> = emptyList(),
    subagents: List<SubagentState> = emptyList(),
    activeModelDisplayName: String,
    activeModelId: String,
    workspaceRootPath: String = "",
    agentMode: AgentMode,
    reasoningEffort: ReasoningEffort,
    showMascot: Boolean = true,
    pendingApproval: PendingApproval?,
    pendingQuestion: PendingQuestion? = null,
    customCommands: List<WorkspaceCommand>,
    onBackToChats: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenShell: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenModelSheet: () -> Unit,
    onCycleMode: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onStop: () -> Unit,
    onApprove: (Boolean) -> Unit,
    onAlwaysAllow: () -> Unit = { onApprove(true) },
    onAnswerQuestion: (String) -> Unit = {},
    onRevertDiff: (String, String) -> Unit,
    onOpenPreview: (String) -> Unit,
    onAttachUri: (Uri) -> String = { "" }
) {
    val p = LocalKobrixPalette.current
    val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val isCompactPhone = screenWidthDp < 360
    val composerOuterPad = if (isCompactPhone) 10.dp else 14.dp
    var input by remember { mutableStateOf("") }
    var composerFocused by remember { mutableStateOf(false) }
    var showPlusTools by remember { mutableStateOf(false) }
    var showStopConfirm by remember { mutableStateOf(false) }
    val queuedPrompts = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    var pendingImmediateSend by remember { mutableStateOf<String?>(null) }
    var wasBusy by remember { mutableStateOf(isBusy) }
    LaunchedEffect(isBusy, pendingImmediateSend) {
        if (!isBusy && pendingImmediateSend != null) {
            val urgent = pendingImmediateSend
            pendingImmediateSend = null
            if (!urgent.isNullOrBlank()) onSendPrompt(urgent)
        } else if (wasBusy && !isBusy && queuedPrompts.isNotEmpty()) {
            val next = queuedPrompts.removeAt(0)
            onSendPrompt(next)
        }
        wasBusy = isBusy
    }
    val mentionQuery = remember(input) {
        Regex("(?:^|\\s)@([^\\s@]*)$").find(input)?.groupValues?.getOrNull(1)
    }
    val workspaceMentionFiles = remember(workspaceRootPath, mentionQuery) {
        if (mentionQuery == null || workspaceRootPath.isBlank()) {
            emptyList()
        } else {
            runCatching {
                val root = java.io.File(workspaceRootPath)
                if (!root.exists() || !root.isDirectory) emptyList()
                else {
                    val skipped = setOf(".git", "build", "node_modules", ".gradle", ".idea", ".kotlin")
                    val q = mentionQuery.lowercase()
                    root.walkTopDown()
                        .maxDepth(4)
                        .onEnter { dir -> dir.name !in skipped && !dir.name.startsWith(".") }
                        .filter { it.isFile }
                        .map { it.relativeTo(root).path.replace('\\', '/') }
                        .filter { q.isEmpty() || it.lowercase().contains(q) }
                        .take(24)
                        .toList()
                }
            }.getOrDefault(emptyList())
        }
    }
    val formatOutgoingPrompt: (String) -> String = { raw ->
        val trimmed = raw.trim()
        if (trimmed.startsWith("/btw ", ignoreCase = true)) {
            val sideQ = trimmed.substring(5).trim()
            "[Side question — answer concisely without modifying any files] $sideQ"
        } else {
            trimmed
        }
    }
    val showComposerControls = (composerFocused || input.isNotBlank() || isBusy) && pendingQuestion == null
    var inspectedTool by remember { mutableStateOf<ToolExecutionItem?>(null) }
    var inspectedSubagent by remember { mutableStateOf<SubagentState?>(null) }
    val pendingImages = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    val pendingFiles = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val rel = onAttachUri(uri)
            if (rel.isNotBlank() && rel !in pendingImages) pendingImages.add(rel)
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val rel = onAttachUri(uri)
            if (rel.isNotBlank() && rel !in pendingFiles) pendingFiles.add(rel)
        }
    }

    val buildOutgoingWithAttachments: (String) -> String = { raw ->
        val imgTags = pendingImages.joinToString(" ") { "[Attached image: $it]" }
        val fileTags = pendingFiles.joinToString(" ") { "[Attached file: $it]" }
        val body = formatOutgoingPrompt(raw)
        listOf(imgTags, fileTags, body).filter { it.isNotBlank() }.joinToString("\n")
    }

    val showScrollDown by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            messages.isNotEmpty() && lastVisible < messages.lastIndex
        }
    }

    // Jump straight to latest message whenever a session is opened
    LaunchedEffect(session.id, workspaceRootPath) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex, 100_000)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val lastMsg = messages.lastOrNull()
    LaunchedEffect(
        lastMsg?.isStreaming,
        lastMsg?.text?.length,
        lastMsg?.thinking?.length,
        lastMsg?.toolExecutions?.size
    ) {
        if (messages.isNotEmpty() && !listState.isScrollInProgress) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (lastVisible >= messages.lastIndex) {
                listState.scrollToItem(messages.lastIndex, 100_000)
            }
        }
    }

    val mascotState = remember(isBusy, messages) {
        val last = messages.lastOrNull()
        when {
            isBusy && last?.toolExecutions?.any { it.status == ToolStatus.RUNNING } == true -> MascotState.CODING
            isBusy -> MascotState.THINKING
            last != null && last.role == MessageRole.ASSISTANT && !last.isStreaming && last.text.isNotBlank() -> MascotState.CELEBRATING
            else -> MascotState.IDLE
        }
    }

    KobrixAuraBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Kobrix Top App Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackToChats) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Chats", tint = p.textPrimary)
                }
                Icon(
                    Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                val totalTokens = remember(messages) {
                    messages.sumOf { (it.tokensUsed?.inputTokens ?: 0) + (it.tokensUsed?.outputTokens ?: 0) }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.title.ifBlank { "Untitled session" },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (totalTokens > 0) {
                        val tokStr = if (totalTokens >= 1000) "${"%.1f".format(totalTokens / 1000.0)}k tok" else "$totalTokens tok"
                        Text(
                            text = tokStr,
                            fontSize = 11.sp,
                            color = p.textMuted
                        )
                    }
                }
                IconButton(onClick = onOpenFiles) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = "Project Files", tint = p.textPrimary.copy(alpha = 0.78f))
                }
                IconButton(onClick = onOpenBrowser) {
                    Icon(Icons.Rounded.Language, contentDescription = "Browser", tint = p.textPrimary.copy(alpha = 0.78f))
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = p.textPrimary.copy(alpha = 0.78f))
                }
            }

            // Live Focus, Ordered Steps & Synchronized Subagents Strip
            if (!activeFocus.isNullOrBlank() || agentSteps.isNotEmpty() || subagents.isNotEmpty()) {
                AgentOrchestrationStrip(
                    activeFocus = activeFocus,
                    steps = agentSteps,
                    subagents = subagents,
                    onInspectSubagent = { inspectedSubagent = it }
                )
            }

            // Chat Feed Area
            Box(modifier = Modifier.weight(1f)) {
                if (messages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.height(14.dp))
                        KobrixEmblem(size = 48.dp, withRing = true)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = com.kobrix.code.engine.core.KobrixI18n.trState("home_empty_title", "What do you want to build today?"),
                            fontFamily = FontFamily.Serif,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = p.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = com.kobrix.code.engine.core.KobrixI18n.trState("home_empty_subtitle", "Turn an idea into your next project."),
                            fontSize = 13.5.sp,
                            color = p.textMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(22.dp))
                        val starters = listOf(
                            "Explain this project" to "Explain this project",
                            "Find and fix bugs" to "Find and fix bugs in this project",
                            "Write tests for this code" to "Write tests for this code",
                            "/init" to "/init"
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            starters.forEach { (label, promptText) ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { input = promptText },
                                    shape = RoundedCornerShape(18.dp),
                                    color = p.cardBg,
                                    border = BorderStroke(1.dp, p.cardStroke)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = p.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = p.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Model -> $activeModelId",
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            color = p.textMuted
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 58.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            if (msg.role == MessageRole.USER) {
                                val userMedia = remember(msg.text, workspaceRootPath) {
                                    resolveInlineMediaFiles(workspaceRootPath, msg.text)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    UserPillBubble(
                                        text = msg.text,
                                        onEditRecall = {
                                            input = msg.text
                                            composerFocused = true
                                        }
                                    )
                                    userMedia.forEach { file ->
                                        InlineMediaCard(file = file, modifier = Modifier.padding(start = 36.dp))
                                    }
                                }
                            } else {
                                AssistantTimelineTurn(
                                    msg = msg,
                                    workspaceRootPath = workspaceRootPath,
                                    onInspectTool = { inspectedTool = it },
                                    onRevertDiff = onRevertDiff,
                                    onOpenPreview = onOpenPreview
                                )
                            }
                        }
                        if (isBusy) {
                            item(key = "streaming_footer") {
                                StreamingThinkingRow()
                            }
                        }
                    }
                }

                // Centered Floating Scroll-to-Bottom Button (matches 245167.mp4 11:18)
                if (showScrollDown) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .size(38.dp)
                            .clickable {
                                coroutineScope.launch {
                                    listState.animateScrollToItem(messages.lastIndex)
                                }
                            },
                        shape = CircleShape,
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke),
                        shadowElevation = 6.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Bottom", tint = p.textPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Running Mascot patrolling smoothly across the composer top edge (hidden during overlays/keyboard)
                @OptIn(ExperimentalLayoutApi::class)
                val imeVisible = WindowInsets.isImeVisible
                if (showMascot && pendingApproval == null && pendingQuestion == null && !imeVisible) {
                    val patrolTransition = rememberInfiniteTransition(label = "mascotPatrol")
                    val patrolX by patrolTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 4200, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "patrolX"
                    )
                    val hopY by patrolTransition.animateFloat(
                        initialValue = 0f,
                        targetValue = -6f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 360, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "hopY"
                    )
                    var lastPatrolX by remember { mutableStateOf(0f) }
                    val facingLeft = isBusy && patrolX < lastPatrolX
                    LaunchedEffect(patrolX) { lastPatrolX = patrolX }

                    androidx.compose.foundation.layout.BoxWithConstraints(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .offset(y = 14.dp)
                    ) {
                        val mascotDp = 70.dp
                        val travel = (maxWidth - mascotDp).coerceAtLeast(0.dp)
                        val xPos = if (isBusy) travel * (1f - patrolX) else travel
                        val yBounce = if (isBusy) hopY else 0f
                        Box(
                            modifier = Modifier
                                .offset(x = xPos, y = yBounce.dp)
                                .graphicsLayer {
                                    scaleX = if (facingLeft) -1f else 1f
                                }
                                .background(
                                    Brush.radialGradient(
                                        listOf(p.crimsonSoft.copy(alpha = 0.72f), Color.Transparent)
                                    ),
                                    CircleShape
                                )
                        ) {
                            KobrixMascot(state = mascotState, size = mascotDp)
                        }
                    }
                }
            }

            // Approval Prompt if tool needs confirmation
            if (pendingApproval != null) {
                ChatApprovalBanner(
                    approval = pendingApproval,
                    onApprove = { onApprove(true) },
                    onAlwaysAllow = onAlwaysAllow,
                    onDeny = { onApprove(false) }
                )
            }

            // Interactive Clarifying Question Card (ask_user)
            if (pendingQuestion != null) {
                ChatQuestionBanner(
                    question = pendingQuestion,
                    onAnswer = onAnswerQuestion
                )
            }

            // Queued / Quick messages strip while agent is busy (Edit, Send Now, Delete)
            AnimatedVisibility(visible = queuedPrompts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = composerOuterPad, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = p.crimsonSoft,
                        border = BorderStroke(1.dp, p.crimsonPrimary.copy(alpha = 0.35f))
                    ) {
                        Text(
                            "${com.kobrix.code.engine.core.KobrixI18n.trState("chat_queue", "Queued")} (${queuedPrompts.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.crimsonPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    queuedPrompts.forEachIndexed { idx, qText ->
                        Surface(
                            shape = CircleShape,
                            color = p.cardBg,
                            border = BorderStroke(1.dp, p.cardStroke),
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    qText,
                                    fontSize = 11.5.sp,
                                    color = p.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 140.dp)
                                )
                                // Edit: load back into composer
                                Surface(
                                    shape = CircleShape,
                                    color = p.cardElevated,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clickable {
                                            input = qText
                                            queuedPrompts.removeAt(idx)
                                            composerFocused = true
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Edit queued",
                                            tint = p.textPrimary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                                // Send Now: stop current run & dispatch immediately
                                Surface(
                                    shape = CircleShape,
                                    color = p.crimsonPrimary,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clickable {
                                            val urgent = queuedPrompts.removeAt(idx)
                                            pendingImmediateSend = urgent
                                            if (isBusy) {
                                                onStop()
                                            } else {
                                                pendingImmediateSend = null
                                                onSendPrompt(urgent)
                                            }
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.ArrowUpward,
                                            contentDescription = "Send now",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                                // Delete queued message
                                Surface(
                                    shape = CircleShape,
                                    color = p.cardElevated,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clickable { queuedPrompts.removeAt(idx) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Delete queued",
                                            tint = p.textMuted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Inline @file autocomplete strip
            AnimatedVisibility(visible = workspaceMentionFiles.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = composerOuterPad, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    workspaceMentionFiles.forEach { relPath ->
                        Surface(
                            shape = CircleShape,
                            color = p.cardBg,
                            border = BorderStroke(1.dp, p.crimsonPrimary.copy(alpha = 0.3f)),
                            shadowElevation = 2.dp,
                            modifier = Modifier.clickable {
                                input = input.replace(Regex("@([^\\s@]*)$"), "@$relPath ")
                            }
                        ) {
                            Text(
                                "@$relPath",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = p.textPrimary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Quick Tools & Slash Bar when '+' tapped or '/' typed
            AnimatedVisibility(visible = showPlusTools || input.startsWith("/")) {
                QuickCommandsRibbon(
                    customCommands = customCommands,
                    onInsertTemplate = {
                        input = it
                        showPlusTools = false
                    },
                    onOpenShell = {
                        showPlusTools = false
                        onOpenShell()
                    },
                    onOpenFiles = {
                        showPlusTools = false
                        onOpenFiles()
                    }
                )
            }

            // Floating Rounded Composer Bar (Adaptive & Elevated across all screen sizes)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = composerOuterPad, vertical = if (isCompactPhone) 8.dp else 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 840.dp),
                    shape = RoundedCornerShape(if (isCompactPhone) 24.dp else 28.dp),
                    color = p.inputPillBg,
                    border = BorderStroke(
                        width = if (composerFocused || isBusy) 1.2.dp else 1.dp,
                        color = if (composerFocused || isBusy) p.crimsonPrimary.copy(alpha = 0.55f) else p.cardStroke
                    ),
                    shadowElevation = if (composerFocused || isBusy) 10.dp else 6.dp
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = if (isCompactPhone) 12.dp else 14.dp,
                            vertical = if (isCompactPhone) 8.dp else 10.dp
                        )
                    ) {
                    // DeepSeek-style attachment cards (real image thumbnails + styled file badges + quick chips)
                    if (pendingImages.isNotEmpty() || pendingFiles.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pendingImages.forEach { rel ->
                                val thumbBmp = remember(rel, workspaceRootPath) {
                                    runCatching {
                                        val f = java.io.File(workspaceRootPath, rel)
                                        if (!f.exists()) null
                                        else {
                                            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }
                                            android.graphics.BitmapFactory.decodeFile(f.absolutePath, opts)
                                        }
                                    }.getOrNull()
                                }
                                Box(modifier = Modifier.size(68.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = p.cardElevated,
                                        border = BorderStroke(1.dp, p.cardStroke),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        if (thumbBmp != null) {
                                            androidx.compose.foundation.Image(
                                                bitmap = thumbBmp.asImageBitmap(),
                                                contentDescription = rel.substringAfterLast('/'),
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Image, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(24.dp))
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.72f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(20.dp)
                                            .clickable { pendingImages.remove(rel) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Remove image", tint = Color.White, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                }
                            }
                            pendingFiles.forEach { rel ->
                                val fName = rel.substringAfterLast('/')
                                val ext = fName.substringAfterLast('.', "FILE").uppercase().take(4)
                                val sizeLabel = remember(rel, workspaceRootPath) {
                                    runCatching {
                                        val b = java.io.File(workspaceRootPath, rel).length()
                                        if (b >= 1024 * 1024) String.format("%.1f MB", b / (1024f * 1024f))
                                        else if (b >= 1024) String.format("%.1f KB", b / 1024f)
                                        else "$b B"
                                    }.getOrDefault("")
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = p.cardElevated,
                                    border = BorderStroke(1.dp, p.cardStroke),
                                    modifier = Modifier.height(68.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = if (ext == "PDF") p.crimsonPrimary.copy(alpha = 0.16f) else p.crimsonSoft,
                                            modifier = Modifier.size(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(ext, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = p.crimsonPrimary, fontFamily = FontFamily.Monospace)
                                            }
                                        }
                                        Column(modifier = Modifier.widthIn(max = 128.dp)) {
                                            Text(fName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (sizeLabel.isNotBlank()) {
                                                Text(sizeLabel, fontSize = 10.5.sp, color = p.textMuted)
                                            }
                                        }
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Remove file",
                                            tint = p.textMuted,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { pendingFiles.remove(rel) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (input.isEmpty()) {
                            Text(
                                text = com.kobrix.code.engine.core.KobrixI18n.trState("chat_placeholder", "Type a message..."),
                                color = p.textMuted,
                                fontSize = 15.5.sp
                            )
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = { input = it },
                            maxLines = 5,
                            textStyle = TextStyle(color = p.textPrimary, fontSize = 15.5.sp, lineHeight = 22.sp),
                            cursorBrush = SolidColor(p.crimsonPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { composerFocused = it.isFocused }
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // '+' Attach & Quick Tools Menu
                        Box {
                            Surface(
                                modifier = Modifier
                                    .size(if (isCompactPhone) 32.dp else 36.dp)
                                    .clickable { showPlusTools = !showPlusTools },
                                shape = CircleShape,
                                color = p.cardElevated,
                                border = BorderStroke(1.dp, p.dividerHairline),
                                shadowElevation = 2.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Tools", tint = p.textPrimary, modifier = Modifier.size(if (isCompactPhone) 18.dp else 20.dp))
                                }
                            }
                        }

                        if (showPlusTools) {
                            ModalBottomSheet(
                                onDismissRequest = { showPlusTools = false },
                                containerColor = p.bgCanvas,
                                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp)
                                        .padding(bottom = 26.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Add to chat", fontWeight = FontWeight.Bold, fontSize = 16.5.sp, color = p.textPrimary)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        listOf(
                                            Triple(Icons.Rounded.Image, "Photos") {
                                                showPlusTools = false
                                                imagePicker.launch("image/*")
                                            },
                                            Triple(Icons.Rounded.AttachFile, "Files") {
                                                showPlusTools = false
                                                filePicker.launch(arrayOf("*/*"))
                                            },
                                            Triple(Icons.Rounded.Terminal, "Terminal") {
                                                showPlusTools = false
                                                onOpenShell()
                                            }
                                        ).forEach { (icon, label, action) ->
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(84.dp)
                                                    .clickable { action() },
                                                shape = RoundedCornerShape(18.dp),
                                                color = p.cardBg,
                                                border = BorderStroke(1.dp, p.cardStroke)
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    verticalArrangement = Arrangement.Center,
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Icon(icon, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(24.dp))
                                                    Spacer(Modifier.height(6.dp))
                                                    Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                                }
                                            }
                                        }
                                    }
                                    listOf(
                                        Triple(Icons.Rounded.ContentPaste, "Browse workspace files") {
                                            showPlusTools = false
                                            onOpenFiles()
                                        },
                                        Triple(Icons.Rounded.Language, "Open browser") {
                                            showPlusTools = false
                                            onOpenBrowser()
                                        }
                                    ).forEach { (icon, label, action) ->
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { action() },
                                            shape = RoundedCornerShape(14.dp),
                                            color = p.cardBg,
                                            border = BorderStroke(1.dp, p.cardStroke)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Icon(icon, contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(20.dp))
                                                Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = p.textPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Model + Effort + Mode pills appear cleanly ONLY when focused, typing, or busy
                        AnimatedVisibility(
                            visible = showComposerControls,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isCompactPhone) 5.dp else 8.dp)
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .widthIn(min = 0.dp)
                                        .clickable(onClick = onOpenModelSheet),
                                    shape = CircleShape,
                                    color = p.cardElevated,
                                    border = BorderStroke(1.dp, p.cardStroke),
                                    shadowElevation = 2.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(
                                            horizontal = if (isCompactPhone) 9.dp else 12.dp,
                                            vertical = if (isCompactPhone) 6.dp else 7.dp
                                        ),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${activeModelDisplayName.ifBlank { "Select model" }} · ${reasoningEffort.label}",
                                            fontSize = if (isCompactPhone) 11.5.sp else 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = p.textPrimary,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    modifier = Modifier.clickable(onClick = onCycleMode),
                                    shape = CircleShape,
                                    color = p.cardElevated,
                                    border = BorderStroke(1.dp, p.cardStroke),
                                    shadowElevation = 2.dp
                                ) {
                                    Text(
                                        text = agentMode.label,
                                        fontSize = if (isCompactPhone) 11.5.sp else 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = p.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(
                                            horizontal = if (isCompactPhone) 9.dp else 13.dp,
                                            vertical = if (isCompactPhone) 6.dp else 7.dp
                                        )
                                    )
                                }
                            }
                        }

                        if (!showComposerControls) {
                            Spacer(Modifier.weight(1f))
                        }

                        // Send / Queue / Stop Button with tactile spring feedback & elevation
                        val canSend = input.isNotBlank() || pendingImages.isNotEmpty() || pendingFiles.isNotEmpty()
                        val willQueue = isBusy && canSend
                        val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                        Surface(
                            modifier = Modifier
                                .size(if (isCompactPhone) 36.dp else 40.dp)
                                .clickable {
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                    when {
                                        willQueue -> {
                                            queuedPrompts.add(buildOutgoingWithAttachments(input))
                                            input = ""
                                            pendingImages.clear()
                                            pendingFiles.clear()
                                        }
                                        isBusy -> showStopConfirm = true
                                        canSend -> {
                                            val prompt = buildOutgoingWithAttachments(input)
                                            input = ""
                                            pendingImages.clear()
                                            pendingFiles.clear()
                                            onSendPrompt(prompt)
                                        }
                                    }
                                },
                            shape = CircleShape,
                            color = when {
                                willQueue -> p.crimsonPrimary
                                isBusy -> p.darkTerminalBg
                                canSend -> p.crimsonPrimary
                                else -> p.cardElevated
                            },
                            shadowElevation = if (canSend || isBusy) 6.dp else 2.dp,
                            border = when {
                                isBusy && !willQueue -> BorderStroke(1.5.dp, p.textPrimary)
                                !canSend && !isBusy -> BorderStroke(1.dp, p.dividerHairline)
                                else -> null
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    when {
                                        willQueue -> Icons.Rounded.Add
                                        isBusy -> Icons.Rounded.Stop
                                        else -> Icons.Rounded.ArrowUpward
                                    },
                                    contentDescription = when {
                                        willQueue -> "Queue message"
                                        isBusy -> "Stop"
                                        else -> "Send"
                                    },
                                    tint = if (isBusy || canSend) Color.White else p.textMuted,
                                    modifier = Modifier.size(if (isCompactPhone) 18.dp else 19.dp)
                                )
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            containerColor = p.cardBg,
            title = { Text("Do you want to stop?", fontWeight = FontWeight.Bold, color = p.textPrimary) },
            text = { Text("The agent is still working on this response.", color = p.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showStopConfirm = false
                    onStop()
                }) { Text("Yes, stop", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) { Text("No, keep going", color = p.textPrimary) }
            }
        )
    }

    inspectedTool?.let { te ->
        ModalBottomSheet(
            onDismissRequest = { inspectedTool = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.bgCanvas,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = when (te.toolName) {
                        "run_shell" -> "Terminal command"
                        "read_file", "list_files", "find_files" -> "Read / find files"
                        "grep_search" -> "Search files"
                        "invoke_subagent", "wait_subagents", "send_message", "manage_subagents" -> "Subagent sync"
                        "update_steps", "update_focus" -> "Progress tracker"
                        "apply_patch" -> "Apply multi-file patch"
                        "verify_workspace" -> "Workspace verification"
                        "ask_user" -> "Clarifying question"
                        "read_memory", "save_memory" -> "Project memory"
                        else -> te.toolName.replace('_', ' ').replaceFirstChar { it.uppercase() }
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = p.cardBg,
                    border = BorderStroke(1.dp, p.cardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("INPUT", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = p.crimsonPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(te.argumentsPreview, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = p.textPrimary)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = p.darkTerminalBg,
                    border = BorderStroke(1.dp, p.darkTerminalBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Text("OUTPUT", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = p.emeraldBadge)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = te.outputPreview.ifBlank { "(no output)" },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = Color(0xFFE5E7EB)
                        )
                    }
                }
            }
        }
    }

    inspectedSubagent?.let { sa ->
        AlertDialog(
            onDismissRequest = { inspectedSubagent = null },
            containerColor = p.cardBg,
            title = {
                Text("${sa.role} (${sa.typeName})", fontWeight = FontWeight.Bold, color = p.textPrimary)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "ID: ${sa.id} · Status: ${sa.status}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        color = p.crimsonPrimary
                    )
                    Text(
                        text = sa.output.ifBlank { sa.summary },
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = p.textPrimary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedSubagent = null }) {
                    Text("Close", color = p.crimsonPrimary)
                }
            }
        )
    }
}

@Composable
private fun AgentOrchestrationStrip(
    activeFocus: String?,
    steps: List<AgentStepItem>,
    subagents: List<SubagentState>,
    onInspectSubagent: (SubagentState) -> Unit
) {
    val p = LocalKobrixPalette.current
    val hasActiveStep = steps.any { it.status == AgentStepStatus.IN_PROGRESS }
    var stepsExpanded by remember(hasActiveStep) { mutableStateOf(hasActiveStep) }
    val doneCount = steps.count { it.status == AgentStepStatus.DONE }
    val progress = if (steps.isNotEmpty()) doneCount.toFloat() / steps.size.toFloat() else 0f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = steps.isNotEmpty()) { stepsExpanded = !stepsExpanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = activeFocus?.ifBlank { null } ?: "Todo · $doneCount/${steps.size} done",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (steps.isNotEmpty()) {
                    Surface(shape = CircleShape, color = if (doneCount == steps.size) p.emeraldSoft else p.crimsonSoft) {
                        Text(
                            text = "$doneCount/${steps.size}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (doneCount == steps.size) p.emeraldBadge else p.crimsonPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        if (stepsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = p.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (steps.isNotEmpty()) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = if (doneCount == steps.size) p.emeraldBadge else p.crimsonPrimary,
                    trackColor = p.dividerHairline
                )
            }

            AnimatedVisibility(visible = stepsExpanded && steps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    steps.forEach { st ->
                        val color = when (st.status) {
                            AgentStepStatus.DONE -> p.emeraldBadge
                            AgentStepStatus.IN_PROGRESS -> p.crimsonPrimary
                            AgentStepStatus.FAILED -> Color(0xFFDC2626)
                            else -> p.textMuted
                        }
                        val icon = when (st.status) {
                            AgentStepStatus.DONE -> Icons.Rounded.CheckCircle
                            AgentStepStatus.FAILED -> Icons.Rounded.Error
                            AgentStepStatus.IN_PROGRESS -> Icons.Rounded.PlayCircle
                            AgentStepStatus.SKIPPED -> Icons.Rounded.RemoveCircleOutline
                            AgentStepStatus.PENDING -> Icons.Rounded.RadioButtonUnchecked
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(icon, contentDescription = st.status.name, tint = color, modifier = Modifier.size(15.dp))
                            Text(
                                st.title,
                                fontSize = 12.sp,
                                fontWeight = if (st.status == AgentStepStatus.IN_PROGRESS) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (st.status == AgentStepStatus.DONE || st.status == AgentStepStatus.SKIPPED) p.textMuted else p.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            if (subagents.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subagents.forEach { sa ->
                        val bg = when (sa.status) {
                            SubagentStatus.RUNNING -> p.crimsonSoft
                            SubagentStatus.DONE -> p.emeraldSoft
                            SubagentStatus.ERROR, SubagentStatus.KILLED -> p.cardElevated
                        }
                        val fg = when (sa.status) {
                            SubagentStatus.RUNNING -> p.crimsonPrimary
                            SubagentStatus.DONE -> p.emeraldBadge
                            SubagentStatus.ERROR, SubagentStatus.KILLED -> p.textMuted
                        }
                        Surface(
                            shape = CircleShape,
                            color = bg,
                            border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
                            modifier = Modifier.clickable { onInspectSubagent(sa) }
                        ) {
                            Text(
                                text = "${sa.role} · ${sa.status.name.lowercase()}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = fg,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserPillBubble(
    text: String,
    onEditRecall: (() -> Unit)? = null
) {
    val p = LocalKobrixPalette.current
    val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val maxBubbleWidth = (screenWidthDp * 0.78f).dp.coerceIn(220.dp, 520.dp)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onEditRecall != null) {
            Icon(
                Icons.Rounded.Code,
                contentDescription = "Edit & resend",
                tint = p.textMuted.copy(alpha = 0.65f),
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(16.dp)
                    .clickable { onEditRecall() }
            )
        }
        Surface(
            modifier = Modifier
                .widthIn(max = maxBubbleWidth)
                .then(if (onEditRecall != null) Modifier.clickable { onEditRecall() } else Modifier),
            shape = RoundedCornerShape(22.dp),
            color = p.userBubbleBg,
            shadowElevation = 2.dp
        ) {
            val cleanedDisplayText = text
                .replace(Regex("\\[Attached image:[^\\]]+\\]\\s*"), "")
                .replace(Regex("\\[Attached file:[^\\]]+\\]\\s*"), "")
                .trim()
                .ifBlank { "Attachment sent" }
            val attachedFiles = remember(text) {
                Regex("\\[Attached file:\\s*([^\\]]+?)\\]")
                    .findAll(text)
                    .map { it.groupValues[1].trim().substringAfterLast('/') }
                    .distinct()
                    .toList()
            }
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (attachedFiles.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        attachedFiles.forEach { fName ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = p.cardBg.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, p.dividerHairline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(13.dp))
                                    Text(fName, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = p.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
                Text(
                    text = cleanedDisplayText,
                    color = p.userBubbleText,
                    fontSize = 15.sp,
                    lineHeight = 21.sp
                )
            }
        }
    }
}

@Composable
private fun AssistantTimelineTurn(
    msg: ChatMessageUi,
    workspaceRootPath: String = "",
    onInspectTool: (ToolExecutionItem) -> Unit,
    onRevertDiff: (String, String) -> Unit,
    onOpenPreview: (String) -> Unit
) {
    val p = LocalKobrixPalette.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var vote by remember { mutableStateOf(0) } // 1 = up, -1 = down

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Collapsible 1-line Thinking Pill (no rail clutter, scrollable cap when expanded)
        if (msg.thinking.isNotBlank() || (msg.isStreaming && msg.text.isEmpty() && msg.toolExecutions.isEmpty())) {
            ThinkingTimelineCard(
                thinking = msg.thinking,
                durationMs = msg.thinkingDurationMs,
                isStreaming = msg.isStreaming && msg.text.isEmpty()
            )
        }

        // Kobrix Tool Cards (tap card to toggle inline INPUT / OUTPUT, or Full view button)
        msg.toolExecutions.forEach { te ->
            when (te.toolName) {
                "load_skill" -> SkillTimelineCard(te)
                "run_shell" -> CommandTimelineCard(te, onInspectFull = { onInspectTool(te) })
                "read_file", "list_files", "find_files", "grep_search" -> ReadingFilesTimelinePill(te)
                "browser" -> BrowserTimelineCard(te = te, onWatchLive = { onOpenPreview("") })
                else -> GeneralToolTimelineCard(te, onRevertDiff, onOpenPreview)
            }
        }

        // Inline image/video preview right inside chat (only explicit assistant refs/diffs — never random `ls` output!)
        val mediaFiles = remember(msg.text, msg.toolExecutions, workspaceRootPath) {
            val toolPaths = msg.toolExecutions.mapNotNull { it.diff?.filePath }
            resolveInlineMediaFiles(
                workspaceRootPath = workspaceRootPath,
                text = msg.text,
                extraPaths = toolPaths
            )
        }
        mediaFiles.forEach { mf ->
            InlineMediaCard(file = mf)
        }

        // Assistant Final Markdown Answer (Editorial Serif body)
        if (msg.text.isNotBlank()) {
            MarkdownText(
                markdown = msg.text,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
            Row(
                modifier = Modifier.padding(start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Copy response",
                    tint = if (copied) p.emeraldBadge else p.textMuted,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable {
                            clipboard.setText(AnnotatedString(msg.text))
                            copied = true
                        }
                )
                Icon(
                    Icons.Rounded.ThumbUp,
                    contentDescription = "Helpful",
                    tint = if (vote == 1) p.crimsonPrimary else p.textMuted,
                    modifier = Modifier
                        .size(15.dp)
                        .clickable { vote = if (vote == 1) 0 else 1 }
                )
                Icon(
                    Icons.Rounded.ThumbDown,
                    contentDescription = "Needs improvement",
                    tint = if (vote == -1) p.crimsonPrimary else p.textMuted,
                    modifier = Modifier
                        .size(15.dp)
                        .clickable { vote = if (vote == -1) 0 else -1 }
                )
                if (msg.modelTag.isNotBlank()) {
                    Text(
                        text = msg.modelTag.substringAfterLast('/'),
                        fontSize = 11.5.sp,
                        color = p.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                msg.tokensUsed?.let { tok ->
                    Text(
                        text = "${tok.inputTokens + tok.outputTokens} tok",
                        fontSize = 11.sp,
                        color = p.textMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamingThinkingRow() {
    val p = LocalKobrixPalette.current
    val inf = rememberInfiniteTransition(label = "dots")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "dotPhase"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        com.kobrix.code.ui.components.KobrixSpinningLogo(size = 26.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { idx ->
                val active = phase.toInt() == idx
                Box(
                    modifier = Modifier
                        .size(if (active) 7.dp else 5.5.dp)
                        .background(
                            if (active) p.crimsonPrimary else p.crimsonPrimary.copy(alpha = 0.35f),
                            CircleShape
                        )
                )
            }
        }
        Text("Thinking...", fontSize = 13.sp, color = p.textMuted, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ThinkingTimelineCard(
    thinking: String,
    durationMs: Long,
    isStreaming: Boolean
) {
    val p = LocalKobrixPalette.current
    var expanded by remember { mutableStateOf(false) }
    val preview = remember(thinking) {
        thinking.trim().replace('\n', ' ').ifBlank { "Thinking..." }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = thinking.isNotBlank()) { expanded = !expanded },
        shape = RoundedCornerShape(20.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = p.textSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isStreaming) "Thinking..." else preview,
                    fontSize = 13.5.sp,
                    color = p.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (durationMs > 0L) {
                    Text("${durationMs / 1000}s", fontSize = 11.sp, color = p.textMuted)
                    Spacer(Modifier.width(4.dp))
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = p.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(visible = expanded && thinking.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(top = 10.dp)
                ) {
                    Text(
                        text = thinking,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        color = p.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun SkillTimelineCard(te: ToolExecutionItem) {
    val p = LocalKobrixPalette.current
    var expanded by remember { mutableStateOf(true) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = p.emeraldSoft,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = p.emeraldBadge, modifier = Modifier.size(15.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text("Skill", fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
                if (te.status == ToolStatus.SUCCESS) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = p.emeraldBadge, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = p.textMuted
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = p.cardElevated,
                        border = BorderStroke(1.dp, p.cardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("INPUT", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = p.crimsonPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = te.argumentsPreview,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                color = p.textPrimary
                            )
                        }
                    }
                    if (te.outputPreview.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = p.cardElevated,
                            border = BorderStroke(1.dp, p.cardStroke),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("OUTPUT", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = p.crimsonPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = te.outputPreview.take(900),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = p.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommandTimelineCard(
    te: ToolExecutionItem,
    onInspectFull: () -> Unit = {}
) {
    val p = LocalKobrixPalette.current
    val running = te.status == ToolStatus.RUNNING
    val failed = te.status == ToolStatus.ERROR || te.status == ToolStatus.REJECTED
    var expanded by remember(te.status) { mutableStateOf(running || failed) }

    val cmdText = remember(te.argumentsPreview) {
        te.argumentsPreview
            .substringAfter("\"command\"", te.summary)
            .removePrefix(":")
            .trim()
            .trim('"', '}', ' ')
            .ifBlank { te.summary }
    }

    val inf = rememberInfiniteTransition(label = "cmdBar")
    val barFraction by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        failed -> p.crimsonSoft
                        running -> p.cardElevated
                        else -> p.emeraldSoft
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = when {
                                failed -> p.crimsonPrimary
                                running -> p.textPrimary
                                else -> p.emeraldBadge
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (running) "Running command" else "Terminal command",
                        color = p.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = cmdText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        color = p.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            running -> "Running..."
                            failed -> "Failed"
                            else -> "Completed"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = when {
                            failed -> p.crimsonPrimary
                            running -> p.textMuted
                            else -> p.emeraldBadge
                        }
                    )
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = p.textMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            if (running) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { barFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = p.crimsonBright,
                    trackColor = p.cardStroke
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = p.cardElevated,
                        border = BorderStroke(1.dp, p.cardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("INPUT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = p.textMuted)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = te.argumentsPreview,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = p.textPrimary,
                                maxLines = 6,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (te.outputPreview.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = p.cardElevated,
                            border = BorderStroke(1.dp, p.cardStroke),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("OUTPUT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = p.textMuted, modifier = Modifier.weight(1f))
                                    Text(
                                        "Full view",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = p.crimsonPrimary,
                                        modifier = Modifier.clickable(onClick = onInspectFull)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = te.outputPreview.take(900),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.5.sp,
                                    color = if (failed) p.crimsonPrimary else p.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingFilesTimelinePill(te: ToolExecutionItem) {
    val p = LocalKobrixPalette.current
    val failed = te.status == ToolStatus.ERROR || te.status == ToolStatus.REJECTED
    var expanded by remember { mutableStateOf(failed) }

    val fileHint = remember(te.argumentsPreview, te.summary) {
        te.argumentsPreview
            .substringAfter("\"path\"", "")
            .removePrefix(":")
            .trim()
            .trim('"', '}', ' ')
            .ifBlank { te.summary }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (failed) p.crimsonSoft else p.emeraldSoft,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = if (failed) p.crimsonPrimary else p.emeraldBadge,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            te.status == ToolStatus.RUNNING && (te.toolName == "list_files" || te.toolName == "find_files") -> "Finding files"
                            te.status == ToolStatus.RUNNING -> "Reading files"
                            te.toolName == "grep_search" || te.toolName == "find_files" -> "Find files"
                            else -> "Read files"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary
                    )
                    if (fileHint.isNotBlank()) {
                        Text(
                            text = fileHint,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.5.sp,
                            color = p.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = when {
                            te.status == ToolStatus.RUNNING -> "Working..."
                            failed -> "Failed"
                            else -> "Completed"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (failed) p.crimsonPrimary else p.emeraldBadge
                    )
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = p.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = p.cardElevated,
                        border = BorderStroke(1.dp, p.cardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("INPUT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = p.textMuted)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = te.argumentsPreview,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = p.textPrimary,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (te.outputPreview.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = p.cardElevated,
                            border = BorderStroke(1.dp, p.cardStroke),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("OUTPUT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = p.textMuted)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = te.outputPreview.take(900),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.5.sp,
                                    color = if (failed) p.crimsonPrimary else p.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserTimelineCard(
    te: ToolExecutionItem,
    onWatchLive: () -> Unit
) {
    val p = LocalKobrixPalette.current
    var expanded by remember { mutableStateOf(false) }

    val actionLabel = remember(te.argumentsPreview) {
        val act = te.argumentsPreview
            .substringAfter("\"action\"", "")
            .removePrefix(":")
            .trim()
            .substringBefore(",")
            .substringBefore("}")
            .trim('"', ' ')
            .ifBlank { "step" }
        "Browser · $act"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = p.crimsonSoft,
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Language, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(15.dp))
                    }
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = actionLabel,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = p.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = p.crimsonSoft,
                    modifier = Modifier.clickable(onClick = onWatchLive)
                ) {
                    Text(
                        text = "Watch Live",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.crimsonPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = p.textMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
            AnimatedVisibility(visible = expanded && te.outputPreview.isNotBlank()) {
                Text(
                    text = te.outputPreview.take(900),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = p.textSecondary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun GeneralToolTimelineCard(
    te: ToolExecutionItem,
    onRevertDiff: (String, String) -> Unit,
    onOpenPreview: (String) -> Unit
) {
    val p = LocalKobrixPalette.current
    val failed = te.status == ToolStatus.ERROR || te.status == ToolStatus.REJECTED
    var expanded by remember { mutableStateOf(te.diff != null || failed) }
    val isWriteOrEdit = te.toolName == "write_file" || te.toolName == "edit_file"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (failed) p.crimsonSoft else p.emeraldSoft,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            when {
                                failed -> Icons.Rounded.ErrorOutline
                                isWriteOrEdit -> Icons.Rounded.Code
                                te.status == ToolStatus.SUCCESS -> Icons.Rounded.Check
                                else -> Icons.Rounded.Code
                            },
                            contentDescription = null,
                            tint = if (failed) p.crimsonPrimary else p.emeraldBadge,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (te.toolName) {
                            "write_file" -> "Write file"
                            "edit_file" -> "Edit file"
                            else -> te.toolName.replace('_', ' ').replaceFirstChar { it.uppercase() }
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.textPrimary
                    )
                    Text(
                        text = te.diff?.filePath ?: te.summary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        color = p.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            te.status == ToolStatus.RUNNING -> "Working..."
                            failed -> "Failed"
                            else -> "Completed"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (failed) p.crimsonPrimary else p.emeraldBadge
                    )
                }
                te.diff?.let { diff ->
                    Text(
                        text = "+${diff.addedLines}/-${diff.removedLines}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = p.emeraldBadge
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = p.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = p.cardElevated,
                        border = BorderStroke(1.dp, p.cardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("INPUT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = p.textMuted)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = te.argumentsPreview.take(400),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = p.textPrimary
                            )
                        }
                    }
                    te.diff?.let { diff ->
                        diff.previewLines.forEach { line ->
                            val lineColor = when {
                                line.startsWith("+") -> p.emeraldBadge
                                line.startsWith("-") -> p.crimsonPrimary
                                else -> p.textMuted
                            }
                            Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = lineColor)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (diff.canRevert && !diff.reverted) {
                                TextButton(onClick = { onRevertDiff(te.id, diff.filePath) }) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Revert", fontSize = 12.sp, color = p.crimsonPrimary)
                                }
                            }
                            if (diff.filePath.endsWith(".html", true) || diff.filePath.endsWith(".htm", true)) {
                                TextButton(onClick = { onOpenPreview(diff.filePath) }) {
                                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, tint = p.emeraldBadge, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Live Preview", fontSize = 12.sp, color = p.emeraldBadge)
                                }
                            }
                        }
                    } ?: run {
                        if (te.outputPreview.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = p.cardElevated,
                                border = BorderStroke(1.dp, p.cardStroke),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("OUTPUT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = p.textMuted)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = te.outputPreview.take(700),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = if (failed) p.crimsonPrimary else p.textPrimary
                                    )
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
private fun ChatApprovalBanner(
    approval: PendingApproval,
    onApprove: () -> Unit,
    onAlwaysAllow: () -> Unit = onApprove,
    onDeny: () -> Unit
) {
    val p = LocalKobrixPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.crimsonPrimary)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Permission required · ${approval.toolName}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.textPrimary)
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = p.cardElevated,
                border = BorderStroke(1.dp, p.dividerHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 120.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        approval.commandOrPath,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = p.textSecondary
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onDeny,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text("Deny", fontSize = 12.5.sp, color = p.textPrimary, maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onAlwaysAllow,
                    modifier = Modifier.weight(1.25f),
                    border = BorderStroke(1.dp, p.crimsonPrimary.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text("Always Allow", fontSize = 12.sp, color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
                Button(
                    onClick = onApprove,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                ) {
                    Text("Allow", fontSize = 12.5.sp, color = Color.White, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun ChatQuestionBanner(
    question: PendingQuestion,
    onAnswer: (String) -> Unit
) {
    val p = LocalKobrixPalette.current
    var customReply by remember(question.id) { mutableStateOf("") }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.crimsonPrimary)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Agent Question", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.textPrimary)
            }
            Text(question.question, fontSize = 13.5.sp, color = p.textPrimary)
            if (question.options.isNotEmpty()) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    question.options.forEach { opt ->
                        Surface(
                            shape = CircleShape,
                            color = p.crimsonSoft,
                            border = BorderStroke(1.dp, p.crimsonPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier.clickable { onAnswer(opt) }
                        ) {
                            Text(
                                text = opt,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.crimsonPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = p.cardElevated,
                    border = BorderStroke(1.dp, p.cardStroke)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        if (customReply.isEmpty()) {
                            Text("Type custom answer…", fontSize = 13.sp, color = p.textMuted)
                        }
                        BasicTextField(
                            value = customReply,
                            onValueChange = { customReply = it },
                            singleLine = true,
                            textStyle = TextStyle(color = p.textPrimary, fontSize = 13.sp),
                            cursorBrush = SolidColor(p.crimsonPrimary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Button(
                    onClick = { if (customReply.isNotBlank()) onAnswer(customReply.trim()) },
                    enabled = customReply.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                ) {
                    Text("Send", color = Color.White, fontSize = 12.5.sp)
                }
            }
        }
    }
}

@Composable
private fun QuickCommandsRibbon(
    customCommands: List<WorkspaceCommand>,
    onInsertTemplate: (String) -> Unit,
    onOpenShell: () -> Unit,
    onOpenFiles: () -> Unit
) {
    val p = LocalKobrixPalette.current
    val items = buildList {
        add("/btw" to "/btw ")
        add("/undo" to "/undo")
        add("/redo" to "/redo")
        add("/compact" to "/compact")
        add("/init" to "/init")
        add("/review" to "Review active project files and spot bugs or improvements.")
        add("/test" to "Run project tests and fix any failing cases.")
        add("/android" to "Inspect the Android project structure, manifest, and Gradle build.")
        add("/godot3d" to "Build a complete 3D Godot 4 mobile game project and verify scripts.")
        customCommands.forEach { cmd ->
            val label = if (cmd.slashName.startsWith("/")) cmd.slashName else "/${cmd.slashName}"
            add(label to cmd.promptBody)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = p.darkTerminalBg,
            modifier = Modifier.clickable(onClick = onOpenShell)
        ) {
            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Terminal, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("Shell", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Surface(
            shape = CircleShape,
            color = p.cardBg,
            border = BorderStroke(1.dp, p.cardStroke),
            modifier = Modifier.clickable(onClick = onOpenFiles)
        ) {
            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = p.emeraldBadge, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(5.dp))
                Text("Files", color = p.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        items.forEach { (cmd, template) ->
            Surface(
                shape = CircleShape,
                color = p.cardBg,
                border = BorderStroke(1.dp, p.cardStroke),
                modifier = Modifier.clickable { onInsertTemplate(template) }
            ) {
                Text(
                    text = cmd,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = p.crimsonPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}
