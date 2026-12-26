// ===== app/src/main/java/com/hermes/android/ui/Preview.kt =====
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

private fun isLocalHost(host: String?): Boolean =
    host == "localhost" || host == "127.0.0.1" || host == "0.0.0.0" || host == "10.0.2.2"

private fun openExternal(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/**
 * WebView معاينة مقفول: لا ملفات، لا mixed-content، والروابط الخارجية
 * تفتح في المتصفح بدل أن تبتلعها المعاينة. حالة التنقل تتحدث حياً.
 */
private fun buildWebView(
    ctx: Context, url: String,
    onStarted: () -> Unit, onFinished: (String?) -> Unit,
    onMainError: (String) -> Unit, onProgress: (Int) -> Unit,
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
            return if (isLocalHost(u.host)) false else { openExternal(ctx, u.toString()); true }
        }
        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) = onStarted()
        override fun onPageFinished(view: WebView?, url: String?) {
            onFinished(url)
            onNavState(view?.canGoBack() == true, view?.canGoForward() == true)
        }
        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
            onNavState(view?.canGoBack() == true, view?.canGoForward() == true)
        }
        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
            if (request?.isForMainFrame == true) onMainError(error?.description?.toString() ?: "تعذّر تحميل الصفحة")
        }
    }
    webChromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView?, newProgress: Int) = onProgress(newProgress)
    }
    loadUrl(url)
}

