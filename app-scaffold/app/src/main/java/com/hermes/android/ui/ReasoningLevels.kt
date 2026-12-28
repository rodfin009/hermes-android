package com.hermes.android.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hermes.android.linux.ProotRunner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class ReasoningProvenance {
    HERMES_CONFIG, HERMES_CLI, MODEL_TABLE, FALLBACK
}

data class ReasoningCapability(
    val providerId: String,
    val modelId: String,
    val spec: ReasoningSpec,
    val current: String?,
    val provenance: ReasoningProvenance,
    val fetched: Boolean,
    val note: String
) {
    companion object {
        fun unknown(providerId: String, modelId: String) = ReasoningCapability(
            providerId = providerId,
            modelId = modelId,
            spec = ReasoningSpec.None,
            current = null,
            provenance = ReasoningProvenance.FALLBACK,
            fetched = false,
            note = "اختر مستوى التفكير."
        )
    }
}

/**
 * طبقة القراءة/الكتابة لـ reasoning_effort عبر ProotRunner (Hermes داخل proot):
 * - تقرأ reasoning_effort الحالي من `hermes config get reasoning_effort`.
 * - تجرّب جلب مواصفات النموذج من `hermes model info <provider> <model> --json`.
 * - عند الفشل: احتياطي محلي عبر ReasoningCatalog مع وسم provenance صريح (MODEL_TABLE).
 * - عند الكتابة: نسخة احتياطية من ~/.hermes/config.yaml ثم `hermes config set reasoning_effort`.
 * لا نعدّل مصدر Hermes.
 */
object HermesReasoning {
    private fun q(s: String): String = "'" + s.replace("'", "'\\''") + "'"

    suspend fun capability(
        context: Context,
        providerId: String,
        model: String,
        fetchCli: Boolean = true
    ): ReasoningCapability = withContext(Dispatchers.IO) {
        if (model.isBlank()) {
            return@withContext ReasoningCapability.unknown(providerId, model)
        }
        val runner = ProotRunner(context)
        // القيمة الحالية من config.yaml مباشرة (بلا عملية Hermes كاملة).
        val current = com.hermes.android.data.HermesData(context)
            .readConfigValues().reasoningEffort
            ?: if (fetchCli) runCatching {
                runner.runShellCapture("hermes config get agent.reasoning_effort 2>/dev/null").output
            }.getOrNull()
                ?.lineSequence()
                ?.map { it.trim() }
                ?.firstOrNull { it.isNotBlank() && !it.equals("null", true) }
            else null

        // عند الإقلاع (fetchCli=false): جدول النماذج المحلي فوراً،
        // وجلب CLI مؤجل حتى صحة Gateway فلا ينافس إقلاعه.
        val commands = if (!fetchCli) emptyList() else listOf(
            "hermes model info ${q(providerId)} ${q(model)} --json 2>/dev/null",
            "hermes models --provider ${q(providerId)} --json 2>/dev/null | grep -F ${q(model)} | head -1"
        )
        var cliSpec: ReasoningSpec? = null
        for (cmd in commands) {
            val raw = runCatching { runner.runShellCapture(cmd).output }.getOrNull().orEmpty()
            val parsed = parseCli(raw)
            if (parsed != null) {
                cliSpec = parsed
                break
            }
        }
        if (cliSpec != null) {
            return@withContext ReasoningCapability(
                providerId = providerId,
                modelId = model,
                spec = cliSpec,
                current = current,
                provenance = if (!current.isNullOrBlank()) ReasoningProvenance.HERMES_CONFIG
                else ReasoningProvenance.HERMES_CLI,
                fetched = true,
                note = describeSpec(cliSpec, fromHermes = true)
            )
        }
        val table = ReasoningCatalog.specFor(model)
        return@withContext ReasoningCapability(
            providerId = providerId,
            modelId = model,
            spec = table,
            current = current,
            provenance = if (table != ReasoningSpec.None) ReasoningProvenance.MODEL_TABLE
            else ReasoningProvenance.FALLBACK,
            fetched = false,
            note = describeSpec(table, fromHermes = false)
        )
    }

