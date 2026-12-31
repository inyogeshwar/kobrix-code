package com.kobrix.code.engine.sandbox

import android.content.Context
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class BootstrapArchiveReport(
    val fileName: String,
    val compressedBytes: Long,
    val entryCount: Int,
    val hasGlibc: Boolean,
    val hasNode: Boolean,
    val hasPython: Boolean,
    val hasGit: Boolean,
    val hasAgy: Boolean,
    val hasOpenCode: Boolean
)

/**
 * Kobrix Bootstrap Manager for portable `usr/` + `home/` ARM64 environment archives.
 *
 * Key advantages:
 * - Lives cleanly inside Kobrix's own sandbox (`filesDir/bootstrap/`).
 * - Automatically relocates legacy Android shell prefixes to Kobrix's `PREFIX` and `HOME`.
 * - Supports minimal ARM64 glibc overlays (`glibc-min-arm64.tar`) so glibc-linked binaries
 *   execute directly with `ld-linux-aarch64.so.1`.
 * - Preserves Unix mode bits, handles symlinks safely, blocks zip-slip traversal, and provides
 *   secret-safe export packaging.
 */
class BootstrapManager(private val context: Context) {

    val bootstrapRoot: File = File(context.filesDir, "bootstrap").apply { mkdirs() }
    val prefixDir: File = File(bootstrapRoot, "usr")
    val homeDir: File = File(bootstrapRoot, "home")
    val tmpDir: File = File(prefixDir, "tmp")
    val glibcDir: File = File(prefixDir, "glibc")

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun isReady(): Boolean {
        val bash = File(prefixDir, "bin/bash")
        val sh = File(prefixDir, "bin/sh")
        return (bash.exists() && bash.length() > 0) || (sh.exists() && sh.length() > 0)
    }

    fun isGlibcReady(): Boolean =
        File(glibcDir, "lib/ld-linux-aarch64.so.1").exists() &&
            File(glibcDir, "lib/libc.so.6").exists()

    fun statusSummary(): String = when {
        isReady() -> buildString {
            append("Kobrix Bootstrap Ready")
            if (isGlibcReady()) append(" · glibc")
            if (File(prefixDir, "bin/node").exists()) append(" · node")
            if (File(prefixDir, "bin/python3").exists()) append(" · py3")
            if (File(prefixDir, "bin/git").exists()) append(" · git")
            if (File(homeDir, ".local/bin/agy").exists()) append(" · agy")
            if (File(prefixDir, "bin/opencode").exists() || File(homeDir, ".local/bin/opencode").exists()) {
                append(" · opencode")
            }
        }
        else -> "Not installed (import bootrapz_*.zip or use Ubuntu PRoot)"
    }

    /**
     * Inspects a bootstrap `.zip` archive without extracting it.
     */
    suspend fun inspectArchive(zipFile: File): Result<BootstrapArchiveReport> = withContext(Dispatchers.IO) {
        runCatching {
            if (!zipFile.isFile) error("Archive not found: ${zipFile.absolutePath}")
            var entries = 0
            var hasGlibc = false
            var hasNode = false
            var hasPython = false
            var hasGit = false
            var hasAgy = false
            var hasOpenCode = false

            ZipFile.builder().setFile(zipFile).get().use { zf ->
                val it = zf.entries
                while (it.hasMoreElements()) {
                    val name = it.nextElement().name
                    entries++
                    when {
                        name.endsWith("glibc/lib/ld-linux-aarch64.so.1") -> hasGlibc = true
                        name == "usr/bin/node" -> hasNode = true
                        name.startsWith("usr/bin/python3") -> hasPython = true
                        name == "usr/bin/git" -> hasGit = true
                        name == "home/.local/bin/agy" -> hasAgy = true
                        name == "usr/bin/opencode" || name == "home/.local/bin/opencode" -> hasOpenCode = true
                    }
                }
            }

            BootstrapArchiveReport(
                fileName = zipFile.name,
                compressedBytes = zipFile.length(),
                entryCount = entries,
                hasGlibc = hasGlibc,
                hasNode = hasNode,
                hasPython = hasPython,
                hasGit = hasGit,
                hasAgy = hasAgy,
                hasOpenCode = hasOpenCode
            )
        }
    }

