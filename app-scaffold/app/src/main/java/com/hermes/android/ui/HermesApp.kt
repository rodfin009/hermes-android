package com.hermes.android.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * هيكل التطبيق بترتيب Muse (research/muse-ui-design.md §9) بهوية Hermes:
 * - محادثة رئيسية واحدة دائمة هي الافتراضية، لا تبويبات نصية تقليدية.
 * - أعلى الشاشة: همبرغر دائري، هوية مركزية (علامة ◉ بتدرّج Hermes)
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

/** وجهات شريط التنقّل العائم: أيقونات فقط، خمس وجهات رئيسية. */
private val pillNavRoutes = listOf(
    HermesRoute.CHAT to ("◉" to "المحادثة"),
    HermesRoute.PREVIEW to ("◎" to "معاينة localhost"),
    HermesRoute.TASKS to ("◷" to "مهام وعمليات"),
    HermesRoute.SKILLS to ("✦" to "Skills وذاكرة"),
    HermesRoute.MORE to ("⋯" to "المزيد")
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
}

// ---------------------------------------------------------------------------
// لون التمييز القابل للاختيار من الإعدادات (Appearance §7)
// ---------------------------------------------------------------------------

private data class AccentOption(
    val id: String,
    val label: String,
    /** الأساسي في الفاتح (نص أبيض فوقه ≥4.5:1). */
    val primary: Color,
    /** الأساسي في الداكن: درجة فاتحة من اللون نفسه حتى لا ينهار التباين
     *  على الخلفية شبه السوداء (النيلي المشبع = 3.4:1 فقط). */
    val primaryDark: Color,
    val onPrimaryDark: Color,
    val containerLight: Color,
    val onContainerLight: Color,
    val containerDark: Color,
    val onContainerDark: Color
)

private val accentOptions = listOf(
    AccentOption(
        "indigo", "نيلي", Color(0xFF3B5BDB), Color(0xFF9DB8FF), Color(0xFF0B2350),
        Color(0xFFDCE6FF), Color(0xFF12265E), Color(0xFF25407E), Color(0xFFDCE6FF)
    ),
    AccentOption(
        "teal", "فيروزي", Color(0xFF0B7A75), Color(0xFF6FD3CB), Color(0xFF00332F),
        Color(0xFFC7ECE8), Color(0xFF053B38), Color(0xFF0B4A46), Color(0xFFC7ECE8)
    ),
    AccentOption(
        "plum", "بنفسجي", Color(0xFF8E4FA3), Color(0xFFD9A8E6), Color(0xFF3A1445),
        Color(0xFFF2DFF5), Color(0xFF3A1445), Color(0xFF5B2E6E), Color(0xFFF2DFF5)
    ),
    AccentOption(
        "coral", "مرجاني", Color(0xFFC93A3A), Color(0xFFFFB4AB), Color(0xFF690005),
        Color(0xFFFFDAD6), Color(0xFF5C1A16), Color(0xFF7A2A24), Color(0xFFFFDAD6)
    ),
    AccentOption(
        "amber", "كهرماني", Color(0xFF9A6206), Color(0xFFF2C94C), Color(0xFF4A3205),
        Color(0xFFF7E3B8), Color(0xFF4A3205), Color(0xFF5E420C), Color(0xFFF7E3B8)
    ),
    AccentOption(
        "green", "أخضر", Color(0xFF2E7D32), Color(0xFFA5D6A7), Color(0xFF0C3B10),
        Color(0xFFCDE8CE), Color(0xFF0C3B10), Color(0xFF1E5230), Color(0xFFCDE8CE)
    )
)

