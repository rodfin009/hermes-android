// ===== ui/Reasoning.kt =====
package com.hermes.android.ui

import android.content.Context
import com.hermes.android.linux.ProotRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * مستويات التفكير لكل نموذج:
 * - تُجلب تلقائياً من طبقة Hermes عبر [ReasoningBridge] لكل مزوّد/نموذج.
 * - [ReasoningCatalog] بديل احتياطي فقط عند فشل الجلب.
 * - الاختيار يُكتب إلى Hermes reasoning_effort عبر طبقتنا، ولا نعدّل مصدر Hermes.
 *
 * None = لا تحكم، Toggle = تشغيل/إيقاف، Levels = مستويات متدرجة.
 */
sealed class ReasoningSpec {
    data object None : ReasoningSpec()
    data object Toggle : ReasoningSpec()
    data class Levels(val values: List<String>) : ReasoningSpec()

    val options: List<String>
        get() = when (this) {
            None -> emptyList()
            Toggle -> listOf("off", "on")
            is Levels -> values
        }

    val default: String
        get() = when (this) {
            None -> ""
            Toggle -> "on"
            is Levels -> if ("high" in values) "high" else values[values.size / 2]
        }
}

object ReasoningCatalog {
    fun labelOf(level: String): String = when (level) {
        "none" -> "بدون"
        "minimal" -> "أدنى"
        "low" -> "منخفض"
        "medium" -> "متوسط"
        "high" -> "عالٍ"
        "xhigh" -> "أقصى"
        "on" -> "تشغيل"
        "off" -> "إيقاف"
        else -> level
    }

    /** احتياطي فقط — المصدر الأساسي هو [ReasoningBridge.resolveSpec]. */
    fun specFor(model: String): ReasoningSpec {
        val m = model.lowercase().trim().substringAfterLast('/')
        if (m.isBlank()) return ReasoningSpec.None
        fun has(vararg s: String) = s.any { m.contains(it) }
        return when {
            has("codex") && has("max") -> ReasoningSpec.Levels(listOf("medium", "high", "xhigh"))
            has("codex") -> ReasoningSpec.Levels(listOf("low", "medium", "high"))
            Regex("gpt-5\\.[1-9]").containsMatchIn(m) ->
                ReasoningSpec.Levels(listOf("none", "low", "medium", "high"))
            has("gpt-5") -> ReasoningSpec.Levels(listOf("minimal", "low", "medium", "high"))
            Regex("(^|/)o[134]").containsMatchIn(m) ->
                ReasoningSpec.Levels(listOf("low", "medium", "high"))
            has("opus-4-5", "opus-4.5") -> ReasoningSpec.Levels(listOf("low", "medium", "high"))
            has("claude") -> ReasoningSpec.Toggle
            has("gemini-3") -> ReasoningSpec.Levels(listOf("low", "high"))
            has("gemini-2.5-pro", "gemini-2-5-pro") ->
                ReasoningSpec.Levels(listOf("low", "medium", "high"))
            has("gemini") -> ReasoningSpec.Toggle
            has("grok-4") -> ReasoningSpec.Levels(listOf("low", "high"))
            has("grok-3-mini") -> ReasoningSpec.Levels(listOf("low", "high"))
            has("deepseek-reasoner", "deepseek-r1", "-r1") -> ReasoningSpec.Toggle
            has("qwen3", "qwq", "qwen-plus", "qwen-max", "qwen-turbo") -> ReasoningSpec.Toggle
            has("k2-thinking", "kimi-k2-thinking") -> ReasoningSpec.Toggle
            has("glm-4") -> ReasoningSpec.Toggle
            has("magistral") -> ReasoningSpec.Toggle
            has("sonar-reasoning", "sonar-deep-research") -> ReasoningSpec.Toggle
            has("thinking", "reasoner", "reasoning") -> ReasoningSpec.Toggle
            else -> ReasoningSpec.None
        }
    }
}

/**
 * جسر التفكير مع Hermes:
 * - يقرأ قدرة reasoning_effort للنموذج من طبقة Hermes CLI/JSON دون تعديل مصدر Hermes.
 * - يكتب الاختيار إلى Hermes reasoning_effort عبر `hermes config set reasoning_effort`.
 * - يكتب أيضاً ملفاً احتياطياً في ~/.hermes/reasoning_effort تفهمه طبقتنا.
 */
