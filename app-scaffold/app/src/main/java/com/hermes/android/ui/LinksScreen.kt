package com.hermes.android.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hermes.android.oauth.OAuthUiState

/**
 * صفحة الروابط مثل Muse: قائمة نظيفة ببحث، كل خدمة صف واحد بأيقونتها الأصلية
 * واسمها و«ربط» بالجهة المقابلة تتحول «عرض» عند ربط. «عرض» تفتح صفحة
 * الخدمة: الحسابات وإضافة حساب، أذونات قراءة/كتابة/خلفية سماح/اسأل/رفض مطبقة
 * فعلياً، إعدادات بحسب موضوع الخدمة، وفصل.
 */
@Composable
fun LinksScreen(state: HermesUiState, onOpenBrowser: () -> Unit = {}) {
    var oauthSpec by remember { mutableStateOf<LinkServiceSpec?>(null) }
    var pendingDisconnect by remember { mutableStateOf<LinkServiceSpec?>(null) }
    var selectedId by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf<String?>(null)
    }
    LaunchedEffect(Unit) { state.loadLinksStatus() }

    // واجهة موافقة Google الحقيقية (AuthorizationClient) تُفتح من هنا لأنها
    // تحتاج Activity؛ النتيجة (موافقة/رفض/إلغاء) ترجع إلى UiState.
    val activityContext = LocalContext.current
    val googleAuthLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result -> state.handleGoogleAuthIntent(result.data, result.resultCode) }
    fun connect(spec: LinkServiceSpec, write: Boolean = false) {
        if (spec.id == "wabi") {
            state.startOAuth(spec, activityContext, write = write)
            onOpenBrowser()
            return
        }
        oauthSpec = spec
        state.startOAuth(spec, activityContext, write = write) { pending ->
            runCatching {
                googleAuthLauncher.launch(
                    IntentSenderRequest.Builder(pending.intentSender).build()
                )
            }.onFailure { state.onGoogleLaunchFailed() }
        }
    }

    val selected = selectedId?.let { HermesLinksCatalog.byId(it) }
    if (selected != null) {
        androidx.activity.compose.BackHandler { selectedId = null }
        LinkDetailScreen(
            state = state,
            spec = selected,
            onBack = { selectedId = null },
            onConnect = { connect(selected) },
            onStepUp = { connect(selected, write = true) },
            onDisconnect = { pendingDisconnect = selected }
        )
    } else {
        LinksListScreen(
            state = state,
            onView = { selectedId = it.id },
            onConnect = { connect(it) }
        )
    }

    oauthSpec?.let { spec ->
        state.oauthState?.let { ui ->
            OAuthDialog(spec, ui, onDismiss = { oauthSpec = null; state.clearOAuthState() })
        }
    }
    pendingDisconnect?.let { spec ->
        ConfirmDialog(
            title = "فصل ${spec.displayName}؟",
            text = (if (spec.mcp != null)
                "سيُحذف رمز الوصول من الجهاز وتُعطَّل الأدوات المرتبطة بهذه الخدمة. "
            else "سيُحذف رمز الوصول المحفوظ من الجهاز. ") +
                "لإبطال الوصول نهائياً احذف التطبيق من حساب المزوّد أيضاً.",
            confirmLabel = "فصل",
            onConfirm = {
                state.disconnectLink(spec)
                pendingDisconnect = null
                selectedId = null
            },
            onDismiss = { pendingDisconnect = null }
        )
    }
}

private fun linkStateOf(state: HermesUiState, spec: LinkServiceSpec): LinkConnectionState =
    state.linkStates[spec.id] ?: LinkConnectionState(
        status = if (spec.available) LinkStatus.DISCONNECTED else LinkStatus.UNAVAILABLE,
        mcpInstallStatus = if (spec.mcp == null) McpInstallStatus.NONE else McpInstallStatus.IDLE
    )

