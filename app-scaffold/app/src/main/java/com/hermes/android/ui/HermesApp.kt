package com.hermes.android.ui

import com.hermes.android.BuildConfig

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class HermesRoute {
    CHAT, PREVIEW, BROWSER, TASKS, SKILLS, MORE, SETTINGS, PROVIDERS, GATEWAYS, LINKS, TERMINAL
}

fun HermesRoute.iconRes(): Int = when (this) {
    HermesRoute.CHAT -> HermesIcons.Chat
    HermesRoute.PREVIEW -> HermesIcons.Preview
    HermesRoute.BROWSER -> HermesIcons.Globe
    HermesRoute.TASKS -> HermesIcons.Tasks
    HermesRoute.SKILLS -> HermesIcons.Skills
    HermesRoute.MORE -> HermesIcons.System
    HermesRoute.SETTINGS -> HermesIcons.Settings
    HermesRoute.PROVIDERS -> HermesIcons.Layers
    HermesRoute.GATEWAYS -> HermesIcons.Gateways
    HermesRoute.LINKS -> HermesIcons.Links
    HermesRoute.TERMINAL -> HermesIcons.Terminal
}

fun HermesRoute.labelAr(): String = when (this) {
    HermesRoute.CHAT -> "المحادثة"
    HermesRoute.PREVIEW -> "المعاينة"
    HermesRoute.BROWSER -> "المتصفح"
    HermesRoute.TASKS -> "المهام"
    HermesRoute.SKILLS -> "المهارات"
    HermesRoute.MORE -> "حالة النظام"
    HermesRoute.SETTINGS -> "الإعدادات"
    HermesRoute.PROVIDERS -> "المزوّدون والنماذج"
    HermesRoute.GATEWAYS -> "Gateway"
    HermesRoute.LINKS -> "الروابط"
    HermesRoute.TERMINAL -> "الطرفية"
}

private const val ACCENT_PREFS = "hermes_ui"
private const val ACCENT_KEY = "accent_color"
private const val DIRECTION_KEY = "visual_direction"

