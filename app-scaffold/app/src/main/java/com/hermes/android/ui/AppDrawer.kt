package com.hermes.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private data class DrawerEntrySpec(
    val route: HermesRoute, @DrawableRes val icon: Int, val title: String
)

private val MAIN_ENTRIES = listOf(HermesRoute.CHAT, HermesRoute.TASKS, HermesRoute.SKILLS, HermesRoute.PREVIEW)
private val TOOL_ENTRIES = listOf(
    HermesRoute.PROVIDERS, HermesRoute.GATEWAYS, HermesRoute.TERMINAL,
    HermesRoute.MORE, HermesRoute.SETTINGS
)

private fun badgeFor(state: HermesUiState, route: HermesRoute): String? = when (route) {
    HermesRoute.PREVIEW -> if (state.previewOpen) ":${state.previewPort}" else null
    HermesRoute.TASKS -> state.cronTasks.count { it.enabled }.takeIf { it > 0 }?.toString()
    HermesRoute.SKILLS -> state.skills.size.takeIf { it > 0 }?.toString()
    else -> null
}

/**
 * الدرج: تنقّل فقط — بلا بحث لثمانية أقسام، بلا روبوت، بلا تكديس إصدار/مزوّد.
 * صفوف موحّدة الأسلوب (أيقونة مجردة + عنوان)، والنشط بحاوية ناعمة لا شريط عملاق.
 * أسفل الدرج: بطاقة Gateway الوحيدة للتحكم + سطر إصدار خافت.
 */
@Composable
fun AppDrawerContent(
    state: HermesUiState,
    currentRoute: HermesRoute,
    onNavigate: (HermesRoute) -> Unit,
    onNewChat: () -> Unit
) {
    fun spec(route: HermesRoute) = DrawerEntrySpec(route, route.iconRes(), route.labelAr())
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val drawerShape = if (rtl) RoundedCornerShape(topEnd = HermesRadius.drawer, bottomEnd = HermesRadius.drawer)
    else RoundedCornerShape(topStart = HermesRadius.drawer, bottomStart = HermesRadius.drawer)
    ModalNavigationSheet@ ModalDrawerSheet(
        modifier = Modifier.fillMaxWidth(HermesLayout.DRAWER_WIDTH_FRACTION),
        drawerShape = drawerShape,
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxHeight().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(
                    start = HermesSpacing.xl, end = HermesSpacing.xl,
                    top = HermesSpacing.lg, bottom = HermesSpacing.md
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProviderLogo(state.providerId(), state.provider, size = 40.dp)
                Spacer(Modifier.width(HermesSpacing.md))
                Column(Modifier.weight(1f)) {
                    Text("Hermes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        state.provider.ifBlank { "بلا مزوّد بعد" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                onClick = onNewChat,
                shape = RoundedCornerShape(HermesRadius.lg),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = HermesSpacing.lg)
                    .defaultMinSize(minHeight = HermesIconSize.touchTarget)
                    .semantics { contentDescription = "محادثة جديدة" }
            ) {
                Row(
                    Modifier.padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HermesIcon(HermesIcons.NewChat, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.width(HermesSpacing.md))
                    Text(
                        "محادثة جديدة",
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.height(HermesSpacing.md))
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState())
                    .padding(horizontal = HermesSpacing.md),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                DrawerSectionTitle("الأقسام")
                MAIN_ENTRIES.map(::spec).forEach { entry ->
                    DrawerEntry(entry, currentRoute, badgeFor(state, entry.route)) { onNavigate(entry.route) }
                }
                Spacer(Modifier.height(HermesSpacing.sm))
                DrawerSectionTitle("الضبط والأدوات")
                TOOL_ENTRIES.map(::spec).forEach { entry ->
                    DrawerEntry(entry, currentRoute, badgeFor(state, entry.route)) { onNavigate(entry.route) }
                }
                Spacer(Modifier.height(HermesSpacing.md))
            }
            Surface(
                shape = RoundedCornerShape(HermesRadius.lg),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth().padding(horizontal = HermesSpacing.lg)
            ) {
                Row(
                    Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusDot(state.gatewayState)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Column(Modifier.weight(1f)) {
                        Text("Gateway", style = MaterialTheme.typography.labelLarge)
                        Text(
                            state.gatewayState.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val running = state.gatewayState == RunState.RUNNING || state.gatewayState == RunState.STARTING
                    TextButton(
                        onClick = { state.toggleGateway() },
                        modifier = Modifier.defaultMinSize(minHeight = 44.dp).semantics {
                            contentDescription = if (running) "إيقاف Gateway" else "تشغيل Gateway"
                        }
                    ) {
                        Text(
                            if (running) "إيقاف" else "تشغيل",
                            fontWeight = FontWeight.SemiBold,
                            color = if (running) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Text(
                state.appVersionText,
                modifier = Modifier.padding(horizontal = HermesSpacing.xl, vertical = HermesSpacing.sm),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DrawerSectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = HermesSpacing.md, top = HermesSpacing.sm, bottom = HermesSpacing.xs),
        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun DrawerEntry(entry: DrawerEntrySpec, current: HermesRoute, badge: String?, onNavigate: (HermesRoute) -> Unit) {
    val selected = entry.route == current
    Surface(
        onClick = { onNavigate(entry.route) },
        shape = RoundedCornerShape(HermesRadius.lg),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        else androidx.compose.ui.graphics.Color.Transparent,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            this.selected = selected
            contentDescription = if (badge != null) "${entry.title}، $badge" else entry.title
        }
    ) {
        Row(
            Modifier.defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HermesIcon(
                entry.icon, null, modifier = Modifier.size(21.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(HermesSpacing.md))
            Text(
                entry.title, modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        badge,
                        modifier = Modifier.padding(horizontal = HermesSpacing.sm, vertical = HermesSpacing.xs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}