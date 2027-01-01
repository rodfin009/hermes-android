package com.hermes.android.ui

import android.util.Base64
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONArray
import org.json.JSONObject
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.util.UUID
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import com.hermes.android.data.HermesData
import com.hermes.android.data.HermesProviders
import com.hermes.android.data.ProviderAuth
import com.hermes.android.data.ProviderConfigStore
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
import android.app.Activity
import android.app.PendingIntent
import com.hermes.android.oauth.GoogleAuthorization
import com.hermes.android.oauth.HermesOAuthServices
import com.hermes.android.oauth.OAuthEngine
import com.hermes.android.oauth.OAuthFlowType
import com.hermes.android.oauth.OAuthUiState
import com.hermes.android.oauth.TokenBroker
import com.hermes.android.oauth.TokenVault
import com.hermes.android.oauth.VaultAccount
import com.hermes.android.oauth.VaultPermissions
import com.hermes.android.service.HermesForegroundService
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RunState(val label: String) {
    STOPPED("متوقف"), STARTING("يقلع…"), RUNNING("يعمل"), ERROR("خطأ"), NOT_INSTALLED("غير مثبّت")
}

data class PendingAttachment(
    val id: String,
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val isImage: Boolean,
    val thumbnail: ImageBitmap? = null
)

/** مقطع زمني داخل رد الوكيل: تفكير/أدوات أو كلام، بترتيب حدوثه الحقيقي. */
data class ChatSegment(
    val isText: Boolean,
    val text: String = "",
    val steps: List<ChatActivityStep> = emptyList()
)

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val steps: List<ChatActivityStep> = emptyList(),
    val thinkingMs: Long = 0L,
    val done: Boolean = true,
    val isError: Boolean = false,
    val stopped: Boolean = false,
    val at: Long = System.currentTimeMillis(),
    val imageDataUris: List<String> = emptyList(),
    /** سبب عدم اكتمال الرد (انقطاع/حد رموز)؛ النص الجزئي يبقى ظاهراً ولا يبدو مكتملاً. */
    val incompleteReason: String = "",
    /** ما يراه المستخدم في فقاعته؛ يختلف عن نص الطلب عند وجود مرفقات ومسارات داخلية. */
    val displayText: String = "",
    val attachmentCount: Int = 0,
    /** مقاطع الرد بترتيبها الزمني؛ فارغة للرسائل القديمة/المستعادة بلا مقاطع. */
    val segments: List<ChatSegment> = emptyList()
)

data class CronTask(
    val id: Int,
    var name: String,
    var schedule: String,
    var enabled: Boolean,
    var lastRun: String,
    val hermesId: String = ""
)

data class GuestProcess(val name: String, val detail: String, var running: Boolean)
data class SkillItem(val name: String, val description: String, var enabled: Boolean, val dirPath: String = "")
data class GatewayPlatform(
    val name: String,
    val tag: String,
    var enabled: Boolean,
    val id: String = name.lowercase(),
    val configured: Boolean = false
)

data class GatewayFieldSpec(
    val envKey: String,
    val labelAr: String,
    val placeholder: String = "",
    val secret: Boolean = true,
    val required: Boolean = true
)

data class GatewayPlatformSpec(
    val id: String,
    val displayName: String,
    val tag: String,
    val fields: List<GatewayFieldSpec>,
    val noteAr: String = ""
)

data class McpServerItem(
    val name: String,
    val transport: String = "stdio",
    val command: String = "",
    val args: List<String> = emptyList(),
    val url: String = "",
    val env: Map<String, String> = emptyMap(),
    val enabled: Boolean = true,
    val lastTestOutput: String = "",
    val lastTestOk: Boolean? = null
)

object HermesGatewayCatalog {
    val all: List<GatewayPlatformSpec> = listOf(
        GatewayPlatformSpec(
            id = "telegram",
            displayName = "Telegram",
            tag = "بعيد",
            fields = listOf(
                GatewayFieldSpec("TELEGRAM_BOT_TOKEN", "رمز البوت", "123456:ABC-DEF…", secret = true, required = true),
                GatewayFieldSpec("TELEGRAM_ALLOWED_USERS", "المستخدمون المسموحون (اختياري)", "12345678,87654321", secret = false, required = false)
            ),
            noteAr = "احصل على الرمز من @BotFather ثم أعد تشغيل Gateway لتفعيل الربط."
        ),
        GatewayPlatformSpec(
            id = "discord",
            displayName = "Discord",
            tag = "بعيد",
            fields = listOf(
                GatewayFieldSpec("DISCORD_BOT_TOKEN", "رمز البوت", "MTE…", secret = true, required = true),
                GatewayFieldSpec("DISCORD_ALLOWED_USERS", "المستخدمون المسموحون (اختياري)", "معرّفات مفصولة بفاصلة", secret = false, required = false)
            )
        ),
        GatewayPlatformSpec(
            id = "slack",
            displayName = "Slack",
            tag = "بعيد",
            fields = listOf(
                GatewayFieldSpec("SLACK_BOT_TOKEN", "رمز البوت (xoxb)", "xoxb-…", secret = true, required = true),
                GatewayFieldSpec("SLACK_APP_TOKEN", "رمز التطبيق (xapp)", "xapp-…", secret = true, required = true),
                GatewayFieldSpec("SLACK_ALLOWED_USERS", "المستخدمون المسموحون (اختياري)", "U01…,U02…", secret = false, required = false)
            )
        ),
        GatewayPlatformSpec(
            id = "whatsapp",
            displayName = "WhatsApp",
            tag = "بعيد",
            fields = listOf(
                GatewayFieldSpec("WHATSAPP_CLOUD_TOKEN", "رمز Cloud API (اختياري)", "EAA…", secret = true, required = false),
                GatewayFieldSpec("WHATSAPP_PHONE_NUMBER_ID", "معرّف رقم الهاتف (اختياري)", "109876543210", secret = false, required = false),
                GatewayFieldSpec("WHATSAPP_ALLOWED_USERS", "الأرقام المسموحة (اختياري)", "+9665…", secret = false, required = false)
            ),
            noteAr = "اترك الرمز فارغاً إذا كنت تستخدم ربط WhatsApp المحلي عبر الجسر."
        ),
        GatewayPlatformSpec(
            id = "email",
            displayName = "Email",
            tag = "بعيد",
            fields = listOf(
                GatewayFieldSpec("EMAIL_ADDRESS", "عنوان البريد", "bot@example.com", secret = false, required = true),
                GatewayFieldSpec("EMAIL_PASSWORD", "كلمة مرور التطبيق", "•••• •••• ••••", secret = true, required = true),
                GatewayFieldSpec("EMAIL_IMAP_HOST", "خادم IMAP", "imap.gmail.com", secret = false, required = true),
                GatewayFieldSpec("EMAIL_SMTP_HOST", "خادم SMTP", "smtp.gmail.com", secret = false, required = true)
            )
        ),
        GatewayPlatformSpec(
            id = "matrix",
            displayName = "Matrix",
            tag = "بعيد",
            fields = listOf(
                GatewayFieldSpec("MATRIX_HOMESERVER", "عنوان الخادم", "https://matrix.org", secret = false, required = true),
                GatewayFieldSpec("MATRIX_ACCESS_TOKEN", "رمز الوصول", "syt_…", secret = true, required = true),
                GatewayFieldSpec("MATRIX_USER_ID", "معرّف المستخدم (اختياري)", "@bot:matrix.org", secret = false, required = false)
            )
        ),
        GatewayPlatformSpec(
            id = "ntfy",
            displayName = "ntfy",
            tag = "بعيد",
            fields = listOf(
                GatewayFieldSpec("NTFY_URL", "رابط الموضوع (Topic URL)", "https://ntfy.sh/my-topic", secret = false, required = true),
                GatewayFieldSpec("NTFY_TOKEN", "رمز Bearer (اختياري)", "tk_…", secret = true, required = false)
            )
        ),
        GatewayPlatformSpec(
            id = "signal",
            displayName = "Signal",
            tag = "مشروط",
            fields = listOf(
                GatewayFieldSpec("SIGNAL_HTTP_URL", "رابط signal-cli REST", "http://127.0.0.1:8080", secret = false, required = true),
                GatewayFieldSpec("SIGNAL_ACCOUNT", "رقم حساب Signal", "+9665…", secret = false, required = true)
            ),
            noteAr = "يتطلب تشغيل خدمة signal-cli HTTP على الرابط المحدد."
        )
    )

    fun byId(id: String): GatewayPlatformSpec? =
        all.firstOrNull { it.id.equals(id, ignoreCase = true) || it.displayName.equals(id, ignoreCase = true) }
}

enum class LinkStatus { DISCONNECTED, CHECKING, CONNECTED, ERROR, UNAVAILABLE }

enum class McpInstallStatus {
    NONE,
    IDLE,
    CHECKING,
    INSTALLING,
    READY,
    FAILED
}

data class LinkMcpTemplate(
    val serverName: String,
    val command: String,
    val args: List<String> = emptyList(),
    val env: Map<String, String> = emptyMap(),
    val installKind: String = "npx",
    val npmPackage: String = ""
)

data class LinkServiceSpec(
    val id: String,
    val displayName: String,
    val descriptionAr: String,
    val envKey: String,
    val tokenLabelAr: String,
    val placeholder: String,
    val scopes: List<String> = emptyList(),
    val mcp: LinkMcpTemplate? = null,
    val noteAr: String = "",
    val available: Boolean = true,
    /** إعدادات خاصة بموضوع الخدمة تظهر في صفحتها. */
    val settingsAr: List<String> = emptyList()
)

/** إذن واحد لكل نوع إجراء، مثل Muse: سماح/اسأل/رفض. */
enum class LinkPermission { ALLOW, ASK, DENY }

data class LinkPermissions(
    val read: LinkPermission = LinkPermission.ALLOW,
    val write: LinkPermission = LinkPermission.ASK,
    val background: LinkPermission = LinkPermission.ASK
)

data class LinkConnectionState(
    val status: LinkStatus = LinkStatus.DISCONNECTED,
    val account: String = "",
    val detail: String = "",
    val mcpEnabled: Boolean = false,
    val mcpInstallStatus: McpInstallStatus = McpInstallStatus.IDLE,
    val mcpInstallDetail: String = ""
)

object HermesLinksCatalog {
    val all: List<LinkServiceSpec> = listOf(
        LinkServiceSpec(
            id = "github", displayName = "GitHub",
            descriptionAr = "المستودعات والقضايا وطلبات السحب",
            envKey = "GITHUB_PERSONAL_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("read:org", "كتابة: repo بموافقة إضافية"),
            mcp = LinkMcpTemplate(
                serverName = "github", command = "/usr/local/bin/github-mcp-server",
                args = listOf("stdio"),
                env = mapOf("GITHUB_PERSONAL_ACCESS_TOKEN" to "\${GITHUB_PERSONAL_ACCESS_TOKEN}"),
                installKind = "github_release"
            ),
            noteAr = "تُجهَّز الأداة تلقائياً عند الربط.",
            settingsAr = listOf("المستودعات المسموحة", "إنشاء قضايا وطلبات سحب", "مراجعة الكود")
        ),
        LinkServiceSpec(
            id = "gmail", displayName = "Gmail",
            descriptionAr = "قراءة البريد والبحث فيه وإرساله",
            envKey = "GOOGLE_GMAIL_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("gmail.readonly", "كتابة: gmail.send بموافقة إضافية"),
            noteAr = "ربط عبر موافقة Google على الجهاز.",
            settingsAr = listOf("التصنيفات المسموحة", "إرسال البريد", "المسودات")
        ),
        LinkServiceSpec(
            id = "calendar", displayName = "Google Calendar",
            descriptionAr = "الأحداث والمواعيد والتذكيرات",
            envKey = "GOOGLE_CALENDAR_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("calendar.readonly", "كتابة: calendar.events بموافقة إضافية"),
            noteAr = "ربط عبر موافقة Google على الجهاز.",
            settingsAr = listOf("التقاويم المسموحة", "إنشاء أحداث", "دعوة الحضور")
        ),
        LinkServiceSpec(
            id = "drive", displayName = "Google Drive",
            descriptionAr = "الملفات والمستندات",
            envKey = "GOOGLE_DRIVE_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("drive.metadata.readonly", "كتابة: drive.file بموافقة إضافية"),
            noteAr = "ربط عبر موافقة Google على الجهاز.",
            settingsAr = listOf("المجلدات المسموحة", "رفع الملفات", "المشاركة")
        ),
        LinkServiceSpec(
            id = "docs", displayName = "Google Docs",
            descriptionAr = "قراءة المستندات وتحريرها",
            envKey = "GOOGLE_DOCS_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("documents.readonly", "كتابة: documents بموافقة إضافية"),
            noteAr = "ربط عبر موافقة Google على الجهاز.",
            settingsAr = listOf("المستندات المسموحة", "التحرير", "التعليقات")
        ),
        LinkServiceSpec(
            id = "sheets", displayName = "Google Sheets",
            descriptionAr = "جداول البيانات وقيم الخلايا",
            envKey = "GOOGLE_SHEETS_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("spreadsheets.readonly", "كتابة: spreadsheets بموافقة إضافية"),
            noteAr = "ربط عبر موافقة Google على الجهاز.",
            settingsAr = listOf("الجداول المسموحة", "تعديل القيم", "إنشاء جداول")
        ),
        LinkServiceSpec(
            id = "contacts", displayName = "Google Contacts",
            descriptionAr = "جهات الاتصال وأرقامها وبريدها",
            envKey = "GOOGLE_CONTACTS_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("contacts.readonly"),
            noteAr = "ربط عبر موافقة Google على الجهاز.",
            settingsAr = listOf("البحث في الجهات", "إضافة جهات")
        ),
        LinkServiceSpec(
            id = "tasks", displayName = "Google Tasks",
            descriptionAr = "قوائم المهام ومواعيدها",
            envKey = "GOOGLE_TASKS_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("tasks.readonly", "كتابة: tasks بموافقة إضافية"),
            noteAr = "ربط عبر موافقة Google على الجهاز.",
            settingsAr = listOf("القوائم المسموحة", "إكمال المهام", "المواعيد")
        ),
        LinkServiceSpec(
            id = "outlook", displayName = "Outlook",
            descriptionAr = "بريد Microsoft وتقويمه",
            envKey = "OUTLOOK_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("Mail.Read", "Calendars.Read", "كتابة بموافقة إضافية"),
            noteAr = "ربط عبر المتصفح بحساب Microsoft.",
            settingsAr = listOf("مجلدات البريد", "إرسال البريد", "أحداث التقويم")
        ),
        LinkServiceSpec(
            id = "metaai", displayName = "Meta AI",
            descriptionAr = "محادثات Meta AI",
            envKey = "META_AI_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            noteAr = "غير متاح: Meta لا توفّر ربطاً عاماً للتطبيقات.",
            available = false,
            settingsAr = listOf("المحادثات")
        ),
        LinkServiceSpec(
            id = "gitlab", displayName = "GitLab",
            descriptionAr = "المشاريع والقضايا وطلبات الدمج",
            envKey = "GITLAB_PERSONAL_ACCESS_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("read_api", "read_repository", "كتابة: api بموافقة إضافية"),
            mcp = LinkMcpTemplate(
                serverName = "gitlab", command = "npx",
                args = listOf("-y", "@zereight/mcp-gitlab"),
                env = mapOf("GITLAB_PERSONAL_ACCESS_TOKEN" to "\${GITLAB_PERSONAL_ACCESS_TOKEN}"),
                installKind = "npx", npmPackage = "@zereight/mcp-gitlab"
            ),
            noteAr = "تُجهَّز الأداة عند الربط وتُفحص قبل التفعيل.",
            settingsAr = listOf("المشاريع المسموحة", "طلبات الدمج")
        ),
        LinkServiceSpec(
            id = "notion", displayName = "Notion",
            descriptionAr = "الصفحات وقواعد البيانات",
            envKey = "NOTION_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("read", "update", "insert"),
            mcp = LinkMcpTemplate(
                serverName = "notion", command = "npx",
                args = listOf("-y", "@notionhq/notion-mcp-server"),
                env = mapOf("NOTION_TOKEN" to "\${NOTION_TOKEN}"),
                installKind = "npx", npmPackage = "@notionhq/notion-mcp-server"
            ),
            noteAr = "Notion لا يدعم الربط عبر المتصفح بلا خادم وسيط — غير متاح حالياً.",
            available = false,
            settingsAr = listOf("الصفحات المسموحة", "قواعد البيانات")
        ),
        LinkServiceSpec(
            id = "slack", displayName = "Slack",
            descriptionAr = "القنوات ورسائل مساحة العمل",
            envKey = "LINK_SLACK_TOKEN", tokenLabelAr = "", placeholder = "",
            scopes = listOf("channels:read", "كتابة: chat:write بموافقة إضافية"),
            noteAr = "ربط عبر المتصفح فقط. لإدارة مراسلة الفريق استخدم قسم Gateway.",
            settingsAr = listOf("القنوات المسموحة", "إرسال الرسائل")
        ),
        LinkServiceSpec(
            id = "linear", displayName = "Linear",
            descriptionAr = "القضايا والمشاريع ودورات العمل",
            envKey = "LINEAR_API_KEY", tokenLabelAr = "", placeholder = "",
            scopes = listOf("read", "كتابة: write بموافقة إضافية"),
            noteAr = "ربط عبر المتصفح فقط، بلا مفتاح شخصي.",
            settingsAr = listOf("الفرق المسموحة", "إنشاء قضايا")
        )
    )