@Composable
private fun LinksListScreen(
    state: HermesUiState,
    onView: (LinkServiceSpec) -> Unit,
    onConnect: (LinkServiceSpec) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()
    val all = HermesLinksCatalog.all.filter {
        q.isEmpty() || it.displayName.lowercase().contains(q) ||
            it.descriptionAr.lowercase().contains(q)
    }
    val connected = all.filter { linkStateOf(state, it).status == LinkStatus.CONNECTED }
    val available = all.filter {
        it.available && linkStateOf(state, it).status != LinkStatus.CONNECTED
    }
    val unavailable = all.filter {
        !it.available && linkStateOf(state, it).status != LinkStatus.CONNECTED
    }
    val c = MaterialTheme.colorScheme

    LazyColumn(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        contentPadding = PaddingValues(
            horizontal = HermesSpacing.screen, vertical = HermesSpacing.sm
        ),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        item {
            if (query.isEmpty()) {
                Text(
                    "اختر خدمة لربطها أو إدارة أذوناتها.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant
                )
                Spacer(Modifier.height(HermesSpacing.md))
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    autoCorrectEnabled = false
                ),
                placeholder = { Text("ابحث عن خدمة…") },
                leadingIcon = {
                    HermesIcon(
                        HermesIcons.Search, null, Modifier.size(18.dp),
                        tint = if (query.isNotEmpty()) c.primary else c.onSurfaceVariant
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            HermesIcon(HermesIcons.Close, "مسح البحث", Modifier.size(18.dp), tint = c.onSurfaceVariant)
                        }
                    }
                } else null,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = c.surfaceContainerLow,
                    focusedContainerColor = c.surfaceContainerLow,
                    unfocusedBorderColor = c.outlineVariant.copy(alpha = 0.50f),
                    focusedBorderColor = c.primary.copy(alpha = 0.70f)
                )
            )
            state.linksError?.let { err ->
                Spacer(Modifier.height(HermesSpacing.sm))
                Text(err, style = MaterialTheme.typography.bodySmall, color = c.error)
            }
        }
        if (all.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                ) {
                    HermesIcon(
                        HermesIcons.Search, null, Modifier.size(28.dp),
                        tint = c.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Text("لا توجد خدمة مطابقة", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "جرّب اسماً آخر أو امسح البحث.",
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant
                    )
                    TextButton(onClick = { query = "" }) { Text("مسح البحث") }
                }
            }
        }
        listOf(
            "مربوط" to connected,
            "متاحة للربط" to available,
            "غير متاحة حالياً" to unavailable
        ).forEach { (title, specs) ->
            if (specs.isEmpty()) return@forEach
            item(key = "h-$title") {
                Row(
                    Modifier.fillMaxWidth().padding(top = HermesSpacing.md, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = c.onSurfaceVariant
                    )
                    Text(
                        "${specs.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }
            item(key = "g-$title") {
                Surface(
                    shape = RoundedCornerShape(HermesRadius.lg),
                    color = c.surfaceContainerLow,
                    border = BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        specs.forEachIndexed { index, spec ->
                            if (index > 0) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 64.dp),
                                    thickness = 0.5.dp,
                                    color = c.outlineVariant.copy(alpha = 0.30f)
                                )
                            }
                            LinkRow(
                                spec = spec,
                                link = linkStateOf(state, spec),
                                busy = state.linksBusyId == spec.id,
                                onView = { onView(spec) },
                                onConnect = { onConnect(spec) }
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(HermesSpacing.lg)) }
    }
}

@Composable
private fun LinkRow(
    spec: LinkServiceSpec,
    link: LinkConnectionState,
    busy: Boolean,
    onView: () -> Unit,
    onConnect: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    val connected = link.status == LinkStatus.CONNECTED
    val isError = link.status == LinkStatus.ERROR && spec.available
    val checking = busy || link.status == LinkStatus.CHECKING
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable { onView() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { contentDescription = spec.displayName },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
    ) {
        if (hasServiceIcon(spec.id)) {
            ServiceIcon(spec.id, spec.displayName, size = 36.dp)
        } else {
            RowIconBox(HermesIcons.Links, spec.displayName)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                spec.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (spec.available || connected) c.onSurface else c.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            when {
                checking -> Text(
                    "جارٍ التحقق…", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.semanticColors.warning, maxLines = 1
                )
                isError -> Text(
                    "يحتاج إعادة ربط", style = MaterialTheme.typography.bodySmall,
                    color = c.error, maxLines = 1
                )
                connected && link.account.isNotBlank() -> Text(
                    "⁦${link.account}⁩", style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                else -> Text(
                    spec.descriptionAr, style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        when {
            !spec.available && !connected -> Text(
                "قريباً",
                style = MaterialTheme.typography.labelMedium,
                color = c.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            checking -> Box(
                Modifier.size(width = 72.dp, height = 32.dp),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) }
            connected -> PillAction("عرض", c.surfaceContainerHigh, c.onSurface,
                BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.55f)), onView)
            isError -> PillAction("إعادة", c.error.copy(alpha = 0.14f), c.error,
                BorderStroke(1.dp, c.error.copy(alpha = 0.35f)), onConnect)
            else -> PillAction("ربط", c.primary, c.onPrimary, null, onConnect)
        }
    }
}

@Composable
private fun PillAction(
    label: String, bg: Color, fg: Color, border: BorderStroke?, onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = border,
        modifier = Modifier.height(32.dp).widthIn(min = 72.dp)
    ) {
        Box(
            Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label, style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1
            )
        }
    }
}

@Composable
private fun LinkDetailScreen(
    state: HermesUiState,
    spec: LinkServiceSpec,
    onBack: () -> Unit,
    onConnect: () -> Unit,
    onStepUp: () -> Unit = {},
    onDisconnect: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    val link = linkStateOf(state, spec)
    val connected = link.status == LinkStatus.CONNECTED
    val busy = state.linksBusyId == spec.id || link.status == LinkStatus.CHECKING ||
        link.mcpInstallStatus == McpInstallStatus.INSTALLING ||
        link.mcpInstallStatus == McpInstallStatus.CHECKING
    val vaultAccounts = state.vaultAccounts(spec)
    val activeAccount = state.activeVaultAccount(spec)
    val accounts = vaultAccounts.map { it.label }
        .ifEmpty { state.linkAccounts[spec.id].orEmpty() }
        .ifEmpty { listOfNotNull(link.account?.takeIf { it.isNotBlank() }) }
    val perms = state.linkPermissions[spec.id] ?: LinkPermissions()

    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(
                start = HermesSpacing.screen, end = HermesSpacing.screen,
                top = HermesSpacing.screen, bottom = 40.dp
            ),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).clickable { onBack() }
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            HermesIcon(
                if (androidx.compose.ui.platform.LocalLayoutDirection.current ==
                    androidx.compose.ui.unit.LayoutDirection.Rtl
                ) HermesIcons.ChevronRight else HermesIcons.ChevronLeft,
                "رجوع إلى الروابط", Modifier.size(22.dp)
            )
            Text("الروابط", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }

        // هوية الخدمة
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
        ) {
            if (hasServiceIcon(spec.id)) {
                ServiceIcon(spec.id, spec.displayName, size = 52.dp)
            } else {
                RowIconBox(HermesIcons.Links, spec.displayName)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    spec.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, maxLines = 1
                )
                Text(
                    spec.descriptionAr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurfaceVariant, maxLines = 2
                )
            }
            StatusDot(link.status, spec.available)
        }
        if (spec.noteAr.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(HermesRadius.md),
                color = c.surfaceContainerHigh,
                border = BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    spec.noteAr,
                    Modifier.padding(HermesSpacing.md),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant
                )
            }
        }
        if (link.status == LinkStatus.ERROR && link.detail.isNotBlank()) {
            Text(link.detail, style = MaterialTheme.typography.bodySmall, color = c.error)
        }

        // الحسابات
        SectionTitle("الحسابات")
        GroupCard {
            if (accounts.isEmpty()) {
                Text(
                    if (connected) "حساب مرتبط" else "لا حساب مرتبط بعد",
                    Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant
                )
            } else {
                val displayAccounts = if (vaultAccounts.isNotEmpty()) vaultAccounts
                    else accounts.map {
                        com.hermes.android.oauth.VaultAccount(id = it, label = it, accessToken = "")
                    }
                displayAccounts.forEachIndexed { index, vaultAccount ->
                    val account = vaultAccount.label
                    if (index > 0) Hairline()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
                    ) {
                        Box(
                            Modifier.size(32.dp).clip(CircleShape)
                                .background(c.primary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                account.take(1).uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold, color = c.primary
                            )
                        }
                        Text(
                            "⁦$account⁩",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        if (vaultAccount.id == activeAccount?.id) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    Modifier.size(7.dp).clip(CircleShape)
                                        .background(MaterialTheme.semanticColors.success)
                                )
                                Text(
                                    "نشط", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.semanticColors.success
                                )
                            }
                        } else {
                            TextButton(onClick = {
                                state.selectLinkAccount(spec, vaultAccount.id)
                            }) { Text("تفعيل") }
                        }
                        TextButton(onClick = {
                            state.disconnectLink(spec, vaultAccount.id)
                        }) { Text("فصل", color = c.error) }
                    }
                }
            }
            if (spec.available) {
                Hairline()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(enabled = !busy) { onConnect() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                ) {
                    HermesIcon(HermesIcons.Add, null, Modifier.size(18.dp), tint = c.primary)
                    Text(
                        if (connected) "إضافة حساب جديد" else "ربط عبر المتصفح",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold, color = c.primary
                    )
                }
            }
        }

        // الأذونات
        SectionTitle("الأذونات")
        GroupCard {
            PermissionRow(
                "القراءة", "قراءة بيانات ${spec.displayName} والبحث فيها",
                perms.read
            ) { state.setLinkPermission(spec, "read", it) }
            Hairline()
            PermissionRow(
                "الكتابة", "إنشاء أو تعديل أو إرسال باسمك",
                perms.write
            ) { state.setLinkPermission(spec, "write", it) }
            Hairline()
            PermissionRow(
                "إجراءات الخلفية", "العمل تلقائياً في المهام المجدولة دون حضورك",
                perms.background
            ) { state.setLinkPermission(spec, "background", it) }
        }
        Surface(
            shape = RoundedCornerShape(HermesRadius.md),
            color = c.surfaceContainerHigh,
            border = BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "رموز الوصول في خزنة الجهاز، وكل طلب يمر بوسيط الأذونات. الربط قراءة فقط؛ الكتابة بموافقة إضافية.",
                Modifier.padding(HermesSpacing.md),
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant
            )
        }

        if (connected && activeAccount?.writeGranted != true) {
            OutlinedButton(
                onClick = onStepUp, enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(HermesRadius.md)
            ) { Text("موافقة إضافية: منح نطاق الكتابة", fontWeight = FontWeight.SemiBold) }
        }

        // إعدادات بحسب موضوع الخدمة + النطاقات + حالة الأداة
        if (spec.settingsAr.isNotEmpty() || spec.scopes.isNotEmpty() || spec.mcp != null) {
            SectionTitle("إعدادات ${spec.displayName}")
            GroupCard {
                spec.settingsAr.forEachIndexed { index, item ->
                    if (index > 0) Hairline()
                    val value = state.linkSettings[spec.id]?.get(item) ?: ""
                    OutlinedTextField(
                        value = value,
                        onValueChange = { state.setLinkSetting(spec, item, it) },
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        singleLine = true,
                        label = { Text(item) },
                        placeholder = { Text("اختياري") },
                        shape = RoundedCornerShape(HermesRadius.md),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = c.surfaceContainerLow,
                            focusedContainerColor = c.surfaceContainerLow,
                            unfocusedBorderColor = c.outlineVariant.copy(alpha = 0.50f),
                            focusedBorderColor = c.primary.copy(alpha = 0.70f)
                        )
                    )
                }
                if (spec.scopes.isNotEmpty()) {
                    if (spec.settingsAr.isNotEmpty()) Hairline()
                    Column(
                        Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "نطاقات التفويض", style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            spec.scopes.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.onSurfaceVariant
                        )
                    }
                }
                if (spec.mcp != null) {
                    if (spec.settingsAr.isNotEmpty() || spec.scopes.isNotEmpty()) Hairline()
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("أداة الوكيل", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                mcpStatusText(link),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant, maxLines = 1
                            )
                        }
                        if (connected && !busy &&
                            (!link.mcpEnabled || link.mcpInstallStatus != McpInstallStatus.READY)
                        ) {
                            TextButton(onClick = { state.installLinkMcp(spec) }) {
                                Text("تجهيز وتفعيل")
                            }
                        }
                    }
                }
            }
        }

        if (connected || link.status == LinkStatus.ERROR) {
            Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                OutlinedButton(
                    onClick = { state.verifyLink(spec) },
                    enabled = !busy,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(HermesRadius.md)
                ) {
                    HermesIcon(HermesIcons.Refresh, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إعادة التحقق")
                }
            }
            OutlinedButton(
                onClick = onDisconnect,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(HermesRadius.md),
                border = BorderStroke(1.dp, c.error.copy(alpha = 0.35f))
            ) {
                Text("فصل", color = c.error, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(HermesSpacing.lg))
    }
}

