package com.hermes.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.absoluteValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.hermes.android.data.HermesProvider
import com.hermes.android.data.HermesProviders
import com.hermes.android.data.ModelDiscovery
import com.hermes.android.data.ProviderAuth
import com.hermes.android.data.ProviderConfigStore
import kotlinx.coroutines.launch

/** تسمية عربية لطريقة المصادقة (البيانات الحقيقية من طبقة data). */
val ProviderAuth.labelAr: String
    get() = when (this) {
        ProviderAuth.API_KEY -> "مفتاح API"
        ProviderAuth.OAUTH -> "OAuth"
        ProviderAuth.CLOUD -> "سحابة"
        ProviderAuth.LOCAL -> "محلي"
        ProviderAuth.CUSTOM -> "Custom"
    }

/** 41 مزوّداً أصيلاً + Custom من طبقة البيانات الحقيقية. */
val hermesProviders: List<HermesProvider> = HermesProviders.all

private fun providerColor(id: String): Color {
    val palette = listOf(
        Color(0xFF4F46E5), Color(0xFF0891B2), Color(0xFF7C3AED),
        Color(0xFF059669), Color(0xFFD97706), Color(0xFFE11D48),
        Color(0xFFEA580C), Color(0xFF0284C7)
    )
    return palette[id.hashCode().absoluteValue % palette.size]
}

private fun providerInitial(name: String): String =
    name.firstOrNull()?.uppercase() ?: "?"

/**
 * شاشة المزوّدين والنماذج (بدون طرفية إطلاقاً):
 * - قائمة 41 مزوّداً + Custom، بحث فوري بالاسم/الوصف.
 * - اختيار مزوّد → محرّر (مفتاح API + Base URL للـCustom + النموذج).
 * - حفظ يمرّ عبر [onSaved] ويُغلق المحرّر تلقائياً.
 */
