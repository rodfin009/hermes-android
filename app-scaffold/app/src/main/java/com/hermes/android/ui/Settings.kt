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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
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

/**
 * قائمة إعدادات واحدة طويلة قابلة للتمرير (§7):
 * - بطاقة حالة أعلى الشاشة (Gateway + إصدار + إحصاءات).
 * - المظهر (وضع الثيم + الاتجاه البصري + لون التمييز عبر [accentSlot]).
 * - روابط المزوّدين/المهارات/البوابات.
 * - قسم متقدم: الطرفية.
 * - حول: الإصدار.
 */
@Composable
fun SettingsScreen(
    state: HermesUiState,
    go: (HermesRoute) -> Unit,
    direction: VisualDirection,
    onDirection: (VisualDirection) -> Unit,
    accentSlot: @Composable () -> Unit
) {
    val context = LocalContext.current
    // استرجاع المحفوظ (الثيم/RTL/التخزين) وتحديث حالة الأذونات عند
    // كل دخول — مثلاً بعد العودة من إعدادات إشعارات النظام.
    LaunchedEffect(Unit) {
        state.themeMode = HermesThemeMode.entries
            .firstOrNull { it.name == Prefs.themeModeName(context) }
            ?: HermesThemeMode.DARK
        state.rtl = Prefs.rtl(context)
        state.storageShared = Prefs.storageShared(context)
        state.refreshStatus()
    }
    // الحفظ في Prefs أولاً ثم الحالة: HermesTheme يقرأ Prefs فيعيد
    // التركيب بالوضع الجديد فوراً بلا وميض.
    fun applyThemeMode(mode: HermesThemeMode) {
        Prefs.setThemeModeName(context, mode.name)
        state.themeMode = mode
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(
                horizontal = HermesSpacing.lg,
                vertical = HermesSpacing.md
            ),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.lg)
    ) {
        ScreenTitle(
            title = "الإعدادات",
            subtitle = "كل شيء من الواجهة — المزوّدون والأدوات والمظهر بدون طرفية"
        )

        StatusCard(state)

        OnboardingCard()

        SectionCard(title = "المظهر") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
                AppearanceBlock(
                    label = "وضع الثيم",
                    options = listOf(
                        "فاتح" to HermesThemeMode.LIGHT,
                        "داكن" to HermesThemeMode.DARK,
                        "النظام" to HermesThemeMode.SYSTEM
                    ),
                    selected = state.themeMode,
                    onSelect = { mode ->
                        applyThemeMode(mode)
                        // مزامنة الاتجاه مع الإضاءة حتى لا يتناقضا.
                        when (mode) {
                            HermesThemeMode.LIGHT ->
                                onDirection(VisualDirection.PAPER_DAY)
                            HermesThemeMode.DARK ->
                                if (direction == VisualDirection.PAPER_DAY)
                                    onDirection(VisualDirection.NIGHT_INK)
                            HermesThemeMode.SYSTEM -> Unit
                        }
                    }
                )
                AppearanceBlock(
                    label = "الاتجاه البصري",
                    options = VisualDirection.entries.map { it.labelAr to it },
                    selected = direction,
                    onSelect = { picked ->
                        onDirection(picked)
                        // الاتجاه يفرض إضاءته: ورق النهار فاتح،
                        // وحبر الليل/فوسفور داكنان.
                        applyThemeMode(
                            if (picked == VisualDirection.PAPER_DAY)
                                HermesThemeMode.LIGHT
                            else HermesThemeMode.DARK
                        )
                    }
                )
                Text(
                    "الافتراضي داكن «حبر الليل». «ورق النهار» فاتح دائماً " +
                        "و«فوسفور» داكن دائماً، ومع وضع النظام يتبعهما " +
                        "«حبر الليل» وحده. يُحفظ اختيارك بعد إعادة التشغيل.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
                    Text("لون التمييز",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    accentSlot()
                }
            }
        }

        SectionCard(title = "Hermes") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
                SettingsNavCard(
                    icon = HermesIcons.Providers,
                    title = "المزوّدون والنماذج",
                    subtitle = "41 مزوّداً + Custom — مفاتيح API واكتشاف النماذج",
                    onClick = { go(HermesRoute.PROVIDERS) }
                )
                SettingsNavCard(
                    icon = HermesIcons.Skills,
                    title = "المهارات والذاكرة",
                    subtitle = "مهارات الوكيل وجلسات الذاكرة",
                    onClick = { go(HermesRoute.SKILLS) }
                )
                SettingsNavCard(
                    icon = HermesIcons.Gateways,
                    title = "بوابات المراسلة",
                    subtitle = "Telegram · Discord · MCP والمزيد",
                    onClick = { go(HermesRoute.GATEWAYS) }
                )
            }
        }

        SectionCard(
            title = "متقدم",
            subtitle = "خيارات للمستخدم الخبير — لا حاجة لها للاستخدام اليومي"
        ) {
            SettingsNavCard(
                icon = HermesIcons.Terminal,
                title = "الطرفية",
                subtitle = "فتح جلسة bash داخل Ubuntu — الوكيل يملك طرفيته دائماً",
                onClick = { go(HermesRoute.TERMINAL) }
            )
        }


        SectionCard(title = "التشغيل بالخلفية") {
            Column {
                ToggleRow("خدمة دائمة", "Foreground Service بإشعار ثابت", state.backgroundAlways) {
                    state.updateBackgroundAlways(it)
                }
                ToggleRow("WakeLock", "إبقاء المعالج مستيقظاً أثناء المهام", state.wakeLock) {
                    state.updateWakeLock(it)
                }
                ToggleRow("بدء عند إقلاع الهاتف", "بعد فتح القفل", state.bootStart) {
                    state.updateBootStart(it)
                }
                ToggleRow(
                    "إشعارات المهام",
                    "اكتمال المهام وCron والتثبيت وطلبات الموافقة — " +
                        "إشعار الخدمة الثابت يبقى دائماً",
                    state.taskNotifications
                ) { enabled ->
                    state.updateTaskNotifications(enabled)
                    // فرض فعلي لا حفظ فقط: حذف قناة المهام يمنع نشرها،
                    // وإعادة إنشائها عند التفعيل تعيدها.
                    if (enabled) {
                        HermesForegroundService.ensureChannels(context)
                    } else {
                        context.getSystemService(NotificationManager::class.java)
                            .deleteNotificationChannel(
                                HermesForegroundService.CHANNEL_TASKS
                            )
                    }
                }
                ToggleRow(
                    "اتجاه عربي RTL",
                    "قلب اتجاه الواجهة كاملة فوراً — يُحفظ بعد إعادة التشغيل",
                    state.rtl
                ) {
                    Prefs.setRtl(context, it)
                    state.rtl = it
                }
            }
        }

        SectionCard(title = "الأذونات والتخزين") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                AboutRow("إشعارات", if (state.notificationsGranted) "ممنوح" else "غير ممنوح بعد")
                if (!state.notificationsGranted) {
                    NotificationGrantButton(state)
                }
                AboutRow("استثناء البطارية (Xiaomi/Redmi)", if (state.batteryExempt) "ممنوح" else "غير ممنوح بعد")
                if (!state.batteryExempt) {
                    SecondaryAction("طلب استثناء البطارية", Modifier.fillMaxWidth()) {
                        state.requestBatteryExemption()
                    }
                }
                // قراءة فقط بصدق: لا ربط (bind) لتخزين الهاتف داخل
                // Ubuntu بعد، فمفتاح يتحرك بلا أثر وهم. مشاريع الوكيل
                // في /root/projects داخل Ubuntu.
                ToggleRow(
                    "مشاركة تخزين الهاتف مع Ubuntu",
                    "غير مفعّلة بعد — لا يُربط تخزين الهاتف داخل Ubuntu " +
                        "حالياً؛ مشاريعك محفوظة في /root/projects",
                    state.storageShared,
                    enabled = false
                ) { }
                Text(
                    state.storageText.ifEmpty { "حجم Ubuntu وHermes يظهر هنا بعد التثبيت." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SecondaryAction("نسخ احتياطي ~/.hermes", Modifier.fillMaxWidth()) { state.backup() }
            }
        }

        SectionCard(title = "التحديثات") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                Text(state.appVersionText, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                    SecondaryAction("فحص تحديث التطبيق", Modifier.weight(1f)) {
                        if (!state.updateBusy) state.checkForUpdate()
                    }
                    SecondaryAction("تحديث السكربتات", Modifier.weight(1f)) {
                        if (!state.updateBusy) state.updateScripts()
                    }
                }
                if (state.pendingUpdate != null) {
                    PrimaryAction(
                        "تنزيل وتثبيت ${state.pendingUpdate?.versionName ?: ""}",
                        Modifier.fillMaxWidth()
                    ) { if (!state.updateBusy) state.downloadAndInstallUpdate() }
                }
                if (state.updateStatus.isNotEmpty()) {
                    Text(state.updateStatus, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        SectionCard(title = "أمان وإيقاف طارئ") {
            SecondaryAction("إيقاف طارئ لكل شيء", Modifier.fillMaxWidth()) {
                state.emergencyStop()
            }
        }

        SectionCard(title = "حول") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                AboutRow("Hermes Android", state.appVersionText)
                AboutRow("المزوّد الحالي", state.provider.ifBlank { "—" })
                AboutRow("النموذج الحالي", state.modelName.ifBlank { "—" })
                AboutRow(
                    "اتجاه الواجهة",
                    if (state.rtl) "عربي (RTL)" else "إنجليزي (LTR)"
                )
                AboutRow(
                    "المهارات",
                    "${state.skills.size} مهارة مسجّلة"
                )
                AboutRow(
                    "المهام المجدولة",
                    "${state.cronTasks.count { it.enabled }} مفعّلة من ${state.cronTasks.size}"
                )
                AboutRow(
                    "البوابات",
                    "${state.gateways.count { it.enabled }} مفعّلة من ${state.gateways.size}"
                )
            }
        }

        Spacer(Modifier.height(HermesSpacing.xxl))
    }
}

