package com.hermes.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import com.hermes.android.data.Prefs
import com.hermes.android.net.CrashReporter
import com.hermes.android.service.HermesForegroundService
import com.hermes.android.ui.HermesApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(this)
        enableEdgeToEdge()
        // قنوات الإشعارات قبل أي نشر (تثبيت/مهام) حتى لو لم تعمل
        // الخدمة الأمامية بعد؛ الخدمة تعيد ضمانها عند بدئها أيضاً.
        HermesForegroundService.ensureChannels(this)
        requestNotificationPermissionIfNeeded()
        // The Linux/Hermes stack lives in the foreground service so it
        // survives the UI being swiped away.
        if (Prefs.backgroundAlways(this)) {
            ContextCompat.startForegroundService(
                this, Intent(this, HermesForegroundService::class.java)
            )
        }
        setContent { HermesApp() }
    }

    private fun requestNotificationPermissionIfNeeded() {
        // مرة واحدة تلقائياً فقط؛ إن رُفض فزر «منح إذن الإشعارات»
        // في الإعدادات هو الطريق، لا إلحاح عند كل إقلاع.
        if (Build.VERSION.SDK_INT >= 33 &&
            !Prefs.notificationPermissionAsked(this) &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Prefs.setNotificationPermissionAsked(this, true)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
}
