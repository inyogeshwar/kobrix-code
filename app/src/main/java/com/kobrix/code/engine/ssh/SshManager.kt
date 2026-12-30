package com.kobrix.code.engine.ssh

import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.kobrix.code.core.model.DiffStats
import com.kobrix.code.core.model.WorkspaceFileNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Properties
import java.util.Vector

@Serializable
data class SshProfile(
    val host: String = "",
    val port: Int = 22,
    val username: String = "",
    val password: String = "",
    val remoteWorkspace: String = "."
)

/**
 * Remote PC / VPS execution & SFTP engine powered by JSch.
 * Lets Kobrix Code's AI agent and Shell tab run directly against your Windows/Linux machine.
 */
class SshManager {

    private var session: Session? = null
    var activeProfile: SshProfile? = null
        private set

    fun isConnected(): Boolean = session?.isConnected == true

    suspend fun connect(profile: SshProfile): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            disconnect()
            val jsch = JSch()
            val sess = jsch.getSession(profile.username.trim(), profile.host.trim(), profile.port)
            sess.setPassword(profile.password)
            val cfg = Properties().apply {
                put("StrictHostKeyChecking", "no")
                put("PreferredAuthentications", "password,keyboard-interactive,publickey")
            }
            sess.setConfig(cfg)
            sess.timeout = 15_000
            sess.connect(15_000)
            session = sess
            activeProfile = profile
            execRaw("uname -a || ver").getOrDefault("Connected to ${profile.host}")
        }
    }

    fun disconnect() {
        runCatching { session?.disconnect() }
        session = null
    }

    suspend fun exec(command: String): Result<String> = withContext(Dispatchers.IO) {
        val ws = activeProfile?.remoteWorkspace?.takeIf { it.isNotBlank() } ?: "."
        val full = if (ws == ".") command else "cd \"$ws\" && $command"
        execRaw(full)
    }

    private fun execRaw(command: String): Result<String> = runCatching {
        val sess = session ?: error("Not connected to SSH")
        if (!sess.isConnected) error("SSH session disconnected")
        val ch = sess.openChannel("exec") as ChannelExec
        ch.setCommand(command)
        ch.setInputStream(null)
        val stdout = ch.inputStream
        val stderr = ch.errStream
        ch.connect(15_000)

        val outBuf = ByteArrayOutputStream()
        val errBuf = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            while (stdout.available() > 0) {
                val n = stdout.read(buf)
                if (n <= 0) break
                outBuf.write(buf, 0, n)
            }
            while (stderr.available() > 0) {
                val n = stderr.read(buf)
                if (n <= 0) break
                errBuf.write(buf, 0, n)
            }
            if (ch.isClosed && stdout.available() == 0 && stderr.available() == 0) break
            Thread.sleep(25)
        }
        val code = ch.exitStatus
        ch.disconnect()
        val combined = buildString {
            val s1 = outBuf.toString("UTF-8").trimEnd()
            val s2 = errBuf.toString("UTF-8").trimEnd()
            if (s1.isNotEmpty()) appendLine(s1)
            if (s2.isNotEmpty()) appendLine(s2)
            append("(ssh exit $code)")
        }
        combined
    }

    suspend fun listFiles(subPath: String = ""): Result<List<WorkspaceFileNode>> = withContext(Dispatchers.IO) {
        runCatching {
            val sess = session ?: error("Not connected to SSH")
            val ch = sess.openChannel("sftp") as ChannelSftp
            ch.connect(15_000)
            try {
                val base = activeProfile?.remoteWorkspace?.ifBlank { ch.pwd() } ?: ch.pwd()
                val target = if (subPath.isBlank()) base else "$base/${subPath.trimStart('/')}"
                @Suppress("UNCHECKED_CAST")
                val vec = ch.ls(target) as Vector<ChannelSftp.LsEntry>
                vec.filter { it.filename != "." && it.filename != ".." }
                    .sortedWith(compareBy<ChannelSftp.LsEntry> { !it.attrs.isDir }.thenBy { it.filename.lowercase() })
                    .map { e ->
                        val rel = if (subPath.isBlank()) e.filename else "${subPath.trimEnd('/')}/${e.filename}"
                        WorkspaceFileNode(
                            name = e.filename,
                            relativePath = rel,
                            isDirectory = e.attrs.isDir,
                            sizeBytes = e.attrs.size,
                            modifiedMs = e.attrs.mTime * 1000L
                        )
                    }
            } finally {
                ch.disconnect()
            }
        }
    }

    suspend fun readFile(relativePath: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val sess = session ?: error("Not connected to SSH")
            val ch = sess.openChannel("sftp") as ChannelSftp
            ch.connect(15_000)
            try {
                val base = activeProfile?.remoteWorkspace?.ifBlank { ch.pwd() } ?: ch.pwd()
                val path = "$base/${relativePath.trimStart('/')}"
                val baos = ByteArrayOutputStream()
                ch.get(path, baos)
                baos.toString("UTF-8")
            } finally {
                ch.disconnect()
            }
        }
    }

    suspend fun writeFile(relativePath: String, content: String): Result<DiffStats> = withContext(Dispatchers.IO) {
        runCatching {
            val oldText = readFile(relativePath).getOrDefault("")
            val sess = session ?: error("Not connected to SSH")
            val ch = sess.openChannel("sftp") as ChannelSftp
            ch.connect(15_000)
            try {
                val base = activeProfile?.remoteWorkspace?.ifBlank { ch.pwd() } ?: ch.pwd()
                val path = "$base/${relativePath.trimStart('/')}"
                ch.put(ByteArrayInputStream(content.toByteArray(Charsets.UTF_8)), path, ChannelSftp.OVERWRITE)
            } finally {
                ch.disconnect()
            }
            val oldLines = if (oldText.isEmpty()) emptyList() else oldText.lines()
            val newLines = if (content.isEmpty()) emptyList() else content.lines()
            val added = newLines.filterNot { it in oldLines.toSet() }
            val removed = oldLines.filterNot { it in newLines.toSet() }
            DiffStats(
                filePath = relativePath,
                addedLines = added.size,
                removedLines = removed.size,
                previewLines = removed.take(3).map { "- $it" } + added.take(5).map { "+ $it" },
                canRevert = false
            )
        }
    }
}
