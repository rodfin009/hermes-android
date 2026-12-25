package com.hermes.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * حالة واجهة محلية (stub) لعرض كل الشاشات والأزرار قبل ربط Hermes فعلياً.
 * عند التكامل الحقيقي تُستبدل هذه الحالة ببيانات Gateway/API على
 * 127.0.0.1:8642 وبأحداث الخدمة الخلفية، دون تغيير الشاشات.
 */
enum class RunState(val label: String) {
    STOPPED("متوقف"), STARTING("يقلع…"), RUNNING("يعمل"), ERROR("خطأ"), NOT_INSTALLED("غير مثبّت")
}

data class ChatMessage(val fromUser: Boolean, val text: String)

data class CronTask(
    val id: Int,
    var name: String,
    var schedule: String,
    var enabled: Boolean,
    var lastRun: String
)

data class GuestProcess(val name: String, val detail: String, var running: Boolean)

data class SkillItem(val name: String, val description: String, var enabled: Boolean)

data class GatewayPlatform(
    val name: String,
    val tag: String, // محلي / بعيد / مشروط
    var enabled: Boolean
)

class HermesUiState {
    // حالة الطبقات
    var ubuntuState by mutableStateOf(RunState.NOT_INSTALLED)
    var hermesState by mutableStateOf(RunState.NOT_INSTALLED)
    var gatewayState by mutableStateOf(RunState.STOPPED)
    var serviceState by mutableStateOf(RunState.RUNNING)
    var installProgress by mutableStateOf(0f) // 0..1، للعرض فقط
    var banner by mutableStateOf<String?>(null)

    // المحادثة والنموذج والأدوات
    var provider by mutableStateOf("OpenRouter")
    var modelName by mutableStateOf("اختر نموذجاً")
    val messages = mutableStateListOf(
        ChatMessage(false, "مرحباً رياض، أنا Hermes. هذه واجهة تجريبية محلية — لم أتصل بـUbuntu بعد، لكن كل الأزرار والخيارات هنا جاهزة للربط.")
    )
    val toolToggles = mutableStateListOf(
        "Terminal" to true, "الملفات" to true, "الويب" to true,
        "الرؤية" to false, "الصوت TTS" to false, "MCP" to true,
        "تنفيذ كود" to true, "Subagents" to true
    )

    // Terminal
    val terminalLines = mutableStateListOf(
        "Ubuntu 24.04 ARM64 — جلسة تجريبية (stub)",
        "hermes@android:~$ hermes --version",
        "(سيظهر الإصدار الحقيقي بعد تثبيت Ubuntu وHermes)",
        "hermes@android:~$ "
    )
    var terminalSession by mutableStateOf(1)

    // معاينة localhost
    var previewPort by mutableStateOf("3000")
    var previewOpen by mutableStateOf(false)
    var previewReloads by mutableStateOf(0)

    // المهام والعمليات
    val cronTasks = mutableStateListOf(
        CronTask(1, "موجز صباحي", "كل يوم 08:00", true, "لم يعمل بعد"),
        CronTask(2, "نسخ احتياطي لـ ~/.hermes", "كل يوم 03:00", true, "لم يعمل بعد"),
        CronTask(3, "فحص تحديثات Hermes", "كل اثنين 10:00", false, "لم يعمل بعد")
    )
    val processes = mutableStateListOf(
        GuestProcess("hermes gateway", "Gateway + Cron + API :8642", false),
        GuestProcess("next-server", "Next.js dev — localhost:3000", false),
        GuestProcess("bash (Terminal)", "جلسة PTY داخل Ubuntu", true)
    )
    var subagentLimit by mutableStateOf(3f)

    // Skills والذاكرة
    val skills = mutableStateListOf(
        SkillItem("github-pr-workflow", "إنشاء ومراجعة Pull Requests", true),
        SkillItem("nextjs-project", "إنشاء وتشغيل مشاريع Next.js على localhost", true),
        SkillItem("web-research", "بحث ويب مع مصادر", true),
        SkillItem("daily-briefing", "موجز يومي مجدول", false)
    )
    var memoryText by mutableStateOf("MEMORY.md — ملاحظات Hermes الدائمة ستظهر هنا بعد الربط.")
    var userText by mutableStateOf("USER.md — تفضيلاتك التي يتذكرها Hermes ستظهر هنا.")

    // بوابات المراسلة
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

    // الإعدادات والأذونات
    var themeMode by mutableStateOf(ThemeMode.SYSTEM)
    var rtl by mutableStateOf(true)
    var backgroundAlways by mutableStateOf(true)
    var wakeLock by mutableStateOf(false)
    var bootStart by mutableStateOf(true)
    var taskNotifications by mutableStateOf(true)
    var batteryExempt by mutableStateOf(false)
    var notificationsGranted by mutableStateOf(false)
    var storageShared by mutableStateOf(false)

    fun toggleGateway() {
        gatewayState = if (gatewayState == RunState.RUNNING || gatewayState == RunState.STARTING) {
            processes[0] = processes[0].copy(running = false)
            RunState.STOPPED
        } else {
            RunState.STARTING // تتحول إلى RUNNING من الواجهة بعد تأخير قصير (عرض)
        }
    }

    fun gatewayStarted() {
        if (gatewayState == RunState.STARTING) {
            gatewayState = RunState.RUNNING
            processes[0] = processes[0].copy(running = true)
            banner = "Gateway يعمل (عرض محلي) — الربط الحقيقي عند اكتمال Ubuntu/Hermes."
        }
    }
}
