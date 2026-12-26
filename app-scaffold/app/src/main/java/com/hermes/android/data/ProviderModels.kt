package com.hermes.android.data

import android.content.Context
import android.system.Os
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * كتالوج مزوّدي Hermes وإعدادهم من الواجهة بدون طرفية.
 *
 * القائمة منقولة حرفياً (نفس الأسماء ونفس الترتيب) من بطاقة
 * «النموذج والأدوات» في ui/Screens.kt: ‏41 مزوّداً أصيلاً + Custom.
 * لا يُحذف أي مزوّد؛ من لا يقبل مفتاح API (OAuth/سحابة) يبقى قابلاً
 * للاختيار وحفظ النموذج، مع شرح عربي في الواجهة.
 *
 * الكتابة:
 * - المفتاح -> ~/.hermes/.env داخل rootfs
 *   (filesDir/ubuntu-rootfs/root/.hermes/.env) بصلاحية 600،
 *   مع الحفاظ على بقية الأسطر (API_SERVER_* وغيرها).
 * - المزوّد/النموذج(/Base URL المعدَّل) -> ~/.hermes/config.yaml
 *   تحت مفتاح model: فقط، مع الحفاظ على بقية الملف كما هو.
 * المفتاح لا يُكتب في config.yaml ولا يُسجَّل في أي Log.
 */

/** طريقة مصادقة المزوّد. */
enum class ProviderAuth {
    /** مفتاح API يُدخل من الواجهة ويُحفظ في .env. */
    API_KEY,

    /** تسجيل دخول OAuth (لا مفتاح API). */
    OAUTH,

    /** بيانات اعتماد سحابية (ADC/AWS) لا مفتاح واحد. */
    CLOUD,

    /** خادم محلي؛ المفتاح اختياري. */
    LOCAL,

    /** نقطة OpenAI-compatible يعرّفها المستخدم (Base URL + مفتاح اختياري). */
    CUSTOM
}

/** كيف يُرسل المفتاح عند اكتشاف النماذج GET {baseUrl}/models. */
enum class ApiKeyHeaderStyle { BEARER, ANTHROPIC, AZURE_API_KEY }

data class HermesProvider(
    /** معرّف يُكتب في config.yaml تحت model.provider. */
    val id: String,
    /** الاسم المعروض؛ يطابق ما يحفظه Prefs/state.provider حالياً. */
    val displayName: String,
    val auth: ProviderAuth,
    /** اسم المتغير في ~/.hermes/.env، أو null إن لم يقبل مفتاحاً. */
    val envKey: String?,
    /** Base URL الافتراضي المتوافق مع OpenAI لاكتشاف النماذج، قابل للتحرير في الواجهة. */
    val defaultBaseUrl: String?,
    val headerStyle: ApiKeyHeaderStyle = ApiKeyHeaderStyle.BEARER,
    /** ملاحظة عربية قصيرة تظهر تحت المزوّد عند الحاجة. */
    val noteAr: String? = null
) {
    val isCustom: Boolean get() = auth == ProviderAuth.CUSTOM
    val acceptsApiKey: Boolean get() = envKey != null
    val keyRequired: Boolean get() = auth == ProviderAuth.API_KEY
}

object HermesProviders {

    private fun apiKey(
        id: String, name: String, envKey: String, baseUrl: String?,
        noteAr: String? = null,
        headerStyle: ApiKeyHeaderStyle = ApiKeyHeaderStyle.BEARER
    ) = HermesProvider(id, name, ProviderAuth.API_KEY, envKey, baseUrl, headerStyle, noteAr)

    private fun oauth(id: String, name: String) = HermesProvider(
        id, name, ProviderAuth.OAUTH, null, null,
        noteAr = "هذا المزوّد يعتمد تسجيل دخول OAuth لا مفتاح API. " +
            "يمكنك اختيار النموذج وحفظه هنا، ويُكمل Hermes تسجيل الدخول عند أول استخدام."
    )

