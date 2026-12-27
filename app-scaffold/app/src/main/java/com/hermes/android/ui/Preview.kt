package com.hermes.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private fun isLocalHost(host: String?): Boolean =
    host == "localhost" || host == "127.0.0.1" || host == "0.0.0.0" || host == "10.0.2.2"

private fun openExternal(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** خطأ WebView خام بالإنجليزية لا يُعرض أبداً — ترجمة عربية مفهومة. */
private fun arabicWebError(desc: String?): String {
    val d = desc.orEmpty()
    return when {
        d.contains("CONNECTION_REFUSED", true) -> "لا يوجد خادم يعمل على هذا العنوان داخل Ubuntu بعد."
        d.contains("TIMED_OUT", true) -> "انتهت مهلة الاتصال بالخادم."
        d.contains("NAME_NOT_RESOLVED", true) -> "تعذّر العثور على هذا العنوان."
        d.contains("INTERNET_DISCONNECTED", true) -> "لا يوجد اتصال بالشبكة."
        d.contains("CONNECTION_RESET", true) -> "أُغلق الاتصال بالخادم أثناء التحميل."
        else -> "تعذّر تحميل الصفحة من خادم المعاينة."
    }
}

private fun buildWebView(
    ctx: Context,
    url: String,
    onStarted: () -> Unit,
    onFinished: (String?) -> Unit,
    onMainError: (String) -> Unit,
    onProgress: (Int) -> Unit,
    onNavState: (Boolean, Boolean) -> Unit = { _, _ -> }
): WebView = WebView(ctx).apply {
    settings.javaScriptEnabled = true
    settings.domStorageEnabled = true
    settings.allowFileAccess = false
    settings.allowContentAccess = false
    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    settings.setSupportMultipleWindows(false)

    webViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
            val u = request?.url ?: return false
            if (u.scheme != "http" && u.scheme != "https") return false
            return if (isLocalHost(u.host)) {
                false
            } else {
                openExternal(ctx, u.toString())
                true
            }
        }

        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) = onStarted()

        override fun onPageFinished(view: WebView?, url: String?) {
            onFinished(url)
            onNavState(view?.canGoBack() == true, view?.canGoForward() == true)
        }

        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            onNavState(view?.canGoBack() == true, view?.canGoForward() == true)
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?
        ) {
            if (request?.isForMainFrame == true) {
                onMainError(arabicWebError(error?.description?.toString()))
                view?.stopLoading()
            }
        }
    }

    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) = onProgress(newProgress)
    }

    loadUrl(url)
}

@Composable
private fun PortBadge(port: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                "منفذ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    port,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** زر معاينة موحّد: الأساسي أبيض على تدرّج الهوية، والثانوي سطح محايد. */
@Composable
private fun PreviewPillButton(
    icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    compact: Boolean = false
) {
    val shape = RoundedCornerShape(999.dp)
    val gradient = primary && enabled
    val fg = when {
        gradient -> hermesOnAccent()
        enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    }
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides androidx.compose.ui.unit.Dp.Unspecified) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        color = if (gradient) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = fg,
        modifier = modifier
            .height(if (compact) 32.dp else 40.dp)
            .then(if (gradient) Modifier.background(hermesAccentBrush(), shape) else Modifier)
            .semantics {
                contentDescription = label
                role = Role.Button
            }
    ) {
        Row(
            Modifier.padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 4.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            HermesIcon(
                icon = icon,
                contentDescription = null,
                modifier = Modifier.size(HermesIconSize.compact),
                tint = fg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1
            )
        }
    }
    }
}

