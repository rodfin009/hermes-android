package com.hermes.android.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import com.hermes.android.data.HermesData
import com.hermes.android.data.HermesProviders
import com.hermes.android.data.Prefs
import com.hermes.android.linux.GatewayState
import com.hermes.android.linux.ProcessSupervisor
import com.hermes.android.linux.ProotRunner
import com.hermes.android.linux.RootfsInstaller
import com.hermes.android.linux.TerminalManager
import com.hermes.android.net.ChatActivity
import com.hermes.android.net.CrashReporter
import com.hermes.android.net.HermesApiClient
import com.hermes.android.net.UpdateManager
import com.hermes.android.service.HermesForegroundService
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RunState(val label: String) {
    STOPPED("متوقف"), STARTING("يقلع…"), RUNNING("يعمل"), ERROR("خطأ"), NOT_INSTALLED("غير مثبّت")
}

data class ChatMessage(val fromUser: Boolean, val text: String)

data class CronTask(
    val id: Int,
    var name: String,
    var schedule: String,
    var enabled: Boolean,
    var lastRun: String,
    val hermesId: String = ""
)

data class GuestProcess(val name: String, val detail: String, var running: Boolean)

data class SkillItem(
    val name: String, val description: String, var enabled: Boolean,
    val dirPath: String = ""
)

data class GatewayPlatform(val name: String, val tag: String, var enabled: Boolean)

/** بطاقة معاينة يعلنها الوكيل نفسه داخل المحادثة. */
data class PreviewCard(val port: String, val title: String, val url: String)

class HermesUiState(private val appContext: Context) : ViewModel() {

