package com.kobrix.code.engine.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat

sealed interface ToolchainEvent {
    data class Step(val current: Int, val total: Int, val title: String) : ToolchainEvent
    data class Warn(val message: String) : ToolchainEvent
    data class Fail(val message: String) : ToolchainEvent
    data object Done : ToolchainEvent
    data class Log(val line: String) : ToolchainEvent
}

object ToolchainProtocolParser {
    private val stepRegex = Regex("""^##STEP\s+(\d+)/(\d+)\s+(.+)$""")

    fun parseLine(line: String): ToolchainEvent {
        val trimmed = line.trim()
        stepRegex.matchEntire(trimmed)?.let { m ->
            return ToolchainEvent.Step(
                current = m.groupValues[1].toIntOrNull() ?: 1,
                total = m.groupValues[2].toIntOrNull() ?: 1,
                title = m.groupValues[3]
            )
        }
        return when {
            trimmed.startsWith("##WARN ") -> ToolchainEvent.Warn(trimmed.removePrefix("##WARN ").trim())
            trimmed.startsWith("##FAIL ") -> ToolchainEvent.Fail(trimmed.removePrefix("##FAIL ").trim())
            trimmed == "##DONE" -> ToolchainEvent.Done
            else -> ToolchainEvent.Log(line)
        }
    }
}

class ToolchainService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_TOOLCHAIN) {
            releaseLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val title = intent?.getStringExtra(EXTRA_TITLE) ?: "Toolchain setup"
        val text = intent?.getStringExtra(EXTRA_TEXT) ?: "Installing sandbox tools…"

        ensureChannel()
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, ToolchainService::class.java).apply { action = ACTION_STOP_TOOLCHAIN },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(com.kobrix.code.R.drawable.ic_kobrix_notif)
            .setColor(0xFFC81E3D.toInt())
            .setOngoing(true)
            .addAction(android.R.drawable.ic_delete, "Cancel", stopIntent)
            .build()

        startForeground(NOTIFICATION_ID, notification)

        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kobrix:toolchain").apply {
                    setReferenceCounted(false)
                }
            }
            if (wakeLock?.isHeld == false) wakeLock?.acquire(MAX_HOLD_MS)
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        releaseLock()
        stopSelf()
    }

    override fun onDestroy() {
        releaseLock()
        super.onDestroy()
    }

    private fun releaseLock() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Kobrix Toolchains",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "kobrix_toolchain_channel"
        const val NOTIFICATION_ID = 4102
        const val ACTION_STOP_TOOLCHAIN = "com.kobrix.code.STOP_TOOLCHAIN"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
        private const val MAX_HOLD_MS = 10_800_000L

        fun start(context: Context, title: String, text: String) {
            val i = Intent(context, ToolchainService::class.java)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_TEXT, text)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(i) }
            } else {
                runCatching { context.startService(i) }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.startService(Intent(context, ToolchainService::class.java).setAction(ACTION_STOP_TOOLCHAIN))
            }
        }
    }
}
