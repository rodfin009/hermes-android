package com.hermes.android.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * هيكل التطبيق بترتيب Muse (research/muse-ui-design.md §9) بهوية Hermes:
 * - محادثة رئيسية واحدة دائمة هي الافتراضية، لا تبويبات نصية تقليدية.
 * - أعلى الشاشة: همبرغر دائري، هوية مركزية (أيقونة Bot بتدرّج Hermes)
 *   تحتها pill اسم + سطر حالة حي (يعمل/جاهز/حالة Gateway)، وزر
 *   تشغيل/إيقاف Gateway دائري بالجهة المقابلة. لا TopAppBar.
 * - أسفل الشاشة: composer المحادثة pill (داخل ChatScreen) وتحته مباشرة
 *   شريط تنقّل عائم pill بأيقونات فقط، النشط مميّز بخلفية ممتلئة.
 *   يختفي الشريط عند فتح لوحة المفاتيح حتى لا يزاحم الإدخال.
 * - قائمة جانبية بأقسام معنونة صغيرة وصف سفلي ثابت (ترس/بحث/إنشاء)
 *   في AppDrawer.kt؛ الإعدادات من الترس لا عنصر قائمة.
 * - الإعدادات قائمة واحدة بأقسام (SettingsScreen) أعلاها بطاقة لون
 *   التمييز القابل للاختيار، والطرفية خيار أخير داخل قسم إعدادات
 *   Hermes بالدرج — كل شيء من الواجهة بدون طرفية.
 * بدون نسخ شعار/علامة/شخصية Muse؛ الترتيب فقط.
 */

/** ترتيب الوجهات كما تظهر في الدرج — يحدد اتجاه انزلاق الانتقالات. */
private val routeOrder = listOf(
    HermesRoute.CHAT, HermesRoute.SYSTEM, HermesRoute.PREVIEW,
    HermesRoute.TASKS, HermesRoute.MORE, HermesRoute.PROVIDERS,
    HermesRoute.SKILLS, HermesRoute.GATEWAYS, HermesRoute.TERMINAL,
    HermesRoute.SETTINGS
)

/** وجهة في شريط التنقّل العائم: أيقونة Lucide حقيقية + وصف عربي. */
private data class PillNavSpec(
    val route: HermesRoute,
    @androidx.annotation.DrawableRes val icon: Int,
    val label: String
)

/** وجهات شريط التنقّل العائم: أيقونات فقط، خمس وجهات رئيسية. */
private val pillNavRoutes = listOf(
    PillNavSpec(HermesRoute.CHAT, HermesIcons.Chat, "المحادثة"),
    PillNavSpec(HermesRoute.PREVIEW, HermesIcons.Preview, "معاينة localhost"),
    PillNavSpec(HermesRoute.TASKS, HermesIcons.Tasks, "مهام وعمليات"),
    PillNavSpec(HermesRoute.SKILLS, HermesIcons.Skills, "Skills وذاكرة"),
    PillNavSpec(HermesRoute.MORE, HermesIcons.More, "المزيد")
)

/** أي أيقونة pill تُضاء لكل وجهة (وجهات الإعدادات تُضاء «المزيد»). */
private fun pillHighlight(route: HermesRoute): HermesRoute = when (route) {
    HermesRoute.SYSTEM -> HermesRoute.CHAT
    HermesRoute.PROVIDERS, HermesRoute.GATEWAYS,
    HermesRoute.TERMINAL, HermesRoute.SETTINGS -> HermesRoute.MORE
    else -> route
}

private fun Destination.toRoute(): HermesRoute = when (this) {
    Destination.HERMES -> HermesRoute.CHAT
    Destination.TERMINAL -> HermesRoute.TERMINAL
    Destination.PREVIEW -> HermesRoute.PREVIEW
    Destination.TASKS -> HermesRoute.TASKS
    Destination.MORE -> HermesRoute.MORE
    Destination.SKILLS -> HermesRoute.SKILLS
    Destination.GATEWAYS -> HermesRoute.GATEWAYS
    Destination.SETTINGS -> HermesRoute.SETTINGS
    Destination.PROVIDERS -> HermesRoute.PROVIDERS
}

// لون التمييز القابل للاختيار من الإعدادات (Appearance §7):
// تعريفاته وقيمه في Theme.kt (HermesAccentOption / hermesAccentOptions)
// حتى لا تحمل هذه الشاشة أي hex.

private const val ACCENT_PREFS = "hermes_ui"
private const val ACCENT_KEY = "accent_color"
private const val DIRECTION_KEY = "visual_direction"