    /**
     * Extracts a `usr/` + `home/` bootstrap ZIP into Kobrix's own sandbox root with
     * zip-slip protection, symlink restoration, executable bits, and prefix relocation.
     */
    suspend fun installFromZip(
        zipFile: File,
        onProgress: (percent: Int, message: String) -> Unit = { _, _ -> }
    ): Result<BootstrapArchiveReport> = withContext(Dispatchers.IO) {
        runCatching {
            val report = inspectArchive(zipFile).getOrThrow()
            onProgress(0, "Preparing Kobrix bootstrap root (${report.entryCount} entries)…")

            if (bootstrapRoot.exists()) {
                bootstrapRoot.deleteRecursively()
            }
            bootstrapRoot.mkdirs()
            val rootCanonical = bootstrapRoot.canonicalPath

            var extracted = 0
            var lastPct = -1

            ZipFile.builder().setFile(zipFile).get().use { zf ->
                val it = zf.entries
                while (it.hasMoreElements()) {
                    val entry: ZipArchiveEntry = it.nextElement()
                    val cleanName = entry.name.trimStart('.', '/').replace('\\', '/')
                    if (cleanName.isNotEmpty()) {
                        val outFile = File(bootstrapRoot, cleanName)
                        val canonical = runCatching { outFile.canonicalPath }.getOrNull()
                        if (canonical != null && canonical.startsWith(rootCanonical)) {
                            extractZipEntry(zf, entry, outFile)
                        }
                    }
                    extracted++
                    val pct = if (report.entryCount > 0) (extracted * 100) / report.entryCount else 100
                    if (pct >= lastPct + 5 || extracted == report.entryCount) {
                        lastPct = pct
                        onProgress(pct.coerceIn(0, 100), "Extracting $pct% ($extracted/${report.entryCount})")
                    }
                }
            }

            tmpDir.mkdirs()
            prefixDir.mkdirs()
            homeDir.mkdirs()
            relocateTermuxPrefixes()
            ensureExecutableDirs()

            onProgress(100, "Kobrix bootstrap ready (${statusSummary()})")
            report
        }
    }

    /**
     * Extracts a minimal ARM64 glibc tarball (e.g. `glibc-min-arm64.tar`) into `usr/glibc/`.
     */
    suspend fun installGlibcOverlay(tarFile: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!tarFile.isFile) error("glibc tarball not found: ${tarFile.absolutePath}")
            glibcDir.mkdirs()
            val destCanonical = glibcDir.canonicalPath

