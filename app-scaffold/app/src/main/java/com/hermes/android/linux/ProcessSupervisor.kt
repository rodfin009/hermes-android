package com.hermes.android.linux

import android.content.Context
import android.util.Log
import com.hermes.android.bridge.AndroidBridge
import com.hermes.android.data.Prefs
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class GatewayState { STOPPED, STARTING, RUNNING, ERROR, NOT_INSTALLED }

/**
 * مشرف العمليات (singleton): يشغّل hermes-supervisor.sh داخل Ubuntu
 * الذي يبقي `hermes gateway run` حياً (مراسلة + Cron + API :8642)،
 * مع إعادة تشغيل بـbackoff وتصريف مخرجات حتى لا تتجمد الأنابيب.
 * الحالة مكشوفة كـStateFlow للخدمة والواجهة معاً.
 */
object ProcessSupervisor {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    @Volatile private var process: Process? = null
    @Volatile private var wantRunning = false
    private val generation = java.util.concurrent.atomic.AtomicInteger(0)

    private val _state = MutableStateFlow(GatewayState.STOPPED)
    val state: StateFlow<GatewayState> = _state

    val isRunning: Boolean get() = process?.isAlive == true

    private val _lastBootMs = MutableStateFlow(0L)
    /** زمن آخر إقلاع حتى /health سليم بالمللي ثانية (0 = لم يُقَس بعد). */
    val lastBootMs: StateFlow<Long> = _lastBootMs

    @Synchronized
    fun start(context: Context) {
        val app = context.applicationContext
        wantRunning = true
        Prefs.setGatewayWanted(app, true)
        if (job?.isActive == true && _state.value != GatewayState.ERROR) return
        if (job?.isActive == true) { generation.incrementAndGet(); job?.cancel(); job = null }
        val gen = generation.incrementAndGet()
        job = scope.launch { supervise(app, gen) }
    }

    @Synchronized
    fun stop(context: Context, clearWanted: Boolean = true) {
        wantRunning = false
        generation.incrementAndGet()
        if (clearWanted) Prefs.setGatewayWanted(context.applicationContext, false)
        killProcess()
        job?.cancel()
        job = null
        _state.value = GatewayState.STOPPED
    }

    fun restart(context: Context) {
        stop(context, clearWanted = false)
        start(context)
    }

    private fun killProcess() {
        val p = process ?: return
        process = null
        try {
            p.destroy() // SIGTERM: السكربت يمررها للـgateway
            scope.launch { delay(5_000L); if (p.isAlive) p.destroyForcibly() }
        } catch (_: Exception) {
            try { p.destroyForcibly() } catch (_: Exception) { }
        }
    }