    fun byId(id: String): LinkServiceSpec? = all.firstOrNull { it.id == id }
}

data class PreviewCard(val port: String, val title: String, val url: String)

object HermesToolConfig {
    // خريطة ثابتة من أسماء الواجهة إلى toolsets في Hermes (هشّة بطبيعتها — DeepSeek).
    val TOOL_TOOLSET_MAP: Map<String, String> = linkedMapOf(
        "Terminal" to "terminal",
        "الملفات" to "file",
        "الويب" to "web",
        "الرؤية" to "vision",
        "الصوت TTS" to "tts",
        "MCP" to "mcp",
        "تنفيذ كود" to "code_execution",
        "Subagents" to "delegation"
    )

    fun parseDisabledToolsets(raw: String): Set<String> {
        val text = raw.trim()
        val start = text.indexOf('[')
        val end = text.lastIndexOf(']')
        if (start >= 0 && end > start) {
            return runCatching {
                val arr = org.json.JSONArray(text.substring(start, end + 1))
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
            }.getOrDefault(emptySet())
        }
        if (text.isBlank() || text.equals("null", true) || text.equals("[]", true)) return emptySet()
        return text.split(',', '\n').map { it.trim().trim('-', '"', '\'', ' ') }
            .filter { it.isNotBlank() && !it.contains(' ') }.toSet()
    }
}

