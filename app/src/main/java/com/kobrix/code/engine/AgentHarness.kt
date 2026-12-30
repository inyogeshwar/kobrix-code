package com.kobrix.code.engine

import android.content.Context
import com.kobrix.code.core.model.AgentMode
import com.kobrix.code.core.model.ChatMessageUi
import com.kobrix.code.core.model.DiffStats
import com.kobrix.code.core.model.MessageRole
import com.kobrix.code.core.model.PendingApproval
import com.kobrix.code.core.model.TokenUsage
import com.kobrix.code.core.model.ToolExecutionItem
import com.kobrix.code.core.model.ToolStatus
import com.kobrix.code.core.network.LlmStreamEvent
import com.kobrix.code.core.network.LlmStreamingClient
import com.kobrix.code.core.network.WireMessage
import com.kobrix.code.core.network.WireToolDef
import com.kobrix.code.core.storage.ProviderCatalogRepository
import com.kobrix.code.engine.browser.BrowserController
import com.kobrix.code.engine.core.ApkBuildKit
import com.kobrix.code.engine.core.DoneVoice
import com.kobrix.code.engine.core.EditHistoryManager
import com.kobrix.code.engine.core.FileSnapshot
import com.kobrix.code.engine.core.PermissionDecision
import com.kobrix.code.engine.core.PermissionEngine
import com.kobrix.code.engine.core.PromptBudget
import com.kobrix.code.engine.core.SecretGuard
import com.kobrix.code.engine.opencode.OpenCodeConfigSummary
import com.kobrix.code.engine.opencode.OpenCodeServerClient
import com.kobrix.code.engine.opencode.OpenCodeWorkspaceLoader
import com.kobrix.code.engine.sandbox.PRootSandboxManager
import com.kobrix.code.engine.service.AgentRuntimeRegistry
import com.kobrix.code.engine.service.AgentService
import com.kobrix.code.engine.ssh.SshManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class ExecutionTarget(val label: String) {
    LOCAL_SANDBOX("Phone"),
    OPENCODE_REMOTE("OpenCode :4096"),
    REMOTE_SSH("SSH PC")
}

