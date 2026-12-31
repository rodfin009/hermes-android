package com.hermes.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.hermes.android.data.Prefs
import com.hermes.android.linux.ProcessSupervisor
import com.hermes.android.linux.RootfsInstaller
import com.hermes.android.net.CrashReporter
import com.hermes.android.oauth.TokenBroker
import com.hermes.android.service.HermesForegroundService
import com.hermes.android.ui.HermesApp

class MainActivity : ComponentActivity() {
    private var pendingOAuthIntent by mutableStateOf<Intent?>(null)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(this)
        // إصلاح فجوة الكيبورد القاتلة: adjustPan كان يزيح النافذة كلها
        // بينما يضيف Compose حشوة ime أيضاً = إزاحة مزدوجة وفراغ أسود.
        // adjustResize + edge-to-edge يجعل Compose المصدر الوحيد للـinsets.
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        HermesForegroundService.ensureChannels(this)
        requestNotificationPermissionIfNeeded()
        if (Prefs.backgroundAlways(this)) {
            ContextCompat.startForegroundService(
                this, Intent(this, HermesForegroundService::class.java)
            )
        }
        // تسريع الإقلاع: بدء Gateway قبل تركيب الواجهة أصلاً، فلا ينتظر
        // إقلاع Python (~11s تحت PRoot) بناء Compose وحالة الواجهة.
        // UiState يبقى مسؤولاً عن التثبيت الأول وعن إعادة البدء عند الحاجة؛
        // ProcessSupervisor.start متكرر النداء بلا أثر (job نشط).
        if (Prefs.gatewayWanted(this) && RootfsInstaller(this).isInstalled) {
            ProcessSupervisor.start(this)
        }
        setContent { HermesApp(pendingOAuthIntent) { pendingOAuthIntent = null } }
    }

    override fun onResume() {
        super.onResume()
        TokenBroker.appForeground = true
    }

    override fun onPause() {
        TokenBroker.appForeground = false
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.data?.scheme == "hermes" && intent.data?.host == "oauth") pendingOAuthIntent = intent
    }

    private fun requestNotificationPermissionIfNeeded() {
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