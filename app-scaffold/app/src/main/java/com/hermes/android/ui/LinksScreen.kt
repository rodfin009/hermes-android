package com.hermes.android.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private fun linkIcon(id: String): Int = when (id) {
    "github" -> HermesIcons.Code
    "gitlab" -> HermesIcons.Git
    "notion" -> HermesIcons.Layers
    "slack" -> HermesIcons.Chat
    "linear" -> HermesIcons.Tasks
    "drive" -> HermesIcons.Database
    else -> HermesIcons.ExternalLink
}

@Composable
private fun LinkStatusBadge(status: LinkStatus) {
    val success = MaterialTheme.semanticColors.success
    val warning = MaterialTheme.semanticColors.warning
    val error = MaterialTheme.colorScheme.error
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val (label, color) = when (status) {
        LinkStatus.CONNECTED -> "متصل" to success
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
    var connecting by remember { mutableStateOf<LinkServiceSpec?>(null) }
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
                "اربط حساباتك برمز وصول مباشرة من الواجهة. يُحفظ الرمز محلياً وبأمان داخل الجهاز، وتُجهَّز أدوات الربط تلقائياً للخدمات المدعومة.",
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
                val borderColor = when (link.status) {
                    LinkStatus.CONNECTED -> MaterialTheme.semanticColors.success.copy(alpha = 0.40f)
                    LinkStatus.ERROR -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                }

                Surface(
                    shape = RoundedCornerShape(HermesRadius.xl),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.padding(HermesSpacing.card),
                        verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        spec.displayName,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (link.status == LinkStatus.CONNECTED) {
                                        SuccessCheck(
                                            contentDescription = "متصل",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    spec.descriptionAr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinkStatusBadge(link.status)
                        }

                        if (link.account.isNotBlank()) {
                            Text(
                                "الحساب: ${link.account}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (link.status == LinkStatus.ERROR && link.detail.isNotBlank()) {
                            Text(
                                "${link.detail}. تحقق من الرمز وصلاحياته ثم أعد المحاولة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (spec.mcp != null &&
                            link.status == LinkStatus.CONNECTED &&
                            link.mcpInstallDetail.isNotBlank()
                        ) {
                            Text(
                                link.mcpInstallDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (link.mcpInstallStatus == McpInstallStatus.FAILED)
                                    MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (spec.scopes.isNotEmpty() || spec.mcp != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                spec.scopes.forEach { ScopeChip(it) }
                                if (spec.mcp != null) {
                                    McpStatusBadge(link)
                                }
                            }
                        }
                        if (spec.noteAr.isNotBlank()) {
                            Text(
                                spec.noteAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                        modifier = Modifier.size(18.dp),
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
                            link.status == LinkStatus.CONNECTED -> {
                                if (spec.mcp != null &&
                                    (!link.mcpEnabled || link.mcpInstallStatus != McpInstallStatus.READY)
                                ) {
                                    PrimaryAction(
                                        if (link.mcpInstallStatus == McpInstallStatus.FAILED)
                                            "إعادة تثبيت أداة ${spec.displayName}"
                                        else "تجهيز وتفعيل أداة ${spec.displayName}",
                                        Modifier.fillMaxWidth()
                                    ) { state.installLinkMcp(spec) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                                    IconOutlinedButton(
                                        HermesIcons.Refresh, "إعادة التحقق",
                                        Modifier.weight(1f), enabled = !busy
                                    ) { state.verifyLink(spec) }
                                    IconOutlinedButton(
                                        HermesIcons.Close, "فصل",
                                        Modifier.weight(1f), enabled = !busy
                                    ) { pendingDisconnect = spec }
                                }
                            }
                            else -> {
                                PrimaryAction(
                                    if (link.status == LinkStatus.ERROR) "إعادة ربط ${spec.displayName}"
                                    else "ربط ${spec.displayName}",
                                    Modifier.fillMaxWidth()
                                ) { connecting = spec }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(HermesSpacing.sm))
    }

    connecting?.let { spec ->
        LinkTokenDialog(
            spec = spec,
            onDismiss = { connecting = null },
            onSubmit = { token ->
                connecting = null
                state.connectLink(spec, token)
            }
        )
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
private fun LinkTokenDialog(
    spec: LinkServiceSpec,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var token by remember(spec.id) { mutableStateOf("") }
    var visible by remember(spec.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(HermesRadius.xl),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("ربط ${spec.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                Text(
                    "الصق ${spec.tokenLabelAr}. يُحفظ محلياً وبأمان داخل الجهاز فقط، ولا يبقى ظاهراً بعد الإرسال.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(spec.tokenLabelAr) },
                    placeholder = { Text(spec.placeholder, style = MaterialTheme.typography.bodySmall) },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(
                            onClick = { visible = !visible },
                            modifier = Modifier.semantics {
                                contentDescription = if (visible) "إخفاء الرمز" else "إظهار الرمز"
                            }
                        ) {
                            HermesIcon(
                                if (visible) HermesIcons.EyeOff else HermesIcons.Eye,
                                null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                if (spec.scopes.isNotEmpty()) {
                    Text(
                        "الصلاحيات المقترحة: ${spec.scopes.joinToString("، ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = token.isNotBlank(),
                onClick = {
                    val submitted = token
                    token = ""
                    onSubmit(submitted)
                },
                modifier = Modifier.heightIn(min = 44.dp)
            ) { Text("ربط والتحقق") }
        },
        dismissButton = {
            TextButton(
                onClick = { token = ""; onDismiss() },
                modifier = Modifier.heightIn(min = 44.dp)
            ) { Text("إلغاء") }
        }
    )
}