    companion object {
        private const val INSTALL_NOTIFICATION_ID = 3001
        private val PREVIEW_REGEX =
            Regex("(?:localhost|127\\.0\\.0\\.1|0\\.0\\.0\\.0):(\\d{2,5})")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val installer = RootfsInstaller(appContext)
    private val runner = ProotRunner(appContext)
    private val api = HermesApiClient(appContext)
    private val updater = UpdateManager(appContext)
    private val data = HermesData(appContext)

    var ubuntuState by mutableStateOf(RunState.NOT_INSTALLED)
    var hermesState by mutableStateOf(RunState.NOT_INSTALLED)
    var gatewayState by mutableStateOf(RunState.STOPPED)
    var serviceState by mutableStateOf(RunState.RUNNING)
    var installProgress by mutableStateOf(0f)
    var installing by mutableStateOf(false)
    var installLog by mutableStateOf("")
    var banner by mutableStateOf<String?>(null)

    var chatBusy by mutableStateOf(false)
    val chatActivity = mutableStateListOf<ChatActivityStep>()
    private var chatJob: Job? = null
    private var chatGeneration = 0

    fun stopChat() { chatJob?.cancel() }

    fun newChat() {
        chatGeneration++
        chatJob?.cancel()
        chatJob = null
        chatBusy = false
        chatActivity.clear()
        messages.clear()
    }

    private fun setReply(generation: Int, index: Int, text: String) {
        if (generation != chatGeneration) return
        if (index in messages.indices) messages[index] = ChatMessage(false, text)
    }

    fun dispose() {
        chatJob?.cancel()
        chatJob = null
        scope.cancel()
    }

    override fun onCleared() {
        dispose()
        super.onCleared()
    }

    var provider by mutableStateOf(Prefs.provider(appContext))
    var modelName by mutableStateOf(Prefs.model(appContext))

    val messages = mutableStateListOf(
        ChatMessage(
            false,
            "مرحباً رياض، أنا Hermes. أجهّز Ubuntu وHermes تلقائياً عند أول تشغيل — " +
                "اختر نموذجاً من الزر أعلى الشاشة وكلمني من هنا."
        )
    )

    // ---------- التفكير وحد الوكلاء (توجيهات حقيقية تُرسل مع كل طلب) ----------
    var reasoningLevel by mutableStateOf("")
    var subagentLimit by mutableStateOf(UiPrefs.subagentLimit(appContext))

    fun providerId(): String =
        HermesProviders.all.firstOrNull { it.displayName == provider || it.id == provider }?.id
            ?: "custom"

    fun reasoningSpec(): ReasoningSpec = ReasoningCatalog.specFor(modelName)

    fun setReasoning(level: String) {
        reasoningLevel = level
        UiPrefs.setReasoning(appContext, providerId(), modelName, level)
    }

    fun cycleReasoning() {
        val opts = reasoningSpec().options
        if (opts.isEmpty()) return
        val i = opts.indexOf(reasoningLevel)
        setReasoning(opts[(i + 1) % opts.size])
    }

    fun updateSubagentLimit(v: Float) {
        subagentLimit = v
        UiPrefs.setSubagentLimit(appContext, v)
    }

    private fun sessionDirectives(): List<HermesApiClient.ChatTurn> {
        val parts = mutableListOf<String>()
        when (val spec = reasoningSpec()) {
            ReasoningSpec.None -> Unit
            ReasoningSpec.Toggle -> parts += if (reasoningLevel == "off")
                "For this request disable extended thinking/reasoning."
            else "For this request enable extended thinking/reasoning."
            is ReasoningSpec.Levels -> {
                val lvl = reasoningLevel.ifBlank { spec.default }
                parts += "For this request set reasoning effort to \"$lvl\"."
            }
        }
        if (subagentLimit.roundToInt() != 3) {
            parts += "Limit concurrent subagents to ${subagentLimit.roundToInt()}."
        }
        return if (parts.isEmpty()) emptyList()
        else listOf(HermesApiClient.ChatTurn("system", parts.joinToString(" ")))
    }

    val toolToggles = mutableStateListOf(
        "Terminal" to true, "الملفات" to true, "الويب" to true,
        "الرؤية" to false, "الصوت TTS" to false, "MCP" to true,
        "تنفيذ كود" to true, "Subagents" to true
    )

    var terminalSession by mutableStateOf(1)
    val terminalLines get() = TerminalManager.session(terminalSession).lines

    // ---------- المعاينة: الوكيل يعلنها، لا إدخال يدوي من المستخدم ----------
    var previewPort by mutableStateOf("3000")
    var previewOpen by mutableStateOf(false)
    var previewReloads by mutableStateOf(0)
    var previewCard by mutableStateOf<PreviewCard?>(null)
    private var dismissedPreviewPort: String? = null

    fun dismissPreviewCard() {
        dismissedPreviewPort = previewCard?.port
        previewCard = null
    }

    fun refreshPreview() { previewReloads++ }

    /** يلتقط أي منفذ خادم يعلنه الوكيل في نشاطه (يستثني منفذ API نفسه). */
    private fun detectPreview(text: String) {
        val match = PREVIEW_REGEX.find(text) ?: return
        val port = match.groupValues[1]
        if (port == "8642") return
        previewPort = port
        previewOpen = true
        if (previewCard == null && dismissedPreviewPort == port) return
        if (previewCard?.port != port) {
            val title = if (text.contains("next", true)) "Next.js" else "معاينة المشروع"
            previewCard = PreviewCard(port, title, "http://localhost:$port")
            previewReloads++
        }
    }

    val cronTasks = mutableStateListOf<CronTask>()
    val processes = mutableStateListOf(
        GuestProcess("hermes gateway", "Gateway + Cron + API :8642", false),
        GuestProcess("next-server", "Next.js dev — localhost:3000", false),
        GuestProcess("bash (Terminal)", "جلسة داخل Ubuntu", false)
    )

    @Volatile private var nextProcess: Process? = null

    val skills = mutableStateListOf<SkillItem>()
    var memoryText by mutableStateOf("")
    var userText by mutableStateOf("")

    val gateways = mutableStateListOf(
        GatewayPlatform("Telegram", "بعيد", false),
        GatewayPlatform("Discord", "بعيد", false),
        GatewayPlatform("Slack", "بعيد", false),
        GatewayPlatform("WhatsApp", "بعيد", false),
        GatewayPlatform("Email", "بعيد", false),
        GatewayPlatform("Matrix", "بعيد", false),
        GatewayPlatform("ntfy", "بعيد", false),
        GatewayPlatform("Signal", "مشروط", false),
        GatewayPlatform("API Server :8642", "محلي", true)
    )

    var themeMode by mutableStateOf(HermesThemeMode.SYSTEM)
    var rtl by mutableStateOf(true)
    var backgroundAlways by mutableStateOf(Prefs.backgroundAlways(appContext))
    var wakeLock by mutableStateOf(Prefs.wakeLock(appContext))
    var bootStart by mutableStateOf(Prefs.bootStart(appContext))
    var taskNotifications by mutableStateOf(Prefs.taskNotifications(appContext))
    var batteryExempt by mutableStateOf(false)
    var notificationsGranted by mutableStateOf(false)
    var storageShared by mutableStateOf(false)
    var storageText by mutableStateOf("")
    var updateStatus by mutableStateOf("")
    var updateBusy by mutableStateOf(false)
    var pendingUpdate by mutableStateOf<UpdateManager.UpdateInfo?>(null)

    val appVersionText: String
        get() = "الإصدار الحالي: ${updater.currentVersionName} (${updater.currentVersionCode})"

    init {
        reasoningLevel = UiPrefs.reasoning(appContext, providerId(), modelName)
            ?: reasoningSpec().default
        refreshStatus()
        loadHermesData()
        checkForUpdate(silent = true)
        if (!installer.isInstalled) {
            banner = "بدأ تثبيت Ubuntu وHermes تلقائياً — تابع التقدم هنا وفي الإشعارات."
            startInstall()
        } else if (Prefs.gatewayWanted(appContext)) {
            startGateway()
        }
        scope.launch {
            ProcessSupervisor.state.collect { gs ->
                gatewayState = when (gs) {
                    GatewayState.RUNNING -> RunState.RUNNING
                    GatewayState.STARTING -> RunState.STARTING
                    GatewayState.ERROR -> RunState.ERROR
                    GatewayState.NOT_INSTALLED -> RunState.NOT_INSTALLED
                    GatewayState.STOPPED -> RunState.STOPPED
                }
                processes[0] = processes[0].copy(running = gs == GatewayState.RUNNING)
            }
        }
        scope.launch {
            while (true) {
                if (installer.isInstalled) {
                    val healthy = withContext(Dispatchers.IO) {
                        runCatching { api.health() }.getOrDefault(false)
                    }
                    if (healthy && gatewayState != RunState.RUNNING) {
                        gatewayState = RunState.RUNNING
                        hermesState = RunState.RUNNING
                    } else if (!healthy && gatewayState == RunState.RUNNING &&
                        !ProcessSupervisor.isRunning
                    ) {
                        gatewayState = RunState.STOPPED
                    }
                    if (!healthy && Prefs.gatewayWanted(appContext) &&
                        !ProcessSupervisor.isRunning &&
                        (gatewayState == RunState.STOPPED ||
                            gatewayState == RunState.NOT_INSTALLED)
                    ) {
                        startGateway()
                    }
                }
                delay(10_000)
            }
        }
    }

    fun refreshStatus() {
        val installed = installer.isInstalled
        ubuntuState = when {
            installed -> RunState.RUNNING
            installer.isRootfsExtracted -> RunState.STARTING
            else -> RunState.NOT_INSTALLED
        }
        hermesState = if (installed) RunState.RUNNING else RunState.NOT_INSTALLED
        val pm = appContext.getSystemService(PowerManager::class.java)
        batteryExempt = pm.isIgnoringBatteryOptimizations(appContext.packageName)
        val nm = appContext.getSystemService(NotificationManager::class.java)
        notificationsGranted = nm.areNotificationsEnabled()
        processes[2] = processes[2].copy(
            running = TerminalManager.session(terminalSession).alive
        )
        processes[1] = processes[1].copy(running = nextProcess?.isAlive == true)
    }

    // ---------- التثبيت ----------
    private fun notifyInstallProgress(text: String, percent: Int, done: Boolean = false) {
        try {
            val nm = appContext.getSystemService(NotificationManager::class.java)
            val builder = androidx.core.app.NotificationCompat.Builder(
                appContext, HermesForegroundService.CHANNEL_TASKS
            )
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("تثبيت Ubuntu وHermes")
                .setContentText(text)
                .setOngoing(!done)
                .setAutoCancel(done)
            if (!done) builder.setProgress(100, percent.coerceIn(0, 100), false)
            nm.notify(INSTALL_NOTIFICATION_ID, builder.build())
        } catch (_: Exception) {
        }
    }

    fun startInstall() {
        if (installing) return
        installing = true
        installProgress = 0f
        installLog = ""
        ubuntuState = RunState.STARTING
        scope.launch {
            installer.install { progress ->
                scope.launch {
                    when (progress) {
                        is RootfsInstaller.Progress.Downloading -> {
                            installProgress = progress.percent / 100f * 0.4f
                            installLog = "تنزيل Ubuntu Base… ${progress.percent}%"
                            notifyInstallProgress(installLog, (installProgress * 100).toInt())
                        }
                        RootfsInstaller.Progress.Extracting -> {
                            installProgress = 0.45f; installLog = "استخراج Ubuntu…"
                            notifyInstallProgress(installLog, 45)
                        }
                        RootfsInstaller.Progress.ConfiguringUbuntu -> {
                            installProgress = 0.6f; installLog = "إعداد Ubuntu وحزمها…"
                            notifyInstallProgress(installLog, 60)
                        }
                        RootfsInstaller.Progress.InstallingHermes -> {
                            installProgress = 0.8f; installLog = "تثبيت Hermes Agent…"
                            notifyInstallProgress(installLog, 80)
                        }
                        is RootfsInstaller.Progress.Log ->
                            installLog = progress.line.take(160)
                        RootfsInstaller.Progress.Done -> {
                            installProgress = 1f
                            installing = false
                            banner = "اكتمل التثبيت وGateway يُقلع الآن. اختر نموذجاً للبدء."
                            notifyInstallProgress("اكتمل التثبيت — Hermes جاهز", 100, done = true)
                            startGateway()
                            refreshStatus(); loadHermesData()
                        }
                        is RootfsInstaller.Progress.Failed -> {
                            installing = false
                            ubuntuState = RunState.ERROR
                            banner = "فشل التثبيت: ${progress.reason}"
                            notifyInstallProgress("فشل التثبيت: ${progress.reason}", 0, done = true)
                            CrashReporter.reportError(
                                "install-failed",
                                RuntimeException(
                                    progress.reason + "\n--- install log tail ---\n" +
                                        installLog.takeLast(6000)
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // ---------- Gateway ----------
    private fun serviceIntent(action: String?) {
        val intent = Intent(appContext, HermesForegroundService::class.java)
        if (action != null) intent.action = action
        ContextCompat.startForegroundService(appContext, intent)
        serviceState = RunState.RUNNING
    }

    fun startGateway() {
        if (!installer.isInstalled) {
            banner = "التثبيت لم يكتمل بعد — تابع التقدم في حالة النظام."
            return
        }
        gatewayState = RunState.STARTING
        serviceIntent(HermesForegroundService.ACTION_START_GATEWAY)
    }

    fun stopGateway() {
        serviceIntent(HermesForegroundService.ACTION_STOP_GATEWAY)
        gatewayState = RunState.STOPPED
    }

    fun toggleGateway() {
        if (gatewayState == RunState.RUNNING || gatewayState == RunState.STARTING) stopGateway()
        else startGateway()
    }

    // ---------- المحادثة ----------
    fun sendChat(text: String) {
        if (text.isBlank() || chatBusy) return
        messages.add(ChatMessage(true, text))
        if (!installer.isInstalled) {
            messages.add(ChatMessage(false, "التثبيت لم يكتمل بعد — تابع التقدم في «حالة النظام» ثم أعد الإرسال."))
            return
        }
        chatBusy = true
        chatActivity.clear()
        val generation = ++chatGeneration
        val replyIndex = messages.size
        messages.add(ChatMessage(false, "…"))
        val history = sessionDirectives() + messages.dropLast(1).map {
            HermesApiClient.ChatTurn(if (it.fromUser) "user" else "assistant", it.text)
        }
        chatJob = scope.launch {
            try {
                val healthy = withContext(Dispatchers.IO) {
                    runCatching { api.health() }.getOrDefault(false)
                }
                if (!healthy) {
                    startGateway()
                    setReply(generation, replyIndex, "أُقلع Gateway الآن… أعد الإرسال بعد ثوانٍ.")
                    return@launch
                }
                val sb = StringBuilder()
                api.chat(
                    history, modelName,
                    onActivity = {
                        if (generation == chatGeneration) {
                            when (it) {
                                is ChatActivity.ToolResult -> detectPreview(it.preview)
                                is ChatActivity.Event ->
                                    detectPreview(it.name + " " + (it.detail ?: ""))
                                is ChatActivity.Status -> detectPreview(it.text)
                                else -> Unit
                            }
                            chatActivity.applyChatActivity(it)
                        }
                    }
                ) { delta ->
                    if (generation == chatGeneration) {
                        sb.append(delta)
                        detectPreview(delta)
                        setReply(generation, replyIndex, sb.toString())
                    }
                }
                if (sb.isEmpty()) {
                    setReply(generation, replyIndex, "(رد فارغ من Hermes — تحقق من المزوّد والنموذج)")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                setReply(generation, replyIndex, "أُوقف الرد.")
            } catch (e: Exception) {
                setReply(
                    generation, replyIndex,
                    "تعذر الاتصال بـHermes API: ${e.message}. تأكد أن Gateway يعمل وأن مزوّداً مفعّلاً."
                )
            } finally {
                if (generation == chatGeneration) {
                    chatActivity.finishChatActivity()
                    chatBusy = false
                }
            }
        }
    }

    /** أزرار «اسأل الوكيل»: فعل حقيقي بدل لافتة إرشادية. */
    fun askAgent(prompt: String): Boolean {
        if (chatBusy) {
            banner = "الوكيل مشغول حالياً — أوقف الرد أو انتظر اكتماله."
            return false
        }
        sendChat(prompt)
        return true
    }

    fun updateProvider(value: String) {
        provider = value
        Prefs.setProvider(appContext, value)
        reasoningLevel = UiPrefs.reasoning(appContext, providerId(), modelName)
            ?: reasoningSpec().default
    }

    fun updateModel(value: String) {
        modelName = value
        Prefs.setModel(appContext, value)
        reasoningLevel = UiPrefs.reasoning(appContext, providerId(), value)
            ?: ReasoningCatalog.specFor(value).default
    }

    // ---------- إجراءات سريعة ----------
    fun startNextJs() {
        if (!installer.isInstalled) { banner = "التثبيت لم يكتمل بعد."; return }
        if (nextProcess?.isAlive == true) {
            banner = "Next.js يعمل على :$previewPort"
            previewOpen = true
            return
        }
        banner = "جارٍ إنشاء/تشغيل مشروع Next.js داخل Ubuntu…"
        previewPort = "3000"
        scope.launch(Dispatchers.IO) {
            try {
                val p = runner.execScript("nextjs-smoke.sh")
                nextProcess = p
                withContext(Dispatchers.Main) { refreshStatus() }
                runner.runStreaming(p) { line ->
                    scope.launch {
                        TerminalManager.session(1).append("[next] $line")
                        detectPreview(line)
                        if (line.contains("Ready") || line.contains("serving")) {
                            banner = "Next.js يعمل — بطاقة المعاينة ظهرت في المحادثة."
                            previewOpen = true
                            if (previewCard == null || previewCard?.port != "3000") {
                                previewCard = PreviewCard("3000", "Next.js", "http://localhost:3000")
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                scope.launch { banner = "فشل Next.js: ${e.message}" }
            } finally {
                scope.launch { refreshStatus() }
            }
        }
    }

    fun stopNextJs() {
        nextProcess?.destroy()
        nextProcess = null
        previewOpen = false
        refreshStatus()
    }

    fun healthCheck() {
        scope.launch {
            banner = "جارٍ الفحص الصحي…"
            val healthy = installer.isInstalled && withContext(Dispatchers.IO) {
                runCatching { api.health() }.getOrDefault(false)
            }
            val doctor = if (installer.isInstalled) {
                withContext(Dispatchers.IO) {
                    try {
                        runner.runShellCapture("timeout 60 hermes doctor 2>&1 | tail -20").output
                    } catch (e: Exception) { e.message ?: "" }
                }
            } else ""
            banner = when {
                !installer.isInstalled -> "غير مثبّت بعد."
                healthy -> "API :8642 سليم. ${doctor.lines().lastOrNull { it.isNotBlank() } ?: ""}"
                else -> "API لا يرد. ${doctor.lines().lastOrNull { it.isNotBlank() } ?: "شغّل Gateway."}"
            }
            refreshStatus()
        }
    }

    fun backup() {
        if (!installer.isInstalled) { banner = "لا شيء لنسخه قبل التثبيت."; return }
        banner = "جارٍ إنشاء نسخة احتياطية من ~/.hermes…"
        scope.launch(Dispatchers.IO) {
            try {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US)
                    .format(java.util.Date())
                val name = "hermes-backup-$stamp.tgz"
                val result = runner.runShellCapture(
                    "tar -czf /root/projects/$name -C /root .hermes && ls -lh /root/projects/$name"
                )
                scope.launch {
                    banner = if (result.exitCode == 0) "تم النسخ الاحتياطي: projects/$name"
                    else "فشل النسخ: ${result.output.take(200)}"
                }
            } catch (e: Exception) {
                scope.launch { banner = "فشل النسخ: ${e.message}" }
            }
        }
    }

    // ---------- Terminal ----------
    fun terminalEnsure() {
        TerminalManager.ensureStarted(appContext, terminalSession)
        refreshStatus()
    }

    fun terminalSend(command: String) {
        val s = TerminalManager.ensureStarted(appContext, terminalSession)
        if (s.alive) s.sendLine(command)
        else banner = "الجلسة غير حية — انتظر اكتمال التثبيت."
    }

    fun terminalKey(key: String) = TerminalManager.sendKey(appContext, terminalSession, key)
    fun terminalClear() = TerminalManager.session(terminalSession).lines.clear()

    // ---------- بيانات Hermes ----------
    fun loadHermesData() {
        val gatewayNames = gateways.map { it.name }
        scope.launch(Dispatchers.IO) {
            try {
                val mem = data.readMemory()
                val usr = data.readUser()
                val skillList = data.readSkills()
                val cron = data.readCronJobs()
                val gatewayStates = gatewayNames.map { data.gatewayConfigured(it) }
                val sizeMb = data.rootfsSizeBytes() / (1024 * 1024)
                withContext(Dispatchers.Main) {
                    if (mem.isNotEmpty()) memoryText = mem
                    if (usr.isNotEmpty()) userText = usr
                    if (skillList.isNotEmpty()) {
                        skills.clear()
                        skills.addAll(skillList.map {
                            SkillItem(it.name, it.description, it.enabled, it.dir.absolutePath)
                        })
                    }
                    if (cron.isNotEmpty()) {
                        cronTasks.clear()
                        cronTasks.addAll(cron.mapIndexed { i, job ->
                            CronTask(i + 1, job.name, job.schedule, job.enabled, job.lastRun, job.id)
                        })
                    }
                    gateways.forEachIndexed { i, platform ->
                        if (platform.name != "API Server :8642" && i < gatewayStates.size) {
                            gateways[i] = platform.copy(enabled = gatewayStates[i])
                        }
                    }
                    storageText = if (sizeMb > 0) "حجم Ubuntu وHermes: $sizeMb MB" else ""
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    banner = "تعذر تحميل بيانات Hermes: ${e.message}"
                }
            }
        }
    }

    fun saveMemory() {
        scope.launch(Dispatchers.IO) {
            try {
                data.saveMemory(memoryText, userText)
                scope.launch { banner = "حُفظت الذاكرة في ~/.hermes/memories" }
            } catch (e: Exception) {
                scope.launch { banner = "فشل حفظ الذاكرة: ${e.message}" }
            }
        }
    }

    fun toggleSkill(index: Int, enabled: Boolean) {
        if (index !in skills.indices) return
        val skill = skills[index]
        skills[index] = skill.copy(enabled = enabled)
        if (skill.dirPath.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                try {
                    data.setSkillEnabled(
                        HermesData.Skill(skill.name, skill.description, File(skill.dirPath), enabled),
                        enabled
                    )
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        banner = "فشل تعديل المهارة: ${e.message}"
                        loadHermesData()
                    }
                }
            }
        }
    }

    private fun shq(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    fun cronAction(task: CronTask, action: String) {
        if (!installer.isInstalled) { banner = "التثبيت لم يكتمل بعد."; return }
        val id = task.hermesId.ifBlank { task.name }
        val cmd = when (action) {
            "run" -> "hermes cron run ${shq(id)} 2>&1 | tail -5"
            "delete" -> "hermes cron delete ${shq(id)} 2>&1 | tail -5"
            "toggle" -> "hermes cron ${if (task.enabled) "resume" else "pause"} ${shq(id)} 2>&1 | tail -5"
            else -> return
        }
        scope.launch(Dispatchers.IO) {
            val result = try { runner.runShellCapture(cmd) } catch (e: Exception) { null }
            scope.launch {
                banner = result?.output?.lines()?.lastOrNull { it.isNotBlank() }
                    ?: "نُفذ أمر Cron: $action"
                loadHermesData()
            }
        }
    }

    fun cronAdd(name: String, schedule: String) {
        if (!installer.isInstalled) { banner = "التثبيت لم يكتمل بعد."; return }
        scope.launch(Dispatchers.IO) {
            val result = try {
                runner.runShellCapture(
                    "hermes cron create ${shq(schedule)} ${shq(name)} 2>&1 | tail -5"
                )
            } catch (e: Exception) { null }
            scope.launch {
                banner = result?.output?.lines()?.lastOrNull { it.isNotBlank() }
                    ?: "أُرسل طلب إنشاء المهمة إلى Hermes Cron"
                loadHermesData()
            }
        }
    }

    fun toggleProcess(index: Int) {
        when (index) {
            0 -> toggleGateway()
            1 -> if (nextProcess?.isAlive == true) stopNextJs() else startNextJs()
            2 -> terminalEnsure()
        }
        refreshStatus()
    }

    // ---------- الإعدادات ----------
    fun updateBackgroundAlways(v: Boolean) {
        backgroundAlways = v
        Prefs.setBackgroundAlways(appContext, v)
        if (v) serviceIntent(null)
        else {
            serviceIntent(HermesForegroundService.ACTION_STOP_SERVICE)
            serviceState = RunState.STOPPED
        }
    }

    fun updateWakeLock(v: Boolean) {
        wakeLock = v
        Prefs.setWakeLock(appContext, v)
        if (backgroundAlways) serviceIntent(null)
    }

    fun updateBootStart(v: Boolean) {
        bootStart = v
        Prefs.setBootStart(appContext, v)
    }

    fun updateTaskNotifications(v: Boolean) {
        taskNotifications = v
        Prefs.setTaskNotifications(appContext, v)
    }

    fun requestBatteryExemption() {
        try {
            val intent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${appContext.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        } catch (_: Exception) {
            try {
                appContext.startActivity(
                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
                banner = "افتح إعدادات البطارية يدوياً واسمح لـHermes بالعمل بالخلفية."
            }
        }
        scope.launch { delay(1500); refreshStatus() }
    }

    // ---------- التحديث ----------
    fun checkForUpdate(silent: Boolean = false) {
        if (updateBusy) return
        updateBusy = true
        if (!silent) updateStatus = "جارٍ فحص التحديث…"
        scope.launch(Dispatchers.IO) {
            var autoDownload = false
            try {
                val info = updater.checkForUpdate()
                withContext(Dispatchers.Main) {
                    pendingUpdate = info
                    updateStatus = if (info != null) {
                        "يوجد تحديث: ${info.versionName} (${info.versionCode})" +
                            if (info.notes.isNotBlank()) "\n${info.notes}" else ""
                    } else "التطبيق محدّث. $appVersionText"
                    if (info != null) {
                        banner = "يوجد تحديث للتطبيق: ${info.versionName} — يُنزَّل الآن تلقائياً."
                    }
                }
                if (silent && info != null) {
                    autoDownload = true
                    withContext(Dispatchers.Main) {
                        updateBusy = false
                        downloadAndInstallUpdate()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (!silent) updateStatus = "فشل فحص التحديث: ${e.message}"
                }
            } finally {
                if (!autoDownload) {
                    withContext(Dispatchers.Main) { updateBusy = false }
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val info = pendingUpdate ?: run { checkForUpdate(); return }
        if (!updater.canInstallPackages()) {
            updateStatus = "اسمح أولاً بتثبيت التطبيقات من Hermes في الإعدادات، ثم اضغط الزر مجدداً."
            updater.openInstallPermissionSettings()
            return
        }
        if (updateBusy) return
        updateBusy = true
        updateStatus = "جارٍ تنزيل التحديث ${info.versionName}…"
        scope.launch(Dispatchers.IO) {
            try {
                val file = updater.downloadApk(info) { progress ->
                    scope.launch {
                        updateStatus = if (progress >= 0f) "تنزيل التحديث: ${(progress * 100).toInt()}%"
                        else "جارٍ تنزيل التحديث…"
                    }
                }
                withContext(Dispatchers.Main) {
                    updateStatus = "اكتمل التنزيل — أكّد التثبيت في شاشة النظام."
                    updater.installApk(file)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    updateStatus = "فشل تنزيل التحديث: ${e.message}"
                }
            } finally {
                withContext(Dispatchers.Main) { updateBusy = false }
            }
        }
    }

    fun updateScripts() {
        if (updateBusy) return
        updateBusy = true
        updateStatus = "جارٍ تحديث السكربتات من GitHub…"
        scope.launch(Dispatchers.IO) {
            val report = try { updater.updateScripts() }
            catch (e: Exception) { "فشل تحديث السكربتات: ${e.message}" }
            withContext(Dispatchers.Main) {
                updateStatus = report
                updateBusy = false
            }
        }
    }

    fun emergencyStop() {
        stopChat()
        chatBusy = false
        stopGateway()
        stopNextJs()
        previewCard = null
        previewOpen = false
        TerminalManager.stopAll()
        serviceIntent(HermesForegroundService.ACTION_STOP_SERVICE)
        serviceState = RunState.STOPPED
        banner = "أُوقف كل شيء."
        refreshStatus()
    }
}