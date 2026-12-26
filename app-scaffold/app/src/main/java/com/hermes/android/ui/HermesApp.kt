package com.hermes.android.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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

/**
 * التنقل الموحد — بلا تكرار:
 *   5 وجهات أساسية في شريط pill السفلي والقائمة الجانبية معاً:
 *     المحادثة · المعاينة · المهام · المهارات · المزيد
 *   الإعدادات (وفيها المزوّدون/البوابات/الطرفية) تُفتح من ترس أسفل الدرج فقط.
 *   «المزيد» لوحة حالة النظام فقط — بلا تكرار للإعدادات.
 */
enum class HermesRoute {
    CHAT, PREVIEW, TASKS, SKILLS, MORE,
    SETTINGS, PROVIDERS, GATEWAYS, TERMINAL
}

val PRIMARY_ROUTES: List<HermesRoute> = listOf(
    HermesRoute.CHAT, HermesRoute.PREVIEW, HermesRoute.TASKS,
    HermesRoute.SKILLS, HermesRoute.MORE
)

fun HermesRoute.iconRes(): Int = when (this) {
    HermesRoute.CHAT -> HermesIcons.Chat
    HermesRoute.PREVIEW -> HermesIcons.Preview
    HermesRoute.TASKS -> HermesIcons.Tasks
    HermesRoute.SKILLS -> HermesIcons.Skills
    HermesRoute.MORE -> HermesIcons.More
    HermesRoute.SETTINGS -> HermesIcons.Settings
    HermesRoute.PROVIDERS -> HermesIcons.Providers
    HermesRoute.GATEWAYS -> HermesIcons.Gateways
    HermesRoute.TERMINAL -> HermesIcons.Terminal
}

fun HermesRoute.labelAr(): String = when (this) {
    HermesRoute.CHAT -> "المحادثة"
    HermesRoute.PREVIEW -> "المعاينة"
    HermesRoute.TASKS -> "المهام"
    HermesRoute.SKILLS -> "المهارات"
    HermesRoute.MORE -> "المزيد"
    HermesRoute.SETTINGS -> "الإعدادات"
    HermesRoute.PROVIDERS -> "المزوّدون والنماذج"
    HermesRoute.GATEWAYS -> "البوابات"
    HermesRoute.TERMINAL -> "الطرفية"
}

private const val ACCENT_PREFS = "hermes_ui"
private const val ACCENT_KEY = "accent_color"
private const val DIRECTION_KEY = "visual_direction"

