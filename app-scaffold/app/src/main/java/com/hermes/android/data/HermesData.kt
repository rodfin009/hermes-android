package com.hermes.android.data

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * قراءة/كتابة بيانات Hermes الحقيقية من rootfs مباشرة:
 * الذاكرة (~/.hermes/memories)، المهارات (~/.hermes/skills)،
 * مهام Cron (~/.hermes/cron/jobs.json إن وجد)، وبوابات المراسلة
 * من مفاتيح ~/.hermes/.env وconfig.yaml.
 */
class HermesData(private val context: Context) {

    private val hermesDir = File(context.filesDir, "ubuntu-rootfs/root/.hermes")
    val isInstalled: Boolean
        get() = File(context.filesDir, "ubuntu-rootfs/.hermes-installed").exists()

    // ---- الذاكرة ----
    private fun memoryFile(name: String): File {
        val inMemories = File(hermesDir, "memories/$name")
        val inRoot = File(hermesDir, name)
        return if (inMemories.exists() || !inRoot.exists()) inMemories else inRoot
    }

    fun readMemory(): String = readOrEmpty(memoryFile("MEMORY.md"))
    fun readUser(): String = readOrEmpty(memoryFile("USER.md"))

    fun saveMemory(memory: String, user: String) {
        val mem = memoryFile("MEMORY.md"); mem.parentFile?.mkdirs(); mem.writeText(memory)
        val usr = memoryFile("USER.md"); usr.parentFile?.mkdirs(); usr.writeText(user)
    }

    private fun readOrEmpty(f: File): String =
        if (f.exists()) f.readText() else ""

    // ---- المهارات ----
    data class Skill(val name: String, val description: String, val dir: File, val enabled: Boolean)

    fun readSkills(): List<Skill> {
        val root = File(hermesDir, "skills")
        if (!root.exists()) return emptyList()
        val out = mutableListOf<Skill>()
        root.walkTopDown().maxDepth(3)
            .filter { it.isFile && it.name == "SKILL.md" }
            .forEach { skillMd ->
                val text = try { skillMd.readText() } catch (_: Exception) { "" }
                val name = frontMatter(text, "name") ?: skillMd.parentFile?.name ?: "skill"
                val desc = frontMatter(text, "description") ?: firstLine(text)
                val dir = skillMd.parentFile ?: root
                out.add(Skill(name, desc.take(160), dir, !File(dir, ".disabled").exists()))
            }
        return out.sortedBy { it.name.lowercase() }
    }

    /** التبديل بعلامة .disabled داخل مجلد المهارة (اتفاق التطبيق). */
    fun setSkillEnabled(skill: Skill, enabled: Boolean) {
        val marker = File(skill.dir, ".disabled")
        if (enabled) marker.delete() else marker.writeText("disabled by Hermes Android\n")
    }

    private fun frontMatter(text: String, key: String): String? {
        if (!text.startsWith("---")) return null
        val end = text.indexOf("\n---", 3)
        if (end < 0) return null
        return text.substring(3, end).lines()
            .firstOrNull { it.trimStart().startsWith("$key:") }
            ?.substringAfter(':')?.trim()?.trim('"', '\'')
            ?.takeIf { it.isNotEmpty() }
    }

    private fun firstLine(text: String): String =
        text.lines().firstOrNull { it.isNotBlank() && !it.startsWith("#") }?.trim() ?: ""

    // ---- Cron ----
    data class CronJob(
        val id: String, val name: String, val schedule: String,
        val enabled: Boolean, val lastRun: String
    )

