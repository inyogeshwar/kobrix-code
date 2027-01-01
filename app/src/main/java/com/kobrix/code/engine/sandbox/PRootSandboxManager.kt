package com.kobrix.code.engine.sandbox

import android.content.Context
import android.system.Os
import com.kobrix.code.engine.service.ToolchainEvent
import com.kobrix.code.engine.service.ToolchainProtocolParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.tukaani.xz.XZInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Paths
import java.util.concurrent.TimeUnit

/**
 * Self-contained Android PRoot / uProot Linux subsystem manager.
 * Uses patched ARM64 native binaries (`libproot.so` -> `libtalloc.so` + `libandroid-shmem.so` + `libproot-loader.so`)
 * with automatic fallback to static `libuproot.so`, conditional `/proc` shims, `/dev/fd` + `/dev/shm` binds,
 * sticky `/tmp` (`01777`), and APT `_apt` sandbox override.
 */
class PRootSandboxManager(private val context: Context) {

    private val sandboxRoot = File(context.filesDir, "sandbox").apply { mkdirs() }
    private val rootfsDir = File(sandboxRoot, "ubuntu-rootfs")
    private val tmpDir = File(sandboxRoot, "tmp").apply { mkdirs() }
    private val fakeProcDir = File(sandboxRoot, "fake-proc").apply { mkdirs() }

    @Volatile
    private var preferUproot: Boolean = false

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun ubuntuRootfsDir(): File = rootfsDir

    fun isUbuntuReady(): Boolean {
        val bash = File(rootfsDir, "bin/bash")
        val usrBash = File(rootfsDir, "usr/bin/bash")
        return (bash.exists() && bash.length() > 0) ||
            (usrBash.exists() && usrBash.length() > 0) ||
            Files.isSymbolicLink(bash.toPath())
    }

    fun isCraftReady(): Boolean =
        File(rootfsDir, "usr/local/bin/craft-anything").exists() ||
            File(rootfsDir, "opt/craft-anything/craft-anything").exists() ||
            File(rootfsDir, "opt/craft-anything/package.json").exists() ||
            File(rootfsDir, "root/.local/bin/craft-anything").exists()

    fun isReaReady(): Boolean =
        File(rootfsDir, "usr/local/bin/rea").exists() ||
            File(rootfsDir, "opt/rea-npm/node_modules/.bin/rea").exists() ||
            File(rootfsDir, "opt/rea-npm/package.json").exists() ||
            File(rootfsDir, "root/.local/bin/rea").exists()

    fun isApkBuildKitReady(): Boolean =
        File(rootfsDir, "opt/android-sdk/.kobrix-ready").exists() ||
            (File(rootfsDir, "opt/android-sdk/build-tools").exists() && File(rootfsDir, "opt/android-sdk/platforms").exists())

    fun statusSummary(): String = when {
        isUbuntuReady() -> buildString {
            append(if (preferUproot) "Ubuntu 24.04 uProot Ready" else "Ubuntu 24.04 PRoot Ready")
            if (isApkBuildKitReady()) append(" · APK BuildKit")
            if (isCraftReady()) append(" · Craft")
            if (isReaReady()) append(" · REA")
        }
        else -> "Phone Shell (Install Ubuntu PRoot in Settings)"
    }

    suspend fun installUbuntuRootfs(onEvent: suspend (ToolchainEvent) -> Unit): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                onEvent(ToolchainEvent.Step(1, 4, "Checking Android native PRoot / uProot binaries"))
                val nativeDir = File(context.applicationInfo.nativeLibraryDir)
                val prootExe = File(nativeDir, "libproot.so")
                val uprootExe = File(nativeDir, "libuproot.so")
                if (!prootExe.exists() && !uprootExe.exists()) {
                    error("Neither libproot.so nor libuproot.so found in ${nativeDir.absolutePath}")
                }

                if (rootfsDir.exists()) {
                    onEvent(ToolchainEvent.Log("Cleaning previous incomplete rootfs…"))
                    rootfsDir.deleteRecursively()
                }
                rootfsDir.mkdirs()