@Composable
fun PreviewInlineCard(
    card: PreviewCard, serverAlive: Boolean, reloads: Int,
    onExpandFull: () -> Unit, onDismiss: () -> Unit, onRefresh: () -> Unit
) {
    val context = LocalContext.current
    var expanded by rememberSaveable(card.port) { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var miniError by remember { mutableStateOf<String?>(null) }
    var lastReload by remember { mutableIntStateOf(reloads) }
    // دورة حياة صحيحة: الطي يدمّر WebView فعلاً — لا تسريب مع كل طي/توسيع.
    DisposableEffect(expanded, card.url) {
        onDispose { webView?.destroy(); webView = null }
    }
    Surface(
        shape = RoundedCornerShape(HermesRadius.xl),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "بطاقة معاينة ${card.title} على المنفذ ${card.port}" }
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(3.dp).background(hermesAccentBrush()))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HermesIconTile(HermesIcons.PreviewWindow, null, size = 40.dp, iconSize = 20.dp, gradient = true, glow = serverAlive)
                Spacer(Modifier.width(HermesSpacing.md))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            card.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(HermesSpacing.sm))
                        Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                            Text(
                                ":${card.port}", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(if (serverAlive) RunState.RUNNING else RunState.STOPPED)
                        Spacer(Modifier.width(HermesSpacing.xs))
                        Text(
                            if (serverAlive) "الخادم يعمل داخل Ubuntu" else "الخادم متوقف حالياً",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HermesIconButton(
                    if (expanded) HermesIcons.Collapse else HermesIcons.Expand,
                    if (expanded) "طي المعاينة" else "توسيع المعاينة داخل المحادثة",
                    onClick = { expanded = !expanded }, containerColor = Color.Transparent
                )
                HermesIconButton(HermesIcons.Close, "إخفاء بطاقة المعاينة", onDismiss, containerColor = Color.Transparent)
            }
            AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(start = HermesSpacing.md, end = HermesSpacing.md, bottom = HermesSpacing.md)) {
                    Box(
                        Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(HermesRadius.md))
                            .background(MaterialTheme.colorScheme.surface)
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                buildWebView(ctx, card.url, { miniError = null }, { }, { miniError = it }, { })
                                    .also { webView = it }
                            },
                            update = { w -> if (reloads != lastReload) { lastReload = reloads; miniError = null; w.loadUrl(card.url) } },
                            modifier = Modifier.fillMaxSize()
                        )
                        if (miniError != null) {
                            Box(
                                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    HermesIcon(HermesIcons.Warning, null, modifier = Modifier.size(24.dp), tint = MaterialTheme.semanticColors.warning)
                                    Spacer(Modifier.height(HermesSpacing.sm))
                                    Text("الخادم لا يرد بعد", style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(HermesSpacing.sm))
                                    SecondaryAction("إعادة المحاولة") { miniError = null; onRefresh() }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(HermesSpacing.sm))
                    Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        SecondaryAction("تحديث", Modifier.weight(1f)) { onRefresh() }
                        PrimaryAction("ملء الشاشة", Modifier.weight(1f), onClick = onExpandFull)
                        HermesIconButton(
                            HermesIcons.ExternalLink, "فتح في المتصفح",
                            onClick = { openExternal(context, card.url) },
                            containerColor = Color.Transparent
                        )
                    }
                }
            }
        }
    }
}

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
    LaunchedEffect(copiedUrl) { if (copiedUrl) { kotlinx.coroutines.delay(1600); copiedUrl = false } }
    DisposableEffect(Unit) { onDispose { webView?.destroy(); webView = null } }
    var firstReadyCheck by remember { mutableStateOf(true) }
    LaunchedEffect(state.previewOpen, state.previewReloads) {
        if (firstReadyCheck) firstReadyCheck = false
        else if (state.previewOpen) { errorMessage = null; webView?.loadUrl(url) }
    }
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(
                start = HermesSpacing.lg, end = HermesSpacing.lg,
                top = HermesSpacing.md, bottom = HermesSpacing.sm
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackIconButton(onBack)
            Spacer(Modifier.width(HermesSpacing.md))
            HermesIconTile(HermesIcons.Preview, null, size = 40.dp, iconSize = 20.dp, gradient = true, glow = state.previewOpen)
            Spacer(Modifier.width(HermesSpacing.md))
            Column(Modifier.weight(1f)) {
                Text("المعاينة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    state.previewCard?.title ?: "مشروع الوكيل",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Text(
                    ":${state.previewPort}", modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm)
        ) {
            Row(Modifier.padding(horizontal = HermesSpacing.md, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                HermesIcon(HermesIcons.Globe, null, modifier = Modifier.size(HermesIconSize.compact), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(HermesSpacing.sm))
                Text(
                    url, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).semantics { contentDescription = "عنوان المعاينة: $url" }
                )
                HermesIconButton(
                    if (copiedUrl) HermesIcons.Check else HermesIcons.Copy,
                    if (copiedUrl) "نُسخ العنوان" else "نسخ العنوان",
                    onClick = {
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("preview-url", url))
                        copiedUrl = true
                    },
                    containerColor = Color.Transparent,
                    contentColor = if (copiedUrl) MaterialTheme.semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                )
                StatusDot(if (state.previewOpen) RunState.RUNNING else RunState.STOPPED)
            }
        }
        if (isLoading && progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().height(3.dp),
                color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        } else Spacer(Modifier.height(3.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.xs),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
        ) {
            // دلالات صحيحة: أسهم اتجاهية للرجوع/التقدّم، وRefresh للتحديث.
            NavControlButton(
                if (isRtl) HermesIcons.ChevronRight else HermesIcons.ChevronLeft, "رجوع",
                { webView?.let { if (it.canGoBack()) it.goBack() } }, enabled = canGoBack
            )
            NavControlButton(
                if (isRtl) HermesIcons.ChevronLeft else HermesIcons.ChevronRight, "تقدم",
                { webView?.let { if (it.canGoForward()) it.goForward() } }, enabled = canGoForward
            )
            NavControlButton(
                HermesIcons.Refresh, "تحديث",
                { errorMessage = null; webView?.reload() },
                contentColor = if (isLoading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            NavControlButton(HermesIcons.ExternalLink, "فتح في المتصفح", { openExternal(context, url) })
            Spacer(Modifier.weight(1f))
            if (!state.previewOpen) SecondaryAction("شغّل خادماً") {
                onAskAgent("شغّل مشروع Next.js على المنفذ 3000 واعرض المعاينة في المحادثة.")
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { ctx ->
                    buildWebView(
                        ctx, url,
                        { isLoading = true; errorMessage = null },
                        { isLoading = false },
                        { isLoading = false; errorMessage = it },
                        { progress = it },
                        { back, fwd -> canGoBack = back; canGoForward = fwd }
                    ).also { webView = it }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (errorMessage != null) {
                Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        Modifier.padding(HermesSpacing.xxl), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)
                    ) {
                        HermesIconTile(HermesIcons.Warning, null, size = 64.dp, iconSize = 32.dp, active = true)
                        Text("تعذّر فتح الصفحة", style = MaterialTheme.typography.titleMedium)
                        Text(errorMessage ?: "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(url, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PrimaryAction("إعادة المحاولة") { errorMessage = null; webView?.loadUrl(url) }
                        SecondaryAction("اطلب من الوكيل إصلاحه") {
                            onAskAgent("المعاينة على $url لا تعمل. افحص الخادم وأصلحه ثم أعد تشغيله.")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavControlButton(
    icon: Int, label: String, onClick: () -> Unit,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        onClick = onClick, enabled = enabled, shape = CircleShape,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.38f),
        contentColor = contentColor,
        modifier = Modifier.size(HermesIconSize.touchTarget).semantics { contentDescription = label; role = Role.Button }
    ) {
        Box(contentAlignment = Alignment.Center) {
            HermesIcon(
                icon, null, modifier = Modifier.size(HermesIconSize.standard),
                tint = if (enabled) contentColor else contentColor.copy(alpha = 0.38f)
            )
        }
    }
}