@Composable
fun HermesApp(pendingOAuthIntent: android.content.Intent? = null, consumeOAuthIntent: () -> Unit = {}) {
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
        val seedsAllowed = BuildConfig.DEBUG
        if (seedsAllowed && (intent?.getBooleanExtra("hermes_seed_thinking", false) == true ||
            intent?.getBooleanExtra("seedDebugThinking", false) == true
        ) ) {
            state.seedDebugThinking()
            state.seedDebugReasoning("medium")
        }
        if (seedsAllowed && (intent?.getBooleanExtra("hermes_seed_discovery", false) == true) ) {
            state.seedDebugDiscovery()
        }
        if (seedsAllowed && (intent?.getBooleanExtra("seedDebugModels", false) == true ||
            intent?.getBooleanExtra("hermes_seed_models", false) == true
        ) ) {
            state.seedDebugModels()
        }
        if (seedsAllowed && (intent?.getBooleanExtra("hermes_seed_streaming", false) == true ||
            intent?.getBooleanExtra("seedDebugStreaming", false) == true
        ) ) {
            state.seedDebugStreaming()
            state.seedDebugReasoning("medium")
        }
        if (seedsAllowed && (intent?.getBooleanExtra("hermes_seed_tools", false) == true ||
            intent?.getBooleanExtra("seedDebugTools", false) == true
        ) ) {
            state.seedDebugTools()
        }
        if (seedsAllowed && (intent?.getBooleanExtra("hermes_seed_memory_saved", false) == true ||
            intent?.getBooleanExtra("seedDebugMemorySaved", false) == true
        ) ) {
            state.seedDebugMemorySaved()
        }
        if (seedsAllowed && (intent?.getBooleanExtra("seedDebugAttachments", false) == true) ) {
            state.seedDebugAttachments()
        }
        if (seedsAllowed && intent?.getBooleanExtra("seedDebugAttachmentCancel", false) == true) {
            state.seedDebugAttachmentCancel()
        }
        if (seedsAllowed && (intent?.getBooleanExtra("seedDebugLinks", false) == true ||
            intent?.getBooleanExtra("hermes_seed_links", false) == true
        ) ) {
            state.seedDebugLinks()
        }
        intent?.data?.takeIf { it.scheme == "hermes" && it.host == "oauth" }
            ?.let { state.handleOAuthRedirect(it) }
        if (seedsAllowed) {
            val brokerPhase = intent?.getIntExtra("seedDebugBrokerProof", 0) ?: 0
            if (brokerPhase in 1..5) state.seedDebugBrokerProof(brokerPhase)
        }
        if (seedsAllowed && (intent?.getBooleanExtra("seedDebugLongConversation", false) == true ||
            intent?.getBooleanExtra("hermes_seed_long_conversation", false) == true
        ) ) {
            state.seedDebugLongConversation()
            state.seedDebugReasoning("medium")
        }
        if (seedsAllowed && (intent?.getBooleanExtra("hermes_seed_session_restore", false) == true ||
            intent?.getBooleanExtra("seedDebugSessionArchiveRestore", false) == true
        ) ) {
            state.seedDebugSessionArchiveRestore()
        }
    }
    LaunchedEffect(pendingOAuthIntent) {
        pendingOAuthIntent?.data?.takeIf { it.scheme == "hermes" && it.host == "oauth" }
            ?.let { state.handleOAuthRedirect(it); consumeOAuthIntent() }
    }
    var route by rememberSaveable { mutableStateOf(HermesRoute.CHAT) }
    LaunchedEffect(HermesBrowser.visibleRequest) {
        if (HermesBrowser.visibleRequest > 0 && route != HermesRoute.BROWSER) {
            route = HermesRoute.BROWSER
        }
    }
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
    var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    val uiContext = LocalContext.current

    fun clearPendingCameraFile() {
        pendingCameraPath?.let { path -> runCatching { File(path).delete() } }
        pendingCameraPath = null
        pendingCameraUriString = null
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val uri = pendingCameraUriString?.let { Uri.parse(it) }
        val fileName = pendingCameraPath?.let { File(it).name } ?: "camera_${System.currentTimeMillis()}.jpg"
        if (saved && uri != null) {
            state.addAttachmentUri(uri, fallbackName = fileName, forceImage = true)
            pendingCameraPath = null
            pendingCameraUriString = null
        } else {
            clearPendingCameraFile()
            state.banner = "تم إلغاء التقاط الصورة."
        }
    }

    fun startCameraCapture() {
        val dir = File(appContext.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        val uri = runCatching {
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        }.getOrNull()
        if (uri == null) {
            state.banner = "تعذّر تجهيز الكاميرا."
            return
        }
        pendingCameraPath = file.absolutePath
        pendingCameraUriString = uri.toString()
        runCatching { takePictureLauncher.launch(uri) }.onFailure {
            clearPendingCameraFile()
            state.banner = "لا يوجد تطبيق كاميرا متاح على هذا الجهاز."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCameraCapture()
        else state.banner = "تم رفض إذن الكاميرا. اسمح به من إعدادات التطبيق لاستخدام الكاميرا."
    }

    fun launchCamera() {
        val granted = ContextCompat.checkSelfPermission(
            uiContext,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startCameraCapture()
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            state.addAttachmentUri(uri, forceImage = true)
        } else {
            state.banner = "تم إلغاء اختيار الصورة."
        }
    }

    val pickFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            state.addAttachmentUri(uri)
        } else {
            state.banner = "تم إلغاء اختيار الملف."
        }
    }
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
        if (state.chatBusy) { state.banner = "أوقف الرد الحالي قبل بدء محادثة جديدة."; return }
        if (!state.debugSeeded) {
            val snapshot = state.messages.toList()
            val sessionId = ChatSessions.currentId(appContext)
            scope.launch(Dispatchers.IO) { ChatSessions.archive(appContext, snapshot, sessionId) }
        }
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
    // أرشف أثناء البث كل 5000 حرف وعند الاكتمال، على IO، حتى لا يضيع الرد الجزئي.
    val sessionTextBucket = (state.messages.lastOrNull()?.text?.length ?: 0) / 5000
    LaunchedEffect(sessionSize, sessionLastDone, sessionTextBucket, state.debugSeeded) {
        if (sessionSize > 0 && !state.debugSeeded) {
            val snapshot = state.messages.toList()
            withContext(Dispatchers.IO) { ChatSessions.archive(appContext, snapshot) }
        }
    }
    LaunchedEffect(state.chatBusy, state.debugSeeded) {
        while (state.chatBusy && !state.debugSeeded) {
            delay(5_000)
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
                    if (state.onboardingNeeded) {
                        OnboardingWizard(
                            state = state,
                            onOpenProviders = {
                                providerAutoEdit = true
                                push(HermesRoute.PROVIDERS)
                            }
                        )
                    }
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
                                        onModel = { modelSheetOpen = true },
                                        onNewChat = ::newChat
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
                                    state.pendingLinkApproval?.let { req ->
                                        AlertDialog(
                                            onDismissRequest = { state.resolveLinkApproval(false) },
                                            title = { Text("إذن إجراء على ${req.serviceName}") },
                                            text = {
                                                Text(
                                                    "يطلب الوكيل ${if (req.kind == "write") "كتابة" else "قراءة"} " +
                                                        "بحساب ${req.accountLabel}: ${req.method} ${req.path}" +
                                                        if (req.bodyPreview.isNotBlank()) "\nالمحتوى: ${req.bodyPreview}" else ""
                                                )
                                            },
                                            confirmButton = {
                                                TextButton(onClick = { state.resolveLinkApproval(true) }) {
                                                    Text("سماح مرة واحدة")
                                                }
                                            },
                                            dismissButton = {
                                                TextButton(onClick = { state.resolveLinkApproval(false) }) {
                                                    Text("رفض")
                                                }
                                            }
                                        )
                                    }
                                    AnimatedContent(
                                        targetState = route,
                                        transitionSpec = {
                                            // انتقال خفيف: تلاشٍ قصير فقط. الانزلاق
                                            // كان يركّب ويرسم صفحتين كاملتين معاً
                                            // فيبطئ التنقل بين الصفحات.
                                            fadeIn(tween(140, easing = FastOutSlowInEasing))
                                                .togetherWith(fadeOut(tween(100)))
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
                                                BrowserScreen(state, ::goBack, preview = true)
                                            HermesRoute.BROWSER ->
                                                BrowserScreen(state, ::goBack)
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
                                onCamera = ::launchCamera,
                                onPickFile = {
                                    runCatching { pickFileLauncher.launch(arrayOf("*/*")) }
                                        .onFailure { state.banner = "تعذّر فتح منتقي الملفات." }
                                },
                                onPickImage = {
                                    runCatching {
                                        pickImageLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }.onFailure { state.banner = "تعذّر فتح منتقي الصور." }
                                },
                                onPreview = { push(HermesRoute.PREVIEW) }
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
    onModel: () -> Unit,
    onNewChat: () -> Unit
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
                    Box(
                        Modifier.size(8.dp).clip(CircleShape).background(
                            when (state.gatewayState) {
                                RunState.RUNNING -> MaterialTheme.semanticColors.success
                                RunState.STARTING -> MaterialTheme.semanticColors.warning
                                else -> MaterialTheme.colorScheme.error
                            }
                        )
                    )
                    if (state.gatewayState != RunState.RUNNING) {
                        Text(
                            statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Text(
                        shortName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    HermesIcon(
                        HermesIcons.Expand,
                        null,
                        modifier = Modifier.requiredSize(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.chatBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.requiredSize(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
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
                modifier = Modifier.semantics { contentDescription = "الشاشة الحالية: ${route.labelAr()}" }
            )
        }
        Spacer(Modifier.weight(1f))
        HermesIconButton(
            HermesIcons.NewChatMark,
            "محادثة جديدة",
            onNewChat,
            modifier = Modifier.size(40.dp),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** معالج أول تشغيل: تثبيت ثم مزوّد ثم مساحة عمل ثم أذونات. كل خطوة قابلة للتخطي. */
@Composable
private fun OnboardingWizard(state: HermesUiState, onOpenProviders: () -> Unit) {
    val step = state.onboardingStep.coerceIn(0, 3)
    var projectName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { /* لا إغلاق بالخارج: التخطي صريح */ },
        title = {
            Text(
                when (step) {
                    0 -> "تثبيت Hermes"
                    1 -> "اختر المزوّد والنموذج"
                    2 -> "مساحة عملك"
                    else -> "الأذونات"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                Text("الخطوة ${step + 1} من 4",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                when (step) {
                    0 -> {
                        Text("يُثبَّت Ubuntu وHermes داخل التطبيق (نحو 6 غيغابايت). " +
                            "يستمر التثبيت في الخلفية.")
                        if (state.installing || state.ubuntuState == RunState.STARTING) {
                            LinearProgressIndicator(
                                progress = { state.installProgress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(state.installLog.ifBlank { "جارٍ التثبيت…" },
                                style = MaterialTheme.typography.bodySmall)
                        } else if (state.ubuntuState == RunState.RUNNING) {
                            Text("اكتمل التثبيت")
                        } else {
                            if (state.installLog.isNotBlank()) {
                                Text(state.installLog,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                            Text("لم يبدأ التثبيت بعد أو توقف.")
                            Button(onClick = { state.startInstall() }) { Text("بدء التثبيت") }
                        }
                    }
                    1 -> {
                        Text("المزوّد الحالي: ${state.provider}" +
                            if (state.modelName.isBlank()) " · لم يُختر نموذج بعد"
                            else " · النموذج: ${state.modelName}")
                        if (state.providerMissingKey) {
                            Text("مفتاح API غير مُدخل",
                                color = MaterialTheme.colorScheme.error)
                        }
                        Button(onClick = onOpenProviders) { Text("فتح المزوّدين والنماذج") }
                    }
                    2 -> {
                        Text("تُحفظ المشاريع في مساحة العمل: ${state.workspacePath}. " +
                            "سمِّ مشروعك الأول أو اتركه فارغاً.")
                        OutlinedTextField(
                            value = projectName,
                            onValueChange = { projectName = it },
                            label = { Text("اسم المشروع (عربي مسموح)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    else -> {
                        Text("الإشعارات: ${if (state.notificationsGranted) "مسموحة" else "غير مسموحة"} · " +
                            "استثناء البطارية: ${if (state.batteryExempt) "مفعّل" else "غير مفعّل"}. " +
                            "يمكن ضبطهما لاحقاً من الإعدادات.")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (step == 2 && projectName.isNotBlank()) {
                    state.setWorkspaceProject(projectName, true)
                }
                if (step >= 3) state.finishOnboarding()
                else state.updateOnboardingStep(step + 1)
            }) { Text(if (step >= 3) "إنهاء" else "التالي") }
        },
        dismissButton = {
            TextButton(onClick = { state.finishOnboarding() }) { Text("تخطي الكل") }
        }
    )
}

