package com.hermes.android.ui

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.text.input.VisualTransformation

import androidx.compose.ui.text.input.PasswordVisualTransformation

import androidx.compose.ui.text.input.KeyboardType

import androidx.compose.runtime.mutableStateMapOf

import androidx.compose.material3.TextButton

import androidx.compose.material3.AlertDialog

import androidx.compose.foundation.text.KeyboardOptions

import androidx.compose.foundation.clickable

import androidx.compose.animation.shrinkVertically

import androidx.compose.animation.expandVertically

import androidx.compose.animation.AnimatedVisibility

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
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
internal fun PlainSection(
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

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HermesSpacing.screen)
            .padding(top = HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
            Text(
                "الجدولة بتوقيت الجهاز: ${java.util.TimeZone.getDefault().id}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                Text(
                    state.subagentConfigSource,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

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

                IconOutlinedButton(HermesIcons.AgentMonitor, "مراقبة الوكلاء", Modifier.fillMaxWidth()) {
                    onAskAgent("اعرض حالة الوكلاء الفرعيين الآن، وأوقف أي وكيل عالق أو زائد عن الحد.")
                }
        }

        Spacer(Modifier.height(HermesSpacing.sm))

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

private fun gatewayIcon(id: String): Int = when (id) {
    "telegram" -> HermesIcons.Send
    "discord" -> HermesIcons.Chats
    "slack" -> HermesIcons.Chat
    "whatsapp" -> HermesIcons.Notifications
    "email" -> HermesIcons.Mail
    "matrix" -> HermesIcons.Globe
    "ntfy" -> HermesIcons.Webhook
    "signal" -> HermesIcons.Lock
    "api_server" -> HermesIcons.HealthCheck
    else -> HermesIcons.Gateways
}

@Composable
fun GatewaysScreen(state: HermesUiState, onAskAgent: (String) -> Unit) {
    var expandedId by remember { mutableStateOf<String?>(null) }
    var pendingClearSpec by remember { mutableStateOf<GatewayPlatformSpec?>(null) }
    var editingMcp by remember { mutableStateOf<McpServerItem?>(null) }
    var showMcpDialog by remember { mutableStateOf(false) }
    var pendingDeleteMcp by remember { mutableStateOf<McpServerItem?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        PlainSection("حالة Gateway") {
            Surface(
                shape = RoundedCornerShape(HermesRadius.xl),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    Modifier.padding(HermesSpacing.card),
                    verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                ) {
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
                    Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                        PrimaryAction(
                            if (state.gatewayState == RunState.RUNNING) "إيقاف Gateway" else "تشغيل Gateway",
                            Modifier.weight(1f)
                        ) { state.toggleGateway() }
                        IconOutlinedButton(
                            HermesIcons.HealthCheck,
                            "تحديث",
                            Modifier.width(120.dp)
                        ) {
                            state.loadGatewaysAndEnv()
                            state.loadMcpServers()
                        }
                    }
                    IconOutlinedButton(
                        HermesIcons.Refresh,
                        "إعادة تشغيل Gateway بعد الحفظ",
                        Modifier.fillMaxWidth()
                    ) { state.restartGateway() }
                }
            }
        }

        state.gatewayError?.let { err ->
            Text(
                err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = HermesSpacing.xs)
            )
        }

        PlainSection("بوابات المراسلة") {
            Text(
                "أدخل التوكن أو بيانات المنصة واضغط حفظ وتفعيل؛ تُخزَّن الأسرار محلياً بصلاحية 600 في:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // مسار تقني في سطر LTR مستقل حتى لا ينعكس داخل النص العربي.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    "~/.hermes/.env",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            state.gateways.forEach { platform ->
                val spec = HermesGatewayCatalog.byId(platform.id)
                val isLocal = platform.id == "api_server"
                val expanded = expandedId == platform.id && spec != null
                val busy = state.gatewayBusyId == platform.id

                Surface(
                    shape = RoundedCornerShape(HermesRadius.xl),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 64.dp)
                                .clickable(enabled = !isLocal && spec != null) {
                                    expandedId = if (expanded) null else platform.id
                                }
                                .semantics {
                                    contentDescription = "منصة ${platform.name}، ${platform.tag}"
                                    stateDescription = if (platform.enabled) "مفعّلة" else "معطّلة"
                                }
                                .padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
                        ) {
                            if (hasServiceIcon(platform.id)) {
                                ServiceIcon(platform.id, platform.name)
                            } else {
                                RowIconBox(gatewayIcon(platform.id), platform.name)
                            }
                            Column(
                                Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(platform.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    GatewayBadge(platform.tag, active = false)
                                    if (!isLocal) {
                                        GatewayBadge(
                                            if (platform.configured) "مُعدَّة" else "غير مُعدَّة",
                                            active = platform.configured
                                        )
                                    }
                                }
                            }
                            Switch(
                                checked = platform.enabled,
                                onCheckedChange = if (isLocal) null else { checked ->
                                    if (checked && !platform.configured) {
                                        expandedId = platform.id
                                    } else {
                                        state.toggleGatewayPlatform(platform, checked)
                                    }
                                },
                                enabled = !isLocal && !busy,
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

                        AnimatedVisibility(
                            visible = expanded && spec != null,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            if (spec != null) {
                                GatewayConfigForm(
                                    spec = spec,
                                    platform = platform,
                                    initialValues = state.gatewayEnvValues,
                                    busy = busy,
                                    onSave = { values, enable ->
                                        state.saveGatewayConfig(spec, values, enable)
                                    },
                                    onRequestClear = { pendingClearSpec = spec }
                                )
                            }
                        }
                    }
                }
            }
        }

        PlainSection("خوادم MCP") {
            state.mcpError?.let { err ->
                Text(
                    err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (state.mcpServers.isEmpty()) {
                EmptyState(
                    HermesIcons.Webhook,
                    "لا خوادم MCP مضافة",
                    "أضف خادماً محلياً (stdio) أو بعيداً (HTTP) من الواجهة مباشرة."
                )
            } else {
                state.mcpServers.forEach { server ->
                    McpServerCard(
                        server = server,
                        busy = state.mcpBusy,
                        onToggle = { enabled -> state.toggleMcpServer(server.name, enabled) },
                        onTest = { state.testMcpServer(server.name) },
                        onEdit = {
                            editingMcp = server
                            showMcpDialog = true
                        },
                        onDelete = { pendingDeleteMcp = server }
                    )
                }
            }

            PrimaryAction(
                "إضافة خادم MCP",
                Modifier.fillMaxWidth(),
                enabled = !state.mcpBusy
            ) {
                editingMcp = null
                showMcpDialog = true
            }
        }
    }

    pendingClearSpec?.let { spec ->
        ConfirmDialog(
            title = "مسح بيانات ${spec.displayName}؟",
            text = "ستُحذف مفاتيح المنصة من \u2066~/.hermes/.env\u2069 وتُعطَّل في config.yaml. لن تتأثر بقية المنصات أو مفاتيح المزوّدين.",
            confirmLabel = "مسح",
            onConfirm = {
                state.clearGatewayConfig(spec)
                pendingClearSpec = null
            },
            onDismiss = { pendingClearSpec = null }
        )
    }

    pendingDeleteMcp?.let { server ->
        ConfirmDialog(
            title = "حذف خادم MCP؟",
            text = "سيُزال «${server.name}» من إعدادات ~/.hermes/config.yaml نهائياً.",
            confirmLabel = "حذف",
            onConfirm = {
                state.deleteMcpServer(server.name)
                pendingDeleteMcp = null
            },
            onDismiss = { pendingDeleteMcp = null }
        )
    }

    if (showMcpDialog) {
        McpEditorDialog(
            initial = editingMcp,
            onDismiss = {
                showMcpDialog = false
                editingMcp = null
            },
            onSave = { item, origName ->
                state.saveMcpServer(item, origName)
                showMcpDialog = false
                editingMcp = null
            }
        )
    }
}