    /** الـ41 مزوّداً الأصليين بنفس أسماء وترتيب Screens.kt. */
    val native: List<HermesProvider> = listOf(
        oauth("nous-portal", "Nous Portal"),
        oauth("openai-codex", "OpenAI Codex"),
        apiKey(
            "anthropic", "Anthropic", "ANTHROPIC_API_KEY",
            "https://api.anthropic.com/v1",
            headerStyle = ApiKeyHeaderStyle.ANTHROPIC
        ),
        apiKey("openrouter", "OpenRouter", "OPENROUTER_API_KEY", "https://openrouter.ai/api/v1"),
        apiKey(
            "ramp-router", "Ramp Router", "RAMP_API_KEY", null,
            noteAr = "أدخل Base URL الخاص بحسابك لاكتشاف النماذج، أو اكتب النموذج يدوياً."
        ),
        apiKey("fireworks", "Fireworks AI", "FIREWORKS_API_KEY", "https://api.fireworks.ai/inference/v1"),
        apiKey("novita", "NovitaAI", "NOVITA_API_KEY", "https://api.novita.ai/openai/v1"),
        apiKey("ai-gateway", "AI Gateway", "AI_GATEWAY_API_KEY", "https://ai-gateway.vercel.sh/v1"),
        apiKey("zai", "z.ai / GLM", "ZAI_API_KEY", "https://api.z.ai/api/paas/v4"),
        apiKey("kimi", "Kimi / Moonshot", "MOONSHOT_API_KEY", "https://api.moonshot.ai/v1"),
        apiKey(
            "kimi-china", "Kimi / Moonshot (China)", "MOONSHOT_API_KEY",
            "https://api.moonshot.cn/v1",
            noteAr = "يشارك متغير المفتاح نفسه مع Kimi / Moonshot؛ آخر مفتاح محفوظ هو المعتمد."
        ),
        apiKey("arcee", "Arcee AI", "ARCEE_API_KEY", "https://api.arcee.ai/api/v1"),
        apiKey("gmi-cloud", "GMI Cloud", "GMI_API_KEY", "https://api.gmi-serving.com/v1"),
        apiKey(
            "nebius", "Nebius Token Factory", "NEBIUS_API_KEY",
            "https://api.tokenfactory.nebius.com/v1"
        ),
        apiKey(
            "actual-computer", "Actual Computer", "ACTUAL_API_KEY", null,
            noteAr = "أدخل Base URL الخاص بحسابك لاكتشاف النماذج، أو اكتب النموذج يدوياً."
        ),
        apiKey("minimax", "MiniMax", "MINIMAX_API_KEY", "https://api.minimax.io/v1"),
        apiKey(
            "minimax-china", "MiniMax China", "MINIMAX_API_KEY",
            "https://api.minimaxi.com/v1",
            noteAr = "يشارك متغير المفتاح نفسه مع MiniMax؛ آخر مفتاح محفوظ هو المعتمد."
        ),
        apiKey("xai", "xAI (Grok)", "XAI_API_KEY", "https://api.x.ai/v1"),
        oauth("xai-oauth", "xAI Grok OAuth"),
        apiKey(
            "qwen-cloud", "Qwen Cloud", "DASHSCOPE_API_KEY",
            "https://dashscope-intl.aliyuncs.com/compatible-mode/v1"
        ),
        apiKey(
            "alibaba-coding-plan", "Alibaba Coding Plan", "DASHSCOPE_API_KEY",
            "https://coding-intl.dashscope.aliyuncs.com/v1"
        ),
        apiKey(
            "alibaba-token-plan", "Alibaba Token Plan", "DASHSCOPE_API_KEY",
            "https://dashscope-intl.aliyuncs.com/compatible-mode/v1"
        ),
        apiKey("kilo-code", "Kilo Code", "KILO_API_KEY", "https://api.kilo.ai/api/gateway"),
        apiKey("xiaomi-mimo", "Xiaomi MiMo", "MIMO_API_KEY", "https://api.xiaomimimo.com/v1"),
        apiKey(
            "tencent-tokenhub", "Tencent TokenHub", "TENCENT_API_KEY", null,
            noteAr = "أدخل Base URL الخاص بحسابك لاكتشاف النماذج، أو اكتب النموذج يدوياً."
        ),
        apiKey(
            "tencent-tokenplan", "Tencent TokenPlan", "TENCENT_API_KEY", null,
            noteAr = "أدخل Base URL الخاص بحسابك لاكتشاف النماذج، أو اكتب النموذج يدوياً."
        ),
        apiKey("opencode-zen", "OpenCode Zen", "OPENCODE_API_KEY", "https://opencode.ai/zen/v1"),
        apiKey(
            "commandcode", "CommandCode", "COMMANDCODE_API_KEY", null,
            noteAr = "أدخل Base URL الخاص بحسابك لاكتشاف النماذج، أو اكتب النموذج يدوياً."
        ),
        apiKey("opencode-go", "OpenCode Go", "OPENCODE_API_KEY", "https://opencode.ai/zen/go/v1"),
        apiKey("deepseek", "DeepSeek", "DEEPSEEK_API_KEY", "https://api.deepseek.com/v1"),
        apiKey("huggingface", "Hugging Face", "HF_TOKEN", "https://router.huggingface.co/v1"),
        apiKey(
            "gemini", "Google Gemini", "GEMINI_API_KEY",
            "https://generativelanguage.googleapis.com/v1beta/openai"
        ),
        HermesProvider(
            "vertex-ai", "Google Vertex AI", ProviderAuth.CLOUD, null, null,
            noteAr = "Vertex AI يعتمد بيانات اعتماد Google Cloud (مشروع/منطقة/ADC) لا مفتاح API واحداً. " +
                "يمكنك حفظ النموذج هنا، وتُضبط بيانات الاعتماد في بيئة Hermes."
        ),
        apiKey("openai", "OpenAI API", "OPENAI_API_KEY", "https://api.openai.com/v1"),
        apiKey(
            "azure-ai-foundry", "Azure AI Foundry", "AZURE_API_KEY", null,
            noteAr = "أدخل Endpoint مورد Azure الخاص بك، مثال: " +
                "https://<resource>.openai.azure.com/openai/v1",
            headerStyle = ApiKeyHeaderStyle.AZURE_API_KEY
        ),
        HermesProvider(
            "aws-bedrock", "AWS Bedrock", ProviderAuth.CLOUD, null, null,
            noteAr = "Bedrock يعتمد بيانات اعتماد AWS (Access Key/Secret/Region) لا مفتاح API واحداً. " +
                "يمكنك حفظ النموذج هنا، وتُضبط بيانات الاعتماد في بيئة Hermes."
        ),
        apiKey("nvidia", "NVIDIA Build", "NVIDIA_API_KEY", "https://integrate.api.nvidia.com/v1"),
        apiKey("ollama-cloud", "Ollama Cloud", "OLLAMA_API_KEY", "https://ollama.com/v1"),
        oauth("minimax-oauth", "MiniMax OAuth"),
        apiKey("stepfun", "StepFun", "STEPFUN_API_KEY", "https://api.stepfun.ai/v1"),
        HermesProvider(
            "lm-studio", "LM Studio", ProviderAuth.LOCAL,
            "LM_STUDIO_API_KEY", "http://127.0.0.1:1234/v1",
            noteAr = "المفتاح اختياري. ‏127.0.0.1 تعني الهاتف نفسه؛ إن كان LM Studio على جهاز آخر " +
                "فاستخدم عنوانه، ولاحظ أن HTTP غير المشفّر مسموح حالياً لـloopback فقط."
        )
    )

