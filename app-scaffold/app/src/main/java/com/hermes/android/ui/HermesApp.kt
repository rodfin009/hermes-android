// ===== app/src/main/java/com/hermes/android/ui/HermesApp.kt =====
package com.hermes.android.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.launch

enum class HermesRoute { CHAT, PREVIEW, TASKS, SKILLS, MORE, SETTINGS, PROVIDERS, GATEWAYS, TERMINAL }

fun HermesRoute.iconRes(): Int = when (this) {
    HermesRoute.CHAT -> HermesIcons.Chat; HermesRoute.PREVIEW -> HermesIcons.Preview
    HermesRoute.TASKS -> HermesIcons.Tasks; HermesRoute.SKILLS -> HermesIcons.Skills
    HermesRoute.MORE -> HermesIcons.More; HermesRoute.SETTINGS -> HermesIcons.Settings
    HermesRoute.PROVIDERS -> HermesIcons.Providers; HermesRoute.GATEWAYS -> HermesIcons.Gateways
    HermesRoute.TERMINAL -> HermesIcons.Terminal
}

fun HermesRoute.labelAr(): String = when (this) {
    HermesRoute.CHAT -> "المحادثة"; HermesRoute.PREVIEW -> "المعاينة"
    HermesRoute.TASKS -> "المهام"; HermesRoute.SKILLS -> "المهارات"
    HermesRoute.MORE -> "حالة النظام"; HermesRoute.SETTINGS -> "الإعدادات"
    HermesRoute.PROVIDERS -> "المزوّدون والنماذج"; HermesRoute.GATEWAYS -> "البوابات"
    HermesRoute.TERMINAL -> "الطرفية"
}

private const val ACCENT_PREFS = "hermes_ui"
private const val ACCENT_KEY = "accent_color"
private const val DIRECTION_KEY = "visual_direction"

