package com.hermes.android.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.hermes.android.data.HermesProvider
import com.hermes.android.data.HermesProviders
import com.hermes.android.data.ModelDiscovery
import com.hermes.android.data.ProviderAuth
import com.hermes.android.data.ProviderConfigStore
import kotlinx.coroutines.launch

/**
 * قسم/شاشة المزوّدين الكاملة: الـ41 الأصليين + Custom، مفتاح API من
 * الواجهة، اكتشاف نماذج تلقائياً (GET {baseUrl}/models)، اختيار قابل
 * للبحث، إدخال يدوي احتياطي، وحفظ في ~/.hermes/.env وconfig.yaml
 * داخل rootfs بدون طرفية. حالات التحميل/الخطأ/النجاح بالعربية.
 *
 * التمرير: LazyColumn واحد فقط للشاشة كلها — العنوان والبحث وصفوف
 * المزوّدين الـ42 ونموذج المفتاح وصفوف النماذج المكتشفة والحفظ
 * عناصر فيه، فلا تمرير متداخل ولا قوائم داخلية محصورة الارتفاع.
 * عند اختيار مزوّد ينزلق التمرير لنموذج إعداده، وعند اكتشاف النماذج
 * ينزلق لبحثها.
 *
 * واجهة الربط: [ProvidersScreen] شاشة كاملة؛ initialProvider/
 * initialModel القيم الحالية، وonSaved بعد نجاح الكتابة في rootfs فقط.
 */

/** شاشة مزوّدين كاملة قابلة للإضافة كوجهة تنقّل. */
@Composable
fun ProvidersScreen(
    initialProvider: String,
    initialModel: String,
    initialBaseUrl: String = "",
    onSaved: (providerDisplayName: String, model: String) -> Unit
) {
    ProvidersSection(
        initialProvider, initialModel, onSaved,
        modifier = Modifier.fillMaxSize(),
        initialBaseUrl = initialBaseUrl
    )
}

