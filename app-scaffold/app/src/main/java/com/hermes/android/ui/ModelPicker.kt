package com.hermes.android.ui

import androidx.annotation.DrawableRes
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hermes.android.data.HermesProvider
import com.hermes.android.data.HermesProviders
import com.hermes.android.data.ModelDiscovery
import com.hermes.android.data.ProviderAuth
import com.hermes.android.data.ProviderConfigStore

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ModelPickerSheet(state: HermesUiState, onDismiss: () -> Unit, onOpenProviders: () -> Unit) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val all = HermesProviders.all
    fun resolve(): HermesProvider =
        all.firstOrNull { it.displayName == state.provider || it.id == state.provider } ?: all.first()
    var provider by remember { mutableStateOf(resolve()) }
    var providerMode by remember { mutableStateOf(state.provider.isBlank()) }
    var query by remember { mutableStateOf("") }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var fetching by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var hasKey by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val store = remember { ProviderConfigStore(context) }
    LaunchedEffect(provider.id, refreshTick, state.debugModelsSeeded, state.debugModelsProviderId) {
        hasKey = store.hasSavedKey(provider.envKey)
        models = UiPrefs.discovered(context, provider.id)
        fetchError = null
        if (state.debugModelsSeeded && state.debugModelsProviderId == provider.id) {
            models = state.debugModels
            fetching = false
            return@LaunchedEffect
        }
        val base = provider.defaultBaseUrl
        val needsKey = provider.keyRequired && provider.auth != ProviderAuth.LOCAL
        if (base != null && (!needsKey || hasKey)) {
            fetching = true
            val key = store.readKey(provider.envKey)
            ModelDiscovery.fetchModels(base, key, provider.headerStyle)
                .onSuccess {
                    val merged = (it + models).distinct()
                    models = merged
                    UiPrefs.putDiscovered(context, provider.id, merged)
                }
                .onFailure { e -> if (models.isEmpty()) fetchError = e.message }
            fetching = false
        }
    }
    val filteredModels = remember(models, query) {
        models.filter { query.isBlank() || it.contains(query, true) }
    }
    val shownProviders = remember(query, providerMode) {
        if (!providerMode) emptyList()
        else all.filter { query.isBlank() || it.displayName.contains(query, true) || it.id.contains(query, true) }
    }
    val trimmedQuery = query.trim()
    val offerManual = !providerMode && trimmedQuery.isNotEmpty() &&
        models.none { it.equals(trimmedQuery, true) }
    val mismatch = state.modelName.isNotBlank() && provider.id != state.providerId() && !providerMode
    val needsKey = provider.keyRequired && !hasKey
    val maxSheetHeight = LocalConfiguration.current.screenHeightDp.dp * 0.88f
    val emptyMessage = when {
        provider.keyRequired && !hasKey -> "أضف مفتاح API لهذا المزوّد لتُجلب نماذجه تلقائياً."
        fetchError != null -> fetchError ?: ""
        provider.defaultBaseUrl == null -> "اكتب اسم النموذج في البحث بالأعلى ثم اضغط «استخدام»."
        else -> "لا نماذج محفوظة بعد — اكتب اسم النموذج بالأعلى أو حدّث القائمة."
    }
    ModalBottomSheet(
        onDismissRequest = {
            // رجوع النظام من صفحة التفكير يعود للخيارات لا يغلق الورقة.
            if (page == ChatOptionsPage.THINKING) page = ChatOptionsPage.MAIN
            else onDismiss()
        }, sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(top = HermesSpacing.sm), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 36.dp, height = 4.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
            }
        }
    ) {
        Column(
            Modifier.fillMaxWidth()
                .heightIn(max = maxSheetHeight)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = HermesSpacing.lg)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = HermesSpacing.xs, bottom = HermesSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { providerMode = !providerMode; query = "" },
                    shape = RoundedCornerShape(HermesRadius.md),
                    color = Color.Transparent,
                    modifier = Modifier.weight(1f).semantics {
                        contentDescription = if (providerMode)
                            "وضع اختيار المزوّد — اضغط للعودة إلى النماذج"
                        else "المزوّد ${provider.displayName} — اضغط لتغيير المزوّد"
                        role = Role.Button
                    }
                ) {
                    Row(
                        Modifier.padding(vertical = HermesSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProviderLogo(provider.id, provider.displayName, size = 34.dp)
                        Spacer(Modifier.width(HermesSpacing.md))
                        Column(Modifier.weight(1f, fill = false)) {
                            Text(
                                if (providerMode) "اختر مزوّداً" else provider.displayName,
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                when {
                                    providerMode -> "${all.size - 1} مزوّداً + Custom"
                                    hasKey -> "مفتاح API محفوظ"
                                    provider.auth == ProviderAuth.LOCAL -> "مزوّد محلي"
                                    else -> provider.auth.labelAr
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(HermesSpacing.sm))
                        HermesForwardChevron()
                    }
                }
                if (!providerMode && provider.defaultBaseUrl != null) {
                    HermesIconButton(
                        HermesIcons.Refresh, "تحديث قائمة النماذج",
                        onClick = { refreshTick++ },
                        modifier = Modifier.size(40.dp),
                        containerColor = Color.Transparent
                    )
                }
                HermesIconButton(
                    HermesIcons.Close, "إغلاق", onDismiss,
                    modifier = Modifier.size(40.dp),
                    containerColor = Color.Transparent
                )
            }
            Surface(
                shape = RoundedCornerShape(HermesRadius.md), color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    HermesIcon(HermesIcons.Search, null, modifier = Modifier.size(HermesIconSize.compact), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text(
                            if (providerMode) "ابحث عن مزوّد…" else "ابحث أو اكتب اسم نموذج…",
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        BasicTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "بحث في النماذج أو إدخال اسم نموذج" }
                        )
                    }
                    if (query.isNotEmpty()) HermesIconButton(HermesIcons.Close, "مسح البحث", onClick = { query = "" }, containerColor = Color.Transparent)
                }
            }
            Spacer(Modifier.height(HermesSpacing.sm))
            if (mismatch) {
                Surface(
                    shape = RoundedCornerShape(HermesRadius.md),
                    color = MaterialTheme.semanticColors.warning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MaterialTheme.semanticColors.warning.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth().padding(bottom = HermesSpacing.sm)
                ) {
                    Row(Modifier.padding(HermesSpacing.md), verticalAlignment = Alignment.CenterVertically) {
                        HermesIcon(HermesIcons.Warning, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.semanticColors.warning)
                        Spacer(Modifier.width(HermesSpacing.sm))
                        Text(
                            "النموذج الحالي «${state.modelName}» من مزوّد آخر.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            LazyColumn(
                Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                if (providerMode) {
                    if (shownProviders.isEmpty()) {
                        item {
                            Text(
                                "لا مزوّداً يطابق «$query»",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = HermesSpacing.md)
                            )
                        }
                    }
                    items(shownProviders, key = { it.id }) { p ->
                        val selected = p.id == provider.id
                        Surface(
                            onClick = {
                                provider = p
                                models = UiPrefs.discovered(context, p.id)
                                fetchError = null
                                state.updateProvider(p.displayName)
                                providerMode = false
                                query = ""
                            },
                            shape = RoundedCornerShape(HermesRadius.md),
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = p.displayName; role = Role.Button }
                        ) {
                            Row(Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                ProviderLogo(p.id, p.displayName, size = 28.dp)
                                Spacer(Modifier.width(HermesSpacing.md))
                                Text(
                                    p.displayName, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Text(p.auth.labelAr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                if (selected) {
                                    Spacer(Modifier.width(HermesSpacing.sm))
                                    HermesIcon(HermesIcons.Check, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                } else {
                    if (offerManual) {
                        item(key = "manual-entry") {
                            Surface(
                                onClick = { state.updateModel(trimmedQuery); onDismiss() },
                                shape = RoundedCornerShape(HermesRadius.md),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics {
                                    contentDescription = "استخدام $trimmedQuery كنموذج"; role = Role.Button
                                }
                            ) {
                                Row(Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                    HermesIcon(HermesIcons.Add, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(HermesSpacing.md))
                                    Text(
                                        "استخدام «$trimmedQuery» كنموذج",
                                        style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    if (fetching) {
                        item(key = "loading") { LoadingRow("جلب نماذج ${provider.displayName}…") }
                    }
                    items(filteredModels, key = { it }) { name ->
                        val selected = name == state.modelName
                        val s = if (selected) state.reasoningSpec() else ReasoningCatalog.specFor(name)
                        Surface(
                            onClick = { state.updateModel(name); onDismiss() },
                            shape = RoundedCornerShape(HermesRadius.md),
                            color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)) else null,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = "نموذج $name"; role = Role.Button }
                        ) {
                            Row(Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        name, style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        when (s) {
                                            ReasoningSpec.None -> if (selected) "لا مستويات تفكير معلنة بعد" else "مستويات التفكير تُجلب عند الاختيار"
                                            ReasoningSpec.Toggle -> "تفكير: تشغيل/إيقاف"
                                            is ReasoningSpec.Levels -> "تفكير: " + s.values.joinToString(" / ") { ReasoningCatalog.labelOf(it) }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (selected) HermesIcon(HermesIcons.Selected, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (!fetching && filteredModels.isEmpty() && !offerManual) {
                        item(key = "empty") {
                            Surface(
                                shape = RoundedCornerShape(HermesRadius.md),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HermesIcon(HermesIcons.Info, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(HermesSpacing.sm))
                                    Text(
                                        emptyMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2, overflow = TextOverflow.Ellipsis
                                    )
                                    if (needsKey) {
                                        TextButton(
                                            onClick = { onOpenProviders() },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.heightIn(min = 36.dp)
                                        ) { Text("إضافة مفتاح API", style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                                    } else if (provider.defaultBaseUrl != null) {
                                        TextButton(
                                            onClick = { refreshTick++ },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.heightIn(min = 36.dp)
                                        ) { Text("إعادة المحاولة", style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(HermesSpacing.lg))
        }
    }
}

private enum class ChatOptionsPage { MAIN, THINKING }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatOptionsSheet(
    state: HermesUiState,
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onPickFile: () -> Unit,
    onPickImage: () -> Unit,
    onPreview: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var page by remember { mutableStateOf(ChatOptionsPage.MAIN) }
    // زر رجوع النظام: من صفحة التفكير إلى الخيارات، لا إغلاق الورقة ثم الخروج من التطبيق.
    BackHandler {
        if (page == ChatOptionsPage.THINKING) page = ChatOptionsPage.MAIN
        else onDismiss()
    }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val spec = state.activeReasoningSpec
    val rawLevel = state.reasoningLevel.ifBlank { spec.default }
    val thinkingOn = state.thinkingEnabledOverride
        ?: (rawLevel.isNotBlank() && rawLevel != "off" && rawLevel != "none")
    val thinkingStatus = when {
        !thinkingOn -> "متوقف"
        spec is ReasoningSpec.Levels && rawLevel in spec.values -> ReasoningCatalog.labelOf(rawLevel)
        else -> "مفعّل"
    }

    ModalBottomSheet(
        onDismissRequest = {
            // رجوع النظام من صفحة التفكير يعود للخيارات لا يغلق الورقة.
            if (page == ChatOptionsPage.THINKING) page = ChatOptionsPage.MAIN
            else onDismiss()
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(top = HermesSpacing.sm), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = 36.dp, height = 4.dp).background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
            }
        }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = HermesSpacing.lg)
                .height(337.dp)
        ) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val forward = targetState == ChatOptionsPage.THINKING
                    val dir = (if (forward) 1 else -1) * (if (isRtl) -1 else 1)
                    (fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { dir * it / 4 })
                        .togetherWith(
                            fadeOut(tween(140)) +
                                slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { -dir * it / 5 }
                        )
                },
                label = "chatOptionsPage"
            ) { current ->
                when (current) {
                    ChatOptionsPage.MAIN -> Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().height(48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "خيارات المحادثة",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            HermesIconButton(
                                HermesIcons.Close,
                                "إغلاق",
                                onDismiss,
                                modifier = Modifier.size(40.dp),
                                containerColor = Color.Transparent
                            )
                        }
                        Spacer(Modifier.height(HermesSpacing.xs))
                        OptionAction(
                            icon = HermesIcons.Camera,
                            label = "كاميرا",
                            onClick = { onDismiss(); onCamera() }
                        )
                        OptionAction(
                            icon = HermesIcons.Upload,
                            label = "رفع ملف",
                            onClick = { onDismiss(); onPickFile() }
                        )
                        OptionAction(
                            icon = HermesIcons.Image,
                            label = "رفع صورة",
                            onClick = { onDismiss(); onPickImage() }
                        )
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OptionAction(
                            icon = HermesIcons.PreviewWindow,
                            label = "معاينة",
                            accent = true,
                            onClick = { onDismiss(); onPreview() }
                        )
                        OptionAction(
                            icon = HermesIcons.Thinking,
                            label = "التفكير",
                            accent = true,
                            trailingText = thinkingStatus,
                            onClick = { page = ChatOptionsPage.THINKING }
                        )
                    }

                    ChatOptionsPage.THINKING -> Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().height(48.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BackIconButton(onClick = { page = ChatOptionsPage.MAIN })
                            Spacer(Modifier.width(HermesSpacing.xs))
                            Text(
                                "التفكير",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            HermesIconButton(
                                HermesIcons.Close,
                                "إغلاق",
                                onDismiss,
                                modifier = Modifier.size(40.dp),
                                containerColor = Color.Transparent
                            )
                        }
                        Spacer(Modifier.height(HermesSpacing.sm))
                        Column(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = HermesSpacing.md)
                        ) {
                            ReasoningOptionsSection(
                                state = state,
                                showContainer = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionAction(
    @DrawableRes icon: Int,
    label: String,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(HermesRadius.md),
        color = Color.Transparent,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .pressScale(interaction)
            .semantics {
                contentDescription = label
                role = Role.Button
            }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HermesIcon(
                icon,
                null,
                modifier = Modifier.size(24.dp),
                tint = if (accent) c.primary else c.onSurfaceVariant
            )
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = c.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (trailingText != null) {
                Text(
                    trailingText,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.onSurfaceVariant,
                    maxLines = 1
                )
            }
            if (accent) HermesForwardChevron(tint = c.onSurfaceVariant)
        }
    }
}