    val custom: HermesProvider = HermesProvider(
        "custom", "Custom", ProviderAuth.CUSTOM,
        "CUSTOM_API_KEY", null,
        noteAr = "أي نقطة OpenAI-compatible: أدخل Base URL (مثال https://example.com/v1) " +
            "ومفتاحاً إن طلبته النقطة، ثم اكتشف النماذج أو اكتب النموذج يدوياً."
    )

    /** 41 أصيلاً + Custom = 42، بنفس ترتيب الواجهة الحالية. */
    val all: List<HermesProvider> = native + custom

    init {
        require(native.size == 41) { "عدد المزوّدين الأصليين يجب أن يكون 41، الحالي ${native.size}" }
        require(all.size == 42) { "المجموع يجب أن يكون 42 (41 + Custom)" }
        require(all.map { it.displayName }.distinct().size == all.size) { "أسماء مزوّدين مكررة" }
    }

    /** بحث بالاسم المعروض (ما يحفظه Prefs) أو بالمعرّف. */
    fun byDisplayName(name: String): HermesProvider? =
        all.firstOrNull { it.displayName == name } ?: all.firstOrNull { it.id == name }
}

/** خطأ برسالة عربية جاهزة للعرض؛ لا يحمل المفتاح أبداً. */
class ProviderException(message: String) : Exception(message)

