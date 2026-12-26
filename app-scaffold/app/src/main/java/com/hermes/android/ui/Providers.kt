package com.hermes.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
 * واجهة الربط للقائد (لا تعتمد على HermesUiState حتى لا تتعارض مع
 * تعديلات Screens/UiState):
 * - [ProvidersScreen] شاشة كاملة، أو [ProvidersSection] بطاقة تُزرع
 *   داخل شاشة قائمة (مثلاً بدل جزء المزوّد في ModelAndToolsCard).
 * - initialProvider/initialModel: القيم الحالية (state.provider /
 *   state.modelName). الاسم المعروض يطابق أسماء Prefs الحالية حرفياً.
 * - onSaved(displayName, model): يُستدعى بعد نجاح الكتابة في rootfs
 *   فقط؛ على القائد تحديث state/Prefs منه (دون رسالة «من Terminal»).
 */

/** شاشة مزوّدين كاملة قابلة للإضافة كوجهة تنقّل. */
@Composable
fun ProvidersScreen(
    initialProvider: String,
    initialModel: String,
    initialBaseUrl: String = "",
    onSaved: (providerDisplayName: String, model: String) -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle(
            "المزوّدون والنماذج",
            "41 مزوّداً أصيلاً من Hermes + Custom. المفتاح والنموذج يُحفظان من هنا مباشرة، بلا Terminal."
        )
        ProvidersSection(initialProvider, initialModel, onSaved, initialBaseUrl = initialBaseUrl)
        Spacer(Modifier.height(8.dp))
    }
}

/** بطاقة المزوّدين القابلة للزرع داخل أي شاشة. */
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
                    discovered = models
                    notice = "وُجد ${models.size} نموذجاً لدى ${selected.displayName}. ابحث واختر، أو اكتب يدوياً."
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

    Column(modifier) {
    SectionCard(
        "المزوّد والنموذج",
        "المزوّد — 41 خياراً أصيلاً من Hermes + Custom. المفتاح في ~/.hermes/.env (600)، " +
            "والمزوّد/النموذج في config.yaml."
    ) {
        if (!store.isRootfsInstalled) {
            Text(
                "Ubuntu لم يُثبَّت بعد؛ يمكنك الحفظ الآن وسيُطبَّق الإعداد بعد التثبيت.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OutlinedTextField(
            value = providerQuery,
            onValueChange = { providerQuery = it },
            label = { Text("بحث في المزوّدين (${HermesProviders.all.size})") },
            placeholder = { Text("مثال: OpenRouter أو DeepSeek") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HermesRadius.md),
            singleLine = true
        )
        if (filteredProviders.isEmpty()) {
            Text(
                "لا مزوّد يطابق «$providerQuery». امسح البحث لعرض الكل.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredProviders, key = { it.id }) { provider ->
                    ProviderRow(provider, provider.id == selected.id) {
                        selected = provider
                        notice = null
                    }
                }
            }
        }

        Text(
            "المختار: ${selected.displayName}",
            style = MaterialTheme.typography.labelLarge
        )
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
                    TextButton(onClick = { keyVisible = !keyVisible }) {
                        Text(if (keyVisible) "إخفاء" else "إظهار")
                    }
                }
            )
            if (hasSavedKey) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "✓ مفتاح محفوظ لهذا المزوّد في .env",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        if (!confirmRemoveKey) {
                            confirmRemoveKey = true
                        } else {
                            val envKey = selected.envKey ?: return@TextButton
                            scope.launch {
                                store.removeKey(envKey).fold(
                                    onSuccess = {
                                        hasSavedKey = false
                                        confirmRemoveKey = false
                                        notice = "حُذف المفتاح المحفوظ لـ${selected.displayName} من .env."
                                    },
                                    onFailure = { e -> error = e.message }
                                )
                            }
                        }
                    }) {
                        Text(if (confirmRemoveKey) "تأكيد حذف المفتاح؟" else "حذف المفتاح المحفوظ")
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
                OutlinedButton(
                    onClick = { discover() },
                    enabled = !discovering && !saving,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (discovering) "جارٍ اكتشاف النماذج…" else "اكتشاف النماذج تلقائياً")
                }
                if (selected.defaultBaseUrl != null && baseUrl != selected.defaultBaseUrl) {
                    OutlinedButton(onClick = { baseUrl = selected.defaultBaseUrl ?: "" }) {
                        Text("الافتراضي")
                    }
                }
            }
            if (discovering) {
                LoadingRow("جارٍ طلب قائمة النماذج من ${selected.displayName}…")
            }
        }

        if (discovered.isNotEmpty()) {
            OutlinedTextField(
                value = modelQuery,
                onValueChange = { modelQuery = it },
                label = { Text("بحث في النماذج المكتشفة (${discovered.size})") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(HermesRadius.md),
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false)
            )
            if (filteredModels.isEmpty()) {
                Text(
                    "لا نموذج يطابق «$modelQuery».",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredModels, key = { it }) { name ->
                        ModelRow(name, name == model.trim()) {
                            model = name
                            error = null
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = model,
            onValueChange = { model = it },
            label = { Text("النموذج (اختيار من الأعلى أو كتابة يدوية)") },
            placeholder = { Text("مثال: anthropic/claude-sonnet-4") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HermesRadius.md),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                autoCorrectEnabled = false,
                imeAction = ImeAction.Done
            )
        )

        error?.let { message ->
            Card(
                shape = RoundedCornerShape(HermesRadius.md),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    message,
                    Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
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
                Text(
                    message,
                    Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        PrimaryAction(
            if (saving) "جارٍ الحفظ…" else "حفظ المزوّد والنموذج",
            Modifier.fillMaxWidth()
        ) { if (!saving) save() }
        if (saving) LoadingRow("جارٍ الكتابة في ~/.hermes داخل Ubuntu…")
    }
    }
}

@Composable
private fun ProviderRow(provider: HermesProvider, isSelected: Boolean, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(HermesRadius.md),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (isSelected) "●" else "○",
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(10.dp))
            Text(
                provider.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            // شارة نوع المصادقة نصية فقط — لا زر داخل زر.
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    authLabelAr(provider.auth),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ModelRow(name: String, isSelected: Boolean, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth().clickable { onClick() }
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (isSelected) "✓" else "○",
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(10.dp))
            Text(
                name,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun authLabelAr(auth: ProviderAuth): String = when (auth) {
    ProviderAuth.API_KEY -> "مفتاح API"
    ProviderAuth.OAUTH -> "OAuth"
    ProviderAuth.CLOUD -> "سحابة"
    ProviderAuth.LOCAL -> "محلي"
    ProviderAuth.CUSTOM -> "Custom"
}
