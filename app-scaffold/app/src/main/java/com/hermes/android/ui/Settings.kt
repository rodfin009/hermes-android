// ===== app/src/main/java/com/hermes/android/ui/Settings.kt =====
package com.hermes.android.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hermes.android.data.Prefs
import com.hermes.android.service.HermesForegroundService

@Composable
fun SettingsScreen(
    state: HermesUiState,
    go: (HermesRoute) -> Unit,
    direction: VisualDirection,
    onDirection: (VisualDirection) -> Unit,
    accentSlot: @Composable () -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { state.refreshStatus() }
    fun applyThemeMode(mode: HermesThemeMode) {
        Prefs.setThemeModeName(context, mode.name)
        state.themeMode = mode
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.md),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.lg)
    ) {
        ScreenTitle("الإعدادات", "المزوّدون والأدوات والمظهر — كل شيء من الواجهة")
        StatusCard(state)
        OnboardingCard()
        SectionCard("المظهر") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
                AppearanceBlock(
                    "وضع الثيم",
                    listOf("فاتح" to HermesThemeMode.LIGHT, "داكن" to HermesThemeMode.DARK, "النظام" to HermesThemeMode.SYSTEM),
                    state.themeMode
                ) { mode ->
                    applyThemeMode(mode)
                    when (mode) {
                        HermesThemeMode.LIGHT -> onDirection(VisualDirection.PAPER_DAY)
                        HermesThemeMode.DARK -> if (direction == VisualDirection.PAPER_DAY) onDirection(VisualDirection.NIGHT_INK)
                        HermesThemeMode.SYSTEM -> Unit
                    }
                }
                AppearanceBlock("الاتجاه البصري", VisualDirection.entries.map { it.labelAr to it }, direction) { picked ->
                    onDirection(picked)
                    applyThemeMode(if (picked == VisualDirection.PAPER_DAY) HermesThemeMode.LIGHT else HermesThemeMode.DARK)
                }
                Text(
                    "الافتراضي داكن «حبر الليل». «ورق النهار» فاتح دائماً و«فوسفور» داكن دائماً، " +
                        "ومع وضع النظام يتبع «حبر الليل» نظام الجهاز. يُحفظ اختيارك بعد إعادة التشغيل.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
                    Text("لون التمييز", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    accentSlot()
                }
            }
        }
        SectionCard("Hermes") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
                SettingsNavCard(
                    HermesIcons.Providers, "المزوّدون والنماذج",
                    "${hermesProviders.size} مزوّداً — مفاتيح API واكتشاف النماذج"
                ) { go(HermesRoute.PROVIDERS) }
                SettingsNavCard(HermesIcons.Skills, "المهارات والذاكرة", "مهارات الوكيل وجلسات الذاكرة") { go(HermesRoute.SKILLS) }
                SettingsNavCard(HermesIcons.Gateways, "بوابات المراسلة", "Telegram · Discord · MCP والمزيد") { go(HermesRoute.GATEWAYS) }
            }
        }
        SectionCard("متقدم", "خيارات للمستخدم الخبير — لا حاجة لها للاستخدام اليومي") {
            SettingsNavCard(
                HermesIcons.Terminal, "الطرفية",
                "فتح جلسة bash داخل Ubuntu — الوكيل يملك طرفيته دائماً"
            ) { go(HermesRoute.TERMINAL) }
        }
        SectionCard("التشغيل بالخلفية") {
            Column {
                ToggleRow("خدمة دائمة", "Foreground Service بإشعار ثابت", state.backgroundAlways) { state.updateBackgroundAlways(it) }
                ToggleRow("WakeLock", "إبقاء المعالج مستيقظاً أثناء المهام", state.wakeLock) { state.updateWakeLock(it) }
                ToggleRow("بدء عند إقلاع الهاتف", "بعد فتح القفل", state.bootStart) { state.updateBootStart(it) }
                ToggleRow(
                    "إشعارات المهام",
                    "اكتمال المهام وCron والتثبيت وطلبات الموافقة — إشعار الخدمة الثابت يبقى دائماً",
                    state.taskNotifications
                ) { enabled ->
                    state.updateTaskNotifications(enabled)
                    if (enabled) HermesForegroundService.ensureChannels(context)
                    else context.getSystemService(NotificationManager::class.java)
                        .deleteNotificationChannel(HermesForegroundService.CHANNEL_TASKS)
                }
                ToggleRow("اتجاه عربي RTL", "قلب اتجاه الواجهة كاملة فوراً — يُحفظ بعد إعادة التشغيل", state.rtl) {
                    Prefs.setRtl(context, it); state.rtl = it
                }
            }
        }
        SectionCard("الأذونات والتخزين") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                AboutRow("إشعارات", if (state.notificationsGranted) "ممنوح" else "غير ممنوح بعد")
                if (!state.notificationsGranted) NotificationGrantButton(state)
                AboutRow("استثناء البطارية (Xiaomi/Redmi)", if (state.batteryExempt) "ممنوح" else "غير ممنوح بعد")
                if (!state.batteryExempt) SecondaryAction("طلب استثناء البطارية", Modifier.fillMaxWidth()) { state.requestBatteryExemption() }
                ToggleRow(
                    "مشاركة تخزين الهاتف مع Ubuntu",
                    "غير مفعّلة بعد — مشاريعك محفوظة في /root/projects داخل Ubuntu",
                    state.storageShared, enabled = false
                ) { }
                Text(
                    state.storageText.ifEmpty { "حجم Ubuntu وHermes يظهر هنا بعد التثبيت." },
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SecondaryAction("نسخ احتياطي ~/.hermes", Modifier.fillMaxWidth()) { state.backup() }
                Text(
                    "تُحفظ النسخة داخل Ubuntu في /root/projects — انسخها للطرفية أو فعّل مشاركة التخزين لاحقاً للوصول إليها من تطبيقات الهاتف.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        SectionCard("التحديثات") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                Text(state.appVersionText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                    SecondaryAction("فحص تحديث التطبيق", Modifier.weight(1f), enabled = !state.updateBusy) { state.checkForUpdate() }
                    SecondaryAction("تحديث السكربتات", Modifier.weight(1f), enabled = !state.updateBusy) { state.updateScripts() }
                }
                if (state.pendingUpdate != null) PrimaryAction(
                    "تنزيل وتثبيت ${state.pendingUpdate?.versionName ?: ""}",
                    Modifier.fillMaxWidth(), enabled = !state.updateBusy
                ) { state.downloadAndInstallUpdate() }
                if (state.updateStatus.isNotEmpty()) Text(
                    state.updateStatus, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        SectionCard("أمان وإيقاف طارئ") {
            SecondaryAction("إيقاف طارئ لكل شيء", Modifier.fillMaxWidth()) { state.emergencyStop() }
            Text(
                "يوقف المحادثة وGateway والمعاينة والطرفية والخدمة، ويمنع إعادة التشغيل التلقائي حتى تضغط «تشغيل» بنفسك.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SectionCard("حول") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                AboutRow("Hermes Android", state.appVersionText)
                AboutRow("المزوّد الحالي", state.provider.ifBlank { "—" })
                AboutRow("النموذج الحالي", state.modelName.ifBlank { "—" })
                AboutRow("اتجاه الواجهة", if (state.rtl) "عربي (RTL)" else "إنجليزي (LTR)")
                AboutRow("المهارات", "${state.skills.size} مهارة مسجّلة")
                AboutRow("المهام المجدولة", "${state.cronTasks.count { it.enabled }} مفعّلة من ${state.cronTasks.size}")
                AboutRow("البوابات", "${state.gateways.count { it.enabled }} مفعّلة من ${state.gateways.size}")
            }
        }
        Spacer(Modifier.height(HermesSpacing.xxl))
    }
}