/** قسم المزوّدين: LazyColumn واحد يملأ المساحة المعطاة له. */
@Composable
fun ProvidersSection(
    initialProvider: String,
    initialModel: String,
    onSaved: (providerDisplayName: String, model: String) -> Unit,
    modifier: Modifier = Modifier,
    initialBaseUrl: String = ""
) {
    val context = LocalContext.current.applicationContext
    val store = remember { ProviderConfigStore(context) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selected by remember {
        mutableStateOf(HermesProviders.byDisplayName(initialProvider) ?: HermesProviders.byDisplayName("OpenRouter")!!)
    }
    var providerQuery by remember { mutableStateOf("") }
    var apiKey by remember { mutableStateOf("") }
    var keyVisible by remember { mutableStateOf(false) }
    var hasSavedKey by remember { mutableStateOf(false) }
    var confirmRemoveKey by remember { mutableStateOf(false) }
    var baseUrl by remember {
        mutableStateOf(initialBaseUrl.ifBlank { selected.defaultBaseUrl ?: "" })
    }
    var firstSelection by remember { mutableStateOf(true) }
    var model by remember { mutableStateOf(initialModel) }
    var modelQuery by remember { mutableStateOf("") }
    var discovered by remember { mutableStateOf<List<String>>(emptyList()) }
    var discovering by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    // عند تبديل المزوّد: صفّر المفتاح المكتوب والنماذج المكتشفة،
    // وأعد Base URL لافتراضي المزوّد، وتحقق من وجود مفتاح محفوظ له.
    LaunchedEffect(selected) {
        apiKey = ""
        keyVisible = false
        confirmRemoveKey = false
        // أول تشغيل: أبقِ initialBaseUrl المحفوظ إن مرّره القائد.
        if (firstSelection) firstSelection = false
        else baseUrl = selected.defaultBaseUrl ?: ""
        discovered = emptyList()
        modelQuery = ""
        error = null
        hasSavedKey = store.hasSavedKey(selected.envKey)
    }

    val filteredProviders = remember(providerQuery) {
        val q = providerQuery.trim().lowercase()
        if (q.isEmpty()) HermesProviders.all
        else HermesProviders.all.filter {
            it.displayName.lowercase().contains(q) || it.id.contains(q)
        }
    }
    val filteredModels = remember(discovered, modelQuery) {
        val q = modelQuery.trim().lowercase()
        if (q.isEmpty()) discovered
        else discovered.filter { it.lowercase().contains(q) }
    }

    // فهارس عناصر LazyColumn الواحد: عنوان(0) + بحث(1) + صفوف
    // المزوّدين، ثم نموذج الإعداد، ثم التغذية الراجعة، ثم النماذج.
    val formIndex = 2 + maxOf(1, filteredProviders.size)

    // بعد اكتشاف النماذج انزلق لبحثها حتى يراها المستخدم فوراً.
    LaunchedEffect(discovered) {
        if (discovered.isNotEmpty()) {
            val feedbackItems = if (error != null || notice != null) 1 else 0
            listState.animateScrollToItem(formIndex + 1 + feedbackItems)
        }
    }

    fun discover() {
        val base = baseUrl.trim()
        if (base.isEmpty()) {
            error = "أدخل Base URL أولاً لاكتشاف النماذج، أو اكتب النموذج يدوياً بالأسفل."
            return
        }
        if (selected.keyRequired && apiKey.isBlank() && !hasSavedKey) {
            error = "أدخل مفتاح API أولاً؛ اكتشاف نماذج ${selected.displayName} يحتاج المفتاح."
            return
        }
        if (selected.keyRequired && apiKey.isBlank() && hasSavedKey) {
            // المفتاح المحفوظ لا يُقرأ للواجهة عمداً؛ الاكتشاف يحتاج لصقه هنا
            // أو الاعتماد على الإدخال اليدوي. الحفظ نفسه لا يحتاجه.
            error = "يوجد مفتاح محفوظ، لكن اكتشاف النماذج يحتاج لصق المفتاح في الحقل أعلاه " +
                "(لا نقرأ المحفوظ للواجهة). أو اكتب النموذج يدوياً."
            return
        }
        discovering = true
        error = null
        notice = null
        scope.launch {
            val result = ModelDiscovery.fetchModels(base, apiKey, selected.headerStyle)
            discovering = false
            result.fold(
                onSuccess = { models ->
                    // distinct حتى لا تتكرر مفاتيح عناصر LazyColumn.
                    discovered = models.distinct()
                    notice = "وُجد ${discovered.size} نموذجاً لدى ${selected.displayName}. ابحث واختر، أو اكتب يدوياً."
                },
                onFailure = { e ->
                    discovered = emptyList()
                    error = e.message ?: "تعذّر اكتشاف النماذج."
                }
            )
        }
    }

    fun save() {
        val cleanModel = model.trim()
        val cleanBase = baseUrl.trim().trimEnd('/')
        when {
            cleanModel.isEmpty() -> {
                error = "اختر نموذجاً من القائمة المكتشفة أو اكتبه يدوياً أولاً."
                return
            }
            selected.isCustom && cleanBase.isEmpty() -> {
                error = "المزوّد Custom يحتاج Base URL، مثال: https://example.com/v1"
                return
            }
            selected.keyRequired && apiKey.isBlank() && !hasSavedKey -> {
                error = "أدخل مفتاح API الخاص بـ${selected.displayName}؛ سيُحفظ في ~/.hermes/.env بصلاحية 600."
                return
            }
        }
        // Base URL يُكتب في config فقط إن عدّله المستخدم أو لا افتراضي له؛
        // وإلا يُحذف القديم حتى لا يبقى عنوان مزوّد سابق.
        val baseOverride = when {
            selected.auth == ProviderAuth.OAUTH || selected.auth == ProviderAuth.CLOUD -> null
            cleanBase.isEmpty() -> null
            cleanBase == (selected.defaultBaseUrl ?: "") && !selected.isCustom -> null
            else -> cleanBase
        }
        saving = true
        error = null
        notice = null
        scope.launch {
            val result = store.save(
                provider = selected,
                apiKey = apiKey.takeIf { it.isNotBlank() },
                model = cleanModel,
                baseUrlOverride = baseOverride
            )
            saving = false
            result.fold(
                onSuccess = {
                    if (apiKey.isNotBlank()) hasSavedKey = true
                    apiKey = ""
                    keyVisible = false
                    notice = if (store.isRootfsInstalled) {
                        "حُفظ ${selected.displayName} / $cleanModel في ~/.hermes داخل Ubuntu. " +
                            "إن كان Gateway يعمل، أعد تشغيله ليقرأ الإعداد الجديد."
                    } else {
                        "حُفظ ${selected.displayName} / $cleanModel. سيُستخدم تلقائياً بعد تثبيت Ubuntu وHermes."
                    }
                    onSaved(selected.displayName, cleanModel)
                },
                onFailure = { e -> error = e.message ?: "تعذّر الحفظ." }
            )
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "title") {
            ScreenTitle(
                "المزوّدون والنماذج",
                "41 مزوّداً أصيلاً من Hermes + Custom. المفتاح والنموذج يُحفظان من هنا مباشرة، بلا طرفية."
            )
        }

        item(key = "provider-search") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchField(
                    value = providerQuery,
                    onValueChange = { providerQuery = it },
                    label = "بحث في المزوّدين (${HermesProviders.all.size})",
                    clearDescription = "مسح بحث المزوّدين"
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                ) {
                    HermesIcon(
                        HermesIcons.Selected,
                        contentDescription = "أيقونة المزوّد المختار حالياً",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "المختار: ${selected.displayName}",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        if (filteredProviders.isEmpty()) {
            item(key = "no-provider") {
                EmptyState(
                    HermesIcons.Search,
                    "لا مزوّد يطابق «$providerQuery»",
                    "امسح البحث لعرض المزوّدين الـ${HermesProviders.all.size} كلهم.",
                    "مسح البحث"
                ) { providerQuery = "" }
            }
        } else {
            items(filteredProviders, key = { "provider-${it.id}" }) { provider ->
                ProviderRow(provider, provider.id == selected.id) {
                    selected = provider
                    notice = null
                    // انزلق لنموذج إعداد المزوّد المختار مباشرة.
                    scope.launch { listState.animateScrollToItem(formIndex) }
                }
            }
        }

        item(key = "provider-form") {
            SectionCard(
                "إعداد ${selected.displayName}",
                "المفتاح في ~/.hermes/.env (600)، والمزوّد/النموذج في config.yaml."
            ) {
                if (!store.isRootfsInstalled) {
                    Text(
                        "Ubuntu لم يُثبَّت بعد؛ يمكنك الحفظ الآن وسيُطبَّق الإعداد بعد التثبيت.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                selected.noteAr?.let { note ->
                    Text(
                        note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (selected.acceptsApiKey) {
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = {
                            Text(
                                when {
                                    selected.keyRequired -> "مفتاح API — ${selected.envKey}"
                                    else -> "مفتاح API (اختياري) — ${selected.envKey}"
                                }
                            )
                        },
                        placeholder = {
                            Text(if (hasSavedKey) "يوجد مفتاح محفوظ؛ اتركه فارغاً للإبقاء عليه" else "الصق المفتاح هنا")
                        },
                        leadingIcon = {
                            HermesIcon(
                                HermesIcons.Key,
                                contentDescription = "أيقونة مفتاح API",
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(HermesRadius.md),
                        singleLine = true,
                        visualTransformation = if (keyVisible) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next
                        ),
                        trailingIcon = {
                            // عين حقيقية: هدف لمس 48dp ووصف عربي صريح.
                            HermesIconButton(
                                icon = if (keyVisible) HermesIcons.EyeOff else HermesIcons.Eye,
                                contentDescription = if (keyVisible) {
                                    "إخفاء مفتاح API"
                                } else {
                                    "إظهار مفتاح API"
                                },
                                onClick = { keyVisible = !keyVisible },
                                containerColor = Color.Transparent
                            )
                        }
                    )
                    if (hasSavedKey) {
                        Row(
                            Modifier.fillMaxWidth()
                                .defaultMinSize(minHeight = HermesIconSize.touchTarget),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                        ) {
                            HermesIcon(
                                HermesIcons.Verified,
                                contentDescription = "أيقونة مفتاح محفوظ",
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "مفتاح محفوظ لهذا المزوّد في .env",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            IconOutlinedButton(
                                HermesIcons.Delete,
                                if (confirmRemoveKey) "تأكيد حذف المفتاح؟" else "حذف المحفوظ"
                            ) {
                                if (!confirmRemoveKey) {
                                    confirmRemoveKey = true
                                } else {
                                    val envKey = selected.envKey ?: return@IconOutlinedButton
                                    scope.launch {
                                        store.removeKey(envKey).fold(
                                            onSuccess = {
                                                hasSavedKey = false
                                                confirmRemoveKey = false
                                                notice =
                                                    "حُذف المفتاح المحفوظ لـ${selected.displayName} من .env."
                                            },
                                            onFailure = { e -> error = e.message }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (selected.auth != ProviderAuth.OAUTH && selected.auth != ProviderAuth.CLOUD) {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base URL (لاكتشاف النماذج)") },
                        placeholder = { Text("https://example.com/v1") },
                        leadingIcon = {
                            HermesIcon(
                                HermesIcons.Globe,
                                contentDescription = "أيقونة عنوان الخادم",
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(HermesRadius.md),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconOutlinedButton(
                            HermesIcons.Search,
                            if (discovering) "جارٍ اكتشاف النماذج…" else "اكتشاف النماذج تلقائياً",
                            Modifier.weight(1f),
                            enabled = !discovering && !saving
                        ) { discover() }
                        if (selected.defaultBaseUrl != null && baseUrl != selected.defaultBaseUrl) {
                            IconOutlinedButton(HermesIcons.Refresh, "الافتراضي") {
                                baseUrl = selected.defaultBaseUrl ?: ""
                            }
                        }
                    }
                    if (discovering) {
                        LoadingRow("جارٍ طلب قائمة النماذج من ${selected.displayName}…")
                    }
                }
            }
        }

        // التغذية الراجعة قرب النموذج والنماذج، وتُعاد قرب زر الحفظ
        // بالأسفل حتى تُرى أينما كان موضع التمرير.
        if (error != null || notice != null) {
            item(key = "feedback") { FeedbackCards(error, notice) }
        }

        if (discovered.isNotEmpty()) {
            item(key = "model-search") {
                SearchField(
                    value = modelQuery,
                    onValueChange = { modelQuery = it },
                    label = "بحث في النماذج المكتشفة (${discovered.size})",
                    clearDescription = "مسح بحث النماذج"
                )
            }
            if (filteredModels.isEmpty()) {
                item(key = "no-model") {
                    EmptyState(
                        HermesIcons.Search,
                        "لا نموذج يطابق «$modelQuery»",
                        "امسح البحث أو اكتب النموذج يدوياً بالأسفل.",
                        "مسح البحث"
                    ) { modelQuery = "" }
                }
            } else {
                items(filteredModels, key = { "model-$it" }) { name ->
                    ModelRow(name, name == model.trim()) {
                        model = name
                        error = null
                    }
                }
            }
        }

        item(key = "save") {
            SectionCard("النموذج والحفظ") {
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("النموذج (اختيار من الأعلى أو كتابة يدوية)") },
                    placeholder = { Text("مثال: anthropic/claude-sonnet-4") },
                    leadingIcon = {
                        HermesIcon(
                            HermesIcons.Bot,
                            contentDescription = "أيقونة النموذج",
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(HermesRadius.md),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done
                    )
                )
                FeedbackCards(error, notice)
                PrimaryAction(
                    if (saving) "جارٍ الحفظ…" else "حفظ المزوّد والنموذج",
                    Modifier.fillMaxWidth()
                ) { if (!saving) save() }
                if (saving) LoadingRow("جارٍ الكتابة في ~/.hermes داخل Ubuntu…")
            }
        }

        item(key = "bottom-spacer") { Spacer(Modifier.height(8.dp)) }
    }
}

/** بطاقتا خطأ/نجاح بالعربية مع أيقونة حقيقية لكل منهما. */
@Composable
private fun FeedbackCards(error: String?, notice: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        error?.let { message ->
            Card(
                shape = RoundedCornerShape(HermesRadius.md),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                ) {
                    HermesIcon(
                        HermesIcons.Error,
                        contentDescription = "أيقونة خطأ",
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        notice?.let { message ->
            Card(
                shape = RoundedCornerShape(HermesRadius.md),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                ) {
                    HermesIcon(
                        HermesIcons.Check,
                        contentDescription = "أيقونة نجاح",
                        modifier = Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * صف مزوّد قابل للاختيار: أيقونة اختيار حقيقية عند التحديد ودائرة
 * فارغة عند عدمه، هدف لمس 56dp، ودور RadioButton بوصف عربي.
 */
@Composable
private fun ProviderRow(provider: HermesProvider, isSelected: Boolean, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(HermesRadius.md),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription =
                    "اختيار مزوّد ${provider.displayName}، ${authLabelAr(provider.auth)}"
                stateDescription = if (isSelected) "مختار حالياً" else "غير مختار"
            }
    ) {
        Row(
            Modifier.fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SelectionMark(isSelected, "أيقونة اختيار المزوّد")
            Spacer(Modifier.width(10.dp))
            Text(
                provider.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            // شارة نوع المصادقة بأيقونة حقيقية — لا زر داخل زر.
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HermesIcon(
                        authIcon(provider.auth),
                        contentDescription = "أيقونة ${authLabelAr(provider.auth)}",
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        authLabelAr(provider.auth),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** صف نموذج مكتشف قابل للاختيار، بنفس علامة الاختيار الحقيقية. */
@Composable
private fun ModelRow(name: String, isSelected: Boolean, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics {
                contentDescription = "اختيار نموذج $name"
                stateDescription = if (isSelected) "مختار حالياً" else "غير مختار"
            }
    ) {
        Row(
            Modifier.fillMaxWidth()
                .defaultMinSize(minHeight = HermesIconSize.touchTarget)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SelectionMark(isSelected, "أيقونة اختيار النموذج")
            Spacer(Modifier.width(10.dp))
            Text(
                name,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** علامة اختيار حقيقية: دائرة صح Lucide، أو دائرة فارغة مرسومة. */
@Composable
private fun SelectionMark(isSelected: Boolean, description: String) {
    if (isSelected) {
        HermesIcon(
            HermesIcons.Selected,
            contentDescription = description,
            modifier = Modifier.size(24.dp),
            tint = MaterialTheme.colorScheme.onPrimaryContainer
        )
    } else {
        Box(
            Modifier.size(22.dp)
                .border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .semantics { contentDescription = "غير مختار" }
        )
    }
}

private fun authLabelAr(auth: ProviderAuth): String = when (auth) {
    ProviderAuth.API_KEY -> "مفتاح API"
    ProviderAuth.OAUTH -> "OAuth"
    ProviderAuth.CLOUD -> "سحابة"
    ProviderAuth.LOCAL -> "محلي"
    ProviderAuth.CUSTOM -> "Custom"
}

private fun authIcon(auth: ProviderAuth): Int = when (auth) {
    ProviderAuth.API_KEY -> HermesIcons.Key
    ProviderAuth.OAUTH -> HermesIcons.Verified
    ProviderAuth.CLOUD -> HermesIcons.Globe
    ProviderAuth.LOCAL -> HermesIcons.Server
    ProviderAuth.CUSTOM -> HermesIcons.Plugin
}