@Composable
fun PreviewInlineCard(
    card: PreviewCard,
    serverAlive: Boolean,
    reloads: Int,
    onExpandFull: () -> Unit,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    var expanded by rememberSaveable(card.port) { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var miniError by remember { mutableStateOf<String?>(null) }
    var lastReload by remember { mutableIntStateOf(reloads) }

    DisposableEffect(expanded, card.url) {
        onDispose {
            webView?.destroy()
            webView = null
        }
    }

    Surface(
        shape = RoundedCornerShape(HermesRadius.xl),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "بطاقة معاينة ${card.title} على المنفذ ${card.port}"
            }
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(hermesAccentBrush())
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HermesIconTile(
                    HermesIcons.PreviewWindow,
                    null,
                    size = 40.dp,
                    iconSize = 20.dp,
                    active = true,
                    glow = serverAlive
                )
                Spacer(Modifier.width(HermesSpacing.md))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            card.title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(HermesSpacing.sm))
                        PortBadge(card.port)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(if (serverAlive) RunState.RUNNING else RunState.STOPPED)
                        Spacer(Modifier.width(HermesSpacing.xs))
                        Text(
                            if (serverAlive) "الخادم يعمل داخل Ubuntu" else "الخادم متوقف حالياً",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HermesIconButton(
                    if (expanded) HermesIcons.Collapse else HermesIcons.Expand,
                    if (expanded) "طي المعاينة" else "توسيع المعاينة داخل المحادثة",
                    onClick = { expanded = !expanded },
                    containerColor = Color.Transparent
                )
                HermesIconButton(
                    HermesIcons.Close,
                    "إخفاء بطاقة المعاينة",
                    onDismiss,
                    containerColor = Color.Transparent
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    Modifier.padding(
                        start = HermesSpacing.md,
                        end = HermesSpacing.md,
                        bottom = HermesSpacing.md
                    )
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(HermesRadius.md))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                buildWebView(
                                    ctx,
                                    card.url,
                                    { miniError = null },
                                    { },
                                    { miniError = it },
                                    { }
                                ).also { webView = it }
                            },
                            update = { w ->
                                if (reloads != lastReload) {
                                    lastReload = reloads
                                    miniError = null
                                    w.loadUrl(card.url)
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(if (miniError == null) 1f else 0f)
                        )

                        if (miniError != null) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surface),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(HermesSpacing.lg)
                                ) {
                                    HermesIcon(
                                        HermesIcons.Warning,
                                        null,
                                        modifier = Modifier.size(24.dp),
                                        tint = MaterialTheme.semanticColors.warning
                                    )
                                    Spacer(Modifier.height(HermesSpacing.sm))
                                    Text(miniError ?: "", style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(HermesSpacing.sm))
                                    PreviewPillButton(
                                        icon = HermesIcons.Refresh,
                                        label = "إعادة المحاولة",
                                        onClick = {
                                            miniError = null
                                            onRefresh()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(HermesSpacing.sm))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PreviewPillButton(
                            icon = HermesIcons.Refresh,
                            label = "تحديث",
                            onClick = { onRefresh() },
                            modifier = Modifier.weight(1f)
                        )
                        PreviewPillButton(
                            icon = HermesIcons.Expand,
                            label = "ملء الشاشة",
                            onClick = onExpandFull,
                            modifier = Modifier.weight(1f),
                            primary = true
                        )
                        PreviewPillButton(
                            icon = HermesIcons.ExternalLink,
                            label = "المتصفح",
                            onClick = { openExternal(context, card.url) }
                        )
                    }
                }
            }
        }
    }
}