    private suspend fun supervise(context: Context, gen: Int) {
        val runner = ProotRunner(context)
        val installer = RootfsInstaller(context)
        val bridge = AndroidBridge(context)
        if (!installer.isInstalled) {
            _state.value = GatewayState.NOT_INSTALLED
            Log.i(TAG, "Rootfs not installed; supervisor idle")
            return
        }
        val scriptsReady = try {
            installer.refreshScriptsIfChanged()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to refresh scripts", e)
            false
        }
        if (!scriptsReady) {
            _state.value = GatewayState.ERROR
            Log.e(TAG, "Bundled scripts migration failed; gateway not started with stale tools")
            return
        }
        // An APK update kills the Android process but PRoot guest children
        // can survive as orphans holding :8642 with the OLD tool list.
        // Health alone then falsely accepts the stale gateway. Kill any
        // orphan supervisor/gateway/MCP before first launch in this app
        // process, and refuse to start if the old gateway still answers.
        if (!killOrphanGuestGateway(runner)) {
            _state.value = GatewayState.ERROR
            Log.e(TAG, "Old gateway still answers after orphan cleanup; refusing stale tools")
            return
        }
        val backoffMs = java.util.concurrent.atomic.AtomicLong(500L)
        while (wantRunning && gen == generation.get()) {
            var healthJob: Job? = null
            var drain: Job? = null
            try {
                _state.value = GatewayState.STARTING
                val bootStart = System.currentTimeMillis()
                Log.i(TAG, "BOOT_STAGE app_supervise_start=$bootStart")
                val gatewayGeneration = "${System.currentTimeMillis()}-$gen"
                val p = runner.execShell(
                    "exec /usr/local/bin/hermes-supervisor.sh",
                    mapOf("HERMES_GATEWAY_GENERATION" to gatewayGeneration)
                )
                Log.i(TAG, "BOOT_STAGE proot_launched=${System.currentTimeMillis()}")
                process = p
                // RUNNING فقط بعد /health سليم فعلياً (كانت تُعلن فور
                // بدء العملية قبل جاهزية API). القياس يُسجَّل ويُحفظ.
                healthJob = scope.launch {
                    if (!awaitHealthy(p)) {
                        // لا STARTING أبدياً: مهلة صحة منتهية = خطأ ظاهر.
                        if (wantRunning && gen == generation.get() && process === p) {
                            if (p.isAlive) p.destroy()
                            _state.value = GatewayState.ERROR
                            Log.e(TAG, "Gateway never became healthy; see supervisor log")
                        }
                    } else if (wantRunning && gen == generation.get() && process === p &&
                        !generationMarkerMatches(context, gatewayGeneration)) {
                        // Healthy port, wrong generation = orphan old gateway.
                        if (p.isAlive) p.destroy()
                        _state.value = GatewayState.ERROR
                        Log.e(TAG, "Gateway generation mismatch; refusing stale gateway")
                    } else if (wantRunning && gen == generation.get() && process === p) {
                        backoffMs.set(500L)
                        val bootMs = System.currentTimeMillis() - bootStart
                        _lastBootMs.value = bootMs
                        Prefs.setLastGatewayBootMs(context, bootMs)
                        Log.i(TAG, "HERMES_BOOT_MS=$bootMs")
                        Log.i(TAG, "BOOT_STAGE health_ready=${System.currentTimeMillis()}")
                        if (wantRunning && gen == generation.get() && process === p && p.isAlive) {
                            _state.value = GatewayState.RUNNING
                        }
                    }
                }
                // تصريف المخرجات في خيط جانبي حتى لا يمتلئ الأنبوب.
                drain = scope.launch {
                    try {
                        p.inputStream.bufferedReader().forEachLine {
                            Log.i(TAG, it.take(300))
                        }
                    } catch (_: Exception) { }
                }
                val code = p.waitFor()
                healthJob?.cancel()
                drain?.cancel()
                Log.w(TAG, "Supervisor exited ($code)")
                if (wantRunning && gen == generation.get()) {
                    _state.value = GatewayState.ERROR
                    bridge.notifyTask("Hermes Gateway", "توقف وأعيد تشغيله تلقائياً")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                healthJob?.cancel(); drain?.cancel(); throw e
            } catch (e: Exception) {
                healthJob?.cancel()
                drain?.cancel()
                Log.e(TAG, "Failed to start supervisor", e)
                if (gen == generation.get()) _state.value = GatewayState.ERROR
            }
            if (!wantRunning || gen != generation.get()) break
            val delayMs = backoffMs.get()
            delay(delayMs)
            backoffMs.set((delayMs * 2).coerceAtMost(30_000L))
        }
        if (!wantRunning && gen == generation.get()) _state.value = GatewayState.STOPPED
    }

    private fun generationMarkerMatches(context: Context, expected: String): Boolean = try {
        java.io.File(context.filesDir, "ubuntu-rootfs/root/.hermes/gateway-generation")
            .readText().trim() == expected
    } catch (_: Exception) { false }

    private fun healthOk(): Boolean = try {
        val conn = URL("http://127.0.0.1:8642/health")
            .openConnection() as HttpURLConnection
        conn.connectTimeout = 500; conn.readTimeout = 500
        conn.requestMethod = "GET"
        conn.setRequestProperty("Connection", "close")
        val code = conn.responseCode
        try { (if (code in 200..299) conn.inputStream else conn.errorStream)?.close() } catch (_: Exception) { }
        conn.disconnect(); code in 200..299
    } catch (_: Exception) { false }

    /** Kill guest processes orphaned by an APK update/app death. Bracket
     * patterns keep pkill from matching this cleanup shell itself. */
    private fun killOrphanGuestGateway(runner: ProotRunner): Boolean {
        val patterns = listOf(
            "[h]ermes gateway run", "[h]ermes-supervisor.sh",
            "[h]ermes-browser-mcp.py", "[h]ermes-link-mcp.py"
        )
        return try {
            for (signal in listOf("TERM", "KILL")) {
                val cmd = patterns.joinToString("; ") { "pkill -$signal -f '$it' 2>/dev/null" } + "; true"
                runCatching { runner.runShellCapture(cmd) }
                Thread.sleep(if (signal == "TERM") 800L else 400L)
                if (!healthOk()) return true
            }
            !healthOk()
        } catch (e: Exception) {
            Log.e(TAG, "Orphan gateway cleanup failed", e); !healthOk()
        }
    }

    /** ينتظر /health حتى 180 ثانية أو موت العملية؛ فحص متكيف 250ms→2s. */
    private suspend fun awaitHealthy(p: Process): Boolean {
        val deadline = System.currentTimeMillis() + 180_000L
        var interval = 250L
        while (p.isAlive && wantRunning && System.currentTimeMillis() < deadline) {
            val ok = try {
                val conn = URL("http://127.0.0.1:8642/health")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 800
                conn.readTimeout = 800
                conn.requestMethod = "GET"
                conn.setRequestProperty("Connection", "close")
                val code = conn.responseCode
                try {
                    (if (code in 200..299) conn.inputStream else conn.errorStream)?.close()
                } catch (_: Exception) { }
                conn.disconnect()
                code in 200..299
            } catch (_: Exception) {
                false
            }
            if (ok) return true
            delay(interval)
            interval = (interval * 2).coerceAtMost(500L)
        }
        return false
    }

    private const val TAG = "HermesSupervisor"
}