/**
 * نص بدء واضح (onboarding): ما يحدث تلقائياً، وما على المستخدم
 * فعله مرة واحدة، وأين يجد كل شيء. بلا وعود بميزات غير موجودة.
 */
@Composable
private fun OnboardingCard() {
    SectionCard(title = "البدء السريع") {
        Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
            OnboardingStep(
                "1",
                "أول تشغيل يثبّت Ubuntu وHermes تلقائياً داخل التطبيق — " +
                    "تابع التقدم في الأعلى وفي الإشعارات، ولا تحذف التطبيق " +
                    "أثناء التثبيت."
            )
            OnboardingStep(
                "2",
                "من «المزوّدون والنماذج» بالأسفل اختر مزوّداً، أدخل مفتاح " +
                    "API الخاص بك، واختر نموذجاً. بدون هذه الخطوة لا يستطيع " +
                    "الوكيل الرد."
            )
            OnboardingStep(
                "3",
                "اسأل من «المحادثة» وسيعمل الوكيل بأدواته داخل Ubuntu. " +
                    "مشاريع الويب تظهر في «المعاينة» على localhost، والمهام " +
                    "المجدولة تعمل في الخلفية وتُعلمك عند اكتمالها."
            )
            Text(
                "لعمل موثوق بالخلفية: امنح إذن الإشعارات واستثناء " +
                    "البطارية من قسم «الأذونات والتخزين» بالأسفل.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OnboardingStep(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(24.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                number,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(HermesSpacing.sm))
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * زر منح إشعارات فعلي: يطلب إذن POST_NOTIFICATIONS مباشرة، فإن
 * رُفض أو كانت الإشعارات معطّلة من النظام يفتح صفحة إشعارات
 * التطبيق في إعدادات الجهاز (لا إعادة طلب بلا جدوى).
 */
@Composable
private fun NotificationGrantButton(state: HermesUiState) {
    val context = LocalContext.current
    var deniedOnce by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        state.refreshStatus()
        // ممنوح كإذن لكن معطّل من إعدادات النظام = يحتاج صفحة النظام.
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
            if (deniedOnce || Build.VERSION.SDK_INT < 33)
                "فتح إعدادات إشعارات التطبيق"
            else "منح إذن الإشعارات",
            Modifier.fillMaxWidth()
        ) {
            if (Build.VERSION.SDK_INT >= 33 && !deniedOnce) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                openSystemSettings()
            }
        }
        Text(
            "بدون الإذن لن تصلك تنبيهات اكتمال المهام والتثبيت وطلبات " +
                "الموافقة أثناء عمل Hermes بالخلفية.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatusCard(state: HermesUiState) {
    Card(
        shape = RoundedCornerShape(HermesRadius.xxl),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )
    ) {
        Column(
            Modifier.fillMaxWidth().padding(HermesSpacing.card),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(state.gatewayState)
                Spacer(Modifier.width(HermesSpacing.sm))
                Text("Gateway",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f))
                StatusChip(state.gatewayState)
            }
            Text(
                "Hermes Android ${state.appVersionText} · Ubuntu/PRoot",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun <T> AppearanceBlock(
    label: String,
    options: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
        Text(label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            options.forEach { (optLabel, optValue) ->
                val isSelected = optValue == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(optValue) },
                    label = { Text(optLabel) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true, selected = isSelected,
                        borderColor = MaterialTheme.colorScheme.outlineVariant,
                        selectedBorderColor = Color.Transparent
                    )
                )
            }
        }
    }
}