@Composable
fun HermesApp() {
    val appContext = LocalContext.current.applicationContext
    val activity = LocalContext.current as? ComponentActivity
    val state = remember(activity) {
        if (activity != null) ViewModelProvider(activity, object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST") return HermesUiState(appContext) as T
            }
        })[HermesUiState::class.java] else HermesUiState(appContext)
    }
    DisposableEffect(state) { onDispose { if (activity == null) state.dispose() } }

    var route by rememberSaveable { mutableStateOf(HermesRoute.CHAT) }
    var backStack by rememberSaveable(stateSaver = listSaver<List<HermesRoute>, String>(
        save = { s -> s.map { it.name } }, restore = { n -> n.map { HermesRoute.valueOf(it) } }
    )) { mutableStateOf<List<HermesRoute>>(emptyList()) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var modelSheetOpen by rememberSaveable { mutableStateOf(false) }
    var chatOptionsOpen by rememberSaveable { mutableStateOf(false) }
    var providerAutoEdit by rememberSaveable { mutableStateOf(false) }

    var accent by remember {
        val saved = appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE).getString(ACCENT_KEY, null)
        mutableStateOf(hermesAccentOptions.firstOrNull { it.id == saved } ?: hermesAccentOptions.first())
    }
    fun pickAccent(o: HermesAccentOption) {
        accent = o
        appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE).edit().putString(ACCENT_KEY, o.id).apply()
    }
    var direction by remember {
        val saved = appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE).getString(DIRECTION_KEY, null)
        mutableStateOf(VisualDirection.entries.firstOrNull { it.name == saved } ?: VisualDirection.NIGHT_INK)
    }
    fun pickDirection(o: VisualDirection) {
        direction = o
        appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE).edit().putString(DIRECTION_KEY, o.name).apply()
    }

    fun navigate(d: HermesRoute) { route = d; backStack = emptyList(); providerAutoEdit = false; scope.launch { drawerState.close() } }
    fun push(d: HermesRoute) { if (d != route) { backStack = backStack + route; route = d } }
    fun goBack() {
        val prev = backStack.lastOrNull()
        if (prev != null) { backStack = backStack.dropLast(1); route = prev } else route = HermesRoute.CHAT
    }
    fun newChat() { state.newChat(); state.banner = "بدأت محادثة جديدة."; navigate(HermesRoute.CHAT) }
    fun askAndGo(p: String) { if (state.askAgent(p)) navigate(HermesRoute.CHAT) }

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = !drawerState.isOpen && (backStack.isNotEmpty() || route != HermesRoute.CHAT)) { goBack() }

    HermesTheme(state.themeMode, direction) {
        val dark = hermesIsDark(state.themeMode, direction)
        val base = MaterialTheme.colorScheme
        val accentColors = base.copy(
            primary = if (dark) accent.primaryDark else accent.primary,
            onPrimary = if (dark) accent.onPrimaryDark else Color.White,
            primaryContainer = if (dark) accent.containerDark else accent.containerLight,
            onPrimaryContainer = if (dark) accent.onContainerDark else accent.onContainerLight,
            surfaceTint = if (dark) accent.primaryDark else accent.primary,
            inversePrimary = if (dark) accent.containerLight else accent.containerDark
        )
        MaterialTheme(colorScheme = accentColors, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
            val contentDirection = if (state.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalHermesAccent provides accent) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            CompositionLocalProvider(LocalLayoutDirection provides contentDirection) {
                                AppDrawerContent(state, route, ::navigate, ::newChat)
                            }
                        }
                    ) {
                        CompositionLocalProvider(LocalLayoutDirection provides contentDirection) {
                            Scaffold(
                                containerColor = MaterialTheme.colorScheme.background,
                                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                topBar = {
                                    HermesHeader(
                                        state, direction,
                                        onMenu = { scope.launch { drawerState.open() } },
                                        onIdentity = { navigate(HermesRoute.MORE) },
                                        onModel = { modelSheetOpen = true }
                                    )
                                }
                            ) { padding ->
                                val glowA = MaterialTheme.colorScheme.primary
                                val glowB = MaterialTheme.colorScheme.tertiary
                                Column(
                                    Modifier.fillMaxSize().padding(padding).drawBehind {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                listOf(glowA.copy(alpha = 0.07f), Color.Transparent),
                                                center = Offset(size.width * 0.15f, 0f), radius = size.width * 0.9f
                                            ),
                                            radius = size.width * 0.9f, center = Offset(size.width * 0.15f, 0f)
                                        )
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                listOf(glowB.copy(alpha = 0.05f), Color.Transparent),
                                                center = Offset(size.width * 0.9f, size.height), radius = size.width * 0.8f
                                            ),
                                            radius = size.width * 0.8f, center = Offset(size.width * 0.9f, size.height)
                                        )
                                    }
                                ) {
                                    Banner(state.banner) { state.banner = null }
                                    AnimatedContent(
                                        targetState = route,
                                        transitionSpec = {
                                            val order = HermesRoute.entries
                                            val forward = order.indexOf(targetState) >= order.indexOf(initialState)
                                            val dir = (if (forward) 1 else -1) * (if (state.rtl) -1 else 1)
                                            (fadeIn(tween(HermesMotion.ENTER_MS, easing = FastOutSlowInEasing)) +
                                                slideInHorizontally(tween(HermesMotion.ENTER_MS, easing = FastOutSlowInEasing)) { dir * it / 10 })
                                                .togetherWith(
                                                    fadeOut(tween(HermesMotion.EXIT_MS)) +
                                                        slideOutHorizontally(tween(HermesMotion.EXIT_MS)) { -dir * it / 14 }
                                                )
                                        }, label = "route"
                                    ) { dest ->
                                        when (dest) {
                                            HermesRoute.CHAT -> ChatScreen(
                                                state,
                                                onStop = { state.stopChat() },
                                                onOpenOptions = { chatOptionsOpen = true },
                                                onPreviewExpand = { push(HermesRoute.PREVIEW) },
                                                onReasoningClick = { state.cycleReasoning() }
                                            )
                                            HermesRoute.PREVIEW -> PreviewScreen(state, ::goBack, ::askAndGo)
                                            HermesRoute.TASKS -> TasksScreen(state, ::askAndGo)
                                            HermesRoute.SKILLS -> SkillsScreen(state, ::askAndGo)
                                            HermesRoute.MORE -> MoreScreen(state, ::navigate, ::askAndGo)
                                            HermesRoute.SETTINGS -> SettingsScreen(state, { push(it) }, direction, ::pickDirection) {
                                                AccentPickerCard(accent, ::pickAccent)
                                            }
                                            HermesRoute.PROVIDERS -> ProvidersScreen(
                                                initialProvider = state.provider,
                                                initialModel = state.modelName,
                                                autoEdit = providerAutoEdit,
                                                onSaved = { p, m ->
                                                    state.updateProvider(p); state.updateModel(m)
                                                    state.banner = "حُفظ المزوّد $p والنموذج $m."
                                                    providerAutoEdit = false
                                                },
                                                onBack = { providerAutoEdit = false; goBack() }
                                            )
                                            HermesRoute.GATEWAYS -> GatewaysScreen(state, ::askAndGo)
                                            HermesRoute.TERMINAL -> TerminalScreen(state)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                CompositionLocalProvider(LocalLayoutDirection provides contentDirection) {
                    if (chatOptionsOpen) {
                        ChatOptionsSheet(
                            state = state,
                            onDismiss = { chatOptionsOpen = false },
                            onOpenModelPicker = { chatOptionsOpen = false; modelSheetOpen = true },
                            onNewChat = { chatOptionsOpen = false; newChat() },
                            onOpenPreview = { chatOptionsOpen = false; push(HermesRoute.PREVIEW) },
                            onOpenSkills = { chatOptionsOpen = false; navigate(HermesRoute.SKILLS) },
                            onOpenSystem = { chatOptionsOpen = false; navigate(HermesRoute.MORE) }
                        )
                    }
                    if (modelSheetOpen) {
                        ModelPickerSheet(
                            state,
                            onDismiss = { modelSheetOpen = false },
                            onOpenProviders = {
                                modelSheetOpen = false
                                providerAutoEdit = true
                                push(HermesRoute.PROVIDERS)
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * ترويسة بسطر واحد لكل الشاشات: قائمة + هوية/حالة + نموذج + مفتاح Gateway.
 * كانت سطرين (~100dp) فتأكل مساحة المحادثة، والشاشات الفرعية تضيف عنوانها الخاص.
 * كل هدف لمس ≥ 48dp، والاسم الطويل يُقتطع بأمان على 320dp.
 */
@Composable
private fun HermesHeader(
    state: HermesUiState, direction: VisualDirection,
    onMenu: () -> Unit, onIdentity: () -> Unit, onModel: () -> Unit
) {
    val statusText = when {
        state.chatBusy -> "يعمل الآن…"
        state.gatewayState == RunState.RUNNING -> "جاهز"
        state.gatewayState == RunState.STARTING -> "يقلع…"
        state.gatewayState == RunState.ERROR -> "خطأ في Gateway"
        state.gatewayState == RunState.NOT_INSTALLED -> "غير مثبّت بعد"
        else -> "Gateway متوقف"
    }
    Row(
        Modifier.fillMaxWidth().statusBarsPadding()
            .padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIconButton(HermesIcons.Menu, "القائمة الجانبية", onMenu)
        Spacer(Modifier.width(HermesSpacing.xs))
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(HermesRadius.lg))
                .clickable(onClick = onIdentity)
                .defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .padding(horizontal = HermesSpacing.xs, vertical = HermesSpacing.xs)
                .semantics {
                    contentDescription = "Hermes، $statusText — اضغط لفتح حالة النظام"; role = Role.Button
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (state.chatBusy) {
                    val pulse = rememberInfiniteTransition(label = "identityPulse")
                    val ps by pulse.animateFloat(
                        1f, 1.45f, infiniteRepeatable(tween(HermesMotion.IDENTITY_PULSE_MS), RepeatMode.Restart), label = "ps"
                    )
                    val pa by pulse.animateFloat(
                        0.45f, 0f, infiniteRepeatable(tween(HermesMotion.IDENTITY_PULSE_MS), RepeatMode.Restart), label = "pa"
                    )
                    Box(Modifier.size(36.dp).scale(ps).alpha(pa).clip(CircleShape).background(direction.halo))
                }
                HermesIconTile(HermesIcons.Bot, null, size = 34.dp, iconSize = 18.dp, gradient = true, glow = state.chatBusy)
                Box(
                    Modifier.align(Alignment.BottomEnd).offset(3.dp, 3.dp).size(13.dp)
                        .clip(CircleShape).background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    StatusDot(if (state.chatBusy) RunState.STARTING else state.gatewayState)
                }
            }
            Spacer(Modifier.width(HermesSpacing.sm))
            Column(Modifier.weight(1f)) {
                Text("Hermes", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    statusText, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(HermesSpacing.xs))
        Surface(
            onClick = onModel,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier.defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .widthIn(max = 168.dp)
                .semantics {
                    contentDescription = "النموذج الحالي: ${state.modelName.ifBlank { "غير محدد" }} — اضغط لاختيار نموذج"
                    role = Role.Button
                }
        ) {
            Row(
                Modifier.padding(horizontal = HermesSpacing.sm, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProviderLogo(state.providerId(), state.provider, size = 18.dp)
                Text(
                    state.modelName.ifBlank { "اختر نموذجاً" },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                HermesIcon(HermesIcons.Expand, null, modifier = Modifier.size(12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(HermesSpacing.xs))
        GatewayPill(state)
    }
}

/** مفتاح Gateway موسوم نصياً: نقطة حالة + «تشغيل/إيقاف» — لا زر طاقة غامض. */
@Composable
private fun GatewayPill(state: HermesUiState) {
    val running = state.gatewayState == RunState.RUNNING
    val starting = state.gatewayState == RunState.STARTING
    val liveTint = MaterialTheme.semanticColors.success
    Surface(
        onClick = { state.toggleGateway() },
        shape = CircleShape,
        color = if (running) liveTint.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (running) liveTint.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier.semantics {
            contentDescription = if (running) "إيقاف Gateway" else "تشغيل Gateway"
            role = Role.Button
        }
    ) {
        Row(
            Modifier.defaultMinSize(minHeight = 44.dp).padding(horizontal = HermesSpacing.md, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusDot(state.gatewayState)
            Text(
                if (running) "إيقاف" else if (starting) "يقلع…" else "تشغيل",
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium,
                color = if (running) liveTint else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}