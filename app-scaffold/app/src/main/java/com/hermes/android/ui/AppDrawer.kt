package com.hermes.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * وجهات التطبيق كما تظهر في الدرج وشريط التنقّل العائم.
 * أوسع من [Destination] القديم: المحادثة الرئيسية ([CHAT]) منفصلة عن
 * حالة النظام والإجراءات ([SYSTEM])، والمزوّدون ([PROVIDERS]) وجهة
 * إعدادات مستقلة. الطرفية ([TERMINAL]) خيار داخل الإعدادات فقط.
 */
enum class HermesRoute {
    CHAT, SYSTEM, PREVIEW, TASKS, MORE,
    PROVIDERS, SKILLS, GATEWAYS, TERMINAL, SETTINGS
}

private data class DrawerEntrySpec(
    val route: HermesRoute,
    @DrawableRes val icon: Int,
    val title: String,
    val keywords: String = ""
)

/**
 * القائمة الجانبية بترتيب Muse (research/muse-ui-design.md §3):
 * اسم التطبيق أعلى، أقسام بعناوين صغيرة رمادية، عنصر نشط بخلفية pill
 * بعرض القائمة وغير النشط بخلفية شفافة، وصف سفلي ثابت: ترس إعدادات
 * دائري + بحث pill + زر إنشاء دائري. الإعدادات ليست عنصر قائمة.
 * كل الأيقونات Lucide حقيقية من [HermesIcons] (24dp، أهداف لمس 48dp).
 * بدون أي شعار/علامة منسوخة — الهوية نصية «Hermes» بألوان التطبيق نفسه.
 *
 * البحث حقيقي: يرشّح عناصر الدرج بالعنوان والكلمات المفتاحية.
 */