@Composable
private fun SettingsNavCard(
    icon: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(HermesRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics {
            contentDescription = "$title — $subtitle"
            role = Role.Button
        }
    ) {
        Row(
            Modifier.padding(
                horizontal = HermesSpacing.md, vertical = HermesSpacing.md
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                HermesIcon(icon, title,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(HermesSpacing.md))
            Column(Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold)
                Text(subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            HermesForwardChevron()
        }
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = HermesSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f))
        Spacer(Modifier.width(HermesSpacing.md))
        Text(value, style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * بطاقة اختيار لون التمييز — تُمرَّر كـ[accentSlot] من HermesApp
 * لأن الاختيار محفوظ في SharedPreferences على مستوى التطبيق.
 */
@Composable
fun AccentPickerCard(
    selected: HermesAccentOption,
    onPick: (HermesAccentOption) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        hermesAccentOptions.forEach { option ->
            val isSelected = option.id == selected.id
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .background(option.primary)
                    .clickable { onPick(option) }
                    .semantics {
                        contentDescription =
                            "لون ${option.labelAr}${if (isSelected) " — محدد" else ""}"
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    HermesIcon(HermesIcons.Check, "محدد",
                        modifier = Modifier.size(20.dp),
                        tint = Color.White)
                }
            }
        }
    }
}