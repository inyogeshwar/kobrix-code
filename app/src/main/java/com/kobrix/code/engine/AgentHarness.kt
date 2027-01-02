package com.kobrix.code.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import com.kobrix.code.core.model.AgentMode
import com.kobrix.code.core.model.AgentStepItem
import com.kobrix.code.core.model.AgentStepStatus
import com.kobrix.code.core.model.ChatMessageUi
import com.kobrix.code.core.model.DiffStats
import com.kobrix.code.core.model.McpServerConfig
import com.kobrix.code.core.model.MessageRole
import com.kobrix.code.core.model.PendingApproval
import com.kobrix.code.core.model.PendingQuestion
import com.kobrix.code.core.model.ReasoningEffort
import com.kobrix.code.core.model.SubagentState
import com.kobrix.code.core.model.SubagentStatus
import com.kobrix.code.core.model.TokenUsage
import com.kobrix.code.core.model.ToolExecutionItem
import com.kobrix.code.core.model.ToolStatus
import com.kobrix.code.core.network.LlmStreamEvent
import com.kobrix.code.core.network.LlmStreamingClient
import com.kobrix.code.core.network.WireImage
import com.kobrix.code.core.network.WireMessage
import com.kobrix.code.core.network.WireToolDef
import com.kobrix.code.core.storage.ProviderCatalogRepository
import com.kobrix.code.engine.browser.BrowserController
import com.kobrix.code.engine.core.ApkBuildKit
import com.kobrix.code.engine.core.BackgroundTaskManager
import com.kobrix.code.engine.core.DoneVoice
import com.kobrix.code.engine.core.EditHistoryManager
import com.kobrix.code.engine.core.FileSnapshot
import com.kobrix.code.engine.core.KobrixWebEngine
import com.kobrix.code.engine.core.MemoryCategory
import com.kobrix.code.engine.core.MemoryEngine
import com.kobrix.code.engine.core.PatchApplier
import com.kobrix.code.engine.core.PermissionDecision
import com.kobrix.code.engine.core.PermissionEngine
import com.kobrix.code.engine.core.ProjectIndexer
import com.kobrix.code.engine.core.PromptBudget
import com.kobrix.code.engine.core.SecretGuard
import com.kobrix.code.engine.workspace.AgentDefinition
import com.kobrix.code.engine.workspace.KobrixConfigSummary
import com.kobrix.code.engine.workspace.KobrixWorkspaceLoader
import com.kobrix.code.engine.sandbox.PRootSandboxManager
import com.kobrix.code.engine.service.AgentRuntimeRegistry
import com.kobrix.code.engine.service.AgentService
import com.kobrix.code.engine.ssh.SshManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

enum class ExecutionTarget(val label: String) {
    LOCAL_SANDBOX("Phone Native"),
    PROOT_CLI("Kobrix PRoot CLI"),
    REMOTE_SSH("SSH VPS / PC")
}

private data class SubagentHandle(
    val id: String,
    val definition: AgentDefinition,
    val role: String,
    val history: MutableList<WireMessage>,
    var job: Job? = null,
    val mutex: Mutex = Mutex()
)