/** ما هو محفوظ فعلياً في config.yaml تحت model:. */
data class SavedProviderSelection(
    val providerId: String?,
    val model: String?,
    val baseUrl: String?
)

/**
 * قراءة/كتابة إعداد المزوّد داخل rootfs مباشرة (بدون طرفية وبدون PRoot):
 * نفس مسار HermesData/HermesApiClient:
 * filesDir/ubuntu-rootfs/root/.hermes/{.env,config.yaml}
 *
 * الحفظ قبل تثبيت Ubuntu مسموح: يُنشأ المجلد وتبقى الملفات بعد استخراج
 * rootfs (install-hermes.sh لا يمس إلا API_SERVER_* في .env).
 */
class ProviderConfigStore(private val context: Context) {

    private val hermesDir = File(context.filesDir, "ubuntu-rootfs/root/.hermes")
    private val envFile get() = File(hermesDir, ".env")
    private val configFile get() = File(hermesDir, "config.yaml")

    val isRootfsInstalled: Boolean
        get() = File(context.filesDir, "ubuntu-rootfs/.hermes-installed").exists()

    /** هل يوجد مفتاح محفوظ غير فارغ لهذا المتغير؟ (لا تُعاد قيمته للواجهة.) */
    suspend fun hasSavedKey(envKey: String?): Boolean = withContext(Dispatchers.IO) {
        if (envKey.isNullOrBlank() || !envFile.exists()) return@withContext false
        try {
            envFile.readLines().any { line ->
                val t = line.trim()
                (t.startsWith("$envKey=") || t.startsWith("export $envKey=")) &&
                    t.substringAfter('=', "").trim().trim('"', '\'').isNotEmpty()
            }
        } catch (_: Exception) {
            false
        }
    }

    /** يقرأ model.provider/default/base_url من config.yaml إن وجدت. */
    suspend fun readSavedSelection(): SavedProviderSelection = withContext(Dispatchers.IO) {
        if (!configFile.exists()) return@withContext SavedProviderSelection(null, null, null)
        val lines = try { configFile.readLines() } catch (_: Exception) { emptyList() }
        val block = modelBlockRange(lines) ?: return@withContext SavedProviderSelection(null, null, null)
        fun value(key: String): String? = lines.subList(block.first, block.last + 1)
            .firstOrNull { it.trimStart().startsWith("$key:") }
            ?.substringAfter(':')?.trim()?.trim('"', '\'')?.takeIf { it.isNotEmpty() }
        SavedProviderSelection(value("provider"), value("default"), value("base_url"))
    }

    /**
     * يحفظ الاختيار كاملاً.
     *
     * @param apiKey مفتاح جديد للكتابة في .env، أو null للإبقاء على المحفوظ
     *   (أو لأن المزوّد لا يقبل مفتاحاً). لا تُمرَّر قيمة فارغة لحذف مفتاح؛
     *   الحذف عبر [removeKey].
     * @param baseUrlOverride Base URL يُكتب في config فقط إن عدّله المستخدم
     *   عن الافتراضي أو كان المزوّد Custom/بلا افتراضي؛ null يعني حذف
     *   model.base_url القديم حتى لا يبقى عنوان مزوّد سابق.
     */
    suspend fun save(
        provider: HermesProvider,
        apiKey: String?,
        model: String,
        baseUrlOverride: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanModel = model.trim()
            requireClean(cleanModel, "النموذج")
            if (cleanModel.isEmpty()) throw ProviderException("اختر نموذجاً من القائمة أو اكتبه يدوياً أولاً.")
            val cleanBase = baseUrlOverride?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
            if (cleanBase != null) {
                requireClean(cleanBase, "Base URL")
                validateBaseUrl(cleanBase)
            }
            if (provider.isCustom && cleanBase == null) {
                throw ProviderException("المزوّد Custom يحتاج Base URL، مثال: https://example.com/v1")
            }
            val cleanKey = apiKey?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanKey != null) {
                requireClean(cleanKey, "مفتاح API")
                if (provider.envKey == null) {
                    throw ProviderException("هذا المزوّد لا يقبل مفتاح API.")
                }
            }

            hermesDir.mkdirs()
            chmodBestEffort(hermesDir, 0x1C0) // 700

