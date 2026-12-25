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
import com.hermes.android.net.CrashReporter
import com.hermes.android.service.HermesForegroundService
import com.hermes.android.ui.HermesApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(this)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        // The Linux/Hermes stack lives in the foreground service so it
        // survives the UI being swiped away.
        if (com.hermes.android.data.Prefs.backgroundAlways(this)) {
            ContextCompat.startForegroundService(
                this, Intent(this, HermesForegroundService::class.java)
            )
        }
        setContent { HermesApp() }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
}
