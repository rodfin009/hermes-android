package com.hermes.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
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

/**
 * ورقة النموذج: اكتشاف تلقائي فعلي لنماذج المزوّد المحدد بالمفتاح المحفوظ،
 * بحث واحد بالأعلى يعمل أيضاً كإدخال يدوي («استخدام …»).
 * الترويسة مبسّطة (عيب الجولة 7/3): صف هوية واحد قابل للنقر (شعار + اسم + حالة
 * المفتاح + سهم) يبدّل وضع المزوّدين، ثم إجراء تحديث صغير، ثم إغلاق — فقط.
 * لا حبوب تفكير هنا إطلاقاً: مكانها ورقة خيارات «+» (إلزامي).
 */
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
    LaunchedEffect(provider.id, refreshTick) {
        hasKey = store.hasSavedKey(provider.envKey)
        models = UiPrefs.discovered(context, provider.id)
        fetchError = null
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
    val fullHeight = providerMode || offerManual || fetching || filteredModels.isNotEmpty()
    val emptyMessage = when {
        provider.keyRequired && !hasKey -> "أضف مفتاح API لهذا المزوّد لتُجلب نماذجه تلقائياً."
        fetchError != null -> fetchError ?: ""
        provider.defaultBaseUrl == null -> "اكتب اسم النموذج في البحث بالأعلى ثم اضغط «استخدام»."
        else -> "لا نماذج محفوظة بعد — اكتب اسم النموذج بالأعلى أو حدّث القائمة."
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState,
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
                .then(if (fullHeight) Modifier.fillMaxHeight(0.88f) else Modifier)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = HermesSpacing.lg)
        ) {
            // ترويسة مبسّطة: هوية قابلة للنقر (تبدّل وضع المزوّدين) + تحديث + إغلاق.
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
            // بحث واحد عصري بالأعلى — وفي وضع النماذج يعمل كإدخال يدوي أيضاً.
            Surface(
                shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant,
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
                Modifier.then(if (fullHeight) Modifier.weight(1f) else Modifier.heightIn(max = 220.dp)),
                verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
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
                                state.updateProvider(p.displayName)
                                providerMode = false
                                query = ""
                            },
                            shape = RoundedCornerShape(HermesRadius.md),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics { contentDescription = p.displayName; role = Role.Button }
                        ) {
                            Row(Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                ProviderLogo(p.id, p.displayName, size = 28.dp)
                                Spacer(Modifier.width(HermesSpacing.md))
                                Text(
                                    p.displayName, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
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
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics {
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
                        val s = ReasoningCatalog.specFor(name)
                        Surface(
                            onClick = { state.updateModel(name); onDismiss() },
                            shape = RoundedCornerShape(HermesRadius.md),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics { contentDescription = "نموذج $name"; role = Role.Button }
                        ) {
                            Row(Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        name, style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        when (s) {
                                            ReasoningSpec.None -> "بدون مستويات تفكير"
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
                        // حالة فراغ مدمجة: سطر واحد أنيق — أيقونة + رسالة + إجراء.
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

/**
 * خيارات المحادثة: النموذج، ثم التحكم الكامل بالتفكير (إلزامي):
 * مفتاح تشغيل/إيقاف واحد واضح + حبوب مستويات صغيرة (32dp) تظهر عند التشغيل.
 * لا تفكير في المؤلِّف ولا في ورقة النموذج بعد الآن.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatOptionsSheet(
    state: HermesUiState,
    onDismiss: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onNewChat: () -> Unit,
    onOpenPreview: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenSystem: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val spec = state.reasoningSpec()
    val offValue = "off"
    val currentLevel = state.reasoningLevel.ifBlank { spec.default }
    val thinkingOn = spec != ReasoningSpec.None && currentLevel != offValue
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState,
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
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = HermesSpacing.lg)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = HermesSpacing.md, bottom = HermesSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("خيارات المحادثة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                HermesIconButton(HermesIcons.Close, "إغلاق", onDismiss, containerColor = Color.Transparent)
            }
            Surface(
                onClick = onOpenModelPicker,
                shape = RoundedCornerShape(HermesRadius.xl),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().semantics {
                    contentDescription = "النموذج الحالي ${state.modelName.ifBlank { "غير محدد" }} — اضغط للتبديل"; role = Role.Button
                }
            ) {
                Row(Modifier.padding(HermesSpacing.md), verticalAlignment = Alignment.CenterVertically) {
                    ProviderLogo(state.providerId(), state.provider, size = 44.dp)
                    Spacer(Modifier.width(HermesSpacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.modelName.ifBlank { "اختر نموذجاً" },
                            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            state.provider.ifBlank { "بلا مزوّد بعد" },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                    HermesForwardChevron()
                }
            }
            Spacer(Modifier.height(HermesSpacing.xs))
            ToggleRow(
                title = "التفكير",
                subtitle = if (spec == ReasoningSpec.None) "هذا النموذج لا يعلن وضع تفكير." else "تفعيل الاستنتاج الموسّع للرد",
                checked = thinkingOn,
                enabled = spec != ReasoningSpec.None,
                onCheckedChange = { on ->
                    state.setReasoning(if (on) spec.options.first { it != offValue } else offValue)
                }
            )
            if (spec is ReasoningSpec.Levels) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
                ) {
                    spec.options.filter { it != offValue }.forEach { level ->
                        val selected = thinkingOn && level == state.reasoningLevel
                        FilterChip(
                            selected = selected,
                            enabled = thinkingOn,
                            onClick = { state.setReasoning(level) },
                            label = {
                                Text(ReasoningCatalog.labelOf(level), style = MaterialTheme.typography.labelMedium)
                            },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = thinkingOn, selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant, selectedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.heightIn(min = 32.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(HermesSpacing.md))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(HermesSpacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                OptionAction(HermesIcons.NewChat, "محادثة جديدة", Modifier.weight(1f), onNewChat)
                OptionAction(
                    HermesIcons.Preview,
                    if (state.previewOpen) "المعاينة :${state.previewPort}" else "المعاينة",
                    Modifier.weight(1f), onOpenPreview
                )
            }
            Spacer(Modifier.height(HermesSpacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                OptionAction(HermesIcons.Skills, "المهارات والذاكرة", Modifier.weight(1f), onOpenSkills)
                OptionAction(HermesIcons.System, "حالة النظام", Modifier.weight(1f), onOpenSystem)
            }
            Spacer(Modifier.height(HermesSpacing.md))
            // سطر Gateway المدمج: نقطة + تسمية + إجراء، بلا تكرار في الدرج.
            Surface(
                shape = RoundedCornerShape(HermesRadius.md),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.xs)
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusDot(state.gatewayState)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Text(
                        "Gateway · ${state.gatewayState.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    val running = state.gatewayState == RunState.RUNNING || state.gatewayState == RunState.STARTING
                    TextButton(
                        onClick = { state.toggleGateway() },
                        modifier = Modifier.heightIn(min = 36.dp).semantics {
                            contentDescription = if (running) "إيقاف Gateway" else "تشغيل Gateway"
                        }
                    ) {
                        Text(
                            if (running) "إيقاف" else "تشغيل",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (running) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Spacer(Modifier.height(HermesSpacing.xxl))
        }
    }
}

/** بلاطة إجراء بظل ناعم يرتفع عند الضغط + نبضة مقياس — لا مربعات بدائية. */
@Composable
private fun OptionAction(icon: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick, shape = RoundedCornerShape(HermesRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        shadowElevation = rememberPressElevation(interaction, rest = 1.dp, pressed = 5.dp),
        interactionSource = interaction,
        modifier = modifier.heightIn(min = 72.dp).pressScale(interaction)
            .semantics { contentDescription = label; role = Role.Button }
    ) {
        Column(Modifier.padding(HermesSpacing.md), verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
            HermesIcon(icon, null, modifier = Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}