package com.kobrix.code.ui.screens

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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.AgentMode
import com.kobrix.code.core.model.ChatMessageUi
import com.kobrix.code.core.model.ChatSessionSummary
import com.kobrix.code.core.model.MascotState
import com.kobrix.code.core.model.MessageRole
import com.kobrix.code.core.model.PendingApproval
import com.kobrix.code.core.model.ReasoningEffort
import com.kobrix.code.core.model.ToolExecutionItem
import com.kobrix.code.core.model.ToolStatus
import com.kobrix.code.engine.opencode.WorkspaceCommand
import com.kobrix.code.ui.components.KobrixEmblem
import com.kobrix.code.ui.components.KobrixMascot
import com.kobrix.code.ui.components.MarkdownText
import com.kobrix.code.ui.theme.KobrixAuraBackground
import com.kobrix.code.ui.theme.LocalKobrixPalette
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(
    session: ChatSessionSummary,
    messages: List<ChatMessageUi>,
    isBusy: Boolean,
    activeModelDisplayName: String,
    activeModelId: String,
    agentMode: AgentMode,
    reasoningEffort: ReasoningEffort,
    showMascot: Boolean = true,
    pendingApproval: PendingApproval?,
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
    onRevertDiff: (String, String) -> Unit,
    onOpenPreview: (String) -> Unit
) {
    val p = LocalKobrixPalette.current
    var input by remember { mutableStateOf("") }
    var showPlusTools by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    val showScrollDown by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            messages.isNotEmpty() && lastVisible < messages.lastIndex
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
        if (messages.isNotEmpty()) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (lastVisible >= messages.lastIndex - 1) {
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
            // Clean Clozed-style Top App Bar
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

            // Chat Feed Area
            Box(modifier = Modifier.weight(1f)) {
                if (messages.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = "Model -> $activeModelId",
                            fontSize = 13.5.sp,
                            fontStyle = FontStyle.Italic,
                            color = p.textMuted
                        )
                        Spacer(Modifier.weight(1f))
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 52.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            if (msg.role == MessageRole.USER) {
                                UserPillBubble(msg.text)
                            } else {
                                AssistantTimelineTurn(
                                    msg = msg,
                                    onRevertDiff = onRevertDiff,
                                    onOpenPreview = onOpenPreview
                                )
                            }
                        }
                    }
                }

                // Floating Scroll-to-Bottom Button + Mascot sitting flush above composer
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 20.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showScrollDown) {
                        Surface(
                            modifier = Modifier
                                .padding(bottom = 16.dp)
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

                    if (showMascot) {
                        Box(
                            modifier = Modifier
                                .offset(y = 14.dp)
                                .background(
                                    Brush.radialGradient(
                                        listOf(p.crimsonSoft.copy(alpha = 0.72f), Color.Transparent)
                                    ),
                                    CircleShape
                                )
                        ) {
                            KobrixMascot(state = mascotState, size = 76.dp)
                        }
                    }
                }
            }

            // Approval Prompt if tool needs confirmation
            if (pendingApproval != null) {
                ChatApprovalBanner(
                    approval = pendingApproval,
                    onApprove = { onApprove(true) },
                    onDeny = { onApprove(false) }
                )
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

            // Floating Rounded Composer Bar (Matches Batch 1-3 Composer)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                shape = RoundedCornerShape(28.dp),
                color = p.inputPillBg,
                border = BorderStroke(1.dp, p.crimsonPrimary.copy(alpha = 0.28f)),
                shadowElevation = 5.dp
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (input.isEmpty()) {
                            Text(
                                text = "Type a message...",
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
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // '+' Quick tools / slash button
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .clickable { showPlusTools = !showPlusTools },
                            shape = CircleShape,
                            color = p.cardElevated
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tools", tint = p.textPrimary, modifier = Modifier.size(20.dp))
                            }
                        }

                        // Model + Effort Pill
                        Surface(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable(onClick = onOpenModelSheet),
                            shape = CircleShape,
                            color = p.cardElevated,
                            border = BorderStroke(1.dp, p.cardStroke)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$activeModelDisplayName · ${reasoningEffort.label}",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = p.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Mode Pill
                        Surface(
                            modifier = Modifier.clickable(onClick = onCycleMode),
                            shape = CircleShape,
                            color = p.cardElevated,
                            border = BorderStroke(1.dp, p.cardStroke)
                        ) {
                            Text(
                                text = agentMode.label,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = p.textPrimary,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        // Send / Stop Button
                        val canSend = input.isNotBlank()
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .clickable {
                                    if (isBusy) {
                                        onStop()
                                    } else if (canSend) {
                                        val prompt = input.trim()
                                        input = ""
                                        onSendPrompt(prompt)
                                    }
                                },
                            shape = CircleShape,
                            color = when {
                                isBusy -> p.darkTerminalBg
                                canSend -> p.crimsonPrimary
                                else -> p.cardElevated
                            },
                            border = if (isBusy) BorderStroke(1.5.dp, p.textPrimary) else null
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (isBusy) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                                    contentDescription = if (isBusy) "Stop" else "Send",
                                    tint = if (isBusy || canSend) Color.White else p.textMuted,
                                    modifier = Modifier.size(19.dp)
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
private fun UserPillBubble(text: String) {
    val p = LocalKobrixPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 290.dp),
            shape = RoundedCornerShape(22.dp),
            color = p.userBubbleBg
        ) {
            Text(
                text = text,
                color = p.userBubbleText,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun AssistantTimelineTurn(
    msg: ChatMessageUi,
    onRevertDiff: (String, String) -> Unit,
    onOpenPreview: (String) -> Unit
) {
    val p = LocalKobrixPalette.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Brand Header Node on the rail (matches 244190.mp4 03:44)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(30.dp),
                shape = CircleShape,
                color = p.cardBg,
                border = BorderStroke(1.5.dp, p.crimsonPrimary.copy(alpha = 0.65f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    KobrixEmblem(size = 19.dp)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "Kobrix",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.textPrimary
                )
                if (msg.isStreaming) {
                    Text(
                        text = "Working on it...",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = p.crimsonPrimary
                    )
                }
            }
        }

        // Thinking Node
        if (msg.thinking.isNotBlank() || (msg.isStreaming && msg.text.isEmpty() && msg.toolExecutions.isEmpty())) {
            TimelineRailNode {
                ThinkingTimelineCard(
                    thinking = msg.thinking,
                    durationMs = msg.thinkingDurationMs,
                    isStreaming = msg.isStreaming && msg.text.isEmpty()
                )
            }
        }

        // Tool Execution Nodes
        msg.toolExecutions.forEach { te ->
            TimelineRailNode {
                when (te.toolName) {
                    "load_skill" -> SkillTimelineCard(te)
                    "run_shell" -> CommandTimelineCard(te)
                    "read_file", "list_files" -> ReadingFilesTimelinePill(te)
                    "browser" -> BrowserTimelineCard(te = te, onWatchLive = { onOpenPreview("") })
                    else -> GeneralToolTimelineCard(te, onRevertDiff, onOpenPreview)
                }
            }
        }

        // Assistant Final Markdown Answer
        if (msg.text.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            MarkdownText(
                markdown = msg.text,
                modifier = Modifier.padding(start = 6.dp, end = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.padding(start = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
private fun TimelineRailNode(content: @Composable () -> Unit) {
    val p = LocalKobrixPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Left vertical crimson rail + dot
        Box(
            modifier = Modifier
                .width(26.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(p.crimsonRail.copy(alpha = 0.28f))
            )
            Box(
                modifier = Modifier
                    .padding(top = 18.dp)
                    .size(8.dp)
                    .background(p.crimsonRail, CircleShape)
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(top = 6.dp, bottom = 4.dp)
        ) {
            content()
        }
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
                Text(
                    text = thinking,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = p.textSecondary,
                    modifier = Modifier.padding(top = 10.dp)
                )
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
private fun CommandTimelineCard(te: ToolExecutionItem) {
    val p = LocalKobrixPalette.current
    val running = te.status == ToolStatus.RUNNING
    var expanded by remember(te.status) { mutableStateOf(running) }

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
        shape = RoundedCornerShape(20.dp),
        color = p.darkTerminalBg,
        border = BorderStroke(1.dp, p.darkTerminalBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = when {
                        running -> p.crimsonPrimary.copy(alpha = 0.24f)
                        te.status == ToolStatus.ERROR -> Color(0xFF7F1D1D)
                        else -> p.emeraldBadge.copy(alpha = 0.22f)
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Terminal,
                            contentDescription = null,
                            tint = when {
                                running -> p.crimsonBright
                                te.status == ToolStatus.ERROR -> p.crimsonBright
                                else -> p.emeraldBadge
                            },
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (running) "Running command" else "Terminal command",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = te.outputPreview.trim().lineSequence().firstOrNull()?.take(60) ?: cmdText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        color = Color(0xFF9CA3AF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Color(0xFF9CA3AF),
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
                    trackColor = Color(0xFF2D3039)
                )
            }

            AnimatedVisibility(visible = expanded && te.outputPreview.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "$ $cmdText\n${te.outputPreview}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = Color(0xFFD1D5DB)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadingFilesTimelinePill(te: ToolExecutionItem) {
    val p = LocalKobrixPalette.current
    var expanded by remember { mutableStateOf(false) }

    val fileHint = remember(te.argumentsPreview, te.summary) {
        te.argumentsPreview
            .substringAfter("\"path\"", "")
            .removePrefix(":")
            .trim()
            .trim('"', '}', ' ')
            .substringAfterLast('/')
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
                    shape = CircleShape,
                    color = p.emeraldSoft,
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = p.emeraldBadge, modifier = Modifier.size(15.dp))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            te.status == ToolStatus.RUNNING && te.toolName == "list_files" -> "Listing files"
                            te.status == ToolStatus.RUNNING -> "Reading files"
                            te.toolName == "list_files" -> "Listed files"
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
                }
                if (te.status == ToolStatus.SUCCESS) {
                    Icon(Icons.Rounded.Check, contentDescription = "Done", tint = p.emeraldBadge, modifier = Modifier.size(17.dp))
                } else {
                    Icon(
                        if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = p.textMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            AnimatedVisibility(visible = expanded && te.outputPreview.isNotBlank()) {
                Text(
                    text = te.outputPreview.take(800),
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
    var expanded by remember { mutableStateOf(te.diff != null) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(18.dp),
        color = p.cardBg,
        border = BorderStroke(1.dp, p.cardStroke)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when (te.status) {
                        ToolStatus.SUCCESS -> Icons.Rounded.Check
                        ToolStatus.ERROR, ToolStatus.REJECTED -> Icons.Rounded.ErrorOutline
                        else -> Icons.Rounded.Code
                    },
                    contentDescription = null,
                    tint = if (te.status == ToolStatus.ERROR) p.crimsonBright else p.emeraldBadge,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = te.summary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = p.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                te.diff?.let { diff ->
                    Text(
                        text = "+${diff.addedLines}/-${diff.removedLines}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = p.emeraldBadge
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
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
                    } ?: Text(
                        text = te.outputPreview.take(600),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = p.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatApprovalBanner(
    approval: PendingApproval,
    onApprove: () -> Unit,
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
            Spacer(Modifier.height(4.dp))
            Text(approval.commandOrPath, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = p.textSecondary)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDeny, modifier = Modifier.weight(1f)) {
                    Text("Deny", color = p.textPrimary)
                }
                Button(
                    onClick = onApprove,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                ) {
                    Text("Allow", color = Color.White)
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
        add("/undo" to "/undo")
        add("/redo" to "/redo")
        add("/compact" to "/compact")
        add("/review" to "Review active project files and spot bugs or improvements.")
        add("/test" to "Run project tests and fix any failing cases.")
        add("/apkmod" to "Inspect the target APK and inspect its smali/manifest cleanly.")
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
