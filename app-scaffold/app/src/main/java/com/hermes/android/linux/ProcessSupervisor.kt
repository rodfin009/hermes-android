package com.hermes.android.linux

import android.content.Context
import android.util.Log
import com.hermes.android.bridge.AndroidBridge
import kotlinx.coroutines.delay

/**
 * Lightweight supervisor instead of systemd (unavailable without a real
 * init/PID 1). Starts the in-Ubuntu supervisor script, which keeps the
 * Hermes gateway (messaging + cron + local API) running and restarts it
 * on crash. Also forwards task-result events to Android notifications.
 */
class ProcessSupervisor(private val context: Context) {

    private val runner = ProotRunner(context)
    private val installer = RootfsInstaller(context)
    private val bridge = AndroidBridge(context)
    @Volatile private var running = false
    private var gatewayProcess: Process? = null

    suspend fun startAll() {
        running = true
        if (!installer.isInstalled) {
            Log.i(TAG, "Rootfs not installed yet; waiting for first-run setup")
            bridge.notifyTask("Hermes setup", "Ubuntu/Hermes not installed yet")
            return
        }
        // Restart loop with backoff; a real implementation should also watch
        // a heartbeat file/socket from inside Ubuntu and surface logs in UI.
        var backoffMs = 1_000L
        while (running) {
            try {
                gatewayProcess = runner.execShell(
                    "exec /usr/local/bin/hermes-supervisor.sh"
                )
                gatewayProcess?.waitFor()
                Log.w(TAG, "Supervisor exited; restarting in ${backoffMs}ms")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start supervisor", e)
            }
            if (!running) break
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(60_000L)
        }
    }

    fun stopAll() {
        running = false
        gatewayProcess?.destroy()
    }

    companion object { private const val TAG = "HermesSupervisor" }
}
