// ===== app/src/main/java/com/hermes/android/ui/ModelPicker.kt =====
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hermes.android.data.HermesProvider
import com.hermes.android.data.HermesProviders
import com.hermes.android.data.ModelDiscovery
import com.hermes.android.data.ProviderAuth
import com.hermes.android.data.ProviderConfigStore

/**
 * ورقة النموذج: قائمة نماذج المزوّد المحدد فقط، حالة تحميل صريحة أثناء الجلب،
 * حالة فارغة صادقة، تحذير عدم تطابق النموذج مع المزوّد، تحديث يدوي،
 * إدخال يدوي دائم، وقسم إعدادات المزوّد بالأسفل.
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
    var showProviders by remember { mutableStateOf(state.provider.isBlank()) }
    var query by remember { mutableStateOf("") }
    var customModel by remember { mutableStateOf("") }
    var discovered by remember { mutableStateOf<List<String>>(emptyList()) }
    var fetching by remember { mutableStateOf(false) }
    var fetchFailed by remember { mutableStateOf(false) }
    var hasKey by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    val store = remember { ProviderConfigStore(context) }
    val canAutoFetch = provider.defaultBaseUrl != null && (!provider.keyRequired || provider.auth == ProviderAuth.LOCAL)

    LaunchedEffect(provider.id, refreshTick) {
        hasKey = store.hasSavedKey(provider.envKey)
        discovered = UiPrefs.discovered(context, provider.id)
        fetchFailed = false
        val base = provider.defaultBaseUrl
        if (base != null && (!provider.keyRequired || provider.auth == ProviderAuth.LOCAL)) {
            fetching = true
            runCatching { ModelDiscovery.fetchModels(base, "", provider.headerStyle).getOrThrow() }
                .onSuccess {
                    val merged = (it + discovered).distinct()
                    discovered = merged
                    UiPrefs.putDiscovered(context, provider.id, merged)
                }
                .onFailure { fetchFailed = true }
            fetching = false
        }
    }
    val models = remember(discovered, query) {
        discovered.filter { query.isBlank() || it.contains(query, true) }
    }
    val shownProviders = remember(query, showProviders) {
        if (!showProviders) emptyList()
        else all.filter { query.isBlank() || it.displayName.contains(query, true) || it.id.contains(query, true) }
    }
    val spec = ReasoningCatalog.specFor(state.modelName)
    val mismatch = state.modelName.isNotBlank() && provider.id != state.providerId() && !showProviders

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
            Modifier.fillMaxWidth().fillMaxHeight(0.9f)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(horizontal = HermesSpacing.lg)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(top = HermesSpacing.md, bottom = HermesSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("اختيار النموذج", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                HermesIconButton(HermesIcons.Close, "إغلاق", onDismiss, containerColor = Color.Transparent)
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = HermesSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
            ) {
                ProviderLogo(provider.id, provider.displayName, size = 36.dp)
                Column(Modifier.weight(1f)) {
                    Text(provider.displayName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        when {
                            hasKey -> "مفتاح API محفوظ"
                            provider.auth == ProviderAuth.LOCAL -> "مزوّد محلي"
                            else -> provider.auth.labelAr
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (fetching) LoadingRow("جلب النماذج…")
                else if (canAutoFetch) HermesIconButton(
                    HermesIcons.Refresh, "تحديث قائمة النماذج",
                    onClick = { refreshTick++ }, containerColor = Color.Transparent
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    HermesIcon(HermesIcons.Search, null, modifier = Modifier.size(HermesIconSize.compact), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Box(Modifier.weight(1f)) {
                        if (query.isEmpty()) Text(
                            if (showProviders) "ابحث عن مزوّد…" else "ابحث في نماذج ${provider.displayName}…",
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        BasicTextField(
                            value = query, onValueChange = { query = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "بحث في الورقة" }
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
                            "النموذج الحالي «${state.modelName}» من مزوّد آخر — اختر نموذجاً من ${provider.displayName} أو أعد المزوّد السابق.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            if (showProviders) {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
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
                                showProviders = false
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
                }
            } else if (fetching && discovered.isEmpty()) {
                // حالة تحميل صريحة في المتن — لا منطقة فارغة صامتة.
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    ProviderLogo(provider.id, provider.displayName, size = 56.dp)
                    Spacer(Modifier.height(HermesSpacing.md))
                    LoadingRow("جلب نماذج ${provider.displayName}…")
                }
            } else if (!fetching && discovered.isEmpty()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = HermesSpacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    ProviderLogo(provider.id, provider.displayName, size = 56.dp)
                    Spacer(Modifier.height(HermesSpacing.md))
                    Text("لا نماذج محفوظة لـ${provider.displayName} بعد", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(HermesSpacing.xs))
                    Text(
                        when {
                            fetchFailed -> "تعذّر جلب النماذج من ${provider.defaultBaseUrl ?: "المزوّد"}. تحقق أن الخادم يعمل، أو اكتب اسم النموذج يدوياً بالأسفل."
                            provider.keyRequired && !hasKey -> "أدخل مفتاح API ثم اكتشف النماذج من إعدادات المزوّد، أو اكتب اسم النموذج يدوياً بالأسفل."
                            else -> "اكتشف النماذج من إعدادات المزوّد، أو اكتب اسم النموذج يدوياً بالأسفل."
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(HermesSpacing.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                        if (fetchFailed && canAutoFetch) SecondaryAction("إعادة المحاولة") { refreshTick++ }
                        SecondaryAction("إعدادات المزوّد") { onOpenProviders() }
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
                    items(models, key = { it }) { name ->
                        val selected = name == state.modelName
                        val s = ReasoningCatalog.specFor(name)
                        Surface(
                            onClick = { state.updateModel(name); onDismiss() },
                            shape = RoundedCornerShape(HermesRadius.md),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { contentDescription = "نموذج $name"; role = Role.Button }
                        ) {
                            Row(Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                                ProviderLogo(provider.id, provider.displayName, size = 32.dp)
                                Spacer(Modifier.width(HermesSpacing.md))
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
                                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (selected) HermesIcon(HermesIcons.Selected, null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    if (models.isEmpty() && !fetching) item {
                        Text(
                            "لا نتائج لـ«$query» — اكتب اسم النموذج يدوياً بالأسفل.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = HermesSpacing.md)
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(HermesRadius.md), color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.weight(1f)
                ) {
                    Box(Modifier.padding(horizontal = HermesSpacing.md, vertical = 14.dp)) {
                        if (customModel.isEmpty()) Text("اسم نموذج يدوي…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        BasicTextField(
                            value = customModel, onValueChange = { customModel = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "اسم نموذج مخصص" }
                        )
                    }
                }
                Spacer(Modifier.width(HermesSpacing.sm))
                SecondaryAction("استخدام", enabled = customModel.isNotBlank()) {
                    val m = customModel.trim()
                    if (m.isNotEmpty()) { state.updateModel(m); customModel = ""; onDismiss() }
                }
            }
            if (spec != ReasoningSpec.None && !showProviders) {
                Text("مستوى التفكير", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(HermesSpacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
                ) {
                    spec.options.forEach { level ->
                        val selected = level == state.reasoningLevel
                        FilterChip(
                            selected = selected, onClick = { state.setReasoning(level) },
                            label = { Text(ReasoningCatalog.labelOf(level)) }, shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true, selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant, selectedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.heightIn(min = HermesIconSize.touchTarget)
                        )
                    }
                }
                Spacer(Modifier.height(HermesSpacing.sm))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(vertical = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                ProviderLogo(provider.id, provider.displayName, size = 28.dp)
                Spacer(Modifier.width(HermesSpacing.sm))
                Column(Modifier.weight(1f)) {
                    Text("المزوّد", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(provider.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { showProviders = !showProviders; query = "" }) {
                    Text(if (showProviders) "إغلاق القائمة" else "تغيير المزوّد")
                }
            }
            Row(Modifier.fillMaxWidth().padding(bottom = HermesSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onOpenProviders) {
                    HermesIcon(HermesIcons.Key, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(HermesSpacing.xs))
                    Text("مفاتيح API وإعدادات المزوّد")
                }
                Spacer(Modifier.weight(1f))
                PrimaryAction("تم", onClick = onDismiss)
            }
            Spacer(Modifier.height(HermesSpacing.sm))
        }
    }
}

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
            Spacer(Modifier.height(HermesSpacing.md))
            Text("مستوى التفكير", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(HermesSpacing.xs))
            if (spec == ReasoningSpec.None) {
                Text(
                    if (state.modelName.isBlank()) "اختر نموذجاً أولاً." else "هذا النموذج لا يعلن مستويات تفكير.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
                ) {
                    spec.options.forEach { level ->
                        val selected = level == state.reasoningLevel
                        FilterChip(
                            selected = selected, onClick = { state.setReasoning(level) },
                            label = { Text(ReasoningCatalog.labelOf(level)) }, shape = CircleShape,
                            leadingIcon = if (selected) {
                                { HermesIcon(HermesIcons.Thinking, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary) }
                            } else null,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true, selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant, selectedBorderColor = Color.Transparent
                            ),
                            modifier = Modifier.heightIn(min = HermesIconSize.touchTarget)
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
            Spacer(Modifier.height(HermesSpacing.xxl))
        }
    }
}

@Composable
private fun OptionAction(icon: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(HermesRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = modifier.heightIn(min = 72.dp).semantics { contentDescription = label; role = Role.Button }
    ) {
        Column(Modifier.padding(HermesSpacing.md), verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
            HermesIconTile(icon, null, size = 36.dp, iconSize = 18.dp, active = true)
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}