private const val ACCENT_PREFS = "hermes_ui"
private const val ACCENT_KEY = "accent_color"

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
        mutableStateOf(accentOptions.firstOrNull { it.id == saved } ?: accentOptions.first())
    }
    fun pickAccent(option: AccentOption) {
        accent = option
        appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE)
            .edit().putString(ACCENT_KEY, option.id).apply()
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

    HermesTheme(state.themeMode) {
        // تطبيق لون التمييز المختار فوق ألوان الثيم دون المساس ببقيتها.
        val dark = when (state.themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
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
                    if (state.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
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
                                compact = route != HermesRoute.CHAT,
                                onMenu = { scope.launch { drawerState.open() } },
                                onIdentity = { navigate(HermesRoute.SYSTEM) }
                            )
                        },
                        bottomBar = {
                            AnimatedVisibility(
                                visible = !imeVisible,
                                enter = fadeIn(tween(200)) +
                                    expandVertically(tween(220, easing = FastOutSlowInEasing)),
                                exit = fadeOut(tween(150)) +
                                    shrinkVertically(tween(200, easing = FastOutSlowInEasing))
                            ) {
                                FloatingPillNav(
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
                                    (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(
                                            tween(260, easing = FastOutSlowInEasing)
                                        ) { enterFrom * it / 10 })
                                        .togetherWith(
                                            fadeOut(tween(180)) +
                                                slideOutHorizontally(tween(180)) {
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
                                    HermesRoute.SETTINGS -> SettingsScreen(state) {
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
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            onClick = onMenu,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .size(44.dp)
                .semantics { contentDescription = "القائمة الجانبية" }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "☰",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.weight(1f))

        // الهوية الكاملة (علامة + pill حالة) للمحادثة الرئيسية فقط؛
        // بقية الشاشات لها عناوينها، فيكفي pill حالة مضغوط حتى لا
        // يزاحم المحتوى ولا يتكرر العنوان.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onIdentity)
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .semantics { contentDescription = "حالة Hermes والنظام" }
        ) {
            if (!compact) Box {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(hermesAccentBrush()),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "◉", fontSize = 23.sp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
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
            if (!compact) Spacer(Modifier.height(5.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = if (compact) 9.dp else 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (compact) {
                        StatusDot(
                            if (state.chatBusy) RunState.STARTING else state.gatewayState
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        "Hermes",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(6.dp))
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

        val running = state.gatewayState == RunState.RUNNING
        Surface(
            onClick = { state.toggleGateway() },
            shape = CircleShape,
            color = if (running) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .size(44.dp)
                .semantics {
                    contentDescription =
                        if (running) "إيقاف Gateway" else "تشغيل Gateway"
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    if (running) "■" else "▶",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (running) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** شريط تنقّل عائم pill بأيقونات فقط، النشط بخلفية ممتلئة (§2). */
@Composable
private fun FloatingPillNav(
    current: HermesRoute,
    onNavigate: (HermesRoute) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 4.dp,
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(
            Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            pillNavRoutes.forEach { (dest, glyphAndLabel) ->
                val (glyph, label) = glyphAndLabel
                val selected = dest == current
                val bg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent,
                    tween(220), label = "navBg"
                )
                val fg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    tween(220), label = "navFg"
                )
                val glyphScale by animateFloatAsState(
                    if (selected) 1.12f else 1f, tween(220), label = "navScale"
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(bg)
                        .clickable { onNavigate(dest) }
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        glyph,
                        // ⋯ يبدو أصغر بصرياً من بقية الرموز بنفس الحجم.
                        fontSize = if (glyph == "⋯") 25.sp else 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = fg,
                        modifier = Modifier.scale(glyphScale)
                    )
                }
            }
        }
    }
}

/** بطاقة لون التمييز أعلى قائمة الإعدادات الواحدة (§7 Appearance). */
@Composable
private fun AccentPickerCard(
    selected: AccentOption,
    onPick: (AccentOption) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(HermesRadius.xxl),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = androidx.compose.foundation.BorderStroke(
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
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                accentOptions.forEach { option ->
                    val isSelected = option.id == selected.id
                    Box(
                        Modifier
                            .size(42.dp)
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
                            .semantics { contentDescription = "لون ${option.label}" },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Text("✓", color = Color.White, fontWeight = FontWeight.Bold)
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
