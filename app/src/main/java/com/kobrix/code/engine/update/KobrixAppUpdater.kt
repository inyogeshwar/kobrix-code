package com.kobrix.code.engine.update

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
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
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

data class KobrixReleaseInfo(
    val tag: String,
    val version: String,
    val title: String,
    val notes: String,
    val publishedAt: String,
    val htmlUrl: String,
    val apkName: String,
    val apkUrl: String,
    val apkSizeBytes: Long
)

sealed interface KobrixUpdateState {
    data object Idle : KobrixUpdateState
    data object Checking : KobrixUpdateState
    data class UpToDate(val currentVersion: String) : KobrixUpdateState
    data class Available(val release: KobrixReleaseInfo) : KobrixUpdateState
    data class Downloading(val release: KobrixReleaseInfo, val downloadedBytes: Long, val totalBytes: Long) : KobrixUpdateState
    data class ReadyToInstall(val release: KobrixReleaseInfo, val apkFile: File) : KobrixUpdateState
    data class Error(val message: String) : KobrixUpdateState
}

/**
 * Checks GitHub Releases for newer Kobrix Code versions, notifies in the background every 6 hours,
 * downloads the signed APK with live progress, and launches Android's package installer.
 */
object KobrixAppUpdater {
    const val REPO = "inyogeshwar/kobrix-code"
    const val CHANNEL_ID = "kobrix_updates"
    const val NOTIF_ID = 4601
    const val ACTION_CHECK_UPDATE = "com.kobrix.code.ACTION_CHECK_UPDATE"
    private const val PREFS = "kobrix_updater"
    private const val KEY_AUTO = "auto_check"
    private const val KEY_LAST = "last_check_ms"
    private const val KEY_SKIP = "skipped_version"
    private const val CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L

    private val _state = MutableStateFlow<KobrixUpdateState>(KobrixUpdateState.Idle)
    val state: StateFlow<KobrixUpdateState> = _state.asStateFlow()

    private val _showDialog = MutableStateFlow(false)
    val showDialog: StateFlow<Boolean> = _showDialog.asStateFlow()