@Composable
fun HermesApp() {
    val appContext = LocalContext.current.applicationContext
    // الحالة في ViewModel: تنجو من التدوير بلا تسرب (scope واحد، لا
    // حلقات صحة/مثبّت مكررة)، ويُلغى scope في onCleared عند الانتهاء
    // الحقيقي. خارج Activity (معاينة) نرجع لـremember+dispose.
    val activity = LocalContext.current as? ComponentActivity
    val state = remember(activity) {
        if (activity != null) {
            ViewModelProvider(activity, object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    @Suppress("UNCHECKED_CAST")
                    return HermesUiState(appContext) as T
                }
            })[HermesUiState::class.java]
        } else {
            HermesUiState(appContext)
        }
    }
    DisposableEffect(state) {
        onDispose { if (activity == null) state.dispose() }
    }
    var route by rememberSaveable { mutableStateOf(HermesRoute.CHAT) }
    var backStack by rememberSaveable(
        stateSaver = listSaver<List<HermesRoute>, String>(
            save = { stack -> stack.map { it.name } },
            restore = { names -> names.map { HermesRoute.valueOf(it) } }
        )
    ) { mutableStateOf<List<HermesRoute>>(emptyList()) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var accent by remember {
        val saved = appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE)
            .getString(ACCENT_KEY, null)
        mutableStateOf(hermesAccentOptions.firstOrNull { it.id == saved } ?: hermesAccentOptions.first())
    }
    fun pickAccent(option: HermesAccentOption) {
        accent = option
        appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE)
            .edit().putString(ACCENT_KEY, option.id).apply()
    }

    var direction by remember {
        val saved = appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE)
            .getString(DIRECTION_KEY, null)
        mutableStateOf(
            VisualDirection.entries.firstOrNull { it.name == saved }
                ?: VisualDirection.NIGHT_INK
        )
    }
    fun pickDirection(option: VisualDirection) {
        direction = option
        appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE)
            .edit().putString(DIRECTION_KEY, option.name).apply()
    }

    LaunchedEffect(Unit) { state.refreshStatus(); state.loadHermesData() }

    fun navigate(dest: HermesRoute) {
        route = dest
        backStack = emptyList()
        scope.launch { drawerState.close() }
    }
    fun push(dest: HermesRoute) {
        if (dest != route) { backStack = backStack + route; route = dest }
    }
    fun goBack() {
        val prev = backStack.lastOrNull()
        if (prev != null) { backStack = backStack.dropLast(1); route = prev }
        else route = when (route) {
            HermesRoute.PROVIDERS, HermesRoute.GATEWAYS,
            HermesRoute.TERMINAL, HermesRoute.SETTINGS -> HermesRoute.CHAT
            else -> HermesRoute.CHAT
        }
    }
    fun newChat() {
        // آمن أثناء البث: يوقف chatJob ثم يمسح (لا كتابة بمؤشر قديم).
        state.newChat()
        state.banner = "بدأت محادثة جديدة."
        navigate(HermesRoute.CHAT)
    }

    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = !drawerState.isOpen &&
            (backStack.isNotEmpty() || route != HermesRoute.CHAT)) { goBack() }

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
            CompositionLocalProvider(
                LocalLayoutDirection provides if (state.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                LocalHermesAccent provides accent
            ) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        AppDrawerContent(
                            state = state,
                            currentRoute = route,
                            onNavigate = ::navigate,
                            onSettings = { navigate(HermesRoute.SETTINGS) },
                            onNewChat = ::newChat
                        )
                    }
                ) {
                    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.background,
                        topBar = {
                            HermesHeader(
                                state = state,
                                direction = direction,
                                compact = route != HermesRoute.CHAT,
                                onMenu = { scope.launch { drawerState.open() } },
                                onIdentity = { navigate(HermesRoute.MORE) }
                            )
                        },
                        bottomBar = {
                            AnimatedVisibility(
                                visible = !imeVisible,
                                enter = fadeIn(tween(HermesMotion.STANDARD_MS)) +
                                    expandVertically(tween(HermesMotion.STANDARD_MS, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(HermesMotion.PRESS_MS)) +
                                    shrinkVertically(tween(HermesMotion.STANDARD_MS, easing = FastOutSlowInEasing))
                            ) { FloatingPillNav(current = route, onNavigate = ::navigate) }
                        }
                    ) { padding ->
                        Column(Modifier.fillMaxSize().padding(padding)) {
                            Banner(state.banner) { state.banner = null }
                            AnimatedContent(
                                targetState = route,
                                transitionSpec = {
                                    val forward = PRIMARY_ROUTES.indexOf(targetState) >=
                                        PRIMARY_ROUTES.indexOf(initialState)
                                    val dir = (if (forward) 1 else -1) * (if (state.rtl) -1 else 1)
                                    (fadeIn(tween(HermesMotion.ENTER_MS, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(
                                            tween(HermesMotion.ENTER_MS, easing = FastOutSlowInEasing)
                                        ) { dir * it / 10 }).togetherWith(
                                        fadeOut(tween(HermesMotion.EXIT_MS)) +
                                            slideOutHorizontally(tween(HermesMotion.EXIT_MS)) { -dir * it / 14 }
                                    )
                                },
                                label = "route"
                            ) { dest ->
                                when (dest) {
                                    HermesRoute.CHAT -> ChatScreen(
                                        state = state,
                                        activity = state.chatActivity,
                                        onStop = { state.stopChat() },
                                        onNewChat = ::newChat,
                                        onOpenSettings = { push(HermesRoute.PROVIDERS) }
                                    )
                                    HermesRoute.PREVIEW -> PreviewScreen(state)
                                    HermesRoute.TASKS -> TasksScreen(state)
                                    HermesRoute.SKILLS -> SkillsScreen(state)
                                    HermesRoute.MORE -> MoreScreen(state, onNavigate = ::navigate)
                                    HermesRoute.SETTINGS -> SettingsScreen(
                                        state = state,
                                        go = { push(it) },
                                        direction = direction,
                                        onDirection = ::pickDirection
                                    ) { AccentPickerCard(selected = accent, onPick = ::pickAccent) }
                                    HermesRoute.PROVIDERS -> ProvidersScreen(
                                        initialProvider = state.provider,
                                        initialModel = state.modelName,
                                        onSaved = { provider, model ->
                                            state.updateProvider(provider)
                                            state.updateModel(model)
                                            state.banner = "حُفظ المزوّد $provider والنموذج $model."
                                        },
                                        onBack = ::goBack
                                    )
                                    HermesRoute.GATEWAYS -> GatewaysScreen(state)
                                    HermesRoute.TERMINAL -> TerminalScreen(state)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HermesHeader(
    state: HermesUiState,
    direction: VisualDirection,
    compact: Boolean,
    onMenu: () -> Unit,
    onIdentity: () -> Unit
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
            .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIconButton(HermesIcons.Menu, "القائمة الجانبية", onMenu)
        Spacer(Modifier.weight(1f))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.clip(RoundedCornerShape(HermesRadius.lg))
                .clickable(onClick = onIdentity)
                .defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .padding(horizontal = HermesSpacing.sm, vertical = HermesSpacing.xs)
                .semantics { contentDescription = "حالة Hermes"; role = Role.Button }
        ) {
            if (!compact) {
                Box(contentAlignment = Alignment.Center) {
                    if (state.chatBusy) {
                        val pulse = rememberInfiniteTransition(label = "identityPulse")
                        val pulseScale by pulse.animateFloat(1f, 1.45f,
                            infiniteRepeatable(tween(HermesMotion.IDENTITY_PULSE_MS), RepeatMode.Restart), label = "ps")
                        val pulseAlpha by pulse.animateFloat(0.45f, 0f,
                            infiniteRepeatable(tween(HermesMotion.IDENTITY_PULSE_MS), RepeatMode.Restart), label = "pa")
                        Box(Modifier.size(HermesIconSize.touchTarget).scale(pulseScale).alpha(pulseAlpha)
                            .clip(CircleShape).background(direction.halo))
                    }
                    Box(Modifier.size(HermesIconSize.touchTarget).clip(CircleShape)
                        .background(hermesUserBubbleBrush()), contentAlignment = Alignment.Center) {
                        HermesIcon(HermesIcons.Bot, "Hermes",
                            modifier = Modifier.size(HermesIconSize.standard), tint = Color.White)
                    }
                    Box(Modifier.align(Alignment.BottomEnd).offset(2.dp, 2.dp).size(15.dp)
                        .clip(CircleShape).background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center) {
                        StatusDot(if (state.chatBusy) RunState.STARTING else state.gatewayState)
                    }
                }
                Spacer(Modifier.height(HermesSpacing.xs))
            }
            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    Modifier.padding(horizontal = HermesSpacing.md,
                        vertical = if (compact) HermesSpacing.sm else HermesSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (compact) {
                        StatusDot(if (state.chatBusy) RunState.STARTING else state.gatewayState)
                        Spacer(Modifier.width(HermesSpacing.sm))
                    }
                    Text("Hermes", style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, maxLines = 1)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Text("· $statusText", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        val running = state.gatewayState == RunState.RUNNING
        HermesIconButton(
            icon = if (running) HermesIcons.Power else HermesIcons.Play,
            contentDescription = if (running) "إيقاف Gateway" else "تشغيل Gateway",
            onClick = { state.toggleGateway() },
            containerColor = if (running) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (running) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** شريط تنقّل سفلي pill — أيقونات فقط، 5 وجهات أساسية، النشط ممتلئ بلون التمييز. */
@Composable
private fun FloatingPillNav(current: HermesRoute, onNavigate: (HermesRoute) -> Unit) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PRIMARY_ROUTES.forEach { route ->
                val selected = route == current
                val tint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(HermesMotion.STANDARD_MS), label = "navTint"
                )
                val bg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = tween(HermesMotion.STANDARD_MS), label = "navBg"
                )
                Box(
                    Modifier.weight(1f).height(48.dp).clip(CircleShape).background(bg)
                        .clickable { onNavigate(route) }
                        .semantics { contentDescription = route.labelAr(); role = Role.Button },
                    contentAlignment = Alignment.Center
                ) {
                    HermesIcon(route.iconRes(), route.labelAr(),
                        modifier = Modifier.size(HermesIconSize.standard), tint = tint)
                }
            }
        }
    }
}