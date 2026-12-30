package com.kobrix.code.engine.sandbox

import android.content.Context
import android.os.Build
import com.kobrix.code.engine.core.ApkBuildKit
import com.kobrix.code.engine.service.ToolchainEvent
import com.kobrix.code.engine.service.ToolchainProtocolParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.tukaani.xz.XZInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.Paths
import java.util.concurrent.TimeUnit

/**
 * Phone-first PRoot Ubuntu sandbox with Android 10-16 virtual /proc mounts
 * and APT rootfs fixes so python3, node, git, craft-anything-cli, and rea run cleanly on-device.
 */
class PRootSandboxManager(private val context: Context) {

    private val sandboxRoot = File(context.filesDir, "sandbox").apply { mkdirs() }
    private val rootfsDir = File(sandboxRoot, "ubuntu-rootfs")
    private val libDir = File(sandboxRoot, "lib").apply { mkdirs() }
    private val sysDataDir = File(sandboxRoot, "sysdata").apply { mkdirs() }
    private val tmpDir = File(sandboxRoot, "tmp").apply { mkdirs() }

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build()

    fun isUbuntuReady(): Boolean =
        File(rootfsDir, "bin/bash").exists() || File(rootfsDir, "usr/bin/bash").exists()

    fun isCraftReady(): Boolean =
        File(rootfsDir, "root/.kobrix/craft_ready").exists() || File(rootfsDir, "usr/local/bin/craft-anything-cli").exists()

    fun isReaReady(): Boolean =
        File(rootfsDir, "root/.kobrix/rea_ready").exists() || File(rootfsDir, "usr/local/bin/rea").exists()

    fun isApkBuildKitReady(): Boolean = ApkBuildKit.isInstalled(rootfsDir)

    fun ubuntuRootfsDir(): File = rootfsDir

    fun hasProotBinary(): Boolean = resolveProotExecutable() != null

    fun statusSummary(): String {
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        return buildString {
            append("ABI: $abi")
            append(" · PRoot: ${if (hasProotBinary()) "READY" else "Unavailable"}")
            append(" · Ubuntu: ${if (isUbuntuReady()) "READY" else "Not installed"}")
        }
    }

    suspend fun installUbuntuRootfs(onEvent: suspend (ToolchainEvent) -> Unit): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val arch = if (Build.SUPPORTED_ABIS.any { it.contains("arm64") }) "aarch64" else "arm"
            if (arch != "aarch64") {
                onEvent(ToolchainEvent.Warn("Device ABI is ${Build.SUPPORTED_ABIS.firstOrNull()} — Ubuntu PRoot targets arm64."))
            }

            onEvent(ToolchainEvent.Step(1, 4, "Preparing PRoot binaries & Android /proc shims"))
            ensureRuntimeShims()
            rootfsDir.mkdirs()

            val archiveFile = File(tmpDir, "ubuntu-questing-aarch64.tar.xz")
            if (!archiveFile.exists() || archiveFile.length() < 10_000_000L) {
                onEvent(ToolchainEvent.Step(2, 4, "Downloading Ubuntu ARM64 rootfs (~45 MB)"))
                downloadFile(UBUNTU_ROOTFS_URL, archiveFile) { mb ->
                    onEvent(ToolchainEvent.Log("Downloaded $mb MB…"))
                }
            } else {
                onEvent(ToolchainEvent.Step(2, 4, "Using cached Ubuntu rootfs archive"))
            }

            onEvent(ToolchainEvent.Step(3, 4, "Extracting rootfs (.tar.xz)"))
            extractTarXz(archiveFile, rootfsDir)