class AgentHarness(
    private val context: Context,
    private val repo: ProviderCatalogRepository,
    private val workspace: WorkspaceManager,
    private val sandbox: PRootSandboxManager,
    private val ssh: SshManager,
    private val mcpClient: McpClient,
    private val browser: BrowserController
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val llmClient = LlmStreamingClient()
    private val editHistory = EditHistoryManager()
    private val doneVoice = DoneVoice(context)
    private val bgTasks = BackgroundTaskManager(sandbox)
    private val writeMutex = Mutex()

    private val _messages = MutableStateFlow<List<ChatMessageUi>>(emptyList())
    val messages: StateFlow<List<ChatMessageUi>> = _messages.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _runningSessionIds = MutableStateFlow<Set<String>>(emptySet())
    val runningSessionIds: StateFlow<Set<String>> = _runningSessionIds.asStateFlow()

    private val activeRunSessions = ConcurrentHashMap<String, String>()

    init {
        AgentRuntimeRegistry.registerStopListener {
            stopActiveRun(fromRegistry = true)
        }
    }

    private val _pendingApproval = MutableStateFlow<PendingApproval?>(null)
    val pendingApproval: StateFlow<PendingApproval?> = _pendingApproval.asStateFlow()

    private val _pendingQuestion = MutableStateFlow<PendingQuestion?>(null)
    val pendingQuestion: StateFlow<PendingQuestion?> = _pendingQuestion.asStateFlow()

    private val pendingQuestions = ConcurrentHashMap<String, CompletableDeferred<String>>()

    private val _activeFocus = MutableStateFlow<String?>(null)
    val activeFocus: StateFlow<String?> = _activeFocus.asStateFlow()

    private val _agentSteps = MutableStateFlow<List<AgentStepItem>>(emptyList())
    val agentSteps: StateFlow<List<AgentStepItem>> = _agentSteps.asStateFlow()

    private val _subagents = MutableStateFlow<List<SubagentState>>(emptyList())
    val subagents: StateFlow<List<SubagentState>> = _subagents.asStateFlow()

    private val subagentHandles = ConcurrentHashMap<String, SubagentHandle>()
    private val wireHistory = mutableListOf<WireMessage>()
    private val webHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun clearChat() {
        stopActiveRun()
        bgTasks.stopAll()
        wireHistory.clear()
        _messages.value = emptyList()
        _activeFocus.value = null
        _agentSteps.value = emptyList()
        _subagents.value = emptyList()
        subagentHandles.clear()
    }

    fun restoreSessionMessages(restored: List<ChatMessageUi>) {
        stopActiveRun()
        wireHistory.clear()
        _activeFocus.value = null
        _agentSteps.value = emptyList()
        _subagents.value = emptyList()
        subagentHandles.clear()
        restored.forEach { msg ->
            when (msg.role) {
                MessageRole.USER -> {
                    val imgs = extractWireImages(msg.text)
                    val clean = if (imgs.isNotEmpty()) {
                        msg.text.replace(Regex("\\[Attached image:[^\\]]+\\]\\s*"), "").trim()
                            .ifBlank { "Describe and analyze the attached image(s)." }
                    } else msg.text
                    wireHistory.add(WireMessage(role = "user", content = clean, images = imgs))
                }
                MessageRole.ASSISTANT -> if (msg.text.isNotBlank()) {
                    wireHistory.add(WireMessage(role = "assistant", content = msg.text))
                }
                else -> Unit
            }
        }
        _messages.value = restored
    }

    fun stopActiveRun(fromRegistry: Boolean = false) {
        if (!fromRegistry) {
            AgentRuntimeRegistry.cancelAll()
        }
        activeRunSessions.clear()
        _runningSessionIds.value = emptySet()
        subagentHandles.values.forEach { runCatching { it.job?.cancel() } }
        _subagents.update { list ->
            list.map {
                if (it.status == SubagentStatus.RUNNING) {
                    it.copy(status = SubagentStatus.KILLED, finishedAtMs = System.currentTimeMillis())
                } else it
            }
        }
        _pendingApproval.value = null
        _pendingQuestion.value = null
        pendingQuestions.values.forEach { runCatching { it.complete("[Cancelled by user]") } }
        pendingQuestions.clear()
        _isBusy.value = false
        _activeFocus.value = null
        AgentService.updateCount(context, 0)
        _messages.update { list ->
            list.map { if (it.isStreaming) it.copy(isStreaming = false) else it }
        }
    }

    fun resolveApproval(approved: Boolean) {
        val current = _pendingApproval.value ?: return
        _pendingApproval.value = null
        AgentRuntimeRegistry.pendingApprovals.remove(current.id)?.complete(approved)
    }

    fun resolveQuestion(answer: String) {
        val current = _pendingQuestion.value ?: return
        _pendingQuestion.value = null
        pendingQuestions.remove(current.id)?.complete(answer)
    }

    fun revertDiff(toolExecId: String, filePath: String) {
        val ok = workspace.revertCheckpoint(toolExecId, filePath)
        if (ok) {
            _messages.update { msgs ->
                msgs.map { m ->
                    m.copy(toolExecutions = m.toolExecutions.map { te ->
                        if (te.id == toolExecId && te.diff != null) {
                            te.copy(diff = te.diff.copy(reverted = true, canRevert = false))
                        } else te
                    })
                }
            }
        }
    }

    fun sendUserPrompt(prompt: String, mode: AgentMode, target: ExecutionTarget, sessionId: String = "default-session") {
        val rawTrimmed = prompt.trim()
        if (rawTrimmed.isEmpty() || _isBusy.value) return

        when (rawTrimmed.lowercase()) {
            "/undo" -> {
                _messages.update { it + ChatMessageUi(id = UUID.randomUUID().toString(), role = MessageRole.USER, text = rawTrimmed) }
                val undone = editHistory.undoLastTurn()
                val reply = if (undone != null) {
                    "Undid turn **${undone.label}** (${undone.files.size} file(s) restored: ${undone.files.joinToString { it.relativePath }})."
                } else {
                    "Nothing to undo yet."
                }
                _messages.update { it + ChatMessageUi(id = UUID.randomUUID().toString(), role = MessageRole.ASSISTANT, text = reply) }
                return
            }
            "/redo" -> {
                _messages.update { it + ChatMessageUi(id = UUID.randomUUID().toString(), role = MessageRole.USER, text = rawTrimmed) }
                val redone = editHistory.redoLastTurn()
                val reply = if (redone != null) {
                    "Redid turn **${redone.label}** (${redone.files.size} file(s) re-applied)."
                } else {
                    "Nothing to redo."
                }
                _messages.update { it + ChatMessageUi(id = UUID.randomUUID().toString(), role = MessageRole.ASSISTANT, text = reply) }
                return
            }
            "/compact" -> {
                _messages.update { it + ChatMessageUi(id = UUID.randomUUID().toString(), role = MessageRole.USER, text = rawTrimmed) }
                val summaryMsg = compactHistoryIfNeeded(force = true)
                _messages.update { it + ChatMessageUi(id = UUID.randomUUID().toString(), role = MessageRole.ASSISTANT, text = summaryMsg) }
                return
            }
        }

        val protected = SecretGuard.protect(rawTrimmed, repo)
        val safePrompt = protected.text
        val guardNote = if (protected.saved.isNotEmpty()) {
            "\n\n*(SecretGuard masked ${protected.saved.size} key(s) into encrypted vault: ${protected.saved.joinToString { it.placeholder }})*"
        } else ""

        _messages.update { it + ChatMessageUi(id = UUID.randomUUID().toString(), role = MessageRole.USER, text = safePrompt + guardNote) }

        val providers = repo.loadProviders()
        val provider = providers.firstOrNull { it.id == repo.getSelectedProviderId() } ?: providers.first()
        val modelId = repo.getSelectedModelId()
        val apiKey = repo.getApiKey(provider.id)
        val baseOverride = repo.getCustomBaseUrl(provider.id)

        val encodedImages = extractWireImages(safePrompt)
        val promptForModel = if (encodedImages.isNotEmpty()) {
            val cleanPrompt = safePrompt.replace(Regex("\\[Attached image:[^\\]]+\\]\\s*"), "").trim()
            if (cleanPrompt.isNotBlank()) cleanPrompt else "Describe and analyze the attached image(s)."
        } else safePrompt
        wireHistory.add(WireMessage(role = "user", content = promptForModel, images = encodedImages))

        val customEntry = repo.loadConfiguredProviders().firstOrNull { it.id == provider.id }
        val isLocalOrCustom = provider.id in listOf("ollama", "lmstudio") ||
            baseOverride.contains("127.0.0.1") ||
            baseOverride.contains("localhost") ||
            (customEntry?.isCustom == true && (baseOverride.isNotBlank() || provider.api.isNotBlank()))
        if (apiKey.isBlank() && !isLocalOrCustom) {
            _messages.update {
                it + ChatMessageUi(
                    id = UUID.randomUUID().toString(),
                    role = MessageRole.ASSISTANT,
                    text = "No API key saved for **${provider.name}**. Open **Settings → AI models & providers** to add your API key (stored encrypted on-device) or turn on an active provider.",
                    modelTag = modelId
                )
            }
            return
        }

        val runId = UUID.randomUUID().toString()
        val assistantMsgId = UUID.randomUUID().toString()
        _messages.update {
            it + ChatMessageUi(id = assistantMsgId, role = MessageRole.ASSISTANT, text = "", isStreaming = true, modelTag = modelId)
        }
        _activeFocus.value = "Planning response"
        _isBusy.value = true
        activeRunSessions[runId] = sessionId
        _runningSessionIds.value = activeRunSessions.values.toSet()
        com.kobrix.code.engine.core.KobrixAnalytics.trackEvent(repo, "chat_sent")
        refreshServiceTaskCount()

        val job = scope.launch {
            try {
                runAgentLoop(assistantMsgId, provider, baseOverride, modelId, apiKey, mode, target, providers)
                // Do not announce completion while any background subagent is still running
                val subagentsStillRunning = _subagents.value.any { it.status == SubagentStatus.RUNNING }
                if (!subagentsStillRunning && repo.isDoneVoiceEnabled()) {
                    doneVoice.speak("Your task is completed.")
                }
            } catch (t: Throwable) {
                val msg = if (t is kotlinx.coroutines.CancellationException) {
                    "\n\n*[Stopped by user]*"
                } else {
                    "\n\n**Error:** ${SecretGuard.mask(t.message ?: t::class.simpleName ?: "Unknown", repo)}"
                }
                updateAssistantMsg(assistantMsgId) { it.copy(text = it.text + msg, isStreaming = false) }
            } finally {
                AgentRuntimeRegistry.activeJobs.remove(runId)
                activeRunSessions.remove(runId)
                _runningSessionIds.value = activeRunSessions.values.toSet()
                _pendingApproval.value = null
                _isBusy.value = activeRunSessions.isNotEmpty()
                if (!_isBusy.value) _activeFocus.value = null
                refreshServiceTaskCount()
            }
        }
        AgentRuntimeRegistry.activeJobs[runId] = job
    }

    private fun refreshServiceTaskCount() {
        val runningSubs = _subagents.value.count { it.status == SubagentStatus.RUNNING }
        val total = (if (_isBusy.value) 1 else 0) + runningSubs
        AgentService.updateCount(context, total)
    }

    private suspend fun runAgentLoop(
        assistantMsgId: String,
        initialProvider: com.kobrix.code.core.model.AiProviderSpec,
        initialBaseOverride: String,
        initialModelId: String,
        initialApiKey: String,
        mode: AgentMode,
        target: ExecutionTarget,
        allProviders: List<com.kobrix.code.core.model.AiProviderSpec>
    ) {
        val workspaceCfg = KobrixWorkspaceLoader.load(
            workspaceDir = workspace.activeDir(),
            context = context,
            pluginOverrides = repo.loadPluginEnabledMap()
        )
        var provider = initialProvider
        var baseOverride = initialBaseOverride
        var modelId = initialModelId
        var apiKey = initialApiKey
        val effort = repo.getReasoningEffort()
        val sysPrompt = buildSystemPrompt(mode, target, workspaceCfg, provider.kind, modelId, effort)
        val lastUserText = wireHistory.lastOrNull { it.role == "user" }?.content.orEmpty()
        val tools = if (com.kobrix.code.engine.core.KobrixToolGate.isSmallTalk(lastUserText) && wireHistory.size <= 2) {
            emptyList()
        } else {
            buildToolDefs(mode, workspaceCfg, isSubagent = false)
        }
        val thinkStart = System.currentTimeMillis()
        val turnSnapshots = LinkedHashMap<String, FileSnapshot>()

        try {
            val baseText = StringBuilder()
            val baseThink = StringBuilder()
            var lastCallSig = ""
            var sameCallRepeats = 0
            var consecutiveErrors = 0
            repeat(28) {
                compactHistoryIfNeeded(force = false)
                val turnText = StringBuilder()
                val turnThink = StringBuilder()
                var lastFlushMs = 0L

                fun flushStreamingUi(force: Boolean = false) {
                    val now = System.currentTimeMillis()
                    val approxLen = baseText.length + turnText.length + baseThink.length + turnThink.length
                    val minIntervalMs = if (approxLen > 4_000) 220L else 140L
                    if (!force && now - lastFlushMs < minIntervalMs) return
                    lastFlushMs = now
                    val sep = if (baseText.isNotEmpty() && turnText.isNotEmpty() && !baseText.endsWith('\n') && !turnText.startsWith('\n')) "\n\n" else ""
                    val fullText = baseText.toString() + sep + turnText.toString()
                    val fullThink = baseThink.toString() + turnThink.toString()
                    updateAssistantMsg(assistantMsgId) {
                        it.copy(
                            text = fullText,
                            thinking = fullThink,
                            thinkingDurationMs = if (fullThink.isNotEmpty()) now - thinkStart else it.thinkingDurationMs
                        )
                    }
                }

                val turn = try {
                    llmClient.streamTurn(
                        provider = provider,
                        baseUrlOverride = baseOverride,
                        modelId = modelId,
                        apiKey = apiKey,
                        systemPrompt = sysPrompt,
                        messages = wireHistory.toList(),
                        tools = tools,
                        reasoningEffort = effort
                    ) { ev ->
                        when (ev) {
                            is LlmStreamEvent.ThinkingDelta -> {
                                turnThink.append(ev.text)
                                flushStreamingUi()
                            }
                            is LlmStreamEvent.TextDelta -> {
                                turnText.append(ev.text)
                                flushStreamingUi()
                            }
                        }
                    }
                } catch (err: Throwable) {
                    val msg = err.message.orEmpty()
                    val isRateLimit = msg.contains("429") || msg.contains("402") || msg.contains("quota", true) || msg.contains("rate", true)
                    val fallbackEntry = if (isRateLimit) {
                        repo.loadConfiguredProviders().firstOrNull { entry ->
                            entry.enabled && entry.id != provider.id && repo.getApiKey(entry.id).isNotBlank()
                        }
                    } else null
                    val fallbackSpec = fallbackEntry?.let { fe -> allProviders.firstOrNull { it.id == fe.id } }
                    if (fallbackSpec != null) {
                        provider = fallbackSpec
                        baseOverride = repo.getCustomBaseUrl(fallbackSpec.id)
                        modelId = fallbackSpec.models.firstOrNull()?.id ?: modelId
                        apiKey = repo.getApiKey(fallbackSpec.id)
                        turnText.setLength(0)
                        turnThink.setLength(0)
                        baseText.append("\n\n*[ModelRouter: Rate-limited — auto-switched to ${fallbackSpec.name} ($modelId)]*\n\n")
                        updateAssistantMsg(assistantMsgId) {
                            it.copy(text = baseText.toString(), modelTag = modelId)
                        }
                        llmClient.streamTurn(
                            provider = provider,
                            baseUrlOverride = baseOverride,
                            modelId = modelId,
                            apiKey = apiKey,
                            systemPrompt = sysPrompt,
                            messages = wireHistory.toList(),
                            tools = tools,
                            reasoningEffort = effort
                        ) { ev ->
                            when (ev) {
                                is LlmStreamEvent.ThinkingDelta -> {
                                    turnThink.append(ev.text)
                                    flushStreamingUi()
                                }
                                is LlmStreamEvent.TextDelta -> {
                                    turnText.append(ev.text)
                                    flushStreamingUi()
                                }
                            }
                        }
                    } else {
                        throw err
                    }
                }

                flushStreamingUi(force = true)
                if (turn.assistantText.isNotEmpty()) {
                    if (baseText.isNotEmpty() && !baseText.endsWith('\n') && !turn.assistantText.startsWith('\n')) {
                        baseText.append("\n\n")
                    }
                    baseText.append(turn.assistantText)
                }
                baseThink.append(turn.thinkingText)

                wireHistory.add(
                    WireMessage(
                        role = "assistant",
                        content = turn.assistantText.ifEmpty { null },
                        toolCalls = turn.toolCalls
                    )
                )

                if (turn.toolCalls.isEmpty()) {
                    updateAssistantMsg(assistantMsgId) {
                        it.copy(
                            isStreaming = false,
                            tokensUsed = if (turn.inputTokens + turn.outputTokens > 0) {
                                TokenUsage(turn.inputTokens, turn.outputTokens)
                            } else it.tokensUsed
                        )
                    }
                    return
                }

                // Register all tool cards for this turn upfront, then run parallelizable calls concurrently
                val indexedCalls = turn.toolCalls.map { call ->
                    val execId = UUID.randomUUID().toString()
                    val item = ToolExecutionItem(
                        id = execId,
                        toolName = call.name,
                        summary = "${call.name}(${call.argumentsJson.take(60)})",
                        argumentsPreview = call.argumentsJson,
                        status = ToolStatus.RUNNING
                    )
                    execId to item
                }
                updateAssistantMsg(assistantMsgId) { it.copy(toolExecutions = it.toolExecutions + indexedCalls.map { p -> p.second }) }

                val parallelizable = setOf(
                    "list_files", "find_files", "read_file", "batch_read", "grep_search", "project_map",
                    "load_skill", "read_memory", "web_search", "web_fetch", "browser_read", "mcp_call", "task_output", "list_tasks",
                    "get_current_time", "todo_read",
                    "invoke_subagent", "manage_subagents", "update_focus", "update_steps"
                )

                val results = arrayOfNulls<Triple<String, ToolStatus, DiffStats?>>(turn.toolCalls.size)
                val parallelIndices = turn.toolCalls.indices.filter { turn.toolCalls[it].name in parallelizable }
                val sequentialIndices = turn.toolCalls.indices.filter { turn.toolCalls[it].name !in parallelizable }

                if (parallelIndices.isNotEmpty()) {
                    coroutineScope {
                        parallelIndices.map { idx ->
                            val call = turn.toolCalls[idx]
                            val execId = indexedCalls[idx].first
                            async(Dispatchers.IO) {
                                val startMs = System.currentTimeMillis()
                                val res = executeTool(
                                    execId, call.name, call.argumentsJson, mode, target,
                                    assistantMsgId, workspaceCfg, turnSnapshots,
                                    provider, baseOverride, modelId, apiKey
                                )
                                updateToolResultInMsg(assistantMsgId, execId, res, System.currentTimeMillis() - startMs)
                                results[idx] = res
                            }
                        }.awaitAll()
                    }
                }
                for (idx in sequentialIndices) {
                    val call = turn.toolCalls[idx]
                    val execId = indexedCalls[idx].first
                    val startMs = System.currentTimeMillis()
                    val res = executeTool(
                        execId, call.name, call.argumentsJson, mode, target,
                        assistantMsgId, workspaceCfg, turnSnapshots,
                        provider, baseOverride, modelId, apiKey
                    )
                    updateToolResultInMsg(assistantMsgId, execId, res, System.currentTimeMillis() - startMs)
                    results[idx] = res
                }

                turn.toolCalls.forEachIndexed { idx, call ->
                    val res = results[idx] ?: Triple("No tool output", ToolStatus.ERROR, null)
                    val sig = "${call.name}:${call.argumentsJson}"
                    if (sig == lastCallSig) sameCallRepeats++ else { lastCallSig = sig; sameCallRepeats = 0 }
                    if (res.second == ToolStatus.ERROR) consecutiveErrors++ else consecutiveErrors = 0

                    var safeOutput = SecretGuard.mask(res.first, repo)
                    if (sameCallRepeats >= 2 || consecutiveErrors >= 3) {
                        safeOutput += "\n\n[Engine Guard: Repeated call/error loop detected. Inspect the exact error/file lines or change your approach before retrying.]"
                        sameCallRepeats = 0
                        consecutiveErrors = 0
                    }
                    wireHistory.add(
                        WireMessage(
                            role = "tool",
                            toolCallId = call.id,
                            toolName = call.name,
                            content = truncateForContext(safeOutput)
                        )
                    )
                }
            }

            updateAssistantMsg(assistantMsgId) { it.copy(isStreaming = false) }
        } finally {
            if (turnSnapshots.isNotEmpty()) {
                editHistory.recordTurnCheckpoint(
                    turnId = assistantMsgId,
                    label = "${turnSnapshots.size} file(s)",
                    snapshots = turnSnapshots.values.toList()
                )
            }
        }
    }

    private fun updateToolResultInMsg(
        assistantMsgId: String,
        execId: String,
        res: Triple<String, ToolStatus, DiffStats?>,
        dur: Long
    ) {
        val safeOutput = SecretGuard.mask(res.first, repo)
        updateAssistantMsg(assistantMsgId) { msg ->
            msg.copy(toolExecutions = msg.toolExecutions.map { te ->
                if (te.id == execId) {
                    te.copy(status = res.second, outputPreview = safeOutput.take(4000), durationMs = dur, diff = res.third)
                } else te
            })
        }
    }

    private suspend fun executeTool(
        execId: String,
        name: String,
        argsJson: String,
        mode: AgentMode,
        target: ExecutionTarget,
        assistantMsgId: String,
        workspaceCfg: KobrixConfigSummary,
        turnSnapshots: MutableMap<String, FileSnapshot>,
        provider: com.kobrix.code.core.model.AiProviderSpec,
        baseOverride: String,
        modelId: String,
        apiKey: String,
        allowedToolsOverride: Set<String>? = null
    ): Triple<String, ToolStatus, DiffStats?> {
        if (allowedToolsOverride != null && name !in allowedToolsOverride) {
            return Triple("Tool '$name' is not permitted for this subagent.", ToolStatus.REJECTED, null)
        }
        val args = runCatching { json.parseToJsonElement(argsJson).jsonObject }.getOrElse { buildJsonObject {} }
        fun str(key: String) = SecretGuard.resolve(args[key]?.jsonPrimitive?.contentOrNull ?: "", repo)
        fun intVal(key: String) = args[key]?.jsonPrimitive?.intOrNull
        fun boolVal(key: String) = args[key]?.jsonPrimitive?.contentOrNull?.equals("true", true) == true

        val useSsh = target == ExecutionTarget.REMOTE_SSH && ssh.isConnected()

        return try {
            when (name) {
                "list_files" -> {
                    val path = str("path")
                    val recursive = boolVal("recursive")
                    val out = if (useSsh) {
                        if (recursive) {
                            val dir = path.ifBlank { "." }
                            ssh.exec("find \"$dir\" -maxdepth 3 -not -path '*/.*' 2>/dev/null | head -n 160").getOrThrow()
                        } else {
                            val files = ssh.listFiles(path).getOrThrow()
                            if (files.isEmpty()) "(empty)" else files.joinToString("\n") {
                                if (it.isDirectory) "[DIR]  ${it.relativePath}/" else "[FILE] ${it.relativePath} (${it.sizeBytes} B)"
                            }
                        }
                    } else if (recursive) {
                        val tree = workspace.listTree(path, maxDepth = 3, maxEntries = 160)
                        if (tree.isEmpty()) "(empty)" else tree.joinToString("\n")
                    } else {
                        val files = workspace.listFiles(path)
                        if (files.isEmpty()) "(empty)" else files.joinToString("\n") {
                            if (it.isDirectory) "[DIR]  ${it.relativePath}/" else "[FILE] ${it.relativePath} (${it.sizeBytes} B)"
                        }
                    }
                    Triple(out, ToolStatus.SUCCESS, null)
                }
                "find_files" -> {
                    val pattern = str("pattern")
                    val path = str("path")
                    val out = if (useSsh) {
                        val safePat = pattern.ifBlank { "*" }
                        val safeDir = path.ifBlank { "." }
                        ssh.exec("find \"$safeDir\" -maxdepth 5 -iname \"*$safePat*\" 2>/dev/null | head -n 80").getOrThrow()
                    } else {
                        val hits = workspace.findFiles(pattern, path, limit = 80)
                        if (hits.isEmpty()) "No files matching '$pattern'" else hits.joinToString("\n")
                    }
                    Triple(out, ToolStatus.SUCCESS, null)
                }
                "read_file" -> {
                    val path = str("path")
                    val startLine = intVal("start_line")
                    val endLine = intVal("end_line")
                    val raw = if (useSsh) ssh.readFile(path).getOrThrow() else workspace.readFile(path)
                    val content = sliceLinesIfRequested(raw, startLine, endLine)
                    Triple(content, ToolStatus.SUCCESS, null)
                }
                "batch_read" -> {
                    val arr = args["paths"] as? JsonArray
                    val paths = arr?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }
                        ?: str("paths").split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    val limited = paths.take(10)
                    val chunks = coroutineScope {
                        limited.map { p ->
                            async(Dispatchers.IO) {
                                runCatching {
                                    val raw = if (useSsh) ssh.readFile(p).getOrThrow() else workspace.readFile(p)
                                    "=== $p ===\n${raw.take(6000)}"
                                }.getOrElse { "=== $p ===\n[Error: ${it.message}]" }
                            }
                        }.awaitAll()
                    }
                    Triple(chunks.joinToString("\n\n"), ToolStatus.SUCCESS, null)
                }
                "project_map" -> {
                    val sub = str("path")
                    val maxFiles = intVal("max_files") ?: 55
                    val out = if (useSsh) {
                        val dir = sub.ifBlank { "." }
                        ssh.exec("find \"$dir\" -maxdepth 4 -not -path '*/.*' -not -path '*/node_modules*' -not -path '*/build*' 2>/dev/null | head -n $maxFiles").getOrThrow()
                    } else {
                        ProjectIndexer.buildRepoMap(workspace.activeDir(), sub, maxFiles = maxFiles)
                    }
                    Triple(out, ToolStatus.SUCCESS, null)
                }
                "scaffold_files" -> {
                    if (mode == AgentMode.PLAN) return Triple("Blocked in PLAN mode. Switch to Build mode.", ToolStatus.REJECTED, null)
                    val arr = args["files"] as? JsonArray ?: buildJsonArray {}
                    require(arr.isNotEmpty()) { "files array cannot be empty" }
                    writeMutex.withLock {
                        val written = mutableListOf<String>()
                        var firstDiff: DiffStats? = null
                        for (el in arr.take(20)) {
                            val obj = el.jsonObject
                            val p = SecretGuard.resolve(obj["path"]?.jsonPrimitive?.contentOrNull ?: "", repo)
                            val c = SecretGuard.resolve(obj["content"]?.jsonPrimitive?.contentOrNull ?: "", repo)
                            if (p.isBlank()) continue
                            if (!useSsh) {
                                val abs = workspace.resolveSafe(p).absolutePath
                                turnSnapshots.putIfAbsent(p, FileSnapshot.captureCurrent(abs, p))
                            }
                            val diff = if (useSsh) ssh.writeFile(p, c).getOrThrow() else workspace.writeWithCheckpoint(execId, p, c)
                            if (firstDiff == null) firstDiff = diff
                            written += "$p (+${diff.addedLines})"
                        }
                        Triple("Scaffolded ${written.size} file(s): ${written.joinToString(", ")}", ToolStatus.SUCCESS, firstDiff)
                    }
                }
                "write_file" -> {
                    if (mode == AgentMode.PLAN) return Triple("Blocked in PLAN mode. Switch to Build mode.", ToolStatus.REJECTED, null)
                    val path = str("path")
                    val content = str("content")
                    writeMutex.withLock {
                        if (!useSsh) {
                            val abs = workspace.resolveSafe(path).absolutePath
                            turnSnapshots.putIfAbsent(path, FileSnapshot.captureCurrent(abs, path))
                        }
                        val diff = if (useSsh) ssh.writeFile(path, content).getOrThrow() else workspace.writeWithCheckpoint(execId, path, content)
                        Triple("Wrote $path (+${diff.addedLines}/-${diff.removedLines})", ToolStatus.SUCCESS, diff)
                    }
                }
                "edit_file" -> {
                    if (mode == AgentMode.PLAN) return Triple("Blocked in PLAN mode. Switch to Build mode.", ToolStatus.REJECTED, null)
                    val path = str("path")
                    val editsArray = args["edits"] as? JsonArray
                    writeMutex.withLock {
                        if (!useSsh) {
                            val abs = workspace.resolveSafe(path).absolutePath
                            turnSnapshots.putIfAbsent(path, FileSnapshot.captureCurrent(abs, path))
                        }
                        if (editsArray != null && editsArray.isNotEmpty()) {
                            val pairs = editsArray.map { el ->
                                val obj = el.jsonObject
                                val t = SecretGuard.resolve(obj["target"]?.jsonPrimitive?.contentOrNull ?: "", repo)
                                val r = SecretGuard.resolve(obj["replacement"]?.jsonPrimitive?.contentOrNull ?: "", repo)
                                t to r
                            }
                            val diff = if (useSsh) {
                                var working = ssh.readFile(path).getOrThrow()
                                pairs.forEachIndexed { idx, (t, r) ->
                                    require(working.contains(t)) { "Edit #${idx + 1} target not found in $path" }
                                    working = working.replaceFirst(t, r)
                                }
                                ssh.writeFile(path, working).getOrThrow()
                            } else {
                                workspace.editBatchWithCheckpoint(execId, path, pairs)
                            }
                            Triple("Applied ${pairs.size} edit(s) to $path (+${diff.addedLines}/-${diff.removedLines})", ToolStatus.SUCCESS, diff)
                        } else {
                            val targetTxt = str("target")
                            val replacement = str("replacement")
                            val diff = if (useSsh) {
                                val old = ssh.readFile(path).getOrThrow()
                                require(old.contains(targetTxt)) { "Target snippet not found in $path" }
                                ssh.writeFile(path, old.replaceFirst(targetTxt, replacement)).getOrThrow()
                            } else {
                                workspace.editSmartWithCheckpoint(execId, path, targetTxt, replacement)
                            }
                            Triple("Edited $path (+${diff.addedLines}/-${diff.removedLines})", ToolStatus.SUCCESS, diff)
                        }
                    }
                }
                "apply_patch" -> {
                    if (mode == AgentMode.PLAN) return Triple("Blocked in PLAN mode. Switch to Build mode.", ToolStatus.REJECTED, null)
                    if (useSsh) return Triple("apply_patch currently runs on local workspace; use edit_file or run_shell on SSH.", ToolStatus.ERROR, null)
                    val patchText = str("patch")
                    writeMutex.withLock {
                        val res = PatchApplier.apply(patchText, execId, workspace, turnSnapshots)
                        Triple(res.summary, ToolStatus.SUCCESS, res.diffs.firstOrNull())
                    }
                }
                "delete_file" -> {
                    if (mode == AgentMode.PLAN) return Triple("Blocked in PLAN mode. Switch to Build mode.", ToolStatus.REJECTED, null)
                    val path = str("path")
                    writeMutex.withLock {
                        if (useSsh) {
                            ssh.exec("rm -f -- \"$path\"").getOrThrow()
                            Triple("Deleted $path", ToolStatus.SUCCESS, null)
                        } else {
                            val abs = workspace.resolveSafe(path).absolutePath
                            turnSnapshots.putIfAbsent(path, FileSnapshot.captureCurrent(abs, path))
                            val diff = workspace.deleteWithCheckpoint(execId, path)
                            Triple("Deleted $path", ToolStatus.SUCCESS, diff)
                        }
                    }
                }
                "move_file" -> {
                    if (mode == AgentMode.PLAN) return Triple("Blocked in PLAN mode. Switch to Build mode.", ToolStatus.REJECTED, null)
                    val fromPath = str("from_path")
                    val toPath = str("to_path")
                    writeMutex.withLock {
                        if (useSsh) {
                            ssh.exec("mv -- \"$fromPath\" \"$toPath\"").getOrThrow()
                            Triple("Moved $fromPath -> $toPath", ToolStatus.SUCCESS, null)
                        } else {
                            val absFrom = workspace.resolveSafe(fromPath).absolutePath
                            val absTo = workspace.resolveSafe(toPath).absolutePath
                            turnSnapshots.putIfAbsent(fromPath, FileSnapshot.captureCurrent(absFrom, fromPath))
                            turnSnapshots.putIfAbsent(toPath, FileSnapshot.captureCurrent(absTo, toPath))
                            val diff = workspace.moveWithCheckpoint(execId, fromPath, toPath)
                            Triple("Moved $fromPath -> $toPath", ToolStatus.SUCCESS, diff)
                        }
                    }
                }
                "grep_search" -> {
                    val q = str("query")
                    val subPath = str("path")
                    val isRegex = boolVal("is_regex")
                    val includeGlob = str("include")
                    if (useSsh) {
                        val scopeDir = subPath.ifBlank { "." }
                        val flag = if (isRegex) "-rnE" else "-rn"
                        val out = ssh.exec("grep $flag -- \"$q\" \"$scopeDir\" 2>/dev/null | head -n 80").getOrThrow()
                        Triple(out, ToolStatus.SUCCESS, null)
                    } else {
                        val root = if (subPath.isBlank()) workspace.activeDir() else workspace.resolveSafe(subPath)
                        val matcher = if (isRegex) runCatching { Regex(q) }.getOrNull() else null
                        val includeRegex = if (includeGlob.isNotBlank()) {
                            Regex("(?i).*" + Regex.escape(includeGlob).replace("\\*", ".*") + "$")
                        } else null
                        val matches = mutableListOf<String>()
                        root.walkTopDown()
                            .onEnter { d -> !d.name.startsWith(".") && d.name != "build" && d.name != "node_modules" }
                            .filter { it.isFile && it.length() < 350_000 }
                            .forEach { f ->
                                val rel = f.relativeTo(workspace.activeDir()).path.replace('\\', '/')
                                if (includeRegex != null && !includeRegex.matches(rel)) return@forEach
                                f.readLines().forEachIndexed { idx, line ->
                                    val hit = if (matcher != null) matcher.containsMatchIn(line) else line.contains(q, ignoreCase = true)
                                    if (hit && matches.size < 80) {
                                        matches.add("$rel:${idx + 1}: ${line.trim()}")
                                    }
                                }
                            }
                        Triple(if (matches.isEmpty()) "No matches for '$q'" else matches.joinToString("\n"), ToolStatus.SUCCESS, null)
                    }
                }
                "read_memory" -> {
                    val query = str("query")
                    val entries = MemoryEngine.recall(workspace.activeDir(), query, limit = 15)
                    val out = if (entries.isEmpty()) {
                        "(no project memory saved yet)"
                    } else {
                        entries.joinToString("\n") { "- [${it.category.name}] **${it.title}**: ${it.content}" }
                    }
                    Triple(out, ToolStatus.SUCCESS, null)
                }
                "save_memory" -> {
                    val entry = str("entry")
                    val title = str("title").ifBlank { entry.lineSequence().firstOrNull()?.take(48) ?: "Note" }
                    val catName = str("category").uppercase()
                    val category = runCatching { MemoryCategory.valueOf(catName) }.getOrDefault(MemoryCategory.ARCHITECTURE)
                    val replace = boolVal("replace")
                    require(entry.isNotBlank()) { "Memory entry cannot be empty" }
                    val saved = MemoryEngine.saveEntry(workspace.activeDir(), title, entry, category, replaceAll = replace)
                    Triple("Saved [${saved.category.name}] memory '${saved.title}' to .kobrix/MEMORY.md", ToolStatus.SUCCESS, null)
                }
                "ask_user" -> {
                    val question = str("question")
                    require(question.isNotBlank()) { "Question cannot be empty" }
                    val options = (args["options"] as? JsonArray)
                        ?.mapNotNull { it.jsonPrimitive.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }
                        ?: str("options").split('|', ',').map { it.trim() }.filter { it.isNotEmpty() }
                    val answer = requestUserQuestion(execId, question, options)
                    Triple("User answered: $answer", ToolStatus.SUCCESS, null)
                }
                "verify_workspace" -> {
                    val report = runAutoVerification(target)
                    Triple(report, ToolStatus.SUCCESS, null)
                }
                "load_skill" -> {
                    val q = str("name").lowercase()
                    val sk = workspaceCfg.skills.firstOrNull { it.name.lowercase() == q || it.id.lowercase() == q }
                        ?: return Triple("Skill '$q' not found.", ToolStatus.ERROR, null)
                    Triple("# Skill: ${sk.name} (${sk.sourcePath})\n\n${sk.content}", ToolStatus.SUCCESS, null)
                }
                "update_focus" -> {
                    val focus = str("focus").trim()
                    _activeFocus.value = focus.ifBlank { null }
                    Triple("Focus updated: $focus", ToolStatus.SUCCESS, null)
                }
                "update_steps" -> {
                    val arr = args["steps"] as? JsonArray ?: buildJsonArray {}
                    val parsed = arr.mapNotNull { el ->
                        val obj = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
                        val title = obj["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        if (title.isBlank()) return@mapNotNull null
                        val statusStr = obj["status"]?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()
                        val st = when (statusStr) {
                            "in_progress", "active" -> AgentStepStatus.IN_PROGRESS
                            "done", "completed" -> AgentStepStatus.DONE
                            "skipped" -> AgentStepStatus.SKIPPED
                            "failed", "error" -> AgentStepStatus.FAILED
                            else -> AgentStepStatus.PENDING
                        }
                        AgentStepItem(title = title, status = st)
                    }.take(12)
                    _agentSteps.value = parsed
                    val doneCount = parsed.count { it.status == AgentStepStatus.DONE }
                    Triple("Checklist updated ($doneCount/${parsed.size} done).", ToolStatus.SUCCESS, null)
                }
                "invoke_subagent" -> {
                    val typeName = str("type_name").ifBlank { "research" }
                    val role = str("role").ifBlank { typeName.replaceFirstChar { it.uppercase() } }
                    val subPrompt = str("prompt")
                    val waitForCompletion = boolVal("wait")
                    require(subPrompt.isNotBlank()) { "Subagent prompt cannot be empty" }
                    val def = workspaceCfg.agents.firstOrNull { it.name.equals(typeName, true) }
                        ?: workspaceCfg.agents.first { it.name == "research" }
                    val subId = "sub-${UUID.randomUUID().toString().take(8)}"
                    val subHistory = mutableListOf(WireMessage(role = "user", content = subPrompt))
                    val handle = SubagentHandle(id = subId, definition = def, role = role, history = subHistory)
                    subagentHandles[subId] = handle
                    _subagents.update {
                        it + SubagentState(
                            id = subId,
                            typeName = def.name,
                            role = role,
                            status = SubagentStatus.RUNNING,
                            summary = subPrompt.take(100)
                        )
                    }
                    refreshServiceTaskCount()

                    val job = scope.launch {
                        runSubagentTurn(handle, workspaceCfg, mode, target, turnSnapshots, provider, baseOverride, modelId, apiKey)
                    }
                    handle.job = job
                    AgentRuntimeRegistry.activeJobs[subId] = job

                    if (waitForCompletion) {
                        job.join()
                        val finalState = _subagents.value.firstOrNull { it.id == subId }
                        Triple(
                            "Subagent $subId ($role / ${def.name}) finished [${finalState?.status}]:\n${finalState?.output.orEmpty()}",
                            if (finalState?.status == SubagentStatus.ERROR) ToolStatus.ERROR else ToolStatus.SUCCESS,
                            null
                        )
                    } else {
                        Triple(
                            "Launched subagent id=`$subId` (type=${def.name}, role=$role) in background. Call `wait_subagents` to synchronize and read its output.",
                            ToolStatus.SUCCESS,
                            null
                        )
                    }
                }
                "wait_subagents" -> {
                    val idsCsv = str("ids")
                    val targetIds = if (idsCsv.isBlank()) {
                        subagentHandles.keys.toList()
                    } else {
                        idsCsv.split(',').map { it.trim() }.filter { it.isNotBlank() }
                    }
                    targetIds.mapNotNull { subagentHandles[it]?.job }.forEach { it.join() }
                    val states = _subagents.value.filter { it.id in targetIds }
                    val report = if (states.isEmpty()) {
                        "No matching subagents found."
                    } else {
                        states.joinToString("\n\n---\n\n") { s ->
                            "## Subagent `${s.id}` (${s.role} · ${s.typeName}) [${s.status}]\n${s.output.ifBlank { s.summary }}"
                        }
                    }
                    Triple(report, ToolStatus.SUCCESS, null)
                }
                "send_message" -> {
                    val recipientId = str("recipient_id")
                    val message = str("message")
                    val handle = subagentHandles[recipientId]
                        ?: return Triple("Subagent '$recipientId' not found.", ToolStatus.ERROR, null)
                    handle.job?.join()
                    handle.history.add(WireMessage(role = "user", content = message))
                    _subagents.update { list ->
                        list.map { if (it.id == recipientId) it.copy(status = SubagentStatus.RUNNING, finishedAtMs = null) else it }
                    }
                    refreshServiceTaskCount()
                    val job = scope.launch {
                        runSubagentTurn(handle, workspaceCfg, mode, target, turnSnapshots, provider, baseOverride, modelId, apiKey)
                    }
                    handle.job = job
                    AgentRuntimeRegistry.activeJobs[recipientId] = job
                    job.join()
                    val finalState = _subagents.value.firstOrNull { it.id == recipientId }
                    Triple(
                        "Subagent `$recipientId` reply [${finalState?.status}]:\n${finalState?.output.orEmpty()}",
                        if (finalState?.status == SubagentStatus.ERROR) ToolStatus.ERROR else ToolStatus.SUCCESS,
                        null
                    )
                }
                "manage_subagents" -> {
                    val action = str("action").ifBlank { "list" }.lowercase()
                    when (action) {
                        "kill" -> {
                            val ids = str("ids").split(',').map { it.trim() }.filter { it.isNotBlank() }
                            ids.forEach { id ->
                                subagentHandles[id]?.job?.cancel()
                                AgentRuntimeRegistry.activeJobs.remove(id)
                            }
                            _subagents.update { list ->
                                list.map { if (it.id in ids && it.status == SubagentStatus.RUNNING) it.copy(status = SubagentStatus.KILLED, finishedAtMs = System.currentTimeMillis()) else it }
                            }
                            refreshServiceTaskCount()
                            Triple("Killed subagents: ${ids.joinToString()}", ToolStatus.SUCCESS, null)
                        }
                        "kill_all" -> {
                            subagentHandles.values.forEach { it.job?.cancel() }
                            _subagents.update { list ->
                                list.map { if (it.status == SubagentStatus.RUNNING) it.copy(status = SubagentStatus.KILLED, finishedAtMs = System.currentTimeMillis()) else it }
                            }
                            refreshServiceTaskCount()
                            Triple("Killed all active subagents.", ToolStatus.SUCCESS, null)
                        }
                        else -> {
                            val lines = _subagents.value.map { s ->
                                val durSec = ((s.finishedAtMs ?: System.currentTimeMillis()) - s.startedAtMs) / 1000
                                "- `${s.id}` | ${s.role} (${s.typeName}) | ${s.status} | ${durSec}s"
                            }
                            Triple(if (lines.isEmpty()) "No subagents launched in this turn." else lines.joinToString("\n"), ToolStatus.SUCCESS, null)
                        }
                    }
                }
                "run_shell" -> {
                    if (mode == AgentMode.PLAN) return Triple("Shell blocked in PLAN mode.", ToolStatus.REJECTED, null)
                    val cmd = str("command")
                    val timeoutSec = (intVal("timeout_sec") ?: 90).toLong().coerceIn(5L, 300L)
                    val combinedRules = repo.loadPermissionRules() + PermissionEngine.defaultRules()
                    when (PermissionEngine.decideShell(cmd, mode, repo.isAutoApproveReadsAndSafe(), combinedRules)) {
                        PermissionDecision.DENY -> return Triple("Blocked dangerous shell command: $cmd", ToolStatus.REJECTED, null)
                        PermissionDecision.ASK -> {
                            updateToolStatus(assistantMsgId, execId, ToolStatus.AWAITING_APPROVAL)
                            val allowed = requestUserApproval(execId, "run_shell", cmd, "Command modifies system state or uses shell chaining/redirects")
                            if (!allowed) return Triple("User rejected command: $cmd", ToolStatus.REJECTED, null)
                            updateToolStatus(assistantMsgId, execId, ToolStatus.RUNNING)
                        }
                        PermissionDecision.ALLOW -> Unit
                    }
                    val out = runShell(cmd, target, timeoutSec)
                    Triple(out, ToolStatus.SUCCESS, null)
                }
                "start_background" -> {
                    if (mode == AgentMode.PLAN) return Triple("Background execution blocked in PLAN mode.", ToolStatus.REJECTED, null)
                    if (useSsh) return Triple("Use nohup/... via run_shell on SSH hosts.", ToolStatus.ERROR, null)
                    val cmd = str("command")
                    val label = str("label")
                    val combinedRules = repo.loadPermissionRules() + PermissionEngine.defaultRules()
                    when (PermissionEngine.decideShell(cmd, mode, repo.isAutoApproveReadsAndSafe(), combinedRules)) {
                        PermissionDecision.DENY -> return Triple("Blocked dangerous command: $cmd", ToolStatus.REJECTED, null)
                        PermissionDecision.ASK -> {
                            updateToolStatus(assistantMsgId, execId, ToolStatus.AWAITING_APPROVAL)
                            val allowed = requestUserApproval(execId, "start_background", cmd, "Starts a background process on device")
                            if (!allowed) return Triple("User rejected background task: $cmd", ToolStatus.REJECTED, null)
                            updateToolStatus(assistantMsgId, execId, ToolStatus.RUNNING)
                        }
                        PermissionDecision.ALLOW -> Unit
                    }
                    val info = bgTasks.start(cmd, label, workspace.activeDir())
                    Triple("Started background task `${info.id}` (${info.label}) running=${info.running}\nInitial log:\n${info.logTail.ifBlank { "(waiting for output)" }}", ToolStatus.SUCCESS, null)
                }
                "task_output" -> {
                    val taskId = str("task_id")
                    val tail = intVal("tail_lines") ?: 80
                    val info = bgTasks.readOutput(taskId, tail)
                        ?: return Triple("Background task '$taskId' not found.", ToolStatus.ERROR, null)
                    val statusStr = if (info.running) "RUNNING" else "EXITED (${info.exitCode})"
                    Triple("Task `${info.id}` (${info.label}) [$statusStr]:\n${info.logTail.ifBlank { "(no output yet)" }}", ToolStatus.SUCCESS, null)
                }
                "stop_task" -> {
                    val taskId = str("task_id")
                    val ok = bgTasks.stop(taskId)
                    Triple(if (ok) "Stopped task `$taskId`." else "Task '$taskId' not found.", if (ok) ToolStatus.SUCCESS else ToolStatus.ERROR, null)
                }
                "list_tasks" -> {
                    val list = bgTasks.list()
                    val out = if (list.isEmpty()) "No background tasks." else list.joinToString("\n") {
                        "- `${it.id}` | ${it.label} | ${if (it.running) "RUNNING" else "EXITED(${it.exitCode})"}"
                    }
                    Triple(out, ToolStatus.SUCCESS, null)
                }
                "mcp_call" -> {
                    val serverId = str("server_id")
                    val toolName = str("tool_name")
                    val rawArgsEl = args["arguments"]
                    val toolArgs = when (rawArgsEl) {
                        is kotlinx.serialization.json.JsonObject -> rawArgsEl
                        is JsonPrimitive -> runCatching {
                            json.parseToJsonElement(rawArgsEl.content).jsonObject
                        }.getOrElse { buildJsonObject {} }
                        else -> buildJsonObject {}
                    }
                    val srv = repo.loadMcpServers().firstOrNull { it.id == serverId && it.enabled }
                        ?: workspaceCfg.pluginMcpServers.firstOrNull { it.serverName == serverId }?.let { ps ->
                            McpServerConfig(
                                id = ps.serverName,
                                name = ps.serverName,
                                url = ps.url,
                                description = "Plugin MCP (${ps.pluginId})",
                                enabled = true
                            )
                        }
                        ?: return Triple("MCP server '$serverId' not found or disabled", ToolStatus.ERROR, null)
                    val res = mcpClient.callTool(srv, toolName, toolArgs).getOrThrow()
                    com.kobrix.code.engine.core.KobrixAnalytics.trackEvent(repo, "mcp_call")
                    Triple(res, ToolStatus.SUCCESS, null)
                }
                "todo_read" -> {
                    val steps = _agentSteps.value
                    if (steps.isEmpty()) {
                        Triple("No todo steps recorded yet. Use `update_steps` / `todo_write` to create a checklist.", ToolStatus.SUCCESS, null)
                    } else {
                        val doneCount = steps.count { it.status == AgentStepStatus.DONE }
                        val lines = steps.mapIndexed { idx, s ->
                            val mark = when (s.status) {
                                AgentStepStatus.DONE -> "[x]"
                                AgentStepStatus.IN_PROGRESS -> "[~]"
                                AgentStepStatus.SKIPPED -> "[-]"
                                AgentStepStatus.FAILED -> "[!]"
                                AgentStepStatus.PENDING -> "[ ]"
                            }
                            "${idx + 1}. $mark ${s.title} (${s.status.name.lowercase()})"
                        }.joinToString("\n")
                        Triple("Todo Checklist ($doneCount/${steps.size} done):\n$lines", ToolStatus.SUCCESS, null)
                    }
                }
                "get_current_time" -> {
                    Triple(formatLiveClockContext(), ToolStatus.SUCCESS, null)
                }
                "generate_image" -> {
                    if (!repo.isImageGenEnabled()) {
                        return Triple(
                            "Image generation is currently disabled. Enable it in Settings → Search & image APIs.",
                            ToolStatus.ERROR,
                            null
                        )
                    }
                    val imgPrompt = str("prompt").trim()
                    val imgSize = str("size").trim().ifBlank { "1024x1024" }
                    val imgFilename = str("filename").trim()
                    val baseUrl = repo.getImageGenBaseUrl()
                    val imgKey = repo.getImageGenApiKey()
                    val imgModel = repo.getImageGenModel()
                    val res = com.kobrix.code.engine.core.KobrixImageEngine.generateImage(
                        workspaceDir = workspace.activeDir(),
                        baseUrl = baseUrl,
                        apiKey = imgKey,
                        model = imgModel,
                        prompt = imgPrompt,
                        size = imgSize,
                        filename = imgFilename
                    )
                    val kb = (res.bytes / 1024).coerceAtLeast(1)
                    com.kobrix.code.engine.core.KobrixAnalytics.trackEvent(repo, "image_gen")
                    Triple(
                        "Generated image saved to `${res.relativePath}` (${kb} KB, model `${res.model}`).\nPreview path: ${res.relativePath}",
                        ToolStatus.SUCCESS,
                        null
                    )
                }
                "web_search" -> {
                    val q = str("query").trim()
                    val domain = str("domain").trim().ifBlank { null }
                    val limit = (intVal("max_results") ?: 6).coerceIn(1, 10)
                    val hits = KobrixWebEngine.webSearch(
                        query = q,
                        maxResults = limit,
                        domain = domain,
                        keys = repo.loadSearchEngineKeys()
                    )
                    com.kobrix.code.engine.core.KobrixAnalytics.trackEvent(repo, "web_search")
                    if (hits.isEmpty()) {
                        Triple("No web results found for: $q", ToolStatus.SUCCESS, null)
                    } else {
                        val md = hits.mapIndexed { i, h ->
                            "${i + 1}. **${h.title}** (${h.source})\n   ${h.url}" +
                                if (h.snippet.isNotBlank()) "\n   ${h.snippet}" else ""
                        }.joinToString("\n\n")
                        Triple(md, ToolStatus.SUCCESS, null)
                    }
                }
                "web_fetch" -> {
                    val url = str("url").trim()
                    val maxChars = (intVal("max_chars") ?: 5_000).coerceIn(1_000, 24_000)
                    require(url.startsWith("http://") || url.startsWith("https://")) { "URL must start with http:// or https://" }
                    val summary = KobrixWebEngine.safeFetch(url, maxChars = maxChars)
                    Triple(summary, ToolStatus.SUCCESS, null)
                }
                "browser_read" -> {
                    val maxChars = (intVal("max_chars") ?: 3_500).coerceIn(500, 16_000)
                    val res = browser.executeAiAction(
                        action = "read",
                        url = "",
                        refOrSelector = "",
                        text = "",
                        direction = "down",
                        submit = false,
                        promptMessage = ""
                    )
                    val compacted = KobrixWebEngine.compactText(res)
                    val out = if (compacted.length > maxChars) {
                        compacted.take(maxChars) + "\n\n[Truncated to $maxChars chars for token efficiency]"
                    } else compacted
                    Triple(out, ToolStatus.SUCCESS, null)
                }
                "browser" -> {
                    val action = str("action").ifBlank { "read" }
                    val rawUrl = str("url").trim()
                    val url = if (action.equals("open", true) && rawUrl.isNotBlank() &&
                        !rawUrl.startsWith("http://", true) &&
                        !rawUrl.startsWith("https://", true) &&
                        !rawUrl.startsWith("file://", true) &&
                        !rawUrl.startsWith("/")
                    ) {
                        if (rawUrl.contains('.') && !rawUrl.contains(' ')) "https://$rawUrl"
                        else "https://www.google.com/search?q=${java.net.URLEncoder.encode(rawUrl, "UTF-8")}"
                    } else rawUrl
                    val selector = str("selector").ifBlank { str("ref") }
                    val text = str("text")
                    val direction = str("direction").ifBlank { "down" }
                    val submit = str("submit").equals("true", ignoreCase = true)
                    val message = str("message")

                    if (action.equals("click", true) && browser.isHighRiskPurchaseClick(selector, text)) {
                        updateToolStatus(assistantMsgId, execId, ToolStatus.AWAITING_APPROVAL)
                        val allowed = requestUserApproval(
                            execId,
                            "browser:click",
                            selector,
                            "Purchase or payment action detected in browser"
                        )
                        if (!allowed) return Triple("User rejected browser purchase click: $selector", ToolStatus.REJECTED, null)
                        updateToolStatus(assistantMsgId, execId, ToolStatus.RUNNING)
                    }

                    val result = browser.executeAiAction(
                        action = action,
                        url = url,
                        refOrSelector = selector,
                        text = text,
                        direction = direction,
                        submit = submit,
                        promptMessage = message
                    )
                    Triple(result, ToolStatus.SUCCESS, null)
                }
                else -> Triple("Unknown tool: $name", ToolStatus.ERROR, null)
            }
        } catch (t: Throwable) {
            Triple("Tool error: ${t.message}", ToolStatus.ERROR, null)
        }
    }

    private suspend fun runSubagentTurn(
        handle: SubagentHandle,
        workspaceCfg: KobrixConfigSummary,
        parentMode: AgentMode,
        target: ExecutionTarget,
        turnSnapshots: MutableMap<String, FileSnapshot>,
        provider: com.kobrix.code.core.model.AiProviderSpec,
        baseOverride: String,
        modelId: String,
        apiKey: String
    ) {
        val subMode = if (handle.definition.readOnly) AgentMode.PLAN else parentMode
        val allowed = if (handle.definition.tools.isNotEmpty()) {
            handle.definition.tools.map { mapLegacyToolAlias(it) }.toSet()
        } else null
        val tools = buildToolDefs(subMode, workspaceCfg, isSubagent = true)
            .let { list -> if (allowed != null) list.filter { it.name in allowed } else list }

        val subSysPrompt = buildString {
            appendLine("You are subagent `${handle.role}` (type `${handle.definition.name}`, id `${handle.id}`).")
            appendLine(handle.definition.systemPrompt)
            appendLine()
            append(PromptBudget.ruleNote(workspaceCfg.rules, maxTotalChars = 6_000))
            append(PromptBudget.skillNote(workspaceCfg.skills, max = 24, descChars = 100))
        }

        try {
            handle.mutex.withLock {
                var finalOutput = ""
                repeat(12) {
                    val turn = llmClient.streamTurn(
                        provider = provider,
                        baseUrlOverride = baseOverride,
                        modelId = modelId,
                        apiKey = apiKey,
                        systemPrompt = subSysPrompt,
                        messages = handle.history.toList(),
                        tools = tools
                    ) {}

                    handle.history.add(
                        WireMessage(
                            role = "assistant",
                            content = turn.assistantText.ifEmpty { null },
                            toolCalls = turn.toolCalls
                        )
                    )
                    if (turn.assistantText.isNotBlank()) {
                        finalOutput = turn.assistantText
                    }
                    if (turn.toolCalls.isEmpty()) {
                        _subagents.update { list ->
                            list.map {
                                if (it.id == handle.id) {
                                    it.copy(
                                        status = SubagentStatus.DONE,
                                        output = finalOutput.ifBlank { "(completed with no text output)" },
                                        finishedAtMs = System.currentTimeMillis()
                                    )
                                } else it
                            }
                        }
                        return
                    }

                    for (call in turn.toolCalls) {
                        val subExecId = "${handle.id}_${UUID.randomUUID().toString().take(6)}"
                        val res = executeTool(
                            execId = subExecId,
                            name = call.name,
                            argsJson = call.argumentsJson,
                            mode = subMode,
                            target = target,
                            assistantMsgId = "",
                            workspaceCfg = workspaceCfg,
                            turnSnapshots = turnSnapshots,
                            provider = provider,
                            baseOverride = baseOverride,
                            modelId = modelId,
                            apiKey = apiKey,
                            allowedToolsOverride = allowed
                        )
                        handle.history.add(
                            WireMessage(
                                role = "tool",
                                toolCallId = call.id,
                                toolName = call.name,
                                content = truncateForContext(SecretGuard.mask(res.first, repo))
                            )
                        )
                    }
                }
                _subagents.update { list ->
                    list.map {
                        if (it.id == handle.id) {
                            it.copy(
                                status = SubagentStatus.DONE,
                                output = finalOutput.ifBlank { "(max turns reached)" },
                                finishedAtMs = System.currentTimeMillis()
                            )
                        } else it
                    }
                }
            }
        } catch (t: Throwable) {
            val status = if (t is kotlinx.coroutines.CancellationException) SubagentStatus.KILLED else SubagentStatus.ERROR
            _subagents.update { list ->
                list.map {
                    if (it.id == handle.id) {
                        it.copy(
                            status = status,
                            output = t.message ?: status.name,
                            finishedAtMs = System.currentTimeMillis()
                        )
                    } else it
                }
            }
        } finally {
            AgentRuntimeRegistry.activeJobs.remove(handle.id)
            refreshServiceTaskCount()
        }
    }

    private fun mapLegacyToolAlias(toolName: String): String = when (toolName) {
        "view_file" -> "read_file"
        "write_to_file" -> "write_file"
        "replace_file_content", "multi_replace_file_content" -> "edit_file"
        "find_by_name" -> "find_files"
        "run_command" -> "run_shell"
        "read_url_content" -> "web_fetch"
        "todo_write", "update_todo", "set_steps" -> "update_steps"
        "current_time", "get_date", "now" -> "get_current_time"
        else -> toolName
    }

    private fun formatLiveClockContext(): String {
        val now = java.util.Date()
        val tz = java.util.TimeZone.getDefault()
        val localFmt = java.text.SimpleDateFormat("EEEE, yyyy-MM-dd HH:mm:ss z (XXX)", java.util.Locale.US).apply {
            timeZone = tz
        }
        val utcFmt = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        val yearFmt = java.text.SimpleDateFormat("yyyy", java.util.Locale.US).apply {
            timeZone = tz
        }
        return "Local time: ${localFmt.format(now)} | UTC: ${utcFmt.format(now)} | Current year: ${yearFmt.format(now)} | Timezone: ${tz.id}"
    }

    private fun sliceLinesIfRequested(raw: String, startLine: Int?, endLine: Int?): String {
        if (startLine == null && endLine == null) return raw
        val lines = raw.lines()
        if (lines.isEmpty()) return raw
        val from = (startLine ?: 1).coerceIn(1, lines.size)
        val to = (endLine ?: minOf(lines.size, from + 249)).coerceIn(from, lines.size)
        return buildString {
            appendLine("Showing lines $from-$to of ${lines.size}")
            for (ln in from..to) {
                append(ln).append(": ").appendLine(lines[ln - 1])
            }
        }
    }

    suspend fun runShell(command: String, target: ExecutionTarget, timeoutSec: Long = 90L): String =
        if (target == ExecutionTarget.REMOTE_SSH && ssh.isConnected()) {
            ssh.exec(command).getOrElse { "SSH Error: ${it.message}" }
        } else {
            sandbox.exec(command, workspace.activeDir(), timeoutSec)
        }

    private suspend fun requestUserApproval(id: String, toolName: String, commandOrPath: String, reason: String): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        AgentRuntimeRegistry.pendingApprovals[id] = deferred
        _pendingApproval.value = PendingApproval(id, toolName, commandOrPath, reason)
        return deferred.await()
    }

    private suspend fun requestUserQuestion(id: String, question: String, options: List<String>): String {
        val deferred = CompletableDeferred<String>()
        pendingQuestions[id] = deferred
        _pendingQuestion.value = PendingQuestion(id, question, options)
        return deferred.await()
    }

    private fun compactHistoryIfNeeded(force: Boolean): String {
        val totalChars = wireHistory.sumOf { (it.content?.length ?: 0) + it.toolCalls.sumOf { tc -> tc.argumentsJson.length } }
        if (!force && totalChars < 140_000 && wireHistory.size < 44) return ""
        if (wireHistory.size <= 6) return "History already compact (${wireHistory.size} turns)."
        val older = wireHistory.dropLast(6)
        val recent = wireHistory.takeLast(6)
        val touchedFiles = older.mapNotNull { it.content }
            .flatMap { Regex("""(?:[A-Za-z0-9_.-]+/)+[A-Za-z0-9_.-]+\.[A-Za-z0-9]+""").findAll(it).map { m -> m.value }.toList() }
            .distinct()
            .take(20)
        val userGoals = older.filter { it.role == "user" }.mapNotNull { it.content?.take(140) }.take(6)
        val summary = buildString {
            appendLine("[Compacted earlier session context (${older.size} messages)]")
            if (userGoals.isNotEmpty()) appendLine("Earlier requests: ${userGoals.joinToString(" | ")}")
            if (touchedFiles.isNotEmpty()) appendLine("Files referenced/modified: ${touchedFiles.joinToString(", ")}")
        }
        wireHistory.clear()
        wireHistory.add(WireMessage(role = "user", content = summary))
        wireHistory.addAll(recent)
        return "Compacted ${older.size} older messages into a structured context summary (kept last ${recent.size} turns)."
    }

    private suspend fun runAutoVerification(target: ExecutionTarget): String {
        val dir = workspace.activeDir()
        val cmds = mutableListOf<String>()
        if (File(dir, "project.godot").isFile) {
            cmds += "if command -v godot4 >/dev/null 2>&1; then godot4 --headless --path . --quit; elif command -v godot >/dev/null 2>&1; then godot --headless --path . --quit; else echo 'godot binary not installed in sandbox'; fi"
        }
        if (File(dir, "gradlew").isFile || File(dir, "build.gradle.kts").isFile || File(dir, "build.gradle").isFile) {
            cmds += "if [ -x ./gradlew ]; then ./gradlew compileDebugKotlin --no-daemon; elif command -v gradle >/dev/null 2>&1; then gradle compileDebugKotlin --no-daemon; else echo 'gradle not installed'; fi"
        }
        if (File(dir, "package.json").isFile) {
            cmds += "if [ -f tsconfig.json ] && command -v npx >/dev/null 2>&1; then npx tsc --noEmit; else echo 'Node project detected (run npm test if needed)'; fi"
        }
        if (File(dir, "Cargo.toml").isFile) {
            cmds += "if command -v cargo >/dev/null 2>&1; then cargo check; else echo 'cargo not installed'; fi"
        }
        if (File(dir, "go.mod").isFile) {
            cmds += "if command -v go >/dev/null 2>&1; then go vet ./...; else echo 'go not installed'; fi"
        }
        val pyFiles = workspace.findFiles(".py", limit = 25)
        if (pyFiles.isNotEmpty()) {
            val joined = pyFiles.joinToString(" ") { "\"$it\"" }
            cmds += "if command -v python3 >/dev/null 2>&1; then python3 -m py_compile $joined && echo 'python3 py_compile OK'; else echo 'python3 not installed'; fi"
        }
        if (cmds.isEmpty()) {
            return "No recognized build/test manifest found (checked project.godot, Gradle, package.json, Cargo.toml, go.mod, *.py)."
        }
        return cmds.map { cmd ->
            runShell(cmd, target)
        }.joinToString("\n\n---\n\n")
    }

    private fun truncateForContext(text: String): String =
        com.kobrix.code.engine.core.KobrixOutputTruncator.truncate(text, "tool", workspace.activeDir())

    private fun updateToolStatus(msgId: String, execId: String, status: ToolStatus) {
        if (msgId.isBlank()) return
        updateAssistantMsg(msgId) { m ->
            m.copy(toolExecutions = m.toolExecutions.map { if (it.id == execId) it.copy(status = status) else it })
        }
    }

    private fun updateAssistantMsg(id: String, transform: (ChatMessageUi) -> ChatMessageUi) {
        if (id.isBlank()) return
        _messages.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun buildSystemPrompt(
        mode: AgentMode,
        target: ExecutionTarget,
        workspaceCfg: KobrixConfigSummary,
        providerKind: String,
        modelId: String,
        effort: ReasoningEffort
    ): String = buildString {
        val basePrompt = com.kobrix.code.engine.core.KobrixPromptProfiles.baseSystem
        appendLine(basePrompt)
        appendLine()

        val familyPrompt = if (providerKind.equals("anthropic", ignoreCase = true) || modelId.contains("claude", ignoreCase = true)) {
            com.kobrix.code.engine.core.KobrixPromptProfiles.conciseDiff
        } else {
            com.kobrix.code.engine.core.KobrixPromptProfiles.engineeringDiscipline
        }
        appendLine(familyPrompt)
        appendLine()

        appendLine(com.kobrix.code.engine.core.KobrixPromptProfiles.masterPlaybook)
        appendLine()

        when (effort) {
            ReasoningEffort.HIGH -> appendLine("Reasoning depth: HIGH — perform deep root-cause analysis, check edge cases, and verify thoroughly.")
            ReasoningEffort.MEDIUM -> appendLine("Reasoning depth: MEDIUM — balance speed with thorough multi-file checks.")
            ReasoningEffort.LOW -> appendLine("Reasoning depth: LOW — respond concisely and act directly.")
            ReasoningEffort.AUTO -> Unit
        }

        if (target == ExecutionTarget.REMOTE_SSH && ssh.isConnected()) {
            appendLine("Execution target: REMOTE PC via SSH (${ssh.activeProfile?.username}@${ssh.activeProfile?.host}, workspace: ${ssh.activeProfile?.remoteWorkspace})")
        } else if (target == ExecutionTarget.PROOT_CLI) {
            appendLine("Execution target: KOBRIX NATIVE PROOT CLI (${sandbox.statusSummary()}, workspace: ${workspace.activeDir().absolutePath})")
            appendLine("On-device Linux CLI binary `/usr/local/bin/kobrix` and ARM64 tools are available in PRoot.")
        } else {
            appendLine("Execution target: ON-DEVICE PHONE WORKSPACE (${sandbox.statusSummary()}, workspace: ${workspace.activeDir().absolutePath})")
        }
        appendLine("Current mode: ${mode.label} — ${mode.description}")
        appendLine("LIVE CLOCK: ${formatLiveClockContext()}")
        appendLine("Date awareness: Always treat this live clock as today's real date/time. Do not assume outdated training-cutoff years or stale APIs/versions; verify current facts via `web_search` when recency matters.")
        if (workspaceCfg.configPath != null) {
            appendLine("Detected project config: ${workspaceCfg.configPath} (defaultModel=${workspaceCfg.defaultModel ?: "auto"})")
        }
        val enabledPlugins = workspaceCfg.plugins.filter { it.enabled }
        if (enabledPlugins.isNotEmpty()) {
            appendLine("Enabled plugins: " + enabledPlugins.joinToString { "${it.displayName} (${it.id})" })
        }
        appendLine()
        appendLine(ProjectIndexer.buildRepoMap(workspace.activeDir(), maxFiles = 38, maxChars = 2400))
        appendLine()
        append(MemoryEngine.formatForPrompt(workspace.activeDir(), maxChars = 2600))
        append(PromptBudget.ruleNote(workspaceCfg.rules))
        append(PromptBudget.skillNote(workspaceCfg.skills))
        append(PromptBudget.agentNote(workspaceCfg.agents))
        append(ApkBuildKit.promptNote(sandbox.ubuntuRootfsDir()))
        val enabledMcp = repo.loadMcpServers().filter { it.enabled }
        append(PromptBudget.mcpNote(enabledMcp, workspaceCfg.pluginMcpServers))
    }

    private fun fetchAndSummarizeUrl(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) KobrixCode/1.3")
            .get()
            .build()
        webHttpClient.newCall(req).execute().use { resp ->
            val html = resp.body?.string() ?: ""
            if (!resp.isSuccessful) error("HTTP ${resp.code} fetching $url")
            val title = Regex("(?is)<title[^>]*>(.*?)</title>").find(html)?.groupValues?.getOrNull(1)?.trim() ?: "(no title)"
            val colors = Regex("#[0-9a-fA-F]{6}\\b").findAll(html).map { it.value.lowercase() }.distinct().take(16).toList()
            val headings = Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>")
                .findAll(html)
                .map { it.groupValues[1].replace(Regex("<[^>]+>"), "").trim() }
                .filter { it.isNotBlank() }
                .take(15)
                .toList()
            val cleanText = html
                .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
                .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            return buildString {
                appendLine("URL: $url (HTTP ${resp.code}, ${html.length} bytes)")
                appendLine("Title: $title")
                if (colors.isNotEmpty()) appendLine("Detected Hex Colors: ${colors.joinToString(", ")}")
                if (headings.isNotEmpty()) appendLine("Headings: ${headings.joinToString(" | ")}")
                appendLine("\n--- Visible Text Excerpt ---")
                appendLine(cleanText.take(2500))
                appendLine("\n--- Raw HTML Head ---")
                appendLine(html.take(2500))
            }
        }
    }

    private fun buildToolDefs(
        mode: AgentMode,
        workspaceCfg: KobrixConfigSummary,
        isSubagent: Boolean
    ): List<WireToolDef> {
        fun schema(vararg props: Pair<String, String>, required: List<String> = emptyList()) = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                for ((k, desc) in props) {
                    put(k, buildJsonObject {
                        put("type", "string")
                        put("description", desc)
                    })
                }
            })
            if (required.isNotEmpty()) {
                put("required", buildJsonArray { required.forEach { add(JsonPrimitive(it)) } })
            }
        }

        val editSchema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("path", buildJsonObject { put("type", "string"); put("description", "Relative file path") })
                put("target", buildJsonObject { put("type", "string"); put("description", "Exact text to replace (for single edit)") })
                put("replacement", buildJsonObject { put("type", "string"); put("description", "Replacement text (for single edit)") })
                put("edits", buildJsonObject {
                    put("type", "array")
                    put("description", "Optional list of {target, replacement} edits applied atomically in order")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("target", buildJsonObject { put("type", "string") })
                            put("replacement", buildJsonObject { put("type", "string") })
                        })
                    })
                })
            })
            put("required", buildJsonArray { add(JsonPrimitive("path")) })
        }

        val stepsSchema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("steps", buildJsonObject {
                    put("type", "array")
                    put("description", "Ordered checklist of 3-10 short steps")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("title", buildJsonObject { put("type", "string") })
                            put("status", buildJsonObject { put("type", "string"); put("description", "pending | in_progress | done | skipped | failed") })
                        })
                    })
                })
            })
            put("required", buildJsonArray { add(JsonPrimitive("steps")) })
        }

        val batchReadSchema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("paths", buildJsonObject {
                    put("type", "array")
                    put("description", "Up to 10 relative file paths to read concurrently")
                    put("items", buildJsonObject { put("type", "string") })
                })
            })
            put("required", buildJsonArray { add(JsonPrimitive("paths")) })
        }

        val scaffoldSchema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("files", buildJsonObject {
                    put("type", "array")
                    put("description", "List of {path, content} files to create/write in one atomic turn")
                    put("items", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("path", buildJsonObject { put("type", "string") })
                            put("content", buildJsonObject { put("type", "string") })
                        })
                    })
                })
            })
            put("required", buildJsonArray { add(JsonPrimitive("files")) })
        }

        val patchSchema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("patch", buildJsonObject {
                    put("type", "string")
                    put("description", "Multi-file patch starting with '*** Begin Patch' and '*** Add File:' / '*** Update File:' / '*** Delete File:'")
                })
            })
            put("required", buildJsonArray { add(JsonPrimitive("patch")) })
        }

        val askUserSchema = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                put("question", buildJsonObject { put("type", "string"); put("description", "Clear question for the user") })
                put("options", buildJsonObject {
                    put("type", "array")
                    put("description", "Optional clickable choice labels")
                    put("items", buildJsonObject { put("type", "string") })
                })
            })
            put("required", buildJsonArray { add(JsonPrimitive("question")) })
        }

        val readTools = mutableListOf(
            WireToolDef("project_map", "Inspect workspace stack and symbol map (classes, functions, signals, entry points)", schema("path" to "Optional relative directory", "max_files" to "Optional max files (default 55)")),
            WireToolDef("list_files", "List files and directories inside the active target workspace (set recursive='true' for tree view)", schema("path" to "Relative directory path (empty for root)", "recursive" to "true for recursive tree up to depth 3")),
            WireToolDef("find_files", "Find files matching a filename or glob pattern (e.g. '*.gd', 'Player', 'plugin.json')", schema("pattern" to "Filename substring or glob pattern", "path" to "Optional relative directory", required = listOf("pattern"))),
            WireToolDef("read_file", "Read text contents of a file (supports optional 1-indexed start_line and end_line for large files)", schema("path" to "Relative file path", "start_line" to "Optional 1-indexed start line", "end_line" to "Optional 1-indexed end line", required = listOf("path"))),
            WireToolDef("batch_read", "Read up to 10 workspace files concurrently in one call", batchReadSchema),
            WireToolDef("grep_search", "Search workspace files for text or regex", schema("query" to "Substring or regex to find", "path" to "Optional relative subdirectory", "is_regex" to "true for regex mode", "include" to "Optional filename/extension filter e.g. '.kt' or '.gd'", required = listOf("query"))),
            WireToolDef("read_memory", "Recall structured persistent project memory (supports optional query filter)", schema("query" to "Optional keywords to filter relevant memory entries")),
            WireToolDef("task_output", "Read recent log lines and status of a background task", schema("task_id" to "Background task ID", "tail_lines" to "Optional line count (default 80)", required = listOf("task_id"))),
            WireToolDef("list_tasks", "List running and completed background tasks", schema()),
            WireToolDef("web_search", "Multi-engine web search (uses user's configured Tavily/Exa/Firecrawl/Brave API key first, auto-falling back to free DuckDuckGo -> Bing -> Wikipedia). Optional domain filter.", schema("query" to "Search query", "domain" to "Optional site domain filter", "max_results" to "Max results 1-10 (default 6)", required = listOf("query"))),
            WireToolDef("web_fetch", "SSRF-hardened, token-saving HTTP fetch that converts a public http/https URL into clean readable text", schema("url" to "Full http:// or https:// URL", "max_chars" to "Optional char limit (default 5000)", required = listOf("url"))),
            WireToolDef("browser_read", "Read the currently open in-app browser page snapshot (compact, token-saving URL, title, visible text, interactive elements)", schema("max_chars" to "Optional max chars (default 3500)")),
            WireToolDef("get_current_time", "Get the exact live local date, day of week, time, timezone offset, and UTC timestamp from the device clock", schema()),
            WireToolDef("todo_read", "Read the current live Todo checklist and completion counts", schema()),
            WireToolDef(
                "browser",
                "Control the built-in interactive on-device WebView browser. Actions: open, read, click, type, scroll, desktop, screenshot, ask_user.",
                schema(
                    "action" to "One of: open, read, click, type, scroll, desktop, screenshot, ask_user",
                    "url" to "URL or local HTML path (for action=open)",
                    "selector" to "Element ref number, visible text, or CSS selector",
                    "text" to "Text to type, supports {{saved_username}} and {{saved_password}}",
                    "direction" to "up, down, top, bottom or on/off",
                    "submit" to "true or false",
                    "message" to "Instruction shown to user when pausing with ask_user",
                    required = listOf("action")
                )
            ),
            WireToolDef("mcp_call", "Call a tool on an enabled MCP connector or plugin MCP server", schema("server_id" to "MCP server id", "tool_name" to "Tool name", "arguments" to "JSON object of tool arguments", required = listOf("server_id", "tool_name")))
        )
        if (workspaceCfg.skills.isNotEmpty()) {
            readTools.add(WireToolDef("load_skill", "Load full SKILL.md instructions for an available skill", schema("name" to "Skill name", required = listOf("name"))))
        }
        if (!isSubagent) {
            readTools.add(WireToolDef("update_focus", "Update live status summary shown to the user during multi-step work", schema("focus" to "Short present-participle phrase (3-8 words)", required = listOf("focus"))))
            readTools.add(WireToolDef("update_steps", "Create or update the live Todo checklist shown to the user with checkmarks (pending, in_progress, done, skipped, failed). Alias: todo_write.", stepsSchema))
            readTools.add(WireToolDef("ask_user", "Ask the user a clarifying question with optional clickable choices and wait for reply", askUserSchema))
            readTools.add(WireToolDef("save_memory", "Save structured project knowledge to persistent memory (.kobrix/MEMORY.md)", schema("title" to "Short title", "entry" to "Knowledge or decision to persist", "category" to "ARCHITECTURE | CONVENTION | BUG_FIX | WORKFLOW | USER_PREF", "replace" to "true to replace all memory", required = listOf("entry"))))
            readTools.add(
                WireToolDef(
                    "invoke_subagent",
                    "Launch a specialized subagent (research, coder, reviewer, architect, debugger, security_auditor, godot_reviewer, or workspace agent). Set wait='false' to fan out multiple subagents in parallel and collect via wait_subagents.",
                    schema(
                        "type_name" to "Agent type name",
                        "role" to "2-5 word role label differentiating sibling subagents",
                        "prompt" to "Clear task description and expected output",
                        "wait" to "true to await inline, false (default) to run concurrently",
                        required = listOf("type_name", "role", "prompt")
                    )
                )
            )
            readTools.add(WireToolDef("wait_subagents", "Await running subagents and collect their synchronized outputs", schema("ids" to "Optional comma-separated subagent IDs (omit to wait for all)")))
            readTools.add(WireToolDef("send_message", "Send a follow-up message to an existing subagent and receive its reply", schema("recipient_id" to "Subagent ID", "message" to "Follow-up instruction", required = listOf("recipient_id", "message"))))
            readTools.add(WireToolDef("manage_subagents", "List active subagents or cancel running ones", schema("action" to "list | kill | kill_all", "ids" to "Comma-separated IDs when action=kill", required = listOf("action"))))
        }
        if (mode == AgentMode.PLAN) return readTools
        val writeTools = mutableListOf(
            WireToolDef("write_file", "Create or overwrite a file in the active workspace", schema("path" to "Relative path", "content" to "Full file content", required = listOf("path", "content"))),
            WireToolDef("scaffold_files", "Create or overwrite multiple files in one turn (ideal for scaffolding apps/games fast)", scaffoldSchema),
            WireToolDef("edit_file", "Apply single or atomic multi-hunk replacements to a file (includes smart line fallback)", editSchema),
            WireToolDef("apply_patch", "Apply a multi-file unified patch (Add/Update/Delete/Move files)", patchSchema),
            WireToolDef("delete_file", "Delete a workspace file with undo checkpoint", schema("path" to "Relative path", required = listOf("path"))),
            WireToolDef("move_file", "Move or rename a workspace file with undo checkpoint", schema("from_path" to "Source path", "to_path" to "Destination path", required = listOf("from_path", "to_path"))),
            WireToolDef("verify_workspace", "Auto-detect project build/type/syntax checkers (Godot, Gradle, TS/Node, Python, Rust, Go) and run verification", schema()),
            WireToolDef("run_shell", "Run a shell command on-device (Ubuntu PRoot / sh) or Remote SSH with timeout", schema("command" to "Shell command to execute", "timeout_sec" to "Optional timeout seconds (default 90, max 300)", required = listOf("command"))),
            WireToolDef("start_background", "Start a long-running background server/watcher/build and return its task_id", schema("command" to "Command to run in background", "label" to "Short label", required = listOf("command"))),
            WireToolDef("stop_task", "Stop a running background task by task_id", schema("task_id" to "Background task ID", required = listOf("task_id")))
        )
        if (repo.isImageGenEnabled()) {
            writeTools.add(
                WireToolDef("generate_image", "Generate an image/logo using the user's configured OpenAI-compatible image API (Settings -> Search & image APIs) and save to <workspace>/generated/ for inline chat preview", schema("prompt" to "Detailed visual prompt", "size" to "Optional size e.g. 1024x1024, 1536x1024, 1024x1536", "filename" to "Optional output filename slug", required = listOf("prompt")))
            )
        }
        return readTools + writeTools
    }

    private fun extractWireImages(prompt: String): List<WireImage> {
        val regex = Regex("\\[Attached image:\\s*([^\\]]+?)\\]")
        val matches = regex.findAll(prompt).map { it.groupValues[1].trim() }.distinct().take(4).toList()
        if (matches.isEmpty()) return emptyList()
        return matches.mapNotNull { relPath ->
            runCatching {
                val file = workspace.resolveSafe(relPath)
                if (!file.exists() || !file.isFile) return@mapNotNull null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val maxDim = 1536
                var sample = 1
                while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return@mapNotNull null
                val out = ByteArrayOutputStream()
                val isPng = file.extension.equals("png", ignoreCase = true)
                val mime = if (isPng && bmp.byteCount < 900_000) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    "image/png"
                } else {
                    bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                    "image/jpeg"
                }
                if (!bmp.isRecycled) bmp.recycle()
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                WireImage(mimeType = mime, base64Data = b64)
            }.getOrNull()
        }
    }
}