@Composable
fun AppDrawerContent(
    state: HermesUiState,
    route: HermesRoute,
    onNavigate: (HermesRoute) -> Unit,
    onNewChat: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    val mainSection = listOf(
        DrawerEntrySpec(HermesRoute.CHAT, HermesIcons.Chat, "المحادثة الرئيسية", "chat محادثة"),
        DrawerEntrySpec(HermesRoute.SYSTEM, HermesIcons.System, "حالة النظام والإجراءات", "ubuntu تثبيت نسخ فحص"),
        DrawerEntrySpec(HermesRoute.PREVIEW, HermesIcons.Preview, "معاينة localhost", "nextjs vite منفذ"),
        DrawerEntrySpec(HermesRoute.TASKS, HermesIcons.Tasks, "مهام وعمليات", "cron وكلاء عمليات"),
        DrawerEntrySpec(HermesRoute.MORE, HermesIcons.More, "المزيد — كل القدرات", "قدرات")
    )
    val settingsSection = listOf(
        DrawerEntrySpec(HermesRoute.PROVIDERS, HermesIcons.Providers, "المزوّدون والنماذج", "مفتاح api نموذج provider"),
        DrawerEntrySpec(HermesRoute.SKILLS, HermesIcons.Skills, "Skills وذاكرة", "مهارات memory جلسات"),
        DrawerEntrySpec(HermesRoute.GATEWAYS, HermesIcons.Gateways, "بوابات مراسلة", "telegram discord mcp"),
        // الطرفية خيار متقدم أخير داخل الإعدادات، لا قسم رئيسي.
        DrawerEntrySpec(HermesRoute.TERMINAL, HermesIcons.Terminal, "الطرفية (متقدم)", "terminal bash تشخيص")
    )

    fun badgeFor(entryRoute: HermesRoute): String? = when (entryRoute) {
        HermesRoute.PREVIEW -> if (state.previewOpen) ":${state.previewPort}" else null
        HermesRoute.TASKS -> state.cronTasks.count { it.enabled }
            .takeIf { it > 0 }?.toString()
        HermesRoute.SKILLS -> state.skills.size.takeIf { it > 0 }?.toString()
        HermesRoute.GATEWAYS -> state.gateways.count { it.enabled }
            .takeIf { it > 0 }?.toString()
        else -> null
    }

    // درج حبر الليل: 85% من عرض الشاشة وزاويتان حرتان 28dp،
    // وسطحه من الاتجاه البصري الحالي عبر colorScheme.
    ModalDrawerSheet(
        modifier = Modifier.fillMaxWidth(HermesLayout.DRAWER_WIDTH_FRACTION),
        drawerShape = RoundedCornerShape(
            topEnd = HermesRadius.drawer, bottomEnd = HermesRadius.drawer
        ),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxHeight()) {
            // اسم التطبيق نصياً أعلى القائمة + سطر حالة Gateway صغير.
            Column(
                Modifier.padding(
                    start = HermesSpacing.xxl, end = HermesSpacing.xxl,
                    top = HermesSpacing.xxxl, bottom = HermesSpacing.sm
                )
            ) {
                Text(
                    "Hermes",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(HermesSpacing.xs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(state.gatewayState)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Text(
                        "Gateway ${state.gatewayState.label} · ${state.provider}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    state.appVersionText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            // التنقّل يمسح البحث حتى لا تُفتح القائمة لاحقاً مرشّحة.
            val navigate: (HermesRoute) -> Unit = { query = ""; onNavigate(it) }
            val newChat: () -> Unit = { query = ""; onNewChat() }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = HermesSpacing.md),
                verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
            ) {
                if (query.isBlank()) {
                    DrawerSectionTitle("الأقسام")
                    mainSection.forEach { entry ->
                        DrawerEntry(entry, route, badgeFor(entry.route), navigate)
                    }
                    Spacer(Modifier.height(HermesSpacing.lg))
                    DrawerSectionTitle("إعدادات Hermes")
                    settingsSection.forEach { entry ->
                        DrawerEntry(entry, route, badgeFor(entry.route), navigate)
                    }
                } else {
                    val matches = (mainSection + settingsSection).filter {
                        it.title.contains(query, ignoreCase = true) ||
                            it.keywords.contains(query, ignoreCase = true)
                    }
                    DrawerSectionTitle("نتائج البحث")
                    if (matches.isEmpty()) {
                        Text(
                            "لا نتائج عن «$query»",
                            modifier = Modifier.padding(
                                horizontal = HermesSpacing.md,
                                vertical = HermesSpacing.sm
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    matches.forEach { entry ->
                        DrawerEntry(entry, route, badgeFor(entry.route), navigate)
                    }
                }
                Spacer(Modifier.height(HermesSpacing.sm))
            }

            HorizontalDivider(
                Modifier.padding(horizontal = HermesSpacing.lg),
                color = MaterialTheme.colorScheme.surfaceVariant
            )

            // الصف السفلي الثابت: ترس إعدادات + بحث pill + إنشاء.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = HermesSpacing.lg,
                        vertical = HermesSpacing.md
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
            ) {
                HermesIconButton(
                    icon = HermesIcons.Settings,
                    contentDescription = "الإعدادات",
                    onClick = { navigate(HermesRoute.SETTINGS) },
                    containerColor = if (route == HermesRoute.SETTINGS)
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (route == HermesRoute.SETTINGS)
                        MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )

                // بحث pill فعلي يرشّح عناصر القائمة.
                Row(
                    Modifier
                        .weight(1f)
                        .height(HermesIconSize.touchTarget)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(start = HermesSpacing.lg, end = HermesSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HermesIcon(
                        icon = HermesIcons.Search,
                        contentDescription = "بحث",
                        modifier = Modifier.size(HermesIconSize.compact),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                "بحث",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics {
                                    contentDescription = "بحث في أقسام Hermes"
                                }
                        )
                    }
                    if (query.isNotEmpty()) {
                        // هدف لمس كامل 48dp داخل حبة البحث نفسها.
                        HermesIconButton(
                            icon = HermesIcons.Close,
                            contentDescription = "مسح البحث",
                            onClick = { query = "" },
                            containerColor = Color.Transparent,
                            contentColor =
                                MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HermesIconButton(
                    icon = HermesIcons.NewChat,
                    contentDescription = "محادثة جديدة",
                    onClick = { newChat() },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }

        }
    }
}

/** عنوان قسم صغير رمادي كما في ترتيب Muse. */
@Composable
private fun DrawerSectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(
            start = HermesSpacing.md,
            top = HermesSpacing.md,
            bottom = HermesSpacing.xs
        ),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * عنصر قائمة: أيقونة Lucide 24dp + نص، والنشط بخلفية pill بعرض
 * القائمة وغير النشط بخلفية شفافة تماماً حتى لا يبدو كبطاقة.
 */
@Composable
private fun DrawerEntry(
    entry: DrawerEntrySpec,
    current: HermesRoute,
    badge: String?,
    onNavigate: (HermesRoute) -> Unit
) {
    val selected = entry.route == current
    Surface(
        onClick = { onNavigate(entry.route) },
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                this.selected = selected
                contentDescription = entry.title
            }
    ) {
        Row(
            Modifier
                .defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .padding(
                    horizontal = HermesSpacing.lg,
                    vertical = HermesSpacing.sm
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HermesIcon(
                icon = entry.icon,
                contentDescription = entry.title,
                modifier = Modifier.size(HermesIconSize.standard),
                tint = if (selected)
                    MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(HermesSpacing.md))
            Text(
                entry.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        badge,
                        modifier = Modifier.padding(
                            horizontal = HermesSpacing.sm,
                            vertical = HermesSpacing.xs
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}