    /** يقرأ ~/.hermes/cron/jobs.json بصيغته الشائعة إن وجد؛ وإلا قائمة فارغة. */
    fun readCronJobs(): List<CronJob> {
        val candidates = listOf(
            File(hermesDir, "cron/jobs.json"),
            File(hermesDir, "cron.json"),
            File(hermesDir, "jobs.json")
        )
        val file = candidates.firstOrNull { it.exists() } ?: return emptyList()
        return try {
            val raw = file.readText().trim()
            val array: JSONArray = when {
                raw.startsWith("[") -> JSONArray(raw)
                raw.startsWith("{") -> {
                    val obj = JSONObject(raw)
                    obj.optJSONArray("jobs") ?: obj.optJSONArray("cron") ?: JSONArray()
                }
                else -> JSONArray()
            }
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                CronJob(
                    id = o.optString("id", i.toString()),
                    name = o.optString("name", o.optString("prompt", "مهمة")).take(80),
                    schedule = o.optString("schedule",
                        o.optString("cron", o.optString("expr", ""))),
                    enabled = o.optBoolean("enabled", true),
                    lastRun = o.optString("last_run", o.optString("lastRun", "لم يعمل بعد"))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // ---- بوابات المراسلة ----
    /** منصة مفعّلة إن وجد مفتاحها في .env أو ذكرها في config.yaml. */
    fun gatewayConfigured(platform: String): Boolean {
        val envKeys = mapOf(
            "Telegram" to "TELEGRAM_BOT_TOKEN",
            "Discord" to "DISCORD_BOT_TOKEN",
            "Slack" to "SLACK_BOT_TOKEN",
            "WhatsApp" to "WHATSAPP_",
            "Email" to "EMAIL_",
            "Matrix" to "MATRIX_",
            "ntfy" to "NTFY_",
            "Signal" to "SIGNAL_"
        )
        val key = envKeys[platform] ?: return false
        val env = File(hermesDir, ".env")
        if (env.exists() && env.readLines().any {
                it.startsWith(key) && it.substringAfter('=', "").isNotBlank()
            }) return true
        val config = File(hermesDir, "config.yaml")
        return config.exists() && config.readText()
            .contains(platform.lowercase(), ignoreCase = true)
    }

    // ---- قراءة مباشرة من ملفات rootfs (تسريع الإقلاع) ----
    // config.yaml و.env ملفات عادية داخل rootfs يقرأها أندرويد مباشرة؛
    // تشغيل `hermes config get`/Python عبر PRoot لكل قيمة كان يطلق
    // عملية Python كاملة تنافس إقلاع Gateway. الكتابة تبقى عبر Hermes.

    data class ConfigValues(
        val disabledToolsets: Set<String>?,
        val maxConcurrentChildren: Int?,
        val reasoningEffort: String?
    )

    /** يقرأ قيم الإقلاع من config.yaml؛ null لكل قيمة غائبة/غير مقروءة. */
    fun readConfigValues(): ConfigValues {
        val file = File(hermesDir, "config.yaml")
        if (!file.exists()) return ConfigValues(null, null, null)
        var section = ""
        var disabled: Set<String>? = null
        var maxChildren: Int? = null
        var effort: String? = null
        var inDisabledList = false
        val collected = mutableSetOf<String>()
        try {
            for (raw in file.readLines()) {
                if (raw.isBlank() || raw.trimStart().startsWith("#")) continue
                val indent = raw.length - raw.trimStart().length
                val line = raw.trim()
                if (inDisabledList) {
                    if (line.startsWith("- ")) {
                        collected.add(line.removePrefix("- ").trim().trim('"', '\''))
                        continue
                    }
                    inDisabledList = false
                    disabled = collected.toSet()
                }
                if (indent == 0) {
                    section = line.substringBefore(':').trim()
                    continue
                }
                val key = line.substringBefore(':').trim()
                val value = line.substringAfter(':', "").trim()
                when {
                    section == "agent" && key == "disabled_toolsets" -> {
                        if (value.startsWith("[")) {
                            disabled = value.trim('[', ']')
                                .split(',').map { it.trim().trim('"', '\'') }
                                .filter { it.isNotEmpty() }.toSet()
                        } else if (value.isEmpty()) {
                            inDisabledList = true
                        }
                    }
                    section == "agent" && key == "reasoning_effort" ->
                        effort = value.trim('"', '\'').takeIf {
                            it.isNotEmpty() && !it.equals("null", true)
                        }
                    section == "delegation" && key == "max_concurrent_children" ->
                        maxChildren = value.filter { it.isDigit() }.toIntOrNull()
                }
            }
            if (inDisabledList) disabled = collected.toSet()
        } catch (_: Exception) {
            return ConfigValues(null, null, null)
        }
        return ConfigValues(disabled, maxChildren, effort)
    }

    /** قيم .env المطلوبة مباشرة من الملف (نفس منطق سكربت Python السابق). */
    fun readEnvValues(keys: Collection<String>): Map<String, String> {
        val wanted = keys.toSet()
        val values = mutableMapOf<String, String>()
        val env = File(hermesDir, ".env")
        if (!env.exists()) return values
        try {
            env.forEachLine { line ->
                val s = line.trim()
                if (s.isEmpty() || s.startsWith("#") || '=' !in line) return@forEachLine
                val k = line.substringBefore('=').trim()
                if (k in wanted) values[k] = line.substringAfter('=').trimEnd('\r', '\n')
            }
        } catch (_: Exception) { }
        return values
    }

    /** حجم rootfs بالبايت (لشاشة الإعدادات). */
    fun rootfsSizeBytes(): Long {
        val root = File(hermesDir.parentFile?.parentFile ?: hermesDir, "")
        val rootfs = File(root, "ubuntu-rootfs")
        if (!rootfs.exists()) return 0
        return rootfs.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
