package com.hermes.android.ui

import android.content.Context

/**
 * مستويات التفكير لكل نموذج: تُشتق من عائلة النموذج وتُستخدم للتحكم فقط.
 * لا يوجد كتالوج نماذج هنا: قائمة النماذج تأتي حصراً من اكتشاف المزوّد
 * المحدد (ModelDiscovery) أو ذاكرة اكتشافه، وإلا تُعرض حالة فارغة صادقة.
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

    fun specFor(model: String): ReasoningSpec {
        val m = model.lowercase().trim()
        if (m.isBlank()) return ReasoningSpec.None
        fun has(vararg s: String) = s.any { m.contains(it) }
        return when {
            has("codex") && has("max") -> ReasoningSpec.Levels(listOf("medium", "high", "xhigh"))
            has("codex") -> ReasoningSpec.Levels(listOf("low", "medium", "high"))
            Regex("gpt-5\\.[1-9]").containsMatchIn(m) -> ReasoningSpec.Levels(listOf("none", "low", "medium", "high"))
            has("gpt-5") -> ReasoningSpec.Levels(listOf("minimal", "low", "medium", "high"))
            Regex("(^|/)o[134]").containsMatchIn(m) -> ReasoningSpec.Levels(listOf("low", "medium", "high"))
            has("opus-4-5", "opus-4.5") -> ReasoningSpec.Levels(listOf("low", "medium", "high"))
            has("claude") -> ReasoningSpec.Toggle
            has("gemini-3") -> ReasoningSpec.Levels(listOf("low", "high"))
            has("gemini-2.5-pro", "gemini-2-5-pro") -> ReasoningSpec.Levels(listOf("low", "medium", "high"))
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