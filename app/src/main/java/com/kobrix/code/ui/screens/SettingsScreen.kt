package com.kobrix.code.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.core.model.AccentPreset
import com.kobrix.code.core.model.McpServerConfig
import com.kobrix.code.core.model.ToolchainItem
import com.kobrix.code.engine.ExecutionTarget
import com.kobrix.code.engine.opencode.OpenCodeConfigSummary
import com.kobrix.code.engine.opencode.WorkspaceSkill
import com.kobrix.code.engine.ssh.SshProfile
import com.kobrix.code.ui.theme.KobrixAuraBackground
import com.kobrix.code.ui.theme.LocalKobrixPalette

private enum class SettingsDetailTopic {
    NONE, PERMISSIONS, SKILLS_MCP, CLI_AGENT, LINUX_TOOLS, APP_GAME_BUILD, REVERSE_ENGINEERING, SSH_MANAGER, APPEARANCE, ABOUT
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    activeWorkspace: String,
    activeWorkspacePath: String,
    executionTarget: ExecutionTarget,
    darkTheme: Boolean,
    themeMode: String = "light",
    dynamicColor: Boolean = false,
    accentPreset: AccentPreset,
    showMascot: Boolean,
    autoApproveSafe: Boolean,
    doneVoiceEnabled: Boolean = true,
    toolchains: List<ToolchainItem>,
    mcpServers: List<McpServerConfig>,
    connectorPresets: List<McpServerConfig> = emptyList(),
    openCodeSummary: OpenCodeConfigSummary,
    sshProfile: SshProfile,
    sshProfiles: List<SshProfile> = emptyList(),
    sshConnected: Boolean,
    sshStatus: String,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenShell: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectThemeMode: (String) -> Unit = {},
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onSelectAccentPreset: (AccentPreset) -> Unit,
    onToggleShowMascot: (Boolean) -> Unit,
    onToggleAutoApprove: (Boolean) -> Unit,
    onToggleDoneVoice: (Boolean) -> Unit = {},
    onSelectExecutionTarget: (ExecutionTarget) -> Unit,
    onInstallToolchain: (String) -> Unit,
    onRecheckToolchains: () -> Unit,
    onCreateStarterSkills: () -> Unit,
    onSaveCustomSkill: (name: String, desc: String, body: String) -> Unit,
    onTogglePlugin: (pluginId: String, enabled: Boolean) -> Unit = { _, _ -> },
    onToggleMcp: (String) -> Unit,
    onTestMcp: (String) -> Unit,
    onAddMcp: (String, String, String) -> Unit,
    onAddConnectorPreset: (McpServerConfig) -> Unit = {},
    onConnectSsh: (SshProfile) -> Unit,
    onSaveSshHost: (SshProfile) -> Unit = {},
    onTestSshHost: (SshProfile) -> Unit = {},
    onDuplicateSshHost: (SshProfile) -> Unit = {},
    onDeleteSshHost: (String) -> Unit = {},
    onDisconnectSsh: () -> Unit
) {
    val p = LocalKobrixPalette.current
    var activeTopic by remember { mutableStateOf(SettingsDetailTopic.NONE) }

    KobrixAuraBackground {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar matching Batch 1 Image 5
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = p.textPrimary)
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Settings",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.crimsonPrimary
                    )
                }
            }

            // Group 1 Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = p.cardBg,
                    border = BorderStroke(1.dp, p.cardStroke)
                ) {
                    Column {
                        SettingsMenuRow(
                            icon = Icons.Rounded.Key,
                            title = "AI models & providers",
                            subtitle = "API keys, custom providers, fetch models...",
                            onClick = onOpenProviders
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Shield,
                            title = "Permissions & background",
                            subtitle = "Auto-approve, theme appearance, background...",
                            onClick = { activeTopic = SettingsDetailTopic.PERMISSIONS }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Extension,
                            title = "Plugins, skills & connectors",
                            subtitle = "${openCodeSummary.plugins.size} plugins · ${openCodeSummary.skills.size} skills · ${openCodeSummary.agents.size} agents · ${mcpServers.size} MCP",
                            onClick = { activeTopic = SettingsDetailTopic.SKILLS_MCP }
                        )
                    }
                }
            }

            // Group 2 Card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = p.cardBg,
                    border = BorderStroke(1.dp, p.cardStroke)
                ) {
                    Column {
                        SettingsMenuRow(
                            icon = Icons.Rounded.Bolt,
                            title = "Kobrix CLI agent",
                            subtitle = "Phone Native, Ubuntu PRoot CLI, Optional SSH VPS...",
                            onClick = { activeTopic = SettingsDetailTopic.CLI_AGENT }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Terminal,
                            title = "Linux terminal & tools",
                            subtitle = "Ubuntu PRoot subsystem, interactive shell, packages...",
                            onClick = { activeTopic = SettingsDetailTopic.LINUX_TOOLS }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Build,
                            title = "App & game building",
                            subtitle = "APK build tools, Godot 4 engine helpers...",
                            onClick = { activeTopic = SettingsDetailTopic.APP_GAME_BUILD }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Search,
                            title = "Reverse engineering",
                            subtitle = "REA and Craft Anything: one-tap setup...",
                            onClick = { activeTopic = SettingsDetailTopic.REVERSE_ENGINEERING }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Language,
                            title = "Browser",
                            subtitle = "Watch live WebView preview, console logs...",
                            onClick = onOpenBrowser
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Dns,
                            title = "Remote servers (SSH)",
                            subtitle = "VPS hosts, groups, terminal, AI chat (${sshProfiles.size})...",
                            onClick = { activeTopic = SettingsDetailTopic.SSH_MANAGER }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Palette,
                            title = "Appearance",
                            subtitle = "${themeMode.replaceFirstChar { it.uppercase() }}, ${accentPreset.label}, mascot...",
                            onClick = { activeTopic = SettingsDetailTopic.APPEARANCE }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Info,
                            title = "Connection & about",
                            subtitle = "$activeWorkspace, storage, disconnect...",
                            onClick = { activeTopic = SettingsDetailTopic.ABOUT }
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (activeTopic != SettingsDetailTopic.NONE) {
        ModalBottomSheet(
            onDismissRequest = { activeTopic = SettingsDetailTopic.NONE },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.bgCanvas,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            SettingsTopicSheetContent(
                topic = activeTopic,
                activeWorkspace = activeWorkspace,
                activeWorkspacePath = activeWorkspacePath,
                executionTarget = executionTarget,
                darkTheme = darkTheme,
                themeMode = themeMode,
                dynamicColor = dynamicColor,
                accentPreset = accentPreset,
                showMascot = showMascot,
                autoApproveSafe = autoApproveSafe,
                doneVoiceEnabled = doneVoiceEnabled,
                toolchains = toolchains,
                mcpServers = mcpServers,
                connectorPresets = connectorPresets,
                openCodeSummary = openCodeSummary,
                sshProfile = sshProfile,
                sshProfiles = sshProfiles,
                sshConnected = sshConnected,
                sshStatus = sshStatus,
                onToggleDarkTheme = onToggleDarkTheme,
                onSelectThemeMode = onSelectThemeMode,
                onToggleDynamicColor = onToggleDynamicColor,
                onSelectAccentPreset = onSelectAccentPreset,
                onToggleShowMascot = onToggleShowMascot,
                onToggleAutoApprove = onToggleAutoApprove,
                onToggleDoneVoice = onToggleDoneVoice,
                onSelectExecutionTarget = onSelectExecutionTarget,
                onInstallToolchain = onInstallToolchain,
                onRecheckToolchains = onRecheckToolchains,
                onCreateStarterSkills = onCreateStarterSkills,
                onSaveCustomSkill = onSaveCustomSkill,
                onTogglePlugin = onTogglePlugin,
                onOpenShell = {
                    activeTopic = SettingsDetailTopic.NONE
                    onOpenShell()
                },
                onToggleMcp = onToggleMcp,
                onTestMcp = onTestMcp,
                onAddMcp = onAddMcp,
                onAddConnectorPreset = onAddConnectorPreset,
                onConnectSsh = onConnectSsh,
                onSaveSshHost = onSaveSshHost,
                onTestSshHost = onTestSshHost,
                onDuplicateSshHost = onDuplicateSshHost,
                onDeleteSshHost = onDeleteSshHost,
                onDisconnectSsh = onDisconnectSsh
            )
        }
    }
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val p = LocalKobrixPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(42.dp),
            shape = CircleShape,
            color = p.crimsonSoft
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.5.sp,
                color = p.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = p.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SettingsTopicSheetContent(
    topic: SettingsDetailTopic,
    activeWorkspace: String,
    activeWorkspacePath: String,
    executionTarget: ExecutionTarget,
    darkTheme: Boolean,
    themeMode: String,
    dynamicColor: Boolean,
    accentPreset: AccentPreset,
    showMascot: Boolean,
    autoApproveSafe: Boolean,
    doneVoiceEnabled: Boolean,
    toolchains: List<ToolchainItem>,
    mcpServers: List<McpServerConfig>,
    connectorPresets: List<McpServerConfig>,
    openCodeSummary: OpenCodeConfigSummary,
    sshProfile: SshProfile,
    sshProfiles: List<SshProfile>,
    sshConnected: Boolean,
    sshStatus: String,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectThemeMode: (String) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectAccentPreset: (AccentPreset) -> Unit,
    onToggleShowMascot: (Boolean) -> Unit,
    onToggleAutoApprove: (Boolean) -> Unit,
    onToggleDoneVoice: (Boolean) -> Unit,
    onSelectExecutionTarget: (ExecutionTarget) -> Unit,
    onInstallToolchain: (String) -> Unit,
    onRecheckToolchains: () -> Unit,
    onCreateStarterSkills: () -> Unit,
    onSaveCustomSkill: (String, String, String) -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onOpenShell: () -> Unit,
    onToggleMcp: (String) -> Unit,
    onTestMcp: (String) -> Unit,
    onAddMcp: (String, String, String) -> Unit,
    onAddConnectorPreset: (McpServerConfig) -> Unit,
    onConnectSsh: (SshProfile) -> Unit,
    onSaveSshHost: (SshProfile) -> Unit,
    onTestSshHost: (SshProfile) -> Unit,
    onDuplicateSshHost: (SshProfile) -> Unit,
    onDeleteSshHost: (String) -> Unit,
    onDisconnectSsh: () -> Unit
) {
    val p = LocalKobrixPalette.current
    var showAddMcp by remember { mutableStateOf(false) }
    var showAddSkill by remember { mutableStateOf(false) }
    var viewingSkill by remember { mutableStateOf<WorkspaceSkill?>(null) }
    var sshQuery by remember { mutableStateOf("") }
    var editingHost by remember { mutableStateOf<SshProfile?>(null) }
    var actionHost by remember { mutableStateOf<SshProfile?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (topic) {
            SettingsDetailTopic.PERMISSIONS -> {
                Text("Permissions & background", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dark Studio Theme", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Text("Switch between signature Rose Light and Dark OLED", fontSize = 12.sp, color = p.textMuted)
                            }
                            Switch(checked = darkTheme, onCheckedChange = onToggleDarkTheme)
                        }
                        HorizontalDivider(color = p.dividerHairline)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-approve safe reads", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Text("Skip prompts for file listing & read_file calls", fontSize = 12.sp, color = p.textMuted)
                            }
                            Switch(checked = autoApproveSafe, onCheckedChange = onToggleAutoApprove)
                        }
                        HorizontalDivider(color = p.dividerHairline)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Task Completion Voice (TTS)", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Text("Speak alert when autonomous coding run finishes", fontSize = 12.sp, color = p.textMuted)
                            }
                            Switch(checked = doneVoiceEnabled, onCheckedChange = onToggleDoneVoice)
                        }
                    }
                }
            }

            SettingsDetailTopic.SKILLS_MCP -> {
                var sectionTab by remember { mutableStateOf("plugins") }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Plugins, skills & MCP", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showAddSkill = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(16.dp))
                        Text("Skill", color = p.crimsonPrimary)
                    }
                    TextButton(onClick = { showAddMcp = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(16.dp))
                        Text("MCP", color = p.crimsonPrimary)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "plugins" to "Plugins (${openCodeSummary.plugins.size})",
                        "skills" to "Skills (${openCodeSummary.skills.size})",
                        "agents" to "Agents (${openCodeSummary.agents.size})",
                        "mcp" to "MCP (${mcpServers.size})"
                    ).forEach { (key, label) ->
                        val active = sectionTab == key
                        Surface(
                            shape = CircleShape,
                            color = if (active) p.crimsonSoft else p.cardElevated,
                            border = BorderStroke(1.dp, if (active) p.crimsonPrimary else p.cardStroke),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { sectionTab = key }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) p.crimsonPrimary else p.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(290.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (sectionTab == "plugins") {
                        item {
                            Surface(shape = RoundedCornerShape(18.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Workspace Customization Sync", fontWeight = FontWeight.SemiBold, color = p.textPrimary, fontSize = 13.5.sp)
                                        Text("${openCodeSummary.rules.size} active rules · ${openCodeSummary.commands.size} slash commands", fontSize = 11.5.sp, color = p.textMuted)
                                    }
                                    Button(
                                        onClick = onCreateStarterSkills,
                                        colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                                    ) {
                                        Text("Sync Pack", color = Color.White, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                        items(openCodeSummary.plugins, key = { it.id }) { pl ->
                            Surface(shape = RoundedCornerShape(18.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(pl.displayName, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = p.textPrimary)
                                                Surface(shape = CircleShape, color = p.crimsonSoft) {
                                                    Text(
                                                        if (pl.isBuiltIn) "Built-in" else "Workspace",
                                                        fontSize = 10.sp,
                                                        color = p.crimsonPrimary,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Text(pl.description, fontSize = 12.sp, color = p.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                        Switch(checked = pl.enabled, onCheckedChange = { onTogglePlugin(pl.id, it) })
                                    }
                                    Text(
                                        text = "${pl.skills.size} skills · ${pl.agents.size} agents · ${pl.rules.size} rules · v${pl.version}",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = p.emeraldBadge
                                    )
                                }
                            }
                        }
                    }
                    if (sectionTab == "skills") {
                        items(openCodeSummary.skills, key = { it.sourcePath }) { sk ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { viewingSkill = sk },
                                shape = RoundedCornerShape(16.dp),
                                color = p.cardBg,
                                border = BorderStroke(1.dp, p.cardStroke)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(sk.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = p.textPrimary)
                                            Surface(shape = CircleShape, color = p.crimsonSoft) {
                                                Text(
                                                    sk.pluginId ?: if (sk.sourcePath.startsWith("assets/")) "Built-in" else "Workspace",
                                                    fontSize = 10.sp,
                                                    color = p.crimsonPrimary,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(sk.description, fontSize = 12.sp, color = p.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted)
                                }
                            }
                        }
                    }
                    if (sectionTab == "agents") {
                        items(openCodeSummary.agents, key = { it.name }) { ag ->
                            Surface(shape = RoundedCornerShape(16.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(ag.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = p.textPrimary)
                                        Surface(shape = CircleShape, color = if (ag.readOnly) p.emeraldSoft else p.crimsonSoft) {
                                            Text(
                                                if (ag.readOnly) "Read-only" else "Read/Write",
                                                fontSize = 10.sp,
                                                color = if (ag.readOnly) p.emeraldBadge else p.crimsonPrimary,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                            )
                                        }
                                        ag.pluginId?.let { pid ->
                                            Surface(shape = CircleShape, color = p.cardElevated) {
                                                Text(pid, fontSize = 10.sp, color = p.textMuted, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
                                            }
                                        }
                                    }
                                    Text(ag.description, fontSize = 12.sp, color = p.textMuted)
                                }
                            }
                        }
                    }
                    if (sectionTab == "mcp") {
                        items(mcpServers, key = { it.id }) { srv ->
                            Surface(shape = RoundedCornerShape(18.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("MCP · ${srv.name}", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                            Text(srv.url, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.crimsonPrimary)
                                        }
                                        Switch(checked = srv.enabled, onCheckedChange = { onToggleMcp(srv.id) })
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(srv.lastStatus, fontSize = 11.5.sp, color = p.textMuted, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { onTestMcp(srv.id) }) {
                                            Text("Ping tools", color = p.crimsonPrimary, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                        val missingPresets = connectorPresets.filter { preset -> mcpServers.none { it.url == preset.url } }
                        if (missingPresets.isNotEmpty()) {
                            item {
                                Text("Quick Connector Presets", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = p.textPrimary, modifier = Modifier.padding(top = 4.dp))
                            }
                            items(missingPresets, key = { it.id }) { preset ->
                                Surface(shape = RoundedCornerShape(16.dp), color = p.cardElevated, border = BorderStroke(1.dp, p.cardStroke)) {
                                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(preset.name, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = p.textPrimary)
                                            Text(preset.description, fontSize = 11.5.sp, color = p.textMuted, maxLines = 2)
                                        }
                                        TextButton(onClick = { onAddConnectorPreset(preset) }) {
                                            Text("+ Add", color = p.crimsonPrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsDetailTopic.CLI_AGENT -> {
                Text("Kobrix Native CLI Engine", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExecutionTarget.entries.forEach { t ->
                            val selected = executionTarget == t
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onSelectExecutionTarget(t) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) p.crimsonSoft else p.cardElevated,
                                border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke)
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(t.label, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                        Text(
                                            when (t) {
                                                ExecutionTarget.LOCAL_SANDBOX -> "Runs directly in phone workspace with instant tools & WebView"
                                                ExecutionTarget.PROOT_CLI -> "Uses native Ubuntu PRoot /usr/local/bin/kobrix & ARM64 toolchains"
                                                ExecutionTarget.REMOTE_SSH -> "Executes commands & edits on connected remote Linux/VPS"
                                            },
                                            fontSize = 11.5.sp,
                                            color = p.textMuted
                                        )
                                    }
                                    if (selected) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = p.crimsonPrimary)
                                }
                            }
                        }
                    }
                }
                toolchains.filter { it.id == "ubuntu-proot" }.forEach { tc ->
                    ToolchainSetupCard(tc = tc, onInstall = { onInstallToolchain(tc.id) })
                }
                SshRemoteCard(sshProfile, sshConnected, sshStatus, onConnectSsh, onDisconnectSsh)
            }

            SettingsDetailTopic.LINUX_TOOLS -> {
                Text("Linux terminal & tools", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                toolchains.filter { it.id == "ubuntu-proot" }.forEach { tc ->
                    ToolchainSetupCard(tc = tc, onInstall = { onInstallToolchain(tc.id) })
                }
                Button(
                    onClick = onOpenShell,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.darkTerminalBg)
                ) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("Open Interactive Phone Shell", color = Color.White)
                }
            }

            SettingsDetailTopic.APP_GAME_BUILD -> {
                Text("App & game building", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                toolchains.filter { it.id == "apk-buildkit" }.forEach { tc ->
                    ToolchainSetupCard(tc = tc, onInstall = { onInstallToolchain(tc.id) })
                }
                Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("On-Device APK & Godot 4 Support", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                        Text(
                            "Install Ubuntu PRoot + Android Build Kit above, or load Godot 4 / APK modding skills into the active workspace.",
                            fontSize = 13.sp,
                            color = p.textSecondary
                        )
                        Button(
                            onClick = onCreateStarterSkills,
                            colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                        ) {
                            Text("Load Starter Dev & Mod Skills", color = Color.White)
                        }
                    }
                }
            }

            SettingsDetailTopic.REVERSE_ENGINEERING -> {
                Text("Reverse engineering", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                toolchains.filter { it.id != "ubuntu-proot" }.forEach { tc ->
                    Surface(shape = RoundedCornerShape(22.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = tc.name.uppercase(),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = p.crimsonPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = tc.installed,
                                    onCheckedChange = { if (!tc.installed && !tc.installing) onInstallToolchain(tc.id) }
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (tc.installed) p.emeraldSoft else p.crimsonSoft
                            ) {
                                Text(
                                    text = if (tc.installed) "Ready" else if (tc.installing) "Installing…" else "Not installed",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (tc.installed) p.emeraldBadge else p.crimsonPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(tc.subtitle, fontSize = 12.5.sp, color = p.textSecondary)
                            Text(tc.statusMessage, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
                            if (tc.installing && tc.totalSteps > 0) {
                                LinearProgressIndicator(
                                    progress = { (tc.currentStep.toFloat() / tc.totalSteps.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = p.crimsonPrimary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onInstallToolchain(tc.id) },
                                    enabled = !tc.installing,
                                    colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                                ) {
                                    Text(if (tc.installed) "Update" else "Install", color = Color.White, fontSize = 12.5.sp)
                                }
                                OutlinedButton(onClick = onRecheckToolchains) {
                                    Text("Re-check", color = p.crimsonPrimary, fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }
            }

            SettingsDetailTopic.SSH_MANAGER -> {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Remote servers (SSH)", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, modifier = Modifier.weight(1f))
                    Button(
                        onClick = { editingHost = SshProfile(id = "") },
                        colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", color = Color.White, fontSize = 12.5.sp)
                    }
                }
                OutlinedTextField(
                    value = sshQuery,
                    onValueChange = { sshQuery = it },
                    placeholder = { Text("Search hosts") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(sshStatus, fontSize = 12.sp, color = if (sshConnected) p.emeraldBadge else p.crimsonPrimary)
                val filteredHosts = remember(sshProfiles, sshQuery) {
                    val q = sshQuery.trim().lowercase()
                    if (q.isEmpty()) sshProfiles else sshProfiles.filter {
                        it.label.lowercase().contains(q) || it.host.lowercase().contains(q) || it.group.lowercase().contains(q)
                    }
                }
                if (filteredHosts.isEmpty()) {
                    Surface(shape = RoundedCornerShape(18.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No hosts yet", fontWeight = FontWeight.Bold, color = p.textPrimary)
                            Spacer(Modifier.height(4.dp))
                            Text("Tap + Add to save your VPS or PC SSH host.", fontSize = 12.5.sp, color = p.textMuted)
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(250.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredHosts, key = { it.id }) { h ->
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { actionHost = h },
                                shape = RoundedCornerShape(18.dp),
                                color = p.cardBg,
                                border = BorderStroke(1.dp, p.cardStroke)
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Surface(shape = RoundedCornerShape(12.dp), color = p.crimsonSoft, modifier = Modifier.size(38.dp)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Dns, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(h.label.ifBlank { h.host }, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                            if (h.group.isNotBlank()) {
                                                Surface(shape = CircleShape, color = p.cardElevated, border = BorderStroke(1.dp, p.cardStroke)) {
                                                    Text(h.group, fontSize = 10.sp, color = p.textSecondary, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
                                                }
                                            }
                                        }
                                        Text("${h.username}@${h.host}:${h.port}", fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, color = p.textMuted)
                                    }
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted)
                                }
                            }
                        }
                    }
                }
            }

            SettingsDetailTopic.APPEARANCE -> {
                Text("Appearance", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Theme", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (mode, label) ->
                                val selected = themeMode == mode
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) p.crimsonSoft else p.cardElevated,
                                    border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onSelectThemeMode(mode) }
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (selected) "✓ $label" else label,
                                            fontSize = 12.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) p.crimsonPrimary else p.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = p.dividerHairline)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Dynamic color", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Text("Material You colors from your wallpaper (Android 12+)", fontSize = 12.sp, color = p.textMuted)
                            }
                            Switch(checked = dynamicColor, onCheckedChange = onToggleDynamicColor)
                        }
                        HorizontalDivider(color = p.dividerHairline)
                        Text("Theme Color Preset", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentPreset.entries.forEach { preset ->
                                val selected = preset == accentPreset
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) p.crimsonSoft else p.cardElevated,
                                    border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onSelectAccentPreset(preset) }
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = preset.label.substringBefore(' '),
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) p.crimsonPrimary else p.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = p.dividerHairline)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AI Mascot Companion", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Text("Show chibi developer above message bar", fontSize = 12.sp, color = p.textMuted)
                            }
                            Switch(checked = showMascot, onCheckedChange = onToggleShowMascot)
                        }
                    }
                }
            }

            SettingsDetailTopic.ABOUT -> {
                Text("Connection & about", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Kobrix Code · v1.3.1", fontWeight = FontWeight.Bold, color = p.textPrimary)
                        Text("AI coding agent and game creator that runs on your phone.", fontSize = 12.5.sp, color = p.textSecondary)
                        Text("Workspace ($activeWorkspace): $activeWorkspacePath", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
                        HorizontalDivider(color = p.dividerHairline)
                        Text("Execution target: ${executionTarget.label}", fontSize = 13.sp, color = p.textSecondary)
                        Text("Kobrix CLI: Native Phone + Ubuntu 24.04 PRoot", fontSize = 12.sp, color = p.textMuted)
                        Text("SSH Remote: $sshStatus", fontSize = 12.sp, color = p.textMuted)
                        if (sshConnected) {
                            OutlinedButton(
                                onClick = { onDisconnectSsh() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Disconnect SSH Host", color = p.crimsonPrimary)
                            }
                        }
                    }
                }
            }

            SettingsDetailTopic.NONE -> Unit
        }
    }

    if (showAddMcp) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("http://127.0.0.1:4096/mcp") }
        AlertDialog(
            onDismissRequest = { showAddMcp = false },
            containerColor = p.cardBg,
            title = { Text("Add MCP Server", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("HTTP Endpoint URL") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && url.isNotBlank()) onAddMcp(name, url, "Custom HTTP MCP")
                    showAddMcp = false
                }) { Text("Save", color = p.crimsonPrimary) }
            },
            dismissButton = { TextButton(onClick = { showAddMcp = false }) { Text("Cancel") } }
        )
    }

    if (showAddSkill) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSkill = false },
            containerColor = p.cardBg,
            title = { Text("Create Workspace Skill", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Skill name (e.g. rust-audit)") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Short description") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Instructions (Markdown)") }, minLines = 3, maxLines = 6)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && body.isNotBlank()) onSaveCustomSkill(name, desc, body)
                    showAddSkill = false
                }) { Text("Create", color = p.crimsonPrimary) }
            },
            dismissButton = { TextButton(onClick = { showAddSkill = false }) { Text("Cancel") } }
        )
    }

    viewingSkill?.let { sk ->
        AlertDialog(
            onDismissRequest = { viewingSkill = null },
            containerColor = p.cardBg,
            title = { Text(sk.name, fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    item {
                        Text(sk.sourcePath, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.crimsonPrimary)
                        Spacer(Modifier.height(6.dp))
                        Text(sk.content, fontSize = 12.5.sp, color = p.textPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewingSkill = null }) { Text("Close", color = p.crimsonPrimary) }
            }
        )
    }

    actionHost?.let { host ->
        AlertDialog(
            onDismissRequest = { actionHost = null },
            containerColor = p.cardBg,
            title = { Text(host.label.ifBlank { host.host }, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${host.username}@${host.host}:${host.port}", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = p.textMuted)
                    TextButton(onClick = { actionHost = null; onConnectSsh(host); onOpenShell() }) {
                        Text("Open terminal", color = p.textPrimary)
                    }
                    TextButton(onClick = { actionHost = null; onConnectSsh(host) }) {
                        Text("AI chat on this server", color = p.textPrimary)
                    }
                    TextButton(onClick = { actionHost = null; onTestSshHost(host) }) {
                        Text("Test connection", color = p.crimsonPrimary)
                    }
                    TextButton(onClick = { actionHost = null; editingHost = host }) {
                        Text("Edit", color = p.textPrimary)
                    }
                    TextButton(onClick = { actionHost = null; onDuplicateSshHost(host) }) {
                        Text("Duplicate", color = p.textPrimary)
                    }
                    TextButton(onClick = { actionHost = null; onDeleteSshHost(host.id) }) {
                        Text("Delete", color = p.crimsonPrimary)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionHost = null }) { Text("Close") }
            }
        )
    }

    editingHost?.let { host ->
        var label by remember(host.id) { mutableStateOf(host.label) }
        var addr by remember(host.id) { mutableStateOf(host.host) }
        var user by remember(host.id) { mutableStateOf(host.username) }
        var port by remember(host.id) { mutableStateOf(host.port.toString()) }
        var pw by remember(host.id) { mutableStateOf(host.password) }
        var privKey by remember(host.id) { mutableStateOf(host.privateKey) }
        var group by remember(host.id) { mutableStateOf(host.group) }
        var startup by remember(host.id) { mutableStateOf(host.startupCommand) }
        var folder by remember(host.id) { mutableStateOf(host.remoteWorkspace) }
        AlertDialog(
            onDismissRequest = { editingHost = null },
            containerColor = p.cardBg,
            title = { Text(if (host.id.isBlank()) "Add host" else "Edit host", fontWeight = FontWeight.Bold) },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, singleLine = true)
                        OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Address (IP or domain)") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.weight(1.4f))
                            OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(0.8f))
                        }
                        OutlinedTextField(value = pw, onValueChange = { pw = it }, label = { Text("Password") }, singleLine = true)
                        OutlinedTextField(value = privKey, onValueChange = { privKey = it }, label = { Text("Private key (optional, paste)") }, maxLines = 3)
                        OutlinedTextField(value = group, onValueChange = { group = it }, label = { Text("Group (optional)") }, singleLine = true)
                        OutlinedTextField(value = startup, onValueChange = { startup = it }, label = { Text("Startup command (optional)") }, singleLine = true)
                        OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("AI project folder on server") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val saved = host.copy(
                        label = label.trim().ifBlank { addr.trim() },
                        host = addr.trim(),
                        username = user.trim(),
                        port = port.toIntOrNull() ?: 22,
                        password = pw,
                        privateKey = privKey,
                        group = group.trim(),
                        startupCommand = startup.trim(),
                        remoteWorkspace = folder.trim().ifBlank { "." }
                    )
                    if (saved.host.isNotBlank()) onSaveSshHost(saved)
                    editingHost = null
                }) { Text("Save", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { editingHost = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ToolchainSetupCard(tc: ToolchainItem, onInstall: () -> Unit) {
    val p = LocalKobrixPalette.current
    Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tc.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = p.textPrimary)
                    Text(tc.subtitle, fontSize = 12.sp, color = p.textSecondary)
                }
                if (tc.installed) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = p.emeraldBadge)
                } else {
                    Button(
                        onClick = onInstall,
                        enabled = !tc.installing,
                        colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                    ) {
                        Text(if (tc.installing) "Installing…" else "Install", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
            if (tc.installing && tc.totalSteps > 0) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (tc.currentStep.toFloat() / tc.totalSteps.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = p.crimsonPrimary
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(tc.statusMessage, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = p.textMuted)
        }
    }
}

@Composable
private fun SshRemoteCard(
    profile: SshProfile,
    connected: Boolean,
    status: String,
    onConnect: (SshProfile) -> Unit,
    onDisconnect: () -> Unit
) {
    val p = LocalKobrixPalette.current
    var host by remember(profile.host) { mutableStateOf(profile.host) }
    var user by remember(profile.username) { mutableStateOf(profile.username) }
    var pw by remember(profile.password) { mutableStateOf(profile.password) }
    Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Optional SSH VPS / PC", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host / IP") }, singleLine = true, modifier = Modifier.weight(1.4f))
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("User") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = pw, onValueChange = { pw = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text(status, fontSize = 11.5.sp, color = p.textMuted)
            if (connected) {
                OutlinedButton(onClick = onDisconnect, modifier = Modifier.fillMaxWidth()) { Text("Disconnect SSH") }
            } else {
                Button(
                    onClick = { onConnect(profile.copy(host = host.trim(), username = user.trim(), password = pw)) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                ) { Text("Connect SSH", color = Color.White) }
            }
        }
    }
}