    suspend fun setEffort(context: Context, level: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            if (level.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("مستوى فارغ"))
            }
            val runner = ProotRunner(context)
            runCatching {
                runner.runShellCapture(
                    "cp -f /root/.hermes/config.yaml /root/.hermes/config.yaml.bak.$(date +%s) 2>/dev/null || true"
                )
                val effort = when (level) { "on" -> "medium"; "off" -> "none"; else -> level }
                val res = runner.runShellCapture(
                    "hermes config set agent.reasoning_effort ${q(effort)} 2>&1 | tail -3"
                )
                if (res.exitCode != 0) {
                    runner.runShellCapture(
                        "mkdir -p /root/.hermes && printf %s ${q(level)} > /root/.hermes/reasoning_effort"
                    )
                    throw IllegalStateException(res.output.take(200).ifBlank { "فشل hermes config set" })
                }
            }
        }

    private fun parseCli(raw: String): ReasoningSpec? {
        if (raw.isBlank()) return null
        val start = raw.indexOf('{')
        if (start < 0) return null
        val obj = runCatching { JSONObject(raw.substring(start)) }.getOrNull() ?: return null
        val levels = obj.optJSONArray("reasoning_effort_levels")
            ?: obj.optJSONArray("reasoning_levels")
            ?: obj.optJSONArray("thinking_levels")
        if (levels != null) {
            val values = (0 until levels.length())
                .mapNotNull { i -> levels.optString(i).trim().takeIf { it.isNotBlank() } }
                .distinct()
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

    private fun describeSpec(spec: ReasoningSpec, fromHermes: Boolean): String =
        when (spec) {
            ReasoningSpec.None -> "لا يوجد وضع تفكير لهذا النموذج."
            ReasoningSpec.Toggle, is ReasoningSpec.Levels -> "اختر مستوى التفكير."
        }
}

/** سطر نحيف داخل المؤلِّف — نص فقط، ليس Chip. لا يظهر إن لم يكن للنموذج تحكم. */
@Composable
fun ReasoningComposerLine(
    spec: ReasoningSpec,
    level: String,
    provenance: ReasoningProvenance,
    saving: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (spec == ReasoningSpec.None) return
    val shown = level.ifBlank { spec.default }
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            "التفكير",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            ReasoningCatalog.labelOf(shown),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        if (saving) Text(
            "…",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * قسم ورقة «+»: مفتاح تشغيل/إيقاف ظاهر فوراً لكل نموذج، والمستويات كشرائح
 * عند توفرها. الكتابة إلى Hermes تبقى مسؤولية [HermesUiState.setReasoning].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReasoningOptionsSection(
    state: HermesUiState,
    modifier: Modifier = Modifier,
    showContainer: Boolean = true
) {
    val spec = state.activeReasoningSpec
    val raw = state.reasoningLevel.ifBlank { spec.default }
    val thinkingOn = state.thinkingEnabledOverride
        ?: (raw.isNotBlank() && raw != "off" && raw != "none")
    val levelValues = (spec as? ReasoningSpec.Levels)?.values.orEmpty()
    val effectiveLevel = when {
        raw in levelValues -> raw
        spec.default in levelValues -> spec.default
        else -> levelValues.firstOrNull().orEmpty()
    }
    val c = MaterialTheme.colorScheme
    val content: @Composable () -> Unit = {
        Column(
            Modifier.padding(
                horizontal = if (showContainer) 12.dp else 4.dp,
                vertical = if (showContainer) 10.dp else 4.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HermesIcon(
                    HermesIcons.Thinking, null,
                    modifier = Modifier.size(18.dp),
                    tint = if (thinkingOn) c.primary else c.onSurfaceVariant
                )
                Column(Modifier.weight(1f)) {
                    Text(
                        "التفكير",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.onSurface
                    )
                    Text(
                        when {
                            !thinkingOn -> "متوقف"
                            levelValues.isNotEmpty() -> "المستوى: ${ReasoningCatalog.labelOf(effectiveLevel)}"
                            spec == ReasoningSpec.None -> "مفعّل — يُطبَّق عند دعم النموذج"
                            else -> "مفعّل"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = c.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (state.reasoningSaving) {
                    Text(
                        "جارٍ الحفظ…",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.onSurfaceVariant
                    )
                }
                Switch(
                    checked = thinkingOn,
                    onCheckedChange = { on -> state.setThinkingEnabled(on) },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = c.primary,
                        checkedThumbColor = Color.White,
                        checkedBorderColor = Color.Transparent,
                        uncheckedTrackColor = c.surfaceContainerHighest,
                        uncheckedThumbColor = c.onSurfaceVariant,
                        uncheckedBorderColor = c.outlineVariant
                    ),
                    modifier = Modifier.semantics { contentDescription = "تفعيل التفكير" }
                )
            }
            if (thinkingOn && levelValues.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    levelValues.forEach { level ->
                        val selected = level == effectiveLevel
                        Surface(
                            onClick = { state.setReasoning(level) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) c.primary.copy(alpha = 0.14f) else Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (selected) c.primary.copy(alpha = 0.55f) else c.outlineVariant.copy(alpha = 0.50f)
                            ),
                            modifier = Modifier.heightIn(min = 32.dp).semantics {
                                role = Role.Button
                                contentDescription = "مستوى التفكير ${ReasoningCatalog.labelOf(level)}"
                                stateDescription = if (selected) "محدد" else "غير محدد"
                            }
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (selected) {
                                    HermesIcon(HermesIcons.Check, null, modifier = Modifier.size(13.dp), tint = c.primary)
                                }
                                Text(
                                    ReasoningCatalog.labelOf(level),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) c.primary else c.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            if (levelValues.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().padding(top = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        Modifier.size(64.dp).background(c.surfaceContainerHigh, RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        HermesIcon(HermesIcons.Thinking, null, modifier = Modifier.size(28.dp), tint = c.primary)
                    }
                    Text(
                        "لا توجد مستويات تفكير",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "هذا النموذج لا يتيح تعديل مستوى التفكير بعد — تُجلب المستويات تلقائياً عند توفرها، ويمكنك تشغيل التفكير أو إيقافه فقط.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 280.dp)
                    )
                }
            }
            state.reasoningError?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.error
                )
            }
        }
    }
    if (showContainer) {
        Surface(
            shape = RoundedCornerShape(HermesRadius.md),
            color = c.surfaceContainer,
            border = BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.60f)),
            modifier = modifier.fillMaxWidth()
        ) { content() }
    } else {
        content()
    }
}