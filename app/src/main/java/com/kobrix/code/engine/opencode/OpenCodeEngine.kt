package com.kobrix.code.engine.opencode

import android.content.Context
import com.kobrix.code.engine.WorkspaceManager
import com.kobrix.code.engine.sandbox.BootstrapManager
import com.kobrix.code.engine.sandbox.PRootSandboxManager
import com.kobrix.code.engine.workspace.KobrixBridgeClient
import com.kobrix.code.engine.workspace.KobrixBridgeProfile
import com.kobrix.code.engine.workspace.KobrixWorkspaceLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Native Kotlin OpenCode / EnumaElish compatible engine for Kobrix Code.
 *
 * Provides:
 * 1. Session & message-part state matching the OpenCode REST/SSE protocol.
 * 2. Live [events] stream (`session.created`, `message.part.delta`, `tool.started`, `tool.completed`, `session.idle`).
 * 3. Unified tool router mapping standard OpenCode tool names (`bash`, `read`, `write`, `edit`, `glob`, `grep`, `list`, `skill`)
 *    onto Kobrix's [WorkspaceManager], [BootstrapManager], and [PRootSandboxManager].
 * 4. Seamless remote bridge delegation via [KobrixBridgeClient] when connected to an external `:4096` `opencode serve` instance.
 */
