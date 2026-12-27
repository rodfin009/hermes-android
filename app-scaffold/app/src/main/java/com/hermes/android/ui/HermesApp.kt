package com.hermes.android.ui

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HermesRoute {
    CHAT, PREVIEW, TASKS, SKILLS, MORE, SETTINGS, PROVIDERS, GATEWAYS, LINKS, TERMINAL
}

fun HermesRoute.iconRes(): Int = when (this) {
    HermesRoute.CHAT -> HermesIcons.Chat
    HermesRoute.PREVIEW -> HermesIcons.Preview
    HermesRoute.TASKS -> HermesIcons.Tasks
    HermesRoute.SKILLS -> HermesIcons.Skills
    HermesRoute.MORE -> HermesIcons.System
    HermesRoute.SETTINGS -> HermesIcons.Settings
    HermesRoute.PROVIDERS -> HermesIcons.Layers
    HermesRoute.GATEWAYS -> HermesIcons.Gateways
    HermesRoute.LINKS -> HermesIcons.ExternalLink
    HermesRoute.TERMINAL -> HermesIcons.Terminal
}

fun HermesRoute.labelAr(): String = when (this) {
    HermesRoute.CHAT -> "المحادثة"
    HermesRoute.PREVIEW -> "المعاينة"
    HermesRoute.TASKS -> "المهام"
    HermesRoute.SKILLS -> "المهارات"
    HermesRoute.MORE -> "حالة النظام"
    HermesRoute.SETTINGS -> "الإعدادات"
    HermesRoute.PROVIDERS -> "المزوّدون والنماذج"
    HermesRoute.GATEWAYS -> "البوابات"
    HermesRoute.LINKS -> "الروابط"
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
        if (activity != null) {
            ViewModelProvider(
                activity,
                object : ViewModelProvider.Factory {
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        @Suppress("UNCHECKED_CAST")
                        return HermesUiState(appContext) as T
                    }
                }
            )[HermesUiState::class.java]
        } else {
            HermesUiState(appContext)
        }
    }
    DisposableEffect(state) {
        onDispose {
            if (activity == null) state.dispose()
        }
    }
    // مسار التحقق التجريبي: extras من الـIntent (بدون مفتاح API).
    LaunchedEffect(Unit) {
        val intent = activity?.intent
        if (intent?.getBooleanExtra("hermes_seed_thinking", false) == true ||
            intent?.getBooleanExtra("seedDebugThinking", false) == true
        ) {
            state.seedDebugThinking()
            state.seedDebugReasoning("medium")
        }
        if (intent?.getBooleanExtra("hermes_seed_discovery", false) == true) {
            state.seedDebugDiscovery()
        }
        if (intent?.getBooleanExtra("seedDebugModels", false) == true ||
            intent?.getBooleanExtra("hermes_seed_models", false) == true
        ) {
            state.seedDebugModels()
        }
        if (intent?.getBooleanExtra("hermes_seed_streaming", false) == true ||
            intent?.getBooleanExtra("seedDebugStreaming", false) == true
        ) {
            state.seedDebugStreaming()
            state.seedDebugReasoning("medium")
        }
        if (intent?.getBooleanExtra("hermes_seed_tools", false) == true ||
            intent?.getBooleanExtra("seedDebugTools", false) == true
        ) {
            state.seedDebugTools()
        }
        if (intent?.getBooleanExtra("hermes_seed_memory_saved", false) == true ||
            intent?.getBooleanExtra("seedDebugMemorySaved", false) == true
        ) {
            state.seedDebugMemorySaved()
        }
        if (intent?.getBooleanExtra("seedDebugLinks", false) == true ||
            intent?.getBooleanExtra("hermes_seed_links", false) == true
        ) {
            state.seedDebugLinks()
        }
        if (intent?.getBooleanExtra("seedDebugLongConversation", false) == true ||
            intent?.getBooleanExtra("hermes_seed_long_conversation", false) == true
        ) {
            state.seedDebugLongConversation()
            state.seedDebugReasoning("medium")
        }
        if (intent?.getBooleanExtra("hermes_seed_session_restore", false) == true ||
            intent?.getBooleanExtra("seedDebugSessionArchiveRestore", false) == true
        ) {
            state.seedDebugSessionArchiveRestore()
        }
    }
    var route by rememberSaveable { mutableStateOf(HermesRoute.CHAT) }
    var backStack by rememberSaveable(
        stateSaver = listSaver(
            save = { s -> s.map { it.name } },
            restore = { n -> n.map { HermesRoute.valueOf(it) } }
        )
    ) { mutableStateOf<List<HermesRoute>>(emptyList()) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var modelSheetOpen by rememberSaveable { mutableStateOf(false) }
    var chatOptionsOpen by rememberSaveable { mutableStateOf(false) }
    var providerAutoEdit by rememberSaveable { mutableStateOf(false) }
    var accent by remember {
        val saved = appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE)
            .getString(ACCENT_KEY, null)
        mutableStateOf(
            hermesAccentOptions.firstOrNull { it.id == saved }
                ?: hermesAccentOptions.first()
        )
    }

    fun pickAccent(o: HermesAccentOption) {
        accent = o
        appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE)
            .edit().putString(ACCENT_KEY, o.id).apply()
    }

    var direction by remember {
        val saved = appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE)
            .getString(DIRECTION_KEY, null)
        mutableStateOf(
            VisualDirection.entries.firstOrNull { it.name == saved }
                ?: VisualDirection.NIGHT_INK
        )
    }

    fun pickDirection(o: VisualDirection) {
        direction = o
        appContext.getSharedPreferences(ACCENT_PREFS, Context.MODE_PRIVATE)
            .edit().putString(DIRECTION_KEY, o.name).apply()
    }

    fun navigate(d: HermesRoute) {
        route = d
        backStack = emptyList()
        providerAutoEdit = false
        scope.launch { drawerState.close() }
    }

    fun push(d: HermesRoute) {
        if (d != route) {
            backStack = backStack + route
            route = d
        }
    }

    fun goBack() {
        val prev = backStack.lastOrNull()
        if (prev != null) {
            backStack = backStack.dropLast(1)
            route = prev
        } else {
            route = HermesRoute.CHAT
        }
    }

    fun newChat() {
        if (!state.debugSeeded) ChatSessions.archive(appContext, state.messages.toList())
        ChatSessions.rotate(appContext)
        state.newChat()
        state.banner = "بدأت محادثة جديدة."
        navigate(HermesRoute.CHAT)
    }

    fun askAndGo(p: String) {
        if (state.askAgent(p)) navigate(HermesRoute.CHAT)
    }

    val sessionSize = state.messages.size
    val sessionLastDone = state.messages.lastOrNull()?.done
    LaunchedEffect(sessionSize, sessionLastDone, state.debugSeeded) {
        if (sessionSize > 0 && !state.debugSeeded) {
            val snapshot = state.messages.toList()
            withContext(Dispatchers.IO) { ChatSessions.archive(appContext, snapshot) }
        }
    }
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BackHandler(
        enabled = !drawerState.isOpen &&
            (backStack.isNotEmpty() || route != HermesRoute.CHAT)
    ) {
        goBack()
    }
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
        MaterialTheme(
            colorScheme = accentColors,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes
        ) {
            val contentDirection = if (state.rtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            CompositionLocalProvider(LocalHermesAccent provides accent) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            CompositionLocalProvider(
                                LocalLayoutDirection provides contentDirection
                            ) {
                                AppDrawerContent(state, route, ::navigate, ::newChat)
                            }
                        }
                    ) {
                        CompositionLocalProvider(
                            LocalLayoutDirection provides contentDirection
                        ) {
                            Scaffold(
                                containerColor = MaterialTheme.colorScheme.background,
                                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                                topBar = {
                                    HermesHeader(
                                        state = state,
                                        route = route,
                                        onMenu = { scope.launch { drawerState.open() } },
                                        onModel = { modelSheetOpen = true }
                                    )
                                }
                            ) { padding ->
                                Column(
                                    Modifier
                                        .fillMaxSize()
                                        .hermesBackdrop()
                                        .padding(padding)
                                ) {
                                    Banner(state.banner) { state.banner = null }
                                    AnimatedContent(
                                        targetState = route,
                                        transitionSpec = {
                                            val order = HermesRoute.entries
                                            val forward =
                                                order.indexOf(targetState) >= order.indexOf(initialState)
                                            val dir = (if (forward) 1 else -1) *
                                                (if (state.rtl) -1 else 1)
                                            (
                                                fadeIn(
                                                    tween(
                                                        HermesMotion.ENTER_MS,
                                                        easing = FastOutSlowInEasing
                                                    )
                                                ) + slideInHorizontally(
                                                    tween(
                                                        HermesMotion.ENTER_MS,
                                                        easing = FastOutSlowInEasing
                                                    )
                                                ) { dir * it / 10 }
                                                ).togetherWith(
                                                fadeOut(tween(HermesMotion.EXIT_MS)) +
                                                    slideOutHorizontally(tween(HermesMotion.EXIT_MS)) { -dir * it / 14 }
                                            )
                                        },
                                        label = "route"
                                    ) { dest ->
                                        when (dest) {
                                            HermesRoute.CHAT -> ChatScreen(
                                                state = state,
                                                onStop = { state.stopChat() },
                                                onOpenOptions = { chatOptionsOpen = true },
                                                onPreviewExpand = { push(HermesRoute.PREVIEW) },
                                                onOpenProviders = {
                                                    providerAutoEdit = true
                                                    push(HermesRoute.PROVIDERS)
                                                }
                                            )
                                            HermesRoute.PREVIEW ->
                                                PreviewScreen(state, ::goBack, ::askAndGo)
                                            HermesRoute.TASKS ->
                                                TasksScreen(state, ::askAndGo)
                                            HermesRoute.SKILLS ->
                                                SkillsScreen(state, ::askAndGo)
                                            HermesRoute.MORE ->
                                                MoreScreen(state, ::navigate, ::askAndGo)
                                            HermesRoute.SETTINGS -> SettingsScreen(
                                                state,
                                                { push(it) },
                                                direction,
                                                ::pickDirection
                                            ) {
                                                AccentPickerCard(accent, ::pickAccent)
                                            }
                                            HermesRoute.PROVIDERS -> ProvidersScreen(
                                                initialProvider = state.provider,
                                                initialModel = state.modelName,
                                                autoEdit = providerAutoEdit,
                                                onSaved = { p, m ->
                                                    state.updateProvider(p)
                                                    state.updateModel(m)
                                                    state.banner = "حُفظ المزوّد $p والنموذج $m."
                                                    providerAutoEdit = false
                                                },
                                                onBack = {
                                                    providerAutoEdit = false
                                                    goBack()
                                                }
                                            )
                                            HermesRoute.GATEWAYS ->
                                                GatewaysScreen(state, ::askAndGo)
                                            HermesRoute.LINKS ->
                                                LinksScreen(state)
                                            HermesRoute.TERMINAL ->
                                                TerminalScreen(state)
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
                                onOpenModelPicker = {
                                    chatOptionsOpen = false
                                    modelSheetOpen = true
                                },
                                onNewChat = {
                                    chatOptionsOpen = false
                                    newChat()
                                },
                                onOpenPreview = {
                                    chatOptionsOpen = false
                                    push(HermesRoute.PREVIEW)
                                },
                                onOpenSkills = {
                                    chatOptionsOpen = false
                                    navigate(HermesRoute.SKILLS)
                                },
                                onOpenSystem = {
                                    chatOptionsOpen = false
                                    navigate(HermesRoute.MORE)
                                }
                            )
                        }
                        if (modelSheetOpen) {
                            ModelPickerSheet(
                                state = state,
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
}

@Composable
private fun HermesHeader(
    state: HermesUiState,
    route: HermesRoute,
    onMenu: () -> Unit,
    onModel: () -> Unit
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
            .height(44.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HermesIconButton(
            HermesIcons.Menu,
            "القائمة الجانبية",
            onMenu,
            modifier = Modifier.size(40.dp),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (route == HermesRoute.CHAT) {
            val shortName = state.modelName.substringAfterLast('/').ifBlank { "اختر نموذجاً" }
            Surface(
                onClick = onModel,
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .defaultMinSize(minHeight = 40.dp)
                    .semantics {
                        contentDescription =
                            "النموذج الحالي: ${state.modelName.ifBlank { "غير محدد" }} — $statusText — اضغط لاختيار نموذج"
                        role = Role.Button
                    }
            ) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        shortName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    // خانة محجوزة ثابتة 16dp: النقطة/المؤشر لا يُقصّ عند الحافة أبداً.
                    Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                        if (state.chatBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            HermesIcon(
                                HermesIcons.Expand,
                                null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            Text(
                route.labelAr(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
                    .semantics { contentDescription = "الشاشة الحالية: ${route.labelAr()}" }
            )
        }
    }
}