package com.kobrix.code.core.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import com.kobrix.code.BuildConfig
import com.kobrix.code.MainActivity
import com.kobrix.code.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

data class AppUpdateInfo(
    val latestVersion: String,
    val title: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val releaseUrl: String
)

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val currentVersion: String) : UpdateUiState
    data class Available(val info: AppUpdateInfo) : UpdateUiState
    data class Downloading(val info: AppUpdateInfo, val progressPercent: Int, val downloadedMb: Float, val totalMb: Float) : UpdateUiState
    data class ReadyToInstall(val info: AppUpdateInfo, val apkFile: File) : UpdateUiState
    data class Error(val message: String) : UpdateUiState
}

class AppUpdateManager(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private val _bannerDismissed = MutableStateFlow(false)
    val bannerDismissed: StateFlow<Boolean> = _bannerDismissed.asStateFlow()

    fun dismissBanner() {
        _bannerDismissed.value = true
    }

    suspend fun checkForUpdates(notifyIfAvailable: Boolean = true) {
        _state.value = UpdateUiState.Checking
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(LATEST_RELEASE_API)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "KobrixCode/${BuildConfig.VERSION_NAME}")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("GitHub check failed (HTTP ${resp.code})")
                    val body = resp.body?.string().orEmpty()
                    val obj = json.parseToJsonElement(body).jsonObject
                    val tag = obj["tag_name"]?.jsonPrimitive?.content.orEmpty()
                    val cleanLatest = tag.removePrefix("v").removePrefix("V").trim()
                    val releaseUrl = obj["html_url"]?.jsonPrimitive?.content
                        ?: "https://github.com/inyogeshwar/kobrix-code/releases/latest"
                    val title = obj["name"]?.jsonPrimitive?.content ?: "Kobrix Code $tag"
                    val notes = obj["body"]?.jsonPrimitive?.content.orEmpty()
                    val apkAsset = obj["assets"]?.jsonArray
                        ?.map { it.jsonObject }
                        ?.firstOrNull {
                            val name = it["name"]?.jsonPrimitive?.content.orEmpty()
                            name.endsWith(".apk", ignoreCase = true)
                        }
                    val apkUrl = apkAsset?.let { it["browser_download_url"]?.jsonPrimitive?.content }.orEmpty()
                    val apkName = apkAsset?.let { it["name"]?.jsonPrimitive?.content } ?: "kobrix-code-$tag.apk"
                    Triple(cleanLatest, apkUrl, AppUpdateInfo(cleanLatest, title, notes, apkUrl, apkName, releaseUrl))
                }
            }
        }

        result.onSuccess { (latestVer, apkUrl, info) ->
            if (isNewerVersion(latestVer, BuildConfig.VERSION_NAME) && apkUrl.isNotBlank()) {
                _bannerDismissed.value = false
                _state.value = UpdateUiState.Available(info)
                if (notifyIfAvailable) postUpdateNotification(info)
            } else {
                _state.value = UpdateUiState.UpToDate(BuildConfig.VERSION_NAME)
            }
        }.onFailure { err ->
            _state.value = UpdateUiState.Error(err.message ?: "Unable to check updates")
        }
    }

    suspend fun downloadAndInstall(info: AppUpdateInfo) {
        _state.value = UpdateUiState.Downloading(info, 0, 0f, 0f)
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val targetFile = File(updatesDir, "kobrix-update.apk")
                if (targetFile.exists()) targetFile.delete()

                val req = Request.Builder()
                    .url(info.apkUrl)
                    .header("User-Agent", "KobrixCode/${BuildConfig.VERSION_NAME}")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("Download failed (HTTP ${resp.code})")
                    val body = resp.body ?: error("Empty download response")
                    val totalBytes = body.contentLength()
                    var downloaded = 0L
                    var lastPercent = -1
                    var lastReportedBytes = 0L
                    body.byteStream().use { input ->
                        targetFile.outputStream().use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                val pct = if (totalBytes > 0) ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100) else -1
                                val shouldEmit = if (totalBytes > 0) pct != lastPercent else (downloaded - lastReportedBytes) >= 65_536L
                                if (shouldEmit) {
                                    lastPercent = pct
                                    lastReportedBytes = downloaded
                                    _state.value = UpdateUiState.Downloading(
                                        info = info,
                                        progressPercent = if (pct >= 0) pct else 0,
                                        downloadedMb = downloaded / (1024f * 1024f),
                                        totalMb = if (totalBytes > 0) totalBytes / (1024f * 1024f) else 0f
                                    )
                                }
                            }
                        }
                    }
                }
                targetFile
            }
        }

        result.onSuccess { file ->
            _state.value = UpdateUiState.ReadyToInstall(info, file)
            launchInstaller(file)
        }.onFailure { err ->
            _state.value = UpdateUiState.Error(err.message ?: "Download failed")
        }
    }

    fun launchInstaller(apkFile: File) {
        if (!apkFile.exists()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            runCatching {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(permIntent)
            }
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun postUpdateNotification(info: AppUpdateInfo) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "App Updates", NotificationManager.IMPORTANCE_DEFAULT)
                )
            }
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context, 9001, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_kobrix_notif)
                .setColor(0xFFC81E3D.toInt())
                .setContentTitle("Kobrix Code v${info.latestVersion} available")
                .setContentText("Tap to update in-app — fast universal APK ready.")
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build()
            nm.notify(NOTIF_ID, notif)
        }
    }

    companion object {
        const val LATEST_RELEASE_API = "https://api.github.com/repos/inyogeshwar/kobrix-code/releases/latest"
        private const val CHANNEL_ID = "kobrix_updates"
        private const val NOTIF_ID = 7701

        fun isNewerVersion(candidate: String, current: String): Boolean {
            val cParts = candidate.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val curParts = current.split('.').map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
            val maxLen = maxOf(cParts.size, curParts.size)
            for (i in 0 until maxLen) {
                val c = cParts.getOrElse(i) { 0 }
                val cur = curParts.getOrElse(i) { 0 }
                if (c != cur) return c > cur
            }
            return false
        }
    }
}