class AgentHarness(
    private val context: Context,
    private val repo: ProviderCatalogRepository,
    private val workspace: WorkspaceManager,
    private val sandbox: PRootSandboxManager,
    private val ssh: SshManager,
    private val openCodeClient: OpenCodeServerClient,
    private val mcpClient: McpClient,
    private val browser: BrowserController
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val llmClient = LlmStreamingClient()
    private val editHistory = EditHistoryManager()
    private val doneVoice = DoneVoice(context)

    private val _messages = MutableStateFlow<List<ChatMessageUi>>(emptyList())
    val messages: StateFlow<List<ChatMessageUi>> = _messages.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _pendingApproval = MutableStateFlow<PendingApproval?>(null)
    val pendingApproval: StateFlow<PendingApproval?> = _pendingApproval.asStateFlow()

    private val wireHistory = mutableListOf<WireMessage>()
    private var activeOpenCodeSessionId: String? = null
    private val webHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun clearChat() {
        stopActiveRun()
        wireHistory.clear()
        activeOpenCodeSessionId = null
        _messages.value = emptyList()
    }

    fun restoreSessionMessages(restored: List<ChatMessageUi>) {
        stopActiveRun()
        wireHistory.clear()
        activeOpenCodeSessionId = null
        restored.forEach { msg ->
            when (msg.role) {
                MessageRole.USER -> wireHistory.add(WireMessage(role = "user", content = msg.text))
                MessageRole.ASSISTANT -> if (msg.text.isNotBlank()) {
                    wireHistory.add(WireMessage(role = "assistant", content = msg.text))
                }
                else -> Unit
            }
        }
        _messages.value = restored
    }

    fun stopActiveRun() {
        AgentRuntimeRegistry.cancelAll()
        _pendingApproval.value = null
        _isBusy.value = false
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

    fun sendUserPrompt(prompt: String, mode: AgentMode, target: ExecutionTarget) {
        val rawTrimmed = prompt.trim()
        if (rawTrimmed.isEmpty() || _isBusy.value) return

        // Handle local instant slash commands (/undo, /redo, /compact)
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
                if (wireHistory.size > 6) {
                    val kept = wireHistory.takeLast(4)
                    wireHistory.clear()
                    wireHistory.addAll(kept)
                }
                _messages.update { it + ChatMessageUi(id = UUID.randomUUID().toString(), role = MessageRole.ASSISTANT, text = "Compacted conversation history to last ${wireHistory.size} turns.") }
                return
            }
        }

        // SecretGuard: protect any pasted API keys / tokens before persisting or sending to LLM
        val protected = SecretGuard.protect(rawTrimmed, repo)
        val safePrompt = protected.text
        val guardNote = if (protected.saved.isNotEmpty()) {
            "\n\n*(SecretGuard masked ${protected.saved.size} key(s) into encrypted vault: ${protected.saved.joinToString { it.placeholder }})*"
        } else ""

        _messages.update { it + ChatMessageUi(id = UUID.randomUUID().toString(), role = MessageRole.USER, text = safePrompt + guardNote) }

        if (target == ExecutionTarget.OPENCODE_REMOTE) {
            runRemoteOpenCodeTurn(safePrompt)
            return
        }

        val providers = repo.loadProviders()
        val provider = providers.firstOrNull { it.id == repo.getSelectedProviderId() } ?: providers.first()
        val modelId = repo.getSelectedModelId()
        val apiKey = repo.getApiKey(provider.id)
        val baseOverride = repo.getCustomBaseUrl(provider.id)

        wireHistory.add(WireMessage(role = "user", content = safePrompt))

        val isLocalLlm = provider.id in listOf("ollama", "lmstudio") || baseOverride.contains("127.0.0.1") || baseOverride.contains("localhost")
        if (apiKey.isBlank() && !isLocalLlm) {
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
        _isBusy.value = true
        AgentService.updateCount(context, 1)

        val job = scope.launch {
            try {
                runAgentLoop(assistantMsgId, provider, baseOverride, modelId, apiKey, mode, target, providers)
                if (repo.isDoneVoiceEnabled()) {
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
                _pendingApproval.value = null
                _isBusy.value = false
                AgentService.updateCount(context, 0)
            }
        }
        AgentRuntimeRegistry.activeJobs[runId] = job
    }

    private fun runRemoteOpenCodeTurn(prompt: String) {
        val runId = UUID.randomUUID().toString()
        val assistantMsgId = UUID.randomUUID().toString()
        _messages.update {
            it + ChatMessageUi(id = assistantMsgId, role = MessageRole.ASSISTANT, text = "", isStreaming = true)
        }
        _isBusy.value = true
        AgentService.updateCount(context, 1)

        val job = scope.launch {
            try {
                val profile = repo.loadOpenCodeProfile()
                val sid = activeOpenCodeSessionId ?: openCodeClient.createSession(profile).getOrThrow().also {
                    activeOpenCodeSessionId = it
                }
                val finalText = openCodeClient.sendPromptAndStream(profile, sid, prompt) { delta ->
                    updateAssistantMsg(assistantMsgId) { it.copy(text = it.text + delta) }
                }.getOrThrow()
                updateAssistantMsg(assistantMsgId) {
                    it.copy(text = it.text.ifBlank { finalText }, isStreaming = false)
                }
            } catch (t: Throwable) {
                updateAssistantMsg(assistantMsgId) {
                    it.copy(text = "**OpenCode Error:** ${t.message}", isStreaming = false)
                }
            } finally {
                AgentRuntimeRegistry.activeJobs.remove(runId)
                _isBusy.value = false
                AgentService.updateCount(context, 0)
            }
        }
        AgentRuntimeRegistry.activeJobs[runId] = job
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
        val openCodeCfg = OpenCodeWorkspaceLoader.load(workspace.activeDir(), context)
        var provider = initialProvider
        var baseOverride = initialBaseOverride
        var modelId = initialModelId
        var apiKey = initialApiKey
        val sysPrompt = buildSystemPrompt(mode, target, openCodeCfg, provider.kind, modelId)
        val tools = buildToolDefs(mode, openCodeCfg)
        val thinkStart = System.currentTimeMillis()
        val turnSnapshots = LinkedHashMap<String, FileSnapshot>()

        try {
            repeat(12) {
                val turn = try {
                    llmClient.streamTurn(
                        provider = provider,
                        baseUrlOverride = baseOverride,
                        modelId = modelId,
                        apiKey = apiKey,
                        systemPrompt = sysPrompt,
                        messages = wireHistory.toList(),
                        tools = tools
                    ) { ev ->
                        when (ev) {
                            is LlmStreamEvent.ThinkingDelta -> updateAssistantMsg(assistantMsgId) {
                                it.copy(
                                    thinking = it.thinking + ev.text,
                                    thinkingDurationMs = System.currentTimeMillis() - thinkStart
                                )
                            }
                            is LlmStreamEvent.TextDelta -> updateAssistantMsg(assistantMsgId) {
                                it.copy(text = it.text + ev.text)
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
                        updateAssistantMsg(assistantMsgId) {
                            it.copy(
                                text = it.text + "\n\n*[ModelRouter: Rate-limited — auto-switched to ${fallbackSpec.name} ($modelId)]*\n\n",
                                modelTag = modelId
                            )
                        }
                        llmClient.streamTurn(
                            provider = provider,
                            baseUrlOverride = baseOverride,
                            modelId = modelId,
                            apiKey = apiKey,
                            systemPrompt = sysPrompt,
                            messages = wireHistory.toList(),
                            tools = tools
                        ) { ev ->
                            when (ev) {
                                is LlmStreamEvent.ThinkingDelta -> updateAssistantMsg(assistantMsgId) {
                                    it.copy(thinking = it.thinking + ev.text, thinkingDurationMs = System.currentTimeMillis() - thinkStart)
                                }
                                is LlmStreamEvent.TextDelta -> updateAssistantMsg(assistantMsgId) {
                                    it.copy(text = it.text + ev.text)
                                }
                            }
                        }
                    } else {
                        throw err
                    }
                }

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

                for (call in turn.toolCalls) {
                    val execId = UUID.randomUUID().toString()
                    val startMs = System.currentTimeMillis()
                    val item = ToolExecutionItem(
                        id = execId,
                        toolName = call.name,
                        summary = "${call.name}(${call.argumentsJson.take(60)})",
                        argumentsPreview = call.argumentsJson,
                        status = ToolStatus.RUNNING
                    )
                    updateAssistantMsg(assistantMsgId) { it.copy(toolExecutions = it.toolExecutions + item) }

                    val (rawOutput, status, diff) = executeTool(
                        execId,
                        call.name,
                        call.argumentsJson,
                        mode,
                        target,
                        assistantMsgId,
                        openCodeCfg,
                        turnSnapshots
                    )
                    val safeOutput = SecretGuard.mask(rawOutput, repo)
                    val dur = System.currentTimeMillis() - startMs

                    updateAssistantMsg(assistantMsgId) { msg ->
                        msg.copy(toolExecutions = msg.toolExecutions.map { te ->
                            if (te.id == execId) {
                                te.copy(status = status, outputPreview = safeOutput.take(4000), durationMs = dur, diff = diff)
                            } else te
                        })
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

    private suspend fun executeTool(
        execId: String,
        name: String,
        argsJson: String,
        mode: AgentMode,
        target: ExecutionTarget,
        assistantMsgId: String,
        openCodeCfg: OpenCodeConfigSummary,
        turnSnapshots: MutableMap<String, FileSnapshot>
    ): Triple<String, ToolStatus, DiffStats?> {
        val args = runCatching { json.parseToJsonElement(argsJson).jsonObject }.getOrElse { buildJsonObject {} }
        fun str(key: String) = SecretGuard.resolve(args[key]?.jsonPrimitive?.content ?: "", repo)

        val useSsh = target == ExecutionTarget.REMOTE_SSH && ssh.isConnected()

        return try {
            when (name) {
                "list_files" -> {
                    val path = str("path")
                    val files = if (useSsh) ssh.listFiles(path).getOrThrow() else workspace.listFiles(path)
                    val out = if (files.isEmpty()) "(empty)" else files.joinToString("\n") {
                        if (it.isDirectory) "[DIR]  ${it.relativePath}/" else "[FILE] ${it.relativePath} (${it.sizeBytes} B)"
                    }
                    Triple(out, ToolStatus.SUCCESS, null)
                }
                "read_file" -> {
                    val path = str("path")
                    val content = if (useSsh) ssh.readFile(path).getOrThrow() else workspace.readFile(path)
                    Triple(content, ToolStatus.SUCCESS, null)
                }
                "write_file" -> {
                    if (mode == AgentMode.PLAN) return Triple("Blocked in PLAN mode. Switch to Agent mode.", ToolStatus.REJECTED, null)
                    val path = str("path")
                    val content = str("content")
                    if (!useSsh) {
                        val abs = workspace.resolveSafe(path).absolutePath
                        turnSnapshots.putIfAbsent(path, FileSnapshot.captureCurrent(abs, path))
                    }
                    val diff = if (useSsh) ssh.writeFile(path, content).getOrThrow() else workspace.writeWithCheckpoint(execId, path, content)
                    Triple("Wrote $path (+${diff.addedLines}/-${diff.removedLines})", ToolStatus.SUCCESS, diff)
                }
                "edit_file" -> {
                    if (mode == AgentMode.PLAN) return Triple("Blocked in PLAN mode. Switch to Agent mode.", ToolStatus.REJECTED, null)
                    val path = str("path")
                    val targetTxt = str("target")
                    val replacement = str("replacement")
                    if (!useSsh) {
                        val abs = workspace.resolveSafe(path).absolutePath
                        turnSnapshots.putIfAbsent(path, FileSnapshot.captureCurrent(abs, path))
                    }
                    val diff = if (useSsh) {
                        val old = ssh.readFile(path).getOrThrow()
                        require(old.contains(targetTxt)) { "Target snippet not found in $path" }
                        ssh.writeFile(path, old.replaceFirst(targetTxt, replacement)).getOrThrow()
                    } else {
                        workspace.editWithCheckpoint(execId, path, targetTxt, replacement)
                    }
                    Triple("Edited $path (+${diff.addedLines}/-${diff.removedLines})", ToolStatus.SUCCESS, diff)
                }
                "grep_search" -> {
                    val q = str("query")
                    if (useSsh) {
                        val out = ssh.exec("grep -rn -- \"$q\" . 2>/dev/null | head -n 40 || findstr /s /i /n \"$q\" *").getOrThrow()
                        Triple(out, ToolStatus.SUCCESS, null)
                    } else {
                        val matches = mutableListOf<String>()
                        workspace.activeDir().walkTopDown().filter { it.isFile && it.length() < 256_000 }.forEach { f ->
                            val rel = f.relativeTo(workspace.activeDir()).path.replace('\\', '/')
                            f.readLines().forEachIndexed { idx, line ->
                                if (line.contains(q, ignoreCase = true) && matches.size < 40) {
                                    matches.add("$rel:${idx + 1}: ${line.trim()}")
                                }
                            }
                        }
                        Triple(if (matches.isEmpty()) "No matches for '$q'" else matches.joinToString("\n"), ToolStatus.SUCCESS, null)
                    }
                }
                "load_skill" -> {
                    val q = str("name").lowercase()
                    val sk = openCodeCfg.skills.firstOrNull { it.name.lowercase() == q || it.id.lowercase() == q }
                        ?: return Triple("Skill '$q' not found.", ToolStatus.ERROR, null)
                    Triple("# Skill: ${sk.name} (${sk.sourcePath})\n\n${sk.content}", ToolStatus.SUCCESS, null)
                }
                "run_shell" -> {
                    if (mode == AgentMode.PLAN) return Triple("Shell blocked in PLAN mode.", ToolStatus.REJECTED, null)
                    val cmd = str("command")
                    when (PermissionEngine.decideShell(cmd, mode, repo.isAutoApproveReadsAndSafe())) {
                        PermissionDecision.DENY -> return Triple("Blocked dangerous shell command: $cmd", ToolStatus.REJECTED, null)
                        PermissionDecision.ASK -> {
                            updateToolStatus(assistantMsgId, execId, ToolStatus.AWAITING_APPROVAL)
                            val allowed = requestUserApproval(execId, "run_shell", cmd, "Command modifies system state or uses shell chaining/redirects")
                            if (!allowed) return Triple("User rejected command: $cmd", ToolStatus.REJECTED, null)
                            updateToolStatus(assistantMsgId, execId, ToolStatus.RUNNING)
                        }
                        PermissionDecision.ALLOW -> Unit
                    }
                    val out = runShell(cmd, target)
                    Triple(out, ToolStatus.SUCCESS, null)
                }
                "mcp_call" -> {
                    val serverId = str("server_id")
                    val toolName = str("tool_name")
                    val toolArgs = args["arguments"]?.jsonObject ?: buildJsonObject {}
                    val srv = repo.loadMcpServers().firstOrNull { it.id == serverId && it.enabled }
                        ?: return Triple("MCP server '$serverId' not found or disabled", ToolStatus.ERROR, null)
                    val res = mcpClient.callTool(srv, toolName, toolArgs).getOrThrow()
                    Triple(res, ToolStatus.SUCCESS, null)
                }
                "web_fetch" -> {
                    val url = str("url").trim()
                    require(url.startsWith("http://") || url.startsWith("https://")) { "URL must start with http:// or https://" }
                    val summary = fetchAndSummarizeUrl(url)
                    Triple(summary, ToolStatus.SUCCESS, null)
                }
                "browser" -> {
                    val action = str("action").ifBlank { "read" }
                    val url = str("url")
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

    suspend fun runShell(command: String, target: ExecutionTarget): String =
        if (target == ExecutionTarget.REMOTE_SSH && ssh.isConnected()) {
            ssh.exec(command).getOrElse { "SSH Error: ${it.message}" }
        } else {
            sandbox.exec(command, workspace.activeDir())
        }

    private fun needsApproval(cmd: String): Boolean {
        val lower = cmd.lowercase()
        return listOf("rm ", "del ", "rmdir", "curl ", "wget ", "chmod ", "su ", "dd ", "mkfs").any { lower.contains(it) }
    }

    private suspend fun requestUserApproval(id: String, toolName: String, commandOrPath: String, reason: String): Boolean {
        val deferred = CompletableDeferred<Boolean>()
        AgentRuntimeRegistry.pendingApprovals[id] = deferred
        _pendingApproval.value = PendingApproval(id, toolName, commandOrPath, reason)
        return deferred.await()
    }

    private fun truncateForContext(text: String): String {
        if (text.length <= 6000) return text
        val temp = File(context.cacheDir, "tool_out_${System.currentTimeMillis()}.txt")
        temp.writeText(text)
        return text.take(4000) + "\n\n... [truncated ${text.length} chars; full output saved to ${temp.absolutePath}]"
    }

    private fun updateToolStatus(msgId: String, execId: String, status: ToolStatus) {
        updateAssistantMsg(msgId) { m ->
            m.copy(toolExecutions = m.toolExecutions.map { if (it.id == execId) it.copy(status = status) else it })
        }
    }

    private fun updateAssistantMsg(id: String, transform: (ChatMessageUi) -> ChatMessageUi) {
        _messages.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun buildSystemPrompt(
        mode: AgentMode,
        target: ExecutionTarget,
        openCode: OpenCodeConfigSummary,
        providerKind: String,
        modelId: String
    ): String = buildString {
        val basePrompt = OpenCodeWorkspaceLoader.loadPromptAsset(context, "system.txt")
        if (basePrompt.isNotBlank()) {
            appendLine(basePrompt.trim())
            appendLine()
        } else {
            appendLine("You are Kobrix AI, a phone-first autonomous coding agent running natively in Kobrix Code.")
        }

        val familyPrompt = if (providerKind.equals("anthropic", ignoreCase = true) || modelId.contains("claude", ignoreCase = true)) {
            OpenCodeWorkspaceLoader.loadPromptAsset(context, "anthropic.txt")
        } else {
            OpenCodeWorkspaceLoader.loadPromptAsset(context, "reasoning.txt")
        }
        if (familyPrompt.isNotBlank()) {
            appendLine(familyPrompt.trim())
            appendLine()
        }

        if (target == ExecutionTarget.REMOTE_SSH && ssh.isConnected()) {
            appendLine("Execution target: REMOTE PC via SSH (${ssh.activeProfile?.username}@${ssh.activeProfile?.host}, workspace: ${ssh.activeProfile?.remoteWorkspace})")
        } else {
            appendLine("Execution target: ON-DEVICE PHONE SANDBOX (${sandbox.statusSummary()}, workspace: ${workspace.activeDir().absolutePath})")
        }
        appendLine("Current mode: ${mode.label} — ${mode.description}")
        if (openCode.configPath != null) {
            appendLine("Detected project config: ${openCode.configPath} (defaultModel=${openCode.defaultModel ?: "auto"})")
        }
        append(PromptBudget.skillNote(openCode.skills))
        append(ApkBuildKit.promptNote(sandbox.ubuntuRootfsDir()))
        val enabledMcp = repo.loadMcpServers().filter { it.enabled }
        if (enabledMcp.isNotEmpty()) {
            appendLine("Enabled MCP servers (call via `mcp_call`): " + enabledMcp.joinToString { "${it.id} (${it.url})" })
        }
    }

    private fun fetchAndSummarizeUrl(url: String): String {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) KobrixCode/1.0")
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

    private fun buildToolDefs(mode: AgentMode, openCode: OpenCodeConfigSummary): List<WireToolDef> {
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

        val readTools = mutableListOf(
            WireToolDef("list_files", "List files and directories inside the active target workspace", schema("path" to "Relative directory path (empty for root)")),
            WireToolDef("read_file", "Read the text contents of a workspace file", schema("path" to "Relative file path", required = listOf("path"))),
            WireToolDef("grep_search", "Search workspace files for text", schema("query" to "Substring to find", required = listOf("query"))),
            WireToolDef("web_fetch", "Fetch a web page URL and extract structure, palette colors, stylesheets, and readable HTML/text for study or clean-room rebuild", schema("url" to "Full http:// or https:// URL", required = listOf("url"))),
            WireToolDef(
                "browser",
                "Control the built-in interactive on-device WebView browser. Actions: open, read, click, type, scroll, desktop, screenshot, ask_user. Use {{saved_password}} or {{saved_username}} placeholders in `type` to autofill from encrypted vault without revealing secrets.",
                schema(
                    "action" to "One of: open, read, click, type, scroll, desktop, screenshot, ask_user",
                    "url" to "URL or local HTML path (for action=open)",
                    "selector" to "Element ref number (e.g. 3), visible text, or CSS selector (for click/type)",
                    "text" to "Text to type, supports {{saved_username}} and {{saved_password}} (for action=type)",
                    "direction" to "up, down, top, bottom (for scroll) or on/off (for desktop)",
                    "submit" to "true or false to press Enter/submit after typing",
                    "message" to "Instruction shown to user when pausing with ask_user",
                    required = listOf("action")
                )
            ),
            WireToolDef("mcp_call", "Call a tool on an enabled MCP server", schema("server_id" to "MCP server id", "tool_name" to "Tool name", required = listOf("server_id", "tool_name")))
        )
        if (openCode.skills.isNotEmpty()) {
            readTools.add(WireToolDef("load_skill", "Load full SKILL.md instructions for an available workspace skill", schema("name" to "Skill name", required = listOf("name"))))
        }
        if (mode == AgentMode.PLAN) return readTools
        return readTools + listOf(
            WireToolDef("write_file", "Create or overwrite a file in the active workspace", schema("path" to "Relative path", "content" to "Full file content", required = listOf("path", "content"))),
            WireToolDef("edit_file", "Replace an exact text snippet in a file", schema("path" to "Relative path", "target" to "Exact text to replace", "replacement" to "Replacement text", required = listOf("path", "target", "replacement"))),
            WireToolDef("run_shell", "Run a shell command on-device (Ubuntu PRoot / sh) or Remote SSH", schema("command" to "Shell command to execute", required = listOf("command")))
        )
    }
}