@Composable
fun ProvidersScreen(
    initialProvider: String,
    initialModel: String,
    onSaved: (provider: String, model: String) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<HermesProvider?>(null) }

    val filtered = remember(query) {
        if (query.isBlank()) hermesProviders
        else hermesProviders.filter {
            it.displayName.contains(query, ignoreCase = true) ||
                it.id.contains(query, ignoreCase = true) ||
                (it.noteAr ?: "").contains(query, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (editing == null) {
            ProvidersList(
                query = query,
                onQueryChange = { query = it },
                providers = filtered,
                currentProvider = initialProvider,
                onSelect = { editing = it },
                onBack = onBack
            )
        } else {
            ProviderEditor(
                provider = editing!!,
                initialModel = if (editing!!.displayName == initialProvider || editing!!.id == initialProvider) initialModel else "",
                onBack = { editing = null },
                onSave = { provider, model ->
                    onSaved(provider.displayName, model)
                    editing = null
                }
            )
        }
    }
}

@Composable
private fun ProvidersList(
    query: String,
    onQueryChange: (String) -> Unit,
    providers: List<HermesProvider>,
    currentProvider: String,
    onSelect: (HermesProvider) -> Unit,
    onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(
                start = HermesSpacing.lg, end = HermesSpacing.lg,
                top = HermesSpacing.md, bottom = HermesSpacing.sm
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackIconButton(
                onClick = onBack,
                modifier = Modifier.size(HermesIconSize.touchTarget)
            )
            Spacer(Modifier.width(HermesSpacing.md))
            Column(Modifier.weight(1f)) {
                Text("المزوّدون والنماذج",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                Text("${hermesProviders.size} مزوّداً متاحاً",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(
                horizontal = HermesSpacing.lg, vertical = HermesSpacing.xs
            )
        ) {
            Row(
                Modifier.padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HermesIcon(HermesIcons.Search, "بحث",
                    modifier = Modifier.size(HermesIconSize.compact),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(HermesSpacing.sm))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("ابحث عن مزوّد…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BasicTextField(
                        value = query, onValueChange = onQueryChange, singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().semantics {
                            contentDescription = "بحث في المزوّدين"
                        }
                    )
                }
                if (query.isNotEmpty()) {
                    HermesIconButton(
                        icon = HermesIcons.Close,
                        contentDescription = "مسح البحث",
                        onClick = { onQueryChange("") },
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (providers.isEmpty()) {
            EmptyState(
                icon = HermesIcons.Providers,
                title = "لا نتائج",
                subtitle = "لا يوجد مزوّد يطابق «$query»"
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = HermesSpacing.lg, end = HermesSpacing.lg,
                    top = HermesSpacing.sm, bottom = HermesSpacing.xxl
                ),
                verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)
            ) {
                items(providers, key = { it.id }) { provider ->
                    ProviderListRow(
                        provider = provider,
                        selected = provider.displayName == currentProvider || provider.id == currentProvider,
                        onClick = { onSelect(provider) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProviderListRow(
    provider: HermesProvider,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(HermesRadius.lg),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics {
            contentDescription = "${provider.displayName} — ${provider.auth.labelAr}"
            role = Role.Button
        }
    ) {
        Row(
            Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(providerColor(provider.id)),
                contentAlignment = Alignment.Center
            ) {
                Text(providerInitial(provider.displayName),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(HermesSpacing.md))
            Column(Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(provider.displayName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false))
                    if (selected) {
                        Spacer(Modifier.width(HermesSpacing.sm))
                        HermesIcon(HermesIcons.Check, "المزوّد الحالي",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Text(provider.noteAr ?: provider.auth.labelAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(HermesSpacing.sm))
            AuthBadge(provider.auth)
        }
    }
}

@Composable
private fun AuthBadge(auth: ProviderAuth) {
    val (bg, fg) = when (auth) {
        ProviderAuth.API_KEY -> MaterialTheme.colorScheme.primaryContainer to
            MaterialTheme.colorScheme.onPrimaryContainer
        ProviderAuth.OAUTH -> MaterialTheme.colorScheme.secondaryContainer to
            MaterialTheme.colorScheme.onSecondaryContainer
        ProviderAuth.CLOUD -> MaterialTheme.colorScheme.tertiaryContainer to
            MaterialTheme.colorScheme.onTertiaryContainer
        ProviderAuth.LOCAL, ProviderAuth.CUSTOM -> MaterialTheme.colorScheme.surfaceContainerHigh to
            MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = CircleShape, color = bg) {
        Text(auth.labelAr,
            modifier = Modifier.padding(
                horizontal = HermesSpacing.sm, vertical = 3.dp
            ),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1)
    }
}

@Composable
private fun ProviderEditor(
    provider: HermesProvider,
    initialModel: String,
    onBack: () -> Unit,
    onSave: (HermesProvider, String) -> Unit
) {
    var apiKey by remember { mutableStateOf("") }
    var showKey by remember { mutableStateOf(false) }
    var baseUrl by remember { mutableStateOf(provider.defaultBaseUrl.orEmpty()) }
    var model by remember { mutableStateOf(initialModel) }
    val context = LocalContext.current.applicationContext
    val store = remember { ProviderConfigStore(context) }
    val scope = rememberCoroutineScope()
    var hasSavedKey by remember { mutableStateOf(false) }
    var discovered by remember { mutableStateOf<List<String>>(emptyList()) }
    var modelQuery by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(provider) { hasSavedKey = store.hasSavedKey(provider.envKey) }

    fun discover() {
        val base = baseUrl.trim()
        when {
            base.isEmpty() -> error = "أدخل Base URL أولاً لاكتشاف النماذج، أو اكتب النموذج يدوياً."
            provider.keyRequired && apiKey.isBlank() ->
                error = if (hasSavedKey) "يوجد مفتاح محفوظ، لكن الاكتشاف يحتاج لصقه هنا (لا نقرأ المحفوظ للواجهة)، أو اكتب النموذج يدوياً."
                else "أدخل مفتاح API أولاً؛ اكتشاف نماذج ${provider.displayName} يحتاج المفتاح."
            else -> {
                busy = true; error = null; notice = null
                scope.launch {
                    val result = ModelDiscovery.fetchModels(base, apiKey, provider.headerStyle)
                    busy = false
                    result.fold(
                        onSuccess = {
                            discovered = it.distinct()
                            notice = "وُجد ${discovered.size} نموذجاً. ابحث واختر، أو اكتب يدوياً."
                        },
                        onFailure = { e -> discovered = emptyList(); error = e.message ?: "تعذّر اكتشاف النماذج." }
                    )
                }
            }
        }
    }

    fun save() {
        val cleanModel = model.trim()
        val cleanBase = baseUrl.trim().trimEnd('/')
        when {
            cleanModel.isEmpty() -> { error = "اختر نموذجاً أو اكتبه يدوياً أولاً."; return }
            provider.isCustom && cleanBase.isEmpty() -> {
                error = "المزوّد Custom يحتاج Base URL، مثال: https://example.com/v1"; return
            }
            provider.keyRequired && apiKey.isBlank() && !hasSavedKey -> {
                error = "أدخل مفتاح API الخاص بـ${provider.displayName}؛ سيُحفظ في ~/.hermes/.env بصلاحية 600."
                return
            }
        }
        val baseOverride = when {
            provider.auth == ProviderAuth.OAUTH || provider.auth == ProviderAuth.CLOUD -> null
            cleanBase.isEmpty() -> null
            cleanBase == (provider.defaultBaseUrl ?: "") && !provider.isCustom -> null
            else -> cleanBase
        }
        busy = true; error = null
        scope.launch {
            val result = store.save(
                provider = provider,
                apiKey = apiKey.takeIf { it.isNotBlank() },
                model = cleanModel,
                baseUrlOverride = baseOverride
            )
            busy = false
            result.fold(
                onSuccess = { onSave(provider, cleanModel) },
                onFailure = { e -> error = e.message ?: "تعذّر الحفظ." }
            )
        }
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = HermesSpacing.lg)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = HermesSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BackIconButton(onClick = onBack)
            Spacer(Modifier.width(HermesSpacing.md))
            Column(Modifier.weight(1f)) {
                Text(provider.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(provider.noteAr ?: provider.auth.labelAr,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            AuthBadge(provider.auth)
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.md)
        ) {
            if (provider.acceptsApiKey) {
                EditorField(
                    label = "مفتاح API",
                    hint = "يُحفظ في ~/.hermes/.env بصلاحيات 600",
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    isPassword = true,
                    showPassword = showKey,
                    onToggleShow = { showKey = !showKey },
                    keyboardType = KeyboardType.Password
                )
            } else {
                InfoNote(provider.noteAr ?: "هذا المزوّد لا يحتاج مفتاح API هنا.")
            }
            if (hasSavedKey) InfoNote("يوجد مفتاح محفوظ لهذا المزوّد — اترك الحقل فارغاً للإبقاء عليه.")

            if (provider.isCustom || provider.defaultBaseUrl == null) {
                EditorField(
                    label = "Base URL",
                    hint = provider.defaultBaseUrl ?: "https://example.com/v1",
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    keyboardType = KeyboardType.Uri
                )
            } else {
                InfoNote("Base URL: ${provider.defaultBaseUrl}")
            }

            EditorField(
                label = "النموذج",
                hint = if (model.isBlank()) "لم يُختر نموذج بعد — اكتبه أو اكتشفه تلقائياً"
                else "gpt-4o, claude-3-5-sonnet, …",
                value = model,
                onValueChange = { model = it },
                keyboardType = KeyboardType.Text
            )

            SecondaryAction(
                text = if (busy) "جارٍ العمل…" else "اكتشاف النماذج تلقائياً",
                modifier = Modifier.fillMaxWidth(),
                onClick = { if (!busy) discover() }
            )
            if (discovered.isNotEmpty()) {
                EditorField(
                    label = "بحث في النماذج المكتشفة (${discovered.size})",
                    hint = "اكتب للتصفية…",
                    value = modelQuery,
                    onValueChange = { modelQuery = it }
                )
                discovered.filter { modelQuery.isBlank() || it.contains(modelQuery, true) }
                    .take(60).forEach { name ->
                        Surface(
                            onClick = { model = name },
                            shape = RoundedCornerShape(HermesRadius.md),
                            color = if (name == model) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(name, modifier = Modifier.padding(
                                horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
                                style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
            }
            error?.let { InfoNote(it) }
            notice?.let { InfoNote(it) }

            InfoNote(
                if (provider.auth == ProviderAuth.CLOUD)
                    "المصادقة السحابية تُدار من إعدادات مزوّد الخدمة (AWS/GCP). " +
                        "أدخل اسم النموذج ثم اضغط حفظ."
                else
                    "المفتاح يُحفظ بأمان. بعد الحفظ يمكنك الاختبار من شاشة المحادثة."
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(vertical = HermesSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            SecondaryAction(
                text = "إلغاء",
                modifier = Modifier.weight(1f),
                onClick = onBack
            )
            PrimaryAction(
                text = if (busy) "جارٍ الحفظ…" else "حفظ",
                modifier = Modifier.weight(1f),
                onClick = { if (!busy) save() }
            )
        }
    }
}

@Composable
private fun EditorField(
    label: String,
    hint: String,
    value: String,
    onValueChange: (String) -> Unit,
    isPassword: Boolean = false,
    showPassword: Boolean = false,
    onToggleShow: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
        Text(label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            shape = RoundedCornerShape(HermesRadius.md),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(
                    horizontal = HermesSpacing.md, vertical = HermesSpacing.sm
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(hint,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        visualTransformation = if (isPassword && !showPassword)
                            PasswordVisualTransformation() else VisualTransformation.None,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth().semantics {
                            contentDescription = label
                        }
                    )
                }
                if (isPassword && onToggleShow != null) {
                    HermesIconButton(
                        // ظاهر الآن -> عين مشطوبة للإخفاء؛ مخفي -> عين للإظهار.
                        icon = if (showPassword) HermesIcons.EyeOff else HermesIcons.Eye,
                        contentDescription = if (showPassword) "إخفاء مفتاح API" else "إظهار مفتاح API",
                        onClick = onToggleShow,
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoNote(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = HermesSpacing.xs),
        verticalAlignment = Alignment.Top
    ) {
        HermesIcon(HermesIcons.Info, "ملاحظة",
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(HermesSpacing.sm))
        Text(text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}