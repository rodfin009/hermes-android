package com.hermes.android.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/** Restarts the Linux/Hermes stack after reboot or app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                // TODO: honour a user setting "start on boot" once settings exist.
                ContextCompat.startForegroundService(
                    context, Intent(context, HermesForegroundService::class.java)
                )
            }
        }
    }
}