private fun permissionSummary(p: LinkPermissions): String {
    fun ar(v: LinkPermission) = when (v) {
        LinkPermission.ALLOW -> "سماح"
        LinkPermission.ASK -> "اسأل"
        LinkPermission.DENY -> "رفض"
    }
    return "قراءة ${ar(p.read)} · كتابة ${ar(p.write)}"
}

private fun mcpStatusText(link: LinkConnectionState): String = when {
    link.mcpInstallStatus == McpInstallStatus.INSTALLING -> "جارٍ تثبيت الأداة…"
    link.mcpInstallStatus == McpInstallStatus.CHECKING -> "جارٍ فحص الأداة…"
    link.mcpInstallStatus == McpInstallStatus.FAILED -> "تعذّر تجهيز الأداة"
    link.status == LinkStatus.CONNECTED && link.mcpEnabled &&
        link.mcpInstallStatus == McpInstallStatus.READY -> "الأدوات مفعّلة"
    link.status == LinkStatus.CONNECTED && link.mcpEnabled -> "بانتظار فحص الأداة"
    link.status == LinkStatus.CONNECTED -> "الأدوات غير مفعّلة"
    else -> "تُجهَّز عند الربط"
}

@Composable
private fun StatusDot(status: LinkStatus, available: Boolean) {
    val c = MaterialTheme.colorScheme
    val (label, color) = when {
        status == LinkStatus.CONNECTED -> "مربوط" to MaterialTheme.semanticColors.success
        status == LinkStatus.CHECKING -> "جارٍ التحقق" to MaterialTheme.semanticColors.warning
        status == LinkStatus.ERROR && available -> "خطأ في الربط" to c.error
        !available -> "غير متاح بعد" to c.onSurfaceVariant
        else -> "غير مربوط" to c.onSurfaceVariant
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
                label, style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold, color = color, maxLines = 1
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        Modifier.padding(top = HermesSpacing.sm, start = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun GroupCard(content: @Composable () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(HermesRadius.lg),
        color = c.surfaceContainerLow,
        border = BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) { Column { content() } }
}

@Composable
private fun Hairline() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 14.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
    )
}

