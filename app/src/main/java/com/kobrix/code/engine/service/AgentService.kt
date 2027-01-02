package com.kobrix.code.engine.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.kobrix.code.MainActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

object AgentRuntimeRegistry {
    val activeJobs = ConcurrentHashMap<String, Job>()
    val pendingApprovals = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val stopListeners = CopyOnWriteArrayList<() -> Unit>()
    private val isCancelling = AtomicBoolean(false)

    fun registerStopListener(listener: () -> Unit) {
        stopListeners.addIfAbsent(listener)
    }

    fun unregisterStopListener(listener: () -> Unit) {
        stopListeners.remove(listener)
    }

    fun cancelAll() {
        if (!isCancelling.compareAndSet(false, true)) return
        try {
            activeJobs.values.forEach { runCatching { it.cancel() } }
            activeJobs.clear()
            pendingApprovals.values.forEach { runCatching { it.complete(false) } }
            pendingApprovals.clear()
            stopListeners.forEach { runCatching { it.invoke() } }
        } finally {
            isCancelling.set(false)
        }
    }
}

class AgentService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val handler = Handler(Looper.getMainLooper())

    private val idleStopRunnable = Runnable {
        releaseLocks()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private val safetyReleaseRunnable = Runnable {
        releaseLocks()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_AGENT) {
            AgentRuntimeRegistry.cancelAll()
            handler.removeCallbacksAndMessages(null)
            releaseLocks()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val count = intent?.getIntExtra(EXTRA_COUNT, 1) ?: 1
        ensureChannel()
        val notification = buildNotification(count)
        startForeground(NOTIFICATION_ID, notification)

        if (count <= 0) {
            handler.removeCallbacks(idleStopRunnable)
            handler.postDelayed(idleStopRunnable, IDLE_GRACE_MS)
            return START_NOT_STICKY
        }

        handler.removeCallbacks(idleStopRunnable)
        acquireLocks()
        handler.removeCallbacks(safetyReleaseRunnable)
        handler.postDelayed(safetyReleaseRunnable, SAFETY_TIMEOUT_MS)
        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        AgentRuntimeRegistry.cancelAll()
        releaseLocks()
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        releaseLocks()
        super.onDestroy()
    }

    private fun acquireLocks() {
        if (wakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kobrix:agent").apply {
                setReferenceCounted(false)
            }
        }
        runCatching {
            if (wakeLock?.isHeld == false) wakeLock?.acquire(SAFETY_TIMEOUT_MS)
        }
        if (wifiLock == null) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "kobrix:agent_wifi").apply {
                setReferenceCounted(false)
            }
        }
        runCatching {
            if (wifiLock?.isHeld == false) wifiLock?.acquire()
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Kobrix Agent",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
    }

    private fun buildNotification(activeCount: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AgentService::class.java).apply { action = ACTION_STOP_AGENT },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = if (activeCount > 0) {
            "$activeCount active agent task running"
        } else {
            "Agent idle — wrapping up"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Kobrix Code")
            .setContentText(text)
            .setSmallIcon(com.kobrix.code.R.drawable.ic_kobrix_notif)
            .setColor(0xFFC81E3D.toInt())
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_delete, "Stop", stopIntent)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "kobrix_agent_channel"
        const val NOTIFICATION_ID = 4101
        const val ACTION_STOP_AGENT = "com.kobrix.code.STOP_AGENT"
        const val EXTRA_COUNT = "count"
        private const val IDLE_GRACE_MS = 6_000L
        private const val SAFETY_TIMEOUT_MS = 1_800_000L

        fun updateCount(context: Context, activeCount: Int) {
            val intent = Intent(context, AgentService::class.java).putExtra(EXTRA_COUNT, activeCount)
            if (activeCount > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { context.startForegroundService(intent) }
            } else {
                runCatching { context.startService(intent) }
            }
        }
    }
}
