package com.kobrix.code.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kobrix.code.ui.components.KobrixSplashScreen
import com.kobrix.code.ui.screens.ChatScreen
import com.kobrix.code.ui.screens.ChatsHomeScreen
import com.kobrix.code.ui.screens.FilesScreen
import com.kobrix.code.ui.screens.ProvidersScreen
import com.kobrix.code.ui.screens.SelectModelSheet
import com.kobrix.code.ui.screens.SettingsScreen
import com.kobrix.code.ui.screens.ShellScreen
import com.kobrix.code.ui.screens.WebPreviewOverlay
import com.kobrix.code.ui.theme.KobrixAuraBackground
import com.kobrix.code.ui.theme.LocalKobrixPalette

@Composable
fun KobrixMainScaffold(vm: KobrixViewModel) {
    val showSplash by vm.showSplash.collectAsState()
    val dest by vm.currentDestination.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val activeSession by vm.activeSession.collectAsState()
    val messages by vm.messages.collectAsState()
    val isBusy by vm.isBusy.collectAsState()
    val runningSessionIds by vm.runningSessionIds.collectAsState()
    val activeFocus by vm.activeFocus.collectAsState()
    val agentSteps by vm.agentSteps.collectAsState()
    val subagents by vm.subagents.collectAsState()
    val agentMode by vm.agentMode.collectAsState()
    val reasoningEffort by vm.reasoningEffort.collectAsState()
    val darkTheme by vm.darkTheme.collectAsState()
    val themeMode by vm.themeMode.collectAsState()
    val dynamicColor by vm.dynamicColor.collectAsState()
    val accentPreset by vm.accentPreset.collectAsState()
    val showMascot by vm.showMascot.collectAsState()
    val fontScale by vm.fontScale.collectAsState()
    val autoApproveSafe by vm.autoApproveSafe.collectAsState()
    val doneVoiceEnabled by vm.doneVoiceEnabled.collectAsState()
    val executionTarget by vm.executionTarget.collectAsState()
    val workspaceConfig by vm.workspaceConfig.collectAsState()
    val sshProfile by vm.sshProfile.collectAsState()
    val sshProfiles by vm.sshProfiles.collectAsState()
    val permissionRules by vm.permissionRules.collectAsState()
    val sshConnected by vm.sshConnected.collectAsState()
    val sshStatus by vm.sshStatus.collectAsState()
    val pendingApproval by vm.pendingApproval.collectAsState()
    val pendingQuestion by vm.pendingQuestion.collectAsState()
    val providers by vm.providers.collectAsState()
    val configuredProviders by vm.configuredProviders.collectAsState()
    val fetchStatusByProvider by vm.fetchStatusByProvider.collectAsState()
    val selectedProviderId by vm.selectedProviderId.collectAsState()
    val selectedModelId by vm.selectedModelId.collectAsState()
    val activeWorkspace by vm.activeWorkspace.collectAsState()
    val workspaces by vm.workspaces.collectAsState()
    val currentFolder by vm.currentFolder.collectAsState()
    val files by vm.files.collectAsState()
    val openedFilePath by vm.openedFilePath.collectAsState()
    val openedFileContent by vm.openedFileContent.collectAsState()
    val previewPath by vm.previewPath.collectAsState()
    val watchLiveOpen by vm.browserController.watchLiveOpen.collectAsState()
    val savedLogins by vm.savedBrowserLogins.collectAsState()
    val backups by vm.backups.collectAsState()
    val backupStatus by vm.backupStatus.collectAsState()
    val terminalLines by vm.terminalLines.collectAsState()
    val mcpServers by vm.mcpServers.collectAsState()
    val toolchains by vm.toolchains.collectAsState()
    val isOnline by vm.isOnline.collectAsState()
    val updateState by vm.updateState.collectAsState()
    val updateBannerDismissed by vm.updateBannerDismissed.collectAsState()

    var showModelSheet by remember { mutableStateOf(false) }

    val activeProvider = providers.firstOrNull { it.id == selectedProviderId }
    val activeModelName = activeProvider
        ?.models
        ?.firstOrNull { it.id == selectedModelId }
        ?.displayName ?: selectedModelId

    val canNavigateBack = dest != KobrixDestination.CHATS || previewPath != null || watchLiveOpen
    BackHandler(enabled = !showSplash && canNavigateBack) {
        vm.navigateBack()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = dest,
            transitionSpec = {
                (fadeIn(animationSpec = tween(140)) togetherWith fadeOut(animationSpec = tween(90)))
                    .using(SizeTransform(clip = false))
            },
            label = "nav"
        ) { screen ->
            when (screen) {
                KobrixDestination.CHATS -> {
                    ChatsHomeScreen(
                        sessions = sessions,
                        runningSessionIds = runningSessionIds,
                        workspaces = workspaces,
                        executionTarget = executionTarget,
                        activeEngineName = activeProvider?.name ?: selectedProviderId,
                        backups = backups,
                        backupStatus = backupStatus,
                        onOpenSession = { vm.openSession(it) },
                        onCreateSession = { folder, name, copyFrom ->
                            vm.createNewSession(folder, name, copyFrom)
                        },
                        onRenameSession = { id, title -> vm.renameSession(id, title) },
                        onDeleteSession = { vm.deleteSession(it) },
                        onShareSession = { vm.shareSessionTranscript(it) },
                        onExportSession = { sess, uri -> vm.exportSessionZip(sess, uri) },
                        onRefresh = { vm.refreshSessionsAndFiles() },
                        onOpenBrowser = { vm.openPreview("") },
                        onOpenSettings = { vm.navigateTo(KobrixDestination.SETTINGS) },
                        onOpenFilesDrawer = { vm.navigateTo(KobrixDestination.FILES) },
                        onCreateBackup = { vm.createBackupNow() },
                        onRestoreBackup = { vm.restoreBackup(it) }
                    )
                }

                KobrixDestination.CHAT -> {
                    ChatScreen(
                        session = activeSession,
                        messages = messages,
                        isBusy = isBusy,
                        activeFocus = activeFocus,
                        agentSteps = agentSteps,
                        subagents = subagents,
                        activeModelDisplayName = activeModelName,
                        activeModelId = selectedModelId,
                        workspaceRootPath = vm.activeWorkspaceDir().absolutePath,
                        agentMode = agentMode,
                        reasoningEffort = reasoningEffort,
                        showMascot = showMascot,
                        pendingApproval = pendingApproval,
                        pendingQuestion = pendingQuestion,
                        customCommands = workspaceConfig.commands,
                        onBackToChats = { vm.navigateTo(KobrixDestination.CHATS) },
                        onOpenFiles = { vm.navigateTo(KobrixDestination.FILES) },
                        onOpenShell = { vm.navigateTo(KobrixDestination.SHELL) },
                        onOpenBrowser = { vm.openPreview("") },
                        onOpenSettings = { vm.navigateTo(KobrixDestination.SETTINGS) },
                        onOpenModelSheet = { showModelSheet = true },
                        onCycleMode = { vm.cycleAgentMode() },
                        onSendPrompt = { vm.sendPrompt(it) },
                        onStop = { vm.stopAgent() },
                        onApprove = { vm.resolveApproval(it) },
                        onAlwaysAllow = {
                            vm.setAutoApproveSafe(true)
                            vm.addPermissionRule("*", "allow", "*")
                            vm.resolveApproval(true)
                        },
                        onAnswerQuestion = { vm.resolveQuestion(it) },
                        onRevertDiff = { execId, path -> vm.revertDiff(execId, path) },
                        onOpenPreview = { vm.openPreview(it) },
                        onAttachUri = { uri -> vm.importUriToWorkspace(uri) }
                    )
                }

                KobrixDestination.SETTINGS -> {
                    SettingsScreen(
                        activeWorkspace = activeWorkspace,
                        activeWorkspacePath = vm.activeWorkspaceDir().absolutePath,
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
                        connectorPresets = vm.connectorPresets(),
                        workspaceConfig = workspaceConfig,
                        sshProfile = sshProfile,
                        sshProfiles = sshProfiles,
                        sshConnected = sshConnected,
                        sshStatus = sshStatus,
                        onBack = { vm.navigateBack() },
                        onOpenProviders = { vm.navigateTo(KobrixDestination.PROVIDERS) },
                        onOpenBrowser = { vm.openPreview("") },
                        onOpenShell = { vm.navigateTo(KobrixDestination.SHELL) },
                        onToggleDarkTheme = { vm.setDarkTheme(it) },
                        onSelectThemeMode = { vm.setThemeMode(it) },
                        onToggleDynamicColor = { vm.setDynamicColor(it) },
                        onSelectAccentPreset = { vm.setAccentPreset(it) },
                        onToggleShowMascot = { vm.setShowMascot(it) },
                        onChangeFontScale = { vm.setFontScale(it) },
                        onToggleAutoApprove = { vm.setAutoApproveSafe(it) },
                        onToggleDoneVoice = { vm.setDoneVoiceEnabled(it) },
                        onTestVoice = { vm.testVoiceAlert() },
                        onAddPermissionRule = { t, a, pat -> vm.addPermissionRule(t, a, pat) },
                        onRemovePermissionRule = { vm.removePermissionRule(it) },
                        onSelectExecutionTarget = { vm.setExecutionTarget(it) },
                        onInstallToolchain = { vm.triggerToolchainInstall(it) },
                        onInstallLinuxPackage = { m, v -> vm.installLinuxToolOrPackage(m, v) },
                        onRecheckToolchains = { vm.recheckToolchains() },
                        onCreateStarterSkills = { vm.createStarterSkillsAndCommands() },
                        onSaveCustomSkill = { n, d, b -> vm.saveCustomSkill(n, d, b) },
                        onSaveCustomAgent = { n, d, b, ro -> vm.saveCustomAgent(n, d, b, ro) },
                        onShowOnboarding = { vm.reopenOnboarding() },
                        onImportSkillFromGitHub = { url, cb -> vm.importSkillFromGitHub(url, cb) },
                        onFetchSkillStore = { cb -> vm.fetchSkillStoreCatalog(cb) },
                        onSaveCustomCommand = { n, d, pr -> vm.saveCustomCommand(n, d, pr) },
                        onTogglePlugin = { pid, en -> vm.togglePlugin(pid, en) },
                        onToggleMcp = { vm.toggleMcpServer(it) },
                        onTestMcp = { vm.testMcpServer(it) },
                        onAddMcp = { n, u, d -> vm.addMcpServer(n, u, d) },
                        onAddMcpWithAuth = { n, u, d, a -> vm.addMcpServer(n, u, d, a) },
                        onAddConnectorPreset = { vm.addConnectorPreset(it) },
                        onConnectSsh = { vm.connectSsh(it) },
                        onSaveSshHost = { vm.saveSshHost(it) },
                        onQuickImportSsh = { vm.quickImportSshHosts(it) },
                        onTestSshHost = { vm.testSshHost(it) },
                        onDuplicateSshHost = { vm.duplicateSshHost(it) },
                        onDeleteSshHost = { vm.deleteSshHost(it) },
                        onDisconnectSsh = { vm.disconnectSsh() }
                    )
                }

                KobrixDestination.PROVIDERS -> {
                    ProvidersScreen(
                        configuredProviders = configuredProviders,
                        allCatalogProviders = providers,
                        fetchStatusByProvider = fetchStatusByProvider,
                        selectedProviderId = selectedProviderId,
                        getApiKey = { vm.getApiKey(it) },
                        getBaseUrl = { vm.getBaseUrl(it) },
                        onBack = { vm.navigateBack() },
                        onToggleProvider = { id, enabled -> vm.toggleConfiguredProvider(id, enabled) },
                        onSaveProviderCredentials = { id, name, url, kind, key, csv ->
                            vm.saveProviderCredentials(id, name, url, kind, key, csv)
                        },
                        onAddCustomProvider = { name, url, kind, key, csv ->
                            vm.addCustomProvider(name, url, kind, key, csv)
                        },
                        onFetchModels = { vm.fetchModelsForProvider(it) },
                        onMoveFallbackPriority = { id, delta -> vm.moveFallbackPriority(id, delta) },
                        onDeleteProvider = { vm.deleteConfiguredProvider(it) },
                        onActivateFromCatalog = { vm.activateCatalogProvider(it) },
                        onExportProviders = { vm.exportProvidersToUri(it) },
                        onShareProviders = { vm.shareProvidersBundle() },
                        onImportProviders = { vm.importProvidersFromUri(it) }
                    )
                }

                KobrixDestination.FILES -> {
                    val p = LocalKobrixPalette.current
                    KobrixAuraBackground {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { vm.navigateBack() }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = p.textPrimary)
                                }
                                Text(
                                    text = "Project files",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.crimsonPrimary
                                )
                            }
                            FilesScreen(
                                workspaceName = activeWorkspace,
                                workspaceRootPath = vm.activeWorkspaceDir().absolutePath,
                                currentFolder = currentFolder,
                                files = files,
                                openedFilePath = openedFilePath,
                                openedFileContent = openedFileContent,
                                onOpenNode = { vm.openNode(it) },
                                onCloseFile = { vm.closeOpenedFile() },
                                onSaveFile = { rel, text -> vm.saveOpenedFile(rel, text) },
                                onDeleteFile = { rel -> vm.deleteWorkspaceFile(rel) },
                                onNavigateUp = { vm.navigateUpFolder() },
                                onRefresh = { vm.refreshFiles() },
                                onCreateFile = { vm.createNewFile(it) },
                                onCreateFolder = { vm.createNewFolder(it) },
                                onOpenPreview = { vm.openPreview(it) }
                            )
                        }
                    }
                }

                KobrixDestination.SHELL -> {
                    val p = LocalKobrixPalette.current
                    KobrixAuraBackground {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { vm.navigateBack() }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = p.textPrimary)
                                }
                                Text(
                                    text = "Linux terminal",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = p.crimsonPrimary
                                )
                            }
                            ShellScreen(
                                lines = terminalLines,
                                onRunCommand = { vm.runShellCommand(it) }
                            )
                        }
                    }
                }
            }
        }

        // Fullscreen Interactive AI Browser / Watch Live Overlay
        val currentPreview = previewPath ?: if (watchLiveOpen) "" else null
        if (currentPreview != null) {
            WebPreviewOverlay(
                browserController = vm.browserController,
                entryTarget = currentPreview,
                savedLogins = savedLogins,
                onSaveLogin = { d, u, pw -> vm.saveBrowserLogin(d, u, pw) },
                onDeleteLogin = { vm.deleteBrowserLogin(it) },
                onClose = { vm.closePreview() }
            )
        }

        // Top Offline Status Banner (keeps header clear when online)
        if (!showSplash) {
            val p = LocalKobrixPalette.current
            val activeUrl = vm.getBaseUrl(selectedProviderId).ifBlank { activeProvider?.api.orEmpty() }
            val isLocalProvider = activeUrl.isNotBlank() && com.kobrix.code.core.network.NetworkMonitor.isLocalEndpoint(activeUrl)
            val showOfflineBanner = !isOnline && !isLocalProvider
            val showUpdateDialog = !updateBannerDismissed && (
                updateState is com.kobrix.code.core.update.UpdateUiState.Available ||
                    updateState is com.kobrix.code.core.update.UpdateUiState.Downloading ||
                    updateState is com.kobrix.code.core.update.UpdateUiState.ReadyToInstall
                )

            AnimatedVisibility(
                visible = showOfflineBanner,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = androidx.compose.ui.graphics.Color(0xFF92400E),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "No internet — cloud models need Wi-Fi or mobile data.",
                            color = androidx.compose.ui.graphics.Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Centered Square Update Dialog (never overlaps the top app bar)
            if (showUpdateDialog) {
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = {
                        if (updateState !is com.kobrix.code.core.update.UpdateUiState.Downloading) {
                            vm.dismissUpdateBanner()
                        }
                    }
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = p.cardBg,
                        border = BorderStroke(1.dp, p.cardStroke),
                        shadowElevation = 14.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            com.kobrix.code.ui.components.KobrixEmblem(size = 48.dp, withRing = true)
                            when (val st = updateState) {
                                is com.kobrix.code.core.update.UpdateUiState.Available -> {
                                    Text(
                                        "Update available",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = p.textPrimary
                                    )
                                    Surface(shape = CircleShape, color = p.crimsonSoft) {
                                        Text(
                                            "v${st.info.latestVersion}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = p.crimsonPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                        )
                                    }
                                    val cleanNotes = st.info.notes.lineSequence()
                                        .map { line ->
                                            line.trim()
                                                .replace(Regex("^#+\\s*"), "")
                                                .replace(Regex("^[-*]\\s*"), "• ")
                                                .replace("**", "")
                                                .replace("`", "")
                                        }
                                        .filter { it.isNotBlank() }
                                        .take(4)
                                        .joinToString("\n")
                                        .ifBlank { "A newer universal APK of Kobrix Code is ready to install." }
                                    Text(
                                        cleanNotes,
                                        fontSize = 12.5.sp,
                                        color = p.textSecondary,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = p.cardElevated,
                                            border = BorderStroke(1.dp, p.cardStroke),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { vm.dismissUpdateBanner() }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 11.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("Later", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = p.textSecondary)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = p.crimsonPrimary,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { vm.downloadAndInstallUpdate(st.info) }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 11.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text("Update now", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White)
                                            }
                                        }
                                    }
                                }
                                is com.kobrix.code.core.update.UpdateUiState.Downloading -> {
                                    Text(
                                        "Downloading v${st.info.latestVersion}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = p.textPrimary
                                    )
                                    if (st.totalMb > 0f) {
                                        LinearProgressIndicator(
                                            progress = { (st.progressPercent / 100f).coerceIn(0f, 1f) },
                                            color = p.crimsonPrimary,
                                            trackColor = p.cardElevated,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            "${st.progressPercent}%  •  ${String.format("%.1f", st.downloadedMb)} / ${String.format("%.1f", st.totalMb)} MB",
                                            fontSize = 12.sp,
                                            color = p.textMuted
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            color = p.crimsonPrimary,
                                            trackColor = p.cardElevated,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            "${String.format("%.2f", st.downloadedMb)} MB downloaded…",
                                            fontSize = 12.sp,
                                            color = p.textMuted
                                        )
                                    }
                                }
                                is com.kobrix.code.core.update.UpdateUiState.ReadyToInstall -> {
                                    Text(
                                        "v${st.info.latestVersion} ready",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp,
                                        color = p.textPrimary
                                    )
                                    Text(
                                        "Download complete. Tap Install to finish updating and restart Kobrix Code.",
                                        fontSize = 12.5.sp,
                                        color = p.textSecondary,
                                        lineHeight = 18.sp
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = p.emeraldBadge,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { vm.installDownloadedUpdate(st.apkFile) }
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("Install update", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = androidx.compose.ui.graphics.Color.White)
                                        }
                                    }
                                }
                                else -> Unit
                            }
                        }
                    }
                }
            }
        }

        // Animated Splash Screen on App Launch
        if (showSplash) {
            KobrixSplashScreen(onFinished = { vm.dismissSplash() })
        }
    }

    val showOnboarding by vm.showOnboarding.collectAsState()
    if (!showSplash && showOnboarding) {
        com.kobrix.code.ui.screens.OnboardingScreen(
            providers = providers,
            fetchStatusByProvider = fetchStatusByProvider,
            autoApproveSafe = autoApproveSafe,
            onToggleAutoApprove = { vm.setAutoApproveSafe(it) },
            onSaveProviderCredentials = { id, name, url, kind, key, csv ->
                vm.saveProviderCredentials(id, name, url, kind, key, csv)
            },
            onActivateProvider = { vm.activateCatalogProvider(it) },
            onFetchModels = { vm.fetchModelsForProvider(it) },
            onSelectModel = { pid, mid -> vm.selectProviderAndModel(pid, mid) },
            onOpenProvidersSettings = { vm.navigateTo(KobrixDestination.PROVIDERS) },
            onDone = { vm.dismissOnboarding() }
        )
    }

    val updaterCtx = androidx.compose.ui.platform.LocalContext.current
    val kobrixUpdateState by com.kobrix.code.engine.update.KobrixAppUpdater.state.collectAsState()
    val showUpdateDialog by com.kobrix.code.engine.update.KobrixAppUpdater.showDialog.collectAsState()
    androidx.compose.runtime.LaunchedEffect(showSplash, showOnboarding) {
        if (!showSplash && !showOnboarding) {
            com.kobrix.code.engine.update.KobrixAppUpdater.checkForUpdates(
                ctx = updaterCtx,
                manual = false,
                postNotification = false
            )
        }
    }
    if (!showSplash && !showOnboarding && showUpdateDialog) {
        com.kobrix.code.ui.components.KobrixUpdateDialog(
            state = kobrixUpdateState,
            onDismiss = { com.kobrix.code.engine.update.KobrixAppUpdater.dismissDialog() }
        )
    }

    if (showModelSheet) {
        SelectModelSheet(
            providers = providers,
            configuredProviders = configuredProviders,
            fetchStatusByProvider = fetchStatusByProvider,
            getApiKey = { vm.getApiKey(it) },
            selectedProviderId = selectedProviderId,
            selectedModelId = selectedModelId,
            reasoningEffort = reasoningEffort,
            agentMode = agentMode,
            onSelectModel = { pid, mid -> vm.selectProviderAndModel(pid, mid) },
            onActivateProviderModel = { spec, mid ->
                vm.activateCatalogProvider(spec)
                vm.selectProviderAndModel(spec.id, mid)
            },
            onFetchModels = { vm.fetchModelsForProvider(it) },
            onOpenProvidersSettings = { vm.navigateTo(KobrixDestination.PROVIDERS) },
            onSelectEffort = { vm.setReasoningEffort(it) },
            onSelectMode = { vm.setAgentMode(it) },
            onDismiss = { showModelSheet = false }
        )
    }
}