@Composable
private fun OnboardingCard() {
    SectionCard("البدء السريع") {
        Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
            OnboardingStep("1", "أول تشغيل يثبّت Ubuntu وHermes تلقائياً داخل التطبيق — تابع التقدم في الأعلى وفي الإشعارات، ولا تحذف التطبيق أثناء التثبيت.")
            OnboardingStep("2", "من زر النموذج أعلى الشاشة اختر نموذجاً من مزوّدك. وللتفعيل الكامل أدخل مفتاح API من «المزوّدون والنماذج».")
            OnboardingStep("3", "اسأل من «المحادثة» وسيعمل الوكيل بأدواته داخل Ubuntu. مشاريع الويب تظهر كبطاقة معاينة، والمهام المجدولة تعمل في الخلفية وتُعلمك عند اكتمالها.")
            Text(
                "لعمل موثوق بالخلفية: امنح إذن الإشعارات واستثناء البطارية من قسم «الأذونات والتخزين» بالأسفل.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OnboardingStep(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(hermesAccentBrush()), contentAlignment = Alignment.Center) {
            Text(number, style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(HermesSpacing.sm))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun NotificationGrantButton(state: HermesUiState) {
    val context = LocalContext.current
    var deniedOnce by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        state.refreshStatus()
        if (!granted || !state.notificationsGranted) deniedOnce = true
    }
    val openSystemSettings = {
        context.startActivity(
            Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
        PrimaryAction(
            if (deniedOnce || Build.VERSION.SDK_INT < 33) "فتح إعدادات إشعارات التطبيق" else "منح إذن الإشعارات",
            Modifier.fillMaxWidth()
        ) {
            if (Build.VERSION.SDK_INT >= 33 && !deniedOnce) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else openSystemSettings()
        }
        Text(
            "بدون الإذن لن تصلك تنبيهات اكتمال المهام والتثبيت وطلبات الموافقة أثناء عمل Hermes بالخلفية.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatusCard(state: HermesUiState) {
    Card(
        shape = RoundedCornerShape(HermesRadius.xxl),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(Modifier.fillMaxWidth().padding(HermesSpacing.card), verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HermesIconTile(
                    HermesIcons.Server, null, size = 40.dp, iconSize = 20.dp,
                    active = state.gatewayState == RunState.RUNNING, glow = state.gatewayState == RunState.RUNNING
                )
                Spacer(Modifier.width(HermesSpacing.sm))
                Text("Gateway", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                StatusChip(state.gatewayState)
            }
            Text(
                "Hermes Android ${state.appVersionText} · Ubuntu/PRoot",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** FlowRow بدل Row الثابت — لا فيض أفقي على شاشات 320dp. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> AppearanceBlock(label: String, options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            options.forEach { (optLabel, optValue) ->
                val isSelected = optValue == selected
                FilterChip(
                    selected = isSelected, onClick = { onSelect(optValue) },
                    label = { Text(optLabel) }, shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true, selected = isSelected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant, selectedBorderColor = Color.Transparent
                    )
                )
            }
        }
    }
}

@Composable
private fun SettingsNavCard(icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(HermesRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainer, contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics { contentDescription = "$title — $subtitle"; role = Role.Button }
    ) {
        Row(Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.md), verticalAlignment = Alignment.CenterVertically) {
            HermesIconTile(icon, null, size = 40.dp, iconSize = 20.dp, active = true)
            Spacer(Modifier.width(HermesSpacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis
                )
            }
            HermesForwardChevron()
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = HermesSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(HermesSpacing.md))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentPickerCard(selected: HermesAccentOption, onPick: (HermesAccentOption) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        hermesAccentOptions.forEach { option ->
            val isSelected = option.id == selected.id
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .background(Brush.linearGradient(listOf(option.primary, option.gradientPartner)))
                    .then(if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                    .clickable { onPick(option) }
                    .semantics { contentDescription = "لون ${option.labelAr}${if (isSelected) " — محدد" else ""}"; role = Role.Button },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) HermesIcon(HermesIcons.Check, null, modifier = Modifier.size(20.dp), tint = Color.White)
            }
        }
    }
}