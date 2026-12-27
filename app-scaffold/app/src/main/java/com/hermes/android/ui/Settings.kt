// ===== ui/Settings.kt =====
package com.hermes.android.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
private fun SimpleScreenTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold
    )
}

/** قسم بسيط بلا بطاقة داخل بطاقة، وبلا شريط بنفسجي وبلا وصف شرحي افتراضي. */
@Composable
private fun PlainSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        content()
    }
}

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

    val pageGradient = Brush.verticalGradient(
        0f to MaterialTheme.colorScheme.surface,
        0.45f to MaterialTheme.colorScheme.surfaceContainerLow,
        1f to MaterialTheme.colorScheme.surface
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(pageGradient)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.md),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.lg)
    ) {
        SimpleScreenTitle("الإعدادات")
        OnboardingCard()

        PlainSection("المظهر") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
                val themes = listOf(
                    Triple("حبر الليل", HermesThemeMode.DARK, VisualDirection.NIGHT_INK),
                    Triple("ورق النهار", HermesThemeMode.LIGHT, VisualDirection.PAPER_DAY),
                    Triple("فوسفور", HermesThemeMode.DARK, VisualDirection.PHOSPHOR),
                    Triple("حسب النظام", HermesThemeMode.SYSTEM, VisualDirection.NIGHT_INK)
                )
                val selectedIndex = when {
                    state.themeMode == HermesThemeMode.SYSTEM -> 3
                    direction == VisualDirection.PAPER_DAY -> 1
                    direction == VisualDirection.PHOSPHOR -> 2
                    else -> 0
                }
                fun applyTheme(i: Int) {
                    val (_, mode, dir) = themes[i]
                    applyThemeMode(mode)
                    onDirection(dir)
                }
                Text(
                    "السمة",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                    ) {
                        ThemeChip(
                            themes[0].first,
                            selectedIndex == 0,
                            Modifier.weight(1f)
                        ) { applyTheme(0) }
                        ThemeChip(
                            themes[1].first,
                            selectedIndex == 1,
                            Modifier.weight(1f)
                        ) { applyTheme(1) }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                    ) {
                        ThemeChip(
                            themes[2].first,
                            selectedIndex == 2,
                            Modifier.weight(1f)
                        ) { applyTheme(2) }
                        ThemeChip(
                            themes[3].first,
                            selectedIndex == 3,
                            Modifier.weight(1f)
                        ) { applyTheme(3) }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
                    Text(
                        "لون التمييز",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    accentSlot()
                }
            }
        }

        PlainSection("تطبيق Hermes") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
                SettingsNavCard(
                    HermesIcons.Providers,
                    "المزوّدون والنماذج",
                    "${hermesProviders.size - 1} + Custom — مفاتيح واكتشاف"
                ) { go(HermesRoute.PROVIDERS) }
                SettingsNavCard(
                    HermesIcons.Skills,
                    "المهارات والذاكرة",
                    "مهارات الوكيل وذاكرته"
                ) { go(HermesRoute.SKILLS) }
                SettingsNavCard(
                    HermesIcons.Gateways,
                    "بوابات المراسلة",
                    "Telegram · Discord · MCP"
                ) { go(HermesRoute.GATEWAYS) }
            }
        }

        PlainSection("متقدم") {
            SettingsNavCard(
                HermesIcons.Terminal,
                "الطرفية",
                "bash داخل Ubuntu"
            ) { go(HermesRoute.TERMINAL) }
        }

        PlainSection("التشغيل بالخلفية") {
            Column {
                ToggleRow(
                    "خدمة دائمة",
                    "إشعار دائم",
                    state.backgroundAlways
                ) { state.updateBackgroundAlways(it) }
                ToggleRow(
                    "WakeLock",
                    "إبقاء المعالج مستيقظاً",
                    state.wakeLock
                ) { state.updateWakeLock(it) }
                ToggleRow(
                    "بدء عند الإقلاع",
                    "بعد فتح القفل",
                    state.bootStart
                ) { state.updateBootStart(it) }
                ToggleRow(
                    "إشعارات المهام",
                    "اكتمال المهام والموافقات",
                    state.taskNotifications
                ) { enabled ->
                    state.updateTaskNotifications(enabled)
                    if (enabled) {
                        HermesForegroundService.ensureChannels(context)
                    } else {
                        context.getSystemService(NotificationManager::class.java)
                            .deleteNotificationChannel(HermesForegroundService.CHANNEL_TASKS)
                    }
                }
                ToggleRow(
                    "اتجاه عربي RTL",
                    "قلب الواجهة فوراً",
                    state.rtl
                ) {
                    Prefs.setRtl(context, it)
                    state.rtl = it
                }
            }
        }

        PlainSection("الأذونات والتخزين") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                AboutRow(
                    "إشعارات",
                    if (state.notificationsGranted) "ممنوح" else "غير ممنوح"
                )
                if (!state.notificationsGranted) NotificationGrantButton(state)
                AboutRow(
                    "استثناء البطارية",
                    if (state.batteryExempt) "ممنوح" else "غير ممنوح"
                )
                if (!state.batteryExempt) {
                    SecondaryAction(
                        "طلب استثناء البطارية",
                        Modifier.fillMaxWidth()
                    ) { state.requestBatteryExemption() }
                }
                ToggleRow(
                    "مشاركة تخزين الهاتف",
                    "غير مفعّلة",
                    state.storageShared,
                    enabled = false
                ) { }
                Text(
                    state.storageText.ifEmpty { "حجم Ubuntu وHermes يظهر بعد التثبيت." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SecondaryAction(
                    "نسخ احتياطي لبيانات Hermes",
                    Modifier.fillMaxWidth()
                ) { state.backup() }
                Text(
                    "النسخة داخل /root/projects.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        PlainSection("التحديثات") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                Text(
                    state.appVersionText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                    SecondaryAction(
                        "فحص التطبيق",
                        Modifier.weight(1f),
                        enabled = !state.updateBusy
                    ) { state.checkForUpdate() }
                    SecondaryAction(
                        "تحديث السكربتات",
                        Modifier.weight(1f),
                        enabled = !state.updateBusy
                    ) { state.updateScripts() }
                }
                if (state.pendingUpdate != null) {
                    PrimaryAction(
                        "تنزيل وتثبيت ${state.pendingUpdate?.versionName ?: ""}",
                        Modifier.fillMaxWidth(),
                        enabled = !state.updateBusy
                    ) { state.downloadAndInstallUpdate() }
                }
                if (state.updateStatus.isNotEmpty()) {
                    Text(
                        state.updateStatus,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        PlainSection("أمان وإيقاف طارئ") {
            SecondaryAction(
                "إيقاف طارئ لكل شيء",
                Modifier.fillMaxWidth()
            ) { state.emergencyStop() }
            Text(
                "يوقف المحادثة والبوابة والطرفية والخدمة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        PlainSection("حول") {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                AboutRow("Hermes Android", state.appVersionText)
                AboutRow("المزوّد الحالي", state.provider.ifBlank { "—" })
                AboutRow("النموذج الحالي", state.modelName.ifBlank { "—" })
                AboutRow("اتجاه الواجهة", if (state.rtl) "عربي (RTL)" else "إنجليزي (LTR)")
                AboutRow("المهارات", "${state.skills.size} مهارة")
                AboutRow(
                    "المهام المجدولة",
                    "${state.cronTasks.count { it.enabled }} / ${state.cronTasks.size}"
                )
                AboutRow(
                    "البوابات",
                    "${state.gateways.count { it.enabled }} / ${state.gateways.size}"
                )
            }
        }
        Spacer(Modifier.height(HermesSpacing.xxl))
    }
}

@Composable
private fun OnboardingCard() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val chevron by animateFloatAsState(
        if (expanded) 180f else 0f,
        tween(200),
        label = "onboardChevron"
    )
    Surface(
        shape = RoundedCornerShape(HermesRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .defaultMinSize(minHeight = 52.dp)
                    .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm)
                    .semantics {
                        contentDescription = if (expanded) "طي البدء السريع" else "عرض البدء السريع"
                        role = Role.Button
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                HermesIcon(
                    HermesIcons.Info,
                    null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(HermesSpacing.md))
                Text(
                    "البدء السريع",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                HermesIcon(
                    HermesIcons.Expand,
                    null,
                    modifier = Modifier.size(18.dp).rotate(chevron),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
            ) {
                Column(
                    Modifier.padding(
                        start = HermesSpacing.lg,
                        end = HermesSpacing.lg,
                        bottom = HermesSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                ) {
                    OnboardingStep("1", "التثبيت تلقائي — تابع «حالة النظام».")
                    OnboardingStep("2", "اختر المزوّد والنموذج من زر النموذج أعلى الشاشة.")
                    OnboardingStep("3", "اسأل من «المحادثة»؛ الوكيل يعمل بأدواته.")
                    Text(
                        "لعمل موثوق بالخلفية: الإشعارات واستثناء البطارية.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingStep(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(hermesAccentBrush()),
            contentAlignment = Alignment.Center
        ) {
            Text(
                number,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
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

@Composable
private fun NotificationGrantButton(state: HermesUiState) {
    val context = LocalContext.current
    var deniedOnce by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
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
            if (deniedOnce || Build.VERSION.SDK_INT < 33)
                "فتح إعدادات الإشعارات"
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
            "بدون الإذن لا تصلك تنبيهات المهام.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ThemeChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = tween(90),
        label = "themeChipScale"
    )

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(HermesRadius.md),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        shadowElevation = if (selected) 6.dp else 2.dp,
        modifier = modifier
            .heightIn(min = 44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                contentDescription = if (selected) "سمة $label — محددة" else "سمة $label"
                role = Role.Button
            }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = HermesSpacing.sm, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                HermesIcon(HermesIcons.Check, null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** صف تنقل بلا Surface داخلية — يمنع البطاقة داخل البطاقة. */
@Composable
private fun SettingsNavCard(
    icon: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = HermesSpacing.sm, vertical = HermesSpacing.sm)
            .semantics {
                contentDescription = "$title — $subtitle"
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIcon(
            icon,
            null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(HermesSpacing.md))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HermesForwardChevron()
    }
}

@Composable
private fun AboutRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = HermesSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(HermesSpacing.md))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentPickerCard(
    selected: HermesAccentOption,
    onPick: (HermesAccentOption) -> Unit
) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        hermesAccentOptions.forEach { option ->
            val isSelected = option.id == selected.id
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.93f else 1f,
                animationSpec = tween(90),
                label = "accentScale"
            )

            Box(
                Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = if (isSelected) 5.dp else 1.5.dp,
                        shape = CircleShape,
                        clip = false
                    )
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(option.primary, option.gradientPartner)))
                    .then(
                        if (isSelected) {
                            Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        interactionSource = interaction,
                        indication = null
                    ) { onPick(option) }
                    .semantics {
                        contentDescription = "لون ${option.labelAr}${if (isSelected) " — محدد" else ""}"
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    HermesIcon(
                        HermesIcons.Check,
                        null,
                        modifier = Modifier.size(20.dp),
                        tint = Color.White
                    )
                }
            }
        }
    }
}