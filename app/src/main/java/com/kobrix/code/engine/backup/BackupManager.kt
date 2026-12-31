package com.kobrix.code.engine.backup

import android.content.Context
import android.os.Environment
import com.kobrix.code.core.model.ChatSessionSummary
import com.kobrix.code.core.storage.ProviderCatalogRepository
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupArchiveInfo(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val modifiedMs: Long
)

data class RestoreSummary(
    val restoredSessions: Int,
    val restoredFiles: Int
)

/**
 * Pure Kotlin ZIP backup/restore manager for Kobrix Code chats and workspace projects.
 * Saves archives to app backups folder and mirrors to Download/KobrixCode/backups when writable.
 */
class BackupManager(
    private val context: Context,
    private val repo: ProviderCatalogRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    private fun backupDir(): File =
        (context.getExternalFilesDir("backups") ?: File(context.filesDir, "backups")).apply { mkdirs() }

    private fun publicDownloadsBackupDir(): File? = runCatching {
        val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        File(dl, "KobrixCode/backups").apply { mkdirs() }.takeIf { it.exists() && it.canWrite() }
    }.getOrNull()

    fun listBackups(): List<BackupArchiveInfo> {
        val dirs = listOfNotNull(backupDir(), publicDownloadsBackupDir()).distinctBy { it.canonicalPath }
        return dirs.flatMap { dir ->
            dir.listFiles()?.filter { it.isFile && it.extension.equals("zip", true) }.orEmpty()
        }.distinctBy { it.name }
            .sortedByDescending { it.lastModified() }
            .map { f ->
                BackupArchiveInfo(
                    fileName = f.name,
                    absolutePath = f.absolutePath,
                    sizeBytes = f.length(),
                    modifiedMs = f.lastModified()
                )
            }
    }

    fun createFullBackup(): Result<BackupArchiveInfo> = runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "kobrix_backup_$stamp.zip"
        val outFile = File(backupDir(), fileName)

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            // 1. Sessions index JSON
            val sessionsJson = json.encodeToString(repo.loadSessions())
            zos.putNextEntry(ZipEntry("meta/sessions.json"))
            zos.write(sessionsJson.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            // 2. Per-session message files
            val sessionsDir = File(context.filesDir, "sessions")
            if (sessionsDir.isDirectory) {
                sessionsDir.walkTopDown().filter { it.isFile }.forEach { f ->
                    val rel = "sessions/" + f.relativeTo(sessionsDir).path.replace('\\', '/')
                    addFileToZip(zos, rel, f)
                }
            }

            // 3. All workspaces files
            val workspacesDir = File(context.filesDir, "workspaces")
            if (workspacesDir.isDirectory) {
                workspacesDir.walkTopDown().filter { it.isFile }.forEach { f ->
                    val rel = "workspaces/" + f.relativeTo(workspacesDir).path.replace('\\', '/')
                    addFileToZip(zos, rel, f)
                }
            }
        }

        // Mirror copy to /sdcard/Download/KobrixCode/backups if accessible
        publicDownloadsBackupDir()?.let { dlDir ->
            runCatching { outFile.copyTo(File(dlDir, fileName), overwrite = true) }
        }

        BackupArchiveInfo(
            fileName = outFile.name,
            absolutePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            modifiedMs = outFile.lastModified()
        )
    }

    fun restoreBackup(archivePath: String): Result<RestoreSummary> = runCatching {
        val zipFile = File(archivePath)
        require(zipFile.exists() && zipFile.isFile) { "Backup file not found" }

        val sessionsDir = File(context.filesDir, "sessions").apply { mkdirs() }
        val workspacesDir = File(context.filesDir, "workspaces").apply { mkdirs() }
        var restoredSessionsCount = 0
        var restoredFilesCount = 0

        ZipInputStream(FileInputStream(zipFile)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) {
                    zis.closeEntry()
                    continue
                }
                val name = entry.name.replace('\\', '/').trimStart('/')
                if (name.contains("..")) {
                    zis.closeEntry()
                    continue
                }

                when {
                    name == "meta/sessions.json" -> {
                        val content = zis.readBytes().toString(Charsets.UTF_8)
                        val parsed = json.decodeFromString<List<ChatSessionSummary>>(content)
                        val merged = (parsed + repo.loadSessions()).distinctBy { it.id }.sortedByDescending { it.updatedAtMs }
                        repo.saveSessions(merged)
                        restoredSessionsCount = parsed.size
                    }
                    name.startsWith("sessions/") -> {
                        val rel = name.removePrefix("sessions/")
                        val target = File(sessionsDir, rel).canonicalFile
                        if (target.path.startsWith(sessionsDir.canonicalPath + File.separator)) {
                            target.parentFile?.mkdirs()
                            target.writeBytes(zis.readBytes())
                            restoredFilesCount++
                        }
                    }
                    name.startsWith("workspaces/") -> {
                        val rel = name.removePrefix("workspaces/")
                        val target = File(workspacesDir, rel).canonicalFile
                        if (target.path.startsWith(workspacesDir.canonicalPath + File.separator)) {
                            target.parentFile?.mkdirs()
                            target.writeBytes(zis.readBytes())
                            restoredFilesCount++
                        }
                    }
                }
                zis.closeEntry()
            }
        }
        RestoreSummary(restoredSessionsCount, restoredFilesCount)
    }

    private fun addFileToZip(zos: ZipOutputStream, entryName: String, file: File) {
        zos.putNextEntry(ZipEntry(entryName))
        FileInputStream(file).use { fis -> fis.copyTo(zos) }
        zos.closeEntry()
    }
}
