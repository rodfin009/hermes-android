package com.hermes.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class Destination(val label: String, @DrawableRes val icon: Int) {
    HERMES("Hermes", HermesIcons.Bot),
    TERMINAL("الطرفية", HermesIcons.Terminal),
    PREVIEW("معاينة", HermesIcons.Preview),
    TASKS("مهام", HermesIcons.Tasks),
    MORE("حالة النظام", HermesIcons.More),
    PROVIDERS("المزوّدون والنماذج", HermesIcons.Providers),
    SKILLS("المهارات والذاكرة", HermesIcons.Skills),
    GATEWAYS("بوابات", HermesIcons.Gateways),
    SETTINGS("إعدادات", HermesIcons.Settings)
}

@Composable
internal fun ForwardChevron(modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    HermesIcon(
        icon = if (rtl) HermesIcons.ChevronLeft else HermesIcons.ChevronRight,
        contentDescription = null, modifier = modifier.size(22.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
internal fun RowIconBox(@DrawableRes icon: Int, iconDescription: String?) {
    HermesIconTile(icon, iconDescription, size = 40.dp, iconSize = 20.dp)
}

@Composable
internal fun IconNavRow(
    @DrawableRes icon: Int, iconDescription: String,
    title: String, subtitle: String,
    modifier: Modifier = Modifier, onClick: () -> Unit
) {
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(HermesRadius.md))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$title، $subtitle" }
            .padding(horizontal = HermesSpacing.sm, vertical = HermesSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
    ) {
        RowIconBox(icon, null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ForwardChevron()
    }
}

@Composable
internal fun IconToggleRow(
    @DrawableRes icon: Int, iconDescription: String,
    title: String, subtitle: String?, checked: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true, onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(HermesRadius.md))
            .then(if (enabled) Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange) else Modifier)
            .semantics { stateDescription = if (checked) "مفعّل" else "معطّل" }
            .padding(horizontal = HermesSpacing.sm, vertical = HermesSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
    ) {
        RowIconBox(icon, null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked, onCheckedChange = null, enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedBorderColor = Color.Transparent,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )
    }
}

@Composable
internal fun IconOutlinedButton(
    @DrawableRes icon: Int, text: String,
    modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        shape = RoundedCornerShape(HermesRadius.md),
        modifier = modifier.heightIn(min = HermesIconSize.touchTarget)
    ) {
        HermesIcon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(HermesSpacing.sm))
        Text(text)
    }
}