class OpenCodeEngine(
    private val context: Context,
    private val workspace: WorkspaceManager,
    private val bootstrap: BootstrapManager,
    private val sandbox: PRootSandboxManager,
    private val bridgeClient: KobrixBridgeClient = KobrixBridgeClient()
) {

    private val sessionsMap = ConcurrentHashMap<String, OpenCodeSession>()
    private val messagesMap = ConcurrentHashMap<String, MutableList<OpenCodeMessage>>()

    private val _sessions = MutableStateFlow<List<OpenCodeSession>>(emptyList())
    val sessions: StateFlow<List<OpenCodeSession>> = _sessions.asStateFlow()

    private val _events = MutableSharedFlow<OpenCodeEvent>(extraBufferCapacity = 128)
    val events: SharedFlow<OpenCodeEvent> = _events.asSharedFlow()

    fun serverInfo(bridgePort: Int = 4096): OpenCodeServerInfo = OpenCodeServerInfo(
        bootstrapReady = bootstrap.isReady(),
        glibcReady = bootstrap.isGlibcReady(),
        prootReady = sandbox.isUbuntuReady(),
        bridgePort = bridgePort
    )

    fun loadWorkspaceConfig(): OpenCodeConfig =
        OpenCodeConfigParser.loadFromWorkspace(workspace.activeDir())

    fun createSession(title: String = "Kobrix OpenCode Session", model: String? = null): OpenCodeSession {
        val session = OpenCodeSession(
            id = "ses_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            title = title,
            directory = workspace.activeDir().absolutePath,
            model = model
        )
        sessionsMap[session.id] = session
        messagesMap[session.id] = mutableListOf()
        publishSessions()
        _events.tryEmit(OpenCodeEvent(type = OpenCodeEvent.SESSION_CREATED, sessionId = session.id))
        return session
    }

    fun listSessions(): List<OpenCodeSession> =
        sessionsMap.values.sortedByDescending { it.updatedAtMs }

    fun getSession(sessionId: String): OpenCodeSession? = sessionsMap[sessionId]

    fun getMessages(sessionId: String): List<OpenCodeMessage> =
        messagesMap[sessionId]?.toList().orEmpty()

    fun deleteSession(sessionId: String): Boolean {
        val removed = sessionsMap.remove(sessionId) != null
        messagesMap.remove(sessionId)
        if (removed) publishSessions()
        return removed
    }

    fun appendMessage(
        sessionId: String,
        role: String,
        parts: List<OpenCodePart>,
        model: String? = null
    ): OpenCodeMessage {
        val msg = OpenCodeMessage(
            id = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            sessionId = sessionId,
            role = role,
            parts = parts,
            model = model
        )
        messagesMap.getOrPut(sessionId) { mutableListOf() }.add(msg)
        sessionsMap[sessionId]?.let { cur ->
            sessionsMap[sessionId] = cur.copy(updatedAtMs = System.currentTimeMillis())
            publishSessions()
        }
        return msg
    }

    fun emitDelta(sessionId: String, messageId: String, partId: String, delta: String) {
        _events.tryEmit(
            OpenCodeEvent(
                type = OpenCodeEvent.MESSAGE_PART_DELTA,
                sessionId = sessionId,
                messageId = messageId,
                partId = partId,
                delta = delta
            )
        )
    }

    fun emitIdle(sessionId: String) {
        _events.tryEmit(OpenCodeEvent(type = OpenCodeEvent.SESSION_IDLE, sessionId = sessionId))
    }

    /**
     * Routes an OpenCode-compatible tool call (`bash`, `read`, `write`, `edit`, `glob`, `grep`, `list`, `skill`)
     * to Kobrix's native on-device execution layer.
     */
    suspend fun executeTool(
        sessionId: String?,
        toolName: String,
        args: JsonObject,
        timeoutSec: Long = 90L
    ): OpenCodeToolResult = withContext(Dispatchers.IO) {
        val normalized = toolName.trim().lowercase()
        _events.tryEmit(
            OpenCodeEvent(
                type = OpenCodeEvent.TOOL_STARTED,
                sessionId = sessionId,
                toolName = normalized,
                status = "running"
            )
        )

        val result = runCatching {
            when (normalized) {
                "bash", "shell", "run_shell" -> {
                    val cmd = args["command"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing 'command'")
                    val out = execCommand(cmd, timeoutSec)
                    OpenCodeToolResult(normalized, true, out)
                }

                "read", "read_file" -> {
                    val path = args["filePath"]?.jsonPrimitive?.contentOrNull
                        ?: args["path"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing 'filePath'/'path'")
                    val offset = args["offset"]?.jsonPrimitive?.intOrNull ?: 1
                    val limit = args["limit"]?.jsonPrimitive?.intOrNull ?: 400
                    val text = readFileSlice(path, offset, limit)
                    OpenCodeToolResult(normalized, true, text)
                }

                "write", "write_file" -> {
                    val path = args["filePath"]?.jsonPrimitive?.contentOrNull
                        ?: args["path"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing 'filePath'/'path'")
                    val content = args["content"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing 'content'")
                    val target = resolveSafe(path)
                    target.parentFile?.mkdirs()
                    target.writeText(content)
                    OpenCodeToolResult(normalized, true, "Wrote ${content.length} chars to $path")
                }

                "edit", "edit_file" -> {
                    val path = args["filePath"]?.jsonPrimitive?.contentOrNull
                        ?: args["path"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing 'filePath'/'path'")
                    val oldText = args["oldString"]?.jsonPrimitive?.contentOrNull
                        ?: args["old"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing 'oldString'")
                    val newText = args["newString"]?.jsonPrimitive?.contentOrNull
                        ?: args["new"]?.jsonPrimitive?.contentOrNull
                        ?: ""
                    val target = resolveSafe(path)
                    if (!target.isFile) error("File not found: $path")
                    val current = target.readText()
                    if (!current.contains(oldText)) error("oldString not found in $path")
                    target.writeText(current.replaceFirst(oldText, newText))
                    OpenCodeToolResult(normalized, true, "Edited $path")
                }

                "list", "list_files" -> {
                    val path = args["path"]?.jsonPrimitive?.contentOrNull ?: ""
                    val dir = if (path.isBlank()) workspace.activeDir() else resolveSafe(path)
                    if (!dir.isDirectory) error("Directory not found: $path")
                    val listing = dir.listFiles().orEmpty()
                        .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                        .joinToString("\n") { if (it.isDirectory) "${it.name}/" else it.name }
                    OpenCodeToolResult(normalized, true, listing.ifBlank { "(empty)" })
                }

                "glob", "find_files" -> {
                    val pattern = args["pattern"]?.jsonPrimitive?.contentOrNull ?: "*"
                    val regex = globToRegex(pattern)
                    val root = workspace.activeDir()
                    val matches = root.walkTopDown()
                        .maxDepth(8)
                        .onEnter { it.name !in IGNORED_DIRS }
                        .filter { it.isFile }
                        .map { it.relativeTo(root).path.replace('\\', '/') }
                        .filter { regex.matches(it) }
                        .take(200)
                        .toList()
                    OpenCodeToolResult(normalized, true, matches.joinToString("\n").ifBlank { "(no matches)" })
                }

                "grep", "grep_search" -> {
                    val pattern = args["pattern"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing 'pattern'")
                    val regex = runCatching { Regex(pattern, RegexOption.IGNORE_CASE) }
                        .getOrElse { Regex(Regex.escape(pattern), RegexOption.IGNORE_CASE) }
                    val root = workspace.activeDir()
                    val hits = mutableListOf<String>()
                    root.walkTopDown()
                        .maxDepth(8)
                        .onEnter { it.name !in IGNORED_DIRS }
                        .filter { it.isFile && it.length() < 1_000_000L }
                        .forEach { file ->
                            if (hits.size >= 150) return@forEach
                            val rel = file.relativeTo(root).path.replace('\\', '/')
                            runCatching {
                                file.useLines { seq ->
                                    seq.forEachIndexed { idx, line ->
                                        if (hits.size < 150 && regex.containsMatchIn(line)) {
                                            hits += "$rel:${idx + 1}: ${line.take(180)}"
                                        }
                                    }
                                }
                            }
                        }
                    OpenCodeToolResult(normalized, true, hits.joinToString("\n").ifBlank { "(no matches)" })
                }

                "skill", "load_skill" -> {
                    val name = args["name"]?.jsonPrimitive?.contentOrNull
                        ?: error("Missing 'name'")
                    val summary = KobrixWorkspaceLoader.load(workspace.activeDir(), context)
                    val skill = summary.skills.firstOrNull {
                        it.name.equals(name, ignoreCase = true) || it.id.equals(name, ignoreCase = true)
                    } ?: error("Skill not found: $name")
                    OpenCodeToolResult(normalized, true, "# ${skill.name}\n${skill.description}\n\n${skill.content}")
                }

                "todowrite" -> {
                    val content = args["todos"]?.toString() ?: args["content"]?.jsonPrimitive?.contentOrNull ?: "[]"
                    OpenCodeToolResult(normalized, true, "Updated task list: ${content.take(400)}")
                }

                else -> OpenCodeToolResult(normalized, false, "Unsupported OpenCode tool: $normalized")
            }
        }.getOrElse { err ->
            OpenCodeToolResult(normalized, false, "Tool error ($normalized): ${err.message}")
        }

        _events.tryEmit(
            OpenCodeEvent(
                type = OpenCodeEvent.TOOL_COMPLETED,
                sessionId = sessionId,
                toolName = normalized,
                status = if (result.ok) "completed" else "error",
                error = if (result.ok) null else result.output.take(200)
            )
        )
        result
    }

    /**
     * Executes a shell command using the best available on-device runtime:
     * 1. Kobrix Bootstrap prefix (`filesDir/bootstrap/usr`) when installed.
     * 2. Ubuntu 24.04 PRoot sandbox (`PRootSandboxManager`) when ready or as fallback.
     */
    suspend fun execCommand(command: String, timeoutSec: Long = 90L): String {
        val dir = workspace.activeDir()
        return if (bootstrap.isReady()) {
            bootstrap.exec(command, dir, timeoutSec)
        } else {
            sandbox.exec(command, dir, timeoutSec)
        }
    }

    /**
     * Delegates a prompt to an external OpenCode / Clozed Bridge server (`:4096`),
     * forwarding every streamed chunk onto the local [events] bus.
     */
    suspend fun sendViaBridge(
        profile: KobrixBridgeProfile,
        remoteSessionId: String,
        promptText: String,
        localSessionId: String? = null
    ): Result<String> {
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val partId = "prt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val res = bridgeClient.sendPromptAndStream(profile, remoteSessionId, promptText) { delta ->
            if (localSessionId != null) {
                emitDelta(localSessionId, msgId, partId, delta)
            }
        }
        if (localSessionId != null) emitIdle(localSessionId)
        return res
    }

    private fun readFileSlice(path: String, offset: Int, limit: Int): String {
        val target = resolveSafe(path)
        if (!target.isFile) error("File not found: $path")
        val lines = target.readLines()
        if (lines.isEmpty()) return "(empty file)"
        val start = offset.coerceAtLeast(1)
        val end = (start + limit.coerceIn(1, 1000) - 1).coerceAtMost(lines.size)
        return buildString {
            for (i in start..end) {
                append(i).append(": ").appendLine(lines[i - 1])
            }
        }
    }

    private fun resolveSafe(relPath: String): File {
        val root = workspace.activeDir().canonicalFile
        val clean = relPath.trim().removePrefix("/")
        val candidate = File(root, clean).canonicalFile
        if (!candidate.path.startsWith(root.path)) {
            error("Path escapes workspace: $relPath")
        }
        return candidate
    }

    private fun globToRegex(glob: String): Regex {
        val sb = StringBuilder("^")
        var i = 0
        while (i < glob.length) {
            val c = glob[i]
            when {
                c == '*' && i + 1 < glob.length && glob[i + 1] == '*' -> {
                    sb.append(".*")
                    i += 2
                }
                c == '*' -> {
                    sb.append("[^/]*")
                    i++
                }
                c == '?' -> {
                    sb.append("[^/]")
                    i++
                }
                c in ".+^$[]{}()|\\" -> {
                    sb.append('\\').append(c)
                    i++
                }
                else -> {
                    sb.append(c)
                    i++
                }
            }
        }
        sb.append('$')
        return Regex(sb.toString(), RegexOption.IGNORE_CASE)
    }

    private fun publishSessions() {
        _sessions.value = listSessions()
    }

    companion object {
        private val IGNORED_DIRS = setOf(".git", "node_modules", "build", ".gradle", "dist", ".next")
    }
}