                onEvent(ToolchainEvent.Step(2, 4, "Downloading Ubuntu 24.04.5 LTS ARM64 (29 MB)"))
                val archive = File(tmpDir, "ubuntu-base-24.04.5-arm64.tar.gz")
                var lastPct = -1L
                runCatching {
                    downloadFile(UBUNTU_BASE_URL, archive) { downloaded, total ->
                        if (total > 0) {
                            val pct = (downloaded * 100L) / total
                            if (pct >= lastPct + 10) {
                                lastPct = pct
                                runBlocking {
                                    onEvent(ToolchainEvent.Log("Downloading Ubuntu 24.04… $pct% (${downloaded / (1024 * 1024)} MB)"))
                                }
                            }
                        } else {
                            val mb = downloaded / (1024 * 1024)
                            if (mb > lastPct) {
                                lastPct = mb
                                runBlocking {
                                    onEvent(ToolchainEvent.Log("Downloading Ubuntu 24.04… $mb MB"))
                                }
                            }
                        }
                    }
                }.getOrElse { primaryErr ->
                    onEvent(ToolchainEvent.Warn("Primary mirror slow (${primaryErr.message}); trying backup mirror…"))
                    downloadFile(UBUNTU_PROOT_FALLBACK_URL, File(tmpDir, "ubuntu-fallback.tar.xz")) { downloaded, _ ->
                        val mb = downloaded / (1024 * 1024)
                        if (mb > lastPct) {
                            lastPct = mb
                            runBlocking {
                                onEvent(ToolchainEvent.Log("Downloading fallback rootfs… $mb MB"))
                            }
                        }
                    }
                }

                onEvent(ToolchainEvent.Step(3, 4, "Extracting rootfs, symlinks & permissions"))
                val xzFallback = File(tmpDir, "ubuntu-fallback.tar.xz")
                if (archive.exists() && archive.length() > 1_000_000L) {
                    extractTarArchive(archive, rootfsDir, isXz = false)
                    archive.delete()
                } else if (xzFallback.exists() && xzFallback.length() > 1_000_000L) {
                    extractTarArchive(xzFallback, rootfsDir, isXz = true)
                    xzFallback.delete()
                } else {
                    error("Downloaded Ubuntu archive is missing or corrupted")
                }

                ensureRuntimeConfig()
                if (!isUbuntuReady()) {
                    error("Ubuntu extraction finished without /bin/bash")
                }

