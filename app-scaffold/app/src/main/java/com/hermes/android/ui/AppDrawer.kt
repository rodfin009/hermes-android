// ===== app-scaffold/app/src/main/java/com/hermes/android/ui/AppDrawer.kt =====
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private data class DrawerEntrySpec(
    val route: HermesRoute,
    @DrawableRes val icon: Int,
    val title: String,
    val keywords: String
)

private val MAIN_ENTRIES = listOf(
    HermesRoute.CHAT,
    HermesRoute.TASKS,
    HermesRoute.SKILLS,
    HermesRoute.MORE
)

private val SETUP_ENTRIES = listOf(
    HermesRoute.PROVIDERS,
    HermesRoute.GATEWAYS,
    HermesRoute.PREVIEW,
    HermesRoute.TERMINAL,
    HermesRoute.SETTINGS
)

private fun keywordsFor(route: HermesRoute): String = when (route) {
    HermesRoute.CHAT -> "chat محادثة دردشة تفكير نموذج"
    HermesRoute.PREVIEW -> "معاينة localhost webview منفذ مشروع"
    HermesRoute.TASKS -> "مهام cron عمليات وكلاء"
    HermesRoute.SKILLS -> "مهارات ذاكرة skills memory جلسات"
    HermesRoute.MORE -> "حالة نظام ubuntu gateway تثبيت"
    HermesRoute.SETTINGS -> "إعدادات مظهر أذونات تحديث بطارية"
    HermesRoute.PROVIDERS -> "مزودون نماذج مفاتيح api openai anthropic"
    HermesRoute.GATEWAYS -> "بوابات telegram discord slack mcp"
    HermesRoute.TERMINAL -> "طرفية bash shell أوامر"
}

private fun badgeFor(state: HermesUiState, route: HermesRoute): String? = when (route) {
    HermesRoute.PREVIEW -> if (state.previewOpen) ":${state.previewPort}" else null
    HermesRoute.TASKS -> state.cronTasks.count { it.enabled }.takeIf { it > 0 }?.toString()
    HermesRoute.SKILLS -> state.skills.size.takeIf { it > 0 }?.toString()
    else -> null
}

@Composable
fun AppDrawerContent(
    state: HermesUiState,
    currentRoute: HermesRoute,
    onNavigate: (HermesRoute) -> Unit,
    onNewChat: () -> Unit
) {
    var query by remember { mutableStateOf("") }

    fun spec(route: HermesRoute) = DrawerEntrySpec(
        route,
        route.iconRes(),
        route.labelAr(),
        keywordsFor(route)
    )

    val main = MAIN_ENTRIES.map(::spec)
    val setup = SETUP_ENTRIES.map(::spec)

    fun filter(list: List<DrawerEntrySpec>) =
        if (query.isBlank()) list
        else list.filter {
            it.title.contains(query, true) || it.keywords.contains(query, true)
        }

    val filteredMain = filter(main)
    val filteredSetup = filter(setup)
    val searching = query.isNotBlank()

    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val drawerShape = if (rtl) {
        RoundedCornerShape(topEnd = HermesRadius.drawer, bottomEnd = HermesRadius.drawer)
    } else {
        RoundedCornerShape(topStart = HermesRadius.drawer, bottomStart = HermesRadius.drawer)
    }

    ModalDrawerSheet(
        modifier = Modifier.fillMaxWidth(HermesLayout.DRAWER_WIDTH_FRACTION),
        drawerShape = drawerShape,
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                Modifier.padding(
                    start = HermesSpacing.xxl,
                    end = HermesSpacing.xxl,
                    top = HermesSpacing.xl,
                    bottom = HermesSpacing.sm
                )
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Provider logo only; no robot artwork.
                    ProviderLogo(
                        providerId = state.providerId(),
                        displayName = state.provider,
                        size = 48.dp
                    )
                    Spacer(Modifier.width(HermesSpacing.md))
                    Column(Modifier.weight(1f)) {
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
                                "Gateway ${state.gatewayState.label} · ${state.provider.ifBlank { "بلا مزوّد" }}",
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
                    HermesIconButton(
                        HermesIcons.NewChat,
                        "محادثة جديدة",
                        onClick = {
                            query = ""
                            onNewChat()
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Spacer(Modifier.height(HermesSpacing.sm))
                Text(
                    "محادثة ومشاريع ومهام مجدولة تعمل في الخلفية داخل Ubuntu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = HermesSpacing.lg)
                    .height(HermesIconSize.touchTarget)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(start = HermesSpacing.lg, end = HermesSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HermesIcon(
                    HermesIcons.Search,
                    null,
                    modifier = Modifier.size(HermesIconSize.compact),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(HermesSpacing.sm))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            "بحث في الأقسام",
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
                            .semantics { contentDescription = "بحث في أقسام Hermes" }
                    )
                }
                if (query.isNotEmpty()) {
                    HermesIconButton(
                        HermesIcons.Close,
                        "مسح البحث",
                        onClick = { query = "" },
                        containerColor = Color.Transparent
                    )
                }
            }

            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = HermesSpacing.md),
                verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
            ) {
                if (filteredMain.isEmpty() && filteredSetup.isEmpty()) {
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

                if (filteredMain.isNotEmpty()) {
                    DrawerSectionTitle(if (searching) "نتائج البحث" else "الأقسام")
                    filteredMain.forEach { entry ->
                        DrawerEntry(
                            entry,
                            currentRoute,
                            badgeFor(state, entry.route)
                        ) {
                            query = ""
                            onNavigate(entry.route)
                        }
                    }
                }

                if (filteredSetup.isNotEmpty()) {
                    DrawerSectionTitle(
                        if (searching) "نتائج البحث — الضبط والأدوات" else "الضبط والأدوات"
                    )
                    filteredSetup.forEach { entry ->
                        DrawerEntry(
                            entry,
                            currentRoute,
                            badgeFor(state, entry.route)
                        ) {
                            query = ""
                            onNavigate(entry.route)
                        }
                    }
                }

                Spacer(Modifier.height(HermesSpacing.md))
            }
        }
    }
}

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
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                this.selected = selected
                contentDescription = if (badge != null) "${entry.title}، $badge" else entry.title
            }
    ) {
        Row(
            Modifier
                .defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HermesIconTile(
                entry.icon,
                null,
                size = 36.dp,
                iconSize = 18.dp,
                active = selected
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