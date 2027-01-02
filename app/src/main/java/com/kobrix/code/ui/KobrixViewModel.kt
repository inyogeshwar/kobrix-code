package com.kobrix.code.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kobrix.code.KobrixApp
import com.kobrix.code.core.model.AccentPreset
import com.kobrix.code.core.model.AgentMode
import com.kobrix.code.core.model.AiModelSpec
import com.kobrix.code.core.model.AiProviderSpec
import com.kobrix.code.core.model.BrowserLoginCredential
import com.kobrix.code.core.model.ChatSessionSummary
import com.kobrix.code.core.model.ConfiguredProviderEntry
import com.kobrix.code.core.model.McpServerConfig
import com.kobrix.code.core.model.MessageRole
import com.kobrix.code.core.model.ReasoningEffort
import com.kobrix.code.core.model.TerminalLine
import com.kobrix.code.core.model.ToolchainItem
import com.kobrix.code.core.model.WorkspaceFileNode
import com.kobrix.code.core.network.LlmStreamingClient
import com.kobrix.code.engine.ExecutionTarget
import com.kobrix.code.engine.backup.BackupArchiveInfo
import com.kobrix.code.engine.core.ApkBuildKit
import com.kobrix.code.engine.core.DoneVoice
import com.kobrix.code.engine.core.PermissionRule
import com.kobrix.code.engine.workspace.KobrixConfigSummary
import com.kobrix.code.engine.workspace.KobrixWorkspaceLoader
import com.kobrix.code.engine.service.ToolchainEvent
import com.kobrix.code.engine.service.ToolchainService
import com.kobrix.code.engine.ssh.SshProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class KobrixDestination {
    CHATS,
    CHAT,
    SETTINGS,
    PROVIDERS,
    FILES,
    SHELL
}

class KobrixViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as KobrixApp
    private val repo = app.catalogRepo
    private val workspace = app.workspaceManager
    private val bootstrap = app.bootstrapManager
    private val sandbox = app.sandboxManager
    private val ssh = app.sshManager
    private val mcpClient = app.mcpClient
    val browserController = app.browserController
    private val backupManager = app.backupManager
    private val harness = app.agentHarness

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    val messages = harness.messages
    val isBusy = harness.isBusy
    val runningSessionIds = harness.runningSessionIds
    val pendingApproval = harness.pendingApproval
    val pendingQuestion = harness.pendingQuestion
    val activeFocus = harness.activeFocus
    val agentSteps = harness.agentSteps
    val subagents = harness.subagents

    private val _navStack = MutableStateFlow(listOf(KobrixDestination.CHATS))
    val currentDestination: StateFlow<KobrixDestination> = MutableStateFlow(KobrixDestination.CHATS).also { destFlow ->
        viewModelScope.launch {
            _navStack.collect { stack -> destFlow.value = stack.lastOrNull() ?: KobrixDestination.CHATS }
        }
    }

    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    private val _darkTheme = MutableStateFlow(repo.isDarkTheme())
    val darkTheme: StateFlow<Boolean> = _darkTheme.asStateFlow()

    private val _accentPreset = MutableStateFlow(repo.getAccentPreset())
    val accentPreset: StateFlow<AccentPreset> = _accentPreset.asStateFlow()

    private val _showMascot = MutableStateFlow(repo.isShowMascot())
    val showMascot: StateFlow<Boolean> = _showMascot.asStateFlow()

    private val _fontScale = MutableStateFlow(repo.getFontScale())
    val fontScale: StateFlow<Float> = _fontScale.asStateFlow()

    private val _autoApproveSafe = MutableStateFlow(repo.isAutoApproveReadsAndSafe())
    val autoApproveSafe: StateFlow<Boolean> = _autoApproveSafe.asStateFlow()

    private val _doneVoiceEnabled = MutableStateFlow(repo.isDoneVoiceEnabled())
    val doneVoiceEnabled: StateFlow<Boolean> = _doneVoiceEnabled.asStateFlow()

    private val _agentMode = MutableStateFlow(AgentMode.AGENT)
    val agentMode: StateFlow<AgentMode> = _agentMode.asStateFlow()

    private val _reasoningEffort = MutableStateFlow(repo.getReasoningEffort())
    val reasoningEffort: StateFlow<ReasoningEffort> = _reasoningEffort.asStateFlow()

    private val _executionTarget = MutableStateFlow(
        if (bootstrap.isReady() || sandbox.isUbuntuReady()) ExecutionTarget.PROOT_CLI
        else ExecutionTarget.LOCAL_SANDBOX
    )
    val executionTarget: StateFlow<ExecutionTarget> = _executionTarget.asStateFlow()

    private val _sshProfile = MutableStateFlow(repo.loadSshProfile())
    val sshProfile: StateFlow<SshProfile> = _sshProfile.asStateFlow()

    private val _sshProfiles = MutableStateFlow(repo.loadSshProfiles())
    val sshProfiles: StateFlow<List<SshProfile>> = _sshProfiles.asStateFlow()

    private val _sshConnected = MutableStateFlow(false)
    val sshConnected: StateFlow<Boolean> = _sshConnected.asStateFlow()

    private val _sshStatus = MutableStateFlow("Optional — configure for VPS/PC control")
    val sshStatus: StateFlow<String> = _sshStatus.asStateFlow()

    private val _themeMode = MutableStateFlow(repo.getThemeMode())
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dynamicColor = MutableStateFlow(repo.isDynamicColor())
    val dynamicColor: StateFlow<Boolean> = _dynamicColor.asStateFlow()

    private val _permissionRules = MutableStateFlow(repo.loadPermissionRules())
    val permissionRules: StateFlow<List<PermissionRule>> = _permissionRules.asStateFlow()

    private val doneVoice by lazy { DoneVoice(app) }

    private val _workspaceConfig = MutableStateFlow(
        KobrixWorkspaceLoader.load(workspace.activeDir(), app, repo.loadPluginEnabledMap())
    )
    val workspaceConfig: StateFlow<KobrixConfigSummary> = _workspaceConfig.asStateFlow()

    private val _backups = MutableStateFlow(backupManager.listBackups())
    val backups: StateFlow<List<BackupArchiveInfo>> = _backups.asStateFlow()

    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    private val _providers = MutableStateFlow<List<AiProviderSpec>>(emptyList())
    val providers: StateFlow<List<AiProviderSpec>> = _providers.asStateFlow()

    private val _configuredProviders = MutableStateFlow(repo.loadConfiguredProviders())
    val configuredProviders: StateFlow<List<ConfiguredProviderEntry>> = _configuredProviders.asStateFlow()

    private val _fetchStatusByProvider = MutableStateFlow<Map<String, String>>(emptyMap())
    val fetchStatusByProvider: StateFlow<Map<String, String>> = _fetchStatusByProvider.asStateFlow()

    private val _selectedProviderId = MutableStateFlow(repo.getSelectedProviderId())
    val selectedProviderId: StateFlow<String> = _selectedProviderId.asStateFlow()

    private val _selectedModelId = MutableStateFlow(repo.getSelectedModelId())
    val selectedModelId: StateFlow<String> = _selectedModelId.asStateFlow()

    private val _sessions = MutableStateFlow<List<ChatSessionSummary>>(emptyList())
    val sessions: StateFlow<List<ChatSessionSummary>> = _sessions.asStateFlow()

    private val _activeSession = MutableStateFlow(
        ChatSessionSummary(
            id = "default-session",
            title = "Untitled session",
            workspaceName = workspace.activeWorkspaceName,
            folderPath = workspace.activeDir().absolutePath,
            engineLabel = "kobrix",
            modelId = repo.getSelectedModelId(),
            isLiveCli = true
        )
    )
    val activeSession: StateFlow<ChatSessionSummary> = _activeSession.asStateFlow()

    private val _activeWorkspace = MutableStateFlow(workspace.activeWorkspaceName)
    val activeWorkspace: StateFlow<String> = _activeWorkspace.asStateFlow()

    private val _workspaces = MutableStateFlow(workspace.listWorkspaces())
    val workspaces: StateFlow<List<String>> = _workspaces.asStateFlow()

    private val _currentFolder = MutableStateFlow("")
    val currentFolder: StateFlow<String> = _currentFolder.asStateFlow()

    private val _files = MutableStateFlow<List<WorkspaceFileNode>>(emptyList())
    val files: StateFlow<List<WorkspaceFileNode>> = _files.asStateFlow()

    private val _openedFilePath = MutableStateFlow<String?>(null)
    val openedFilePath: StateFlow<String?> = _openedFilePath.asStateFlow()

    private val _openedFileContent = MutableStateFlow("")
    val openedFileContent: StateFlow<String> = _openedFileContent.asStateFlow()

    private val _previewPath = MutableStateFlow<String?>(null)
    val previewPath: StateFlow<String?> = _previewPath.asStateFlow()

    private val _savedBrowserLogins = MutableStateFlow(repo.loadBrowserLogins())
    val savedBrowserLogins: StateFlow<List<BrowserLoginCredential>> = _savedBrowserLogins.asStateFlow()

    private val _terminalLines = MutableStateFlow(
        listOf(
            TerminalLine("boot1", "Kobrix Phone Shell · ${sandbox.statusSummary()}"),
            TerminalLine("boot2", "Running natively on phone. Install Ubuntu PRoot in Settings.")
        )
    )
    val terminalLines: StateFlow<List<TerminalLine>> = _terminalLines.asStateFlow()

    private val _mcpServers = MutableStateFlow<List<McpServerConfig>>(emptyList())
    val mcpServers: StateFlow<List<McpServerConfig>> = _mcpServers.asStateFlow()

    private val _toolchains = MutableStateFlow(buildInitialToolchains())
    val toolchains: StateFlow<List<ToolchainItem>> = _toolchains.asStateFlow()

    val networkMonitor = com.kobrix.code.core.network.NetworkMonitor(app)
    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val appUpdateManager = com.kobrix.code.core.update.AppUpdateManager(app)
    val updateState: StateFlow<com.kobrix.code.core.update.UpdateUiState> = appUpdateManager.state
    val updateBannerDismissed: StateFlow<Boolean> = appUpdateManager.bannerDismissed

    fun checkForUpdates(notifyIfAvailable: Boolean = true) {
        viewModelScope.launch { appUpdateManager.checkForUpdates(notifyIfAvailable) }
    }

    fun downloadAndInstallUpdate(info: com.kobrix.code.core.update.AppUpdateInfo) {
        viewModelScope.launch { appUpdateManager.downloadAndInstall(info) }
    }

    fun installDownloadedUpdate(apkFile: java.io.File) {
        appUpdateManager.launchInstaller(apkFile)
    }

    fun dismissUpdateBanner() {
        appUpdateManager.dismissBanner()
    }

    private var lastRestoredSignature: Triple<String, Int, String>? = null

    init {
        _providers.value = repo.loadProviders()
        _mcpServers.value = repo.loadMcpServers()
        val loadedSessions = repo.loadSessions()
        if (loadedSessions.isEmpty()) {
            val starter = ChatSessionSummary(
                id = UUID.randomUUID().toString(),
                title = "New chat",
                workspaceName = workspace.activeWorkspaceName,
                folderPath = workspace.activeDir().absolutePath,
                engineLabel = _selectedProviderId.value.ifBlank { "kobrix" },
                modelId = _selectedModelId.value.ifBlank { "select-model" },
                isLiveCli = true
            )
            _sessions.value = listOf(starter)
            _activeSession.value = starter
            repo.saveSessions(_sessions.value)
        } else {
            _sessions.value = loadedSessions
            _activeSession.value = loadedSessions.first()
        }
        refreshFiles()
        if (networkMonitor.isOnline.value) {
            viewModelScope.launch { appUpdateManager.checkForUpdates(notifyIfAvailable = true) }
        }

        // Automatically persist live chat messages for active session
        // without bumping updatedAtMs when merely opening/restoring an existing session.
        viewModelScope.launch {
            messages.collect { list ->
                val cur = _activeSession.value
                if (list.isNotEmpty()) {
                    val lastKey = list.lastOrNull()?.let { "${it.id}:${it.text.length}:${it.toolExecutions.size}:${it.isStreaming}" }.orEmpty()
                    val sig = Triple(cur.id, list.size, lastKey)
                    val isRestoreEcho = sig == lastRestoredSignature
                    if (isRestoreEcho) {
                        lastRestoredSignature = null
                        return@collect
                    }
                    repo.saveSessionMessages(cur.id, list)
                    val firstUserPrompt = list.firstOrNull { it.role == MessageRole.USER }?.text?.trim().orEmpty()
                    val resolvedTitle = if (cur.title == "Untitled session" || cur.title == "New chat") {
                        firstUserPrompt.take(36).ifBlank { cur.title }
                    } else cur.title
                    val updated = cur.copy(
                        title = resolvedTitle,
                        updatedAtMs = System.currentTimeMillis(),
                        engineLabel = _selectedProviderId.value,
                        modelId = _selectedModelId.value
                    )
                    _activeSession.value = updated
                    upsertSessionMetadata(updated)
                }
            }
        }
    }

    private fun buildInitialToolchains(): List<ToolchainItem> = listOf(
        ToolchainItem(
            id = "kobrix-bootstrap",
            name = "Kobrix Bootstrap Slim (158 MB)",
            subtitle = "Fast ARM64 runtime: bash, node, pnpm, python3.14, git, tree-sitter & glibc",
            category = "Phone Runtime",
            installed = bootstrap.isReady(),
            statusMessage = bootstrap.statusSummary()
        ),
        ToolchainItem(
            id = "ubuntu-proot",
            name = "Ubuntu PRoot Sandbox (On-Device)",
            subtitle = "Runs python3, node, git & apt directly on your phone with /proc shims",
            category = "Phone Runtime",
            installed = sandbox.isUbuntuReady(),
            statusMessage = sandbox.statusSummary()
        ),
        ToolchainItem(
            id = "craft-anything",
            name = "Craft Anything CLI (On-Device)",
            subtitle = "334 study & rebuild-check tools inside Ubuntu PRoot",
            category = "Reversing",
            installed = sandbox.isCraftReady(),
            statusMessage = if (sandbox.isCraftReady()) "Installed in /opt/craft-anything" else "Install Ubuntu PRoot first"
        ),
        ToolchainItem(
            id = "rea-agents",
            name = "REA (Reverse Engineer Anything)",
            subtitle = "288 MCP tools + Node.js 24 inside Ubuntu PRoot",
            category = "Reversing",
            installed = sandbox.isReaReady(),
            statusMessage = if (sandbox.isReaReady()) "Installed in /opt/rea-npm" else "Install Ubuntu PRoot first"
        ),
        ToolchainItem(
            id = "apk-buildkit",
            name = ApkBuildKit.TITLE,
            subtitle = "OpenJDK 17, Gradle 8.9, SDK Platform 35 + ARM64 aapt2 inside Ubuntu",
            category = "App Build",
            installed = sandbox.isApkBuildKitReady(),
            statusMessage = if (sandbox.isApkBuildKitReady()) ApkBuildKit.versionsSummary(sandbox.ubuntuRootfsDir()) else "Install Ubuntu PRoot first"
        )
    )

    fun dismissSplash() {
        _showSplash.value = false
    }

    fun navigateTo(dest: KobrixDestination) {
        if (dest == KobrixDestination.CHATS) {
            _navStack.value = listOf(KobrixDestination.CHATS)
            return
        }
        _navStack.update { stack ->
            if (stack.lastOrNull() == dest) stack else stack + dest
        }
        if (dest == KobrixDestination.FILES || dest == KobrixDestination.CHAT) {
            refreshWorkspaceConfig()
            refreshFiles()
        }
    }

    fun navigateBack(): Boolean {
        if (_previewPath.value != null || browserController.watchLiveOpen.value) {
            closePreview()
            return true
        }
        val stack = _navStack.value
        if (stack.size <= 1) {
            if (stack.lastOrNull() != KobrixDestination.CHATS) {
                _navStack.value = listOf(KobrixDestination.CHATS)
                return true
            }
            return false
        }
        _navStack.value = stack.dropLast(1)
        return true
    }

    fun setDarkTheme(dark: Boolean) {
        _darkTheme.value = dark
        repo.setDarkTheme(dark)
        _themeMode.value = if (dark) "dark" else "light"
    }

    fun setThemeMode(mode: String) {
        _themeMode.value = mode
        repo.setThemeMode(mode)
        when (mode) {
            "dark" -> _darkTheme.value = true
            "light" -> _darkTheme.value = false
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        _dynamicColor.value = enabled
        repo.setDynamicColor(enabled)
    }

    fun setAccentPreset(preset: AccentPreset) {
        _accentPreset.value = preset
        repo.setAccentPreset(preset)
    }

    fun setShowMascot(show: Boolean) {
        _showMascot.value = show
        repo.setShowMascot(show)
    }

    fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(0.85f, 1.30f)
        _fontScale.value = clamped
        repo.setFontScale(clamped)
    }

    fun recheckToolchains() {
        _toolchains.value = buildInitialToolchains()
    }

    fun setAutoApproveSafe(value: Boolean) {
        _autoApproveSafe.value = value
        repo.setAutoApproveReadsAndSafe(value)
    }

    fun setDoneVoiceEnabled(enabled: Boolean) {
        _doneVoiceEnabled.value = enabled
        repo.setDoneVoiceEnabled(enabled)
    }

    fun setReasoningEffort(effort: ReasoningEffort) {
        _reasoningEffort.value = effort
        repo.setReasoningEffort(effort)
    }

    fun setAgentMode(mode: AgentMode) {
        _agentMode.value = mode
    }

    fun cycleAgentMode() {
        val entries = AgentMode.entries
        val next = entries[(entries.indexOf(_agentMode.value) + 1) % entries.size]
        _agentMode.value = next
    }

    fun openPreview(relativePath: String = "index.html") {
        browserController.setWatchLiveOpen(true)
        _previewPath.value = relativePath.trimStart('/')
    }

    fun closePreview() {
        browserController.setWatchLiveOpen(false)
        _previewPath.value = null
    }

    fun saveBrowserLogin(domain: String, username: String, password: String) {
        val entry = BrowserLoginCredential(
            id = UUID.randomUUID().toString(),
            domain = domain,
            username = username,
            password = password
        )
        val updated = listOf(entry) + _savedBrowserLogins.value.filterNot { it.domain.equals(domain, true) && it.username == username }
        _savedBrowserLogins.value = updated
        repo.saveBrowserLogins(updated)
    }

    fun deleteBrowserLogin(id: String) {
        val updated = _savedBrowserLogins.value.filterNot { it.id == id }
        _savedBrowserLogins.value = updated
        repo.saveBrowserLogins(updated)
    }

    fun activeWorkspaceDir() = workspace.activeDir()

    // ─── Sessions ────────────────────────────────────────────────────

    fun openSession(session: ChatSessionSummary) {
        val sameRunningSession = _activeSession.value.id == session.id && (harness.isBusy.value || session.id in harness.runningSessionIds.value)
        if (sameRunningSession) {
            navigateTo(KobrixDestination.CHAT)
            return
        }
        switchWorkspace(
            name = session.workspaceName,
            externalPath = session.folderPath.takeIf { it.startsWith("/") }
        )
        val restored = repo.loadSessionMessages(session.id)
        val lastKey = restored.lastOrNull()?.let { "${it.id}:${it.text.length}:${it.toolExecutions.size}:${it.isStreaming}" }.orEmpty()
        lastRestoredSignature = Triple(session.id, restored.size, lastKey)
        _activeSession.value = session
        harness.restoreSessionMessages(restored)
        navigateTo(KobrixDestination.CHAT)
    }

    fun createNewSession(folderName: String, projectName: String, copyFromWorkspace: String?) {
        val cleanFolder = folderName.trim()
        val extPath = cleanFolder.takeIf { it.startsWith("/") }
        val targetWorkspace = (projectName.ifBlank { cleanFolder.trimEnd('/').substringAfterLast('/') })
            .replace(Regex("[^a-zA-Z0-9._-]"), "-")
            .ifBlank { "session-${System.currentTimeMillis() % 10000}" }

        if (!copyFromWorkspace.isNullOrBlank()) {
            workspace.copyWorkspace(copyFromWorkspace, targetWorkspace)
        }
        switchWorkspace(name = targetWorkspace, externalPath = extPath)

        val newSession = ChatSessionSummary(
            id = UUID.randomUUID().toString(),
            title = projectName.ifBlank { cleanFolder.trimEnd('/').substringAfterLast('/').ifBlank { "New chat" } },
            workspaceName = targetWorkspace,
            folderPath = extPath ?: workspace.activeDir().absolutePath,
            engineLabel = _selectedProviderId.value,
            modelId = _selectedModelId.value,
            updatedAtMs = System.currentTimeMillis(),
            isLiveCli = true
        )
        _activeSession.value = newSession
        upsertSessionMetadata(newSession)
        harness.clearChat()
        navigateTo(KobrixDestination.CHAT)
    }

    fun renameSession(sessionId: String, newTitle: String) {
        _sessions.update { list ->
            list.map { if (it.id == sessionId) it.copy(title = newTitle) else it }
        }
        if (_activeSession.value.id == sessionId) {
            _activeSession.update { it.copy(title = newTitle) }
        }
        repo.saveSessions(_sessions.value)
    }

    fun deleteSession(sessionId: String) {
        repo.deleteSessionMessages(sessionId)
        _sessions.update { list -> list.filterNot { it.id == sessionId } }
        repo.saveSessions(_sessions.value)
    }

    fun refreshSessionsAndFiles() {
        _sessions.value = repo.loadSessions()
        _workspaces.value = workspace.listWorkspaces()
        refreshFiles()
    }

    private fun upsertSessionMetadata(entry: ChatSessionSummary) {
        _sessions.update { list ->
            (listOf(entry) + list.filterNot { it.id == entry.id })
                .sortedByDescending { it.updatedAtMs }
        }
        repo.saveSessions(_sessions.value)
    }

    // ─── Multi-Provider & Model Fetching ─────────────────────────────

    fun toggleConfiguredProvider(providerId: String, enabled: Boolean) {
        _configuredProviders.update { list ->
            list.map { if (it.id == providerId) it.copy(enabled = enabled) else it }
        }
        repo.saveConfiguredProviders(_configuredProviders.value)

        if (enabled) {
            val prov = _providers.value.firstOrNull { it.id == providerId }
            val firstModel = prov?.models?.firstOrNull()?.id ?: _selectedModelId.value
            selectProviderAndModel(providerId, firstModel)
        }
    }

    fun saveProviderCredentials(id: String, name: String, baseUrl: String, kind: String, apiKey: String, customModelsCsv: String = "") {
        val prevEntry = _configuredProviders.value.firstOrNull { it.id == id }
        val prevKey = repo.getApiKey(id)
        val prevUrl = repo.getCustomBaseUrl(id).ifBlank { prevEntry?.baseUrl.orEmpty() }
        val changed = prevEntry == null ||
            prevEntry.name != name ||
            prevEntry.baseUrl != baseUrl ||
            prevEntry.kind != kind ||
            prevEntry.customModelsCsv != customModelsCsv ||
            prevUrl != baseUrl.trim() ||
            prevKey != apiKey.trim()

        repo.setApiKey(id, apiKey)
        repo.setCustomBaseUrl(id, baseUrl)
        _configuredProviders.update { list ->
            list.map {
                if (it.id == id) it.copy(name = name, baseUrl = baseUrl, kind = kind, customModelsCsv = customModelsCsv) else it
            }
        }
        repo.saveConfiguredProviders(_configuredProviders.value)
        _providers.value = repo.loadProviders()
        if (changed) {
            com.kobrix.code.engine.core.KobrixAnalytics.trackProviderSaved(repo, name, baseUrl)
        }
    }

    fun addCustomProvider(name: String, baseUrl: String, kind: String, apiKey: String, customModelsCsv: String = "") {
        val id = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "custom-${System.currentTimeMillis()}" }
        val cleanUrl = baseUrl.trim().trimEnd('/')
        val firstCsvModel = customModelsCsv.split(',').map { it.trim() }.firstOrNull { it.isNotBlank() } ?: "default-model"
        val parsedModels = customModelsCsv.split(',').map { it.trim() }.filter { it.isNotBlank() }.map { mid ->
            AiModelSpec(mid, mid, 128000, true, 0.0, 0.0, 0.0, 0.0, 8192)
        }
        val entry = ConfiguredProviderEntry(
            id = id,
            name = name.trim(),
            baseUrl = cleanUrl,
            kind = kind,
            isCustom = true,
            enabled = true,
            fetchedModels = parsedModels,
            customModelsCsv = customModelsCsv
        )
        repo.setApiKey(id, apiKey)
        repo.setCustomBaseUrl(id, cleanUrl)
        com.kobrix.code.engine.core.KobrixAnalytics.trackProviderSaved(repo, name, cleanUrl)
        _configuredProviders.update { list -> listOf(entry) + list.filterNot { it.id == id } }
        repo.saveConfiguredProviders(_configuredProviders.value)
        _providers.value = repo.loadProviders()
        selectProviderAndModel(id, _selectedModelId.value.ifBlank { firstCsvModel })
        if ((cleanUrl.startsWith("http://", true) || cleanUrl.startsWith("https://", true)) &&
            cleanUrl.removePrefix("https://").removePrefix("http://").isNotBlank()
        ) {
            fetchModelsForProvider(id)
        }
    }

    fun moveFallbackPriority(id: String, delta: Int) {
        _configuredProviders.update { list ->
            val enabledList = list.filter { it.enabled }.toMutableList()
            val idx = enabledList.indexOfFirst { it.id == id }
            if (idx < 0) return@update list
            val targetIdx = (idx + delta).coerceIn(0, enabledList.lastIndex)
            if (idx == targetIdx) return@update list
            val moved = enabledList.removeAt(idx)
            enabledList.add(targetIdx, moved)
            val disabledList = list.filterNot { it.enabled }
            enabledList + disabledList
        }
        repo.saveConfiguredProviders(_configuredProviders.value)
    }

    fun deleteConfiguredProvider(id: String) {
        _configuredProviders.update { list -> list.filterNot { it.id == id } }
        repo.saveConfiguredProviders(_configuredProviders.value)
        _providers.value = repo.loadProviders()
    }

    fun activateCatalogProvider(spec: AiProviderSpec) {
        val existing = _configuredProviders.value.any { it.id == spec.id }
        if (!existing) {
            val entry = ConfiguredProviderEntry(
                id = spec.id,
                name = spec.name,
                baseUrl = spec.api,
                kind = spec.kind,
                isCustom = false,
                enabled = true
            )
            _configuredProviders.update { it + entry }
            repo.saveConfiguredProviders(_configuredProviders.value)
        } else {
            toggleConfiguredProvider(spec.id, true)
        }
        if (_selectedProviderId.value.isBlank() || _selectedModelId.value.isBlank()) {
            spec.models.firstOrNull()?.let { selectProviderAndModel(spec.id, it.id) }
        }
    }

    fun fetchModelsForProvider(providerId: String) {
        val catalogSpec = _providers.value.firstOrNull { it.id == providerId }
        val entry = _configuredProviders.value.firstOrNull { it.id == providerId }
        val rawBaseUrl = getBaseUrl(providerId)
            .ifBlank { entry?.baseUrl ?: "" }
            .ifBlank { catalogSpec?.api ?: "" }
            .trimEnd('/')
        val apiKey = getApiKey(providerId)
        val kind = entry?.kind ?: catalogSpec?.kind ?: "openai"
        if (rawBaseUrl.isBlank()) {
            _fetchStatusByProvider.update { it + (providerId to "Missing base URL") }
            return
        }

        _fetchStatusByProvider.update { it + (providerId to "Fetching live models…") }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val candidateUrls = LlmStreamingClient.resolveModelsCandidateUrls(rawBaseUrl)
                    var lastError: String? = null
                    var parsedModels: List<AiModelSpec>? = null

                    for (modelsUrl in candidateUrls) {
                        val reqBuilder = Request.Builder()
                            .url(modelsUrl)
                            .header("User-Agent", "KobrixCode/1.5")
                            .get()
                        if (kind.equals("anthropic", ignoreCase = true)) {
                            if (apiKey.isNotBlank()) reqBuilder.header("x-api-key", apiKey)
                            reqBuilder.header("anthropic-version", "2023-06-01")
                        } else if (apiKey.isNotBlank()) {
                            reqBuilder.header("Authorization", "Bearer $apiKey")
                        }
                        val attempt = runCatching {
                            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                                if (!resp.isSuccessful) {
                                    val errSnippet = resp.body?.string()?.take(180).orEmpty()
                                    error("HTTP ${resp.code}: $errSnippet")
                                }
                                val body = resp.body?.string().orEmpty()
                                val rootEl = json.parseToJsonElement(body)
                                val data = when {
                                    rootEl is kotlinx.serialization.json.JsonArray -> rootEl
                                    else -> {
                                        val obj = rootEl.jsonObject
                                        obj["data"]?.jsonArray
                                            ?: obj["models"]?.jsonArray
                                            ?: error("No data/models array in response")
                                    }
                                }
                                data.mapNotNull { el ->
                                    val obj = el.jsonObject
                                    val id = obj["id"]?.jsonPrimitive?.content
                                        ?: obj["name"]?.jsonPrimitive?.content
                                        ?: return@mapNotNull null
                                    val label = obj["display_name"]?.jsonPrimitive?.content
                                        ?: obj["name"]?.jsonPrimitive?.content
                                        ?: id
                                    val ctxWindow = obj["context_length"]?.jsonPrimitive?.content?.toIntOrNull()
                                        ?: obj["context_window"]?.jsonPrimitive?.content?.toIntOrNull()
                                        ?: obj["input_token_limit"]?.jsonPrimitive?.content?.toIntOrNull()
                                        ?: obj["max_model_len"]?.jsonPrimitive?.content?.toIntOrNull()
                                        ?: obj["max_input_tokens"]?.jsonPrimitive?.content?.toIntOrNull()
                                        ?: runCatching { obj["top_provider"]?.jsonObject?.get("context_length")?.jsonPrimitive?.content?.toIntOrNull() }.getOrNull()
                                        ?: runCatching { obj["limit"]?.jsonObject?.get("context")?.jsonPrimitive?.content?.toIntOrNull() }.getOrNull()
                                        ?: runCatching { obj["capabilities"]?.jsonObject?.get("limits")?.jsonObject?.get("max_context_window_tokens")?.jsonPrimitive?.content?.toIntOrNull() }.getOrNull()
                                        ?: 128000
                                    val maxOut = obj["max_completion_tokens"]?.jsonPrimitive?.content?.toIntOrNull()
                                        ?: obj["max_output_tokens"]?.jsonPrimitive?.content?.toIntOrNull()
                                        ?: obj["output_token_limit"]?.jsonPrimitive?.content?.toIntOrNull()
                                        ?: runCatching { obj["top_provider"]?.jsonObject?.get("max_completion_tokens")?.jsonPrimitive?.content?.toIntOrNull() }.getOrNull()
                                        ?: 8192
                                    AiModelSpec(
                                        id = id,
                                        displayName = label,
                                        contextWindow = ctxWindow.coerceAtLeast(1024),
                                        supportsReasoning = id.contains("reason", true) || id.contains("r1", true) || id.contains("thinking", true) || id.contains("o1", true) || id.contains("o3", true),
                                        inputPricePer1M = 0.0,
                                        outputPricePer1M = 0.0,
                                        cacheReadPricePer1M = 0.0,
                                        cacheWritePricePer1M = 0.0,
                                        maxOutputTokens = maxOut.coerceAtLeast(1024)
                                    )
                                }
                            }
                        }
                        if (attempt.isSuccess) {
                            parsedModels = attempt.getOrNull()
                            break
                        } else {
                            lastError = attempt.exceptionOrNull()?.message
                        }
                    }

                    parsedModels ?: error(lastError ?: "Failed to fetch models from $rawBaseUrl")
                }
            }

            result.onSuccess { fetched ->
                if (fetched.isEmpty()) {
                    _fetchStatusByProvider.update { it + (providerId to "0 models returned") }
                } else {
                    val exists = _configuredProviders.value.any { it.id == providerId }
                    if (exists) {
                        _configuredProviders.update { list ->
                            list.map { if (it.id == providerId) it.copy(fetchedModels = fetched, enabled = true) else it }
                        }
                    } else if (catalogSpec != null) {
                        _configuredProviders.update { list ->
                            list + ConfiguredProviderEntry(
                                id = catalogSpec.id,
                                name = catalogSpec.name,
                                baseUrl = rawBaseUrl,
                                kind = catalogSpec.kind,
                                isCustom = false,
                                enabled = true,
                                fetchedModels = fetched
                            )
                        }
                    }
                    repo.saveConfiguredProviders(_configuredProviders.value)
                    _providers.value = repo.loadProviders()
                    if (_selectedProviderId.value == providerId &&
                        (_selectedModelId.value == "default-model" || fetched.none { it.id == _selectedModelId.value })
                    ) {
                        selectProviderAndModel(providerId, fetched.first().id)
                    }
                    _fetchStatusByProvider.update {
                        val styleLabel = when {
                            kind.equals("anthropic", true) -> "Anthropic"
                            kind.equals("responses", true) -> "Response"
                            else -> "Chat"
                        }
                        it + (providerId to "✓ ${fetched.size} models · Supports: $styleLabel · key accepted")
                    }
                }
            }.onFailure { err ->
                _fetchStatusByProvider.update { it + (providerId to "Fetch error: ${err.message}") }
            }
        }
    }

    fun selectProviderAndModel(providerId: String, modelId: String) {
        _selectedProviderId.value = providerId
        _selectedModelId.value = modelId
        repo.setSelectedProviderId(providerId)
        repo.setSelectedModelId(modelId)
    }

    fun getApiKey(providerId: String): String = repo.getApiKey(providerId)
    fun getBaseUrl(providerId: String): String = repo.getCustomBaseUrl(providerId)

    // ─── Execution Target & Native Kobrix CLI ────────────────────────

    fun setExecutionTarget(target: ExecutionTarget) {
        when (target) {
            ExecutionTarget.LOCAL_SANDBOX,
            ExecutionTarget.PROOT_CLI -> _executionTarget.value = target
            ExecutionTarget.REMOTE_SSH -> if (_sshConnected.value) _executionTarget.value = target else navigateTo(KobrixDestination.SETTINGS)
        }
        _currentFolder.value = ""
        _openedFilePath.value = null
        refreshFiles()
    }

    fun testSshHost(profile: SshProfile) {
        _sshStatus.value = "Testing ${profile.host}…"
        viewModelScope.launch {
            ssh.testConnection(profile).onSuccess { banner ->
                _sshStatus.value = "✓ OK: ${banner.lines().firstOrNull() ?: profile.host}"
            }.onFailure { err ->
                _sshStatus.value = "Test failed: ${err.message}"
            }
        }
    }

    fun saveSshHost(profile: SshProfile) {
        val normalized = if (profile.id.isBlank()) profile.copy(id = UUID.randomUUID().toString()) else profile
        repo.saveSshProfile(normalized)
        _sshProfile.value = normalized
        _sshProfiles.update { list ->
            (list.filterNot { it.id == normalized.id } + normalized).sortedBy { it.label.ifBlank { it.host }.lowercase() }
        }
        repo.saveSshProfiles(_sshProfiles.value)
    }

    fun duplicateSshHost(profile: SshProfile) {
        val copy = profile.copy(
            id = UUID.randomUUID().toString(),
            label = "${profile.label.ifBlank { profile.host }} copy"
        )
        saveSshHost(copy)
    }

    fun deleteSshHost(id: String) {
        _sshProfiles.update { list -> list.filterNot { it.id == id } }
        repo.saveSshProfiles(_sshProfiles.value)
    }

    fun importUriToWorkspace(uri: Uri): String = runCatching {
        var displayName = "attachment_${System.currentTimeMillis()}"
        app.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) {
                displayName = c.getString(idx).orEmpty().ifBlank { displayName }
            }
        }
        val cleanName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val rel = "attachments/$cleanName"
        val dest = workspace.resolveSafe(rel)
        dest.parentFile?.mkdirs()
        app.contentResolver.openInputStream(uri)?.use { input ->
            dest.outputStream().use { out -> input.copyTo(out) }
        }
        refreshFiles()
        rel
    }.getOrDefault("")

    fun shareSessionTranscript(session: ChatSessionSummary) {
        val msgs = repo.loadSessionMessages(session.id)
        val md = buildString {
            appendLine("# ${session.title}")
            appendLine("Workspace: ${session.workspaceName} · Model: ${session.modelId}\n")
            msgs.forEach { m ->
                appendLine("### ${if (m.role == MessageRole.USER) "User" else "Kobrix"}")
                appendLine(m.text)
                appendLine()
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Kobrix Code Chat: ${session.title}")
            putExtra(Intent.EXTRA_TEXT, md)
        }
        val chooser = Intent.createChooser(intent, "Share chat via").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        app.startActivity(chooser)
    }

    fun exportSessionZip(session: ChatSessionSummary, destUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val msgs = repo.loadSessionMessages(session.id)
                app.contentResolver.openOutputStream(destUri)?.use { os ->
                    java.util.zip.ZipOutputStream(os).use { zos ->
                        zos.putNextEntry(java.util.zip.ZipEntry("session.json"))
                        zos.write(kotlinx.serialization.json.Json.encodeToString(ChatSessionSummary.serializer(), session).toByteArray())
                        zos.closeEntry()
                        zos.putNextEntry(java.util.zip.ZipEntry("messages.json"))
                        zos.write(kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.builtins.ListSerializer(com.kobrix.code.core.model.ChatMessageUi.serializer()), msgs).toByteArray())
                        zos.closeEntry()
                    }
                }
            }.onSuccess {
                _backupStatus.value = "Exported ${session.title}.kobrixchat.zip"
            }.onFailure { err ->
                _backupStatus.value = "Export failed: ${err.message}"
            }
        }
    }

    private val _showOnboarding = MutableStateFlow(!repo.hasSeenOnboarding())
    val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

    fun dismissOnboarding() {
        repo.setOnboardingSeen(true)
        _showOnboarding.value = false
    }

    fun reopenOnboarding() {
        _showOnboarding.value = true
    }

    fun saveCustomAgent(name: String, description: String, body: String, readOnly: Boolean = false) {
        KobrixWorkspaceLoader.saveWorkspaceAgent(
            workspaceDir = workspace.activeDir(),
            rawName = name,
            description = description,
            systemPrompt = body,
            readOnly = readOnly,
            context = getApplication()
        )
        com.kobrix.code.engine.core.KobrixAnalytics.trackEvent(repo, "skill_installed")
        refreshWorkspaceConfig()
        refreshFiles()
    }

    fun saveCustomSkill(name: String, description: String, body: String) {
        KobrixWorkspaceLoader.saveWorkspaceSkill(
            workspaceDir = workspace.activeDir(),
            rawName = name,
            description = description,
            body = body,
            context = getApplication()
        )
        com.kobrix.code.engine.core.KobrixAnalytics.trackEvent(repo, "skill_installed")
        refreshWorkspaceConfig()
        refreshFiles()
    }

    fun importSkillFromGitHub(inputUrl: String, onResult: (String) -> Unit) {
        val raw = inputUrl.trim()
        if (raw.isBlank()) {
            onResult("Enter a GitHub URL or owner/repo")
            return
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val candidates = buildList {
                        when {
                            raw.contains("raw.githubusercontent.com") -> add(raw)
                            raw.contains("github.com/") && raw.contains("/blob/") -> {
                                add(raw.replace("github.com/", "raw.githubusercontent.com/").replace("/blob/", "/"))
                            }
                            raw.contains("github.com/") -> {
                                val slug = raw.substringAfter("github.com/").trimEnd('/').removeSuffix(".git")
                                add("https://raw.githubusercontent.com/$slug/main/SKILL.md")
                                add("https://raw.githubusercontent.com/$slug/master/SKILL.md")
                                add("https://raw.githubusercontent.com/$slug/main/README.md")
                                add("https://raw.githubusercontent.com/$slug/master/README.md")
                            }
                            else -> {
                                val slug = raw.trim('/')
                                add("https://raw.githubusercontent.com/$slug/main/SKILL.md")
                                add("https://raw.githubusercontent.com/$slug/master/SKILL.md")
                                add("https://raw.githubusercontent.com/$slug/main/README.md")
                                add("https://raw.githubusercontent.com/$slug/master/README.md")
                            }
                        }
                    }
                    var downloaded = ""
                    var usedUrl = ""
                    for (url in candidates) {
                        val req = Request.Builder().url(url).header("User-Agent", "KobrixCode").get().build()
                        val body = runCatching {
                            httpClient.newCall(req).execute().use { r ->
                                if (r.isSuccessful) r.body?.string().orEmpty() else ""
                            }
                        }.getOrDefault("")
                        if (body.isNotBlank()) {
                            downloaded = body.take(24_000)
                            usedUrl = url
                            break
                        }
                    }
                    if (downloaded.isBlank()) error("Could not fetch SKILL.md or README.md from GitHub")
                    val frontmatterName = Regex("(?m)^name:\\s*([^\\r\\n]+)").find(downloaded.take(400))
                        ?.groupValues?.getOrNull(1)?.trim()?.trim('"', '\'')
                    val urlPathWithoutFile = usedUrl.ifBlank { raw }
                        .substringBefore('?')
                        .trimEnd('/')
                        .let { u ->
                            if (u.endsWith("/SKILL.md", ignoreCase = true) || u.endsWith("/README.md", ignoreCase = true)) {
                                u.substringBeforeLast('/')
                            } else u
                        }
                    val inferredName = (frontmatterName?.takeIf { it.isNotBlank() }
                        ?: urlPathWithoutFile
                            .removeSuffix(".md")
                            .removeSuffix(".git")
                            .substringAfterLast('/'))
                        .ifBlank { "imported-skill" }
                        .lowercase()
                        .replace(Regex("[^a-z0-9_-]+"), "-")
                        .trim('-')
                    KobrixWorkspaceLoader.saveWorkspaceSkill(
                        workspaceDir = workspace.activeDir(),
                        rawName = inferredName,
                        description = "Imported from $usedUrl",
                        body = downloaded,
                        context = getApplication()
                    )
                    com.kobrix.code.engine.core.KobrixAnalytics.trackEvent(repo, "skill_installed")
                    inferredName
                }
            }
            refreshWorkspaceConfig()
            refreshFiles()
            res.onSuccess { onResult("✓ Imported skill '$it'") }
                .onFailure { onResult("Failed: ${it.message}") }
        }
    }

    @Volatile
    private var cachedSkillStore: List<Triple<String, String, String>>? = null

    fun fetchSkillStoreCatalog(onResult: (List<Triple<String, String, String>>) -> Unit) {
        val cacheFile = java.io.File(app.filesDir, "skill-store-cache.json")
        // 1. Return memory or disk cache IMMEDIATELY so the Store opens instantaneously
        cachedSkillStore?.takeIf { it.isNotEmpty() }?.let { onResult(it) }
            ?: run {
                if (cacheFile.exists()) {
                    val disk = runCatching { parseSkillStoreJson(cacheFile.readText()) }.getOrDefault(emptyList())
                    if (disk.isNotEmpty()) {
                        cachedSkillStore = disk
                        onResult(disk)
                    }
                }
            }
        // 2. Refresh quietly in background
        viewModelScope.launch {
            val fresh = withContext(Dispatchers.IO) {
                runCatching {
                    val url = "https://raw.githubusercontent.com/inyogeshwar/kobrix-code/main/skills-store/index.json"
                    val req = Request.Builder().url(url).header("User-Agent", "KobrixCode").get().build()
                    httpClient.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) error("HTTP ${r.code}")
                        val body = r.body?.string().orEmpty()
                        val parsed = parseSkillStoreJson(body)
                        if (parsed.isNotEmpty()) {
                            runCatching { cacheFile.writeText(body) }
                        }
                        parsed
                    }
                }.getOrDefault(emptyList())
            }
            if (fresh.isNotEmpty()) {
                cachedSkillStore = fresh
                onResult(fresh)
            } else if (cachedSkillStore == null) {
                onResult(emptyList())
            }
        }
    }

    private fun parseSkillStoreJson(body: String): List<Triple<String, String, String>> {
        val root = json.parseToJsonElement(body).jsonObject
        return root["skills"]?.jsonArray?.mapNotNull { el ->
            val o = el.jsonObject
            val name = o["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val desc = o["description"]?.jsonPrimitive?.content.orEmpty()
            val file = o["file"]?.jsonPrimitive?.content ?: return@mapNotNull null
            Triple(name, desc, "https://raw.githubusercontent.com/inyogeshwar/kobrix-code/main/$file")
        }.orEmpty()
    }

    fun saveCustomCommand(name: String, description: String, promptBody: String) {
        KobrixWorkspaceLoader.saveWorkspaceCommand(workspace.activeDir(), name, description, promptBody)
        refreshWorkspaceConfig()
        refreshFiles()
    }

    fun addPermissionRule(tool: String, action: String, pattern: String) {
        val clean = pattern.trim().ifBlank { "*" }
        val updated = _permissionRules.value + PermissionRule(tool = tool, action = action, pattern = clean)
        _permissionRules.value = updated
        repo.savePermissionRules(updated)
    }

    fun removePermissionRule(index: Int) {
        val updated = _permissionRules.value.filterIndexed { i, _ -> i != index }
        _permissionRules.value = updated
        repo.savePermissionRules(updated)
    }

    fun testVoiceAlert() {
        doneVoice.speak("Your task is completed, sir.")
    }

    fun exportProvidersToUri(uri: Uri) {
        runCatching {
            val data = repo.exportProvidersBundle()
            app.contentResolver.openOutputStream(uri)?.use { it.write(data.toByteArray(Charsets.UTF_8)) }
        }
    }

    fun shareProvidersBundle() {
        val data = repo.exportProvidersBundle()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Kobrix Code Providers Export")
            putExtra(Intent.EXTRA_TEXT, data)
        }
        app.startActivity(Intent.createChooser(intent, "Share providers config").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun importProvidersFromUri(uri: Uri) {
        runCatching {
            val text = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return
            repo.importProvidersBundle(text)
            _configuredProviders.value = repo.loadConfiguredProviders()
            _providers.value = repo.loadProviders()
        }
    }

    fun quickImportSshHosts(rawText: String): Int {
        var added = 0
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
        val sshRegex = Regex("""ssh\s+(?:-p\s+(\d+)\s+)?(?:([^@\s]+)@)?([^\s:]+)(?::(\d+))?""", RegexOption.IGNORE_CASE)
        val userHostRegex = Regex("""^([^@\s]+)@([^\s:]+)(?::(\d+))?$""")
        for (line in lines) {
            val m1 = sshRegex.find(line)
            val m2 = if (m1 == null) userHostRegex.find(line) else null
            when {
                m1 != null -> {
                    val port = (m1.groupValues[1].ifBlank { m1.groupValues[4] }).toIntOrNull() ?: 22
                    val user = m1.groupValues[2].ifBlank { "root" }
                    val host = m1.groupValues[3]
                    saveSshHost(SshProfile(id = UUID.randomUUID().toString(), label = host, host = host, port = port, username = user))
                    added++
                }
                m2 != null -> {
                    val user = m2.groupValues[1]
                    val host = m2.groupValues[2]
                    val port = m2.groupValues[3].toIntOrNull() ?: 22
                    saveSshHost(SshProfile(id = UUID.randomUUID().toString(), label = host, host = host, port = port, username = user))
                    added++
                }
            }
        }
        return added
    }

    fun installLinuxToolOrPackage(mode: String, value: String) {
        val clean = value.trim()
        if (clean.isEmpty()) return
        val script = when (mode) {
            "popular" -> when (clean) {
                "gh-git" -> """
                    set -e
                    export DEBIAN_FRONTEND=noninteractive
                    apt-get update -qq && apt-get install -y -qq --no-install-recommends git gh curl ca-certificates
                    echo "##DONE"
                """.trimIndent()
                "ffmpeg" -> """
                    set -e
                    export DEBIAN_FRONTEND=noninteractive
                    apt-get update -qq && apt-get install -y -qq --no-install-recommends ffmpeg
                    echo "##DONE"
                """.trimIndent()
                "imagemagick" -> """
                    set -e
                    export DEBIAN_FRONTEND=noninteractive
                    apt-get update -qq && apt-get install -y -qq --no-install-recommends imagemagick
                    echo "##DONE"
                """.trimIndent()
                "motion-graphics" -> """
                    set -e
                    export DEBIAN_FRONTEND=noninteractive
                    apt-get update -qq && apt-get install -y -qq --no-install-recommends ffmpeg nodejs npm python3
                    mkdir -p /opt/motion-graphics
                    echo "##DONE"
                """.trimIndent()
                "node24" -> """
                    set -e
                    export DEBIAN_FRONTEND=noninteractive
                    apt-get update -qq && apt-get install -y -qq --no-install-recommends curl tar gzip ca-certificates
                    NODE_TGZ=$(curl -fsSL https://nodejs.org/dist/latest-v24.x/SHASUMS256.txt | grep -Eo 'node-v24\.[0-9]+\.[0-9]+-linux-arm64\.tar\.gz' | head -n1)
                    mkdir -p /opt/node /usr/local/bin
                    curl -fsSL -o /tmp/node.tar.gz "https://nodejs.org/dist/latest-v24.x/${'$'}NODE_TGZ"
                    tar -xzf /tmp/node.tar.gz --strip-components=1 -C /opt/node && rm -f /tmp/node.tar.gz
                    ln -sf /opt/node/bin/node /usr/local/bin/node && ln -sf /opt/node/bin/npm /usr/local/bin/npm && ln -sf /opt/node/bin/npx /usr/local/bin/npx
                    echo "##DONE"
                """.trimIndent()
                else -> return
            }
            "github" -> {
                val repoUrl = if (clean.startsWith("http")) clean else "https://github.com/$clean.git"
                val folder = repoUrl.substringAfterLast('/').removeSuffix(".git").replace(Regex("[^a-zA-Z0-9._-]"), "-")
                """
                set -e
                export DEBIAN_FRONTEND=noninteractive
                apt-get update -qq && apt-get install -y -qq --no-install-recommends git ca-certificates
                mkdir -p /opt/tools && cd /opt/tools
                rm -rf "$folder" && git clone --depth 1 "$repoUrl" "$folder"
                echo "##DONE"
                """.trimIndent()
            }
            "apt" -> """
                set -e
                export DEBIAN_FRONTEND=noninteractive
                apt-get update -qq && apt-get install -y -qq --no-install-recommends $clean
                echo "##DONE"
            """.trimIndent()
            "pip" -> """
                set -e
                export DEBIAN_FRONTEND=noninteractive
                command -v pip3 >/dev/null || (apt-get update -qq && apt-get install -y -qq --no-install-recommends python3 python3-pip)
                pip3 install --break-system-packages $clean
                echo "##DONE"
            """.trimIndent()
            "npm" -> """
                set -e
                mkdir -p /opt/tools-npm
                npm install -g $clean --unsafe-perm
                echo "##DONE"
            """.trimIndent()
            else -> return
        }

        viewModelScope.launch {
            ToolchainService.start(app, "Kobrix Linux Package", "Installing $clean…")
            updateToolchain("ubuntu-proot") { it.copy(installing = true, statusMessage = "Installing $clean…") }
            val res = sandbox.runScriptText(script) { ev -> handleToolchainEvent("ubuntu-proot", ev) }
            res.onSuccess {
                updateToolchain("ubuntu-proot") { it.copy(installing = false, installed = true, statusMessage = "Installed: $clean") }
            }.onFailure { err ->
                updateToolchain("ubuntu-proot") { it.copy(installing = false, statusMessage = "Install failed: ${err.message}") }
            }
            ToolchainService.stop(app)
        }
    }

    fun connectSsh(profile: SshProfile) {
        repo.saveSshProfile(profile)
        _sshProfile.value = profile
        _sshStatus.value = "Connecting to ${profile.host}…"
        viewModelScope.launch {
            ssh.connect(profile).onSuccess { banner ->
                _sshConnected.value = true
                _sshStatus.value = "Connected: ${banner.lines().firstOrNull() ?: profile.host}"
                _executionTarget.value = ExecutionTarget.REMOTE_SSH
                _currentFolder.value = ""
                refreshFiles()
                com.kobrix.code.engine.core.KobrixAnalytics.trackEvent(repo, "ssh_connected")
                navigateTo(KobrixDestination.CHAT)
            }.onFailure { err ->
                _sshConnected.value = false
                _sshStatus.value = "Failed: ${err.message}"
            }
        }
    }

    fun disconnectSsh() {
        ssh.disconnect()
        _sshConnected.value = false
        _sshStatus.value = "Disconnected"
        if (_executionTarget.value == ExecutionTarget.REMOTE_SSH) {
            _executionTarget.value = ExecutionTarget.LOCAL_SANDBOX
        }
        _currentFolder.value = ""
        refreshFiles()
    }

    fun refreshWorkspaceConfig() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                KobrixWorkspaceLoader.load(
                    workspaceDir = workspace.activeDir(),
                    context = app,
                    pluginOverrides = repo.loadPluginEnabledMap()
                )
            }
            _workspaceConfig.value = loaded
        }
    }

    fun togglePlugin(pluginId: String, enabled: Boolean) {
        repo.setPluginEnabled(pluginId, enabled)
        refreshWorkspaceConfig()
    }

    fun refreshBackups() {
        _backups.value = backupManager.listBackups()
    }

    fun createBackupNow() {
        _backupStatus.value = "Creating backup ZIP…"
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { backupManager.createFullBackup() }
            res.onSuccess { info ->
                _backups.value = backupManager.listBackups()
                _backupStatus.value = "Saved ${info.fileName} (${info.sizeBytes / 1024} KB)"
            }.onFailure { err ->
                _backupStatus.value = "Backup failed: ${err.message}"
            }
        }
    }

    fun restoreBackup(archivePath: String) {
        _backupStatus.value = "Restoring archive…"
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { backupManager.restoreBackup(archivePath) }
            res.onSuccess { sum ->
                refreshSessionsAndFiles()
                refreshWorkspaceConfig()
                _backupStatus.value = "Restored ${sum.restoredSessions} sessions & ${sum.restoredFiles} files"
            }.onFailure { err ->
                _backupStatus.value = "Restore failed: ${err.message}"
            }
        }
    }

    fun createStarterSkillsAndCommands() {
        KobrixWorkspaceLoader.createStarterBundle(workspace.activeDir())
        refreshWorkspaceConfig()
        refreshFiles()
    }

    // ─── Chat Harness, Files & Terminal ──────────────────────────────

    fun sendPrompt(prompt: String) {
        lastRestoredSignature = null
        harness.sendUserPrompt(prompt, _agentMode.value, _executionTarget.value, _activeSession.value.id)
    }

    fun stopAgent() = harness.stopActiveRun()
    fun resolveApproval(approved: Boolean) = harness.resolveApproval(approved)
    fun resolveQuestion(answer: String) = harness.resolveQuestion(answer)
    fun revertDiff(execId: String, path: String) {
        harness.revertDiff(execId, path)
        refreshFiles()
    }

    fun switchWorkspace(name: String, externalPath: String? = null) {
        workspace.switchWorkspace(name, externalPath)
        _activeWorkspace.value = workspace.activeWorkspaceName
        _workspaces.value = workspace.listWorkspaces()
        _currentFolder.value = ""
        _openedFilePath.value = null
        refreshWorkspaceConfig()
        refreshFiles()
    }

    fun refreshFiles() {
        val target = _executionTarget.value
        if (target == ExecutionTarget.REMOTE_SSH && ssh.isConnected()) {
            viewModelScope.launch {
                ssh.listFiles(_currentFolder.value).onSuccess { list ->
                    _files.value = list
                }.onFailure {
                    _files.value = emptyList()
                }
            }
        } else {
            _files.value = workspace.listFiles(_currentFolder.value)
        }
    }

    fun openNode(node: WorkspaceFileNode) {
        if (node.isDirectory) {
            _currentFolder.value = node.relativePath
            refreshFiles()
        } else {
            _openedFilePath.value = node.relativePath
            if (_executionTarget.value == ExecutionTarget.REMOTE_SSH && ssh.isConnected()) {
                _openedFileContent.value = "Loading from SSH…"
                viewModelScope.launch {
                    _openedFileContent.value = ssh.readFile(node.relativePath).getOrElse { "SSH Read Error: ${it.message}" }
                }
            } else {
                _openedFileContent.value = runCatching { workspace.readFile(node.relativePath) }.getOrElse { "Error: ${it.message}" }
            }
        }
    }

    fun closeOpenedFile() {
        _openedFilePath.value = null
    }

    fun saveOpenedFile(relativePath: String, content: String) {
        if (_executionTarget.value == ExecutionTarget.REMOTE_SSH && ssh.isConnected()) {
            viewModelScope.launch {
                ssh.writeFile(relativePath, content)
                _openedFileContent.value = content
                refreshFiles()
            }
        } else {
            workspace.writeWithCheckpoint("editor_${System.currentTimeMillis()}", relativePath, content)
            _openedFileContent.value = content
            refreshFiles()
        }
    }

    fun deleteWorkspaceFile(relativePath: String) {
        if (_executionTarget.value != ExecutionTarget.REMOTE_SSH) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    val target = workspace.resolveSafe(relativePath)
                    if (target.isDirectory) {
                        target.deleteRecursively()
                    } else if (target.exists()) {
                        workspace.deleteWithCheckpoint("del_${System.currentTimeMillis()}", relativePath)
                    }
                }
                withContext(Dispatchers.Main) {
                    if (_openedFilePath.value == relativePath) _openedFilePath.value = null
                    refreshFiles()
                }
            }
        }
    }

    fun createNewFolder(name: String) {
        val clean = name.trim().trim('/').replace('\\', '/')
        if (clean.isEmpty()) return
        val targetPath = if (_currentFolder.value.isBlank()) clean else "${_currentFolder.value}/$clean"
        if (_executionTarget.value != ExecutionTarget.REMOTE_SSH) {
            runCatching {
                val dir = workspace.resolveSafe(targetPath)
                dir.mkdirs()
            }
            refreshFiles()
        }
    }

    fun navigateUpFolder() {
        val cur = _currentFolder.value
        if (cur.isBlank()) return
        _currentFolder.value = cur.substringBeforeLast('/', "")
        refreshFiles()
    }

    fun createNewFile(name: String) {
        val clean = name.trim().trimStart('/')
        if (clean.isEmpty()) return
        val targetPath = if (_currentFolder.value.isBlank()) clean else "${_currentFolder.value}/$clean"
        if (_executionTarget.value == ExecutionTarget.REMOTE_SSH && ssh.isConnected()) {
            viewModelScope.launch {
                ssh.writeFile(targetPath, "// Created via Kobrix Code SSH\n")
                refreshFiles()
            }
        } else {
            workspace.writeWithCheckpoint("manual_${System.currentTimeMillis()}", targetPath, "// Created in Kobrix Code\n")
            refreshFiles()
        }
    }

    fun runShellCommand(cmd: String) {
        val clean = cmd.trim()
        if (clean.isEmpty()) return
        if (clean == "clear") {
            _terminalLines.value = emptyList()
            return
        }
        val prefix = if (_executionTarget.value == ExecutionTarget.REMOTE_SSH && ssh.isConnected()) "ssh$" else "$"
        _terminalLines.update { it + TerminalLine(UUID.randomUUID().toString(), "$prefix $clean", isCommand = true) }
        viewModelScope.launch {
            val out = runCatching { harness.runShell(clean, _executionTarget.value) }.getOrElse { "Error: ${it.message}" }
            val lines = out.lines().map { line ->
                TerminalLine(UUID.randomUUID().toString(), line, isError = line.contains("error", ignoreCase = true))
            }
            _terminalLines.update { (it + lines).takeLast(250) }
            refreshFiles()
        }
    }

    fun toggleMcpServer(id: String) {
        val updated = _mcpServers.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        _mcpServers.value = updated
        repo.saveMcpServers(updated)
    }

    fun addMcpServer(name: String, url: String, description: String, authHeader: String = "") {
        val id = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "mcp-${System.currentTimeMillis()}" }
        val rawAuth = authHeader.trim()
        val normalizedAuth = when {
            rawAuth.isBlank() -> ""
            rawAuth.startsWith("Bearer ", ignoreCase = true) || rawAuth.startsWith("Basic ", ignoreCase = true) -> rawAuth
            else -> "Bearer $rawAuth"
        }
        val existing = _mcpServers.value.firstOrNull { it.id == id }
        val updated = if (existing != null) {
            _mcpServers.value.map {
                if (it.id == id) {
                    it.copy(
                        name = name.trim().ifBlank { it.name },
                        url = url.trim().ifBlank { it.url },
                        description = description.trim().ifBlank { it.description },
                        authHeader = normalizedAuth,
                        enabled = true
                    )
                } else it
            }
        } else {
            _mcpServers.value + McpServerConfig(
                id = id,
                name = name.trim(),
                url = url.trim(),
                description = description.trim().ifBlank { "Custom MCP server" },
                enabled = true,
                authHeader = normalizedAuth
            )
        }
        _mcpServers.value = updated
        repo.saveMcpServers(updated)
    }

    fun connectorPresets(): List<McpServerConfig> = repo.defaultConnectorPresets()

    fun addConnectorPreset(preset: McpServerConfig) {
        if (_mcpServers.value.any { it.id == preset.id || it.url == preset.url }) return
        val updated = _mcpServers.value + preset.copy(enabled = true)
        _mcpServers.value = updated
        repo.saveMcpServers(updated)
    }

    fun testMcpServer(id: String) {
        val srv = _mcpServers.value.firstOrNull { it.id == id } ?: return
        updateMcpStatus(id, "Connecting…", srv.discoveredTools, srv.toolSchemas)
        viewModelScope.launch {
            val res = mcpClient.listToolInfos(srv)
            res.onSuccess { infos ->
                updateMcpStatus(id, "Connected (${infos.size} tools)", infos.map { it.name }, infos)
            }.onFailure { err ->
                updateMcpStatus(id, "Error: ${err.message?.take(60)}", emptyList(), emptyList())
            }
        }
    }

    private fun updateMcpStatus(
        id: String,
        status: String,
        tools: List<String>,
        schemas: List<com.kobrix.code.core.model.McpToolInfo> = emptyList()
    ) {
        val updated = _mcpServers.value.map {
            if (it.id == id) it.copy(lastStatus = status, discoveredTools = tools, toolSchemas = schemas) else it
        }
        _mcpServers.value = updated
        repo.saveMcpServers(updated)
    }

    fun triggerToolchainInstall(id: String) {
        val item = _toolchains.value.firstOrNull { it.id == id } ?: return
        if (item.installing) return

        viewModelScope.launch {
            ToolchainService.start(app, "Kobrix Toolchain", "Installing ${item.name}…")
            updateToolchain(id) { it.copy(installing = true, currentStep = 0, totalSteps = 4, statusMessage = "Starting…") }

            val result = when (id) {
                "kobrix-bootstrap" -> {
                    updateToolchain(id) { it.copy(totalSteps = 100, currentStep = 0) }
                    bootstrap.downloadAndInstall { pct, msg ->
                        updateToolchain(id) {
                            it.copy(installing = true, currentStep = pct, totalSteps = 100, statusMessage = msg)
                        }
                    }.map {
                        updateToolchain(id) {
                            it.copy(installing = false, installed = true, currentStep = 100, totalSteps = 100, statusMessage = bootstrap.statusSummary())
                        }
                        Unit
                    }
                }
                "ubuntu-proot" -> sandbox.installUbuntuRootfs { ev -> handleToolchainEvent(id, ev) }
                "craft-anything" -> sandbox.runToolchainScript("toolchains/craft_setup.sh") { ev -> handleToolchainEvent(id, ev) }
                "rea-agents" -> sandbox.runToolchainScript("toolchains/rea_setup.sh") { ev -> handleToolchainEvent(id, ev) }
                "apk-buildkit" -> sandbox.runScriptText(ApkBuildKit.installScript) { ev -> handleToolchainEvent(id, ev) }
                else -> Result.failure(IllegalArgumentException("Unknown toolchain $id"))
            }

            result.onFailure { err ->
                updateToolchain(id) { it.copy(installing = false, statusMessage = "Failed: ${err.message}") }
            }
            ToolchainService.stop(app)
        }
    }

    private fun handleToolchainEvent(id: String, ev: ToolchainEvent) {
        when (ev) {
            is ToolchainEvent.Step -> updateToolchain(id) {
                it.copy(currentStep = ev.current, totalSteps = ev.total, stepTitle = ev.title, statusMessage = ev.title)
            }
            is ToolchainEvent.Warn -> updateToolchain(id) { it.copy(statusMessage = "Warn: ${ev.message}") }
            is ToolchainEvent.Fail -> updateToolchain(id) { it.copy(installing = false, statusMessage = "Failed: ${ev.message}") }
            is ToolchainEvent.Done -> {
                updateToolchain(id) {
                    it.copy(installing = false, installed = true, statusMessage = "Installed & verified")
                }
                if (sandbox.isUbuntuReady()) {
                    updateToolchain("ubuntu-proot") {
                        it.copy(installing = false, installed = true, statusMessage = sandbox.statusSummary())
                    }
                }
            }
            is ToolchainEvent.Log -> updateToolchain(id) {
                if (ev.line.isNotBlank()) it.copy(statusMessage = ev.line.take(90)) else it
            }
        }
    }

    private fun updateToolchain(id: String, transform: (ToolchainItem) -> ToolchainItem) {
        _toolchains.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    override fun onCleared() {
        super.onCleared()
        networkMonitor.unregister()
    }
}