@Composable
fun HermesApp() {
    val appContext = LocalContext.current.applicationContext
    val state = remember { HermesUiState(appContext) }
    var route by remember { mutableStateOf(HermesRoute.CHAT) }
    var backStack by remember { mutableStateOf<List<HermesRoute>>(emptyList()) }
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

    // الاتجاه البصري: «حبر الليل» افتراضياً، وورق النهار/فوسفور
    // خياران محفوظان يُبدَّلان من قسم المظهر في الإعدادات.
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

    fun goFromScreen(dest: HermesRoute) {
        if (dest != route) {
            backStack = backStack + route
            route = dest
        }
    }

    fun newChat() {
        state.messages.clear()
        state.banner = "بدأت محادثة جديدة."
        navigate(HermesRoute.CHAT)
    }

    // رجوع: الدرج المفتوح يُغلق أولاً؛ القفزات داخل الشاشات ترجع
    // لمصدرها؛ شاشات إعدادات Hermes ترجع للإعدادات؛ الباقي للمحادثة.
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BackHandler(
        enabled = !drawerState.isOpen &&
            (backStack.isNotEmpty() || route != HermesRoute.CHAT)
    ) {
        val previous = backStack.lastOrNull()
        if (previous != null) {
            backStack = backStack.dropLast(1)
            route = previous
        } else {
            route = when (route) {
                HermesRoute.PROVIDERS, HermesRoute.SKILLS,
                HermesRoute.GATEWAYS, HermesRoute.TERMINAL -> HermesRoute.SETTINGS
                else -> HermesRoute.CHAT
            }
        }
    }

    HermesTheme(state.themeMode, direction) {
        // تطبيق لون التمييز المختار فوق ألوان الثيم دون المساس ببقيتها.
        val dark = hermesIsDark(state.themeMode, direction)
        val baseColors = MaterialTheme.colorScheme
        val accentColors = baseColors.copy(
            primary = if (dark) accent.primaryDark else accent.primary,
            onPrimary = if (dark) accent.onPrimaryDark else Color.White,
            primaryContainer = if (dark) accent.containerDark else accent.containerLight,
            onPrimaryContainer = if (dark) accent.onContainerDark else accent.onContainerLight,
            surfaceTint = if (dark) accent.primaryDark else accent.primary,
            inversePrimary = if (dark) accent.containerLight else accent.containerDark
        )
        MaterialTheme(
            colorScheme = accentColors,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes
        ) {
            CompositionLocalProvider(
                LocalLayoutDirection provides
                    if (state.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
                LocalHermesAccent provides accent
            ) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        AppDrawerContent(
                            state = state,
                            route = route,
                            onNavigate = ::navigate,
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
                                onIdentity = { navigate(HermesRoute.SYSTEM) }
                            )
                        },
                        bottomBar = {
                            AnimatedVisibility(
                                visible = !imeVisible,
                                enter = fadeIn(tween(HermesMotion.STANDARD_MS)) +
                                    expandVertically(tween(HermesMotion.STANDARD_MS, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(HermesMotion.PRESS_MS)) +
                                    shrinkVertically(tween(HermesMotion.STANDARD_MS, easing = FastOutSlowInEasing))
                            ) {
                                FloatingPillNav(
                                    direction = direction,
                                    current = pillHighlight(route),
                                    onNavigate = ::navigate
                                )
                            }
                        }
                    ) { padding ->
                        Column(Modifier.fillMaxSize().padding(padding)) {
                            Banner(state.banner) { state.banner = null }
                            AnimatedContent(
                                targetState = route,
                                transitionSpec = {
                                    val forward = routeOrder.indexOf(targetState) >=
                                        routeOrder.indexOf(initialState)
                                    val enterFrom = (if (forward) 1 else -1) *
                                        (if (state.rtl) -1 else 1)
                                    (fadeIn(tween(HermesMotion.ENTER_MS, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(
                                            tween(HermesMotion.ENTER_MS, easing = FastOutSlowInEasing)
                                        ) { enterFrom * it / 10 })
                                        .togetherWith(
                                            fadeOut(tween(HermesMotion.EXIT_MS)) +
                                                slideOutHorizontally(tween(HermesMotion.EXIT_MS)) {
                                                    -enterFrom * it / 14
                                                }
                                        )
                                },
                                label = "route"
                            ) { dest ->
                                when (dest) {
                                    // المحادثة الرئيسية الدائمة، وcomposer pill
                                    // داخلها يجلس مباشرة فوق شريط التنقّل العائم.
                                    HermesRoute.CHAT -> ChatScreen(
                                        state = state,
                                        activity = state.chatActivity,
                                        onStop = { state.stopChat() },
                                        onNewChat = ::newChat
                                    )
                                    HermesRoute.SYSTEM -> HermesScreen(state) {
                                        goFromScreen(it.toRoute())
                                    }
                                    HermesRoute.PREVIEW -> PreviewScreen(state)
                                    HermesRoute.TASKS -> TasksScreen(state)
                                    HermesRoute.MORE -> MoreScreen {
                                        goFromScreen(it.toRoute())
                                    }
                                    HermesRoute.PROVIDERS -> ProvidersScreen(
                                        initialProvider = state.provider,
                                        initialModel = state.modelName,
                                        onSaved = { provider, model ->
                                            state.updateProvider(provider)
                                            state.updateModel(model)
                                            state.banner =
                                                "حُفظ المزوّد $provider والنموذج $model."
                                        }
                                    )
                                    HermesRoute.SKILLS -> SkillsScreen(state)
                                    HermesRoute.GATEWAYS -> GatewaysScreen(state)
                                    HermesRoute.TERMINAL -> TerminalScreen(state)
                                    // قائمة إعدادات واحدة قابلة للتمرير (§7):
                                    // بطاقة لون التمييز داخلها لا مثبّتة فوقها.
                                    HermesRoute.SETTINGS -> SettingsScreen(
                                        state,
                                        go = { goFromScreen(it.toRoute()) },
                                        direction = direction,
                                        onDirection = ::pickDirection
                                    ) {
                                        AccentPickerCard(
                                            selected = accent,
                                            onPick = ::pickAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * أعلى الشاشة بترتيب Muse: همبرغر دائري، هوية مركزية مع سطر حالة حي،
 * وزر دائري مقابل (تشغيل/إيقاف Gateway — لا زر صوت وهمي).
 * ضغط الهوية يفتح حالة النظام والإجراءات (طبقة «ماذا يعمل» §5).
 */
@Composable
private fun HermesHeader(
    state: HermesUiState,
    direction: VisualDirection,
    compact: Boolean = false,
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
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(
                horizontal = HermesSpacing.lg,
                vertical = HermesSpacing.sm
            ),
        // محاذاة وسطية: الزرّان الدائريان بمحاذاة منتصف الهوية
        // المركزية مهما كان ارتفاعها (كاملة أو مضغوطة).
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIconButton(
            icon = HermesIcons.Menu,
            contentDescription = "القائمة الجانبية",
            onClick = onMenu
        )

        Spacer(Modifier.weight(1f))

        // الهوية الكاملة (علامة + pill حالة) للمحادثة الرئيسية فقط؛
        // بقية الشاشات لها عناوينها، فيكفي pill حالة مضغوط حتى لا
        // يزاحم المحتوى ولا يتكرر العنوان.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(HermesRadius.lg))
                .clickable(onClick = onIdentity)
                .defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .padding(
                    horizontal = HermesSpacing.sm,
                    vertical = HermesSpacing.xs
                )
                .semantics {
                    contentDescription = "حالة Hermes والنظام"
                    role = Role.Button
                }
        ) {
            if (!compact) Box(contentAlignment = Alignment.Center) {
                // نبض هالة الهوية أثناء عمل الوكيل فقط (chatBusy):
                // حلقة بلون هالة الاتجاه تتمدد وتخفت كل 2400ms،
                // وتختفي كلياً عند الخمول فلا حركة زائدة.
                if (state.chatBusy) {
                    val pulse = rememberInfiniteTransition(label = "identityPulse")
                    val pulseScale by pulse.animateFloat(
                        initialValue = 1f,
                        targetValue = 1.45f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(HermesMotion.IDENTITY_PULSE_MS),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "pulseScale"
                    )
                    val pulseAlpha by pulse.animateFloat(
                        initialValue = 0.45f,
                        targetValue = 0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(HermesMotion.IDENTITY_PULSE_MS),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "pulseAlpha"
                    )
                    Box(
                        Modifier
                            .size(HermesIconSize.touchTarget)
                            .scale(pulseScale)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(direction.halo)
                    )
                }
                Box(
                    Modifier
                        .size(HermesIconSize.touchTarget)
                        .clip(CircleShape)
                        .background(hermesUserBubbleBrush()),
                    contentAlignment = Alignment.Center
                ) {
                    HermesIcon(
                        icon = HermesIcons.Bot,
                        contentDescription = "Hermes",
                        modifier = Modifier.size(HermesIconSize.standard),
                        // أبيض فوق تدرّج التمييز في الوضعين (≥4.5:1).
                        tint = Color.White
                    )
                }
                // نقطة حالة Gateway ملتصقة بزاوية الهوية كمؤشر حي.
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    StatusDot(if (state.chatBusy) RunState.STARTING else state.gatewayState)
                }
            }
            if (!compact) Spacer(Modifier.height(HermesSpacing.xs))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    Modifier.padding(
                        horizontal = HermesSpacing.md,
                        vertical = if (compact) HermesSpacing.sm else HermesSpacing.xs
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (compact) {
                        StatusDot(
                            if (state.chatBusy) RunState.STARTING else state.gatewayState
                        )
                        Spacer(Modifier.width(HermesSpacing.sm))
                    }
                    Text(
                        "Hermes",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Text(
                        "· $statusText",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // يعمل: أيقونة Power للإيقاف؛ متوقف: Play للتشغيل.
        val running = state.gatewayState == RunState.RUNNING
        HermesIconButton(
            icon = if (running) HermesIcons.Power else HermesIcons.Play,
            contentDescription =
                if (running) "إيقاف Gateway" else "تشغيل Gateway",
            onClick = { state.toggleGateway() },
            containerColor = if (running)
                MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (running)
                MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** شريط تنقّل عائم pill بارتفاع 64dp: هالة الاتجاه خلفه وحدّ متدرّج
 *  (هالة→تمييز)، أيقونات فقط والنشط بخلفية ممتلئة (§2). */
@Composable
private fun FloatingPillNav(
    direction: VisualDirection,
    current: HermesRoute,
    onNavigate: (HermesRoute) -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                horizontal = HermesSpacing.lg,
                vertical = HermesSpacing.sm
            )
            .height(HermesLayout.floatingBarHeight),
        contentAlignment = Alignment.Center
    ) {
        // هالة الاتجاه (سماوية #39D5FF في حبر الليل) خلف الشريط:
        // تدرّج شعاعي يخفت للأطراف دون أي blur، ويمتد خارج ارتفاع
        // الشريط بالرسم فقط (requiredHeight) فلا يزاحم المحتوى فوقه.
        Box(
            Modifier
                .fillMaxWidth()
                .requiredHeight(HermesLayout.floatingBarHeight + HermesSpacing.lg)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            direction.halo.copy(alpha = 0.32f),
                            direction.halo.copy(alpha = 0f)
                        )
                    )
                )
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 4.dp,
            border = BorderStroke(
                1.dp,
                Brush.linearGradient(
                    colors = listOf(
                        direction.halo.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        direction.halo.copy(alpha = 0.25f)
                    )
                )
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(HermesLayout.floatingBarHeight)
        ) {
        Row(
            Modifier.fillMaxHeight().padding(HermesSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
        ) {
            pillNavRoutes.forEach { spec ->
                val dest = spec.route
                val selected = dest == current
                val bg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent,
                    tween(HermesMotion.STANDARD_MS), label = "navBg"
                )
                val fg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    tween(HermesMotion.STANDARD_MS), label = "navFg"
                )
                val iconScale by animateFloatAsState(
                    if (selected) 1.12f else 1f,
                    tween(HermesMotion.STANDARD_MS), label = "navScale"
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(HermesIconSize.touchTarget)
                        .clip(RoundedCornerShape(999.dp))
                        .background(bg)
                        .clickable { onNavigate(dest) }
                        .semantics {
                            contentDescription = spec.label
                            this.selected = selected
                            role = Role.Tab
                        },
                    contentAlignment = Alignment.Center
                ) {
                    HermesIcon(
                        icon = spec.icon,
                        contentDescription = spec.label,
                        modifier = Modifier
                            .size(HermesIconSize.standard)
                            .scale(iconScale),
                        tint = fg
                    )
                }
            }
        }
        }
    }
}

/** بطاقة لون التمييز أعلى قائمة الإعدادات الواحدة (§7 Appearance). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPickerCard(
    selected: HermesAccentOption,
    onPick: (HermesAccentOption) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(HermesRadius.settingsCard),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(HermesSpacing.card),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)
        ) {
            Text(
                "المظهر — لون التمييز",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                "يُطبَّق فوراً على الأزرار والعناصر النشطة ويُحفظ. وضع المظهر والاتجاه في قائمة الإعدادات بالأسفل.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
            ) {
                hermesAccentOptions.forEach { option ->
                    val isSelected = option.id == selected.id
                    Box(
                        Modifier
                            .size(HermesIconSize.touchTarget)
                            .clip(CircleShape)
                            .background(option.primary)
                            .then(
                                if (isSelected) Modifier.border(
                                    3.dp,
                                    MaterialTheme.colorScheme.onSurface,
                                    CircleShape
                                ) else Modifier
                            )
                            .clickable { onPick(option) }
                            .semantics {
                                contentDescription = "لون ${option.label}"
                                this.selected = isSelected
                                role = Role.RadioButton
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            HermesIcon(
                                icon = HermesIcons.Check,
                                contentDescription = "اللون المختار",
                                modifier = Modifier.size(HermesIconSize.compact),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
            Text(
                "المختار: ${selected.label}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
