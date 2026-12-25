package com.hermes.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.hermes.android.MainActivity
import com.hermes.android.R
import com.hermes.android.linux.ProcessSupervisor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Keeps the Ubuntu/PRoot stack + Hermes gateway alive in the background.
 *
 * Reality check (see PLAN.md): a foreground service + partial WakeLock +
 * battery-optimisation exemption greatly reduces OEM kills but cannot
 * guarantee 100% permanence, especially on Xiaomi/Redmi. Must be tested
 * on the target device.
 */
class HermesForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var supervisor: ProcessSupervisor

    override fun onCreate() {
        super.onCreate()
        supervisor = ProcessSupervisor(applicationContext)
        createChannels()
        startForegroundCompat(buildNotification("Starting Ubuntu + Hermes…"))
        acquireWakeLock()
        scope.launch { supervisor.startAll() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Restart if the system kills us and resources allow.
        return START_STICKY
    }

    override fun onDestroy() {
        scope.launch { supervisor.stopAll() }
        wakeLock?.takeIf { it.isHeld }?.release()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK, "hermes:linux-stack"
        ).apply { setReferenceCounted(false); acquire() }
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SERVICE, getString(R.string.service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TASKS, getString(R.string.tasks_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    private fun buildNotification(text: String): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_SERVICE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Hermes")
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_SERVICE = "hermes_service"
        const val CHANNEL_TASKS = "hermes_tasks"
        private const val NOTIFICATION_ID = 1001
    }
}
