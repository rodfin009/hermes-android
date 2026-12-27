package com.hermes.android.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
            note = "لم تُجلب المستويات من Hermes — لا تحكم"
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
        model: String
    ): ReasoningCapability = withContext(Dispatchers.IO) {
        if (model.isBlank()) {
            return@withContext ReasoningCapability.unknown(providerId, model)
        }
        val runner = ProotRunner(context)

        val current = runCatching {
            runner.runShellCapture("hermes config get reasoning_effort 2>/dev/null").output
        }.getOrNull()
            ?.lineSequence()
            ?.map { it.trim() }
            ?.firstOrNull { it.isNotBlank() && !it.equals("null", true) }

        val commands = listOf(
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
                val res = runner.runShellCapture(
                    "hermes config set reasoning_effort ${q(level)} 2>&1 | tail -3"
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

    private fun describeSpec(spec: ReasoningSpec, fromHermes: Boolean): String {
        val src = if (fromHermes) "من Hermes CLI" else "قاعدة محلية غير مُتحققة من Hermes"
        return when (spec) {
            ReasoningSpec.None -> "هذا النموذج لا يعلن وضع تفكير ($src)."
            ReasoningSpec.Toggle -> "تشغيل/إيقاف فقط ($src)."
            is ReasoningSpec.Levels ->
                "المستويات: ${spec.values.joinToString(" / ") { ReasoningCatalog.labelOf(it) }} ($src)."
        }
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
    val src = when (provenance) {
        ReasoningProvenance.HERMES_CONFIG, ReasoningProvenance.HERMES_CLI -> "من Hermes"
        ReasoningProvenance.MODEL_TABLE -> "قاعدة محلية"
        ReasoningProvenance.FALLBACK -> "غير مُتحقق"
    }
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
        Text(
            "· $src",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
        )
        if (saving) Text(
            "…",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * قسم جاهز داخل ورقة خيارات «+» فقط: يعرض المستويات المجلوبة صراحةً
 * ويسمح باختيارها. الكتابة إلى Hermes مسؤولية [HermesUiState.setReasoning].
 */
@Composable
fun ReasoningOptionsSection(
    state: HermesUiState,
    modifier: Modifier = Modifier
) {
    val spec = state.activeReasoningSpec
    val current = state.reasoningLevel.ifBlank { spec.default }
    val thinkingOn = spec != ReasoningSpec.None && current != "off"

    Column(
        modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            "مستوى التفكير",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            state.reasoningNote.ifBlank { "لم تُجلب المستويات من Hermes بعد." },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when (spec) {
            ReasoningSpec.None -> {
                Text(
                    "هذا النموذج لا يعلن وضع تفكير.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ReasoningSpec.Toggle -> {
                ReasoningOptionRow(
                    label = "تشغيل",
                    selected = thinkingOn,
                    enabled = !state.reasoningSaving,
                    onClick = { state.setReasoning("on") }
                )
                ReasoningOptionRow(
                    label = "إيقاف",
                    selected = !thinkingOn,
                    enabled = !state.reasoningSaving,
                    onClick = { state.setReasoning("off") }
                )
            }
            is ReasoningSpec.Levels -> {
                spec.values.forEach { level ->
                    ReasoningOptionRow(
                        label = ReasoningCatalog.labelOf(level),
                        selected = thinkingOn && current == level,
                        enabled = !state.reasoningSaving,
                        onClick = { state.setReasoning(level) }
                    )
                }
            }
        }
        state.reasoningError?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun ReasoningOptionRow(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) c.primary.copy(alpha = 0.12f) else Color.Transparent,
        border = BorderStroke(
            1.dp,
            if (selected) c.primary.copy(alpha = 0.55f) else c.outlineVariant.copy(alpha = 0.40f)
        ),
        modifier = Modifier.fillMaxWidth().semantics {
            role = Role.Button
            contentDescription = if (selected) "$label، محدد" else label
        }
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = c.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                HermesIcon(HermesIcons.Check, null, modifier = Modifier.size(16.dp), tint = c.primary)
            }
        }
    }
}