            FileInputStream(tarFile).use { fis ->
                BufferedInputStream(fis, 64 * 1024).use { bis ->
                    TarArchiveInputStream(bis).use { tis ->
                        var entry: TarArchiveEntry? = tis.nextEntry
                        while (entry != null) {
                            val clean = entry.name.trimStart('.', '/').removePrefix("glibc/")
                            if (clean.isNotEmpty()) {
                                val outFile = File(glibcDir, clean)
                                val canonical = runCatching { outFile.canonicalPath }.getOrNull()
                                if (canonical != null && canonical.startsWith(destCanonical)) {
                                    when {
                                        entry.isDirectory -> outFile.mkdirs()
                                        entry.isSymbolicLink -> {
                                            outFile.parentFile?.mkdirs()
                                            runCatching {
                                                Files.deleteIfExists(outFile.toPath())
                                                Os.symlink(entry.linkName, outFile.absolutePath)
                                            }
                                        }
                                        else -> {
                                            outFile.parentFile?.mkdirs()
                                            FileOutputStream(outFile).use { fos -> tis.copyTo(fos) }
                                            runCatching { Os.chmod(outFile.absolutePath, entry.mode and 0xFFF) }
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

    fun buildEnvironment(workspaceDir: File? = null): Map<String, String> {
        val bin = File(prefixDir, "bin").absolutePath
        val applets = File(prefixDir, "bin/applets").absolutePath
        val localBin = File(homeDir, ".local/bin").absolutePath
        val env = linkedMapOf(
            "PREFIX" to prefixDir.absolutePath,
            "HOME" to homeDir.absolutePath,
            "TMPDIR" to tmpDir.absolutePath,
            "PATH" to "$localBin:$bin:$applets:/system/bin:/system/xbin",
            "LD_LIBRARY_PATH" to File(prefixDir, "lib").absolutePath,
            "TERM" to "xterm-256color",
            "COLORTERM" to "truecolor",
            "LANG" to "C.UTF-8",
            "LC_ALL" to "C.UTF-8",
            "SHELL" to if (File(prefixDir, "bin/bash").exists()) {
                File(prefixDir, "bin/bash").absolutePath
            } else {
                "/system/bin/sh"
            },
            "KOBRIX_BOOTSTRAP" to "1"
        )
        if (workspaceDir != null) {
            env["KOBRIX_WORKSPACE"] = workspaceDir.absolutePath
        }
        if (isGlibcReady()) {
            env["KOBRIX_GLIBC_LOADER"] = File(glibcDir, "lib/ld-linux-aarch64.so.1").absolutePath
            env["KOBRIX_GLIBC_LIB"] = File(glibcDir, "lib").absolutePath
        }
        return env
    }

    suspend fun exec(command: String, workspaceDir: File, timeoutSec: Long = 90L): String =
        withContext(Dispatchers.IO) {
            val shell = when {
                File(prefixDir, "bin/bash").exists() -> File(prefixDir, "bin/bash").absolutePath
                File(prefixDir, "bin/sh").exists() -> File(prefixDir, "bin/sh").absolutePath
                else -> "/system/bin/sh"
            }
            val pb = ProcessBuilder(shell, "-c", command)
                .directory(workspaceDir)
                .redirectErrorStream(true)
            pb.environment().putAll(buildEnvironment(workspaceDir))

            val proc = pb.start()
            val output = StringBuilder()
            val reader = Thread {
                runCatching {
                    proc.inputStream.bufferedReader().use { r ->
                        val buf = CharArray(4096)
                        while (true) {
                            val n = r.read(buf)
                            if (n <= 0) break
                            if (output.length < 250_000) output.append(buf, 0, n)
                        }
                    }
                }
            }.apply { isDaemon = true; start() }

            val finished = proc.waitFor(timeoutSec.coerceIn(5L, 600L), TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                reader.join(1000)
                return@withContext "${output.toString().trimEnd()}\n[timed out after ${timeoutSec}s]"
            }
            reader.join(1500)
            val exit = proc.exitValue()
            val text = output.toString().trimEnd()
            if (text.isBlank()) "[exit $exit]" else if (exit == 0) text else "$text\n[exit $exit]"
        }

    /**
     * Packages Kobrix's `usr/` + `home/` into a portable ZIP, excluding sockets, caches,
     * SSH keys, OAuth tokens, and shell history files.
     */
    suspend fun exportBootstrap(outputZip: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            outputZip.parentFile?.mkdirs()
            val rootCanonical = bootstrapRoot.canonicalFile
            ZipOutputStream(FileOutputStream(outputZip)).use { zos ->
                listOf(prefixDir, homeDir).filter { it.isDirectory }.forEach { base ->
                    base.walkTopDown()
                        .onEnter { dir ->
                            val rel = dir.relativeTo(rootCanonical).path.replace('\\', '/')
                            !shouldExclude(rel)
                        }
                        .filter { it.isFile }
                        .forEach { file ->
                            val rel = file.relativeTo(rootCanonical).path.replace('\\', '/')
                            if (shouldExclude(rel)) return@forEach
                            zos.putNextEntry(ZipEntry(rel))
                            FileInputStream(file).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                }
            }
            outputZip
        }
    }

    private fun extractZipEntry(zf: ZipFile, entry: ZipArchiveEntry, outFile: File) {
        val mode = entry.unixMode
        val isSymlink = (mode and 0xF000) == 0xA000
        when {
            entry.isDirectory -> {
                outFile.mkdirs()
                if (mode > 0) runCatching { Os.chmod(outFile.absolutePath, mode and 0xFFF) }
            }
            isSymlink -> {
                outFile.parentFile?.mkdirs()
                val linkTarget = zf.getInputStream(entry).bufferedReader().use { it.readText().trim() }
                if (linkTarget.isNotEmpty()) {
                    runCatching {
                        Files.deleteIfExists(outFile.toPath())
                        Os.symlink(linkTarget, outFile.absolutePath)
                    }
                }
            }
            else -> {
                outFile.parentFile?.mkdirs()
                if (Files.isSymbolicLink(outFile.toPath())) {
                    Files.deleteIfExists(outFile.toPath())
                }
                zf.getInputStream(entry).use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                }
                if (mode > 0) {
                    runCatching { Os.chmod(outFile.absolutePath, mode and 0xFFF) }
                }
            }
        }
    }

    private fun relocateTermuxPrefixes() {
        val newBase = bootstrapRoot.absolutePath
        val oldBases = listOf(
            "/data/data/com.termux/files",
            "/data/user/0/com.termux/files"
        )
        listOf(".bashrc", ".profile", ".zshrc").forEach { name ->
            val dot = File(homeDir, name)
            if (dot.isFile && dot.length() < 64_000L) {
                var text = dot.readText()
                var changed = false
                oldBases.forEach { old ->
                    if (text.contains(old)) {
                        text = text.replace(old, newBase)
                        changed = true
                    }
                }
                if (changed) dot.writeText(text)
            }
        }
    }

    private fun ensureExecutableDirs() {
        listOf(
            File(prefixDir, "bin"),
            File(homeDir, ".local/bin"),
            File(glibcDir, "lib")
        ).filter { it.isDirectory }.forEach { dir ->
            dir.listFiles()?.forEach { f ->
                if (f.isFile && !Files.isSymbolicLink(f.toPath())) {
                    f.setExecutable(true, false)
                }
            }
        }
    }

    private fun shouldExclude(relPath: String): Boolean {
        val p = relPath.lowercase()
        return p.endsWith(".sock") ||
            p.contains("/.cache/") ||
            p.startsWith("home/.ssh/") ||
            p.startsWith("usr/etc/ssh/ssh_host_") ||
            p.contains("oauth") ||
            p.contains("csrf_token") ||
            p.endsWith(".bash_history") ||
            p.endsWith(".zsh_history")
    }

    /**
     * Downloads a bootstrap archive (defaults to Kobrix's slim ARM64 GitHub release),
     * validates minimum size and optional SHA-256 digest, installs it into [bootstrapRoot],
     * and deletes the temporary archive afterward.
     */
    suspend fun downloadAndInstall(
        url: String = DEFAULT_BOOTSTRAP_URL,
        expectedSha256: String? = if (url == DEFAULT_BOOTSTRAP_URL) DEFAULT_BOOTSTRAP_SHA256 else null,
        minBytes: Long = 10L * 1024L * 1024L,
        onProgress: (percent: Int, message: String) -> Unit = { _, _ -> }
    ): Result<BootstrapArchiveReport> = withContext(Dispatchers.IO) {
        val tempZip = File(context.cacheDir, "kobrix_bootstrap_download.zip")
        runCatching {
            onProgress(0, "Connecting to bootstrap release…")
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "KobrixCode/1.4 Android-Bootstrap")
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                val body = resp.body ?: error("Empty download response")
                val totalLen = body.contentLength()
                var downloaded = 0L
                var lastPct = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempZip).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            downloaded += n
                            if (totalLen > 0) {
                                val pct = ((downloaded * 50L) / totalLen).toInt().coerceIn(0, 50)
                                if (pct >= lastPct + 2) {
                                    lastPct = pct
                                    val dlMb = downloaded / (1024 * 1024)
                                    val totMb = totalLen / (1024 * 1024)
                                    onProgress(pct, "Downloading bootstrap… $dlMb / $totMb MB")
                                }
                            }
                        }
                    }
                }
            }

            if (tempZip.length() < minBytes) {
                error("Bootstrap archive is missing or invalid (< ${minBytes / (1024 * 1024)} MB). Please retry.")
            }

            if (!expectedSha256.isNullOrBlank()) {
                onProgress(52, "Verifying SHA-256 checksum…")
                val actual = sha256Of(tempZip)
                if (!actual.equals(expectedSha256.trim(), ignoreCase = true)) {
                    error("SHA-256 mismatch (expected ${expectedSha256.take(12)}…, got ${actual.take(12)}…)")
                }
            }

            installFromZip(tempZip) { extractPct, msg ->
                val scaled = 55 + ((extractPct * 45) / 100)
                onProgress(scaled.coerceIn(55, 100), msg)
            }.getOrThrow()
        }.also {
            runCatching { if (tempZip.exists()) tempZip.delete() }
        }
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = fis.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Dynamically resolves the latest matching release asset URL from any GitHub repository
     * (e.g. `inyogeshwar/kobrix-code`), avoiding hardcoded stale version pins in the APK.
     */
    suspend fun fetchLatestReleaseAssetUrl(
        ownerRepo: String,
        assetNameContains: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val apiUrl = "https://api.github.com/repos/$ownerRepo/releases/latest"
            val req = Request.Builder()
                .url(apiUrl)
                .header("User-Agent", "KobrixCode/1.5")
                .header("Accept", "application/vnd.github+json")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("GitHub API HTTP ${resp.code}")
                val body = resp.body?.string() ?: error("Empty GitHub API response")
                val root = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                    .parseToJsonElement(body) as kotlinx.serialization.json.JsonObject
                val assets = root["assets"] as? kotlinx.serialization.json.JsonArray
                    ?: error("No assets in latest release")
                val needle = assetNameContains.lowercase()
                for (el in assets) {
                    val obj = el as? kotlinx.serialization.json.JsonObject ?: continue
                    val name = obj["name"]?.toString()?.trim('"')?.lowercase() ?: continue
                    if (name.contains(needle)) {
                        return@runCatching obj["browser_download_url"]?.toString()?.trim('"')
                            ?: error("Missing browser_download_url for $name")
                    }
                }
                error("No asset matching '$assetNameContains' found in $ownerRepo latest release")
            }
        }
    }

    companion object {
        const val DEFAULT_BOOTSTRAP_URL =
            "https://github.com/inyogeshwar/kobrix-code/releases/download/bootstrap-v1/kobrix-bootstrap-slim-arm64-v1.zip"
        const val DEFAULT_BOOTSTRAP_SHA256 =
            "6fcc5a7d912e196706d59f6e7d1cb7456545b8cad7c1bddb476fae8a177527db"
    }
}