    private val http by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun isAutoCheckEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO, true)

    fun setAutoCheckEnabled(ctx: Context, enabled: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_AUTO, enabled).apply()
        if (enabled) schedulePeriodicCheck(ctx) else cancelPeriodicCheck(ctx)
    }

    fun lastCheckMs(ctx: Context): Long =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_LAST, 0L)

    fun dismissDialog() {
        _showDialog.value = false
    }

    fun openDialogIfAvailable() {
        val st = _state.value
        if (st is KobrixUpdateState.Available || st is KobrixUpdateState.Downloading || st is KobrixUpdateState.ReadyToInstall) {
            _showDialog.value = true
        }
    }

    fun skipVersion(ctx: Context, version: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_SKIP, version).apply()
        _showDialog.value = false
    }

    fun isNewerVersion(remote: String, local: String): Boolean {
        val r = remote.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val l = local.trim().removePrefix("v").substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val max = maxOf(r.size, l.size)
        for (i in 0 until max) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv > lv
        }
        return false
    }

    fun schedulePeriodicCheck(ctx: Context) {
        if (!isAutoCheckEnabled(ctx)) return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + CHECK_INTERVAL_MS,
            CHECK_INTERVAL_MS,
            alarmIntent(ctx)
        )
    }

    fun cancelPeriodicCheck(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(alarmIntent(ctx))
    }

    private fun alarmIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, UpdateReceiver::class.java).setAction(ACTION_CHECK_UPDATE)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(ctx, NOTIF_ID, i, flags)
    }

    suspend fun checkForUpdates(
        ctx: Context,
        manual: Boolean = false,
        postNotification: Boolean = false
    ): KobrixReleaseInfo? = withContext(Dispatchers.IO) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!manual) {
            if (!isAutoCheckEnabled(ctx)) return@withContext null
            val last = prefs.getLong(KEY_LAST, 0L)
            if (System.currentTimeMillis() - last < CHECK_INTERVAL_MS && _state.value !is KobrixUpdateState.Idle) {
                return@withContext (_state.value as? KobrixUpdateState.Available)?.release
            }
        }
        if (manual) _state.value = KobrixUpdateState.Checking

        try {
            val req = Request.Builder()
                .url("https://api.github.com/repos/$REPO/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "KobrixCode/${BuildConfig.VERSION_NAME}")
                .build()

            val bodyStr = http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    if (manual) _state.value = KobrixUpdateState.Error("GitHub check failed (HTTP ${resp.code})")
                    return@withContext null
                }
                resp.body?.string().orEmpty()
            }

            prefs.edit().putLong(KEY_LAST, System.currentTimeMillis()).apply()

            val json = JSONObject(bodyStr)
            val tag = json.optString("tag_name").trim()
            val version = tag.removePrefix("v")
            val current = BuildConfig.VERSION_NAME
            if (tag.isBlank() || !isNewerVersion(version, current)) {
                if (manual) _state.value = KobrixUpdateState.UpToDate(current)
                return@withContext null
            }

            val assets = json.optJSONArray("assets")
            var chosenName = ""
            var chosenUrl = ""
            var chosenSize = 0L
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val name = a.optString("name")
                    if (!name.endsWith(".apk", ignoreCase = true)) continue
                    chosenName = name
                    chosenUrl = a.optString("browser_download_url")
                    chosenSize = a.optLong("size", 0L)
                    if (name.contains("release", ignoreCase = true)) break
                }
            }

            val info = KobrixReleaseInfo(
                tag = tag,
                version = version,
                title = json.optString("name").ifBlank { "Kobrix Code $tag" },
                notes = json.optString("body").trim().ifBlank { "New features, performance boosts, and bug fixes." },
                publishedAt = json.optString("published_at").take(10),
                htmlUrl = json.optString("html_url").ifBlank { "https://github.com/$REPO/releases/tag/$tag" },
                apkName = chosenName,
                apkUrl = chosenUrl,
                apkSizeBytes = chosenSize
            )

            val skipped = prefs.getString(KEY_SKIP, null)
            _state.value = KobrixUpdateState.Available(info)
            if (manual || skipped != version) {
                if (postNotification) notifyUpdate(ctx, info)
                else _showDialog.value = true
            }
            info
        } catch (e: Exception) {
            if (manual) _state.value = KobrixUpdateState.Error(e.message ?: "Network error")
            null
        }
    }

    suspend fun downloadAndInstall(
        ctx: Context,
        release: KobrixReleaseInfo
    ) = withContext(Dispatchers.IO) {
        if (release.apkUrl.isBlank()) {
            openReleasePage(ctx, release.htmlUrl)
            return@withContext
        }
        try {
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { if (it.name != release.apkName) it.delete() }
            val outFile = File(dir, release.apkName.ifBlank { "kobrix-code-update.apk" })
            _state.value = KobrixUpdateState.Downloading(release, 0L, release.apkSizeBytes)

            val req = Request.Builder()
                .url(release.apkUrl)
                .header("User-Agent", "KobrixCode/${BuildConfig.VERSION_NAME}")
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    _state.value = KobrixUpdateState.Error("Download failed (HTTP ${resp.code})")
                    return@withContext
                }
                val body = resp.body ?: run {
                    _state.value = KobrixUpdateState.Error("Empty download response")
                    return@withContext
                }
                val total = if (body.contentLength() > 0) body.contentLength() else release.apkSizeBytes
                var done = 0L
                var lastEmit = 0L
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            output.write(buf, 0, n)
                            done += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 120L || done == total) {
                                lastEmit = now
                                _state.value = KobrixUpdateState.Downloading(release, done, total)
                            }
                        }
                    }
                }
            }

            _state.value = KobrixUpdateState.ReadyToInstall(release, outFile)
            withContext(Dispatchers.Main) {
                installApk(ctx, outFile)
            }
        } catch (e: Exception) {
            _state.value = KobrixUpdateState.Error(e.message ?: "Download failed")
        }
    }

    fun installApk(ctx: Context, apkFile: File) {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${ctx.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { ctx.startActivity(permIntent) }
            return
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }.onFailure {
            _state.value = KobrixUpdateState.Error("Could not launch installer: ${it.message}")
        }
    }

    fun openReleasePage(ctx: Context, url: String) {
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun notifyUpdate(ctx: Context, info: KobrixReleaseInfo) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Notifies when a new Kobrix Code release is available on GitHub."
            }
            nm.createNotificationChannel(ch)
        }
        val openIntent = Intent(ctx, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("open_update_dialog", true)
        }
        val pi = PendingIntent.getActivity(
            ctx,
            NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val summary = info.notes.lineSequence()
            .map { it.trim().trimStart('#', '-', '*', ' ') }
            .firstOrNull { it.isNotBlank() }
            ?.take(120)
            ?: "Tap to view release notes and update."

        val notif = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Kobrix Code ${info.tag} available")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        runCatching { nm.notify(NOTIF_ID, notif) }
    }
}