object ReasoningBridge {
    private fun q(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    suspend fun resolveSpec(
        context: Context,
        providerId: String,
        model: String
    ): ReasoningSpec {
        fetchSpec(context, providerId, model)?.let { return it }
        return ReasoningCatalog.specFor(model)
    }

    private suspend fun fetchSpec(
        context: Context,
        providerId: String,
        model: String
    ): ReasoningSpec? = withContext(Dispatchers.IO) {
        if (model.isBlank()) return@withContext null
        val runner = ProotRunner(context)
        val commands = listOf(
            "hermes model info ${q(providerId)} ${q(model)} --json 2>/dev/null",
            "hermes models --provider ${q(providerId)} --json 2>/dev/null | grep -F ${q(model)} | head -1"
        )
        for (cmd in commands) {
            val raw = runCatching { runner.runShellCapture(cmd).output }.getOrNull().orEmpty()
            parseSpec(raw)?.let { return@withContext it }
        }
        null
    }

    private fun parseSpec(raw: String): ReasoningSpec? {
        if (raw.isBlank()) return null
        val start = raw.indexOf('{')
        if (start < 0) return null
        val obj = runCatching { JSONObject(raw.substring(start)) }.getOrNull() ?: return null

        val levels = obj.optJSONArray("reasoning_effort_levels")
            ?: obj.optJSONArray("reasoning_levels")
            ?: obj.optJSONArray("thinking_levels")
        if (levels != null) {
            val values = (0 until levels.length())
                .mapNotNull { i -> levels.optString(i).takeIf { it.isNotBlank() } }
            if (values.isNotEmpty()) return ReasoningSpec.Levels(values)
        }

        val effort = obj.optString("reasoning_effort")
            .ifBlank { obj.optString("reasoningEffort") }
            .ifBlank { obj.optString("thinking") }
        if (effort.isNotBlank()) {
            return when (effort.lowercase()) {
                "toggle", "on", "off", "true", "false" -> ReasoningSpec.Toggle
                "none" -> ReasoningSpec.None
                else -> ReasoningSpec.Levels(listOf("low", "medium", "high"))
            }
        }

        val supports = obj.optBoolean("supports_reasoning", false) ||
            obj.optBoolean("reasoning", false) ||
            obj.optBoolean("thinking", false)
        if (supports) return ReasoningSpec.Toggle
        return null
    }

    suspend fun applyToHermes(context: Context, level: String): Boolean =
        withContext(Dispatchers.IO) {
            if (level.isBlank()) return@withContext false
            val runner = ProotRunner(context)
            val effort = when (level) { "on" -> "medium"; "off" -> "none"; else -> level }
            val ok = runCatching {
                runner.runShellCapture(
                    "hermes config set agent.reasoning_effort ${q(effort)} 2>&1 | tail -2"
                ).exitCode == 0
            }.getOrDefault(false)
            // احتياطي طبقتنا: لا يعدّل مصدر Hermes.
            runCatching {
                runner.runShellCapture(
                    "mkdir -p /root/.hermes && printf %s ${q(level)} > /root/.hermes/reasoning_effort"
                )
            }
            ok
        }
}

/** تفضيلات واجهة فقط: تفكير لكل نموذج + ذاكرة اكتشاف المزوّد + حد الوكلاء. */
object UiPrefs {
    private const val FILE = "hermes_ui"
    private fun p(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun reasoning(c: Context, provider: String, model: String): String? =
        p(c).getString("reasoning_${provider}_$model", null)

    fun setReasoning(c: Context, provider: String, model: String, level: String) {
        p(c).edit().putString("reasoning_${provider}_$model", level).apply()
    }

    fun discovered(c: Context, provider: String): List<String> =
        (p(c).getStringSet("discovered_$provider", emptySet()) ?: emptySet()).sorted()

    fun putDiscovered(c: Context, provider: String, models: List<String>) {
        p(c).edit().putStringSet("discovered_$provider", models.toSet()).apply()
    }

    fun subagentLimit(c: Context): Float = p(c).getFloat("subagent_limit", 3f)
    fun setSubagentLimit(c: Context, v: Float) {
        p(c).edit().putFloat("subagent_limit", v).apply()
    }
}