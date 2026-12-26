package com.hermes.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    val glyph: String,
    val title: String,
    val keywords: String = ""
)

/**
 * القائمة الجانبية بترتيب Muse (research/muse-ui-design.md §3):
 * اسم التطبيق أعلى، أقسام بعناوين صغيرة رمادية، عنصر نشط بخلفية pill
 * بعرض القائمة، وصف سفلي ثابت: ترس إعدادات دائري + بحث pill + زر
 * إنشاء دائري. الإعدادات ليست عنصر قائمة. بدون أي شعار/علامة منسوخة —
 * الهوية نصية «Hermes» بألوان التطبيق نفسه.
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
        DrawerEntrySpec(HermesRoute.CHAT, "◉", "المحادثة الرئيسية", "chat محادثة"),
        DrawerEntrySpec(HermesRoute.SYSTEM, "⬢", "حالة النظام والإجراءات", "ubuntu تثبيت نسخ فحص"),
        DrawerEntrySpec(HermesRoute.PREVIEW, "◎", "معاينة localhost", "nextjs vite منفذ"),
        DrawerEntrySpec(HermesRoute.TASKS, "◷", "مهام وعمليات", "cron وكلاء عمليات"),
        DrawerEntrySpec(HermesRoute.MORE, "⋯", "المزيد — كل القدرات", "قدرات")
    )
    val settingsSection = listOf(
        DrawerEntrySpec(HermesRoute.PROVIDERS, "✧", "المزوّدون والنماذج", "مفتاح api نموذج provider"),
        DrawerEntrySpec(HermesRoute.SKILLS, "✦", "Skills وذاكرة", "مهارات memory جلسات"),
        DrawerEntrySpec(HermesRoute.GATEWAYS, "⇄", "بوابات مراسلة", "telegram discord mcp"),
        // الطرفية خيار متقدم أخير داخل الإعدادات، لا قسم رئيسي.
        DrawerEntrySpec(HermesRoute.TERMINAL, ">_", "الطرفية (متقدم)", "terminal bash تشخيص")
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

    ModalDrawerSheet(
        modifier = Modifier.fillMaxWidth(0.85f),
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxHeight()) {
            // اسم التطبيق نصياً أعلى القائمة + سطر حالة Gateway صغير.
            Column(
                Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 8.dp)
            ) {
                Text(
                    "Hermes",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(state.gatewayState)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Gateway ${state.gatewayState.label} · ${state.provider}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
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
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (query.isBlank()) {
                    DrawerSectionTitle("الأقسام")
                    mainSection.forEach { entry ->
                        DrawerEntry(entry, route, badgeFor(entry.route), navigate)
                    }
                    Spacer(Modifier.height(14.dp))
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
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    matches.forEach { entry ->
                        DrawerEntry(entry, route, badgeFor(entry.route), navigate)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            HorizontalDivider(
                Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            )

            // الصف السفلي الثابت: ترس إعدادات + بحث pill + إنشاء.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircleButton(
                    glyph = "⚙",
                    description = "الإعدادات",
                    container = if (route == HermesRoute.SETTINGS)
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    content = if (route == HermesRoute.SETTINGS)
                        MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                ) { navigate(HermesRoute.SETTINGS) }

                // بحث pill فعلي يرشّح عناصر القائمة.
                Row(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "⌕",
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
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
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 16.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        Text(
                            "✕",
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { query = "" }
                                .padding(4.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                CircleButton(
                    glyph = "✎",
                    description = "محادثة جديدة",
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary
                ) { newChat() }
            }

        }
    }
}

@Composable
private fun CircleButton(
    glyph: String,
    description: String,
    container: androidx.compose.ui.graphics.Color,
    content: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = description }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(glyph, fontSize = 20.sp, color = content, fontWeight = FontWeight.Bold)
        }
    }
}

/** عنوان قسم صغير رمادي كما في ترتيب Muse. */
@Composable
private fun DrawerSectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** عنصر قائمة: أيقونة + نص، والنشط بخلفية pill بعرض القائمة. */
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
        else MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                Text(
                    entry.glyph,
                    fontSize = 17.sp,
                    maxLines = 1,
                    softWrap = false,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                entry.title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        badge,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}