            // المفتاح أولاً في .env، ثم المزوّد/النموذج في config.yaml.
            if (cleanKey != null && provider.envKey != null) {
                writeEnvKey(provider.envKey, cleanKey)
            }
            writeConfigModel(provider.id, cleanModel, cleanBase)
            Result.success(Unit)
        } catch (e: ProviderException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(ProviderException("تعذّر الحفظ داخل Ubuntu: ${e.message ?: "خطأ غير معروف"}"))
        }
    }

    /** يحذف مفتاح مزوّد من .env مع الحفاظ على بقية الأسطر. */
    suspend fun removeKey(envKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (envFile.exists()) {
                val kept = envFile.readLines().filterNot { line ->
                    val t = line.trim()
                    t.startsWith("$envKey=") || t.startsWith("export $envKey=")
                }
                writeSecure(envFile, kept.joinToString("\n").let {
                    if (it.isEmpty()) "" else it + "\n"
                })
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(ProviderException("تعذّر حذف المفتاح: ${e.message ?: "خطأ غير معروف"}"))
        }
    }

    // ---- .env ----

    private fun writeEnvKey(envKey: String, value: String) {
        val lines = if (envFile.exists()) envFile.readLines().toMutableList() else mutableListOf()
        val rendered = "$envKey=${envValue(value)}"
        var replaced = false
        val out = mutableListOf<String>()
        for (line in lines) {
            val t = line.trim()
            if (t.startsWith("$envKey=") || t.startsWith("export $envKey=")) {
                if (!replaced) {
                    out.add(rendered)
                    replaced = true
                }
                // تُحذف أي نسخ مكررة لاحقة لنفس المتغير.
            } else {
                out.add(line)
            }
        }
        if (!replaced) out.add(rendered)
        writeSecure(envFile, out.joinToString("\n") + "\n")
    }

    /** قيمة .env: خام إن كانت آمنة، وإلا بين علامتي اقتباس مفردتين. */
    private fun envValue(value: String): String =
        if (value.all { it.isLetterOrDigit() || it in "._-+/@:=" }) value
        else "'" + value.replace("'", "'\\''") + "'"

    // ---- config.yaml ----

    /**
     * دمج محافظ بسطور YAML (لا مكتبة YAML في المشروع): يلمس فقط كتلة
     * model: العليا ومفاتيح default/provider/base_url داخلها، ويحفظ
     * كل ما عداها حرفياً (تعليقات، fallback، أدوات، MCP...).
     */
    private fun writeConfigModel(providerId: String, model: String, baseUrl: String?) {
        val lines = if (configFile.exists()) configFile.readLines().toMutableList() else mutableListOf()
        // مسافة أبناء model: الحالية (غالباً مسافتان) حتى لا تختلط مستويات YAML.
        val existingBlock = modelBlockRange(lines)
        val indent = existingBlock?.let { block ->
            lines.subList(block.first, block.last + 1)
                .firstOrNull { it.isNotBlank() && !it.trimStart().startsWith("#") }
                ?.takeWhile { it == ' ' }?.takeIf { it.isNotEmpty() }
        } ?: "  "
        val entries = mutableListOf(
            "$indent" + "default: ${yamlScalar(model)}",
            "$indent" + "provider: $providerId"
        )
        if (baseUrl != null) entries.add("$indent" + "base_url: ${yamlScalar(baseUrl)}")

        val headerIndex = lines.indexOfFirst { it.trimEnd() == "model:" || it.startsWith("model:") && !it.startsWith(" ") && !it.startsWith("\t") }
        val out: MutableList<String> = when {
            headerIndex < 0 -> {
                val copy = lines.toMutableList()
                if (copy.isNotEmpty() && copy.last().isNotBlank()) copy.add("")
                copy.add("model:")
                copy.addAll(entries)
                copy
            }
            lines[headerIndex].trim() != "model:" -> {
                // model: <قيمة مفردة> -> تتحول إلى كتلة، وبقية الملف كما هو.
                val copy = lines.toMutableList()
                copy[headerIndex] = "model:"
                copy.addAll(headerIndex + 1, entries)
                copy
            }
            else -> {
                val block = modelBlockRange(lines)!!
                val keptChildren = lines.subList(block.first, block.last + 1).filter { line ->
                    val t = line.trimStart()
                    !(t.startsWith("default:") || t.startsWith("provider:") || t.startsWith("base_url:"))
                }
                val copy = mutableListOf<String>()
                copy.addAll(lines.subList(0, headerIndex + 1))
                copy.addAll(entries)
                copy.addAll(keptChildren)
                if (block.last + 1 < lines.size) copy.addAll(lines.subList(block.last + 1, lines.size))
                copy
            }
        }
        writeSecure(configFile, out.joinToString("\n") + "\n")
    }

    /** مدى أسطر أبناء كتلة model: (المسافة البادئة/الفراغ/التعليق)، أو null. */
    private fun modelBlockRange(lines: List<String>): IntRange? {
        val header = lines.indexOfFirst { it.trim() == "model:" && !it.startsWith(" ") && !it.startsWith("\t") }
        if (header < 0) return null
        var end = header
        for (i in header + 1 until lines.size) {
            val line = lines[i]
            if (line.isBlank() || line.trimStart().startsWith("#") ||
                line.startsWith(" ") || line.startsWith("\t")
            ) {
                end = i
            } else break
        }
        return if (end > header) (header + 1)..end else (header + 1)..header
    }

    /** قيمة YAML مفردة مقتبسة بأمان (أسماء النماذج قد تحوي : أو /). */
    private fun yamlScalar(value: String): String =
        "'" + value.replace("'", "''") + "'"

    // ---- كتابة آمنة ----

    /**
     * كتابة ذرية تقريباً: ملف مؤقت في نفس المجلد بصلاحية 600 ثم rename.
     * لا نسخة احتياطية، حتى لا تتضاعف نسخ المفتاح على القرص.
     */
    private fun writeSecure(target: File, content: String) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, target.name + ".tmp-" + System.nanoTime())
        try {
            tmp.writeText(content, Charsets.UTF_8)
            chmodBestEffort(tmp, 0x180) // 600
            if (!tmp.renameTo(target)) {
                // بعض أنظمة الملفات ترفض rename فوق ملف موجود.
                target.writeText(content, Charsets.UTF_8)
                tmp.delete()
            }
            chmodBestEffort(target, 0x180) // 600
        } finally {
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun chmodBestEffort(file: File, mode: Int) {
        try { Os.chmod(file.absolutePath, mode) } catch (_: Exception) { /* أفضل جهد */ }
    }

    private fun requireClean(value: String, label: String) {
        if (value.any { it == '\n' || it == '\r' || it.code == 0 }) {
            throw ProviderException("$label يحوي أسطراً أو رموزاً غير صالحة؛ الصقه كسطر واحد.")
        }
    }

    private fun validateBaseUrl(baseUrl: String) {
        val url = try { URL(baseUrl) } catch (_: Exception) {
            throw ProviderException("Base URL غير صالح: اكتبه كاملاً، مثال https://example.com/v1")
        }
        if (url.protocol != "https" && url.protocol != "http") {
            throw ProviderException("Base URL يجب أن يبدأ بـ https:// (أو http:// لخادم محلي).")
        }
        if (url.host.isNullOrBlank()) {
            throw ProviderException("Base URL بلا اسم مضيف؛ راجعه ثم حاول مجدداً.")
        }
    }
}

