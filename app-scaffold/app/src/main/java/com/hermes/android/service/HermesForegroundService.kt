package com.hermes.android.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.hermes.android.MainActivity
import com.hermes.android.R
import com.hermes.android.data.Prefs
import com.hermes.android.linux.GatewayState
import com.hermes.android.linux.ProcessSupervisor
import com.hermes.android.linux.RootfsInstaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * خدمة أمامية تحرس Ubuntu/PRoot وHermes Gateway في الخلفية.
 * WakeLock مشروط: يُقتنى فقط عند تفعيله في الإعدادات أو أثناء
 * عمل Gateway فعلياً. الإشعار يعكس حالة حقيقية ويتحدث معها.
 * لا ضمان مطلق ضد قتل OEM (Xiaomi/Redmi) — يلزم استثناء بطارية.
 */
class HermesForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createChannels()
        startForegroundCompat(buildNotification(statusText()))
        observeState()
        if (Prefs.gatewayWanted(this) && RootfsInstaller(this).isInstalled) {
            ProcessSupervisor.start(this)
        }
        updateWakeLock()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_GATEWAY -> ProcessSupervisor.start(this)
            ACTION_STOP_GATEWAY -> ProcessSupervisor.stop(this)
            ACTION_RESTART_GATEWAY -> ProcessSupervisor.restart(this)
            ACTION_STOP_SERVICE -> {
                ProcessSupervisor.stop(this)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            // فتح التطبيق/الإقلاع/إعادة START_STICKY يصل بلا action، والخدمة
            // قد تكون حيّة أصلاً فلا يعمل onCreate من جديد: ابدأ Gateway هنا
            // أيضاً متى كان مثبّتاً والمستخدم لم يوقفه صراحةً.
            else -> if (Prefs.gatewayWanted(this) && RootfsInstaller(this).isInstalled) {
                ProcessSupervisor.start(this)
            }
        }
        updateWakeLock()
        refreshNotification()
        return START_STICKY
    }

    override fun onDestroy() {
        // إيقاف مباشر بلا سباق إلغاء: stopAll ليست suspend.
        // تدمير الخدمة ليس إيقافاً من المستخدم: أبقِ gatewayWanted حتى
        // يعيد START_STICKY/فتح التطبيق تشغيل Gateway تلقائياً.
        ProcessSupervisor.stop(this, clearWanted = false)
        wakeLock?.takeIf { it.isHeld }?.release()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun observeState() {
        scope.launch {
            ProcessSupervisor.state.collect {
                refreshNotification()
                updateWakeLock()
            }
        }
    }

    private fun statusText(): String = when (ProcessSupervisor.state.value) {
        GatewayState.RUNNING -> "Hermes Gateway يعمل — مراسلة + Cron + API :8642"
        GatewayState.STARTING -> "جارٍ إقلاع Ubuntu + Hermes…"
        GatewayState.ERROR -> "Gateway توقف — إعادة تشغيل تلقائية"
        GatewayState.NOT_INSTALLED -> "Ubuntu/Hermes غير مثبّت بعد — افتح التطبيق للتثبيت"
        GatewayState.STOPPED -> "Hermes متوقف — افتح التطبيق للتشغيل"
    }

    private fun refreshNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(statusText()))
    }

    /** WakeLock مشروط بإعداد المستخدم أو بعمل Gateway فعلي. */
    private fun updateWakeLock() {
        val needed = Prefs.wakeLock(this) ||
            ProcessSupervisor.state.value == GatewayState.RUNNING
        if (needed && wakeLock?.isHeld != true) {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK, "hermes:linux-stack"
            ).apply { setReferenceCounted(false); acquire(6 * 60 * 60 * 1000L) }
        } else if (!needed) {
            wakeLock?.takeIf { it.isHeld }?.release()
        }
    }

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

    private fun createChannels() = ensureChannels(this)

    private fun buildNotification(text: String): Notification {
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, HermesForegroundService::class.java).setAction(ACTION_STOP_GATEWAY),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_SERVICE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Hermes")
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "إيقاف Gateway", stopIntent)
            .build()
    }

    companion object {
        /**
         * إنشاء قنوات الإشعارات: تُستدعى من MainActivity قبل أي نشر
         * ومن onCreate الخدمة قبل startForeground. قناة المهام
         * تُنشأ فقط إن كانت إشعارات المهام مفعّلة في الإعدادات
         * (إيقافها يحذف القناة فلا تُنشر تنبيهاتها).
         */
        fun ensureChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_SERVICE,
                    context.getString(R.string.service_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description =
                        "إشعار ثابت أثناء عمل Ubuntu وHermes في الخلفية"
                }
            )
            if (Prefs.taskNotifications(context)) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_TASKS,
                        context.getString(R.string.tasks_channel_name),
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description =
                            "نتائج المهام والتثبيت وطلبات الموافقة"
                    }
                )
            }
        }

        const val CHANNEL_SERVICE = "hermes_service"
        const val CHANNEL_TASKS = "hermes_tasks"
        const val ACTION_START_GATEWAY = "com.hermes.android.START_GATEWAY"
        const val ACTION_STOP_GATEWAY = "com.hermes.android.STOP_GATEWAY"
        const val ACTION_RESTART_GATEWAY = "com.hermes.android.RESTART_GATEWAY"
        const val ACTION_STOP_SERVICE = "com.hermes.android.STOP_SERVICE"
        private const val NOTIFICATION_ID = 1001
    }
}
