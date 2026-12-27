package com.hermes.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import com.hermes.android.oauth.OAuthUiState

import androidx.annotation.DrawableRes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private fun linkIcon(id: String): Int = when (id) {
    "github" -> HermesIcons.Code
    "gitlab" -> HermesIcons.Git
    "notion" -> HermesIcons.Layers
    "slack" -> HermesIcons.Chat
    "linear" -> HermesIcons.Tasks
    "drive" -> HermesIcons.Database
    else -> HermesIcons.Links
}

@Composable
private fun LinkStatusBadge(status: LinkStatus, toolsReady: Boolean = false) {
    val success = MaterialTheme.semanticColors.success
    val warning = MaterialTheme.semanticColors.warning
    val error = MaterialTheme.colorScheme.error
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val (label, color) = when (status) {
        // شارة واحدة تحمل الحالتين معاً عند الجاهزية — لا ثلاث شارات خضراء مكررة.
        LinkStatus.CONNECTED -> (if (toolsReady) "متصل · الأدوات جاهزة" else "متصل") to success
        LinkStatus.CHECKING -> "جارٍ التحقق…" to warning
        LinkStatus.ERROR -> "خطأ في الربط" to error
        LinkStatus.UNAVAILABLE -> "غير متاح بعد" to muted
        LinkStatus.DISCONNECTED -> "غير متصل" to muted
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.32f))
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(color))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1
            )
        }
    }
}

/** زر إجراء مدمج 40dp لبطاقات الروابط — فصل/إعادة التحقق بلا أزرار عملاقة. */
@Composable
private fun LinkActionButton(
    label: String,
    @DrawableRes icon: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    val base = if (danger) c.error else c.onSurface
    val tint = if (enabled) base else base.copy(alpha = 0.38f)
    val interaction = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        modifier = modifier.height(40.dp).pressScale(interaction),
        shape = RoundedCornerShape(HermesRadius.md),
        border = BorderStroke(
            1.dp,
            if (danger) c.error.copy(alpha = 0.40f) else c.outlineVariant.copy(alpha = 0.65f)
        ),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = base),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        HermesIcon(icon, null, modifier = Modifier.size(14.dp), tint = tint)
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun McpStatusBadge(link: LinkConnectionState) {
    val success = MaterialTheme.semanticColors.success
    val warning = MaterialTheme.semanticColors.warning
    val error = MaterialTheme.colorScheme.error
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    val (label, color) = when {
        link.status == LinkStatus.ERROR && link.mcpEnabled ->
            "الأدوات متوقفة" to error
        link.status == LinkStatus.ERROR ->
            "الأدوات غير مفعّلة" to muted
        link.mcpInstallStatus == McpInstallStatus.INSTALLING ->
            "جارٍ تثبيت الأداة…" to warning
        link.mcpInstallStatus == McpInstallStatus.CHECKING ->
            "جارٍ فحص الأداة…" to warning
        link.mcpInstallStatus == McpInstallStatus.FAILED ->
            "تعذّر تجهيز الأداة" to error
        link.status == LinkStatus.CONNECTED &&
            link.mcpEnabled &&
            link.mcpInstallStatus == McpInstallStatus.READY ->
            "الأدوات جاهزة" to success
        link.status == LinkStatus.CONNECTED && link.mcpEnabled ->
            "بانتظار فحص الأداة" to warning
        link.status == LinkStatus.CONNECTED && !link.mcpEnabled ->
            "الأدوات غير مثبّتة" to warning
        else ->
            "تُجهَّز عند الربط" to muted
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.28f))
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = 1
        )
    }
}

