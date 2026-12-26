package com.hermes.android.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * شاشة معاينة localhost بـ WebView حقيقي (بدل النسخة البدائية):
 * - شريط URL قابل للتعديل (يقبل `localhost:3000`، `:3000`، `3000`، أو URL كامل).
 * - أزرار تحكم دائرية: رجوع، تقدم، تحديث، فتح في المتصفح.
 * - شريط تقدم تحميل أعلى الصفحة.
 * - حالة خطأ أنيقة مع زر «إعادة المحاولة».
 * - شارة المنفذ في الطرف (`:${state.previewPort}`).
 * - لافتة تلميح عند عدم وجود خادم نشط (`!state.previewOpen`).
 * جميع الأيقونات من [HermesIcons] مع دوران RTL صحيح.
 */
@Composable
fun PreviewScreen(state: HermesUiState) {
    val context = LocalContext.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val defaultUrl = "http://localhost:${state.previewPort}"
    var currentUrl by remember { mutableStateOf(defaultUrl) }
    var addressBar by remember { mutableStateOf(defaultUrl) }
    var isLoading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    fun normalize(raw: String): String {
        val t = raw.trim()
        return when {
            t.isEmpty() -> defaultUrl
            t.startsWith("http://", true) || t.startsWith("https://", true) -> t
            t.startsWith("localhost", true) -> "http://$t"
            t.startsWith(":") -> "http://localhost$t"
            t.all { it.isDigit() } -> "http://localhost:$t"
            // بلا مخطط (بنقطة أو بدونها): http:// مباشرة، لا localhost:example.com
            else -> "http://$t"
        }
    }

    fun navigate(raw: String) {
        val url = normalize(raw)
        addressBar = url
        currentUrl = url
        errorMessage = null
        webView?.loadUrl(url)
    }

    DisposableEffect(Unit) {
        onDispose { webView?.destroy() }
    }

    // إعادة تحميل عند جاهزية الخادم (previewOpen) أو طلب إعادة تحميل صريح.
    var firstReadyCheck by remember { mutableStateOf(true) }
    LaunchedEffect(state.previewOpen, state.previewReloads) {
        if (firstReadyCheck) {
            firstReadyCheck = false // التحميل الأول من factory
        } else if (state.previewOpen) {
            errorMessage = null
            webView?.loadUrl(currentUrl)
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (!state.previewOpen) {
            Surface(
                shape = RoundedCornerShape(HermesRadius.md),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(
                    1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                ),
                modifier = Modifier.fillMaxWidth().padding(
                    horizontal = HermesSpacing.lg, vertical = HermesSpacing.xs
                )
            ) {
                Row(
                    Modifier.padding(
                        horizontal = HermesSpacing.md, vertical = HermesSpacing.sm
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HermesIcon(HermesIcons.Info, "تنبيه",
                        modifier = Modifier.size(HermesIconSize.compact),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Text(
                        "لا يوجد خادم نشط على localhost:${state.previewPort}. " +
                            "شغّل مشروعاً من المحادثة أو اكتب URL يدوياً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(
                1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            ),
            modifier = Modifier.fillMaxWidth().padding(
                horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm
            )
        ) {
            Row(
                Modifier.padding(
                    start = HermesSpacing.md, end = 4.dp, top = 4.dp, bottom = 4.dp
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HermesIcon(HermesIcons.Globe, "URL",
                    modifier = Modifier.size(HermesIconSize.compact),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(HermesSpacing.sm))
                Box(Modifier.weight(1f)) {
                    if (addressBar.isEmpty()) {
                        Text(defaultUrl,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace)
                    }
                    BasicTextField(
                        value = addressBar,
                        onValueChange = { addressBar = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = { navigate(addressBar) }
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().semantics {
                            contentDescription = "شريط عنوان المعاينة"
                        }
                    )
                }
                HermesIconButton(
                    icon = if (isLoading) HermesIcons.Close else HermesIcons.SendUp,
                    contentDescription = if (isLoading) "إيقاف التحميل" else "انتقال",
                    onClick = {
                        if (isLoading) webView?.stopLoading()
                        else navigate(addressBar)
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        if (isLoading && progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        } else {
            Spacer(Modifier.height(3.dp))
        }

        Row(
            Modifier.fillMaxWidth().padding(
                horizontal = HermesSpacing.lg, vertical = HermesSpacing.xs
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
        ) {
            NavControlButton(
                icon = HermesIcons.Expand, label = "رجوع",
                rotation = if (isRtl) 270f else 90f,
                onClick = { webView?.let { if (it.canGoBack()) it.goBack() } },
                enabled = canGoBack
            )
            NavControlButton(
                icon = HermesIcons.Expand, label = "تقدم",
                rotation = if (isRtl) 90f else 270f,
                onClick = { webView?.let { if (it.canGoForward()) it.goForward() } },
                enabled = canGoForward
            )
            NavControlButton(
                icon = HermesIcons.Loading, label = "تحديث",
                onClick = { errorMessage = null; webView?.reload() }
            )
            NavControlButton(
                icon = HermesIcons.Globe, label = "فتح في المتصفح",
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))
                        )
                    }
                }
            )
            Spacer(Modifier.weight(1f))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Text(
                    ":${state.previewPort}",
                    modifier = Modifier.padding(
                        horizontal = HermesSpacing.sm, vertical = 4.dp
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(
                                view: WebView?, url: String?, favicon: Bitmap?
                            ) {
                                isLoading = true
                                errorMessage = null
                            }
                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                canGoBack = view?.canGoBack() ?: false
                                canGoForward = view?.canGoForward() ?: false
                                url?.let {
                                    addressBar = it
                                    currentUrl = it
                                }
                            }
                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                // خطأ الإطار الرئيسي فقط؛ أخطاء الموارد الفرعية لا تحجب الصفحة.
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    errorMessage = error?.description?.toString()
                                        ?: "تعذّر تحميل الصفحة"
                                }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(
                                view: WebView?, newProgress: Int
                            ) {
                                progress = newProgress
                            }
                        }
                        loadUrl(defaultUrl)
                    }.also { webView = it }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (errorMessage != null) {
                Box(
                    Modifier.fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        Modifier.padding(HermesSpacing.xxl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)
                    ) {
                        Box(
                            Modifier.size(64.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.errorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            HermesIcon(HermesIcons.Info, "خطأ",
                                modifier = Modifier.size(32.dp),
                                tint = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        Text("تعذّر فتح الصفحة",
                            style = MaterialTheme.typography.titleMedium)
                        Text(errorMessage ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(currentUrl,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        PrimaryAction(
                            text = "إعادة المحاولة",
                            onClick = {
                                errorMessage = null
                                webView?.loadUrl(currentUrl)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavControlButton(
    icon: Int,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    rotation: Float = 0f,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.38f),
        contentColor = contentColor,
        modifier = Modifier.size(HermesIconSize.touchTarget).semantics {
            contentDescription = label
            role = Role.Button
        }
    ) {
        Box(contentAlignment = Alignment.Center) {
            HermesIcon(icon, label,
                modifier = Modifier.size(HermesIconSize.standard).rotate(rotation),
                tint = if (enabled) contentColor else contentColor.copy(alpha = 0.38f))
        }
    }
}