package com.kobrix.code.engine.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Keeps the 6-hour GitHub update check alive across device reboots and app upgrades,
 * posting a notification whenever a new Kobrix Code release is published.
 */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> {
                KobrixAppUpdater.schedulePeriodicCheck(context.applicationContext)
            }
            KobrixAppUpdater.ACTION_CHECK_UPDATE -> {
                val pending = goAsync()
                val appCtx = context.applicationContext
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        KobrixAppUpdater.checkForUpdates(
                            ctx = appCtx,
                            manual = false,
                            postNotification = true
                        )
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