/**
 * اكتشاف النماذج تلقائياً: GET {baseUrl}/models بمفتاح Bearer
 * (أو ترويسة المزوّد الخاصة) عبر HttpURLConnection فقط، كنمط
 * HermesApiClient. المفتاح يُرسل للمضيف الذي كتبه المستخدم فقط
 * ولا يُسجَّل ولا يظهر في رسائل الخطأ.
 */
object ModelDiscovery {

    suspend fun fetchModels(
        baseUrl: String,
        apiKey: String?,
        headerStyle: ApiKeyHeaderStyle = ApiKeyHeaderStyle.BEARER
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(baseUrl)
            ?: return@withContext Result.failure(
                ProviderException("أدخل Base URL صالحاً أولاً، مثال: https://example.com/v1")
            )
        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$base/models").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "HermesAndroid")
                val key = apiKey?.trim()?.takeIf { it.isNotEmpty() }
                if (key != null) {
                    when (headerStyle) {
                        ApiKeyHeaderStyle.BEARER ->
                            setRequestProperty("Authorization", "Bearer $key")
                        ApiKeyHeaderStyle.ANTHROPIC -> {
                            setRequestProperty("x-api-key", key)
                            setRequestProperty("anthropic-version", "2023-06-01")
                        }
                        ApiKeyHeaderStyle.AZURE_API_KEY ->
                            setRequestProperty("api-key", key)
                    }
                }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                // لا نعرض جسم الخطأ: قد يعكس بيانات لا حاجة لها في الواجهة.
                return@withContext Result.failure(ProviderException(httpErrorAr(code)))
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val models = parseModels(body)
            if (models.isEmpty()) {
                Result.failure(
                    ProviderException(
                        "ردّت النقطة لكن بلا نماذج في القائمة. جرّب Base URL آخر أو اكتب النموذج يدوياً."
                    )
                )
            } else {
                Result.success(models)
            }
        } catch (e: SocketTimeoutException) {
            Result.failure(ProviderException("انتهت مهلة الاتصال بالمزوّد. تحقق من الشبكة وحاول مجدداً، أو اكتب النموذج يدوياً."))
        } catch (e: UnknownHostException) {
            Result.failure(ProviderException("تعذّر الوصول إلى مضيف المزوّد. راجع Base URL واتصال الإنترنت."))
        } catch (e: SSLException) {
            Result.failure(ProviderException("فشل اتصال HTTPS بالمزوّد (شهادة/تشفير). راجع Base URL."))
        } catch (e: IOException) {
            val msg = e.message ?: ""
            if (msg.contains("cleartext", ignoreCase = true)) {
                Result.failure(
                    ProviderException(
                        "HTTP غير المشفّر مسموح لـ127.0.0.1/localhost فقط. استخدم https:// أو خادماً محلياً."
                    )
                )
            } else {
                Result.failure(ProviderException("تعذّر الاتصال بالمزوّد: ${msg.ifBlank { "خطأ شبكة" }}"))
            }
        } catch (e: Exception) {
            Result.failure(ProviderException("تعذّر اكتشاف النماذج: ${e.message ?: "خطأ غير معروف"}"))
        } finally {
            conn?.disconnect()
        }
    }

    /** ينظّف ما يلصقه المستخدم: يزيل /models أو /chat/completions من الذيل. */
    fun normalizeBaseUrl(raw: String): String? {
        var base = raw.trim().trimEnd('/')
        if (base.isEmpty()) return null
        for (suffix in listOf("/chat/completions", "/models")) {
            if (base.endsWith(suffix, ignoreCase = true)) {
                base = base.dropLast(suffix.length).trimEnd('/')
            }
        }
        val url = try { URL(base) } catch (_: Exception) { return null }
        if ((url.protocol != "https" && url.protocol != "http") || url.host.isNullOrBlank()) return null
        return base
    }

    private fun httpErrorAr(code: Int): String = when (code) {
        400 -> "رفض المزوّد الطلب (HTTP 400). راجع Base URL، أو اكتب النموذج يدوياً."
        401, 403 -> "المفتاح مرفوض (HTTP $code). تأكد أن مفتاح API صحيح وله صلاحية، ثم حاول مجدداً."
        404 -> "هذه النقطة لا تعرض قائمة نماذج (HTTP 404). راجع Base URL أو اكتب النموذج يدوياً."
        429 -> "تجاوزت حد الطلبات لدى المزوّد (HTTP 429). انتظر قليلاً ثم حاول مجدداً."
        in 500..599 -> "خطأ من خادم المزوّد (HTTP $code). حاول لاحقاً أو اكتب النموذج يدوياً."
        else -> "أعاد المزوّد HTTP $code عند طلب النماذج. راجع Base URL والمفتاح."
    }

    /** صيغة OpenAI: {"data":[{"id":...}]}، مع قبول {"models":[{"name"/"id"}]} ومصفوفة مباشرة. */
    private fun parseModels(body: String): List<String> {
        val ids = mutableListOf<String>()
        fun collect(array: JSONArray?) {
            if (array == null) return
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i)
                val id = item?.optString("id", "")?.takeIf { it.isNotBlank() }
                    ?: item?.optString("name", "")?.takeIf { it.isNotBlank() }
                    ?: (array.opt(i) as? String)?.takeIf { it.isNotBlank() }
                if (id != null) ids.add(id.removePrefix("models/"))
            }
        }
        val trimmed = body.trim()
        try {
            when {
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    collect(obj.optJSONArray("data"))
                    if (ids.isEmpty()) collect(obj.optJSONArray("models"))
                }
                trimmed.startsWith("[") -> collect(JSONArray(trimmed))
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return ids.distinct().sortedBy { it.lowercase() }
    }
}