                onEvent(ToolchainEvent.Step(4, 4, "Verifying sandbox shell & Kobrix CLI"))
                val (exit, out) = runVerifiedProbe(onEvent)
                if (exit != 0) {
                    error("Rootfs verification failed (exit $exit): $out")
                }
                onEvent(ToolchainEvent.Log(out.lines().joinToString(" · ")))
                onEvent(ToolchainEvent.Done)
            }
        }

    private suspend fun runVerifiedProbe(onEvent: suspend (ToolchainEvent) -> Unit): Pair<Int, String> {
        val probeCmd = "uname -m && cat /etc/os-release | head -n 2 && kobrix --version"
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val prootExe = File(nativeDir, "libproot.so")
        val uprootExe = File(nativeDir, "libuproot.so")

        if (prootExe.exists()) {
            val proc = buildGuestProcess(useUproot = false, command = probeCmd, workDir = sandboxRoot, bindWorkspace = null)
            val out = proc.inputStream.bufferedReader().readText().trim()
            val exit = proc.waitFor()
            if (exit == 0) {
                preferUproot = false
                return 0 to out
            }
            onEvent(ToolchainEvent.Warn("PRoot probe returned $exit ($out); trying static uProot engine…"))
            if (!uprootExe.exists()) return exit to out
        }

        if (uprootExe.exists()) {
            val proc = buildGuestProcess(useUproot = true, command = probeCmd, workDir = sandboxRoot, bindWorkspace = null)
            val out = proc.inputStream.bufferedReader().readText().trim()
            val exit = proc.waitFor()
            if (exit == 0) {
                preferUproot = true
            }
            return exit to out
        }

        return 1 to "No working PRoot/uProot binary available"
    }

    suspend fun runToolchainScript(
        assetPath: String,
        onEvent: suspend (ToolchainEvent) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val scriptText = runCatching {
            context.assets.open(assetPath).bufferedReader().use { it.readText() }
        }.getOrElse { return@withContext Result.failure(it) }
        runScriptText(scriptText, onEvent)
    }

    suspend fun runScriptText(
        scriptText: String,
        onEvent: suspend (ToolchainEvent) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isUbuntuReady()) {
                val bootRes = installUbuntuRootfs(onEvent)
                if (bootRes.isFailure) {
                    error("Ubuntu PRoot prerequisite failed: ${bootRes.exceptionOrNull()?.message}")
                }
            }
            ensureRuntimeConfig()

            // Write script directly inside rootfs /tmp so we never shadow rootfs /tmp permissions
            val guestTmpDir = File(rootfsDir, "tmp").apply { mkdirs() }
            val scriptName = "run_${System.currentTimeMillis()}.sh"
            val scriptFile = File(guestTmpDir, scriptName)
            scriptFile.writeText(scriptText.replace("\r\n", "\n"))
            scriptFile.setExecutable(true, false)

            val tailLines = ArrayDeque<String>(24)
            var lastStepFailure: String? = null
            val proc = buildGuestProcess(
                useUproot = preferUproot,
                command = "bash /tmp/$scriptName",
                workDir = sandboxRoot,
                bindWorkspace = null
            )
            proc.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { rawLine ->
                    val line = rawLine.trimEnd()
                    if (line.isNotBlank()) {
                        if (tailLines.size >= 20) tailLines.removeFirst()
                        tailLines.addLast(line)
                    }
                    val ev = ToolchainProtocolParser.parseLine(line)
                    if (ev is ToolchainEvent.Fail) {
                        lastStepFailure = ev.message
                    }
                    runBlocking { onEvent(ev) }
                }
            }
            val code = proc.waitFor()
            scriptFile.delete()
            if (code != 0) {
                val reason = lastStepFailure ?: tailLines.lastOrNull() ?: "Unknown error"
                val snippet = tailLines.takeLast(5).joinToString(" | ")
                onEvent(ToolchainEvent.Fail("Exit $code: $reason"))
                error("Setup exited with code $code ($snippet)")
            }
            onEvent(ToolchainEvent.Done)
        }
    }

    suspend fun exec(command: String, workspaceDir: File, timeoutSec: Long = 90L): String = withContext(Dispatchers.IO) {
        if (isUbuntuReady()) {
            val nativeDir = File(context.applicationInfo.nativeLibraryDir)
            if (File(nativeDir, "libproot.so").exists() || File(nativeDir, "libuproot.so").exists()) {
                return@withContext runCatching {
                    ensureRuntimeConfig()
                    val proc = buildGuestProcess(
                        useUproot = preferUproot,
                        command = command,
                        workDir = workspaceDir,
                        bindWorkspace = workspaceDir
                    )
                    collectProcessWithTimeout(proc, timeoutSec)
                }.getOrElse { "PRoot error: ${it.message}\n${execDirectSh(command, workspaceDir, timeoutSec)}" }
            }
        }
        execDirectSh(command, workspaceDir, timeoutSec)
    }

    fun startBackground(command: String, workspaceDir: File): Process {
        if (isUbuntuReady()) {
            val nativeDir = File(context.applicationInfo.nativeLibraryDir)
            if (File(nativeDir, "libproot.so").exists() || File(nativeDir, "libuproot.so").exists()) {
                ensureRuntimeConfig()
                return buildGuestProcess(
                    useUproot = preferUproot,
                    command = command,
                    workDir = workspaceDir,
                    bindWorkspace = workspaceDir
                )
            }
        }
        val pb = ProcessBuilder("/system/bin/sh", "-c", command)
            .directory(workspaceDir)
            .redirectErrorStream(true)
        pb.environment()["HOME"] = workspaceDir.absolutePath
        return pb.start()
    }

    private fun collectProcessWithTimeout(proc: Process, timeoutSec: Long): String {
        val output = StringBuilder()
        val readerThread = Thread {
            runCatching {
                proc.inputStream.bufferedReader().use { r ->
                    val buf = CharArray(4096)
                    while (true) {
                        val n = r.read(buf)
                        if (n <= 0) break
                        if (output.length < 250_000) {
                            output.append(buf, 0, n)
                        }
                    }
                }
            }
        }.apply { isDaemon = true; start() }

        val finished = proc.waitFor(timeoutSec.coerceIn(5L, 600L), TimeUnit.SECONDS)
        if (!finished) {
            proc.destroyForcibly()
            readerThread.join(1000)
            val partial = output.toString().trimEnd()
            return if (partial.isBlank()) {
                "[timed out after ${timeoutSec}s — use start_background for long-running servers/builds]"
            } else {
                "$partial\n\n[timed out after ${timeoutSec}s — use start_background for long-running servers/builds]"
            }
        }
        readerThread.join(1500)
        val exit = proc.exitValue()
        val text = output.toString().trimEnd()
        return if (text.isBlank()) "[exit $exit]" else if (exit == 0) text else "$text\n[exit $exit]"
    }

    private fun execDirectSh(command: String, workspaceDir: File, timeoutSec: Long = 90L): String {
        val pb = ProcessBuilder("/system/bin/sh", "-c", command)
            .directory(workspaceDir)
            .redirectErrorStream(true)
        pb.environment()["HOME"] = workspaceDir.absolutePath
        return collectProcessWithTimeout(pb.start(), timeoutSec)
    }

    private fun ensureRuntimeConfig() {
        tmpDir.mkdirs()
        fakeProcDir.mkdirs()

        listOf("dev", "proc", "sys", "tmp", "root", "root/.local/bin", "workspace", "usr/local/bin", "etc/apt/apt.conf.d").forEach {
            File(rootfsDir, it).mkdirs()
        }
        runCatching { Os.chmod(File(rootfsDir, "tmp").absolutePath, "1777".toInt(8)) }
            .onFailure { File(rootfsDir, "tmp").setExecutable(true, false) }

        val resolv = File(rootfsDir, "etc/resolv.conf")
        runCatching { Files.deleteIfExists(resolv.toPath()) }
        resolv.parentFile?.mkdirs()
        val liveDns = runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            cm?.getLinkProperties(cm.activeNetwork)?.dnsServers
                ?.mapNotNull { it.hostAddress?.substringBefore('%') }
                ?.filter { it.isNotBlank() && it != "127.0.0.1" && it != "127.0.0.53" && it != "::1" }
                .orEmpty()
        }.getOrDefault(emptyList())
        val dnsList = (liveDns + listOf("8.8.8.8", "1.1.1.1", "8.8.4.4", "9.9.9.9")).distinct().take(6)
        resolv.writeText(
            dnsList.joinToString("\n") { "nameserver $it" } + "\noptions timeout:3 attempts:3\n"
        )

        val nsswitch = File(rootfsDir, "etc/nsswitch.conf")
        if (nsswitch.exists() && !Files.isSymbolicLink(nsswitch.toPath())) {
            val fixed = runCatching {
                nsswitch.readLines().joinToString("\n") { line ->
                    if (line.trimStart().startsWith("hosts:")) "hosts: files dns" else line
                } + "\n"
            }.getOrNull()
            if (fixed != null) nsswitch.writeText(fixed)
        } else {
            runCatching { Files.deleteIfExists(nsswitch.toPath()) }
            nsswitch.writeText("passwd: files\ngroup: files\nshadow: files\nhosts: files dns\n")
        }

        val hosts = File(rootfsDir, "etc/hosts")
        if (!hosts.exists()) {
            hosts.writeText("127.0.0.1 localhost\n::1 localhost ip6-localhost\n")
        }

        val aptConf = File(rootfsDir, "etc/apt/apt.conf.d/99kobrix-proot")
        aptConf.writeText(
            """
            APT::Sandbox::User "root";
            Acquire::ForceIPv4 "true";
            Acquire::Retries "3";
            Acquire::http::Timeout "30";
            Acquire::https::Timeout "30";
            """.trimIndent() + "\n"
        )

        listOf(
            "bin/bash", "bin/sh", "usr/bin/bash", "usr/bin/sh", "usr/bin/env",
            "usr/bin/apt-get", "usr/bin/dpkg", "bin/ls", "bin/mkdir", "bin/rm", "bin/cp", "bin/mv"
        ).forEach { rel ->
            val f = File(rootfsDir, rel)
            if (f.exists() && !Files.isSymbolicLink(f.toPath())) {
                f.setExecutable(true, false)
            }
        }

        val kobrixCli = File(rootfsDir, "usr/local/bin/kobrix")
        kobrixCli.writeText(KOBRIX_CLI_SCRIPT)
        kobrixCli.setExecutable(true, false)

        writeFakeProcFiles()
    }

    private fun writeFakeProcFiles() {
        val shims = mapOf(
            "loadavg" to "0.35 0.28 0.22 1/128 1234\n",
            "stat" to "cpu  1000 0 800 50000 0 0 0 0 0 0\nintr 0\nctxt 10000\nbtime 1700000000\nprocesses 500\nprocs_running 1\nprocs_blocked 0\n",
            "uptime" to "1234.56 4567.89\n",
            "version" to "Linux version 6.6.0-Kobrix (gcc 13.2.0) #1 SMP PREEMPT\n",
            "vmstat" to "nr_free_pages 200000\npgpgin 1000\npgpgout 1000\n",
            "cap_last_cap" to "40\n"
        )
        shims.forEach { (name, body) ->
            val f = File(fakeProcDir, name)
            if (!f.exists()) f.writeText(body)
        }
    }

    private fun canReadHostProc(path: String): Boolean = runCatching {
        File(path).inputStream().use { it.read() } >= 0
    }.getOrDefault(false)

    private fun buildGuestProcess(
        useUproot: Boolean,
        command: String,
        workDir: File,
        bindWorkspace: File? = null
    ): Process {
        val nativeDir = File(context.applicationInfo.nativeLibraryDir)
        val loader = File(nativeDir, "libproot-loader.so")
        val exeFile = if (useUproot && File(nativeDir, "libuproot.so").exists()) {
            File(nativeDir, "libuproot.so")
        } else {
            File(nativeDir, "libproot.so")
        }
        val usingUproot = exeFile.name == "libuproot.so"

        val args = if (usingUproot) {
            mutableListOf(
                exeFile.absolutePath,
                "--kill-on-exit",
                "--kernel-release=6.6.0-Kobrix",
                "-0",
                "-r", rootfsDir.absolutePath
            )
        } else {
            mutableListOf(
                exeFile.absolutePath,
                "--kill-on-exit",
                "--link2symlink",
                "--sysvipc",
                "-L",
                "--kernel-release=6.6.0-Kobrix",
                "-0",
                "-r", rootfsDir.absolutePath
            )
        }

        val rootTmp = File(rootfsDir, "tmp").apply { mkdirs() }
        args += listOf(
            "-b", "/dev",
            "-b", "/proc",
            "-b", "/sys",
            "-b", "/proc/self/fd:/dev/fd",
            "-b", "/proc/self/fd/0:/dev/stdin",
            "-b", "/proc/self/fd/1:/dev/stdout",
            "-b", "/proc/self/fd/2:/dev/stderr",
            "-b", "${rootTmp.absolutePath}:/dev/shm"
        )

        listOf("loadavg", "stat", "uptime", "version", "vmstat").forEach { name ->
            if (!canReadHostProc("/proc/$name")) {
                args += listOf("-b", "${File(fakeProcDir, name).absolutePath}:/proc/$name")
            }
        }
        if (!canReadHostProc("/proc/sys/kernel/cap_last_cap")) {
            args += listOf("-b", "${File(fakeProcDir, "cap_last_cap").absolutePath}:/proc/sys/kernel/cap_last_cap")
        }
        if (File("/storage").exists()) args += listOf("-b", "/storage")
        if (File("/sdcard").exists()) args += listOf("-b", "/sdcard")

        val guestCwd = if (bindWorkspace != null) {
            args += listOf("-b", "${bindWorkspace.absolutePath}:/workspace")
            "/workspace"
        } else {
            "/root"
        }
        args += listOf("-w", guestCwd)
        if (usingUproot) args += "--"

        val envExe = if (File(rootfsDir, "usr/bin/env").exists() || Files.isSymbolicLink(File(rootfsDir, "usr/bin/env").toPath())) {
            "/usr/bin/env"
        } else {
            "/bin/env"
        }
        val bashExe = when {
            File(rootfsDir, "bin/bash").exists() || Files.isSymbolicLink(File(rootfsDir, "bin/bash").toPath()) -> "/bin/bash"
            File(rootfsDir, "usr/bin/bash").exists() -> "/usr/bin/bash"
            else -> "/bin/sh"
        }

        val androidHome = if (isApkBuildKitReady()) "ANDROID_HOME=/opt/android-sdk" else "KOBRIX_MOBILE=1"
        val javaHome = File(rootfsDir, "usr/lib/jvm").listFiles()?.firstOrNull { it.isDirectory && it.name.contains("17") }?.let {
            "/usr/lib/jvm/${it.name}"
        } ?: "/usr/lib/jvm/default-java"

        args += listOf(
            envExe, "-i",
            "HOME=/root",
            "USER=root",
            "TERM=xterm-256color",
            "LANG=C.UTF-8",
            "TMPDIR=/tmp",
            "DEBIAN_FRONTEND=noninteractive",
            "JAVA_HOME=$javaHome",
            androidHome,
            "PATH=/root/.local/bin:/opt/node/bin:/opt/gradle/bin:/opt/craft-anything:/opt/rea-npm/node_modules/.bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            bashExe, "-c", command
        )

        return ProcessBuilder(args)
            .directory(workDir)
            .redirectErrorStream(true)
            .apply {
                val env = environment()
                if (usingUproot) {
                    env["UPROOT_TMP_DIR"] = tmpDir.absolutePath
                } else {
                    env["PROOT_NO_SECCOMP"] = "1"
                    env["PROOT_TMP_DIR"] = tmpDir.absolutePath
                    env["LD_LIBRARY_PATH"] = nativeDir.absolutePath
                    if (loader.exists()) {
                        loader.setExecutable(true, false)
                        env["PROOT_LOADER"] = loader.absolutePath
                    }
                }
            }
            .start()
    }

    private fun downloadFile(url: String, dest: File, onProgress: (Long, Long) -> Unit) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KobrixCode/1.3 Android-PRoot")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} downloading $url")
            val body = resp.body ?: error("Empty download body")
            val totalLen = body.contentLength()
            var total = 0L
            body.byteStream().use { input ->
                FileOutputStream(dest).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        total += read
                        onProgress(total, totalLen)
                    }
                }
            }
        }
    }

    private fun extractTarArchive(archive: File, destDir: File, isXz: Boolean) {
        val destCanonical = destDir.canonicalPath
        val topPrefixRegex = Regex("""^ubuntu-[^/]+/""")
        val deferredHardLinks = mutableListOf<Pair<File, File>>()

        FileInputStream(archive).use { fis ->
            BufferedInputStream(fis, 64 * 1024).use { bis ->
                val decompressed: InputStream = if (isXz) XZInputStream(bis) else GzipCompressorInputStream(bis)
                decompressed.use { ds ->
                    TarArchiveInputStream(ds).use { tis ->
                        var entry: TarArchiveEntry? = tis.nextEntry
                        while (entry != null) {
                            val rawName = entry.name.trimStart('.', '/')
                            val cleanName = if (isXz) rawName.replaceFirst(topPrefixRegex, "") else rawName
                            if (cleanName.isNotEmpty() && !cleanName.startsWith("dev/")) {
                                val outFile = File(destDir, cleanName)
                                val canonical = runCatching { outFile.canonicalPath }.getOrNull()
                                if (canonical == null || !canonical.startsWith(destCanonical)) {
                                    entry = tis.nextEntry
                                    continue
                                }
                                when {
                                    entry.isDirectory -> {
                                        outFile.mkdirs()
                                        runCatching { Os.chmod(outFile.absolutePath, entry.mode and 0xFFF) }
                                    }
                                    entry.isSymbolicLink -> {
                                        outFile.parentFile?.mkdirs()
                                        runCatching {
                                            Files.deleteIfExists(outFile.toPath())
                                            Os.symlink(entry.linkName, outFile.absolutePath)
                                        }.onFailure {
                                            runCatching {
                                                Files.createSymbolicLink(outFile.toPath(), Paths.get(entry.linkName))
                                            }
                                        }
                                    }
                                    entry.isLink -> {
                                        val linkTargetName = entry.linkName.trimStart('.', '/')
                                            .let { if (isXz) it.replaceFirst(topPrefixRegex, "") else it }
                                        val targetFile = File(destDir, linkTargetName)
                                        outFile.parentFile?.mkdirs()
                                        if (targetFile.exists()) {
                                            createHardLinkOrCopy(targetFile, outFile)
                                        } else {
                                            deferredHardLinks.add(targetFile to outFile)
                                        }
                                    }
                                    else -> {
                                        outFile.parentFile?.mkdirs()
                                        if (Files.isSymbolicLink(outFile.toPath())) {
                                            Files.deleteIfExists(outFile.toPath())
                                        }
                                        FileOutputStream(outFile).use { fos -> tis.copyTo(fos) }
                                        val mode = entry.mode and 0xFFF
                                        runCatching { Os.chmod(outFile.absolutePath, mode) }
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

        for ((target, link) in deferredHardLinks) {
            if (target.exists()) {
                createHardLinkOrCopy(target, link)
            }
        }
    }

    private fun createHardLinkOrCopy(target: File, link: File) {
        runCatching {
            if (link.exists()) link.delete()
            Os.link(target.absolutePath, link.absolutePath)
        }.onFailure {
            runCatching {
                target.copyTo(link, overwrite = true)
                if (target.canExecute()) link.setExecutable(true, false)
            }
        }
    }

    companion object {
        const val UBUNTU_BASE_URL =
            "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.5-base-arm64.tar.gz"
        const val UBUNTU_PROOT_FALLBACK_URL =
            "https://github.com/termux/proot-distro/releases/download/v4.30.1/ubuntu-noble-aarch64-pd-v4.30.1.tar.xz"

        private val KOBRIX_CLI_SCRIPT = """
#!/usr/bin/env bash
set -e
VERSION="1.3.1-mobile"
case "${'$'}{1:-status}" in
  --version|-v)
    echo "kobrix-cli ${'$'}VERSION (on-device ARM64 sandbox)"
    ;;
  doctor|env)
    echo "=== Kobrix CLI Environment ==="
    echo "Arch: ${'$'}(uname -m) | Kernel: ${'$'}(uname -r)"
    command -v bash >/dev/null && echo "bash: OK" || echo "bash: MISSING"
    command -v curl >/dev/null && echo "curl: OK" || echo "curl: MISSING"
    command -v python3 >/dev/null && echo "python3: ${'$'}(python3 --version)" || echo "python3: not installed"
    command -v node >/dev/null && echo "node: ${'$'}(node -v)" || echo "node: not installed"
    command -v java >/dev/null && echo "java: ${'$'}(java -version 2>&1 | head -n 1)" || echo "java: not installed"
    command -v gradle >/dev/null && echo "gradle: OK" || echo "gradle: not installed"
    command -v craft-anything >/dev/null && echo "craft-anything: OK" || echo "craft-anything: not installed"
    command -v rea >/dev/null && echo "rea: OK" || echo "rea: not installed"
    ;;
  --help|-h|help)
    echo "Kobrix CLI Agent (${'$'}VERSION) — Native On-Device Runner"
    echo "Usage: kobrix [doctor|env|--version|--help]"
    ;;
  *)
    echo "kobrix-cli ${'$'}VERSION ready in ${'$'}(pwd)"
    ;;
esac
""".trimStart()
    }
}