/** شاشة المعاينة: ترويسة واحدة، شريط تنقّل أيقوني واحد، وبطاقة خطأ محدّدة. */
@Composable
fun PreviewScreen(state: HermesUiState, onBack: () -> Unit, onAskAgent: (String) -> Unit) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val url = state.previewCard?.url ?: "http://localhost:${state.previewPort}"

    var isLoading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var copiedUrl by remember { mutableStateOf(false) }

    LaunchedEffect(copiedUrl) {
        if (copiedUrl) {
            kotlinx.coroutines.delay(1600)
            copiedUrl = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.destroy()
            webView = null
        }
    }

    var firstReadyCheck by remember { mutableStateOf(true) }
    LaunchedEffect(state.previewOpen, state.previewReloads) {
        if (firstReadyCheck) {
            firstReadyCheck = false
        } else if (state.previewOpen) {
            errorMessage = null
            webView?.loadUrl(url)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(
                    start = HermesSpacing.sm,
                    end = HermesSpacing.md,
                    top = HermesSpacing.sm,
                    bottom = HermesSpacing.xs
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
        ) {
            BackIconButton(onClick = onBack)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    Modifier.padding(start = HermesSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HermesIcon(
                        HermesIcons.Globe,
                        null,
                        modifier = Modifier.size(HermesIconSize.compact),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(HermesSpacing.sm))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            url,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = "عنوان المعاينة: $url" }
                        )
                    }
                    HermesIconButton(
                        icon = if (copiedUrl) HermesIcons.Check else HermesIcons.Copy,
                        contentDescription = if (copiedUrl) "نُسخ العنوان" else "نسخ العنوان",
                        onClick = {
                            context.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText("preview-url", url))
                            copiedUrl = true
                        },
                        modifier = Modifier.size(40.dp),
                        containerColor = Color.Transparent,
                        contentColor = if (copiedUrl) {
                            MaterialTheme.semanticColors.success
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }

        if (isLoading && progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        } else {
            Spacer(Modifier.height(3.dp))
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                ),
                modifier = Modifier.height(40.dp)
            ) {
                Row(
                    Modifier.padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HermesIconButton(
                        icon = if (isRtl) HermesIcons.ChevronRight else HermesIcons.ChevronLeft,
                        contentDescription = "السابق",
                        onClick = { webView?.let { if (it.canGoBack()) it.goBack() } },
                        containerColor = Color.Transparent,
                        enabled = canGoBack,
                        size = 36.dp, iconSize = 18.dp
                    )
                    HermesIconButton(
                        icon = if (isRtl) HermesIcons.ChevronLeft else HermesIcons.ChevronRight,
                        contentDescription = "التالي",
                        onClick = { webView?.let { if (it.canGoForward()) it.goForward() } },
                        containerColor = Color.Transparent,
                        enabled = canGoForward,
                        size = 36.dp, iconSize = 18.dp
                    )
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(20.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    )
                    HermesIconButton(
                        icon = HermesIcons.Refresh,
                        contentDescription = "تحديث",
                        onClick = {
                            errorMessage = null
                            webView?.reload()
                        },
                        containerColor = Color.Transparent,
                        size = 36.dp, iconSize = 18.dp
                    )
                    HermesIconButton(
                        icon = HermesIcons.ExternalLink,
                        contentDescription = "فتح في المتصفح",
                        onClick = { openExternal(context, url) },
                        containerColor = Color.Transparent,
                        size = 36.dp, iconSize = 18.dp
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (!state.previewOpen) {
                PreviewPillButton(
                    icon = HermesIcons.Play,
                    label = "شغّل خادماً",
                    onClick = {
                        onAskAgent("شغّل مشروع Next.js على المنفذ 3000 واعرض المعاينة في المحادثة.")
                    },
                    primary = true
                )
            }
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                factory = { ctx ->
                    buildWebView(
                        ctx,
                        url,
                        {
                            isLoading = true
                            errorMessage = null
                        },
                        { isLoading = false },
                        {
                            isLoading = false
                            errorMessage = it
                        },
                        { progress = it },
                        { back, fwd ->
                            canGoBack = back
                            canGoForward = fwd
                        }
                    ).also { webView = it }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (errorMessage == null) 1f else 0f)
            )

            if (errorMessage != null) {
                val warning = MaterialTheme.semanticColors.warning
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(HermesRadius.xl),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth()
                    ) {
                        Column(
                            Modifier.padding(HermesSpacing.xl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)
                        ) {
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .drawBehind {
                                        drawCircle(
                                            color = warning.copy(alpha = 0.35f),
                                            radius = size.minDimension / 2 - 0.5.dp.toPx(),
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                HermesIcon(
                                    HermesIcons.Warning,
                                    null,
                                    modifier = Modifier.size(26.dp),
                                    tint = warning
                                )
                            }
                            Text(
                                "تعذّر فتح الصفحة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                errorMessage ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(HermesSpacing.sm))
                            PrimaryAction("إعادة المحاولة", Modifier.fillMaxWidth()) {
                                errorMessage = null
                                webView?.loadUrl(url)
                            }
                            IconOutlinedButton(
                                HermesIcons.Bot,
                                "اطلب من الوكيل إصلاحه",
                                Modifier.fillMaxWidth()
                            ) {
                                onAskAgent("المعاينة على $url لا تعمل. افحص الخادم وأصلحه ثم أعد تشغيله.")
                            }
                        }
                    }
                }
            }
        }
    }
}