@Composable
private fun PermissionRow(
    title: String, hint: String, selected: LinkPermission,
    onSelect: (LinkPermission) -> Unit
) {
    Column(
        Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                hint, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        PermissionSegmented(selected, onSelect)
    }
}

@Composable
private fun PermissionSegmented(
    selected: LinkPermission, onSelect: (LinkPermission) -> Unit
) {
    val c = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(HermesRadius.md),
        color = c.surfaceContainerHigh,
        border = BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.45f))
    ) {
        Row(
            Modifier.fillMaxSize().padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf(
                LinkPermission.ALLOW to "سماح",
                LinkPermission.ASK to "اسأل",
                LinkPermission.DENY to "رفض"
            ).forEach { (mode, label) ->
                val isSelected = mode == selected
                val active = when (mode) {
                    LinkPermission.ALLOW -> MaterialTheme.semanticColors.success
                    LinkPermission.ASK -> c.primary
                    LinkPermission.DENY -> c.error
                }
                val bg by animateColorAsState(
                    if (isSelected) active.copy(alpha = 0.18f) else Color.Transparent,
                    label = "permBg"
                )
                val fg by animateColorAsState(
                    if (isSelected) active else c.onSurface.copy(alpha = 0.78f),
                    label = "permFg"
                )
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .clip(RoundedCornerShape(HermesRadius.sm))
                        .background(bg)
                        .clickable { onSelect(mode) }
                        .semantics { this.selected = isSelected },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label, style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = fg, maxLines = 1
                    )
                }
            }
        }
    }
}

