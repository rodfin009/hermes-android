package com.hermes.android.bridge

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.hermes.android.service.HermesForegroundService
import java.util.concurrent.atomic.AtomicInteger

/**
 * Android <-> Linux bridge stub.
 * Planned surface: task-result notifications (from Hermes cron/agent runs),
 * open-URL, clipboard, file sharing, and a loopback-only HTTP/Unix-socket
 * endpoint the in-Ubuntu side can call. Never expose it off-device, and
 * never put API keys in notifications or logs.
 */
class AndroidBridge(private val context: Context) {

    private val ids = AtomicInteger(2000)

    fun notifyTask(title: String, body: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val notification = NotificationCompat.Builder(
            context, HermesForegroundService.CHANNEL_TASKS
        )
            .setSmallIcon(android.R.drawable.stat_notify_chat)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .build()
        nm.notify(ids.incrementAndGet(), notification)
    }
}
