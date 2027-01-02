package com.kobrix.code.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.kobrix.code.core.model.AccentPreset
import com.kobrix.code.engine.core.PermissionRule
import com.kobrix.code.core.model.McpServerConfig
import com.kobrix.code.core.model.ToolchainItem
import com.kobrix.code.engine.ExecutionTarget
import com.kobrix.code.engine.workspace.KobrixConfigSummary
import com.kobrix.code.engine.workspace.WorkspaceSkill
import com.kobrix.code.engine.ssh.SshProfile
import com.kobrix.code.ui.theme.KobrixAuraBackground
import com.kobrix.code.ui.theme.LocalKobrixPalette

private enum class SettingsDetailTopic {
    NONE, PERMISSIONS, SKILLS_MCP, CLI_AGENT, LINUX_TOOLS, APP_GAME_BUILD, REVERSE_ENGINEERING, WEB_AND_IMAGE, SSH_MANAGER, APPEARANCE, ABOUT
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
    fontScale: Float = 1.0f,
    autoApproveSafe: Boolean,
    doneVoiceEnabled: Boolean = true,
    permissionRules: List<PermissionRule> = emptyList(),
    toolchains: List<ToolchainItem>,
    mcpServers: List<McpServerConfig>,
    connectorPresets: List<McpServerConfig> = emptyList(),
    workspaceConfig: KobrixConfigSummary,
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
    onChangeFontScale: (Float) -> Unit = {},
    onToggleAutoApprove: (Boolean) -> Unit,
    onToggleDoneVoice: (Boolean) -> Unit = {},
    onTestVoice: () -> Unit = {},
    onAddPermissionRule: (tool: String, action: String, pattern: String) -> Unit = { _, _, _ -> },
    onRemovePermissionRule: (Int) -> Unit = {},
    onSelectExecutionTarget: (ExecutionTarget) -> Unit,
    onInstallToolchain: (String) -> Unit,
    onInstallLinuxPackage: (mode: String, value: String) -> Unit = { _, _ -> },
    onRecheckToolchains: () -> Unit,
    onCreateStarterSkills: () -> Unit,
    onSaveCustomSkill: (name: String, desc: String, body: String) -> Unit,
    onSaveCustomAgent: (name: String, desc: String, body: String, readOnly: Boolean) -> Unit = { _, _, _, _ -> },
    onShowOnboarding: () -> Unit = {},
    onImportSkillFromGitHub: (url: String, onResult: (String) -> Unit) -> Unit = { _, cb -> cb("Unavailable") },
    onFetchSkillStore: (onResult: (List<Triple<String, String, String>>) -> Unit) -> Unit = { cb -> cb(emptyList()) },
    onSaveCustomCommand: (name: String, desc: String, prompt: String) -> Unit = { _, _, _ -> },
    onTogglePlugin: (pluginId: String, enabled: Boolean) -> Unit = { _, _ -> },
    onToggleMcp: (String) -> Unit,
    onTestMcp: (String) -> Unit,
    onAddMcp: (String, String, String) -> Unit,
    onAddMcpWithAuth: (String, String, String, String) -> Unit = { n, u, d, _ -> onAddMcp(n, u, d) },
    onAddConnectorPreset: (McpServerConfig) -> Unit = {},
    onConnectSsh: (SshProfile) -> Unit,
    onSaveSshHost: (SshProfile) -> Unit = {},
    onQuickImportSsh: (String) -> Int = { 0 },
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
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_providers", "AI models & providers"),
                            subtitle = "API keys, custom providers, fetch models...",
                            onClick = onOpenProviders
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Shield,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_permissions", "Permissions & background"),
                            subtitle = "Auto-approve, file access, background & voice...",
                            onClick = { activeTopic = SettingsDetailTopic.PERMISSIONS }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Extension,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_plugins_mcp", "Plugins, skills & connectors"),
                            subtitle = "${workspaceConfig.plugins.size} plugins · ${workspaceConfig.skills.size} skills · ${workspaceConfig.agents.size} agents · ${mcpServers.size} MCP",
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
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_cli_agent", "Kobrix CLI agent"),
                            subtitle = "Phone Native, Ubuntu PRoot CLI, Optional SSH VPS...",
                            onClick = { activeTopic = SettingsDetailTopic.CLI_AGENT }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Terminal,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_linux", "Linux terminal & tools"),
                            subtitle = "Ubuntu PRoot subsystem, interactive shell, packages...",
                            onClick = { activeTopic = SettingsDetailTopic.LINUX_TOOLS }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Build,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_app_game", "App & game building"),
                            subtitle = "APK build tools, Godot 4 engine helpers...",
                            onClick = { activeTopic = SettingsDetailTopic.APP_GAME_BUILD }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Search,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_reverse", "Reverse engineering"),
                            subtitle = "REA and Craft Anything: one-tap setup...",
                            onClick = { activeTopic = SettingsDetailTopic.REVERSE_ENGINEERING }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Language,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_browser", "Browser"),
                            subtitle = "Watch live WebView preview, console logs...",
                            onClick = onOpenBrowser
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Image,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_search_image", "Search & image APIs"),
                            subtitle = "Tavily/Exa/Brave search keys & image gen API...",
                            onClick = { activeTopic = SettingsDetailTopic.WEB_AND_IMAGE }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Dns,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_ssh", "Remote servers (SSH)"),
                            subtitle = "VPS hosts, groups, terminal, AI chat (${sshProfiles.size})...",
                            onClick = { activeTopic = SettingsDetailTopic.SSH_MANAGER }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Palette,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_appearance", "Appearance"),
                            subtitle = "${themeMode.replaceFirstChar { it.uppercase() }}, ${accentPreset.label}, mascot...",
                            onClick = { activeTopic = SettingsDetailTopic.APPEARANCE }
                        )
                        HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(horizontal = 18.dp))
                        SettingsMenuRow(
                            icon = Icons.Rounded.Info,
                            title = com.kobrix.code.engine.core.KobrixI18n.trState("settings_about", "Connection & about"),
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
                fontScale = fontScale,
                autoApproveSafe = autoApproveSafe,
                doneVoiceEnabled = doneVoiceEnabled,
                permissionRules = permissionRules,
                toolchains = toolchains,
                mcpServers = mcpServers,
                connectorPresets = connectorPresets,
                workspaceConfig = workspaceConfig,
                sshProfile = sshProfile,
                sshProfiles = sshProfiles,
                sshConnected = sshConnected,
                sshStatus = sshStatus,
                onToggleDarkTheme = onToggleDarkTheme,
                onSelectThemeMode = onSelectThemeMode,
                onToggleDynamicColor = onToggleDynamicColor,
                onSelectAccentPreset = onSelectAccentPreset,
                onToggleShowMascot = onToggleShowMascot,
                onChangeFontScale = onChangeFontScale,
                onToggleAutoApprove = onToggleAutoApprove,
                onToggleDoneVoice = onToggleDoneVoice,
                onTestVoice = onTestVoice,
                onAddPermissionRule = onAddPermissionRule,
                onRemovePermissionRule = onRemovePermissionRule,
                onSelectExecutionTarget = onSelectExecutionTarget,
                onInstallToolchain = onInstallToolchain,
                onInstallLinuxPackage = onInstallLinuxPackage,
                onRecheckToolchains = onRecheckToolchains,
                onCreateStarterSkills = onCreateStarterSkills,
                onSaveCustomSkill = onSaveCustomSkill,
                onSaveCustomAgent = onSaveCustomAgent,
                onShowOnboarding = {
                    activeTopic = SettingsDetailTopic.NONE
                    onShowOnboarding()
                },
                onImportSkillFromGitHub = onImportSkillFromGitHub,
                onFetchSkillStore = onFetchSkillStore,
                onSaveCustomCommand = onSaveCustomCommand,
                onTogglePlugin = onTogglePlugin,
                onOpenShell = {
                    activeTopic = SettingsDetailTopic.NONE
                    onOpenShell()
                },
                onToggleMcp = onToggleMcp,
                onTestMcp = onTestMcp,
                onAddMcp = onAddMcp,
                onAddMcpWithAuth = onAddMcpWithAuth,
                onAddConnectorPreset = onAddConnectorPreset,
                onConnectSsh = onConnectSsh,
                onSaveSshHost = onSaveSshHost,
                onQuickImportSsh = onQuickImportSsh,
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
    fontScale: Float,
    autoApproveSafe: Boolean,
    doneVoiceEnabled: Boolean,
    permissionRules: List<PermissionRule>,
    toolchains: List<ToolchainItem>,
    mcpServers: List<McpServerConfig>,
    connectorPresets: List<McpServerConfig>,
    workspaceConfig: KobrixConfigSummary,
    sshProfile: SshProfile,
    sshProfiles: List<SshProfile>,
    sshConnected: Boolean,
    sshStatus: String,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectThemeMode: (String) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectAccentPreset: (AccentPreset) -> Unit,
    onToggleShowMascot: (Boolean) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onToggleAutoApprove: (Boolean) -> Unit,
    onToggleDoneVoice: (Boolean) -> Unit,
    onTestVoice: () -> Unit,
    onAddPermissionRule: (String, String, String) -> Unit,
    onRemovePermissionRule: (Int) -> Unit,
    onSelectExecutionTarget: (ExecutionTarget) -> Unit,
    onInstallToolchain: (String) -> Unit,
    onInstallLinuxPackage: (String, String) -> Unit,
    onRecheckToolchains: () -> Unit,
    onCreateStarterSkills: () -> Unit,
    onSaveCustomSkill: (String, String, String) -> Unit,
    onSaveCustomAgent: (String, String, String, Boolean) -> Unit,
    onShowOnboarding: () -> Unit,
    onImportSkillFromGitHub: (String, (String) -> Unit) -> Unit,
    onFetchSkillStore: ((List<Triple<String, String, String>>) -> Unit) -> Unit,
    onSaveCustomCommand: (String, String, String) -> Unit,
    onTogglePlugin: (String, Boolean) -> Unit,
    onOpenShell: () -> Unit,
    onToggleMcp: (String) -> Unit,
    onTestMcp: (String) -> Unit,
    onAddMcp: (String, String, String) -> Unit,
    onAddMcpWithAuth: (String, String, String, String) -> Unit,
    onAddConnectorPreset: (McpServerConfig) -> Unit,
    onConnectSsh: (SshProfile) -> Unit,
    onSaveSshHost: (SshProfile) -> Unit,
    onQuickImportSsh: (String) -> Int,
    onTestSshHost: (SshProfile) -> Unit,
    onDuplicateSshHost: (SshProfile) -> Unit,
    onDeleteSshHost: (String) -> Unit,
    onDisconnectSsh: () -> Unit
) {
    val p = LocalKobrixPalette.current
    val context = LocalContext.current
    var showAddMcp by remember { mutableStateOf(false) }
    var editingMcp by remember { mutableStateOf<McpServerConfig?>(null) }
    var showAddSkill by remember { mutableStateOf(false) }
    var showAddCommand by remember { mutableStateOf(false) }
    var showAddPermRule by remember { mutableStateOf(false) }
    var showAddLinuxTool by remember { mutableStateOf(false) }
    var showQuickImportSsh by remember { mutableStateOf(false) }
    var sshSortAZ by remember { mutableStateOf(false) }
    var viewingSkill by remember { mutableStateOf<WorkspaceSkill?>(null) }
    var deletingToolchain by remember { mutableStateOf<ToolchainItem?>(null) }
    val tcScope = rememberCoroutineScope()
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
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-approve safe permissions", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Text("Skip prompts for safe reads & non-destructive commands. Turn OFF to ask every time.", fontSize = 12.sp, color = p.textMuted)
                            }
                            Switch(checked = autoApproveSafe, onCheckedChange = onToggleAutoApprove)
                        }
                    }

                    // Permission Rules
                    Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("PERMISSION RULES", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = p.crimsonPrimary)
                            Text(
                                "Allow, ask, or deny by tool or command pattern (* wildcard supported).",
                                fontSize = 12.sp,
                                color = p.textMuted
                            )
                            if (permissionRules.isEmpty()) {
                                Text("No custom rules yet.", fontSize = 12.5.sp, color = p.textSecondary)
                            } else {
                                permissionRules.forEachIndexed { idx, r ->
                                    Surface(shape = RoundedCornerShape(12.dp), color = p.cardElevated, border = BorderStroke(1.dp, p.cardStroke)) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${r.tool} · ${r.action.uppercase()}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = p.crimsonPrimary)
                                            Spacer(Modifier.width(8.dp))
                                            Text(r.pattern, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = p.textPrimary, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { onRemovePermissionRule(idx) }, modifier = Modifier.size(28.dp)) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = p.textMuted, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = p.crimsonSoft,
                                modifier = Modifier.fillMaxWidth().clickable { showAddPermRule = true }
                            ) {
                                Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                    Text("+ Add rule", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = p.crimsonPrimary)
                                }
                            }
                        }
                    }

                    // Background Work & Voice
                    val notifAllowed = remember { NotificationManagerCompat.from(context).areNotificationsEnabled() }
                    val storageAllowed = remember {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager() else true
                    }
                    Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("BACKGROUND WORK & VOICE", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = p.crimsonPrimary)
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Notifications", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                    Text("Keeps agent foreground service alive", fontSize = 12.sp, color = p.textMuted)
                                }
                                Text(if (notifAllowed) "✓ Allowed" else "Check", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (notifAllowed) p.emeraldBadge else p.crimsonPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("All files access", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                    Text("Allows editing projects in /sdcard", fontSize = 12.sp, color = p.textMuted)
                                }
                                Text(if (storageAllowed) "✓ Allowed" else "Restricted", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (storageAllowed) p.emeraldBadge else p.crimsonPrimary)
                            }
                            OutlinedButton(
                                onClick = {
                                    val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
                                    } else {
                                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    }
                                    runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                        .onFailure {
                                            context.startActivity(
                                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (storageAllowed) "Manage file access & app settings" else "Grant All Files Access", color = p.crimsonPrimary, fontSize = 13.sp)
                            }
                            HorizontalDivider(color = p.dividerHairline)
                            val pm = remember(context) { context.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager }
                            val batteryUnrestricted = remember(context) {
                                pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                            }
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Unrestricted battery", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                    Text("Keeps builds & agent tasks running in background", fontSize = 12.sp, color = p.textMuted)
                                }
                                Text(
                                    if (batteryUnrestricted) "✓ Allowed" else "Optimized",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (batteryUnrestricted) p.emeraldBadge else p.crimsonPrimary
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val i = Intent(
                                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(i)
                                    }.onFailure {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    if (batteryUnrestricted) "Manage battery settings" else "Allow unrestricted background run",
                                    color = p.crimsonPrimary,
                                    fontSize = 13.sp
                                )
                            }
                            HorizontalDivider(color = p.dividerHairline)
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Voice message when a task is done", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                    Text("Speaks \"Your task is completed, sir.\"", fontSize = 12.sp, color = p.textMuted)
                                }
                                Switch(checked = doneVoiceEnabled, onCheckedChange = onToggleDoneVoice)
                            }
                            TextButton(onClick = onTestVoice) {
                                Text("Test voice", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            SettingsDetailTopic.SKILLS_MCP -> {
                var sectionTab by remember { mutableStateOf("plugins") }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Plugins, skills & MCP", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showAddCommand = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(15.dp))
                        Text("Cmd", color = p.crimsonPrimary, fontSize = 12.sp)
                    }
                    TextButton(onClick = { showAddSkill = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(15.dp))
                        Text("Skill", color = p.crimsonPrimary, fontSize = 12.sp)
                    }
                    TextButton(onClick = { showAddMcp = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(15.dp))
                        Text("MCP", color = p.crimsonPrimary, fontSize = 12.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        "plugins" to "Plugins (${workspaceConfig.plugins.size})",
                        "skills" to "Skills (${workspaceConfig.skills.size})",
                        "agents" to "Agents (${workspaceConfig.agents.size})",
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
                                        Text("${workspaceConfig.rules.size} active rules · ${workspaceConfig.commands.size} slash commands", fontSize = 11.5.sp, color = p.textMuted)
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
                        items(workspaceConfig.plugins, key = { it.id }) { pl ->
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
                        items(workspaceConfig.skills, key = { it.sourcePath }) { sk ->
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
                        items(workspaceConfig.agents, key = { it.name }) { ag ->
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
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            srv.lastStatus,
                                            fontSize = 11.5.sp,
                                            color = if (srv.lastStatus.startsWith("Error", ignoreCase = true) || srv.lastStatus.contains("401")) p.crimsonPrimary else p.textMuted,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = if (srv.authHeader.isNotBlank()) p.emeraldBadge.copy(alpha = 0.14f) else p.crimsonSoft,
                                            modifier = Modifier.clickable { editingMcp = srv }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Edit,
                                                    contentDescription = "Edit MCP",
                                                    tint = if (srv.authHeader.isNotBlank()) p.emeraldBadge else p.crimsonPrimary,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    "Edit",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (srv.authHeader.isNotBlank()) p.emeraldBadge else p.crimsonPrimary
                                                )
                                            }
                                        }
                                        TextButton(onClick = { onTestMcp(srv.id) }) {
                                            Text("Test", color = p.crimsonPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                Text("Kobrix Execution Engine", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                                                    ExecutionTarget.LOCAL_SANDBOX -> "Fast default: runs directly inside your phone's active project folder (no heavy setup required)."
                                                    ExecutionTarget.PROOT_CLI -> "Full Linux mode: runs commands inside Ubuntu PRoot with apt, Node, Python, and Gradle."
                                                    ExecutionTarget.REMOTE_SSH -> "Connect your own VPS/PC in Settings → Remote servers (SSH) to run remotely."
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
                    toolchains.filter { it.id == "kobrix-bootstrap" || it.id == "ubuntu-proot" }.forEach { tc ->
                        ToolchainSetupCard(tc = tc, onInstall = { onInstallToolchain(tc.id) })
                        if (tc.installed && !tc.installing) {
                            TextButton(onClick = { deletingToolchain = tc }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete package", tint = p.crimsonPrimary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete ${tc.name}", fontSize = 11.5.sp, color = p.crimsonPrimary)
                            }
                        }
                    }
                    // Live Installed Packages Inventory
                    var pkgScan by remember { mutableStateOf<List<String>>(emptyList()) }
                    var pkgScanning by remember { mutableStateOf(false) }
                    val scanInstalled: () -> Unit = {
                        pkgScanning = true
                        tcScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            val filesDir = context.filesDir
                            val found = mutableListOf<String>()
                            val checks = listOf(
                                "bash" to listOf("bootstrap/usr/bin/bash", "sandbox/ubuntu-rootfs/bin/bash", "sandbox/ubuntu-rootfs/usr/bin/bash"),
                                "node" to listOf("bootstrap/usr/bin/node", "sandbox/ubuntu-rootfs/usr/bin/node", "sandbox/ubuntu-rootfs/usr/local/bin/node"),
                                "npm" to listOf("bootstrap/usr/bin/npm", "sandbox/ubuntu-rootfs/usr/bin/npm", "sandbox/ubuntu-rootfs/usr/local/bin/npm"),
                                "pnpm" to listOf("bootstrap/usr/bin/pnpm", "sandbox/ubuntu-rootfs/usr/local/bin/pnpm"),
                                "python3" to listOf("bootstrap/usr/bin/python3", "sandbox/ubuntu-rootfs/usr/bin/python3"),
                                "git" to listOf("bootstrap/usr/bin/git", "sandbox/ubuntu-rootfs/usr/bin/git"),
                                "gh" to listOf("bootstrap/usr/bin/gh", "sandbox/ubuntu-rootfs/usr/bin/gh", "sandbox/ubuntu-rootfs/usr/local/bin/gh"),
                                "curl" to listOf("bootstrap/usr/bin/curl", "sandbox/ubuntu-rootfs/usr/bin/curl"),
                                "ffmpeg" to listOf("bootstrap/usr/bin/ffmpeg", "sandbox/ubuntu-rootfs/usr/bin/ffmpeg"),
                                "craft-anything" to listOf("sandbox/ubuntu-rootfs/usr/local/bin/craft-anything", "sandbox/ubuntu-rootfs/opt/craft-anything/craft-anything"),
                                "rea" to listOf("sandbox/ubuntu-rootfs/usr/local/bin/rea", "sandbox/ubuntu-rootfs/opt/rea-npm/node_modules/.bin/rea"),
                                "android-sdk" to listOf("sandbox/ubuntu-rootfs/opt/android-sdk/.kobrix-ready")
                            )
                            checks.forEach { (label, rels) ->
                                if (rels.any { java.io.File(filesDir, it).exists() }) found.add(label)
                            }
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                pkgScan = found
                                pkgScanning = false
                            }
                        }
                    }
                    androidx.compose.runtime.LaunchedEffect(toolchains) { scanInstalled() }
                    Surface(shape = RoundedCornerShape(18.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Installed Packages (${pkgScan.size})",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    color = p.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = scanInstalled, enabled = !pkgScanning) {
                                    Text(if (pkgScanning) "Scanning..." else "Refresh", fontSize = 12.sp, color = p.crimsonPrimary)
                                }
                            }
                            if (pkgScan.isEmpty()) {
                                Text("No bootstrap/PRoot packages detected yet.", fontSize = 12.sp, color = p.textMuted)
                            } else {
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    pkgScan.forEach { pkg ->
                                        Surface(
                                            shape = CircleShape,
                                            color = p.emeraldSoft,
                                            border = BorderStroke(1.dp, p.emeraldBadge.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                "✓ $pkg",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = p.emeraldBadge,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsDetailTopic.LINUX_TOOLS -> {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Linux terminal & tools", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, modifier = Modifier.weight(1f))
                    Surface(
                        shape = CircleShape,
                        color = p.crimsonSoft,
                        modifier = Modifier.clickable { showAddLinuxTool = true }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Tool / Skill", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.crimsonPrimary)
                        }
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(shape = RoundedCornerShape(16.dp), color = p.crimsonSoft.copy(alpha = 0.55f), border = BorderStroke(1.dp, p.crimsonPrimary.copy(alpha = 0.25f))) {
                        Text(
                            text = "Bootstrap Slim (158 MB) = fast standalone ARM64 runtime (bash, node, pnpm, python, git, glibc).\nUbuntu PRoot = full Ubuntu container (apt, Craft Anything, REA, Gradle). Install whichever you need.",
                            fontSize = 11.8.sp,
                            lineHeight = 16.5.sp,
                            color = p.textPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    toolchains.filter { it.id == "kobrix-bootstrap" || it.id == "ubuntu-proot" }.forEach { tc ->
                        ToolchainSetupCard(tc = tc, onInstall = { onInstallToolchain(tc.id) })
                        if (tc.installed && !tc.installing) {
                            TextButton(onClick = { deletingToolchain = tc }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete package", tint = p.crimsonPrimary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete ${tc.name}", fontSize = 11.5.sp, color = p.crimsonPrimary)
                            }
                        }
                    }
                    // Live Installed Packages Inventory
                    var pkgScan by remember { mutableStateOf<List<String>>(emptyList()) }
                    var pkgScanning by remember { mutableStateOf(false) }
                    val scanInstalled: () -> Unit = {
                        pkgScanning = true
                        tcScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            val filesDir = context.filesDir
                            val found = mutableListOf<String>()
                            val checks = listOf(
                                "bash" to listOf("bootstrap/usr/bin/bash", "sandbox/ubuntu-rootfs/bin/bash", "sandbox/ubuntu-rootfs/usr/bin/bash"),
                                "node" to listOf("bootstrap/usr/bin/node", "sandbox/ubuntu-rootfs/usr/bin/node", "sandbox/ubuntu-rootfs/usr/local/bin/node"),
                                "npm" to listOf("bootstrap/usr/bin/npm", "sandbox/ubuntu-rootfs/usr/bin/npm", "sandbox/ubuntu-rootfs/usr/local/bin/npm"),
                                "pnpm" to listOf("bootstrap/usr/bin/pnpm", "sandbox/ubuntu-rootfs/usr/local/bin/pnpm"),
                                "python3" to listOf("bootstrap/usr/bin/python3", "sandbox/ubuntu-rootfs/usr/bin/python3"),
                                "git" to listOf("bootstrap/usr/bin/git", "sandbox/ubuntu-rootfs/usr/bin/git"),
                                "gh" to listOf("bootstrap/usr/bin/gh", "sandbox/ubuntu-rootfs/usr/bin/gh", "sandbox/ubuntu-rootfs/usr/local/bin/gh"),
                                "curl" to listOf("bootstrap/usr/bin/curl", "sandbox/ubuntu-rootfs/usr/bin/curl"),
                                "ffmpeg" to listOf("bootstrap/usr/bin/ffmpeg", "sandbox/ubuntu-rootfs/usr/bin/ffmpeg"),
                                "craft-anything" to listOf("sandbox/ubuntu-rootfs/usr/local/bin/craft-anything", "sandbox/ubuntu-rootfs/opt/craft-anything/craft-anything"),
                                "rea" to listOf("sandbox/ubuntu-rootfs/usr/local/bin/rea", "sandbox/ubuntu-rootfs/opt/rea-npm/node_modules/.bin/rea"),
                                "android-sdk" to listOf("sandbox/ubuntu-rootfs/opt/android-sdk/.kobrix-ready")
                            )
                            checks.forEach { (label, rels) ->
                                if (rels.any { java.io.File(filesDir, it).exists() }) found.add(label)
                            }
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                pkgScan = found
                                pkgScanning = false
                            }
                        }
                    }
                    androidx.compose.runtime.LaunchedEffect(toolchains) { scanInstalled() }
                    Surface(shape = RoundedCornerShape(18.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Installed Packages (${pkgScan.size})",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.5.sp,
                                    color = p.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = scanInstalled, enabled = !pkgScanning) {
                                    Text(if (pkgScanning) "Scanning..." else "Refresh", fontSize = 12.sp, color = p.crimsonPrimary)
                                }
                            }
                            if (pkgScan.isEmpty()) {
                                Text("No bootstrap/PRoot packages detected yet.", fontSize = 12.sp, color = p.textMuted)
                            } else {
                                @OptIn(ExperimentalLayoutApi::class)
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    pkgScan.forEach { pkg ->
                                        Surface(
                                            shape = CircleShape,
                                            color = p.emeraldSoft,
                                            border = BorderStroke(1.dp, p.emeraldBadge.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                "✓ $pkg",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = p.emeraldBadge,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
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
            }

            SettingsDetailTopic.APP_GAME_BUILD -> {
                Text("App & game building", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    toolchains.filter { it.id == "apk-buildkit" }.forEach { tc ->
                        ToolchainSetupCard(tc = tc, onInstall = { onInstallToolchain(tc.id) })
                    }
                    Surface(shape = RoundedCornerShape(20.dp), color = p.cardBg, border = BorderStroke(1.dp, p.cardStroke)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("On-Device Android & Godot 4 Support", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                            Text(
                                "Install Ubuntu PRoot + Android Build Kit above to compile, test, and profile Android apps and Godot 4 mobile games directly on your phone.",
                                fontSize = 13.sp,
                                color = p.textSecondary
                            )
                            Button(
                                onClick = onCreateStarterSkills,
                                colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                            ) {
                                Text("Load Starter Android & Godot Skills", color = Color.White)
                            }
                        }
                    }
                }
            }

            SettingsDetailTopic.REVERSE_ENGINEERING -> {
                Text("Code analysis & reverse engineering", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    toolchains.filter { it.id == "craft-anything" || it.id == "rea-agents" }.forEach { tc ->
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
                                        onCheckedChange = { wantOn ->
                                            if (wantOn && !tc.installed) {
                                                // Never auto-start a large download from toggle; user explicitly taps Install
                                            }
                                        },
                                        enabled = tc.installed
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
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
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
                                    if (tc.installed && !tc.installing) {
                                        IconButton(onClick = { deletingToolchain = tc }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Remove toolchain", tint = p.crimsonPrimary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsDetailTopic.SSH_MANAGER -> {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Remote servers (SSH)", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = p.textPrimary, modifier = Modifier.weight(1f))
                    Surface(
                        shape = CircleShape,
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke),
                        modifier = Modifier.clickable { showQuickImportSsh = true }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Import", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.crimsonPrimary)
                        }
                    }
                    Button(
                        onClick = { editingHost = SshProfile(id = "") },
                        colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", color = Color.White, fontSize = 12.sp)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sshQuery,
                        onValueChange = { sshQuery = it },
                        placeholder = { Text("Search hosts") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (sshSortAZ) p.crimsonSoft else p.cardBg,
                        border = BorderStroke(1.dp, if (sshSortAZ) p.crimsonPrimary else p.cardStroke),
                        modifier = Modifier.clickable { sshSortAZ = !sshSortAZ }
                    ) {
                        Text("A-Z", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = if (sshSortAZ) p.crimsonPrimary else p.textPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp))
                    }
                }
                Text(sshStatus, fontSize = 12.sp, color = if (sshConnected) p.emeraldBadge else p.crimsonPrimary)
                val filteredHosts = remember(sshProfiles, sshQuery, sshSortAZ) {
                    val q = sshQuery.trim().lowercase()
                    val base = if (q.isEmpty()) sshProfiles else sshProfiles.filter {
                        it.label.lowercase().contains(q) || it.host.lowercase().contains(q) || it.group.lowercase().contains(q)
                    }
                    if (sshSortAZ) base.sortedBy { it.label.ifBlank { it.host }.lowercase() } else base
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
                Text(com.kobrix.code.engine.core.KobrixI18n.trState("settings_appearance", "Appearance"), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 560.dp)
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Font size", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                            Text(
                                "${(fontScale * 100).toInt()}%",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = p.crimsonPrimary
                            )
                        }
                        androidx.compose.material3.Slider(
                            value = fontScale,
                            onValueChange = { onChangeFontScale(it) },
                            valueRange = 0.85f..1.30f,
                            steps = 8,
                            colors = androidx.compose.material3.SliderDefaults.colors(
                                thumbColor = p.crimsonPrimary,
                                activeTrackColor = p.crimsonPrimary,
                                inactiveTrackColor = p.cardStroke
                            )
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(0.90f to "Small", 1.00f to "Default", 1.12f to "Large", 1.25f to "XL").forEach { (sc, label) ->
                                val selected = kotlin.math.abs(fontScale - sc) < 0.03f
                                Surface(
                                    shape = CircleShape,
                                    color = if (selected) p.crimsonSoft else p.cardElevated,
                                    border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onChangeFontScale(sc) }
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) p.crimsonPrimary else p.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = p.cardElevated,
                            border = BorderStroke(1.dp, p.dividerHairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Preview: Kobrix Code scales chat, editor labels, and settings cleanly.",
                                fontSize = 13.5.sp,
                                color = p.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                        HorizontalDivider(color = p.dividerHairline)
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AI Mascot Companion", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Text("Show chibi developer above message bar", fontSize = 12.sp, color = p.textMuted)
                            }
                            Switch(checked = showMascot, onCheckedChange = onToggleShowMascot)
                        }
                        HorizontalDivider(color = p.dividerHairline)
                        val langRepo = remember(context) { com.kobrix.code.core.storage.ProviderCatalogRepository(context) }
                        val langScope = rememberCoroutineScope()
                        var activeLang by remember { mutableStateOf(langRepo.getAppLanguage()) }
                        var langStatus by remember { mutableStateOf("") }
                        var langLoading by remember { mutableStateOf(false) }
                        var langPacks by remember {
                            mutableStateOf(
                                listOf(
                                    com.kobrix.code.engine.core.LanguagePackMeta("en", "English", "English", false, "languages/en/en.json"),
                                    com.kobrix.code.engine.core.LanguagePackMeta("hi", "Hindi", "हिन्दी", false, "languages/hi/hi.json"),
                                    com.kobrix.code.engine.core.LanguagePackMeta("bn", "Bengali", "বাংলা", false, "languages/bn/bn.json"),
                                    com.kobrix.code.engine.core.LanguagePackMeta("es", "Spanish", "Español", false, "languages/es/es.json"),
                                    com.kobrix.code.engine.core.LanguagePackMeta("ar", "Arabic", "العربية", true, "languages/ar/ar.json")
                                )
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Language Packs", fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                    Text("Downloaded on demand from kobrix-languages (supports RTL)", fontSize = 11.5.sp, color = p.textMuted)
                                }
                                TextButton(
                                    enabled = !langLoading,
                                    onClick = {
                                        langLoading = true
                                        langStatus = "Checking packs..."
                                        langScope.launch {
                                            com.kobrix.code.engine.core.KobrixI18n.fetchIndex()
                                                .onSuccess { list ->
                                                    if (list.isNotEmpty()) langPacks = list
                                                    langStatus = "${list.size} packs available"
                                                }
                                                .onFailure { err -> langStatus = "Sync failed: ${err.message?.take(60)}" }
                                            langLoading = false
                                        }
                                    }
                                ) { Text("Refresh", color = p.crimsonPrimary, fontSize = 12.sp) }
                            }
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                langPacks.forEach { pack ->
                                    val selected = activeLang == pack.code
                                    Surface(
                                        shape = CircleShape,
                                        color = if (selected) p.crimsonSoft else p.cardElevated,
                                        border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke),
                                        modifier = Modifier.clickable(enabled = !langLoading) {
                                            langLoading = true
                                            langStatus = "Applying ${pack.name}..."
                                            langScope.launch {
                                                com.kobrix.code.engine.core.KobrixI18n.downloadAndApply(context, pack)
                                                    .onSuccess {
                                                        langRepo.setAppLanguage(pack.code)
                                                        activeLang = pack.code
                                                        langStatus = "Active: ${pack.native_name}"
                                                    }
                                                    .onFailure { err -> langStatus = "Download failed: ${err.message?.take(60)}" }
                                                langLoading = false
                                            }
                                        }
                                    ) {
                                        Text(
                                            pack.native_name,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (selected) p.crimsonPrimary else p.textPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            if (langStatus.isNotBlank()) {
                                Text(langStatus, fontSize = 11.5.sp, color = p.textMuted)
                            }
                        }
                        HorizontalDivider(color = p.dividerHairline)
                        var analyticsOn by remember { mutableStateOf(langRepo.isAnalyticsOptIn()) }
                        var analyticsMsg by remember { mutableStateOf("") }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        com.kobrix.code.engine.core.KobrixI18n.trState("settings_analytics", "Anonymous Usage Stats"),
                                        fontWeight = FontWeight.SemiBold,
                                        color = p.textPrimary
                                    )
                                    Text(
                                        com.kobrix.code.engine.core.KobrixI18n.trState(
                                            "settings_analytics_desc",
                                            "Sends only device model, Android version, provider host & crash stacks. Never sends API keys or chat history."
                                        ),
                                        fontSize = 11.5.sp,
                                        color = p.textMuted
                                    )
                                }
                                Switch(
                                    checked = analyticsOn,
                                    onCheckedChange = {
                                        analyticsOn = it
                                        langRepo.setAnalyticsOptIn(it)
                                        analyticsMsg = if (it) "Enabled" else "Disabled"
                                    }
                                )
                            }
                            if (analyticsMsg.isNotBlank()) {
                                Text(analyticsMsg, fontSize = 11.5.sp, color = p.emeraldBadge)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                }
            }

            SettingsDetailTopic.WEB_AND_IMAGE -> {
                val repo = remember(context) { com.kobrix.code.core.storage.ProviderCatalogRepository(context) }
                var searchMode by remember { mutableStateOf(repo.getSearchEngineMode()) }
                var tavilyKey by remember { mutableStateOf(repo.getSearchApiKey("tavily")) }
                var exaKey by remember { mutableStateOf(repo.getSearchApiKey("exa")) }
                var firecrawlKey by remember { mutableStateOf(repo.getSearchApiKey("firecrawl")) }
                var braveKey by remember { mutableStateOf(repo.getSearchApiKey("brave")) }
                var imgEnabled by remember { mutableStateOf(repo.isImageGenEnabled()) }
                var imgBaseUrl by remember { mutableStateOf(repo.getImageGenBaseUrl()) }
                var imgApiKey by remember { mutableStateOf(repo.getImageGenApiKey()) }
                var imgModel by remember { mutableStateOf(repo.getImageGenModel()) }
                var showKeys by remember { mutableStateOf(false) }
                var savedBanner by remember { mutableStateOf<String?>(null) }

                Text("Search & image APIs", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Token Saver is active by default (browser_read: 3,500 chars · web_fetch: 5,000 chars). Optional API keys are stored encrypted on this device and auto-fall back to free search if unavailable.",
                        fontSize = 12.5.sp,
                        color = p.textMuted
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Preferred Search Engine",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = p.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showKeys = !showKeys }) {
                            Icon(
                                if (showKeys) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showKeys) "Hide keys" else "Show keys",
                                tint = p.crimsonPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (showKeys) "Hide" else "Show keys", fontSize = 11.5.sp, color = p.crimsonPrimary)
                        }
                    }

                    val modes = listOf("auto" to "Auto", "free" to "Free Only", "tavily" to "Tavily", "exa" to "Exa", "firecrawl" to "Firecrawl", "brave" to "Brave")
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        modes.forEach { (id, label) ->
                            val selected = searchMode == id
                            Surface(
                                shape = CircleShape,
                                color = if (selected) p.crimsonSoft else p.cardBg,
                                border = BorderStroke(1.dp, if (selected) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.clickable { searchMode = id }
                            ) {
                                Text(
                                    label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) p.crimsonPrimary else p.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    val keyVisual = if (showKeys) VisualTransformation.None else PasswordVisualTransformation()
                    OutlinedTextField(
                        value = tavilyKey,
                        onValueChange = { tavilyKey = it },
                        label = { Text("Tavily API Key (optional)") },
                        singleLine = true,
                        visualTransformation = keyVisual,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = exaKey,
                        onValueChange = { exaKey = it },
                        label = { Text("Exa API Key (optional)") },
                        singleLine = true,
                        visualTransformation = keyVisual,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = firecrawlKey,
                        onValueChange = { firecrawlKey = it },
                        label = { Text("Firecrawl API Key (optional)") },
                        singleLine = true,
                        visualTransformation = keyVisual,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                    OutlinedTextField(
                        value = braveKey,
                        onValueChange = { braveKey = it },
                        label = { Text("Brave Search API Key (optional)") },
                        singleLine = true,
                        visualTransformation = keyVisual,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )

                    HorizontalDivider(color = p.dividerHairline, modifier = Modifier.padding(vertical = 4.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Image Generation (generate_image)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                Text(
                                    if (imgEnabled) "Enabled · saves PNGs to <workspace>/generated/" else "Disabled · tool hidden from agent",
                                    fontSize = 11.5.sp,
                                    color = if (imgEnabled) p.emeraldBadge else p.textMuted
                                )
                            }
                            Switch(
                                checked = imgEnabled,
                                onCheckedChange = {
                                    imgEnabled = it
                                    repo.setImageGenEnabled(it)
                                }
                            )
                        }
                    }

                    if (imgEnabled) {
                        OutlinedTextField(
                            value = imgBaseUrl,
                            onValueChange = { imgBaseUrl = it },
                            label = { Text("Image API Base URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = imgModel,
                            onValueChange = { imgModel = it },
                            label = { Text("Image Model (e.g. gpt-image-1, dall-e-3)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedTextField(
                            value = imgApiKey,
                            onValueChange = { imgApiKey = it },
                            label = { Text("Image API Key") },
                            singleLine = true,
                            visualTransformation = keyVisual,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    savedBanner?.let { msg ->
                        Text(msg, fontSize = 12.sp, color = p.emeraldBadge, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            repo.setSearchEngineMode(searchMode)
                            repo.setSearchApiKey("tavily", tavilyKey)
                            repo.setSearchApiKey("exa", exaKey)
                            repo.setSearchApiKey("firecrawl", firecrawlKey)
                            repo.setSearchApiKey("brave", braveKey)
                            repo.setImageGenEnabled(imgEnabled)
                            repo.setImageGenBaseUrl(imgBaseUrl)
                            repo.setImageGenModel(imgModel)
                            repo.setImageGenApiKey(imgApiKey)
                            savedBanner = "Saved securely to encrypted device vault."
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                    ) {
                        Text("Save Search & Image Settings", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            SettingsDetailTopic.ABOUT -> {
                val aboutContext = LocalContext.current
                val openUrl: (String) -> Unit = { url ->
                    runCatching {
                        aboutContext.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    }
                }
                Text(com.kobrix.code.engine.core.KobrixI18n.trState("settings_about", "Connection & about"), fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Hero Brand Card
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                com.kobrix.code.ui.components.KobrixEmblem(size = 52.dp, withRing = true)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Kobrix Code", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = p.textPrimary)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = p.crimsonPrimary.copy(alpha = 0.14f)) {
                                            Text(
                                                "v${com.kobrix.code.BuildConfig.VERSION_NAME} (${com.kobrix.code.BuildConfig.VERSION_CODE})",
                                                fontSize = 11.sp,
                                                color = p.crimsonPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        Surface(shape = RoundedCornerShape(8.dp), color = p.cardElevated) {
                                            Text(
                                                "Apache-2.0",
                                                fontSize = 11.sp,
                                                color = p.textSecondary,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                "Autonomous AI coding agent, multi-tab code editor, inline media player, and mobile dev studio running directly on Android.",
                                fontSize = 12.8.sp,
                                color = p.textSecondary,
                                lineHeight = 18.sp
                            )
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = p.cardElevated,
                                border = BorderStroke(1.dp, p.dividerHairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { openUrl("https://github.com/inyogeshwar") }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    var avatarBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
                                    androidx.compose.runtime.LaunchedEffect(Unit) {
                                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                            avatarBitmap = runCatching {
                                                java.net.URL("https://github.com/inyogeshwar.png?size=160").openStream().use { s ->
                                                    android.graphics.BitmapFactory.decodeStream(s)
                                                }
                                            }.getOrNull()
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(p.crimsonPrimary.copy(alpha = 0.14f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val bmp = avatarBitmap
                                        if (bmp != null) {
                                            androidx.compose.foundation.Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Yogeshwar",
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Icon(Icons.Rounded.Person, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Created by Yogeshwar", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                        Text("github.com/inyogeshwar", fontSize = 11.5.sp, color = p.textMuted)
                                    }
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    // Links & Project Resources Card
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke)
                    ) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            val links = listOf(
                                Triple(Icons.Rounded.Language, "Official Website" to "inyogeshwar.github.io/kobrix-code", "https://inyogeshwar.github.io/kobrix-code/"),
                                Triple(Icons.Rounded.Description, "Documentation" to "Setup guides, BYOK, skills & MCP", "https://inyogeshwar.github.io/kobrix-code/docs.html"),
                                Triple(Icons.Rounded.Code, "GitHub Repository" to "Source code, issues & contributions", "https://github.com/inyogeshwar/kobrix-code"),
                                Triple(Icons.Rounded.Download, "Latest Releases" to "Universal APK & bootstrap updates", "https://github.com/inyogeshwar/kobrix-code/releases/latest"),
                                Triple(Icons.Rounded.Shield, "License & Security" to "Apache License 2.0 • Open Source", "https://github.com/inyogeshwar/kobrix-code/blob/main/LICENSE")
                            )
                            links.forEachIndexed { index, (icon, labelPair, url) ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { openUrl(url) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .background(p.cardElevated, RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(icon, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(labelPair.first, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                        Text(labelPair.second, fontSize = 11.5.sp, color = p.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(16.dp))
                                }
                                if (index < links.lastIndex) {
                                    HorizontalDivider(
                                        color = p.dividerHairline,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Runtime & Connection Card
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Connection & workspace", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = p.textPrimary)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Active workspace", fontSize = 12.5.sp, color = p.textMuted)
                                Text(activeWorkspace, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Execution mode", fontSize = 12.5.sp, color = p.textMuted)
                                Text(executionTarget.label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("SSH status", fontSize = 12.5.sp, color = p.textMuted)
                                Text(
                                    if (sshConnected) "Connected" else "Offline",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (sshConnected) p.emeraldBadge else p.textSecondary
                                )
                            }
                            Surface(shape = RoundedCornerShape(12.dp), color = p.cardElevated, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    activeWorkspacePath,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.5.sp,
                                    color = p.textMuted,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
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

                    // App Updates & Quick Tour Card (below Connection & workspace, matching About style)
                    val updCtx = androidx.compose.ui.platform.LocalContext.current
                    val updScope = rememberCoroutineScope()
                    val updState by com.kobrix.code.engine.update.KobrixAppUpdater.state.collectAsState()
                    var autoUpd by remember {
                        mutableStateOf(com.kobrix.code.engine.update.KobrixAppUpdater.isAutoCheckEnabled(updCtx))
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke)
                    ) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = updState !is com.kobrix.code.engine.update.KobrixUpdateState.Checking) {
                                        if (updState is com.kobrix.code.engine.update.KobrixUpdateState.Available ||
                                            updState is com.kobrix.code.engine.update.KobrixUpdateState.ReadyToInstall
                                        ) {
                                            com.kobrix.code.engine.update.KobrixAppUpdater.openDialogIfAvailable()
                                        } else {
                                            updScope.launch {
                                                com.kobrix.code.engine.update.KobrixAppUpdater.checkForUpdates(updCtx, manual = true)
                                            }
                                        }
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(p.cardElevated, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("App updates", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                    Text(
                                        text = when (val st = updState) {
                                            is com.kobrix.code.engine.update.KobrixUpdateState.Checking -> "Checking GitHub Releases…"
                                            is com.kobrix.code.engine.update.KobrixUpdateState.UpToDate -> "Up to date (v${st.currentVersion})"
                                            is com.kobrix.code.engine.update.KobrixUpdateState.Available -> "Update available: ${st.release.tag}"
                                            is com.kobrix.code.engine.update.KobrixUpdateState.Downloading -> "Downloading ${st.release.tag}…"
                                            is com.kobrix.code.engine.update.KobrixUpdateState.ReadyToInstall -> "Ready to install ${st.release.tag}"
                                            is com.kobrix.code.engine.update.KobrixUpdateState.Error -> st.message
                                            else -> "Current version: v${com.kobrix.code.BuildConfig.VERSION_NAME}"
                                        },
                                        fontSize = 11.5.sp,
                                        color = p.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = p.crimsonPrimary.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (updState is com.kobrix.code.engine.update.KobrixUpdateState.Available) "View" else "Check",
                                        color = p.crimsonPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = p.dividerHairline,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(p.cardElevated, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Auto-check every 6 hours", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                    Text("Notify in background when new APK drops", fontSize = 11.5.sp, color = p.textMuted)
                                }
                                Switch(
                                    checked = autoUpd,
                                    onCheckedChange = {
                                        autoUpd = it
                                        com.kobrix.code.engine.update.KobrixAppUpdater.setAutoCheckEnabled(updCtx, it)
                                    }
                                )
                            }
                            HorizontalDivider(
                                color = p.dividerHairline,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onShowOnboarding() }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(p.cardElevated, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = p.crimsonPrimary, modifier = Modifier.size(18.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Replay Quick Tour", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = p.textPrimary)
                                    Text("Open the 3-step onboarding walkthrough again", fontSize = 11.5.sp, color = p.textMuted)
                                }
                                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Text(
                        "© 2026 Kobrix Code • Yogeshwar (@inyogeshwar)",
                        fontSize = 11.sp,
                        color = p.textMuted,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }

            SettingsDetailTopic.NONE -> Unit
        }
    }

    deletingToolchain?.let { tc ->
        AlertDialog(
            onDismissRequest = { deletingToolchain = null },
            containerColor = p.cardBg,
            title = { Text("Delete ${tc.name}?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This removes downloaded files for ${tc.name} to free storage on your phone. You can reinstall it anytime.",
                    fontSize = 13.sp,
                    color = p.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val targetId = tc.id
                    deletingToolchain = null
                    tcScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                        val filesDir = context.filesDir
                        val targets = when (targetId) {
                            "kobrix-bootstrap" -> listOf(java.io.File(filesDir, "bootstrap"))
                            "ubuntu-proot" -> listOf(java.io.File(filesDir, "sandbox/ubuntu-rootfs"))
                            "craft-anything" -> listOf(
                                java.io.File(filesDir, "sandbox/ubuntu-rootfs/opt/craft-anything"),
                                java.io.File(filesDir, "sandbox/ubuntu-rootfs/usr/local/bin/craft-anything"),
                                java.io.File(filesDir, "sandbox/ubuntu-rootfs/root/.local/bin/craft-anything")
                            )
                            "rea-agents" -> listOf(
                                java.io.File(filesDir, "sandbox/ubuntu-rootfs/opt/rea-npm"),
                                java.io.File(filesDir, "sandbox/ubuntu-rootfs/usr/local/bin/rea"),
                                java.io.File(filesDir, "sandbox/ubuntu-rootfs/root/.local/bin/rea")
                            )
                            "apk-buildkit" -> listOf(
                                java.io.File(filesDir, "sandbox/ubuntu-rootfs/opt/android-sdk")
                            )
                            else -> emptyList()
                        }
                        targets.forEach { dir ->
                            runCatching { if (dir.exists()) dir.deleteRecursively() }
                        }
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            onRecheckToolchains()
                        }
                    }
                }) { Text("Delete", color = p.crimsonPrimary, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingToolchain = null }) { Text("Cancel") }
            }
        )
    }

    editingMcp?.let { srv ->
        val mcpScope = rememberCoroutineScope()
        var editName by remember(srv.id) { mutableStateOf(srv.name) }
        var editUrl by remember(srv.id) { mutableStateOf(srv.url) }
        var editAuth by remember(srv.id) { mutableStateOf(srv.authHeader) }
        var showEditKey by remember(srv.id) { mutableStateOf(false) }
        var testStatus by remember(srv.id) { mutableStateOf<String?>(null) }
        var testOk by remember(srv.id) { mutableStateOf<Boolean?>(null) }
        var testing by remember(srv.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { editingMcp = null },
            containerColor = p.cardBg,
            title = { Text("Edit MCP · ${srv.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Edit endpoint or API key (raw tokens auto-prefix with Bearer). Tap Test to verify before saving.",
                        fontSize = 11.5.sp,
                        color = p.textMuted
                    )
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Server Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editUrl,
                        onValueChange = { editUrl = it },
                        label = { Text("HTTP Endpoint URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editAuth,
                        onValueChange = { editAuth = it },
                        label = { Text("API Key / Authorization Header") },
                        placeholder = { Text("e.g. ntn_... or Bearer ...") },
                        visualTransformation = if (showEditKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showEditKey = !showEditKey }) {
                                Icon(
                                    if (showEditKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle key visibility",
                                    tint = p.textMuted
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    testStatus?.let { statusMsg ->
                        Text(
                            statusMsg,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = when (testOk) {
                                true -> p.emeraldBadge
                                false -> p.crimsonPrimary
                                null -> p.textMuted
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        enabled = !testing && editUrl.isNotBlank(),
                        onClick = {
                            testing = true
                            testOk = null
                            testStatus = "Testing connection..."
                            mcpScope.launch {
                                val probe = srv.copy(
                                    name = editName.trim().ifBlank { srv.name },
                                    url = editUrl.trim().ifBlank { srv.url },
                                    authHeader = editAuth.trim()
                                )
                                val res = com.kobrix.code.engine.McpClient().listTools(probe)
                                testing = false
                                res.onSuccess { tools ->
                                    testOk = true
                                    testStatus = "Connected · ${tools.size} tool(s) discovered"
                                }.onFailure { err ->
                                    testOk = false
                                    testStatus = "Failed: ${err.message?.take(120) ?: "Unreachable"}"
                                }
                            }
                        }
                    ) { Text(if (testing) "Testing..." else "Test", color = p.emeraldBadge, fontWeight = FontWeight.SemiBold) }
                    TextButton(onClick = {
                        onAddMcpWithAuth(editName.trim().ifBlank { srv.name }, editUrl.trim().ifBlank { srv.url }, srv.description, editAuth.trim())
                        editingMcp = null
                        onTestMcp(srv.id)
                    }) { Text("Save", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
                }
            },
            dismissButton = { TextButton(onClick = { editingMcp = null }) { Text("Cancel") } }
        )
    }

    if (showAddMcp) {
        val mcpScope = rememberCoroutineScope()
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("http://127.0.0.1:4096/mcp") }
        var auth by remember { mutableStateOf("") }
        var showAddKey by remember { mutableStateOf(false) }
        var testStatus by remember { mutableStateOf<String?>(null) }
        var testOk by remember { mutableStateOf<Boolean?>(null) }
        var testing by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddMcp = false },
            containerColor = p.cardBg,
            title = { Text("Add MCP Server", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("HTTP Endpoint URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = auth,
                        onValueChange = { auth = it },
                        label = { Text("API Key / Auth Header (optional)") },
                        visualTransformation = if (showAddKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showAddKey = !showAddKey }) {
                                Icon(
                                    if (showAddKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Toggle key visibility",
                                    tint = p.textMuted
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    testStatus?.let { statusMsg ->
                        Text(
                            statusMsg,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = when (testOk) {
                                true -> p.emeraldBadge
                                false -> p.crimsonPrimary
                                null -> p.textMuted
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        enabled = !testing && url.isNotBlank(),
                        onClick = {
                            testing = true
                            testOk = null
                            testStatus = "Testing connection..."
                            mcpScope.launch {
                                val probe = McpServerConfig(
                                    id = "probe",
                                    name = name.trim().ifBlank { "MCP" },
                                    url = url.trim(),
                                    description = "Custom HTTP MCP",
                                    enabled = true,
                                    authHeader = auth.trim()
                                )
                                val res = com.kobrix.code.engine.McpClient().listTools(probe)
                                testing = false
                                res.onSuccess { tools ->
                                    testOk = true
                                    testStatus = "Connected · ${tools.size} tool(s) discovered"
                                }.onFailure { err ->
                                    testOk = false
                                    testStatus = "Failed: ${err.message?.take(120) ?: "Unreachable"}"
                                }
                            }
                        }
                    ) { Text(if (testing) "Testing..." else "Test", color = p.emeraldBadge, fontWeight = FontWeight.SemiBold) }
                    TextButton(onClick = {
                        if (name.isNotBlank() && url.isNotBlank()) onAddMcpWithAuth(name.trim(), url.trim(), "Custom HTTP MCP", auth.trim())
                        showAddMcp = false
                    }) { Text("Save", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
                }
            },
            dismissButton = { TextButton(onClick = { showAddMcp = false }) { Text("Cancel") } }
        )
    }

    if (showAddSkill) {
        var skillTab by remember { mutableStateOf("store") }
        var createKind by remember { mutableStateOf("skill") }
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var githubUrl by remember { mutableStateOf("") }
        var importMsg by remember { mutableStateOf("") }
        var storeItems by remember { mutableStateOf<List<Triple<String, String, String>>>(emptyList()) }
        var storeLoading by remember { mutableStateOf(false) }
        val installedSlugs = remember(workspaceConfig.skills) {
            workspaceConfig.skills.flatMap { listOf(it.id.lowercase(), it.name.lowercase()) }.toSet()
        }

        androidx.compose.runtime.LaunchedEffect(skillTab) {
            if (skillTab == "store" && storeItems.isEmpty() && !storeLoading) {
                storeLoading = true
                onFetchSkillStore { items ->
                    storeItems = items
                    storeLoading = false
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showAddSkill = false },
            containerColor = p.cardBg,
            title = { Text("Add Workspace Skill", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("store" to "Store", "manual" to "Create", "github" to "GitHub").forEach { (k, label) ->
                            val sel = skillTab == k
                            Surface(
                                shape = CircleShape,
                                color = if (sel) p.crimsonSoft else p.cardElevated,
                                border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.weight(1f).clickable { skillTab = k }
                            ) {
                                Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(label, fontSize = 12.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.crimsonPrimary else p.textPrimary)
                                }
                            }
                        }
                    }
                    when (skillTab) {
                        "store" -> {
                            if (storeLoading) {
                                Text("Loading Kobrix Skill Store…", fontSize = 12.5.sp, color = p.textMuted)
                            } else if (storeItems.isEmpty()) {
                                Text("No remote skills loaded yet. Check your connection or use GitHub tab.", fontSize = 12.sp, color = p.textMuted)
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    storeItems.forEach { (sName, sDesc, rawUrl) ->
                                        val isInstalled = sName.lowercase() in installedSlugs
                                        Surface(shape = RoundedCornerShape(14.dp), color = p.cardElevated, border = BorderStroke(1.dp, p.cardStroke)) {
                                            Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(sName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = p.textPrimary)
                                                    Text(sDesc, fontSize = 11.sp, color = p.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                                if (isInstalled) {
                                                    Surface(shape = CircleShape, color = Color(0x1A10B981)) {
                                                        Text(
                                                            "Installed",
                                                            color = p.emeraldBadge,
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 11.5.sp,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                        )
                                                    }
                                                } else {
                                                    TextButton(onClick = {
                                                        importMsg = "Installing $sName…"
                                                        onImportSkillFromGitHub(rawUrl) { msg ->
                                                            importMsg = msg
                                                        }
                                                    }) {
                                                        Text("Install", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (importMsg.isNotBlank()) {
                                Text(importMsg, fontSize = 11.5.sp, color = if (importMsg.startsWith("✓")) p.emeraldBadge else p.crimsonPrimary)
                            }
                        }
                        "manual" -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("skill" to "Skill", "agent" to "Agent Skill").forEach { (k, label) ->
                                    val sel = createKind == k
                                    Surface(
                                        shape = CircleShape,
                                        color = if (sel) p.crimsonSoft else p.cardElevated,
                                        border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                                        modifier = Modifier.weight(1f).clickable { createKind = k }
                                    ) {
                                        Box(modifier = Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                            Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (sel) p.crimsonPrimary else p.textMuted)
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text(if (createKind == "agent") "Agent name (e.g. ui-reviewer)" else "Skill name (e.g. rust-audit)") },
                                singleLine = true
                            )
                            OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Short description") }, singleLine = true)
                            OutlinedTextField(
                                value = body,
                                onValueChange = { body = it },
                                label = { Text(if (createKind == "agent") "Agent system prompt (Markdown)" else "Instructions (Markdown)") },
                                minLines = 3,
                                maxLines = 6
                            )
                        }
                        else -> {
                            Text(
                                "Paste any GitHub repo (owner/repo) or SKILL.md URL to import its instructions into .kobrix/skills/.",
                                fontSize = 12.sp,
                                color = p.textMuted
                            )
                            OutlinedTextField(
                                value = githubUrl,
                                onValueChange = { githubUrl = it },
                                label = { Text("GitHub URL or owner/repo") },
                                placeholder = { Text("https://github.com/owner/repo") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (importMsg.isNotBlank()) {
                                Text(importMsg, fontSize = 11.5.sp, color = if (importMsg.startsWith("✓")) p.emeraldBadge else p.crimsonPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                when (skillTab) {
                    "manual" -> TextButton(onClick = {
                        if (name.isNotBlank() && body.isNotBlank()) {
                            if (createKind == "agent") {
                                onSaveCustomAgent(name, desc, body, false)
                            } else {
                                onSaveCustomSkill(name, desc, body)
                            }
                        }
                        showAddSkill = false
                    }) { Text(if (createKind == "agent") "Create Agent" else "Create", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
                    "github" -> TextButton(onClick = {
                        importMsg = "Importing…"
                        onImportSkillFromGitHub(githubUrl) { msg ->
                            importMsg = msg
                            if (msg.startsWith("✓")) showAddSkill = false
                        }
                    }) { Text("Import", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
                    else -> TextButton(onClick = { showAddSkill = false }) { Text("Done", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
                }
            },
            dismissButton = { if (skillTab != "store") TextButton(onClick = { showAddSkill = false }) { Text("Cancel") } }
        )
    }

    if (showAddCommand) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var prompt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCommand = false },
            containerColor = p.cardBg,
            title = { Text("Custom command", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name (without /)") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, singleLine = true)
                    OutlinedTextField(value = prompt, onValueChange = { prompt = it }, label = { Text("Prompt") }, minLines = 3, maxLines = 6)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && prompt.isNotBlank()) onSaveCustomCommand(name, desc, prompt)
                    showAddCommand = false
                }) { Text("Save", color = p.crimsonPrimary) }
            },
            dismissButton = { TextButton(onClick = { showAddCommand = false }) { Text("Cancel") } }
        )
    }

    if (showAddPermRule) {
        var tool by remember { mutableStateOf("shell") }
        var pattern by remember { mutableStateOf("") }
        var action by remember { mutableStateOf("deny") }
        AlertDialog(
            onDismissRequest = { showAddPermRule = false },
            containerColor = p.cardBg,
            title = { Text("Permission rule", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("shell", "edit", "read", "webfetch", "mcp").forEach { t ->
                            val sel = tool == t
                            Surface(
                                shape = CircleShape,
                                color = if (sel) p.crimsonSoft else p.cardElevated,
                                border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.clickable { tool = t }
                            ) {
                                Text(t, fontSize = 11.sp, color = if (sel) p.crimsonPrimary else p.textPrimary, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                            }
                        }
                    }
                    OutlinedTextField(value = pattern, onValueChange = { pattern = it }, label = { Text("Pattern (e.g. rm -rf *)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("allow", "ask", "deny").forEach { a ->
                            val sel = action == a
                            Surface(
                                shape = CircleShape,
                                color = if (sel) p.crimsonSoft else p.cardElevated,
                                border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.weight(1f).clickable { action = a }
                            ) {
                                Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(if (sel) "✓ $a" else a, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (sel) p.crimsonPrimary else p.textPrimary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pattern.isNotBlank()) onAddPermissionRule(tool, action, pattern)
                    showAddPermRule = false
                }) { Text("Add", color = p.crimsonPrimary) }
            },
            dismissButton = { TextButton(onClick = { showAddPermRule = false }) { Text("Cancel") } }
        )
    }

    if (showAddLinuxTool) {
        var toolTab by remember { mutableStateOf("popular") }
        var repoInput by remember { mutableStateOf("") }
        var pkgKind by remember { mutableStateOf("apt") }
        var pkgInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddLinuxTool = false },
            containerColor = p.cardBg,
            title = { Text("Download Tool or Skill", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("popular" to "1-Click", "github" to "GitHub Repo", "pkg" to "Package").forEach { (k, label) ->
                            val sel = toolTab == k
                            Surface(
                                shape = CircleShape,
                                color = if (sel) p.crimsonSoft else p.cardElevated,
                                border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                                modifier = Modifier.weight(1f).clickable { toolTab = k }
                            ) {
                                Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                    Text(label, fontSize = 11.5.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, color = if (sel) p.crimsonPrimary else p.textPrimary)
                                }
                            }
                        }
                    }
                    when (toolTab) {
                        "popular" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    Triple("craft-anything", "craft-anything", "320+ reverse/rebuild tools") to { onInstallToolchain("craft-anything") },
                                    Triple("node24", "node@24 LTS", "Node 24 ARM64 + npm") to { onInstallLinuxPackage("popular", "node24") },
                                    Triple("gh-git", "Git & GitHub CLI", "Version control & gh CLI") to { onInstallLinuxPackage("popular", "gh-git") },
                                    Triple("ffmpeg", "FFmpeg", "Audio & video converter") to { onInstallLinuxPackage("popular", "ffmpeg") },
                                    Triple("motion-graphics", "Motion Graphics Kit", "FFmpeg + Node + Python video pipeline") to { onInstallLinuxPackage("popular", "motion-graphics") },
                                    Triple("imagemagick", "ImageMagick", "Resize, crop & convert images") to { onInstallLinuxPackage("popular", "imagemagick") }
                                ).forEach { (info, act) ->
                                    Surface(shape = RoundedCornerShape(14.dp), color = p.cardElevated, border = BorderStroke(1.dp, p.cardStroke)) {
                                        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(info.second, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = p.textPrimary)
                                                Text(info.third, fontSize = 11.5.sp, color = p.textMuted)
                                            }
                                            TextButton(onClick = { act(); showAddLinuxTool = false }) {
                                                Text("Install", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        "github" -> {
                            OutlinedTextField(
                                value = repoInput,
                                onValueChange = { repoInput = it },
                                label = { Text("GitHub repo (owner/repo or URL)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (repoInput.isNotBlank()) onInstallLinuxPackage("github", repoInput)
                                    showAddLinuxTool = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                            ) { Text("Clone into /opt/tools", color = Color.White) }
                        }
                        else -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("apt" to "Linux (apt)", "pip" to "Python (pip)", "npm" to "Node (npm)").forEach { (k, l) ->
                                    val sel = pkgKind == k
                                    Surface(
                                        shape = CircleShape,
                                        color = if (sel) p.crimsonSoft else p.cardElevated,
                                        border = BorderStroke(1.dp, if (sel) p.crimsonPrimary else p.cardStroke),
                                        modifier = Modifier.weight(1f).clickable { pkgKind = k }
                                    ) {
                                        Box(modifier = Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                            Text(l, fontSize = 10.5.sp, color = if (sel) p.crimsonPrimary else p.textPrimary)
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = pkgInput,
                                onValueChange = { pkgInput = it },
                                label = { Text("Package name(s)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (pkgInput.isNotBlank()) onInstallLinuxPackage(pkgKind, pkgInput)
                                    showAddLinuxTool = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = p.crimsonPrimary)
                            ) { Text("Install Package", color = Color.White) }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showAddLinuxTool = false }) { Text("Close") } }
        )
    }

    if (showQuickImportSsh) {
        var pasteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickImportSsh = false },
            containerColor = p.cardBg,
            title = { Text("Quick import SSH", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste ssh commands (ssh -p 2222 root@1.2.3.4) or user@host:port lines.",
                        fontSize = 12.sp,
                        color = p.textMuted
                    )
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pasteText.isNotBlank()) onQuickImportSsh(pasteText)
                    showQuickImportSsh = false
                }) { Text("Import", color = p.crimsonPrimary, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showQuickImportSsh = false }) { Text("Cancel") } }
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
            val isError = tc.statusMessage.startsWith("Failed:", ignoreCase = true)
            Text(
                tc.statusMessage,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = if (isError) p.crimsonPrimary else p.textMuted
            )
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
                ) { Text(com.kobrix.code.engine.core.KobrixI18n.trState("ssh_connect", "Connect SSH"), color = Color.White) }
            }
        }
    }
}
