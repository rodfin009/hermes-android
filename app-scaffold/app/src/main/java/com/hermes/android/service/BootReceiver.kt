package com.hermes.android.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.hermes.android.data.Prefs

/** يعيد تشغيل خدمة Hermes بعد الإقلاع/تحديث التطبيق إن فعّل المستخدم ذلك. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                if (!Prefs.bootStart(context) || !Prefs.backgroundAlways(context)) return
                ContextCompat.startForegroundService(
                    context, Intent(context, HermesForegroundService::class.java)
                )
            }
        }
    }
}