@Composable
internal fun GatewayBadge(label: String, active: Boolean) {
    val bg = if (active) {
        MaterialTheme.semanticColors.success.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val fg = if (active) {
        MaterialTheme.semanticColors.success
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelMedium,
            color = fg
        )
    }
}

@Composable
private fun GatewayConfigForm(
    spec: GatewayPlatformSpec,
    platform: GatewayPlatform,
    initialValues: Map<String, String>,
    busy: Boolean,
    onSave: (Map<String, String>, Boolean) -> Unit,
    onRequestClear: () -> Unit
) {
    val draft = remember(spec.id) {
        mutableStateMapOf<String, String>().apply {
            spec.fields.forEach { put(it.envKey, initialValues[it.envKey].orEmpty()) }
        }
    }
    val visibleSecrets = remember(spec.id) { mutableStateMapOf<String, Boolean>() }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = HermesSpacing.md, end = HermesSpacing.md, bottom = HermesSpacing.md),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        if (spec.noteAr.isNotBlank()) {
            Text(
                spec.noteAr,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        spec.fields.forEach { field ->
            val isVisible = visibleSecrets[field.envKey] == true
            val mask = field.secret && !isVisible
            OutlinedTextField(
                value = draft[field.envKey].orEmpty(),
                onValueChange = { draft[field.envKey] = it },
                label = {
                    Text(if (field.required) field.labelAr else "${field.labelAr}")
                },
                placeholder = if (field.placeholder.isNotBlank()) {
                    { Text(field.placeholder, style = MaterialTheme.typography.bodySmall) }
                } else null,
                visualTransformation = if (mask) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (field.secret) KeyboardType.Password else KeyboardType.Text
                ),
                trailingIcon = if (field.secret) {
                    {
                        TextButton(onClick = { visibleSecrets[field.envKey] = !isVisible }) {
                            Text(
                                if (isVisible) "إخفاء" else "إظهار",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(HermesRadius.md),
                modifier = Modifier.fillMaxWidth()
            )
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    field.envKey,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
            PrimaryAction(
                if (busy) "جارٍ الحفظ…" else "حفظ وتفعيل",
                Modifier.weight(1f),
                enabled = !busy
            ) { onSave(draft.toMap(), true) }
            IconOutlinedButton(
                HermesIcons.Add,
                "حفظ فقط",
                Modifier.weight(1f)
            ) {
                if (!busy) onSave(draft.toMap(), false)
            }
        }

        if (platform.configured) {
            IconOutlinedButton(
                HermesIcons.Delete,
                "مسح بيانات ${spec.displayName}",
                Modifier.fillMaxWidth()
            ) { if (!busy) onRequestClear() }
        }
    }
}

@Composable
private fun McpServerCard(
    server: McpServerItem,
    busy: Boolean,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(HermesRadius.xl),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(HermesSpacing.card),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
            ) {
                RowIconBox(
                    if (server.transport == "http") HermesIcons.Webhook else HermesIcons.Plugin,
                    server.name
                )
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(server.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    val summary = if (server.transport == "http") {
                        server.url
                    } else {
                        (listOf(server.command) + server.args).filter { it.isNotBlank() }.joinToString(" ")
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            summary.ifBlank { "—" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GatewayBadge(server.transport.uppercase(), active = false)
                        server.lastTestOk?.let { ok ->
                            GatewayBadge(if (ok) "اتصال ناجح" else "فشل الاختبار", active = ok)
                        }
                    }
                }
                Switch(
                    checked = server.enabled,
                    onCheckedChange = onToggle,
                    enabled = !busy,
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

            if (server.lastTestOutput.isNotBlank()) {
                Text(
                    server.lastTestOutput,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (server.lastTestOk == true) {
                        MaterialTheme.semanticColors.success
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(HermesIcons.HealthCheck, "اختبار", Modifier.weight(1f)) {
                    if (!busy) onTest()
                }
                IconOutlinedButton(HermesIcons.Workflow, "تحرير", Modifier.weight(1f)) {
                    if (!busy) onEdit()
                }
                IconOutlinedButton(HermesIcons.Delete, "حذف", Modifier.weight(1f)) {
                    if (!busy) onDelete()
                }
            }
        }
    }
}

@Composable
private fun McpEditorDialog(
    initial: McpServerItem?,
    onDismiss: () -> Unit,
    onSave: (McpServerItem, String?) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var transport by remember { mutableStateOf(initial?.transport ?: "stdio") }
    var command by remember { mutableStateOf(initial?.command.orEmpty()) }
    var argsText by remember { mutableStateOf(initial?.args?.joinToString("\n").orEmpty()) }
    var url by remember { mutableStateOf(initial?.url.orEmpty()) }
    var envText by remember {
        mutableStateOf(
            initial?.env?.entries?.joinToString("\n") { "${it.key}=${it.value}" }.orEmpty()
        )
    }
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(HermesRadius.xl),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                if (initial == null) "إضافة خادم MCP" else "تحرير ${initial.name}",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
            ) {
                if (initial == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                name = "filesystem"
                                transport = "stdio"
                                command = "npx"
                                argsText = "@modelcontextprotocol/server-filesystem\n/root/projects"
                            },
                            label = { Text("قالب ملفات") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                name = "git"
                                transport = "stdio"
                                command = "python3"
                                argsText = "-m\nmcp_server_git\n--repository\n/root/projects"
                            },
                            label = { Text("قالب Git") }
                        )
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorText = null },
                    label = { Text("اسم الخادم") },
                    placeholder = { Text("filesystem") },
                    singleLine = true,
                    shape = RoundedCornerShape(HermesRadius.md),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("stdio" to "محلي stdio", "http" to "رابط HTTP").forEach { (id, label) ->
                        FilterChip(
                            selected = transport == id,
                            onClick = { transport = id },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }

                if (transport == "http") {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it; errorText = null },
                        label = { Text("رابط الخادم") },
                        placeholder = { Text("http://127.0.0.1:9000/mcp") },
                        singleLine = true,
                        shape = RoundedCornerShape(HermesRadius.md),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = command,
                        onValueChange = { command = it; errorText = null },
                        label = { Text("أمر التشغيل") },
                        placeholder = { Text("npx") },
                        singleLine = true,
                        shape = RoundedCornerShape(HermesRadius.md),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = argsText,
                        onValueChange = { argsText = it },
                        label = { Text("المعاملات (معامل في كل سطر)") },
                        placeholder = { Text("@modelcontextprotocol/server-filesystem\n/root/projects") },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(HermesRadius.md),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = envText,
                    onValueChange = { envText = it },
                    label = { Text("متغيرات البيئة (KEY=VALUE)") },
                    placeholder = { Text("API_TOKEN=...") },
                    minLines = 1,
                    maxLines = 4,
                    shape = RoundedCornerShape(HermesRadius.md),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("مفعّل", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                errorText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cleanName = name.trim()
                if (cleanName.isEmpty()) {
                    errorText = "أدخل اسم الخادم."
                    return@TextButton
                }
                if (transport == "http" && url.isBlank()) {
                    errorText = "أدخل رابط الخادم."
                    return@TextButton
                }
                if (transport != "http" && command.isBlank()) {
                    errorText = "أدخل أمر التشغيل."
                    return@TextButton
                }
                val args = argsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                val env = envText.lines().mapNotNull { line ->
                    val idx = line.indexOf('=')
                    if (idx <= 0) null
                    else line.substring(0, idx).trim() to line.substring(idx + 1)
                }.toMap()
                onSave(
                    McpServerItem(
                        name = cleanName,
                        transport = transport,
                        command = command.trim(),
                        args = args,
                        url = url.trim(),
                        env = env,
                        enabled = enabled
                    ),
                    initial?.name
                )
            }) {
                Text("حفظ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
