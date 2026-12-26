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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hermes.android.data.Prefs

private data class DrawerEntrySpec(
    val route: HermesRoute,
    @DrawableRes val icon: Int,
    val title: String,
    val keywords: String = ""
)

private fun keywordsFor(route: HermesRoute): String = when (route) {
    HermesRoute.CHAT -> "chat محادثة دردشة"
    HermesRoute.PREVIEW -> "معاينة localhost webview منفذ"
    HermesRoute.TASKS -> "مهام cron عمليات"
    HermesRoute.SKILLS -> "مهارات ذاكرة skills memory جلسات"
    HermesRoute.MORE -> "حالة نظام أكثر"
    else -> ""
}

private fun badgeFor(state: HermesUiState, route: HermesRoute): String? = when (route) {
    HermesRoute.PREVIEW -> if (state.previewOpen) ":${state.previewPort}" else null
    HermesRoute.TASKS -> state.cronTasks.count { it.enabled }
        .takeIf { it > 0 }?.toString()
    HermesRoute.SKILLS -> state.skills.size.takeIf { it > 0 }?.toString()
    else -> null
}

/**
 * قائمة جانبية واحدة بلا تكرار: تعرض الوجهات الخمس الأساسية فقط.
 * الإعدادات تُفتح من ترس أسفل القائمة (لا عنصر قائمة).
 * البحث يرشّح العناصر الخمسة بالعنوان والكلمات المفتاحية.
 */
@Composable
fun AppDrawerContent(
    state: HermesUiState,
    currentRoute: HermesRoute,
    onNavigate: (HermesRoute) -> Unit,
    onSettings: () -> Unit,
    onNewChat: () -> Unit
) {
    // الدرج يُركَّب مع أول إطار، فهو أبكر نقطة داخل ملفات الواجهة
    // لاسترجاع الثيم/RTL المحفوظين إلى الحالة (الافتراضي DARK وRTL).
    // الإعدادات تحفظ كل تغيير في Prefs، فإعادة الاسترجاع لا تُلغي شيئاً.
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        state.themeMode = HermesThemeMode.entries
            .firstOrNull { it.name == Prefs.themeModeName(context) }
            ?: HermesThemeMode.DARK
        state.rtl = Prefs.rtl(context)
        state.storageShared = Prefs.storageShared(context)
    }
    var query by remember { mutableStateOf("") }
    val allEntries = PRIMARY_ROUTES.map { route ->
        DrawerEntrySpec(route, route.iconRes(), route.labelAr(), keywordsFor(route))
    }
    val filtered = if (query.isBlank()) allEntries
    else allEntries.filter {
        it.title.contains(query, ignoreCase = true) ||
            it.keywords.contains(query, ignoreCase = true)
    }

    ModalDrawerSheet(
        modifier = Modifier.fillMaxWidth(HermesLayout.DRAWER_WIDTH_FRACTION),
        drawerShape = RoundedCornerShape(
            topEnd = HermesRadius.drawer, bottomEnd = HermesRadius.drawer
        ),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxHeight()) {
            Column(
                Modifier.padding(
                    start = HermesSpacing.xxl, end = HermesSpacing.xxl,
                    top = HermesSpacing.xxxl, bottom = HermesSpacing.sm
                )
            ) {
                Text("Hermes", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(HermesSpacing.xs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(state.gatewayState)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Text("Gateway ${state.gatewayState.label} · ${state.provider}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(state.appVersionText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1)
                Spacer(Modifier.height(HermesSpacing.xs))
                Text(
                    "وكيلك يعمل داخل Ubuntu على هاتفك: محادثة ومشاريع " +
                        "ومهام مجدولة تستمر في الخلفية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = HermesSpacing.md),
                verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
            ) {
                DrawerSectionTitle(if (query.isBlank()) "الأقسام" else "نتائج البحث")
                if (filtered.isEmpty()) {
                    Text("لا نتائج عن «$query»",
                        modifier = Modifier.padding(
                            horizontal = HermesSpacing.md, vertical = HermesSpacing.sm
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                filtered.forEach { entry ->
                    DrawerEntry(
                        entry = entry, current = currentRoute,
                        badge = badgeFor(state, entry.route)
                    ) { query = ""; onNavigate(entry.route) }
                }
                Spacer(Modifier.height(HermesSpacing.sm))
            }

            HorizontalDivider(
                Modifier.padding(horizontal = HermesSpacing.lg),
                color = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                Modifier.fillMaxWidth().padding(
                    horizontal = HermesSpacing.lg, vertical = HermesSpacing.md
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
            ) {
                HermesIconButton(
                    icon = HermesIcons.Settings,
                    contentDescription = "الإعدادات",
                    onClick = { query = ""; onSettings() },
                    containerColor = if (currentRoute == HermesRoute.SETTINGS ||
                        currentRoute in setOf(HermesRoute.PROVIDERS, HermesRoute.GATEWAYS,
                            HermesRoute.TERMINAL))
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = if (currentRoute == HermesRoute.SETTINGS ||
                        currentRoute in setOf(HermesRoute.PROVIDERS, HermesRoute.GATEWAYS,
                            HermesRoute.TERMINAL))
                        MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    Modifier.weight(1f).height(HermesIconSize.touchTarget)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(start = HermesSpacing.lg, end = HermesSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HermesIcon(HermesIcons.Search, "بحث",
                        modifier = Modifier.size(HermesIconSize.compact),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text("بحث",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().semantics {
                                contentDescription = "بحث في أقسام Hermes"
                            }
                        )
                    }
                    if (query.isNotEmpty()) {
                        HermesIconButton(
                            icon = HermesIcons.Close,
                            contentDescription = "مسح البحث",
                            onClick = { query = "" },
                            containerColor = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HermesIconButton(
                    icon = HermesIcons.NewChat,
                    contentDescription = "محادثة جديدة",
                    onClick = { query = ""; onNewChat() },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionTitle(text: String) {
    Text(text,
        modifier = Modifier.padding(
            start = HermesSpacing.md, top = HermesSpacing.md, bottom = HermesSpacing.xs
        ),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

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
        modifier = Modifier.fillMaxWidth().semantics {
            this.selected = selected
            contentDescription = entry.title
        }
    ) {
        Row(
            Modifier.defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HermesIcon(entry.icon, entry.title,
                modifier = Modifier.size(HermesIconSize.standard),
                tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(HermesSpacing.md))
            Text(entry.title, modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (badge != null) {
                Surface(shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(badge,
                        modifier = Modifier.padding(
                            horizontal = HermesSpacing.sm, vertical = HermesSpacing.xs
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
        }
    }
}