/** حالة النظام: التثبيت + الحالة + الإجراءات + العمليات (نُقلت هنا من المهام). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HermesScreen(state: HermesUiState, go: (Destination) -> Unit, onAskAgent: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("حالة النظام", "كل ما يعمل في الخلفية داخل Ubuntu، في مكان واحد.")
        SectionCard("الحالة") {
            StatusLine("Ubuntu", state.ubuntuState)
            StatusLine("مساعد Hermes", state.hermesState)
            StatusLine("Gateway (المراسلة والمهام)", state.gatewayState)
            StatusLine("خدمة الخلفية", state.serviceState)
            AnimatedVisibility(state.gatewayState == RunState.STARTING) { LoadingRow("جارٍ إقلاع Gateway…") }
            AnimatedVisibility(state.ubuntuState == RunState.NOT_INSTALLED || state.installing) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (state.installing) "التثبيت التلقائي جارٍ — تابع التقدم ولا تحذف التطبيق."
                        else "لم يُثبَّت Ubuntu بعد. أول تشغيل ينزّل النظام الرسمي ويتحقق منه ثم يثبّت Hermes.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LinearProgressIndicator(progress = { state.installProgress }, modifier = Modifier.fillMaxWidth())
                    if (state.installLog.isNotEmpty()) Text(
                        state.installLog, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PrimaryAction(
                            if (state.installing) "جارٍ التثبيت…" else "بدء التثبيت",
                            Modifier.weight(1f), enabled = !state.installing
                        ) { state.startInstall() }
                        IconOutlinedButton(HermesIcons.Settings, "الأذونات") { go(Destination.SETTINGS) }
                    }
                }
            }
        }
        Text("إجراءات سريعة", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            QuickAction(
                HermesIcons.Power,
                if (state.gatewayState == RunState.RUNNING) "إيقاف Gateway" else "تشغيل Gateway",
                "المراسلة والمهام المجدولة", Modifier.weight(1f).fillMaxHeight()
            ) { state.toggleGateway() }
            QuickAction(
                HermesIcons.Code, "مشروع Next.js جديد",
                "إنشاء وتشغيل — المعاينة في المحادثة", Modifier.weight(1f).fillMaxHeight()
            ) {
                state.startNextJs(); go(Destination.PREVIEW)
            }
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            QuickAction(HermesIcons.Backup, "نسخ احتياطي", "تصدير بيانات Hermes", Modifier.weight(1f).fillMaxHeight()) { state.backup() }
            QuickAction(HermesIcons.HealthCheck, "فحص صحي", "تشخيص وإصلاح تلقائي", Modifier.weight(1f).fillMaxHeight()) { state.healthCheck() }
        }
        SectionCard("ما يعمل الآن") {
            val labels = listOf(
                "مساعد Hermes" to "المحادثة والمهام في الخلفية",
                "خادم المعاينة" to "مشروع الويب على المنفذ ${state.previewPort}",
                "الطرفية" to "جلسة أوامر داخل Ubuntu"
            )
            state.processes.forEachIndexed { index, proc ->
                Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(if (proc.running) RunState.RUNNING else RunState.STOPPED)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(labels.getOrElse(index) { proc.name to proc.detail }.first, style = MaterialTheme.typography.bodyLarge)
                        Text(labels.getOrElse(index) { proc.name to proc.detail }.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconOutlinedButton(
                        if (proc.running) HermesIcons.Stop else HermesIcons.Play,
                        if (proc.running) "إيقاف" else "تشغيل"
                    ) {
                        if (index == 2 && proc.running) state.stopTerminal()
                        else state.toggleProcess(index)
                    }
                }
            }
        }
        SectionCard("المزوّد والنموذج") {
            IconNavRow(
                icon = HermesIcons.Providers, iconDescription = "أيقونة المزوّدين والنماذج",
                title = state.provider.ifBlank { "لم يُختر مزوّد بعد" },
                subtitle = if (state.modelName.isBlank())
                    "لم يُختر نموذج بعد — اضغط للاختيار (${hermesProviders.size - 1} مزوّداً + Custom)"
                else "النموذج: ${state.modelName}"
            ) { go(Destination.PROVIDERS) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Text("الأدوات المفعّلة", style = MaterialTheme.typography.labelLarge)
            Text(
                state.toolConfigSource,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.toolToggles.forEach { (name, on) ->
                Row(
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HermesIcon(
                        if (on) HermesIcons.Check else HermesIcons.Close, null,
                        modifier = Modifier.size(16.dp),
                        tint = if (on) MaterialTheme.semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        name, style = MaterialTheme.typography.bodyLarge,
                        color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = on,
                        onCheckedChange = { checked -> state.setToolEnabled(name, checked) },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedBorderColor = Color.Transparent,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }
            }
            Text(
                "Docker وcomputer-use غير متاحين محلياً بدون Root؛ SSH/Modal/Daytona خيارات بعيدة.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconOutlinedButton(HermesIcons.Info, "نموذج احتياطي", Modifier.fillMaxWidth()) {
                onAskAgent("اضبط نموذجاً احتياطياً (fallback) في إعدادات Hermes وأخبرني بما اخترت وسببه.")
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StatusLine(name: String, runState: RunState) {
    Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = HermesIconSize.touchTarget), verticalAlignment = Alignment.CenterVertically) {
        StatusDot(runState)
        Spacer(Modifier.width(10.dp))
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        StatusChip(runState)
    }
}

@Composable
fun TerminalScreen(state: HermesUiState) {
    var command by remember { mutableStateOf("") }
    LaunchedEffect(state.terminalSession) { state.terminalEnsure() }
    Column(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ScreenTitle("الطرفية", "bash وhermes داخل Ubuntu. الجلسة تعيش خارج الواجهة.")
        ChipRow(
            listOf("جلسة 1", "جلسة 2", "Hermes TUI"),
            if (state.terminalSession == 3) "Hermes TUI" else "جلسة ${state.terminalSession}"
        ) { label ->
            state.terminalSession = when (label) {
                "Hermes TUI" -> 3
                else -> label.filter { it.isDigit() }.toIntOrNull() ?: 1
            }
        }
        val lines = state.terminalLines
        val scroll = rememberScrollState()
        LaunchedEffect(lines.size, lines.lastOrNull()?.length) {
            withFrameNanos { }
            scroll.scrollTo(scroll.maxValue)
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().weight(1f)
                    .clip(RoundedCornerShape(18.dp)).background(HermesCodeSurface.background)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (lines.isEmpty()) Text(
                        "جارٍ بدء bash داخل Ubuntu…",
                        color = HermesCodeSurface.text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium
                    )
                    lines.forEach { line ->
                        Text(
                            line.ifEmpty { " " }, color = HermesCodeSurface.text,
                            fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("Esc", "Tab", "Ctrl+C", "Ctrl+D", "Ctrl+Z", "Ctrl+L", "↑", "↓", "←", "→", "|", "~", "/")) { key ->
                FilterChip(
                    selected = false, onClick = { state.terminalKey(key) },
                    label = { Text(key, fontFamily = FontFamily.Monospace) },
                    modifier = Modifier.heightIn(min = HermesIconSize.touchTarget).semantics {
                        contentDescription = when (key) {
                            "↑" -> "مفتاح السهم لأعلى"
                            "↓" -> "مفتاح السهم لأسفل"
                            "←" -> "مفتاح السهم لليسار"
                            "→" -> "مفتاح السهم لليمين"
                            else -> "مفتاح $key"
                        }
                    }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = command, onValueChange = { command = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("أمر bash… مثال: hermes --version") },
                shape = RoundedCornerShape(HermesRadius.md), singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    val cmd = command.trim()
                    if (cmd.isNotEmpty()) { state.terminalSend(cmd); command = "" }
                },
                enabled = command.isNotBlank(),
                shape = RoundedCornerShape(HermesRadius.md), modifier = Modifier.height(56.dp)
            ) {
                HermesIcon(HermesIcons.Play, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(HermesSpacing.sm))
                Text("تنفيذ")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconOutlinedButton(HermesIcons.Eraser, "مسح") { state.terminalClear() }
            IconOutlinedButton(HermesIcons.Terminal, "Hermes TUI") { state.terminalSend("hermes --tui") }
            IconOutlinedButton(HermesIcons.Refresh, "إعادة بدء") { state.terminalEnsure() }
        }
    }
}