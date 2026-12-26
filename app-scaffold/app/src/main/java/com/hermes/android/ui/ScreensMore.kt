// ===== app/src/main/java/com/hermes/android/ui/ScreensMore.kt =====
package com.hermes.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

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

@Composable
fun TasksScreen(state: HermesUiState, onAskAgent: (String) -> Unit) {
    var newName by remember { mutableStateOf("") }
    var newSchedule by remember { mutableStateOf("كل يوم 09:00") }
    var pendingDelete by remember { mutableStateOf<CronTask?>(null) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("مهام وعمليات", "Cron يعمل ما دامت البوابة والخدمة حيتين، مع إشعار عند الاكتمال.")
        SectionCard("مهام مجدولة (Cron)", "بلغة طبيعية أو تعبير Cron، وتسليم محلي أو لمنصة مراسلة.") {
            if (state.cronTasks.isEmpty()) {
                EmptyState(HermesIcons.Cron, "لا مهام بعد", "أضف أول مهمة من النموذج بالأسفل.")
            }
            state.cronTasks.forEach { task ->
                fun currentIndex(): Int = state.cronTasks.indexOfFirst {
                    if (task.hermesId.isNotBlank()) it.hermesId == task.hermesId else it.id == task.id
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconToggleRow(
                        HermesIcons.Cron, "أيقونة مهمة مجدولة",
                        task.name, "${task.schedule} — آخر تشغيل: ${task.lastRun}",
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
                        IconOutlinedButton(HermesIcons.Delete, "حذف") { pendingDelete = task }
                    }
                }
            }
            OutlinedTextField(
                value = newName, onValueChange = { newName = it },
                label = { Text("اسم مهمة جديدة") },
                leadingIcon = { HermesIcon(HermesIcons.Add, null, modifier = Modifier.size(22.dp)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(HermesRadius.md),
                singleLine = true
            )
            ChipRow(listOf("كل يوم 09:00", "كل ساعة", "كل اثنين 10:00", "كل 30 دقيقة"), newSchedule) { newSchedule = it }
            PrimaryAction("إضافة مهمة", Modifier.fillMaxWidth(), enabled = newName.isNotBlank()) {
                val cleanName = newName.filter { !it.isISOControl() }.trim()
                if (cleanName.isNotBlank()) {
                    val nextId = (state.cronTasks.maxOfOrNull { it.id } ?: 0) + 1
                    state.cronTasks.add(CronTask(nextId, cleanName, newSchedule, true, "لم يعمل بعد"))
                    state.cronAdd(cleanName, newSchedule)
                    newName = ""
                }
            }
        }
        SectionCard("عمليات Ubuntu", "المشرف يبقي عدد العمليات تحت حد قتل أندرويد للعمليات الفرعية.") {
            state.processes.forEachIndexed { index, proc ->
                Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(if (proc.running) RunState.RUNNING else RunState.STOPPED)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(proc.name, style = MaterialTheme.typography.bodyLarge)
                        Text(proc.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconOutlinedButton(
                        if (proc.running) HermesIcons.Stop else HermesIcons.Play,
                        if (proc.running) "إيقاف" else "تشغيل"
                    ) {
                        // إيقاف الطرفية يوقف فعلاً — كان الزر يعيد التشغيل فقط.
                        if (index == 2 && proc.running) state.stopTerminal()
                        else state.toggleProcess(index)
                    }
                }
            }
        }
        SectionCard("وكلاء فرعيون (Subagents)", "الحد يُرسل مع كل طلب فيُطبّقه الوكيل فعلياً، ويُحفظ للاستخدام القادم.") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
            ) {
                RowIconBox(HermesIcons.Workflow, "أيقونة الوكلاء الفرعيين")
                Text("الحد الأقصى المتزامن: ${state.subagentLimit.roundToInt()}", style = MaterialTheme.typography.bodyLarge)
            }
            Slider(
                value = state.subagentLimit,
                onValueChange = { state.updateSubagentLimit(it) },
                valueRange = 1f..6f,
                steps = 4,
                modifier = Modifier.heightIn(min = HermesIconSize.touchTarget).semantics {
                    contentDescription = "الحد الأقصى للوكلاء الفرعيين المتزامنين: ${state.subagentLimit.roundToInt()}"
                }
            )
            IconOutlinedButton(HermesIcons.Bot, "مراقبة الوكلاء") {
                onAskAgent("اعرض حالة الوكلاء الفرعيين الآن، وأوقف أي وكيل عالق أو زائد عن الحد.")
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
        query.isBlank() || it.name.contains(query, true) || it.description.contains(query)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("المهارات والذاكرة", "Hermes يتعلم مهارات من عمله ويتذكر تفضيلاتك عبر الجلسات.")
        SectionCard("المهارات", "كتالوج مدمج + Hub + إنشاء ذاتي مع Curator.") {
            SearchField(value = query, onValueChange = { query = it }, label = "ابحث في المهارات", clearDescription = "مسح بحث المهارات")
            if (filtered.isEmpty()) {
                EmptyState(HermesIcons.Skills, "لا نتائج", "جرّب كلمة أخرى أو امسح البحث.", "مسح البحث") { query = "" }
            }
            filtered.forEach { skill ->
                IconToggleRow(
                    HermesIcons.Plugin, "أيقونة مهارة",
                    skill.name, skill.description, skill.enabled
                ) { checked ->
                    val index = state.skills.indexOfFirst {
                        if (skill.dirPath.isNotEmpty()) it.dirPath == skill.dirPath else it.name == skill.name
                    }
                    if (index >= 0) state.toggleSkill(index, checked)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(HermesIcons.Download, "فتح Hub", Modifier.weight(1f)) {
                    onAskAgent("اعرض لي Skills Hub بأفضل المهارات المتاحة، وثبّت ما تقترحه بعد موافقتي.")
                }
                IconOutlinedButton(HermesIcons.Add, "مهارة جديدة", Modifier.weight(1f)) {
                    onAskAgent("أنشئ مهارة جديدة تلخص سير عملي المتكرر، واحفظها في ~/.hermes/skills.")
                }
            }
        }
        SectionCard("الذاكرة", "ملفا MEMORY وUSER يُحقنان في كل جلسة.") {
            OutlinedTextField(
                value = state.memoryText, onValueChange = { state.memoryText = it },
                label = { Text("MEMORY.md") },
                leadingIcon = { HermesIcon(HermesIcons.Memory, null, modifier = Modifier.size(22.dp)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(HermesRadius.md),
                minLines = 3
            )
            OutlinedTextField(
                value = state.userText, onValueChange = { state.userText = it },
                label = { Text("USER.md") },
                leadingIcon = { HermesIcon(HermesIcons.Bot, null, modifier = Modifier.size(22.dp)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(HermesRadius.md),
                minLines = 3
            )
            PrimaryAction("حفظ الذاكرة", Modifier.fillMaxWidth()) { state.saveMemory() }
        }
        SectionCard("بحث الجلسات", "الوكيل يبحث FTS5 في جلساته السابقة ويعرض النتائج في المحادثة.") {
            SearchField(value = sessionQuery, onValueChange = { sessionQuery = it }, label = "ابحث في جلسات سابقة", clearDescription = "مسح بحث الجلسات")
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
internal fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    clearDescription: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { HermesIcon(HermesIcons.Search, null, modifier = Modifier.size(22.dp)) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                HermesIconButton(
                    icon = HermesIcons.Close, contentDescription = clearDescription,
                    onClick = { onValueChange("") }, containerColor = Color.Transparent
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
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("بوابات مراسلة", "عملية Gateway واحدة تخدم كل المنصات، والذاكرة واحدة أينما كلمته.")
        SectionCard("حالة Gateway", "يعمل داخل Ubuntu وتحرسه خدمة الخلفية؛ بدونه تتوقف Cron والمراسلة.") {
            Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = HermesIconSize.touchTarget), verticalAlignment = Alignment.CenterVertically) {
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
        SectionCard("المنصات", "«بعيد» يعني حساباً/خدمة خارجية، و«مشروط» يحتاج إعداداً إضافياً.") {
            Text(
                "الحالة من تهيئة Gateway الحقيقية. لإعداد منصة اطلبها من الوكيل، ثم أعد تشغيل Gateway لتظهر مفعّلة.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.gateways.forEach { platform ->
                Row(
                    Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp)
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
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(platform.name, style = MaterialTheme.typography.bodyLarge)
                        Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(
                                platform.tag, modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = platform.enabled, onCheckedChange = null, enabled = false,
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
            IconOutlinedButton(HermesIcons.Gateways, "إعداد منصة عبر الوكيل", Modifier.fillMaxWidth()) {
                onAskAgent("ساعدني خطوة بخطوة في إعداد بوابة Telegram وربطها بـ Gateway، ثم أعد تشغيله.")
            }
        }
        SectionCard("MCP وPlugins", "خوادم أدوات محلية stdio أو بعيدة HTTP/OAuth بموافقتك.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(HermesIcons.Webhook, "إضافة MCP", Modifier.weight(1f)) {
                    onAskAgent("أضف خادم MCP مناسباً لأعمالي (ملفات وويب)، واطلب موافقتي قبل أي اتصال.")
                }
                IconOutlinedButton(HermesIcons.HealthCheck, "اختبار MCP", Modifier.weight(1f)) {
                    onAskAgent("اختبر خوادم MCP المسجلة وأبلغني بالنتيجة وأصلح أي خادم فاشل.")
                }
            }
        }
    }
}