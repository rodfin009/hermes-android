package com.hermes.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
private fun SimpleScreenTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold
    )
}

/** قسم بسيط بلا بطاقة داخل بطاقة، وبلا شريط بنفسجي وبلا وصف شرحي افتراضي. */
@Composable
private fun PlainSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        content()
    }
}

@Composable
fun MoreScreen(
    state: HermesUiState,
    onNavigate: (HermesRoute) -> Unit,
    onAskAgent: (String) -> Unit
) {
    HermesScreen(state, { dest -> onNavigate(dest.toRoute()) }, onAskAgent)
}

private fun Destination.toRoute(): HermesRoute = when (this) {
    Destination.HERMES -> HermesRoute.CHAT
    Destination.TERMINAL -> HermesRoute.TERMINAL
    Destination.PREVIEW -> HermesRoute.PREVIEW
    Destination.TASKS -> HermesRoute.TASKS
    Destination.MORE -> HermesRoute.MORE
    Destination.PROVIDERS -> HermesRoute.PROVIDERS
    Destination.SKILLS -> HermesRoute.SKILLS
    Destination.GATEWAYS -> HermesRoute.GATEWAYS
    Destination.SETTINGS -> HermesRoute.SETTINGS
}

/** المهام: جدولة فقط — العمليات انتقلت لحالة النظام، ولا تكرار لزر Gateway. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksScreen(state: HermesUiState, onAskAgent: (String) -> Unit) {
    var newName by remember { mutableStateOf("") }
    var newSchedule by remember { mutableStateOf("كل يوم 09:00") }
    var nameError by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CronTask?>(null) }

    val scheduleOptions = listOf(
        "كل يوم 09:00",
        "كل ساعة",
        "كل اثنين 10:00",
        "كل 30 دقيقة"
    )

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
    ) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .heightIn(min = maxHeight)
            .padding(horizontal = HermesSpacing.screen)
            .padding(top = HermesSpacing.screen),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)) {
            PlainSection("المهام المجدولة") {
                if (state.cronTasks.isEmpty()) {
                    EmptyState(
                        HermesIcons.Tasks,
                        "لا مهام مجدولة",
                        "أضف أول مهمة أدناه."
                    )
                }

                state.cronTasks.forEach { task ->
                    fun currentIndex(): Int = state.cronTasks.indexOfFirst {
                        if (task.hermesId.isNotBlank()) it.hermesId == task.hermesId else it.id == task.id
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconToggleRow(
                            HermesIcons.Cron,
                            "أيقونة مهمة مجدولة",
                            task.name,
                            "${task.schedule} — آخر تشغيل: ${task.lastRun}",
                            task.enabled
                        ) { checked ->
                            val index = currentIndex()
                            if (index >= 0) {
                                val updated = state.cronTasks[index].copy(enabled = checked)
                                state.cronTasks[index] = updated
                                state.cronAction(updated, "toggle")
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconOutlinedButton(HermesIcons.Play, "تشغيل الآن") {
                                val index = currentIndex()
                                if (index >= 0) {
                                    val current = state.cronTasks[index]
                                    state.cronTasks[index] = current.copy(lastRun = "الآن")
                                    state.cronAction(current, "run")
                                }
                            }
                            IconOutlinedButton(HermesIcons.Delete, "حذف") {
                                pendingDelete = task
                            }
                        }
                    }
                }
            }

        PlainSection("الوكلاء الفرعيون") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
                ) {
                    RowIconBox(HermesIcons.Workflow, "أيقونة الوكلاء الفرعيين")
                    Text(
                        "الحد الأقصى المتزامن: ${state.subagentLimit.roundToInt()}",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items((1..6).toList()) { n ->
                        val selected = state.subagentLimit.roundToInt() == n
                        FilterChip(
                            selected = selected,
                            onClick = { state.updateSubagentLimit(n.toFloat()) },
                            label = { Text(n.toString()) },
                            shape = RoundedCornerShape(HermesRadius.md),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true, selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .semantics {
                                    contentDescription = "الحد الأقصى للوكلاء الفرعيين: $n"
                                    stateDescription = if (selected) "محدد" else "غير محدد"
                                }
                        )
                    }
                }

                IconOutlinedButton(HermesIcons.Bot, "مراقبة الوكلاء", Modifier.fillMaxWidth()) {
                    onAskAgent("اعرض حالة الوكلاء الفرعيين الآن، وأوقف أي وكيل عالق أو زائد عن الحد.")
                }
        }
        }

        Surface(
            shape = RoundedCornerShape(HermesRadius.xl),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = HermesSpacing.screen)
        ) {
            Column(
                Modifier.padding(HermesSpacing.card),
                verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
            ) {
                Text(
                    "مهمة جديدة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = newName,
                    onValueChange = {
                        nameError = false
                        newName = it
                    },
                    label = { Text("ماذا تريد أن يفعل Hermes؟") },
                    leadingIcon = {
                        HermesIcon(HermesIcons.Add, null, modifier = Modifier.size(22.dp))
                    },
                    isError = nameError,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(HermesRadius.md),
                    singleLine = true
                )

                if (nameError) {
                    Text(
                        "اكتب وصفاً قصيراً للمهمة أولاً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(start = HermesSpacing.sm)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    scheduleOptions.forEach { option ->
                        val selected = newSchedule == option
                        FilterChip(
                            selected = selected,
                            onClick = { newSchedule = option },
                            label = { Text(option) },
                            shape = RoundedCornerShape(HermesRadius.md),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true, selected = selected,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .semantics {
                                    contentDescription = "جدولة: $option"
                                    stateDescription = if (selected) "محدد" else "غير محدد"
                                }
                        )
                    }
                }

                PrimaryAction("إضافة مهمة", Modifier.fillMaxWidth()) {
                    val cleanName = newName.filter { !it.isISOControl() }.trim()
                    if (cleanName.isBlank()) {
                        nameError = true
                    } else {
                        nameError = false
                        val nextId = (state.cronTasks.maxOfOrNull { it.id } ?: 0) + 1
                        state.cronTasks.add(
                            CronTask(nextId, cleanName, newSchedule, true, "لم يعمل بعد")
                        )
                        state.cronAdd(cleanName, newSchedule)
                        newName = ""
                    }
                }
            }
        }
    }
    }

    pendingDelete?.let { task ->
        ConfirmDialog(
            title = "حذف المهمة؟",
            text = "«${task.name}» ستُحذف من جدولة Hermes نهائياً. لا يمكن التراجع بعد الحذف.",
            confirmLabel = "حذف",
            onConfirm = {
                val index = state.cronTasks.indexOfFirst {
                    if (task.hermesId.isNotBlank()) it.hermesId == task.hermesId else it.id == task.id
                }
                if (index >= 0) {
                    state.cronAction(state.cronTasks[index], "delete")
                    state.cronTasks.removeAt(index)
                }
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
fun SkillsScreen(state: HermesUiState, onAskAgent: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var sessionQuery by remember { mutableStateOf("") }
    val filtered = state.skills.filter {
        query.isBlank() ||
            it.name.contains(query, true) ||
            it.description.contains(query)
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.xl)
    ) {

        Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
            SearchField(
                value = query,
                onValueChange = { query = it },
                label = "ابحث في المهارات",
                clearDescription = "مسح بحث المهارات"
            )
            when {
                state.skills.isEmpty() -> EmptyState(
                    HermesIcons.Skills,
                    "لا مهارات بعد",
                    "يضيفها الوكيل تلقائياً أثناء عمله، أو ثبّتها من المتجر بالأسفل."
                )
                filtered.isEmpty() -> EmptyState(
                    HermesIcons.Skills,
                    "لا نتائج لـ«$query»",
                    "جرّب كلمة أخرى أو امسح البحث.",
                    "مسح البحث"
                ) { query = "" }
            }
            filtered.forEach { skill ->
                IconToggleRow(
                    HermesIcons.Plugin,
                    "أيقونة مهارة",
                    skill.name,
                    skill.description,
                    skill.enabled
                ) { checked ->
                    val index = state.skills.indexOfFirst {
                        if (skill.dirPath.isNotEmpty()) it.dirPath == skill.dirPath
                        else it.name == skill.name
                    }
                    if (index >= 0) state.toggleSkill(index, checked)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(
                    HermesIcons.Download,
                    "متجر المهارات",
                    Modifier.weight(1f)
                ) {
                    onAskAgent("اعرض لي Skills Hub بأفضل المهارات المتاحة، وثبّت ما تقترحه بعد موافقتي.")
                }
                IconOutlinedButton(
                    HermesIcons.Add,
                    "مهارة جديدة",
                    Modifier.weight(1f)
                ) {
                    onAskAgent("أنشئ مهارة جديدة تلخص سير عملي المتكرر، واحفظها في ~/.hermes/skills.")
                }
            }
        }

        PlainSection("الذاكرة") {
            MemoryField(
                icon = HermesIcons.Memory,
                label = "ملاحظات الوكيل",
                file = "MEMORY.md",
                hint = "اكتب ما تريد أن يتذكره الوكيل بين المحادثات…",
                value = state.memoryText,
                onValueChange = { state.memoryText = it }
            )
            MemoryField(
                icon = HermesIcons.Info,
                label = "ملفك وتفضيلاتك",
                file = "USER.md",
                hint = "تفضيلاتك: اللغة، الأسلوب، سياق عملك…",
                value = state.userText,
                onValueChange = { state.userText = it }
            )
            val memoryStatus = when {
                state.memorySaving -> "جارٍ حفظ الذاكرة…"
                state.memoryError != null -> "فشل الحفظ: ${state.memoryError}"
                state.memoryDirty -> "توجد تغييرات غير محفوظة."
                state.memorySaved -> "✓ تم حفظ الذاكرة."
                else -> null
            }
            val saveLabel = when {
                state.memorySaving -> "جارٍ حفظ الذاكرة…"
                state.memoryError != null -> "إعادة حفظ الذاكرة"
                state.memoryDirty -> "حفظ الذاكرة (تغييرات غير محفوظة)"
                else -> "حفظ الذاكرة"
            }
            PrimaryAction(saveLabel, Modifier.fillMaxWidth()) { state.saveMemory() }
            if (memoryStatus != null) {
                Text(
                    memoryStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        state.memoryError != null -> MaterialTheme.colorScheme.error
                        state.memorySaving -> MaterialTheme.colorScheme.onSurfaceVariant
                        state.memoryDirty -> MaterialTheme.colorScheme.primary
                        state.memorySaved -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(start = HermesSpacing.sm)
                        .semantics { contentDescription = memoryStatus }
                )
            }
        }

        PlainSection("بحث الجلسات") {
            SearchField(
                value = sessionQuery,
                onValueChange = { sessionQuery = it },
                label = "ابحث في جلسات سابقة",
                clearDescription = "مسح بحث الجلسات"
            )
            PrimaryAction("اسأل Hermes عن الجلسات", Modifier.fillMaxWidth()) {
                val q = sessionQuery.trim()
                if (q.isNotEmpty()) {
                    onAskAgent("ابحث في جلساتي السابقة عن: $q — واعرض لي ملخص أهم النتائج مع تواريخها.")
                    sessionQuery = ""
                } else {
                    onAskAgent("اعرض لي آخر الجلسات السابقة وملخصاً قصيراً لكل منها.")
                }
            }
        }
    }
}

@Composable
private fun MemoryField(
    icon: Int,
    label: String,
    file: String,
    hint: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(HermesSpacing.xs)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            HermesIcon(
                icon,
                null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "$label · $file",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(hint, style = MaterialTheme.typography.bodyMedium) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(HermesRadius.md),
            textStyle = MaterialTheme.typography.bodyMedium,
            minLines = 1,
            maxLines = 8
        )
    }
}

@Composable
internal fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    clearDescription: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = {
            HermesIcon(HermesIcons.Search, null, modifier = Modifier.size(22.dp))
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                HermesIconButton(
                    icon = HermesIcons.Close,
                    contentDescription = clearDescription,
                    onClick = { onValueChange("") },
                    containerColor = Color.Transparent
                )
            }
        },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(HermesRadius.md),
        singleLine = true
    )
}

@Composable
fun GatewaysScreen(state: HermesUiState, onAskAgent: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {

        PlainSection("حالة Gateway") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = HermesIconSize.touchTarget),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusDot(state.gatewayState)
                Spacer(Modifier.width(10.dp))
                Text("Gateway", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                StatusChip(state.gatewayState)
            }

            PrimaryAction(
                if (state.gatewayState == RunState.RUNNING) "إيقاف Gateway" else "تشغيل Gateway",
                Modifier.fillMaxWidth()
            ) { state.toggleGateway() }
        }

        PlainSection("المنصات") {
            Text(
                "لإعداد منصة اطلبها من الوكيل، ثم أعد تشغيل Gateway لتظهر مفعّلة.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            state.gateways.forEach { platform ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(HermesRadius.md))
                        .semantics {
                            contentDescription = "منصة ${platform.name}، ${platform.tag}"
                            stateDescription = if (platform.enabled) "مفعّلة" else "معطّلة"
                        }
                        .padding(horizontal = HermesSpacing.sm, vertical = HermesSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
                ) {
                    RowIconBox(HermesIcons.Gateways, null)
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(platform.name, style = MaterialTheme.typography.bodyLarge)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                platform.tag,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = platform.enabled,
                        onCheckedChange = null,
                        enabled = false,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedBorderColor = Color.Transparent,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }
            }

            IconOutlinedButton(
                HermesIcons.Gateways,
                "إعداد منصة عبر الوكيل",
                Modifier.fillMaxWidth()
            ) {
                onAskAgent("ساعدني خطوة بخطوة في إعداد بوابة Telegram وربطها بـ Gateway، ثم أعد تشغيله.")
            }
        }

        PlainSection("أدوات إضافية (MCP)") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(
                    HermesIcons.Webhook,
                    "إضافة MCP",
                    Modifier.weight(1f)
                ) {
                    onAskAgent("أضف خادم MCP مناسباً لأعمالي (ملفات وويب)، واطلب موافقتي قبل أي اتصال.")
                }
                IconOutlinedButton(
                    HermesIcons.HealthCheck,
                    "اختبار MCP",
                    Modifier.weight(1f)
                ) {
                    onAskAgent("اختبر خوادم MCP المسجلة وأبلغني بالنتيجة وأصلح أي خادم فاشل.")
                }
            }
        }
    }
}