            onEvent(ToolchainEvent.Step(4, 4, "Applying Android APT sandbox, DNS & aid_app fixes"))
            applyAndroidRootfsFixes()
            archiveFile.delete()
            onEvent(ToolchainEvent.Done)
        }
    }

    suspend fun runToolchainScript(
        scriptAssetPath: String,
        onEvent: suspend (ToolchainEvent) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val scriptText = context.assets.open(scriptAssetPath).bufferedReader().use { it.readText() }
        runScriptText(scriptText, onEvent)
    }

    suspend fun runScriptText(
        scriptText: String,
        onEvent: suspend (ToolchainEvent) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isUbuntuReady()) {
                error("Install 'Ubuntu PRoot Sandbox' first.")
            }
            ensureRuntimeShims()
            applyAndroidRootfsFixes()

            val insideScript = File(rootfsDir, "tmp/kobrix_setup.sh")
            insideScript.parentFile?.mkdirs()
            insideScript.writeText(scriptText.replace("\r\n", "\n"))
            insideScript.setExecutable(true)

            val prootExe = resolveProotExecutable()
                ?: error("PRoot binary unavailable for this device ABI (${Build.SUPPORTED_ABIS.joinToString()}).")

            val proc = buildProotProcess(prootExe, "/bin/bash /tmp/kobrix_setup.sh", rootfsDir)
            proc.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    onEvent(ToolchainProtocolParser.parseLine(line))
                }
            }
            val code = proc.waitFor()
            if (code != 0) error("Setup exited with code $code")
            onEvent(ToolchainEvent.Done)
        }
    }

    suspend fun exec(command: String, workspaceDir: File): String = withContext(Dispatchers.IO) {
        val prootExe = resolveProotExecutable()
        if (isUbuntuReady() && prootExe != null) {
            ensureRuntimeShims()
            val proc = buildProotProcess(
                prootExe = prootExe,
                command = "cd /workspace && $command",
                workDir = workspaceDir,
                bindWorkspace = workspaceDir
            )
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            val clean = out.trimEnd()
            if (clean.isEmpty()) "(exit $code [ubuntu])" else "$clean\n(exit $code [ubuntu])"
        } else {
            val proc = ProcessBuilder("/system/bin/sh", "-c", command)
                .directory(workspaceDir)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            val clean = out.trimEnd()
            if (clean.isEmpty()) "(exit $code [sh])" else "$clean\n(exit $code [sh])"
        }
    }

    private fun resolveProotExecutable(): File? {
        val nativeLib = File(context.applicationInfo.nativeLibraryDir, "libproot.so")
        if (nativeLib.exists()) {
            nativeLib.setExecutable(true, false)
            if (nativeLib.canExecute()) return nativeLib
        }
        return null
    }

    private fun ensureRuntimeShims() {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        // Link libtalloc.so.2 -> nativeLibraryDir/libtalloc.so so proot's DT_NEEDED resolves cleanly.
        val tallocSrc = File(nativeDir, "libtalloc.so")
        val tallocLink = File(libDir, "libtalloc.so.2")
        if (tallocSrc.exists() && !tallocLink.exists()) {
            runCatching { Files.createSymbolicLink(tallocLink.toPath(), tallocSrc.toPath()) }
                .onFailure { runCatching { tallocSrc.copyTo(tallocLink, overwrite = true) } }
        }

        // Virtual /proc files so Node.js, Python, ps, rea, and craft-anything-cli work on Android 10-16.
        val sysFiles = mapOf(
            "loadavg" to "0.12 0.07 0.02 2/165 765\n",
            "stat" to "cpu  1957 0 2877 93280 262 342 254 87 0 0\ncpu0 31 0 226 12027 82 10 4 9 0 0\nintr 127541\nctxt 140223\nbtime 1680020856\nprocesses 772\nprocs_running 2\nprocs_blocked 0\nsoftirq 75663\n",
            "uptime" to "124.08 932.80\n",
            "version" to "Linux version 6.17.0-PRoot-Distro (proot@kobrix) (gcc 13.3.0) #1 SMP PREEMPT_DYNAMIC\n",
            "vmstat" to "nr_free_pages 1743136\nnr_inactive_anon 179281\nnr_active_anon 7183\nnr_inactive_file 22858\nnr_active_file 51328\n",
            "cap_last_cap" to "40\n",
            "max_user_watches" to "4096\n"
        )
        sysFiles.forEach { (k, v) ->
            val f = File(sysDataDir, k)
            if (!f.exists()) f.writeText(v)
        }
    }

    private fun applyAndroidRootfsFixes() {
        val etc = File(rootfsDir, "etc").apply { mkdirs() }
        File(etc, "resolv.conf").writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n")
        File(etc, "hosts").writeText("127.0.0.1 localhost.localdomain localhost\n::1 localhost.localdomain localhost\n")

        // Disable APT seccomp/sandbox user switch & service auto-start inside PRoot.
        val aptConf = File(etc, "apt/apt.conf.d").apply { mkdirs() }
        File(aptConf, "01sandbox").writeText("APT::Sandbox::User \"root\";\nDir::Bin::methods \"/usr/lib/apt/methods\";\n")
        File(aptConf, "02no-recommends").writeText("APT::Install-Recommends \"0\";\nAPT::Install-Suggests \"0\";\n")

        val sbin = File(rootfsDir, "usr/sbin").apply { mkdirs() }
        File(sbin, "policy-rc.d").apply {
            writeText("#!/bin/sh\nexit 101\n")
            setExecutable(true, false)
        }

        // Ensure current Android UID exists in passwd/group so apt/dpkg never complain.
        val uid = android.os.Process.myUid()
        val passwd = File(etc, "passwd")
        if (passwd.exists() && !passwd.readText().contains(":$uid:")) {
            passwd.appendText("aid_app:x:$uid:$uid:AndroidApp:/:/sbin/nologin\n")
        }
        val group = File(etc, "group")
        if (group.exists() && !group.readText().contains(":$uid:")) {
            group.appendText("aid_app:x:$uid:root,aid_app\n")
        }

        File(rootfsDir, "root/.kobrix").mkdirs()
    }

    private fun buildProotProcess(
        prootExe: File,
        command: String,
        workDir: File,
        bindWorkspace: File? = null
    ): Process {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val loader = File(nativeDir, "libproot-loader.so")
        val args = mutableListOf(
            prootExe.absolutePath,
            "--link2symlink",
            "-0",
            "-r", rootfsDir.absolutePath,
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "-b", "${File(sysDataDir, "loadavg").absolutePath}:/proc/loadavg",
            "-b", "${File(sysDataDir, "stat").absolutePath}:/proc/stat",
            "-b", "${File(sysDataDir, "uptime").absolutePath}:/proc/uptime",
            "-b", "${File(sysDataDir, "version").absolutePath}:/proc/version",
            "-b", "${File(sysDataDir, "vmstat").absolutePath}:/proc/vmstat",
            "-b", "${File(sysDataDir, "cap_last_cap").absolutePath}:/proc/sys/kernel/cap_last_cap",
            "-b", "${File(sysDataDir, "max_user_watches").absolutePath}:/proc/sys/fs/inotify/max_user_watches",
            "-w", "/root"
        )
        if (bindWorkspace != null) {
            args += listOf("-b", "${bindWorkspace.absolutePath}:/workspace")
        }
        args += listOf(
            "/usr/bin/env", "-i",
            "HOME=/root",
            "TERM=xterm-256color",
            "LANG=C.UTF-8",
            "PATH=/usr/local/sbin:/usr/local/bin:/opt/node/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "/bin/bash", "-lc", command
        )

        return ProcessBuilder(args)
            .directory(workDir)
            .redirectErrorStream(true)
            .apply {
                val env = environment()
                env["PROOT_TMP_DIR"] = tmpDir.absolutePath
                env["LD_LIBRARY_PATH"] = "${libDir.absolutePath}:${nativeDir.absolutePath}"
                if (loader.exists()) {
                    loader.setExecutable(true, false)
                    env["PROOT_LOADER"] = loader.absolutePath
                }
            }
            .start()
    }

    private fun downloadFile(url: String, dest: File, onProgressMb: suspend (Long) -> Unit) {
        val req = Request.Builder().url(url).build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Download failed HTTP ${resp.code}")
            val body = resp.body ?: error("Empty download body")
            var total = 0L
            var lastMb = 0L
            body.byteStream().use { input ->
                FileOutputStream(dest).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        total += read
                        val mb = total / (1024 * 1024)
                        if (mb >= lastMb + 5) {
                            lastMb = mb
                            kotlinx.coroutines.runBlocking { onProgressMb(mb) }
                        }
                    }
                }
            }
        }
    }

    private fun extractTarXz(archive: File, destDir: File) {
        val destCanonical = destDir.canonicalPath
        val topPrefixRegex = Regex("""^ubuntu-[^/]+/""")
        FileInputStream(archive).use { fis ->
            BufferedInputStream(fis).use { bis ->
                XZInputStream(bis).use { xzis ->
                    TarArchiveInputStream(xzis).use { tis ->
                        var entry: TarArchiveEntry? = tis.nextEntry
                        while (entry != null) {
                            val rawName = entry.name.trimStart('.', '/')
                            val name = rawName.replaceFirst(topPrefixRegex, "")
                            if (name.isNotEmpty()) {
                                val outFile = File(destDir, name)
                                if (!outFile.canonicalPath.startsWith(destCanonical)) {
                                    entry = tis.nextEntry
                                    continue
                                }
                                when {
                                    entry.isDirectory -> outFile.mkdirs()
                                    entry.isSymbolicLink -> {
                                        outFile.parentFile?.mkdirs()
                                        runCatching {
                                            if (outFile.exists()) outFile.delete()
                                            Files.createSymbolicLink(outFile.toPath(), Paths.get(entry.linkName))
                                        }
                                    }
                                    else -> {
                                        outFile.parentFile?.mkdirs()
                                        FileOutputStream(outFile).use { fos -> tis.copyTo(fos) }
                                        if ((entry.mode and 0b001000000) != 0) {
                                            outFile.setExecutable(true, false)
                                        }
                                    }
                                }
                            }
                            entry = tis.nextEntry
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val UBUNTU_ROOTFS_URL =
            "https://github.com/termux/proot-distro/releases/download/v4.30.1/ubuntu-questing-aarch64-pd-v4.30.1.tar.xz"
    }
}
