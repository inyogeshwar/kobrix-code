package com.kobrix.code.engine.core

import com.kobrix.code.engine.sandbox.PRootSandboxManager
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class BackgroundTaskInfo(
    val id: String,
    val label: String,
    val command: String,
    val running: Boolean,
    val exitCode: Int?,
    val startedAtMs: Long,
    val logTail: String
)

/**
 * Manages long-running background shell tasks (dev servers, watchers, Gradle/Godot builds)
 * on-device inside PRoot or sh, with ring-buffered log capture and clean termination.
 */
class BackgroundTaskManager(private val sandbox: PRootSandboxManager) {

    private class TaskEntry(
        val id: String,
        val label: String,
        val command: String,
        val process: Process,
        val startedAtMs: Long = System.currentTimeMillis(),
        val lines: ArrayDeque<String> = ArrayDeque()
    ) {
        @Volatile
        var exitCode: Int? = null
        @Volatile
        var stoppedByUser: Boolean = false

        @Synchronized
        fun appendLine(line: String) {
            lines.addLast(line)
            while (lines.size > 400) lines.removeFirst()
        }

        @Synchronized
        fun tail(n: Int): String =
            lines.takeLast(n.coerceIn(1, 400)).joinToString("\n")
    }

    private val tasks = ConcurrentHashMap<String, TaskEntry>()

    fun start(command: String, label: String, workspaceDir: File): BackgroundTaskInfo {
        val id = "bg-${UUID.randomUUID().toString().take(6)}"
        val proc = sandbox.startBackground(command, workspaceDir)
        val entry = TaskEntry(
            id = id,
            label = label.ifBlank { command.take(36) },
            command = command,
            process = proc
        )
        tasks[id] = entry

        Thread {
            runCatching {
                proc.inputStream.bufferedReader().use { r ->
                    while (true) {
                        val line = r.readLine() ?: break
                        entry.appendLine(line)
                    }
                }
            }
            entry.exitCode = runCatching { proc.waitFor() }.getOrNull()
        }.apply { isDaemon = true; start() }

        // Brief wait so immediate startup errors or port bindings appear in initial snapshot
        Thread.sleep(250)
        return toInfo(entry, 30)
    }

    fun readOutput(taskId: String, tailLines: Int = 80): BackgroundTaskInfo? {
        val entry = tasks[taskId] ?: return null
        if (!entry.process.isAlive && entry.exitCode == null) {
            entry.exitCode = runCatching { entry.process.exitValue() }.getOrNull()
        }
        return toInfo(entry, tailLines)
    }

    fun stop(taskId: String): Boolean {
        val entry = tasks[taskId] ?: return false
        entry.stoppedByUser = true
        runCatching { entry.process.destroyForcibly() }
        return true
    }

    fun stopAll() {
        tasks.keys.toList().forEach { stop(it) }
    }

    fun list(): List<BackgroundTaskInfo> =
        tasks.values.sortedByDescending { it.startedAtMs }.map { toInfo(it, 10) }

    private fun toInfo(e: TaskEntry, tailLines: Int): BackgroundTaskInfo =
        BackgroundTaskInfo(
            id = e.id,
            label = e.label,
            command = e.command,
            running = e.process.isAlive,
            exitCode = e.exitCode,
            startedAtMs = e.startedAtMs,
            logTail = e.tail(tailLines)
        )
}