@Composable
private fun ScopeChip(label: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        )
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinksScreen(state: HermesUiState) {
    var oauthSpec by remember { mutableStateOf<LinkServiceSpec?>(null) }
    var pendingDisconnect by remember { mutableStateOf<LinkServiceSpec?>(null) }
    LaunchedEffect(Unit) { state.loadLinksStatus() }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        PlainSection("الخدمات المرتبطة") {
            Text(
                "اربط حساباتك من المتصفح فقط، بلا رمز شخصي. يُحفظ التفويض محلياً وبأمان داخل الجهاز، وتُجهَّز أدوات الربط تلقائياً للخدمات المدعومة.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.linksError?.let { err ->
                Text(
                    err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            HermesLinksCatalog.all.forEach { spec ->
                val link = state.linkStates[spec.id] ?: LinkConnectionState(
                    status = if (spec.available) LinkStatus.DISCONNECTED else LinkStatus.UNAVAILABLE,
                    mcpInstallStatus = if (spec.mcp == null) McpInstallStatus.NONE else McpInstallStatus.IDLE
                )
                val busy = state.linksBusyId == spec.id ||
                    link.status == LinkStatus.CHECKING ||
                    link.mcpInstallStatus == McpInstallStatus.INSTALLING ||
                    link.mcpInstallStatus == McpInstallStatus.CHECKING
                val connected = link.status == LinkStatus.CONNECTED
                val mcpReady = connected && link.mcpEnabled && link.mcpInstallStatus == McpInstallStatus.READY
                val mcpActive = link.mcpInstallStatus == McpInstallStatus.INSTALLING ||
                    link.mcpInstallStatus == McpInstallStatus.CHECKING ||
                    link.mcpInstallStatus == McpInstallStatus.FAILED
                // شارة الأدوات تظهر فقط حين تحمل معلومة غير مكررة (تحذير/تثبيت/فشل/توقف).
                val showMcpChip = spec.mcp != null && !mcpReady &&
                    (connected || link.status == LinkStatus.ERROR || mcpActive)
                val borderColor = when (link.status) {
                    LinkStatus.CONNECTED -> MaterialTheme.semanticColors.success.copy(alpha = 0.40f)
                    LinkStatus.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                }
                Surface(
                    shape = RoundedCornerShape(HermesRadius.lg),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(HermesSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
                        ) {
                            if (hasServiceIcon(spec.id)) {
                                ServiceIcon(spec.id, spec.displayName)
                            } else {
                                RowIconBox(linkIcon(spec.id), spec.displayName)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    spec.displayName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                // سطر ثانوي واحد: الحساب عند وجوده، وإلا وصف الخدمة.
                                Text(
                                    if (link.account.isNotBlank()) "الحساب: ${link.account}" else spec.descriptionAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                            }
                            LinkStatusBadge(link.status, toolsReady = mcpReady)
                        }
                        if (link.status == LinkStatus.ERROR && link.detail.isNotBlank()) {
                            Text(
                                link.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        // تفصيل التجهيز فقط أثناء العمل أو الفشل — لا «مثبت وجاهز» مكررة.
                        if (spec.mcp != null && link.mcpInstallDetail.isNotBlank() && mcpActive) {
                            Text(
                                link.mcpInstallDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (link.mcpInstallStatus == McpInstallStatus.FAILED)
                                    MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (spec.scopes.isNotEmpty() || showMcpChip) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                spec.scopes.forEach { ScopeChip(it) }
                                if (showMcpChip) McpStatusBadge(link)
                            }
                        }
                        // الملاحظة إرشاد للربط — تُخفى عند الاتصال الناجح.
                        if (spec.noteAr.isNotBlank() && !connected) {
                            Text(
                                spec.noteAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                        }
                        when {
                            !spec.available -> Unit
                            busy -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                    Text(
                                        if (link.mcpInstallStatus == McpInstallStatus.INSTALLING)
                                            "جارٍ تجهيز أداة ${spec.displayName}…"
                                        else "جارٍ التحقق من ${spec.displayName}…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            connected -> {
                                if (spec.mcp != null &&
                                    (!link.mcpEnabled || link.mcpInstallStatus != McpInstallStatus.READY)
                                ) {
                                    PrimaryAction(
                                        if (link.mcpInstallStatus == McpInstallStatus.FAILED)
                                            "إعادة تثبيت أداة ${spec.displayName}"
                                        else "تجهيز وتفعيل أداة ${spec.displayName}",
                                        Modifier.fillMaxWidth().height(40.dp)
                                    ) { state.installLinkMcp(spec) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                                    LinkActionButton(
                                        "إعادة التحقق", HermesIcons.Refresh,
                                        Modifier.weight(1f), enabled = !busy
                                    ) { state.verifyLink(spec) }
                                    LinkActionButton(
                                        "فصل", HermesIcons.Close,
                                        Modifier.weight(1f), enabled = !busy, danger = true
                                    ) { pendingDisconnect = spec }
                                }
                            }
                            else -> {
                                PrimaryAction(
                                    if (link.status == LinkStatus.ERROR) "إعادة الربط عبر المتصفح"
                                    else "ربط عبر المتصفح",
                                    Modifier.fillMaxWidth().height(40.dp)
                                ) { oauthSpec = spec; state.startOAuth(spec) }
                            }
                        }
                    }
                }
            }
        }
    }
    oauthSpec?.let { spec ->
        state.oauthState?.let { ui ->
            OAuthDialog(spec, ui, onDismiss = { oauthSpec = null; state.clearOAuthState() })
        }
    }
    pendingDisconnect?.let { spec ->
        ConfirmDialog(
            title = "فصل ${spec.displayName}؟",
            text = if (spec.mcp != null)
                "سيُحذف رمز الوصول وتُعطَّل الأدوات المرتبطة بهذه الخدمة."
            else "سيُحذف رمز الوصول المحفوظ لهذه الخدمة.",
            confirmLabel = "فصل",
            onConfirm = {
                state.disconnectLink(spec)
                pendingDisconnect = null
            },
            onDismiss = { pendingDisconnect = null }
        )
    }
}

@Composable
private fun OAuthDialog(spec: LinkServiceSpec, uiState: OAuthUiState, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(HermesRadius.xl),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("ربط ${spec.displayName} عبر المتصفح") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                when (uiState) {
                    is OAuthUiState.DeviceCode -> {
                        Text("افتح المتصفح وأدخل هذا الرمز:", style = MaterialTheme.typography.bodySmall)
                        Surface(
                            shape = RoundedCornerShape(HermesRadius.md),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(HermesSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(uiState.userCode, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { clipboard.setText(AnnotatedString(uiState.userCode)) }) { Text("نسخ") }
                            }
                        }
                        Text(
                            "الرمز صالح لمدة ${uiState.expiresInSec / 60} دقيقة تقريباً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PrimaryAction("فتح المتصفح", Modifier.fillMaxWidth().height(40.dp)) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uiState.verificationUri))) }
                        }
                    }
                    is OAuthUiState.OpenBrowser ->
                        Text("فُتح المتصفح. أكمل التفويض ثم ارجع إلى التطبيق.", style = MaterialTheme.typography.bodyMedium)
                    OAuthUiState.Waiting -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("جارٍ التحقق من التفويض…", style = MaterialTheme.typography.bodySmall)
                    }
                    is OAuthUiState.Error ->
                        Text(uiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    is OAuthUiState.Success ->
                        Text("تم الربط بنجاح.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            if (uiState is OAuthUiState.Error || uiState is OAuthUiState.Success) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) { Text("إغلاق") }
            }
        },
        dismissButton = {
            if (uiState !is OAuthUiState.Success) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) { Text("إلغاء") }
            }
        }
    )
}