private val GOOGLE_LINK_IDS =
    setOf("gmail", "calendar", "drive", "docs", "sheets", "contacts", "tasks")

@Composable
private fun OAuthDialog(spec: LinkServiceSpec, uiState: OAuthUiState, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(HermesRadius.xl),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                if (spec.id in GOOGLE_LINK_IDS) "ربط ${spec.displayName} بحساب Google"
                else "ربط ${spec.displayName} عبر المتصفح"
            )
        },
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
                                Text(
                                    uiState.userCode,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(onClick = {
                                    clipboard.setText(AnnotatedString(uiState.userCode))
                                }) { Text("نسخ") }
                            }
                        }
                        Text(
                            "الرمز صالح لمدة ${uiState.expiresInSec / 60} دقيقة تقريباً.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        PrimaryAction("فتح المتصفح", Modifier.fillMaxWidth().height(40.dp)) {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(uiState.verificationUri))
                                )
                            }
                        }
                    }
                    is OAuthUiState.OpenBrowser -> Text(
                        "فُتح المتصفح. أكمل التفويض ثم ارجع إلى التطبيق.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OAuthUiState.Waiting -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                    ) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("جارٍ التحقق من التفويض…", style = MaterialTheme.typography.bodySmall)
                    }
                    is OAuthUiState.Error -> Text(
                        uiState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                    is OAuthUiState.Success -> Text(
                        "رُبط الحساب", style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            if (uiState is OAuthUiState.Error || uiState is OAuthUiState.Success) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text("إغلاق")
                }
            }
        },
        dismissButton = {
            if (uiState !is OAuthUiState.Success) {
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text("إلغاء")
                }
            }
        }
    )
}
