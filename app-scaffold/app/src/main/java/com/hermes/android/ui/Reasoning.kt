package com.hermes.android.ui

import android.content.Context

/**
 * مستويات التفكير لكل نموذج: تُشتق تلقائياً من عائلة النموذج (بدون مفتاح API)،
 * وتُدمج مع النماذج المكتشفة حياً cuando يتوفر اتصال محلي أو ذاكرة اكتشاف.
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

    /**اشتقاق صحيح لكل عائلة: بعضها تشغيل/إيقاف، بعضها low/high، بعضها حتى xhigh.*/
    fun specFor(model: String): ReasoningSpec {
        val m = model.lowercase().trim()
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

    /** كتالوج فوري يعمل قبل إدخال أي مفتاح؛ يُدمج مع المكتشف حياً لاحقاً. */
    fun modelsFor(providerId: String, displayName: String): List<String> {
        val k = (providerId + " " + displayName).lowercase()
        fun has(vararg s: String) = s.any { k.contains(it) }
        return when {
            has("openai", "azure") -> listOf(
                "gpt-5.2", "gpt-5.1", "gpt-5.1-codex-max", "gpt-5-mini",
                "gpt-4o", "gpt-4o-mini", "o3", "o4-mini"
            )
            has("anthropic", "claude") -> listOf(
                "claude-opus-4-5", "claude-sonnet-4-5", "claude-haiku-4-5",
                "claude-3-7-sonnet-latest", "claude-3-5-haiku-latest"
            )
            has("google", "gemini", "vertex") -> listOf(
                "gemini-3-pro-preview", "gemini-2.5-pro", "gemini-2.5-flash",
                "gemini-2.5-flash-lite"
            )
            has("xai", "grok") -> listOf("grok-4", "grok-4-fast", "grok-3-mini", "grok-3")
            has("deepseek") -> listOf("deepseek-chat", "deepseek-reasoner")
            has("qwen", "alibaba", "dashscope", "modelstudio") -> listOf(
                "qwen3-max", "qwen3-coder-plus", "qwen-plus", "qwq-plus"
            )
            has("moonshot", "kimi") -> listOf("kimi-k2-thinking", "kimi-k2-0905-preview", "moonshot-v1-128k")
            has("zhipu", "glm", "bigmodel") -> listOf("glm-4.7", "glm-4.6", "glm-4.5-air")
            has("mistral") -> listOf("magistral-medium-latest", "mistral-large-latest", "mistral-small-latest", "codestral-latest")
            has("perplexity") -> listOf("sonar-reasoning-pro", "sonar-pro", "sonar-deep-research", "sonar")
            has("groq") -> listOf("openai/gpt-oss-120b", "qwen/qwen3-32b", "llama-3.3-70b-versatile", "moonshotai/kimi-k2-instruct")
            has("openrouter") -> listOf(
                "openai/gpt-5.1", "anthropic/claude-sonnet-4-5", "google/gemini-2.5-pro",
                "x-ai/grok-4", "deepseek/deepseek-reasoner", "moonshotai/kimi-k2-thinking"
            )
            has("together") -> listOf("deepseek-ai/DeepSeek-R1", "Qwen/Qwen3-235B-A22B", "meta-llama/Llama-3.3-70B-Instruct-Turbo")
            has("fireworks") -> listOf("accounts/fireworks/models/deepseek-r1", "accounts/fireworks/models/qwen3-235b-a22b", "accounts/fireworks/models/llama-v3p3-70b-instruct")
            has("ollama") -> listOf("qwen3:8b", "deepseek-r1:8b", "llama3.2", "gemma3")
            has("lmstudio", "lm studio", "llamacpp", "llama.cpp", "local") -> listOf("local-model", "qwen3-8b", "deepseek-r1-distill-qwen-7b")
            has("cohere") -> listOf("command-a-03-2025", "command-r-plus", "command-r")
            else -> listOf(
                "gpt-4o", "claude-sonnet-4-5", "gemini-2.5-pro",
                "deepseek-chat", "llama-3.3-70b-instruct"
            )
        }
    }
}

/** تفضيلات واجهة فقط (لا يمس طبقة data): تفكير لكل نموذج + ذاكرة اكتشاف + حد الوكلاء. */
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