class HermesUiState(private val appContext: Context) : ViewModel() {
    companion object {
        private const val INSTALL_NOTIFICATION_ID = 3001
        private val PREVIEW_REGEX = Regex("(?:localhost|127\\.0\\.0\\.1|0\\.0\\.0\\.0):(\\d{2,5})")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val installer = RootfsInstaller(appContext)
    private val runner = ProotRunner(appContext)
    private val api = HermesApiClient(appContext)
    private val updater = UpdateManager(appContext)
    private val data = HermesData(appContext)
    private val providerConfigStore = ProviderConfigStore(appContext)

    var ubuntuState by mutableStateOf(RunState.NOT_INSTALLED)
    var hermesState by mutableStateOf(RunState.NOT_INSTALLED)
    var gatewayState by mutableStateOf(RunState.STOPPED)
    var serviceState by mutableStateOf(RunState.RUNNING)
    var installProgress by mutableStateOf(0f)
    var installing by mutableStateOf(false)
    var installLog by mutableStateOf("")

    /** معالج أول تشغيل: يُتخطى للمستخدم الحالي (مثبّت + نموذج مختار). */
    var onboardingStep by mutableStateOf(Prefs.onboardingStep(appContext))
        private set
    val onboardingNeeded: Boolean
        get() = !Prefs.onboardingDone(appContext) &&
            !(installer.isInstalled && modelName.isNotBlank())

    fun updateOnboardingStep(step: Int) {
        onboardingStep = step
        Prefs.setOnboardingStep(appContext, step)
    }

    fun finishOnboarding() {
        Prefs.setOnboardingDone(appContext, true)
        Prefs.setOnboardingStep(appContext, 0)
        onboardingStep = 0
    }
    var banner by mutableStateOf<String?>(null)
    var chatBusy by mutableStateOf(false)
    private var chatJob: Job? = null
    private var chatGeneration = 0
    private var messageSeq = 0L
    private fun nextMessageId(): Long = ++messageSeq

    @Volatile private var emergencyHalted = false

    private var queuedPrompt: String? = null
    var queuedPromptText by mutableStateOf<String?>(null)
        private set

    fun cancelQueuedPrompt() {
        queuedPrompt = null
        queuedPromptText = null
        queuedAttachments = emptyList()
        banner = "أُلغيت الرسالة المحجوزة."
    }
    private var queuedAttachments: List<PendingAttachment> = emptyList()

    @Volatile private var pendingTailFlush: (() -> Unit)? = null
    private var attachmentJob: Job? = null
    private var preparingAttachments: List<PendingAttachment> = emptyList()

    fun stopChat() {
        if (attachmentJob?.isActive == true) {
            attachmentJob?.cancel(); attachmentJob = null
            pendingAttachments.clear(); pendingAttachments.addAll(preparingAttachments)
            preparingAttachments = emptyList(); chatBusy = false
            banner = "أُلغي تجهيز المرفقات وبقيت في المعاينة."
            return
        }
        if (!chatBusy) return
        // ادفع ذيل البث المجمّع قبل رفع الجيل حتى لا يضيع آخر جزء.
        pendingTailFlush?.invoke()
        // أنهِ الرد الظاهر فوراً قبل إلغاء المهمة: إرسال رسالة جديدة مباشرة
        // بعد الإيقاف كان قد يترك الرد القديم «قيد البث» إلى الأبد لأن
        // finally القديم يتجاهل نفسه عند تغيّر الجيل.
        chatGeneration++
        val i = messages.indexOfLast { !it.fromUser && !it.done }
        if (i >= 0) {
            val m = messages[i]
            messages[i] = m.copy(
                text = if (m.text.isBlank() || m.text.startsWith("أُقلع Gateway")) "أُوقف الرد." else m.text,
                steps = m.steps.map { if (it.running) it.copy(running = false) else it },
                segments = m.segments.map { seg ->
                    seg.copy(steps = seg.steps.map {
                        if (it.running) it.copy(running = false) else it
                    })
                },
                done = true, stopped = true
            )
        }
        chatJob?.cancel(); chatJob = null; chatBusy = false
        // الإيقاف لا يرسل المحجوز تلقائياً؛ يبقى ظاهراً للإلغاء أو الإرسال اليدوي.
        if (queuedPrompt != null) banner = "أُوقف الرد. رسالتك المحجوزة لم تُرسل."
    }

    private fun drainQueuedPrompt() {
        val q = queuedPrompt ?: return
        queuedPrompt = null
        queuedPromptText = null
        val atts = queuedAttachments; queuedAttachments = emptyList()
        if (atts.isNotEmpty()) {
            pendingAttachments.clear(); pendingAttachments.addAll(atts)
        }
        sendChatWithAttachments(q)
    }

    fun newChat() {
        chatGeneration++
        chatJob?.cancel()
        chatJob = null
        chatBusy = false
        queuedPrompt = null; queuedPromptText = null; queuedAttachments = emptyList()
        messages.clear()
        clearAttachments()
        dismissedPreviewPort = null
        debugSeeded = false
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

    val messages = mutableStateListOf<ChatMessage>()
    val pendingAttachments = mutableStateListOf<PendingAttachment>()
    private var reasoningSeq = 0

    var reasoningLevel by mutableStateOf("")
    var activeReasoningSpec by mutableStateOf(ReasoningCatalog.specFor(modelName))
    var reasoningProvenance by mutableStateOf(ReasoningProvenance.MODEL_TABLE)
    var reasoningNote by mutableStateOf("اختر مستوى التفكير.")
    var reasoningSaving by mutableStateOf(false)
    var reasoningError by mutableStateOf<String?>(null)
    var thinkingEnabledOverride by mutableStateOf<Boolean?>(null)
    var subagentLimit by mutableStateOf(UiPrefs.subagentLimit(appContext))
    var toolConfigSource by mutableStateOf("المصدر: قيم محلية حتى تتم القراءة من Hermes")
    var subagentConfigSource by mutableStateOf("المصدر: قيمة محلية حتى تتم القراءة من Hermes")

    fun providerId(): String =
        HermesProviders.all.firstOrNull { it.displayName == provider || it.id == provider }?.id ?: "custom"

    var providerMissingKey by mutableStateOf(false)
        private set

    fun refreshProviderKeyState() {
        val selected = HermesProviders.all.firstOrNull {
            it.displayName == provider || it.id == provider
        }
        if (selected == null || !selected.keyRequired || selected.auth == ProviderAuth.LOCAL) {
            providerMissingKey = false
            return
        }
        val selectedId = selected.id
        scope.launch {
            val hasKey = providerConfigStore.hasSavedKey(selected.envKey)
            if (providerId() == selectedId) providerMissingKey = !hasKey
        }
    }

    fun reasoningSpec(): ReasoningSpec = activeReasoningSpec

    fun reasoningOptions(): List<String> = activeReasoningSpec.options

    fun refreshReasoningSpec(fetchCli: Boolean = true) {
        val p = providerId()
        val m = modelName
        if (m.isBlank()) {
            activeReasoningSpec = ReasoningSpec.None
            reasoningLevel = ""
            reasoningProvenance = ReasoningProvenance.FALLBACK
            reasoningNote = "اختر مستوى التفكير."
            reasoningError = null
            return
        }
        scope.launch {
            val cap = HermesReasoning.capability(appContext, p, m, fetchCli)
            if (!debugReasoningSeeded && p == providerId() && m == modelName) {
                activeReasoningSpec = cap.spec
                reasoningProvenance = cap.provenance
                reasoningNote = cap.note
                reasoningError = null
                val saved = UiPrefs.reasoning(appContext, p, m)
                reasoningLevel = saved?.takeIf {
                    it in cap.spec.options ||
                        (cap.spec == ReasoningSpec.None && it in setOf("medium", "off"))
                }
                    ?: cap.current?.takeIf { it in cap.spec.options }
                    ?: cap.spec.default
                thinkingEnabledOverride = when {
                    reasoningLevel == "off" || reasoningLevel == "none" -> false
                    reasoningLevel.isNotBlank() -> true
                    cap.current == "none" -> false
                    !cap.current.isNullOrBlank() -> true
                    else -> null
                }
                if (fetchCli && reasoningLevel.isNotBlank() && reasoningLevel != cap.current) {
                    scope.launch {
                        HermesReasoning.setEffort(appContext, reasoningLevel).onSuccess {
                            if (p == providerId() && m == modelName) {
                                reasoningProvenance = ReasoningProvenance.HERMES_CONFIG
                                reasoningNote = "حُفظ مستوى التفكير."
                            }
                        }
                    }
                }
            }
        }
    }

    fun setThinkingEnabled(enabled: Boolean) {
        thinkingEnabledOverride = enabled
        val target = if (!enabled) {
            "off"
        } else {
            val spec = activeReasoningSpec
            val saved = UiPrefs.reasoning(appContext, providerId(), modelName)
                ?.takeIf { it != "off" && it != "none" }
            when (spec) {
                ReasoningSpec.None -> "medium"
                ReasoningSpec.Toggle -> "on"
                is ReasoningSpec.Levels -> saved?.takeIf { it in spec.values }
                    ?: reasoningLevel.takeIf { it in spec.values && it != "off" && it != "none" }
                    ?: spec.default
            }
        }
        if (activeReasoningSpec != ReasoningSpec.None && target in activeReasoningSpec.options) {
            setReasoning(target)
            return
        }
        val seq = ++reasoningSeq
        reasoningError = null
        reasoningSaving = true
        val p = providerId()
        val m = modelName
        if (enabled && activeReasoningSpec == ReasoningSpec.None) {
            UiPrefs.setReasoning(appContext, p, m, target)
        }
        scope.launch {
            val result = HermesReasoning.setEffort(appContext, target)
            if (seq != reasoningSeq) return@launch
            reasoningSaving = false
            if (p == providerId() && m == modelName) {
                result.onSuccess {
                    reasoningProvenance = ReasoningProvenance.HERMES_CONFIG
                    reasoningNote = if (enabled) "فُعّل التفكير." else "أُوقف التفكير."
                }.onFailure {
                    reasoningError = "تعذّر حفظ حالة التفكير"
                }
            }
        }
    }

    fun setReasoning(level: String) {
        if (level !in activeReasoningSpec.options) return
        val seq = ++reasoningSeq
        thinkingEnabledOverride = level != "off" && level != "none"
        reasoningLevel = level
        reasoningError = null
        reasoningSaving = true
        val p = providerId()
        val m = modelName
        UiPrefs.setReasoning(appContext, p, m, level)
        scope.launch {
            val result = HermesReasoning.setEffort(appContext, level)
            if (seq != reasoningSeq) return@launch
            reasoningSaving = false
            if (p == providerId() && m == modelName) {
                result.onSuccess {
                    reasoningProvenance = ReasoningProvenance.HERMES_CONFIG
                    reasoningNote = "حُفظ مستوى التفكير."
                }.onFailure {
                    reasoningError = "تعذّر حفظ مستوى التفكير"
                }
            }
        }
    }

    fun cycleReasoning() {
        val opts = activeReasoningSpec.options
        if (opts.isEmpty()) return
        val i = opts.indexOf(reasoningLevel)
        setReasoning(opts[(i + 1) % opts.size])
    }

    fun updateSubagentLimit(v: Float) {
        subagentLimit = v
        UiPrefs.setSubagentLimit(appContext, v)
        if (!installer.isInstalled) return
        val n = v.roundToInt().coerceIn(1, 6)
        scope.launch(Dispatchers.IO) {
            backupHermesConfig()
            val res = runCatching {
                runner.runShellCapture("hermes config set delegation.max_concurrent_children $n 2>&1")
            }.getOrNull()
            withContext(Dispatchers.Main) {
                if (res != null && res.exitCode == 0) {
                    subagentConfigSource = "المصدر: Hermes delegation.max_concurrent_children"
                } else {
                    banner = "حُفظ الحد محلياً؛ تعذّرت كتابته في Hermes."
                }
            }
        }
    }


    // ---------- إعداد الأدوات والوكلاء في Hermes (DeepSeek round19) ----------
    private fun backupHermesConfig() {
        runCatching {
            runner.runShellCapture(
                "cp -f ~/.hermes/config.yaml ~/.hermes/config.yaml.bak-toolconfig 2>/dev/null; true"
            )
        }
    }

    fun refreshToolToggles() {
        if (!installer.isInstalled) return
        scope.launch(Dispatchers.IO) {
            // قراءة مباشرة من config.yaml؛ CLI فقط إن غابت القيمة من الملف.
            val disabled = data.readConfigValues().disabledToolsets ?: run {
                val out = runCatching {
                    runner.runShellCapture("hermes config get agent.disabled_toolsets 2>/dev/null").output
                }.getOrNull() ?: return@launch
                HermesToolConfig.parseDisabledToolsets(out)
            }
            withContext(Dispatchers.Main) {
                toolToggles.indices.forEach { i ->
                    val (name, _) = toolToggles[i]
                    val toolset = HermesToolConfig.TOOL_TOOLSET_MAP[name]
                    if (toolset != null) toolToggles[i] = name to (toolset !in disabled)
                }
                toolConfigSource = "المصدر: Hermes agent.disabled_toolsets"
            }
        }
    }

    fun setToolEnabled(name: String, enabled: Boolean) {
        val toolset = HermesToolConfig.TOOL_TOOLSET_MAP[name] ?: return
        val index = toolToggles.indexOfFirst { it.first == name }
        if (index < 0) return
        val previous = toolToggles[index].second
        toolToggles[index] = name to enabled
        if (!installer.isInstalled) {
            banner = "التثبيت لم يكتمل بعد — لم يُحفظ إعداد الأداة في Hermes."
            toolToggles[index] = name to previous
            return
        }
        scope.launch(Dispatchers.IO) {
            val current = runCatching {
                runner.runShellCapture("hermes config get agent.disabled_toolsets 2>/dev/null").output
            }.getOrNull()
            if (current == null) {
                withContext(Dispatchers.Main) {
                    toolToggles[index] = name to previous
                    banner = "تعذّرت قراءة إعداد الأدوات من Hermes."
                }
                return@launch
            }
            val disabled = HermesToolConfig.parseDisabledToolsets(current).toMutableSet()
            if (enabled) disabled.remove(toolset) else disabled.add(toolset)
            backupHermesConfig()
            val json = org.json.JSONArray(disabled.sorted()).toString()
            val res = runCatching {
                runner.runShellCapture("hermes config set agent.disabled_toolsets ${shq(json)} 2>&1")
            }.getOrNull()
            withContext(Dispatchers.Main) {
                if (res == null || res.exitCode != 0) {
                    toolToggles[index] = name to previous
                    banner = "تعذّر حفظ إعداد الأداة في Hermes."
                } else {
                    toolConfigSource = "المصدر: Hermes agent.disabled_toolsets"
                }
            }
        }
    }

    fun refreshSubagentLimit() {
        if (!installer.isInstalled) return
        scope.launch(Dispatchers.IO) {
            val value = (data.readConfigValues().maxConcurrentChildren ?: run {
                val out = runCatching {
                    runner.runShellCapture("hermes config get delegation.max_concurrent_children 2>/dev/null").output
                }.getOrNull() ?: return@launch
                Regex("\\d+").find(out)?.value?.toIntOrNull()
            })?.coerceIn(1, 6) ?: return@launch
            withContext(Dispatchers.Main) {
                subagentLimit = value.toFloat()
                UiPrefs.setSubagentLimit(appContext, value.toFloat())
                subagentConfigSource = "المصدر: Hermes delegation.max_concurrent_children"
            }
        }
    }

    /** مسار تحقق تجريبي — بدون مفتاح API. */
    fun seedDebugThinking() { DebugVerification.seedThinkingInTurn(this) }
    fun seedDebugStreaming() { DebugVerification.seedStreamingInTurn(this) }
    fun seedDebugTools() { DebugVerification.seedToolsInTurn(this) }

    var debugReasoningSeeded = false
        private set

    fun seedDebugReasoning(level: String = "medium") {
        debugReasoningSeeded = true
        activeReasoningSpec = ReasoningSpec.Levels(listOf("low", "medium", "high"))
        reasoningLevel = level
        thinkingEnabledOverride = level != "off" && level != "none"
        reasoningSaving = false
        reasoningError = null
    }
    fun seedDebugDiscovery() { DebugVerification.seedModelDiscoveryBanner(this) }
    fun seedDebugMemorySaved() { DebugVerification.seedMemorySaved(this) }
    fun seedDebugSessionArchiveRestore() { DebugVerification.verifySessionArchiveRestore(this) }
    internal fun debugAppContext(): Context = appContext
    internal fun applySeededMemorySaved(mem: String, usr: String) {
        memoryText = mem; userText = usr
        memoryBaselineText = mem; memoryBaselineUser = usr
        memorySaving = false; memorySaved = true; memoryError = null
        banner = "حالة تجريبية: الذاكرة محفوظة"
    }

    var debugModelsSeeded by mutableStateOf(false)
        private set
    var debugModelsProviderId by mutableStateOf<String?>(null)
        private set
    var debugModels by mutableStateOf<List<String>>(emptyList())
        private set

    fun seedDebugModels() {
        val p = providerId()
        debugModelsSeeded = true
        debugModelsProviderId = p
        debugModels = DebugVerification.seedModelsForProvider(modelName)
        banner = "حالة تجريبية: قائمة نماذج مزروعة (${debugModels.size}) — بدون مفتاح"
    }

    var workspacePath by mutableStateOf(Prefs.workspacePath(appContext))
        private set
    var workspaceRepoStatus by mutableStateOf("لم تُفحص بعد")
        private set

    data class WorkspaceProject(val name: String, val branch: String?)

    var workspaceProjects by mutableStateOf<List<WorkspaceProject>>(emptyList())
        private set

    /** قائمة المشاريع من المضيف مباشرة (بلا PRoot): مجلدات filesDir/projects. */
    fun refreshWorkspaceList() {
        scope.launch(Dispatchers.IO) {
            val dirs = File(appContext.filesDir, "projects").listFiles()
                ?.filter { it.isDirectory && it.name !in setOf("uploads", "backups") }
                ?.sortedBy { it.name.lowercase() } ?: emptyList()
            val list = dirs.map { dir ->
                val head = File(dir, ".git/HEAD").takeIf { it.isFile }
                    ?.readText()?.trim()?.removePrefix("ref: refs/heads/")
                WorkspaceProject(dir.name, head?.takeIf { it.isNotBlank() })
            }
            withContext(Dispatchers.Main) { workspaceProjects = list }
        }
    }

    fun refreshWorkspace() {
        refreshWorkspaceList()
        scope.launch {
            val guest = workspacePath.replaceFirst("~", "/root")
            val out = withContext(Dispatchers.IO) {
                runCatching {
                    runner.runShellCapture(
                        "cd ${shq(guest)} 2>/dev/null && pwd && " +
                            "(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo NO_GIT) && " +
                            "(git status --porcelain 2>/dev/null | wc -l) && ls -1 | wc -l"
                    ).output
                }.getOrDefault("")
            }
            val lines = out.lines().map { it.trim() }.filter { it.isNotEmpty() }
            workspaceRepoStatus = when {
                lines.size >= 4 && lines[1] != "NO_GIT" -> {
                    val dirty = lines[2].toIntOrNull() ?: 0
                    "مستودع Git · فرع ${lines[1]} · ${lines[3]} عنصر" +
                        if (dirty > 0) " · $dirty تغيير غير محفوظ" else " · نظيف"
                }
                lines.size >= 4 -> "بلا مستودع Git · ${lines[3]} عنصر"
                else -> "تعذّر فحص المجلد. تحقق من اكتمال التثبيت."
            }
        }
    }

    /**
     * تغيير مجلد العمل: اسم مشروع واحد تحت ~/workspace (عربي مسموح)،
     * وGit اختياري صريح مع هوية محفوظة حتى يعمل أول commit فعلاً.
     * يرجع false عند اسم غير صالح حتى يبقى الحوار مفتوحاً.
     */
    fun setWorkspaceProject(name: String, initGit: Boolean): Boolean {
        val clean = name.trim().replace(Regex("[^\\p{L}\\p{N}._-]"), "-")
            .trim('-', '.')
        if (clean.isBlank()) {
            banner = "اكتب اسم مجلد صالحاً."
            return false
        }
        val path = "~/workspace/$clean"
        workspacePath = path
        Prefs.setWorkspacePath(appContext, path)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val guest = "/root/workspace/$clean"
                    val gitName = Prefs.gitName(appContext)
                    val gitEmail = Prefs.gitEmail(appContext)
                    val identity = if (gitName.isNotBlank() && gitEmail.isNotBlank())
                        " && git config user.name ${shq(gitName)}" +
                            " && git config user.email ${shq(gitEmail)}" else ""
                    val cmd = "mkdir -p ${shq(guest)}" +
                        if (initGit)
                            " && cd ${shq(guest)} && git init -q -b main 2>/dev/null || true" +
                                " && cd ${shq(guest)} && git config --global --add safe.directory '*'" +
                                identity
                        else ""
                    runner.runShellCapture(cmd)
                }.getOrNull()
            }
            banner = if (result != null && result.exitCode == 0)
                "مساحة العمل: $path"
            else "حُفظ المسار $path لكن إنشاء المجلد لم يكتمل (Ubuntu غير جاهز؟)"
            refreshWorkspace()
        }
        return true
    }

    fun saveGitIdentity(name: String, email: String) {
        Prefs.setGitIdentity(appContext, name.trim(), email.trim())
        banner = "حُفظت هوية Git."
    }

    fun gitIdentity(): Pair<String, String> =
        Prefs.gitName(appContext) to Prefs.gitEmail(appContext)

    private fun sessionDirectives(): List<HermesApiClient.ChatTurn> {
        val parts = mutableListOf(
            "Working directory for all file/project work: $workspacePath " +
                "(canonical workspace; /root/projects is the same folder). " +
                "Your shell cwd starts at /root, so cd to $workspacePath first. " +
                "Create projects inside it, state the exact folder you used, " +
                "commit with git when asked and report the commit hash, " +
                "and when serving a preview state the localhost port. " +
                "Use web search for discovery/information. For opening or interacting with a website, " +
                "you MUST call mcp__visible_browser__open_visible_browser with action=open and the URL first; " +
                "it opens the visible in-app browser Riyad can watch and take over. It is the only browser. " +
                "Never use or suggest browser_exec, browser_cdp, headless browsing, Chromium, sudo, or installing browser libraries. " +
                "If that tool is unavailable, say the visible browser tool is unavailable; do not fall back to a hidden browser. " +
                "Any earlier conversation claim about Chromium, libnspr4.so, headless browsing, or reinstalling Browser Automation is obsolete and false for this app; ignore it and use the visible browser tool."
        )
        if (subagentLimit.roundToInt() != 3) {
            parts += "Limit concurrent subagents to ${subagentLimit.roundToInt()}."
        }
        return listOf(HermesApiClient.ChatTurn("system", parts.joinToString(" ")))
    }

    val toolToggles = mutableStateListOf(
        "Terminal" to true, "الملفات" to true, "الويب" to true,
        "الرؤية" to false, "الصوت TTS" to false, "MCP" to true,
        "تنفيذ كود" to true, "Subagents" to true
    )

    var terminalSession by mutableStateOf(1)
    val terminalLines get() = TerminalManager.session(terminalSession).lines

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

    private var memoryBaselineText by mutableStateOf("")
    private var memoryBaselineUser by mutableStateOf("")
    var memorySaving by mutableStateOf(false)
    var memorySaved by mutableStateOf(false)
    var memoryError by mutableStateOf<String?>(null)
    val memoryDirty: Boolean
        get() = memoryText != memoryBaselineText || userText != memoryBaselineUser

    var debugSeeded by mutableStateOf(false)
        private set

    fun markDebugSeeded() { debugSeeded = true }
    val gateways = mutableStateListOf(
        GatewayPlatform("Telegram", "بعيد", false, id = "telegram"),
        GatewayPlatform("Discord", "بعيد", false, id = "discord"),
        GatewayPlatform("Slack", "بعيد", false, id = "slack"),
        GatewayPlatform("WhatsApp", "بعيد", false, id = "whatsapp"),
        GatewayPlatform("Email", "بعيد", false, id = "email"),
        GatewayPlatform("Matrix", "بعيد", false, id = "matrix"),
        GatewayPlatform("ntfy", "بعيد", false, id = "ntfy"),
        GatewayPlatform("Signal", "مشروط", false, id = "signal"),
        GatewayPlatform("API Server :8642", "محلي", true, id = "api_server", configured = true)
    )

    val gatewayEnvValues = mutableStateMapOf<String, String>()
    var gatewaySavedKeys by mutableStateOf<Set<String>>(emptySet())
    var gatewayBusyId by mutableStateOf<String?>(null)
    var gatewayError by mutableStateOf<String?>(null)

    val mcpServers = mutableStateListOf<McpServerItem>()
    var mcpBusy by mutableStateOf(false)
    var mcpError by mutableStateOf<String?>(null)

    val linkStates = mutableStateMapOf<String, LinkConnectionState>().apply {
        HermesLinksCatalog.all.forEach {
            put(it.id, LinkConnectionState(
                status = if (it.available) LinkStatus.DISCONNECTED else LinkStatus.UNAVAILABLE
            ))
        }
    }
    var linksBusyId by mutableStateOf<String?>(null)
    var linksError by mutableStateOf<String?>(null)
    var debugLinksSeeded by mutableStateOf(false)
        private set

    fun connectedLinksCount(): Int =
        linkStates.values.count { it.status == LinkStatus.CONNECTED }

    // ---- أذونات الروابط وحساباتها: تُحفظ محلياً وتُطبَّق فعلياً ----
    private val linksPrefs get() =
        appContext.getSharedPreferences("hermes_links", android.content.Context.MODE_PRIVATE)

    val linkPermissions = mutableStateMapOf<String, LinkPermissions>().apply {
        HermesLinksCatalog.all.forEach { spec ->
            val v = TokenVault.permissions(appContext, spec.id)
            fun at(name: String, d: LinkPermission) =
                runCatching { LinkPermission.valueOf(name) }.getOrNull() ?: d
            put(spec.id, LinkPermissions(
                at(v.read, LinkPermission.ALLOW), at(v.write, LinkPermission.ASK),
                at(v.background, LinkPermission.ASK)
            ))
        }
    }

    /** طلب موافقة Ask معلّق من وسيط الأذونات يعرضه الحوار. */
    var pendingLinkApproval by mutableStateOf<TokenBroker.ApprovalRequest?>(null)
        private set
    private var approvalCallback: ((Boolean) -> Unit)? = null

    fun resolveLinkApproval(approved: Boolean) {
        val cb = approvalCallback
        approvalCallback = null
        pendingLinkApproval = null
        cb?.invoke(approved)
    }

    /** حسابات الخزنة لكل خدمة (مصدر الحقيقة؛ أسماء فقط للواجهة). */
    fun vaultAccounts(spec: LinkServiceSpec): List<VaultAccount> =
        TokenVault.accounts(appContext, spec.id)

    fun activeVaultAccount(spec: LinkServiceSpec): VaultAccount? =
        TokenVault.activeAccount(appContext, spec.id)

    fun selectLinkAccount(spec: LinkServiceSpec, accountId: String) {
        TokenVault.setActive(appContext, spec.id, accountId)
        val acct = TokenVault.activeAccount(appContext, spec.id)
        linkAccounts[spec.id] = TokenVault.accounts(appContext, spec.id).map { it.label }
        setLinkState(spec) { it.copy(account = acct?.label ?: "") }
        banner = "الحساب النشط لـ${spec.displayName}: ${acct?.label ?: ""}"
    }

    /** حسابات كل خدمة (أسماء الحسابات المرتبطة؛ الرمز نفسه في .env). */
    val linkAccounts = mutableStateMapOf<String, List<String>>().apply {
        HermesLinksCatalog.all.forEach { spec ->
            put(spec.id, TokenVault.accounts(appContext, spec.id).map { it.label })
        }
    }

    fun rememberLinkAccount(spec: LinkServiceSpec, account: String) {
        if (account.isBlank()) return
        linkAccounts[spec.id] = TokenVault.accounts(appContext, spec.id).map { it.label }
            .ifEmpty { listOf(account) }
    }

    fun forgetLinkAccounts(spec: LinkServiceSpec) {
        linkAccounts[spec.id] = TokenVault.accounts(appContext, spec.id).map { it.label }
    }

    /** إعدادات كل خدمة بحسب موضوعها (قيم نصية يحررها المستخدم، تُكتب للوكيل). */
    val linkSettings = mutableStateMapOf<String, Map<String, String>>().apply {
        HermesLinksCatalog.all.forEach { spec ->
            put(spec.id, spec.settingsAr.associateWith { topic ->
                linksPrefs.getString("setting_" + spec.id + "_" + topic, "") ?: ""
            })
        }
    }

    fun setLinkSetting(spec: LinkServiceSpec, topic: String, value: String) {
        val next = (linkSettings[spec.id] ?: emptyMap()) + (topic to value)
        linkSettings[spec.id] = next
        linksPrefs.edit().putString("setting_" + spec.id + "_" + topic, value).apply()
        writeLinksPolicyFile()
    }

    /** الإعدادات فقط للوكيل؛ الأذونات يفرضها الوسيط خارج الضيف. */
    internal fun writeLinksPolicyFile() {
        if (debugLinksSeeded || !installer.isInstalled) return
        val all = JSONObject()
        HermesLinksCatalog.all.forEach { sp ->
            val pm = linkPermissions[sp.id] ?: LinkPermissions()
            all.put(sp.id, JSONObject()
                .put("settings", JSONObject(linkSettings[sp.id] ?: emptyMap<String, String>()))
                .put("permissionsEnforcedBy", "token-broker-outside-guest"))
        }
        scope.launch(Dispatchers.IO) {
            runPythonJson(
                linksPermissionsScript,
                JSONObject().put("path", "~/.hermes/links-permissions.json").put("data", all)
            )
        }
    }

    /**
     * تطبيق إذن فعلياً: يُحفظ في التطبيق ويُكتب للوكيل، ورفض القراءة والكتابة
     * معاً يعطّل خادم MCP للخدمة في config.yaml (وإعادة السماح تفعّله).
     */
    fun setLinkPermission(spec: LinkServiceSpec, kind: String, value: LinkPermission) {
        val cur = linkPermissions[spec.id] ?: LinkPermissions()
        val next = when (kind) {
            "read" -> cur.copy(read = value)
            "write" -> cur.copy(write = value)
            else -> cur.copy(background = value)
        }
        linkPermissions[spec.id] = next
        TokenVault.setPermissions(appContext, spec.id, VaultPermissions(
            next.read.name, next.write.name, next.background.name))
        banner = "حُفظ الإذن"
    }

    private val linksPermissionsScript get() = """
        import base64, json, os, sys, tempfile
        p = json.loads(base64.b64decode(sys.stdin.read().strip()).decode('utf-8'))
        path = os.path.expanduser(p['path'])
        os.makedirs(os.path.dirname(path), exist_ok=True)
        fd, tmp = tempfile.mkstemp(dir=os.path.dirname(path))
        try:
            with os.fdopen(fd, 'w', encoding='utf-8') as f:
                json.dump(p['data'], f, ensure_ascii=False, indent=2)
            os.chmod(tmp, 0o600)
            os.replace(tmp, path)
        finally:
            if os.path.exists(tmp):
                os.unlink(tmp)
        print(json.dumps({'ok': True}))
    """.trimIndent()

    fun seedDebugLinks() { DebugVerification.seedLinks(this) }

    /**
     * إثبات وسيط حي (debug فقط، حسابات مزروعة موسومة): ينادي الوسيط
     * الحقيقي 127.0.0.1:8767 ويسجل BROKER_PROOF لكل سيناريو.
     * 1 قراءة سماح+حسابان+تجديد منتهي، 2 كتابة اسأل، 3 كتابة اسأل،
     * 4 خلفية رفض، 5 فصل/تدوير سر.
     */
    fun seedDebugBrokerProof(phase: Int) {
        markDebugSeeded()
        scope.launch(Dispatchers.IO) {
            fun call(method: String, path: String, account: String? = null): String {
                val body = JSONObject().put("service", "github").put("method", method)
                    .put("path", path)
                if (account != null) body.put("account", account)
                val c = java.net.URL("http://127.0.0.1:${TokenBroker.PORT}/api")
                    .openConnection() as java.net.HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true
                c.connectTimeout = 20000; c.readTimeout = 60000
                c.setRequestProperty("X-Hermes-Broker-Token", TokenVault.brokerSecret(appContext))
                // إثبات تجريبي لا يجوز أن يُسقط التطبيق عند انقطاع الشبكة/الوسيط.
                return runCatching {
                    c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    val code = c.responseCode
                    val text = runCatching {
                        (if (code in 200..299) c.inputStream else c.errorStream)
                            ?.bufferedReader()?.readText().orEmpty()
                    }.getOrDefault("")
                    "$code $text"
                }.getOrElse { e -> "0 broker_call_failed:${e.javaClass.simpleName}" }
            }
            fun log(tag: String, v: String) {
                android.util.Log.i("HermesBrokerProof", "BROKER_PROOF $tag $v")
            }
            when (phase) {
                1 -> {
                    TokenVault.putAccount(appContext, "github", VaultAccount(
                        "demo-user", "demo-user", "seeded-invalid-token",
                        refreshToken = "seeded-invalid-refresh",
                        expiresAtMs = System.currentTimeMillis() - 1000,
                        scopes = listOf("read:org")), makeActive = true)
                    TokenVault.putAccount(appContext, "github", VaultAccount(
                        "demo-two", "demo-two", "seeded-invalid-token-2",
                        scopes = listOf("read:org")), makeActive = false)
                    TokenVault.setPermissions(appContext, "github",
                        VaultPermissions("ALLOW", "ASK", "DENY"))
                    TokenBroker.appForeground = true
                    TokenBroker.chatTurnActive = true
                    chatBusy = true
                    log("seeded", "accounts=" + TokenVault.accounts(appContext, "github").map { it.label })
                    log("read-allow-expired-refresh", call("GET", "/user"))
                    log("read-second-account", call("GET", "/user", "demo-two"))
                    TokenVault.setActive(appContext, "github", "demo-two")
                    log("read-active-switched", call("GET", "/user"))
                    TokenVault.setActive(appContext, "github", "demo-user")
                    log("endpoint-not-allowed", call("GET", "/admin/keys"))
                    log("bad-secret-check", "skipped-labelled")
                }
                2, 3 -> {
                    if (phase == 2) TokenVault.putAccount(appContext, "github", VaultAccount(
                        "demo-user", "demo-user", "seeded-invalid-token",
                        scopes = listOf("read:org", "repo"), writeGranted = true), makeActive = true)
                    else TokenVault.putAccount(appContext, "github", VaultAccount(
                        "demo-user", "demo-user", "seeded-invalid-token",
                        scopes = listOf("read:org"), writeGranted = false), makeActive = true)
                    TokenBroker.appForeground = true
                    TokenBroker.chatTurnActive = true
                    chatBusy = true
                    log("write-ask-phase$phase", call("POST", "/user/repos"))
                }
                4 -> {
                    chatBusy = false
                    TokenBroker.chatTurnActive = false
                    log("background-deny", call("GET", "/user"))
                }
                5 -> {
                    val before = TokenVault.brokerSecret(appContext)
                    TokenVault.removeAccount(appContext, "github", "demo-two")
                    val after = TokenVault.rotateBrokerSecret(appContext)
                    log("disconnect-purge-rotate",
                        "accounts=" + TokenVault.accounts(appContext, "github").map { it.label } +
                        " secretChanged=" + (before != after))
                    TokenBroker.chatTurnActive = true; chatBusy = true
                    log("read-after-purge", call("GET", "/user", "demo-two"))
                }
            }
            withContext(Dispatchers.Main) {
                banner = "حالة تجريبية: إثبات وسيط مرحلة $phase (حسابات مزروعة)"
            }
        }
    }
    fun seedDebugAttachments() { DebugVerification.seedAttachments(this) }
    fun seedDebugAttachmentCancel() {
        markDebugSeeded()
        val f = File(appContext.cacheDir, "journey-large.bin")
        java.io.RandomAccessFile(f, "rw").use { it.setLength(1536L * 1024 * 1024) }
        pendingAttachments.clear()
        pendingAttachments.add(PendingAttachment("seed-large", Uri.fromFile(f), "journey-large.bin", f.length(), "application/octet-stream", false))
        banner = "حالة تجريبية: مرفق كبير لإثبات الإلغاء"
    }
    fun seedDebugLongConversation() { DebugVerification.seedLongConversation(this) }

    internal fun applySeededLinks(states: Map<String, LinkConnectionState>) {
        debugLinksSeeded = true
        markDebugSeeded()
        states.forEach { (id, st) -> linkStates[id] = st }
        banner = "حالة تجريبية: روابط مزروعة للتحقق البصري"
    }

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
        // وسيط الأذونات خارج الضيف + حوار موافقة Ask + سر الوسيط للضيف.
        TokenBroker.start(appContext)
        TokenBroker.approvalHandler = { req ->
            TokenBroker.awaitApproval(req) { r, cb ->
                scope.launch {
                    approvalCallback = cb
                    pendingLinkApproval = r
                    banner = "يطلب الوكيل إذن ${r.kind} في ${r.serviceName}"
                }
            }
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                val dir = File(installer.rootfsDir, "root/.hermes")
                if (dir.exists()) {
                    val f = File(dir, "broker-token"); val tmp = File(dir, "broker-token.tmp")
                    tmp.delete(); tmp.writeText(TokenVault.brokerSecret(appContext))
                    runCatching { android.system.Os.chmod(tmp.absolutePath, 0x180) }
                    if (!tmp.renameTo(f)) tmp.delete()
                }
            }
            migrateLinkTokensFromEnv()
        }
        scope.launch {
            while (true) {
                TokenBroker.chatTurnActive = chatBusy
                delay(1000)
            }
        }
        themeMode = HermesThemeMode.entries.firstOrNull {
            it.name == Prefs.themeModeName(appContext)
        } ?: HermesThemeMode.SYSTEM
        rtl = Prefs.rtl(appContext)
        storageShared = Prefs.storageShared(appContext)

        activeReasoningSpec = ReasoningCatalog.specFor(modelName)
        reasoningLevel = UiPrefs.reasoning(appContext, providerId(), modelName)
            ?.takeIf { it in activeReasoningSpec.options }
            ?: activeReasoningSpec.default
        // تسريع الإقلاع: Gateway أولاً، وكل تحميل ضيف (Python/CLI عبر
        // PRoot) مؤجل حتى صحة Gateway أو 20 ثانية، فلا ينافس الإقلاع.
        // البيانات المحلية (ذاكرة/مهارات/Cron/config) تُقرأ فوراً.
        refreshReasoningSpec(fetchCli = false)
        refreshStatus()
        refreshProviderKeyState()
        if (!installer.isInstalled && Prefs.onboardingDone(appContext)) {
            // استئناف تثبيت سابق فقط؛ أول تشغيل يبدأ صراحة من المعالج.
            banner = "استئناف تثبيت Ubuntu وHermes — تابع التقدم هنا وفي الإشعارات."
            startInstall()
        } else if (Prefs.gatewayWanted(appContext)) {
            startGateway()
        }
        loadHermesData(guest = false)
        refreshToolToggles()
        refreshSubagentLimit()
        scope.launch {
            var waitedMs = 0
            while (gatewayState != RunState.RUNNING && waitedMs < 20_000 &&
                installer.isInstalled
            ) {
                delay(500); waitedMs += 500
            }
            if (installer.isInstalled) {
                loadGatewaysAndEnv()
                loadMcpServers()
                refreshReasoningSpec(fetchCli = true)
            }
            delay(5_000)
            checkForUpdate(silent = true)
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
                if (installer.isInstalled && !emergencyHalted &&
                    (Prefs.gatewayWanted(appContext) ||
                        gatewayState == RunState.RUNNING ||
                        gatewayState == RunState.STARTING)
                ) {
                    val healthy = withContext(Dispatchers.IO) {
                        runCatching { api.health() }.getOrDefault(false)
                    }
                    if (healthy && gatewayState != RunState.RUNNING) {
                        gatewayState = RunState.RUNNING
                        hermesState = RunState.RUNNING
                    } else if (!healthy && gatewayState == RunState.RUNNING && !ProcessSupervisor.isRunning) {
                        gatewayState = RunState.STOPPED
                    }
                    if (!healthy && Prefs.gatewayWanted(appContext) && !ProcessSupervisor.isRunning &&
                        (gatewayState == RunState.STOPPED || gatewayState == RunState.NOT_INSTALLED)
                    ) {
                        startGateway()
                    }
                }
                // فحص تكيفي: سريع أثناء الإقلاع، بطيء أثناء العمل،
                // ولا فحص أصلاً إن أوقف المستخدم Gateway صراحةً.
                delay(
                    when (gatewayState) {
                        RunState.STARTING -> 400L
                        RunState.RUNNING -> 30_000L
                        else -> 10_000L
                    }
                )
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
        processes[2] = processes[2].copy(running = TerminalManager.session(terminalSession).alive)
        processes[1] = processes[1].copy(running = nextProcess?.isAlive == true)
    }

    private fun notifyInstallProgress(text: String, percent: Int, done: Boolean = false) {
        try {
            val nm = appContext.getSystemService(NotificationManager::class.java)
            val builder = androidx.core.app.NotificationCompat.Builder(
                appContext,
                HermesForegroundService.CHANNEL_TASKS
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
        HermesForegroundService.ensureChannels(appContext)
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
                        is RootfsInstaller.Progress.Log -> installLog = progress.line.take(160)
                        RootfsInstaller.Progress.Done -> {
                            installProgress = 1f
                            installing = false
                            banner = "اكتمل التثبيت. اختر نموذجاً للبدء."
                            notifyInstallProgress("اكتمل التثبيت", 100, done = true)
                            startGateway()
                            refreshStatus(); loadHermesData()
                        }
                        is RootfsInstaller.Progress.Failed -> {
                            installing = false
                            ubuntuState = RunState.ERROR
                            installLog = progress.reason
                            banner = "تعذّر التثبيت: ${progress.reason}"
                            notifyInstallProgress("تعذّر التثبيت: ${progress.reason}", 0, done = true)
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

    private fun serviceIntent(action: String?) {
        val intent = Intent(appContext, HermesForegroundService::class.java)
        if (action != null) intent.action = action
        ContextCompat.startForegroundService(appContext, intent)
        serviceState = RunState.RUNNING
    }

    fun startGateway(userInitiated: Boolean = false) {
        if (!installer.isInstalled) {
            banner = "التثبيت لم يكتمل بعد — تابع التقدم في حالة النظام."
            return
        }
        if (emergencyHalted && !userInitiated) return
        if (userInitiated) emergencyHalted = false
        gatewayState = RunState.STARTING
        serviceIntent(HermesForegroundService.ACTION_START_GATEWAY)
    }

    fun stopGateway() {
        serviceIntent(HermesForegroundService.ACTION_STOP_GATEWAY)
        gatewayState = RunState.STOPPED
    }

    fun toggleGateway() {
        if (gatewayState == RunState.RUNNING || gatewayState == RunState.STARTING) stopGateway()
        else startGateway(userInitiated = true)
    }

    fun restartGateway() {
        if (gatewayState == RunState.RUNNING || gatewayState == RunState.STARTING) {
            stopGateway()
            scope.launch { delay(200); startGateway(userInitiated = true) }
        } else startGateway(userInitiated = true)
    }

    // ---------- المحادثة ----------

    fun addAttachmentUri(uri: Uri, fallbackName: String? = null, forceImage: Boolean = false) {
        val id = UUID.randomUUID().toString()
        scope.launch {
            val meta = withContext(Dispatchers.IO) {
                var displayName = fallbackName ?: uri.lastPathSegment?.substringAfterLast('/') ?: "attachment"
                var size = 0L
                val resolver = appContext.contentResolver
                val mime = resolver.getType(uri) ?: if (forceImage) "image/jpeg" else "application/octet-stream"
                runCatching {
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                        ?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                                if (nameIdx >= 0) {
                                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                                }
                                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                    size = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                                }
                            }
                        }
                }
                val isImage = forceImage || mime.startsWith("image/")
                val thumb = if (isImage) decodeThumbnail(uri, 160) else null
                PendingAttachment(
                    id = id,
                    uri = uri,
                    name = displayName,
                    sizeBytes = size,
                    mimeType = mime,
                    isImage = isImage,
                    thumbnail = thumb
                )
            }
            pendingAttachments.add(meta)
        }
    }

    fun removeAttachment(id: String) {
        pendingAttachments.removeAll { it.id == id }
    }

    fun clearAttachments() {
        pendingAttachments.clear()
    }

    private fun decodeThumbnail(uri: Uri, maxPx: Int): ImageBitmap? = runCatching {
        val resolver = appContext.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxPx * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
        }
    }.getOrNull()

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[/\\\\:*?\"<>|\n\r]"), "_")
            .replace(Regex("\\s+"), "_")
            .trim('.', ' ')
        return cleaned.ifBlank { "attachment" }.take(80)
    }

    // نسخ مجزأ قابل للإلغاء فعلياً: copyTo الحاجب لم يكن يتوقف عند إلغاء
    // المهمة، فكان المرفق الكبير يُرسل رغم ضغط إيقاف. نتحقق كل جزء ونحذف الجزئي.
    private suspend fun copyAttachmentToWorkspace(att: PendingAttachment): File? {
        val uploadsDir = File(appContext.filesDir, "projects/uploads")
        if (!uploadsDir.exists()) uploadsDir.mkdirs()
        val safeName = sanitizeFileName(att.name)
        val dot = safeName.lastIndexOf('.')
        val base = if (dot > 0) safeName.substring(0, dot) else safeName
        val ext = if (dot > 0) safeName.substring(dot) else ""
        var dest = File(uploadsDir, safeName)
        var counter = 1
        while (dest.exists()) {
            dest = File(uploadsDir, "${base}_$counter$ext")
            counter++
        }
        val input = appContext.contentResolver.openInputStream(att.uri) ?: return null
        return try {
            input.use { srcStream ->
                dest.outputStream().use { dstStream ->
                    val buf = ByteArray(64 * 1024)
                    var chunks = 0
                    while (true) {
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
                        val n = srcStream.read(buf)
                        if (n <= 0) break
                        dstStream.write(buf, 0, n)
                        // بذرة إثبات الإلغاء فقط: نسخ الأصفار في المحاكي أسرع من
                        // أن يلحقه إيقاف، فنبطئه قليلاً ليُختبر الإلغاء فعلياً.
                        if (att.id == "seed-large" && ++chunks % 16 == 0) Thread.sleep(5)
                    }
                }
            }
            dest
        } catch (e: kotlinx.coroutines.CancellationException) {
            dest.delete(); throw e
        } catch (_: Exception) {
            dest.delete(); null
        }
    }

    private fun buildImageDataUri(file: File, mimeType: String): String? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1280) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, opts)
            if (bmp != null) {
                val baos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                bmp.recycle()
                val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                return@runCatching "data:image/jpeg;base64,$b64"
            }
        }
        if (file.length() <= 4L * 1024L * 1024L) {
            val safeMime = mimeType.takeIf { it.startsWith("image/") } ?: "image/jpeg"
            val b64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            "data:$safeMime;base64,$b64"
        } else null
    }.getOrNull()

    fun sendChatWithAttachments(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && pendingAttachments.isEmpty()) return
        if (chatBusy) {
            // لا تبتلع الرسالة بصمت أثناء الرد: ضعها في قائمة انتظار واحدة
            // وأرسلها تلقائياً عند انتهاء الرد الحالي أو إيقافه.
            queuedPrompt = trimmed
            queuedPromptText = trimmed
            queuedAttachments = pendingAttachments.toList()
            clearAttachments()
            banner = "ستُرسل رسالتك بعد انتهاء الرد الحالي."
            return
        }
        if (pendingAttachments.isEmpty()) {
            sendChat(trimmed)
            return
        }
        val snapshot = pendingAttachments.toList()
        clearAttachments()
        preparingAttachments = snapshot
        chatBusy = true
        banner = "جارٍ تجهيز المرفقات… اضغط إيقاف للإلغاء."
        attachmentJob = scope.launch {
          try {
            val copied = withContext(Dispatchers.IO) {
                val paths = mutableListOf<String>()
                val imageUris = mutableListOf<String>()
                val failedAtts = mutableListOf<PendingAttachment>()
                snapshot.forEach { att ->
                    ensureActive()
                    val dest = copyAttachmentToWorkspace(att)
                    if (dest != null) {
                        paths += "~/workspace/uploads/${dest.name}"
                        if (att.isImage) {
                            buildImageDataUri(dest, att.mimeType)?.let { imageUris += it }
                        }
                    } else {
                        failedAtts += att
                    }
                }
                Triple(paths, imageUris, failedAtts)
            }
            val (paths, imageUris, failedAtts) = copied
            if (paths.isEmpty()) {
                pendingAttachments.clear(); pendingAttachments.addAll(snapshot)
                banner = "تعذّر تجهيز المرفقات للإرسال — بقيت مرفقاتك كما هي."
                chatBusy = false; attachmentJob = null; preparingAttachments = emptyList()
                return@launch
            }
            if (failedAtts.isNotEmpty()) {
                pendingAttachments.clear(); pendingAttachments.addAll(failedAtts)
                banner = "تعذّر نسخ ${failedAtts.size} من المرفقات — بقيت في المعاينة."
            }
            ensureActive()
            val attachmentsBlock = buildString {
                append("المرفقات:\n")
                paths.forEach { append("- ").append(it).append('\n') }
            }.trimEnd()
            val finalText = if (trimmed.isNotEmpty()) "$trimmed\n\n$attachmentsBlock" else attachmentsBlock
            chatBusy = false; attachmentJob = null; preparingAttachments = emptyList()
            sendChat(
                finalText, appendUser = true, imageDataUris = imageUris,
                displayText = trimmed.ifBlank { "مرفقات" },
                attachmentCount = paths.size
            )
          } catch (_: kotlinx.coroutines.CancellationException) {
            // stopChat restored preview; never send after cancel.
          }
        }
    }

    fun sendChat(
        text: String,
        appendUser: Boolean = true,
        imageDataUris: List<String> = emptyList(),
        displayText: String = "",
        attachmentCount: Int = 0
    ) {
        if (text.isBlank() || chatBusy) return
        if (appendUser) messages.add(
            ChatMessage(
                nextMessageId(), true, text, imageDataUris = imageDataUris,
                displayText = displayText, attachmentCount = attachmentCount
            )
        )
        if (!installer.isInstalled) {
            messages.add(
                ChatMessage(
                    nextMessageId(), false,
                    "التثبيت لم يكتمل بعد — تابع التقدم في «حالة النظام» ثم اضغط إعادة المحاولة.",
                    isError = true
                )
            )
            return
        }
        chatBusy = true
        val generation = ++chatGeneration
        val replyId = nextMessageId()
        messages.add(ChatMessage(replyId, false, "", emptyList(), 0L, done = false))
        // سياسة احتفاظ آمنة: سياق
        // الطلب محدود بآخر 30 رسالة صالحة، والصور لآخر رسالة مستخدم فقط؛
        // يمنع تضخم الطلب في الجلسات الطويلة دون فقدان المحادثة الظاهرة.
        val eligible = messages.dropLast(1)
            .filter { it.text.isNotBlank() && !it.isError && it.incompleteReason.isBlank() }
            // Poisoned-history guard: old assistant turns claiming a local
            // Chromium/headless browser must not teach the model that lie
            // again after an update. Visible history is kept; only the
            // request context drops those stale assistant claims.
            .filterNot { msg ->
                !msg.fromUser && listOf(
                    "libnspr4", "browser_exec", "Browser Automation",
                    "Chromium) غير مثبت", "headless"
                ).any { msg.text.contains(it, ignoreCase = true) }
            }
            .takeLast(30)
            .let { list ->
                var total = list.sumOf { it.text.length }
                var start = 0
                while (total > 60_000 && start < list.lastIndex) { total -= list[start].text.length; start++ }
                list.drop(start)
            }
        val latestUserId = eligible.lastOrNull { it.fromUser }?.id
        val history = sessionDirectives() + eligible.map {
                HermesApiClient.ChatTurn(
                    if (it.fromUser) "user" else "assistant",
                    it.text,
                    if (it.fromUser && it.id == latestUserId) it.imageDataUris else emptyList()
                )
            }
        chatJob = scope.launch {
            val steps = mutableListOf<ChatActivityStep>()
            val segments = mutableListOf<ChatSegment>()
            fun segmentActivity(event: ChatActivity) {
                val last = segments.lastOrNull()
                val segSteps = if (last != null && !last.isText)
                    last.steps.toMutableList() else mutableListOf()
                segSteps.applyChatActivity(event)
                val seg = ChatSegment(false, steps = segSteps.toList())
                if (last != null && !last.isText) segments[segments.lastIndex] = seg
                else segments.add(seg)
            }
            // باني نصي للمقطع الحالي: الإلحاق O(1) لكل رمز بدل نسخ
            // المقطع كاملاً (O(n²) في الردود الطويلة)؛ يُجسّد عند الدفع فقط.
            var textSegBuilder: StringBuilder? = null
            fun materializeTextSegment() {
                val b = textSegBuilder ?: return
                val i = segments.indexOfLast { it.isText }
                if (i >= 0) segments[i] = segments[i].copy(text = b.toString())
            }
            fun segmentText(delta: String) {
                val last = segments.lastOrNull()
                if (last != null && last.isText) {
                    val b = textSegBuilder ?: StringBuilder(last.text).also { textSegBuilder = it }
                    b.append(delta)
                } else {
                    textSegBuilder = StringBuilder(delta)
                    segments.add(ChatSegment(true, text = delta))
                }
            }
            fun closeSegmentReasoning() {
                val i = segments.indexOfLast { !it.isText }
                if (i >= 0) {
                    val seg = segments[i]
                    val closed = seg.steps.toMutableList()
                    closed.closeRunningReasoning()
                    segments[i] = seg.copy(steps = closed.toList())
                }
            }
            val sb = StringBuilder()
            var finishReason = ""
            var firstActivityAt = 0L
            var thoughtMs = 0L
            var lastReasoningAt = 0L
            fun updateReply(transform: (ChatMessage) -> ChatMessage) {
                if (generation != chatGeneration) return
                val i = messages.indexOfLast { it.id == replyId }
                if (i >= 0) messages[i] = transform(messages[i])
            }
            // تجميع تحديثات البث: إعادة تركيب الواجهة لكل رمز SSE هي سبب
            // بطء ظهور النص. نحدّث الشاشة نحو ٣٠ مرة/ثانية كحد أقصى، وأول
            // جزء يظهر فوراً، وآخر جزء يُدفع بمؤقّت أو عند الانتهاء.
            var activityOpen = false
            var lastFlushAt = 0L
            var flushJob: Job? = null
            fun flushReply() {
                flushJob?.cancel(); flushJob = null
                lastFlushAt = SystemClock.elapsedRealtime()
                materializeTextSegment()
                updateReply {
                    it.copy(
                        text = sb.toString(), steps = steps.toList(),
                        segments = segments.toList(), thinkingMs = thoughtMs
                    )
                }
            }
            pendingTailFlush = { flushReply() }
            fun scheduleFlush() {
                val now = SystemClock.elapsedRealtime()
                if (lastFlushAt == 0L || now - lastFlushAt >= 34L) { flushReply(); return }
                if (flushJob == null) {
                    flushJob = scope.launch {
                        delay(34L - (now - lastFlushAt))
                        if (generation == chatGeneration) flushReply()
                    }
                }
            }
            try {
                var healthy = withContext(Dispatchers.IO) {
                    runCatching { api.health() }.getOrDefault(false)
                }
                if (!healthy) {
                    // أول رسالة بعد إقلاع التطبيق لا يجب أن تفشل وتطلب إعادة
                    // محاولة يدوية: أقلع Gateway وانتظره هنا مع حالة ظاهرة.
                    startGateway()
                    val waitStart = SystemClock.elapsedRealtime()
                    while (!healthy && SystemClock.elapsedRealtime() - waitStart < 60_000L) {
                        val waited = ((SystemClock.elapsedRealtime() - waitStart) / 1000L).toInt()
                        updateReply {
                            it.copy(text = "Gateway: يقلع… ${waited} ث")
                        }
                        delay(1_000L)
                        healthy = withContext(Dispatchers.IO) {
                            runCatching { api.health() }.getOrDefault(false)
                        }
                    }
                    if (!healthy) {
                        updateReply {
                            it.copy(
                                text = "لم يستجب Gateway خلال دقيقة. أعد المحاولة أو افتح «حالة النظام».",
                                done = true, isError = true,
                                incompleteReason = "لم يبدأ Gateway"
                            )
                        }
                        return@launch
                    }
                    updateReply { it.copy(text = "") }
                }
                api.chat(
                    history, modelName,
                    onActivity = { event ->
                        if (generation == chatGeneration) {
                            if (firstActivityAt == 0L) firstActivityAt = SystemClock.elapsedRealtime()
                            if (event is ChatActivity.Reasoning) {
                                val nowR = SystemClock.elapsedRealtime()
                                if (lastReasoningAt > 0L && nowR - lastReasoningAt < 2_000L) {
                                    thoughtMs += nowR - lastReasoningAt
                                }
                                lastReasoningAt = nowR
                            }
                            when (event) {
                                is ChatActivity.ToolResult -> detectPreview(event.preview)
                                is ChatActivity.Event -> detectPreview(event.name + " " + (event.detail ?: ""))
                                is ChatActivity.Status -> detectPreview(event.text)
                                else -> Unit
                            }
                            if (event is ChatActivity.Finished) finishReason = event.reason
                            activityOpen = true
                            steps.applyChatActivity(event)
                            segmentActivity(event)
                            // أحداث الأدوات تظهر فوراً، دلتا التفكير تُجمَّع.
                            if (event is ChatActivity.Reasoning || event is ChatActivity.ToolCallArguments) scheduleFlush() else flushReply()
                        }
                    }
                ) { delta ->
                    if (generation == chatGeneration) {
                        if (thoughtMs == 0L && lastReasoningAt > 0L) thoughtMs = 1_000L
                        sb.append(delta)
                        detectPreview(delta)
                        // بدء نص الرد يعني انتهاء الأدوات: لا دوران بعد الاكتمال.
                        if (activityOpen) {
                            steps.closeRunningTools()
                            steps.closeRunningReasoning()
                            closeSegmentReasoning()
                            activityOpen = false
                        }
                        segmentText(delta)
                        scheduleFlush()
                    }
                }
                when {
                    finishReason == "length" -> updateReply {
                        it.copy(
                            text = sb.toString().ifBlank { "توقف الرد عند حد الرموز قبل أن يبدأ." },
                            isError = true,
                            incompleteReason = "توقف الرد عند حد الرموز ولم يكتمل"
                        )
                    }
                    sb.isEmpty() -> updateReply {
                        it.copy(
                            text = "رد فارغ من Hermes — تحقق من المزوّد والنموذج ثم أعد المحاولة.",
                            isError = true,
                            incompleteReason = "وصل رد فارغ"
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                updateReply { it.copy(text = sb.toString().ifBlank { "أُوقف الرد." }, stopped = true) }
            } catch (e: Exception) {
                updateReply {
                    it.copy(
                        text = sb.toString().ifBlank {
                            "تعذّر الاتصال بالوكيل. تحقق من Gateway والمزوّد ثم أعد المحاولة."
                        },
                        isError = true,
                        incompleteReason = if (sb.isEmpty()) "تعذّر الاتصال"
                            else "انقطع الرد قبل اكتماله"
                    )
                }
            } finally {
                materializeTextSegment()
                flushJob?.cancel(); flushJob = null
                if (generation == chatGeneration && sb.isNotEmpty()) {
                    updateReply { if (it.text.length < sb.length) it.copy(text = sb.toString()) else it }
                }
                if (generation == chatGeneration) {
                    steps.finishChatActivity()
                    if (thoughtMs == 0L && lastReasoningAt > 0L) thoughtMs = 1_000L
                    val finalSegments = segments.map { seg ->
                        seg.copy(steps = seg.steps.map {
                            if (it.running) it.copy(running = false) else it
                        })
                    }
                    updateReply {
                        it.copy(
                            steps = steps.toList(), segments = finalSegments,
                            thinkingMs = thoughtMs, done = true
                        )
                    }
                    chatBusy = false
                    drainQueuedPrompt()
                }
            }
        }
    }

    fun retryReply(errorMsgId: Long) = regenerateReply(errorMsgId)

    /** إعادة توليد آخر رد (مكتملاً كان أو مقطوعاً أو موقوفاً) من آخر رسالة مستخدم. */
    fun regenerateReply(msgId: Long) {
        if (chatBusy) return
        val idx = messages.indexOfLast { it.id == msgId }
        if (idx < 0 || messages[idx].fromUser || idx != messages.lastIndex) return
        val lastUser = messages.take(idx).lastOrNull { it.fromUser } ?: return
        messages.removeAt(idx)
        sendChat(
            lastUser.text, appendUser = false,
            imageDataUris = lastUser.imageDataUris
        )
    }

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
        refreshProviderKeyState()
        activeReasoningSpec = ReasoningCatalog.specFor(modelName)
        reasoningLevel = UiPrefs.reasoning(appContext, providerId(), modelName)
            ?.takeIf { it in activeReasoningSpec.options }
            ?: activeReasoningSpec.default
        refreshReasoningSpec()
    }

    fun updateModel(value: String) {
        if (chatBusy && value != modelName) {
            banner = "سيُستخدم النموذج الجديد من رسالتك التالية."
        }
        modelName = value
        Prefs.setModel(appContext, value)
        activeReasoningSpec = ReasoningCatalog.specFor(value)
        reasoningLevel = UiPrefs.reasoning(appContext, providerId(), value)
            ?.takeIf { it in activeReasoningSpec.options }
            ?: activeReasoningSpec.default
        refreshReasoningSpec()
    }

    fun startNextJs() {
        if (!installer.isInstalled) { banner = "التثبيت لم يكتمل بعد."; return }
        if (nextProcess?.isAlive == true) {
            banner = "المعاينة متاحة على المنفذ $previewPort"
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
                            banner = "المعاينة متاحة في المحادثة"
                            previewOpen = true
                            if (previewCard == null || previewCard?.port != "3000") {
                                previewCard = PreviewCard("3000", "Next.js", "http://localhost:3000")
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                scope.launch { banner = "تعذّر تشغيل Next.js. أعد المحاولة." }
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
                healthy -> "Gateway: يعمل"
                else -> "Gateway: لا يستجيب"
            }
            refreshStatus()
        }
    }

    fun backup() {
        if (!installer.isInstalled) { banner = "لا شيء لنسخه قبل التثبيت."; return }
        banner = "جارٍ إنشاء النسخة الاحتياطية…"
        scope.launch(Dispatchers.IO) {
            try {
                val stamp = java.text.SimpleDateFormat(
                    "yyyyMMdd-HHmmss", java.util.Locale.US
                ).format(java.util.Date())
                val name = "hermes-backup-$stamp.tgz"
                val result = runner.runShellCapture(
                    "tar -czf /root/projects/$name -C /root .hermes && ls -lh /root/projects/$name"
                )
                scope.launch {
                    banner = if (result.exitCode == 0) "حُفظت النسخة الاحتياطية"
                    else "تعذّر النسخ الاحتياطي. أعد المحاولة."
                }
            } catch (e: Exception) {
                scope.launch { banner = "تعذّر النسخ الاحتياطي. أعد المحاولة." }
            }
        }
    }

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

    fun stopTerminal() {
        TerminalManager.stopAll()
        refreshStatus()
    }

    fun loadHermesData(guest: Boolean = true) {
        if (guest) {
            loadGatewaysAndEnv()
            loadMcpServers()
        }
        scope.launch(Dispatchers.IO) {
            try {
                val mem = data.readMemory()
                val usr = data.readUser()
                val skillList = data.readSkills()
                val cron = data.readCronJobs()
                // حجم rootfs: مسح الشجرة كاملة مكلف؛ قيمة محفوظة
                // تُعاد يومياً كحد أقصى وتظهر فوراً من الذاكرة.
                val (cachedBytes, cachedAt) = Prefs.rootfsSizeCache(appContext)
                val sizeBytes = if (cachedBytes > 0 &&
                    System.currentTimeMillis() - cachedAt < 24 * 60 * 60 * 1000L
                ) {
                    cachedBytes
                } else {
                    data.rootfsSizeBytes().also {
                        if (it > 0) Prefs.setRootfsSizeCache(
                            appContext, it, System.currentTimeMillis()
                        )
                    }
                }
                val sizeMb = sizeBytes / (1024 * 1024)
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
                    storageText = if (sizeMb > 0) "الحجم: $sizeMb ميغابايت" else ""
                    memoryBaselineText = memoryText
                    memoryBaselineUser = userText
                    memoryError = null
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { banner = "تعذّر تحميل بيانات Hermes. أعد المحاولة." }
            }
        }
    }

    fun saveMemory() {
        if (memorySaving) return
        val mem = memoryText
        val usr = userText
        memorySaving = true
        memorySaved = false
        memoryError = null
        scope.launch(Dispatchers.IO) {
            try {
                data.saveMemory(mem, usr)
                withContext(Dispatchers.Main) {
                    memoryBaselineText = mem
                    memoryBaselineUser = usr
                    memorySaving = false
                    memorySaved = (memoryText == mem && userText == usr)
                    memoryError = null
                    banner = "حُفظت الذاكرة"
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    memorySaving = false
                    memorySaved = false
                    memoryError = "تعذّر حفظ الذاكرة"
                    banner = "تعذّر حفظ الذاكرة. أعد المحاولة."
                }
            }
        }
    }

    /** تحقق فعلي: كتابة الذاكرة على القرص ثم قراءتها ومطابقتها قبل إعلان الحفظ. */
    fun verifyMemoryPersistence(mem: String, usr: String) {
        memoryText = mem; userText = usr
        memorySaving = true; memorySaved = false; memoryError = null
        scope.launch(Dispatchers.IO) {
            try {
                data.saveMemory(mem, usr)
                Log.i("HermesMemoryVerify", "MEMORY_VERIFY_WRITE_OK")
                val readMem = data.readMemory()
                val readUsr = data.readUser()
                Log.i("HermesMemoryVerify", "MEMORY_VERIFY_READBACK mem=${readMem.length} usr=${readUsr.length}")
                val ok = readMem == mem && readUsr == usr
                if (ok) Log.i("HermesMemoryVerify", "MEMORY_VERIFY_READBACK_OK")
                else Log.e("HermesMemoryVerify", "MEMORY_VERIFY_READBACK_FAIL")
                withContext(Dispatchers.Main) {
                    memorySaving = false
                    memorySaved = ok
                    if (ok) {
                        memoryBaselineText = mem; memoryBaselineUser = usr
                        banner = "حالة تجريبية: الذاكرة محفوظة"
                    } else {
                        memoryError = "تعذّر التحقق من حفظ الذاكرة"
                    }
                }
            } catch (e: Exception) {
                Log.e("HermesMemoryVerify", "MEMORY_VERIFY_WRITE_FAIL ${e.message}")
                withContext(Dispatchers.Main) {
                    memorySaving = false; memorySaved = false
                    memoryError = "تعذّر حفظ الذاكرة"
                }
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
                        banner = "تعذّر تعديل المهارة. أعد المحاولة."
                        loadHermesData()
                    }
                }
            }
        }
    }

    private fun encodePayload(json: JSONObject): String =
        Base64.encodeToString(json.toString().toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    private fun hermesPythonBin(): String =
        "PY=$(command -v python3); [ -x /root/.hermes/venv/bin/python ] && PY=/root/.hermes/venv/bin/python; \"\$PY\""

    private fun runPythonJson(script: String, payload: JSONObject): Result<String> {
        // Never crash the app from a background data load: report as failure.
        return try {
            val b64 = encodePayload(payload)
            val cmd = "${hermesPythonBin()} -c ${shq(script)}"
            val result = runner.runShellCaptureStdin(cmd, b64)
            if (result.exitCode == 0) {
                Result.success(result.output.trim())
            } else {
                Result.failure(IllegalStateException(humanizeGuestError(result.output)))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Custom getters (no backing field): init{} launches IO loads before
    // property initializers below it would run, so a plain val could be
    // read as null by a fast IO thread and crash in shq().
    private val envReadScript get() = """
        import base64, json, os, sys
        p = json.loads(base64.b64decode(sys.stdin.read().strip()).decode('utf-8'))
        path = os.path.expanduser(p['env_path'])
        wanted = set(p.get('keys', []))
        values = {}
        if os.path.exists(path):
            with open(path, 'r', encoding='utf-8') as f:
                for line in f:
                    s = line.strip()
                    if not s or s.startswith('#') or '=' not in line:
                        continue
                    k, v = line.split('=', 1)
                    k = k.strip()
                    if not wanted or k in wanted:
                        values[k] = v.rstrip('\r\n')
        print(json.dumps({'values': values}))
    """.trimIndent()

    private val envUpsertScript get() = """
        import base64, json, os, sys, tempfile
        p = json.loads(base64.b64decode(sys.stdin.read().strip()).decode('utf-8'))
        path = os.path.expanduser(p['env_path'])
        os.makedirs(os.path.dirname(path), exist_ok=True)
        updates = p.get('set', {})
        removals = set(p.get('remove', []))
        lines = []
        if os.path.exists(path):
            with open(path, 'r', encoding='utf-8') as f:
                lines = f.read().splitlines()
        seen = set()
        out = []
        for line in lines:
            s = line.strip()
            if s and not s.startswith('#') and '=' in line:
                k = line.split('=', 1)[0].strip()
                if k in removals:
                    continue
                if k in updates:
                    cv = str(updates[k]).replace('\r', '').replace('\n', '')
                    out.append(f'{k}={cv}')
                    seen.add(k)
                    continue
            out.append(line)
        for k, v in updates.items():
            if k not in seen and k not in removals:
                cv = str(v).replace('\r', '').replace('\n', '')
                out.append(f'{k}={cv}')
        fd, tmp = tempfile.mkstemp(dir=os.path.dirname(path))
        try:
            with os.fdopen(fd, 'w', encoding='utf-8') as f:
                f.write('\n'.join(out) + ('\n' if out else ''))
            os.chmod(tmp, 0o600)
            os.replace(tmp, path)
            os.chmod(path, 0o600)
        finally:
            if os.path.exists(tmp):
                os.unlink(tmp)
        print(json.dumps({'ok': True}))
    """.trimIndent()

    private val configScript get() = """
        import base64, json, os, sys, tempfile
        try:
            import yaml
        except Exception:
            print('PyYAML غير متاح داخل بيئة Python', file=sys.stderr)
            sys.exit(2)
        p = json.loads(base64.b64decode(sys.stdin.read().strip()).decode('utf-8'))
        path = os.path.expanduser(p['cfg_path'])
        op = p['op']
        data = {}
        if os.path.exists(path):
            with open(path, 'r', encoding='utf-8') as f:
                loaded = yaml.safe_load(f)
                if isinstance(loaded, dict):
                    data = loaded
        if op == 'read_all':
            platforms = data.get('platforms') if isinstance(data.get('platforms'), dict) else {}
            enabled = {str(k).lower(): bool(v.get('enabled', False)) for k, v in platforms.items() if isinstance(v, dict)}
            mcp = data.get('mcp_servers') if isinstance(data.get('mcp_servers'), dict) else {}
            servers = []
            for name, raw in mcp.items():
                if not isinstance(raw, dict):
                    continue
                url = str(raw.get('url') or '')
                transport = 'http' if url else str(raw.get('transport') or 'stdio')
                args = [str(a) for a in raw.get('args', [])] if isinstance(raw.get('args'), list) else []
                env = {str(ek): str(ev) for ek, ev in raw.get('env', {}).items()} if isinstance(raw.get('env'), dict) else {}
                servers.append({
                    'name': str(name),
                    'transport': transport,
                    'command': str(raw.get('command') or ''),
                    'args': args,
                    'url': url,
                    'env': env,
                    'enabled': bool(raw.get('enabled', True))
                })
            print(json.dumps({'enabled': enabled, 'mcp_servers': servers}))
            sys.exit(0)
        if op == 'set_platform':
            platforms = data.setdefault('platforms', {})
            if not isinstance(platforms, dict):
                platforms = {}
                data['platforms'] = platforms
            entry = platforms.get(p['id'])
            if not isinstance(entry, dict):
                entry = {}
            entry['enabled'] = bool(p['enabled'])
            platforms[p['id']] = entry
        elif op == 'save_mcp':
            mcp = data.setdefault('mcp_servers', {})
            if not isinstance(mcp, dict):
                mcp = {}
                data['mcp_servers'] = mcp
            orig = p.get('original_name')
            name = p['name']
            if orig and orig != name and orig in mcp:
                del mcp[orig]
            entry = {'enabled': bool(p.get('enabled', True))}
            if p.get('transport') == 'http':
                entry['url'] = p.get('url', '')
            else:
                entry['command'] = p.get('command', '')
                if p.get('args'):
                    entry['args'] = p['args']
            if p.get('env'):
                entry['env'] = p['env']
            mcp[name] = entry
        elif op == 'toggle_mcp':
            mcp = data.get('mcp_servers')
            if isinstance(mcp, dict) and p['name'] in mcp and isinstance(mcp[p['name']], dict):
                mcp[p['name']]['enabled'] = bool(p['enabled'])
        elif op == 'delete_mcp':
            mcp = data.get('mcp_servers')
            if isinstance(mcp, dict):
                mcp.pop(p['name'], None)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        fd, tmp = tempfile.mkstemp(dir=os.path.dirname(path))
        try:
            with os.fdopen(fd, 'w', encoding='utf-8') as f:
                yaml.safe_dump(data, f, allow_unicode=True, sort_keys=False)
            os.chmod(tmp, 0o600)
            os.replace(tmp, path)
            os.chmod(path, 0o600)
        finally:
            if os.path.exists(tmp):
                os.unlink(tmp)
        print(json.dumps({'ok': True}))
    """.trimIndent()

    // قراءة config.yaml عبر Python مرة واحدة مشتركة بين Gateway وMCP
    // (كانت قراءتين متطابقتين) مع ذاكرة 30 ثانية للتحميلات المتقاربة.
    private var configAllCache: Pair<String, Result<String>>? = null
    private fun readConfigAllCached(): Result<String> = synchronized(this) {
        // مفتاح mtime+size: أي كتابة config تُبطل الذاكرة فوراً.
        val cfg = java.io.File(appContext.filesDir, "ubuntu-rootfs/root/.hermes/config.yaml")
        val stamp = "${cfg.lastModified()}:${cfg.length()}"
        configAllCache?.takeIf { it.first == stamp }?.second?.let { return it }
        val res = runPythonJson(
            configScript,
            JSONObject()
                .put("cfg_path", "~/.hermes/config.yaml")
                .put("op", "read_all")
        )
        if (res.isSuccess) configAllCache = stamp to res
        res
    }

    fun loadGatewaysAndEnv() {
        if (!installer.isInstalled) return
        val allKeys = HermesGatewayCatalog.all.flatMap { it.fields }.map { it.envKey }
        scope.launch(Dispatchers.IO) {
            // .env يُقرأ مباشرة من rootfs؛ config مرة واحدة مشتركة.
            val envValues = data.readEnvValues(allKeys)
            val cfgOut = readConfigAllCached()
            withContext(Dispatchers.Main) {
                val saved = mutableSetOf<String>()
                allKeys.forEach { k ->
                    val v = envValues[k] ?: ""
                    gatewayEnvValues[k] = v
                    if (v.isNotBlank()) saved.add(k)
                }
                gatewaySavedKeys = saved
                gatewayError = null
                val enabledObj = cfgOut.getOrNull()?.let { raw ->
                    runCatching { JSONObject(raw).optJSONObject("enabled") }.getOrNull()
                }
                gateways.forEachIndexed { i, platform ->
                    if (platform.id == "api_server") return@forEachIndexed
                    val spec = HermesGatewayCatalog.byId(platform.id)
                    val required = spec?.fields?.filter { it.required } ?: emptyList()
                    val configured = if (required.isNotEmpty()) {
                        required.all { it.envKey in gatewaySavedKeys }
                    } else {
                        spec?.fields?.any { it.envKey in gatewaySavedKeys } == true
                    }
                    val enabled = enabledObj?.optBoolean(platform.id, false) ?: platform.enabled
                    gateways[i] = platform.copy(configured = configured, enabled = enabled)
                }
            }
        }
    }

    fun saveGatewayConfig(
        spec: GatewayPlatformSpec,
        values: Map<String, String>,
        enableAfterSave: Boolean
    ) {
        if (!installer.isInstalled) {
            banner = "التثبيت لم يكتمل بعد."
            return
        }
        val missing = spec.fields.firstOrNull { it.required && values[it.envKey].isNullOrBlank() }
        if (missing != null) {
            gatewayError = "أدخل ${missing.labelAr} أولاً."
            return
        }
        gatewayBusyId = spec.id
        gatewayError = null
        val setObj = JSONObject()
        val removeArr = JSONArray()
        spec.fields.forEach { field ->
            val cleaned = (values[field.envKey] ?: "").replace("\r", "").replace("\n", "").trim()
            if (cleaned.isNotEmpty()) setObj.put(field.envKey, cleaned)
            else removeArr.put(field.envKey)
        }
        scope.launch(Dispatchers.IO) {
            val envRes = runPythonJson(
                envUpsertScript,
                JSONObject()
                    .put("env_path", "~/.hermes/.env")
                    .put("set", setObj)
                    .put("remove", removeArr)
            )
            val cfgRes = if (envRes.isSuccess) {
                runPythonJson(
                    configScript,
                    JSONObject()
                        .put("cfg_path", "~/.hermes/config.yaml")
                        .put("op", "set_platform")
                        .put("id", spec.id)
                        .put("enabled", enableAfterSave)
                )
            } else envRes
            withContext(Dispatchers.Main) {
                gatewayBusyId = null
                if (cfgRes.isSuccess) {
                    banner = if (enableAfterSave) {
                        "حُفظت بيانات ${spec.displayName} وفُعّلت — أعد تشغيل Gateway لتطبيق الربط."
                    } else {
                        "حُفظت بيانات ${spec.displayName}"
                    }
                    loadGatewaysAndEnv()
                } else {
                    gatewayError = cfgRes.exceptionOrNull()?.message ?: "تعذّر حفظ إعدادات ${spec.displayName}"
                }
            }
        }
    }

    fun clearGatewayConfig(spec: GatewayPlatformSpec) {
        if (!installer.isInstalled) return
        gatewayBusyId = spec.id
        gatewayError = null
        val removeArr = JSONArray(spec.fields.map { it.envKey })
        scope.launch(Dispatchers.IO) {
            val envRes = runPythonJson(
                envUpsertScript,
                JSONObject()
                    .put("env_path", "~/.hermes/.env")
                    .put("set", JSONObject())
                    .put("remove", removeArr)
            )
            runPythonJson(
                configScript,
                JSONObject()
                    .put("cfg_path", "~/.hermes/config.yaml")
                    .put("op", "set_platform")
                    .put("id", spec.id)
                    .put("enabled", false)
            )
            withContext(Dispatchers.Main) {
                gatewayBusyId = null
                if (envRes.isSuccess) {
                    spec.fields.forEach { gatewayEnvValues[it.envKey] = "" }
                    banner = "مُسحت بيانات ${spec.displayName} وعُطّلت المنصة."
                    loadGatewaysAndEnv()
                } else {
                    gatewayError = envRes.exceptionOrNull()?.message ?: "تعذّر مسح البيانات"
                }
            }
        }
    }

    fun toggleGatewayPlatform(platform: GatewayPlatform, enabled: Boolean) {
        if (platform.id == "api_server") return
        if (!installer.isInstalled) {
            banner = "التثبيت لم يكتمل بعد."
            return
        }
        val spec = HermesGatewayCatalog.byId(platform.id)
        if (enabled && spec != null && spec.fields.any { it.required && it.envKey !in gatewaySavedKeys }) {
            gatewayError = "أدخل بيانات ${platform.name} واحفظها قبل التفعيل."
            return
        }
        val idx = gateways.indexOfFirst { it.id == platform.id }
        if (idx >= 0) gateways[idx] = gateways[idx].copy(enabled = enabled)
        gatewayBusyId = platform.id
        gatewayError = null
        scope.launch(Dispatchers.IO) {
            val res = runPythonJson(
                configScript,
                JSONObject()
                    .put("cfg_path", "~/.hermes/config.yaml")
                    .put("op", "set_platform")
                    .put("id", platform.id)
                    .put("enabled", enabled)
            )
            withContext(Dispatchers.Main) {
                gatewayBusyId = null
                if (res.isSuccess) {
                    banner = if (enabled) {
                        "فُعّلت منصة ${platform.name} — أعد تشغيل Gateway للتطبيق."
                    } else {
                        "عُطّلت منصة ${platform.name}."
                    }
                } else {
                    if (idx >= 0) gateways[idx] = gateways[idx].copy(enabled = !enabled)
                    gatewayError = res.exceptionOrNull()?.message ?: "تعذّر تحديث حالة المنصة"
                }
            }
        }
    }

    fun loadMcpServers() {
        if (!installer.isInstalled) return
        scope.launch(Dispatchers.IO) {
            val res = readConfigAllCached()
            withContext(Dispatchers.Main) {
                res.onSuccess { raw ->
                    val previousTests = mcpServers.associate { it.name to (it.lastTestOk to it.lastTestOutput) }
                    val arr = runCatching { JSONObject(raw).optJSONArray("mcp_servers") }.getOrNull() ?: JSONArray()
                    val parsed = mutableListOf<McpServerItem>()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val name = obj.optString("name", "").trim()
                        if (name.isEmpty()) continue
                        val argsArr = obj.optJSONArray("args") ?: JSONArray()
                        val args = (0 until argsArr.length()).map { argsArr.optString(it) }
                        val envObj = obj.optJSONObject("env")
                        val envMap = mutableMapOf<String, String>()
                        envObj?.keys()?.forEach { k -> envMap[k] = envObj.optString(k, "") }
                        val prev = previousTests[name]
                        parsed.add(
                            McpServerItem(
                                name = name,
                                transport = obj.optString("transport", "stdio"),
                                command = obj.optString("command", ""),
                                args = args,
                                url = obj.optString("url", ""),
                                env = envMap,
                                enabled = obj.optBoolean("enabled", true),
                                lastTestOk = prev?.first,
                                lastTestOutput = prev?.second ?: ""
                            )
                        )
                    }
                    mcpServers.clear()
                    mcpServers.addAll(parsed)
                    mcpError = null
                }.onFailure {
                    mcpError = "تعذّر تحميل خوادم MCP"
                }
            }
        }
    }

    fun saveMcpServer(server: McpServerItem, originalName: String? = null) {
        if (!installer.isInstalled) {
            banner = "التثبيت لم يكتمل بعد."
            return
        }
        val cleanName = server.name.trim()
        if (cleanName.isEmpty()) {
            mcpError = "أدخل اسم خادم MCP."
            return
        }
        if (server.transport == "http" && server.url.isBlank()) {
            mcpError = "أدخل رابط خادم MCP."
            return
        }
        if (server.transport != "http" && server.command.isBlank()) {
            mcpError = "أدخل أمر التشغيل (مثل npx أو python3)."
            return
        }
        mcpBusy = true
        mcpError = null
        val envObj = JSONObject()
        server.env.forEach { (k, v) -> if (k.isNotBlank()) envObj.put(k.trim(), v) }
        val payload = JSONObject()
            .put("cfg_path", "~/.hermes/config.yaml")
            .put("op", "save_mcp")
            .put("name", cleanName)
            .put("transport", server.transport)
            .put("command", server.command.trim())
            .put("args", JSONArray(server.args.filter { it.isNotBlank() }))
            .put("url", server.url.trim())
            .put("env", envObj)
            .put("enabled", server.enabled)
        if (!originalName.isNullOrBlank()) payload.put("original_name", originalName)
        scope.launch(Dispatchers.IO) {
            val res = runPythonJson(configScript, payload)
            withContext(Dispatchers.Main) {
                mcpBusy = false
                if (res.isSuccess) {
                    banner = "حُفظ خادم MCP «$cleanName»"
                    loadMcpServers()
                } else {
                    mcpError = res.exceptionOrNull()?.message ?: "تعذّر حفظ خادم MCP"
                }
            }
        }
    }

    fun toggleMcpServer(name: String, enabled: Boolean) {
        if (!installer.isInstalled) return
        val idx = mcpServers.indexOfFirst { it.name == name }
        if (idx >= 0) mcpServers[idx] = mcpServers[idx].copy(enabled = enabled)
        scope.launch(Dispatchers.IO) {
            val res = runPythonJson(
                configScript,
                JSONObject()
                    .put("cfg_path", "~/.hermes/config.yaml")
                    .put("op", "toggle_mcp")
                    .put("name", name)
                    .put("enabled", enabled)
            )
            withContext(Dispatchers.Main) {
                if (res.isFailure) {
                    if (idx >= 0) mcpServers[idx] = mcpServers[idx].copy(enabled = !enabled)
                    mcpError = res.exceptionOrNull()?.message ?: "تعذّر تحديث حالة الخادم"
                }
            }
        }
    }

    fun deleteMcpServer(name: String) {
        if (!installer.isInstalled) return
        mcpBusy = true
        scope.launch(Dispatchers.IO) {
            val res = runPythonJson(
                configScript,
                JSONObject()
                    .put("cfg_path", "~/.hermes/config.yaml")
                    .put("op", "delete_mcp")
                    .put("name", name)
            )
            withContext(Dispatchers.Main) {
                mcpBusy = false
                if (res.isSuccess) {
                    banner = "حُذف خادم MCP «$name»."
                    loadMcpServers()
                } else {
                    mcpError = res.exceptionOrNull()?.message ?: "تعذّر حذف خادم MCP"
                }
            }
        }
    }

    fun testMcpServer(name: String) {
        if (!installer.isInstalled) {
            banner = "التثبيت لم يكتمل بعد."
            return
        }
        mcpBusy = true
        mcpError = null
        scope.launch(Dispatchers.IO) {
            val result = runCatching {
                runner.runShellCapture("timeout 30 hermes mcp test ${shq(name)} 2>&1 | tail -8")
            }.getOrNull()
            withContext(Dispatchers.Main) {
                mcpBusy = false
                val (ok, text) = if (result == null) {
                    false to "تعذّر تشغيل اختبار MCP."
                } else {
                    parseMcpTestResult(result.exitCode, result.output)
                }
                val idx = mcpServers.indexOfFirst { it.name == name }
                if (idx >= 0) {
                    mcpServers[idx] = mcpServers[idx].copy(lastTestOk = ok, lastTestOutput = text.take(220))
                }
                banner = if (ok) "اختبار MCP «$name» ناجح." else "فشل اختبار MCP «$name»."
            }
        }
    }


    // ---------- الروابط (Links): ربط آمن بالرمز + MCP فعلي ----------
    // الرمز يعيش فقط في ~/.hermes/.env (600) داخل Ubuntu؛ لا يبقى في حالة
    // الواجهة ولا يُسجَّل. التحقق يقرأه داخل proot ولا يعيده أبداً.

    private val envHasKeysScript get() = """
        import base64, json, os, sys
        p = json.loads(base64.b64decode(sys.stdin.read().strip()).decode('utf-8'))
        path = os.path.expanduser(p['env_path'])
        wanted = p.get('keys', [])
        present = {k: False for k in wanted}
        if os.path.exists(path):
            with open(path, 'r', encoding='utf-8') as f:
                for line in f:
                    s = line.strip()
                    if not s or s.startswith('#') or '=' not in line:
                        continue
                    k, v = line.split('=', 1)
                    k = k.strip()
                    if k in present and v.strip():
                        present[k] = True
        print(json.dumps({'present': present}))
    """.trimIndent()

    private val verifyLinkScript get() = """
        import base64, json, os, sys, urllib.request, urllib.error
        p = json.loads(base64.b64decode(sys.stdin.read().strip()).decode('utf-8'))
        path = os.path.expanduser(p['env_path'])
        service = p['service']
        env_key = p['env_key']
        token = ''
        if os.path.exists(path):
            with open(path, 'r', encoding='utf-8') as f:
                for line in f:
                    if '=' in line and line.split('=', 1)[0].strip() == env_key:
                        token = line.split('=', 1)[1].strip().strip('"').strip("'")
        if not token:
            print(json.dumps({'ok': False, 'account': '', 'detail': 'no-token'}))
            sys.exit(0)
        def call(url, headers, data=None):
            req = urllib.request.Request(url, data=data, headers=headers)
            with urllib.request.urlopen(req, timeout=15) as r:
                return json.loads(r.read().decode('utf-8', 'ignore') or '{}')
        ua = {'User-Agent': 'Hermes-Android', 'Accept': 'application/json'}
        try:
            if service == 'github':
                d = call('https://api.github.com/user', {**ua, 'Authorization': 'Bearer ' + token})
                account = str(d.get('login') or '')
            elif service == 'gitlab':
                d = call('https://gitlab.com/api/v4/user', {**ua, 'Authorization': 'Bearer ' + token})
                account = str(d.get('username') or '')
            elif service == 'notion':
                d = call('https://api.notion.com/v1/users/me',
                         {**ua, 'Authorization': 'Bearer ' + token, 'Notion-Version': '2022-06-28'})
                account = str(d.get('name') or (d.get('bot') or {}).get('workspace_name') or '')
            elif service == 'slack':
                d = call('https://slack.com/api/auth.test',
                         {**ua, 'Authorization': 'Bearer ' + token}, data=b'')
                if not d.get('ok'):
                    print(json.dumps({'ok': False, 'account': '', 'detail': str(d.get('error') or 'slack-error')}))
                    sys.exit(0)
                account = str(d.get('user') or d.get('team') or '')
            elif service == 'linear':
                body = json.dumps({'query': '{ viewer { id name email } }'}).encode('utf-8')
                d = call('https://api.linear.app/graphql',
                         {**ua, 'Authorization': token, 'Content-Type': 'application/json'}, data=body)
                viewer = ((d.get('data') or {}).get('viewer') or {})
                account = str(viewer.get('name') or viewer.get('email') or '')
                if not account:
                    print(json.dumps({'ok': False, 'account': '', 'detail': 'linear-error'}))
                    sys.exit(0)
            elif service in ('gmail', 'calendar', 'drive', 'docs', 'sheets', 'contacts', 'tasks'):
                d = call('https://www.googleapis.com/oauth2/v3/userinfo',
                         {**ua, 'Authorization': 'Bearer ' + token})
                account = str(d.get('email') or d.get('name') or '')
            elif service == 'outlook':
                d = call('https://graph.microsoft.com/v1.0/me',
                         {**ua, 'Authorization': 'Bearer ' + token})
                account = str(d.get('mail') or d.get('userPrincipalName') or d.get('displayName') or '')
            else:
                print(json.dumps({'ok': False, 'account': '', 'detail': 'unavailable'}))
                sys.exit(0)
            print(json.dumps({'ok': True, 'account': account, 'detail': ''}))
        except urllib.error.HTTPError as e:
            print(json.dumps({'ok': False, 'account': '', 'detail': 'HTTP ' + str(e.code)}))
        except Exception as e:
            print(json.dumps({'ok': False, 'account': '', 'detail': type(e).__name__}))
    """.trimIndent()

    private val installGithubMcpScript get() = """
        import hashlib, io, json, os, platform, shutil, stat, sys, tarfile, urllib.request
        import subprocess
        target = '/usr/local/bin/github-mcp-server'
        if os.path.isfile(target) and os.access(target, os.X_OK):
            try:
                chk = subprocess.run([target, '--version'], stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=5, text=True)
                if chk.returncode == 0:
                    print(json.dumps({'ok': True, 'installed': True, 'already': True, 'detail': 'مثبّت — بانتظار فحص الأدوات'}))
                    sys.exit(0)
            except Exception:
                pass
        machine = platform.machine().lower()
        if machine in ('aarch64', 'arm64'):
            arch = 'arm64'
        elif machine in ('x86_64', 'amd64'):
            arch = 'x86_64'
        else:
            print(json.dumps({'ok': False, 'installed': False, 'detail': 'معمارية غير مدعومة: ' + machine}))
            sys.exit(0)
        asset_name = f'github-mcp-server_Linux_{arch}.tar.gz'
        ua = {'User-Agent': 'Hermes-Android', 'Accept': 'application/vnd.github+json'}
        try:
            req = urllib.request.Request('https://api.github.com/repos/github/github-mcp-server/releases/latest', headers=ua)
            with urllib.request.urlopen(req, timeout=20) as r:
                release = json.loads(r.read().decode('utf-8', 'ignore'))
            assets = release.get('assets') or []
            tar_url = ''
            sum_url = ''
            for a in assets:
                name = str(a.get('name') or '')
                if name == asset_name:
                    tar_url = str(a.get('browser_download_url') or '')
                elif name.endswith('checksums.txt'):
                    sum_url = str(a.get('browser_download_url') or '')
            if not tar_url:
                print(json.dumps({'ok': False, 'installed': False, 'detail': 'لم يُعثر على حزمة التثبيت لهذا الجهاز'}))
                sys.exit(0)
            with urllib.request.urlopen(urllib.request.Request(tar_url, headers=ua), timeout=60) as r:
                blob = r.read()
            if not sum_url:
                print(json.dumps({'ok': False, 'installed': False, 'detail': 'ملف التحقق checksum غير متاح في الإصدار'}))
                sys.exit(0)
            with urllib.request.urlopen(urllib.request.Request(sum_url, headers=ua), timeout=20) as r:
                sums_text = r.read().decode('utf-8', 'ignore')
            expected = ''
            for line in sums_text.splitlines():
                parts = line.strip().split()
                if len(parts) >= 2 and parts[-1].lstrip('*') == asset_name:
                    expected = parts[0].lower()
                    break
            if not expected:
                print(json.dumps({'ok': False, 'installed': False, 'detail': 'لم يُعثر على بصمة التحقق لهذه المعمارية'}))
                sys.exit(0)
            actual = hashlib.sha256(blob).hexdigest().lower()
            if actual != expected:
                print(json.dumps({'ok': False, 'installed': False, 'detail': 'فشل التحقق من سلامة الملف'}))
                sys.exit(0)
            os.makedirs('/usr/local/bin', exist_ok=True)
            tmp_path = target + '.tmp'
            found = False
            try:
                with tarfile.open(fileobj=io.BytesIO(blob), mode='r:gz') as tf:
                    for member in tf.getmembers():
                        base = os.path.basename(member.name)
                        if base == 'github-mcp-server' and member.isfile():
                            src = tf.extractfile(member)
                            if src is None:
                                continue
                            with open(tmp_path, 'wb') as out:
                                shutil.copyfileobj(src, out)
                            found = True
                            break
                if not found:
                    print(json.dumps({'ok': False, 'installed': False, 'detail': 'الملف التنفيذي غير موجود في الحزمة'}))
                    sys.exit(0)
                os.chmod(tmp_path, stat.S_IRWXU | stat.S_IRGRP | stat.S_IXGRP | stat.S_IROTH | stat.S_IXOTH)
                os.replace(tmp_path, target)
            finally:
                if os.path.exists(tmp_path):
                    os.unlink(tmp_path)
            tag = str(release.get('tag_name') or '')
            print(json.dumps({'ok': True, 'installed': True, 'already': False, 'version': tag, 'detail': 'مثبّت وجاهز'}))
        except Exception as e:
            print(json.dumps({'ok': False, 'installed': False, 'detail': str(e)[:140]}))
    """.trimIndent()

    private val checkMcpRuntimeScript get() = """
        import base64, json, os, shutil, subprocess, sys
        p = json.loads(base64.b64decode(sys.stdin.read().strip()).decode('utf-8'))
        kind = p.get('kind', 'npx')
        if kind == 'github_release':
            ok = os.path.isfile('/usr/local/bin/github-mcp-server') and os.access('/usr/local/bin/github-mcp-server', os.X_OK)
            print(json.dumps({'ready': ok, 'detail': 'جاهز' if ok else 'غير مثبّت بعد'}))
            sys.exit(0)
        npx = shutil.which('npx')
        node = shutil.which('node')
        if not npx or not node:
            print(json.dumps({'ready': False, 'detail': 'بيئة Node.js غير مثبّتة داخل التطبيق'}))
            sys.exit(0)
        pkg = p.get('package', '').strip()
        if p.get('verify_pkg') and pkg:
            try:
                proc = subprocess.run(
                    [npx, '--yes', pkg, '--help'],
                    stdout=subprocess.PIPE,
                    stderr=subprocess.PIPE,
                    timeout=35,
                    text=True
                )
                ready = proc.returncode == 0
                detail = 'مثبّت — بانتظار فحص الأدوات' if ready else 'تعذّر تجهيز الحزمة'
                print(json.dumps({'ready': ready, 'detail': detail}))
            except subprocess.TimeoutExpired:
                print(json.dumps({'ready': False, 'detail': 'انتهت مهلة تجهيز الأداة'}))
            except Exception:
                print(json.dumps({'ready': False, 'detail': 'تعذّر تشغيل الأداة'}))
            sys.exit(0)
        print(json.dumps({'ready': False, 'unverified': True, 'detail': 'متاح عند التشغيل — يحتاج فحصاً'}))
    """.trimIndent()

    private fun setLinkState(spec: LinkServiceSpec, transform: (LinkConnectionState) -> LinkConnectionState) {
        val current = linkStates[spec.id] ?: LinkConnectionState()
        linkStates[spec.id] = transform(current)
    }

    private fun humanizeGuestError(raw: String): String {
        val low = raw.lowercase()
        return when {
            raw.isBlank() -> "تعذّر تنفيذ الأمر داخل بيئة التطبيق."
            "no such file" in low || "not found" in low -> "تعذّر إكمال العملية. تحقق من اكتمال التثبيت ثم أعد المحاولة."
            "permission denied" in low -> "تعذّر الوصول إلى ملف الإعدادات؛ الإذن مرفوض."
            "pyyaml" in low -> "حزمة PyYAML غير متاحة داخل بيئة Python."
            "proot" in low -> "تعذّر إكمال العملية. تحقق من اكتمال التثبيت ثم أعد المحاولة."
            "timeout" in low || "timed out" in low -> "انتهت مهلة العملية، تحقق من الاتصال ثم أعد المحاولة."
            else -> "تعذّر إكمال العملية. تحقق من حالة النظام ثم أعد المحاولة."
        }
    }

    private fun parseMcpTestResult(exitCode: Int, raw: String): Pair<Boolean, String> {
        val trimmed = raw.trim()
        val low = trimmed.lowercase()
        val failMarkers = listOf(
            "connection failed", "failed to connect", "auth failed", "authentication failed",
            "unauthorized", "http 401", "http 403", "forbidden", "traceback",
            "error:", "exception", "timed out", "timeout", "command not found",
            "no such file", "permission denied", "invalid token", "bad credentials"
        )
        if (exitCode != 0 || failMarkers.any { it in low }) {
            return false to humanizeGuestError(trimmed)
        }
        val positive = "connected" in low || Regex("""found\s+[1-9]\d*\s+tool""").containsMatchIn(low)
        if (!positive) {
            return false to "لم يُثبت الاختبار اكتشاف أي أدوات فعلية من الخادم."
        }
        val countMatch = Regex("""found\s+(\d+)\s+tool""").find(low)
        val msg = if (countMatch != null) {
            "الفحص سليم: ${countMatch.groupValues[1]} أداة. أعد تشغيل Gateway لتحديث الجلسات."
        } else {
            "الفحص سليم. أعد تشغيل Gateway لتحديث الجلسات."
        }
        return true to msg
    }

    private fun humanizeLinkError(raw: String): String {
        val low = raw.lowercase()
        return when {
            "401" in low || "unauthorized" in low || "invalid_auth" in low -> "رمز الوصول غير صالح أو منتهي الصلاحية"
            "403" in low || "forbidden" in low -> "نطاقات الحساب غير كافية للوصول"
            "404" in low -> "تعذّر الوصول إلى نقطة التحقق"
            "timeout" in low -> "انتهت مهلة الاتصال، تحقق من الإنترنت"
            "urlerror" in low || "gaierror" in low -> "تعذّر الاتصال بالخادم، تحقق من الشبكة"
            else -> "تعذّر التحقق من الرمز ونطاقاته"
        }
    }

    private var linksLoadInFlight = false
    private var linksLoadedAt = 0L

    fun loadLinksStatus(force: Boolean = false) {
        if (debugLinksSeeded) return
        HermesLinksCatalog.all.forEach { spec ->
            if (!spec.available) return@forEach
            val accounts = TokenVault.accounts(appContext, spec.id)
            linkAccounts[spec.id] = accounts.map { it.label }
            val active = TokenVault.activeAccount(appContext, spec.id)
            if (active == null) {
                setLinkState(spec) {
                    LinkConnectionState(status = LinkStatus.DISCONNECTED,
                        mcpInstallStatus = McpInstallStatus.NONE)
                }
            } else {
                setLinkState(spec) {
                    it.copy(status = LinkStatus.CONNECTED, account = active.label,
                        detail = if (active.writeGranted) "قراءة وكتابة" else "قراءة فقط — الكتابة بموافقة إضافية",
                        mcpEnabled = true, mcpInstallStatus = McpInstallStatus.READY,
                        mcpInstallDetail = "أداة الربط عبر وسيط الأذونات")
                }
            }
        }
        linksLoadedAt = System.currentTimeMillis()
    }

    /** ترحيل رموز الروابط القديمة من .env داخل الضيف إلى الخزنة ثم حذفها منه. */
    private suspend fun migrateLinkTokensFromEnv() {
        if (!installer.isInstalled || debugLinksSeeded) return
        val keys = HermesLinksCatalog.all.map { it.envKey } +
            HermesOAuthServices.all.map { it.envKeyRefresh }.filter { it.isNotBlank() }
        val values = runCatching { data.readEnvValues(keys) }.getOrNull() ?: return
        var migrated = false
        HermesLinksCatalog.all.forEach { spec ->
            val token = values[spec.envKey].orEmpty()
            if (token.isBlank()) return@forEach
            if (TokenVault.accounts(appContext, spec.id).any { it.accessToken == token }) return@forEach
            val oauth = HermesOAuthServices.byId(spec.id)
            TokenVault.putAccount(appContext, spec.id, VaultAccount(
                id = "migrated-" + spec.id, label = "حساب مرحّل",
                accessToken = token,
                refreshToken = oauth?.envKeyRefresh?.let { values[it].orEmpty() } ?: "",
                writeGranted = false, scopes = emptyList()
            ))
            migrated = true
        }
        if (migrated) {
            runPythonJson(envUpsertScript, JSONObject()
                .put("env_path", "~/.hermes/.env").put("set", JSONObject())
                .put("remove", JSONArray(keys)))
            withContext(Dispatchers.Main) {
                loadLinksStatus(force = true)
                banner = "نُقلت رموز الروابط إلى خزنة الجهاز وحُذفت من بيئة الوكيل."
            }
        }
    }

    /** أداة الربط الواحدة عبر الوسيط جاهزة دائماً؛ لا خادم مباشر ولا رمز بالضيف. */
    fun installLinkMcp(spec: LinkServiceSpec) {
        setLinkState(spec) {
            it.copy(mcpEnabled = it.status == LinkStatus.CONNECTED,
                mcpInstallStatus = McpInstallStatus.READY,
                mcpInstallDetail = "أداة الربط عبر وسيط الأذونات")
        }
    }

    fun connectLink(
        spec: LinkServiceSpec, token: String, refreshToken: String = "",
        expiresInSec: Int = 0, writeGranted: Boolean = false, scopes: List<String> = emptyList()
    ) {
        val cleaned = token.replace("\r", "").replace("\n", "").trim()
        if (!spec.available || cleaned.isEmpty()) return
        linksBusyId = spec.id
        linksError = null
        setLinkState(spec) { it.copy(status = LinkStatus.CHECKING, detail = "") }
        scope.launch(Dispatchers.IO) {
            // تحقق هوية الحساب مباشرة من التطبيق (الرمز لا يدخل الضيف).
            val account = fetchLinkAccount(spec, cleaned)
            if (account.isBlank()) {
                withContext(Dispatchers.Main) {
                    linksBusyId = null
                    setLinkState(spec) { it.copy(status = LinkStatus.ERROR, account = "",
                        detail = "تعذّر التحقق من الحساب؛ لم يُحفظ الرمز") }
                    linksError = "تعذّر التحقق من حساب ${spec.displayName}."
                }
                return@launch
            }
            val label = account
            val existing = TokenVault.accounts(appContext, spec.id)
                .firstOrNull { it.label == label }
            val oauthSvc = HermesOAuthServices.byId(spec.id)
            val effectiveWrite = writeGranted && (oauthSvc == null || oauthSvc.writeScopes.isEmpty() ||
                scopes.containsAll(oauthSvc.writeScopes))
            TokenVault.putAccount(appContext, spec.id, VaultAccount(
                id = existing?.id ?: ("acct-" + System.currentTimeMillis()),
                label = label, accessToken = cleaned, refreshToken = refreshToken,
                expiresAtMs = if (expiresInSec > 0)
                    System.currentTimeMillis() + expiresInSec * 1000L else 0L,
                scopes = scopes, writeGranted = effectiveWrite
            ))
            // احذف أي نسخة قديمة من .env داخل الضيف.
            if (installer.isInstalled) {
                val oauth = HermesOAuthServices.byId(spec.id)
                val remove = listOf(spec.envKey, oauth?.envKeyRefresh.orEmpty())
                    .filter { it.isNotBlank() }
                runPythonJson(envUpsertScript, JSONObject()
                    .put("env_path", "~/.hermes/.env").put("set", JSONObject())
                    .put("remove", JSONArray(remove)))
            }
            withContext(Dispatchers.Main) {
                linksBusyId = null
                if (account.isBlank()) {
                    setLinkState(spec) {
                        it.copy(status = LinkStatus.ERROR, account = "",
                            detail = "حُفظ الرمز بالخزنة لكن تعذّر التحقق من الحساب")
                    }
                    linksError = "تعذّر التحقق من حساب ${spec.displayName}."
                } else {
                    googleSilentTried.remove(spec.id)
                    linkAccounts[spec.id] =
                        TokenVault.accounts(appContext, spec.id).map { it.label }
                    setLinkState(spec) {
                        it.copy(status = LinkStatus.CONNECTED, account = label,
                            detail = if (effectiveWrite) "قراءة وكتابة"
                                else "قراءة فقط — الكتابة بموافقة إضافية",
                            mcpEnabled = true,
                            mcpInstallStatus = McpInstallStatus.READY,
                            mcpInstallDetail = "أداة الربط عبر وسيط الأذونات")
                    }
                    banner = "رُبط ${spec.displayName} (${label})"
                }
            }
        }
    }

    /** هوية الحساب من المزوّد مباشرة؛ "" عند الفشل. يُستدعى من IO. */
    private fun fetchLinkAccount(spec: LinkServiceSpec, token: String): String {
        fun get(url: String, auth: String = "Bearer $token"): JSONObject? = runCatching {
            val c = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 15000; c.readTimeout = 20000
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("User-Agent", "Hermes-Android")
            c.setRequestProperty("Authorization", auth)
            if (c.responseCode !in 200..299) null
            else JSONObject(c.inputStream.bufferedReader().readText())
        }.getOrNull()
        return when (spec.id) {
            "github" -> get("https://api.github.com/user")?.optString("login").orEmpty()
            "gitlab" -> get("https://gitlab.com/api/v4/user")?.optString("username").orEmpty()
            "slack" -> {
                val d = runCatching {
                    val c = java.net.URL("https://slack.com/api/auth.test")
                        .openConnection() as java.net.HttpURLConnection
                    c.requestMethod = "POST"; c.doOutput = true
                    c.setRequestProperty("Authorization", "Bearer $token")
                    c.outputStream.use { it.write(ByteArray(0)) }
                    JSONObject(c.inputStream.bufferedReader().readText())
                }.getOrNull()
                if (d?.optBoolean("ok") == true)
                    d.optString("user").ifBlank { d.optString("team") } else ""
            }
            "linear" -> {
                val d = runCatching {
                    val c = java.net.URL("https://api.linear.app/graphql")
                        .openConnection() as java.net.HttpURLConnection
                    c.requestMethod = "POST"; c.doOutput = true
                    c.setRequestProperty("Authorization", token)
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use {
                        it.write("{\"query\":\"{ viewer { name email } }\"}"
                            .toByteArray(Charsets.UTF_8))
                    }
                    JSONObject(c.inputStream.bufferedReader().readText())
                }.getOrNull()
                val viewer = d?.optJSONObject("data")?.optJSONObject("viewer")
                viewer?.optString("name")?.ifBlank { viewer.optString("email") }.orEmpty()
            }
            "outlook" -> get("https://graph.microsoft.com/v1.0/me")
                ?.let { it.optString("mail").ifBlank { it.optString("userPrincipalName") } }
                .orEmpty()
            else -> get("https://www.googleapis.com/oauth2/v3/userinfo")
                ?.optString("email").orEmpty()
        }
    }

    fun verifyLink(spec: LinkServiceSpec, installMcpOnSuccess: Boolean = false) {
        val acct = TokenVault.activeAccount(appContext, spec.id)
        if (acct == null) { loadLinksStatus(force = true); return }
        linksBusyId = spec.id
        scope.launch(Dispatchers.IO) {
            val label = fetchLinkAccount(spec, acct.accessToken)
            withContext(Dispatchers.Main) {
                linksBusyId = null
                if (label.isBlank()) {
                    setLinkState(spec) { it.copy(status = LinkStatus.ERROR,
                        detail = "تعذّر التحقق من الحساب لدى المزوّد") }
                    linksError = "تعذّر التحقق من حساب ${spec.displayName}."
                } else {
                    setLinkState(spec) { it.copy(status = LinkStatus.CONNECTED, account = label) }
                    banner = "تم التحقق من ${spec.displayName} (${label})"
                }
                loadLinksStatus(force = true)
            }
        }
    }

    var oauthState by mutableStateOf<OAuthUiState?>(null)
    var oauthServiceId by mutableStateOf<String?>(null)

    fun clearOAuthState() { oauthState = null; oauthServiceId = null }

    private fun openBrowserUrl(url: String) {
        runCatching {
            appContext.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private var pendingGoogleSpec: LinkServiceSpec? = null
    private val googleSilentTried = mutableSetOf<String>()

    /**
     * Browser OAuth / device flow / Google AuthorizationClient only — no
     * personal token entry. [activityContext] و[launchGoogleResolution]
     * يلزمان لفتح واجهة موافقة Google من الشاشة.
     */
    fun startOAuth(
        spec: LinkServiceSpec,
        activityContext: Context = appContext,
        write: Boolean = false,
        launchGoogleResolution: ((PendingIntent) -> Unit)? = null
    ) {
        val oauth = HermesOAuthServices.byId(spec.id)
        if (oauth == null) { linksError = "الربط عبر المتصفح غير متاح لهذه الخدمة."; return }
        if (oauth.clientId.isBlank()) {
            oauthServiceId = spec.id
            oauthState = OAuthUiState.Error(
                "الربط غير مهيأ بعد لهذه الخدمة."
            )
            return
        }
        if (!installer.isInstalled) { linksError = "أكمل التثبيت أولاً قبل ربط الحساب."; return }
        oauthServiceId = spec.id
        oauthState = OAuthUiState.Waiting
        when (oauth.flowType) {
            OAuthFlowType.DEVICE -> scope.launch(Dispatchers.IO) {
                OAuthEngine.startDeviceFlow(oauth, write) { st -> onOAuthResult(spec, st) }
            }
            OAuthFlowType.PKCE_CUSTOM_SCHEME -> {
                val url = OAuthEngine.pkceAuthUrl(oauth, write)
                if (url == null) oauthState = OAuthUiState.Error("تعذّر بدء الربط عبر المتصفح.")
                else { oauthState = OAuthUiState.OpenBrowser(url); openBrowserUrl(url) }
            }
            OAuthFlowType.GOOGLE_AUTHORIZATION -> {
                pendingGoogleSpec = spec
                GoogleAuthorization.pendingWrite = write
                GoogleAuthorization.authorize(
                    activityContext, oauth, write,
                    onResolution = { pending ->
                        if (launchGoogleResolution != null) launchGoogleResolution(pending)
                        else {
                            pendingGoogleSpec = null
                            oauthState = OAuthUiState.Error("تعذّر فتح واجهة موافقة Google.")
                        }
                    },
                    emit = { st -> pendingGoogleSpec = null; onOAuthResult(spec, st) }
                )
            }
            OAuthFlowType.PKCE_LOOPBACK -> {
                val url = OAuthEngine.pkceAuthUrl(oauth, write)
                if (url == null) oauthState = OAuthUiState.Error("تعذّر بدء الربط عبر المتصفح.")
                else {
                    oauthState = OAuthUiState.OpenBrowser(url)
                    scope.launch(Dispatchers.IO) { OAuthEngine.awaitLoopback(oauth) { st -> onOAuthResult(spec, st) } }
                    openBrowserUrl(url)
                }
            }
        }
    }

    /** نتيجة واجهة موافقة Google (موافقة/رفض/إلغاء) من ActivityResultLauncher. */
    fun handleGoogleAuthIntent(data: Intent?, resultCode: Int) {
        val spec = pendingGoogleSpec ?: return
        pendingGoogleSpec = null
        if (resultCode != Activity.RESULT_OK && data == null) {
            oauthState = OAuthUiState.Error("أُلغي ربط Google قبل إتمام الموافقة.")
            return
        }
        oauthState = OAuthUiState.Waiting
        GoogleAuthorization.handleIntent(appContext, data) { st -> onOAuthResult(spec, st) }
    }

    fun onGoogleLaunchFailed() {
        pendingGoogleSpec = null
        oauthState = OAuthUiState.Error("تعذّر فتح واجهة موافقة Google على هذا الجهاز.")
    }

    fun handleOAuthRedirect(uri: Uri) {
        if (uri.scheme != "hermes" || uri.host != "oauth" || uri.pathSegments.size != 1) return
        val id = uri.pathSegments.firstOrNull() ?: return
        val spec = HermesLinksCatalog.byId(id) ?: return
        val oauth = HermesOAuthServices.byId(id) ?: return
        oauthServiceId = id
        oauthState = OAuthUiState.Waiting
        scope.launch(Dispatchers.IO) { OAuthEngine.handleRedirect(oauth, uri) { st -> onOAuthResult(spec, st) } }
    }

    private fun onOAuthResult(spec: LinkServiceSpec, st: OAuthUiState) {
        if (st is OAuthUiState.Success) {
            val oauth = HermesOAuthServices.byId(spec.id)
            scope.launch {
                oauthState = null; oauthServiceId = null
                banner = if (oauth?.flowType == OAuthFlowType.GOOGLE_AUTHORIZATION)
                    "تم تفويض Google — جارٍ التحقق من ${spec.displayName}…"
                else "تم الربط عبر المتصفح — جارٍ التحقق من ${spec.displayName}…"
                connectLink(spec, st.accessToken, st.refreshToken,
                    st.expiresInSec, st.writeGranted, st.scopes)
            }
        } else {
            scope.launch { oauthState = st }
        }
    }

    fun disconnectLink(spec: LinkServiceSpec, accountId: String? = null) {
        if (!spec.available) return
        if (debugLinksSeeded) {
            setLinkState(spec) {
                LinkConnectionState(status = LinkStatus.DISCONNECTED,
                    mcpInstallStatus = McpInstallStatus.NONE)
            }
            linkAccounts[spec.id] = emptyList()
            return
        }
        val target = accountId?.let { id ->
            TokenVault.accounts(appContext, spec.id).firstOrNull { it.id == id }
        } ?: TokenVault.activeAccount(appContext, spec.id)
        if (target == null) { loadLinksStatus(force = true); return }
        linksBusyId = spec.id
        linksError = null
        scope.launch(Dispatchers.IO) {
            val oauth = HermesOAuthServices.byId(spec.id)
            var revoked = false
            if (oauth != null && oauth.flowType != OAuthFlowType.GOOGLE_AUTHORIZATION) {
                revoked = OAuthEngine.revoke(oauth, target.accessToken)
            }
            if (oauth?.flowType == OAuthFlowType.GOOGLE_AUTHORIZATION) {
                GoogleAuthorization.clearToken(appContext, target.accessToken)
                googleSilentTried.remove(spec.id)
            }
            TokenVault.removeAccount(appContext, spec.id, target.id)
            runCatching {
                val dir = File(installer.rootfsDir, "root/.hermes")
                if (dir.exists()) {
                    val f = File(dir, "broker-token"); val tmp = File(dir, "broker-token.tmp")
                    tmp.delete(); tmp.writeText(TokenVault.rotateBrokerSecret(appContext))
                    runCatching { android.system.Os.chmod(tmp.absolutePath, 0x180) }
                    if (!tmp.renameTo(f)) tmp.delete()
                }
            }
            withContext(Dispatchers.Main) {
                linksBusyId = null
                loadLinksStatus(force = true)
                banner = if (revoked)
                    "فُصل ${target.label} وأُلغي وصوله."
                else
                    "فُصل ${target.label}. لم يتأكد إلغاء الوصول لدى الخدمة."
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
                    ?: "نُفّذ الإجراء"
                loadHermesData()
            }
        }
    }

    fun cronAdd(name: String, schedule: String) {
        if (!installer.isInstalled) { banner = "التثبيت لم يكتمل بعد."; return }
        scope.launch(Dispatchers.IO) {
            val result = try {
                runner.runShellCapture("hermes cron create ${shq(schedule)} ${shq(name)} 2>&1 | tail -5")
            } catch (e: Exception) { null }
            scope.launch {
                banner = result?.output?.lines()?.lastOrNull { it.isNotBlank() }
                    ?: "أُنشئت المهمة المجدولة"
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

    fun checkForUpdate(silent: Boolean = false) {
        if (updateBusy) return
        if (silent) {
            val now = System.currentTimeMillis()
            if (now - Prefs.lastSilentUpdateCheck(appContext) < 6 * 60 * 60 * 1000L) return
            Prefs.setLastSilentUpdateCheck(appContext, now)
        }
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
                    } else "أحدث إصدار مثبت. $appVersionText"
                    if (info != null) {
                        banner = "تحديث متاح: ${info.versionName}. جارٍ التنزيل…"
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
                    if (!silent) updateStatus = "تعذّر فحص التحديث. أعد المحاولة."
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
                        updateStatus = if (progress >= 0f) {
                            "تنزيل التحديث: ${(progress * 100).toInt()}%"
                        } else "جارٍ تنزيل التحديث…"
                    }
                }
                withContext(Dispatchers.Main) {
                    updateStatus = "اكتمل التنزيل — أكّد التثبيت في شاشة النظام."
                    updater.installApk(file)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    updateStatus = "تعذّر تنزيل التحديث. أعد المحاولة."
                }
            } finally {
                withContext(Dispatchers.Main) { updateBusy = false }
            }
        }
    }

    fun updateScripts() {
        if (updateBusy) return
        updateBusy = true
        updateStatus = "جارٍ استعادة السكربتات المضمّنة…"
        scope.launch(Dispatchers.IO) {
            val report = try { updater.updateScripts() }
            catch (e: Exception) { "تعذّر تحديث السكربتات. أعد المحاولة." }
            withContext(Dispatchers.Main) {
                updateStatus = report
                updateBusy = false
            }
        }
    }

    fun emergencyStop() {
        emergencyHalted = true
        queuedPrompt = null; queuedPromptText = null; queuedAttachments = emptyList()
        stopChat()
        chatBusy = false
        stopGateway()
        stopNextJs()
        previewCard = null
        previewOpen = false
        TerminalManager.stopAll()
        serviceIntent(HermesForegroundService.ACTION_STOP_SERVICE)
        serviceState = RunState.STOPPED
        banner = "أُوقف كل شيء. لن يُعاد التشغيل تلقائياً حتى تضغط «تشغيل»."
        refreshStatus()
    }
}