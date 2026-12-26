package com.hermes.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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

/** «المزيد» = لوحة حالة النظام فقط (بلا تكرار لروابط الدرج/الشريط). */
@Composable
fun MoreScreen(state: HermesUiState, onNavigate: (HermesRoute) -> Unit) {
    HermesScreen(state) { dest -> onNavigate(dest.toRoute()) }
}

private fun Destination.toRoute(): HermesRoute = when (this) {
    Destination.HERMES -> HermesRoute.CHAT // المحادثة الرئيسية، لا «المزيد»
    Destination.TERMINAL -> HermesRoute.TERMINAL
    Destination.PREVIEW -> HermesRoute.PREVIEW
    Destination.TASKS -> HermesRoute.TASKS
    Destination.MORE -> HermesRoute.MORE
    Destination.PROVIDERS -> HermesRoute.PROVIDERS
    Destination.SKILLS -> HermesRoute.SKILLS
    Destination.GATEWAYS -> HermesRoute.GATEWAYS
    Destination.SETTINGS -> HermesRoute.SETTINGS
}

/** مهام Cron والعمليات والوكلاء الفرعيون. */
@Composable
fun TasksScreen(state: HermesUiState) {
    var newName by remember { mutableStateOf("") }
    var newSchedule by remember { mutableStateOf("كل يوم 09:00") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("مهام وعمليات", "Cron يعمل ما دامت البوابة والخدمة حيتين، مع إشعار عند الاكتمال.")

        SectionCard("مهام مجدولة (Cron)", "بلغة طبيعية أو تعبير Cron، وتسليم محلي أو لمنصة مراسلة.") {
            if (state.cronTasks.isEmpty()) {
                EmptyState(HermesIcons.Cron, "لا مهام بعد", "أضف أول مهمة من النموذج بالأسفل.")
            }
            state.cronTasks.forEach { task ->
                // (3) لا index ملتقط: نبحث بالمعرّف وقت الحدث ونستخدم النسخة الحالية.
                fun currentIndex(): Int = state.cronTasks.indexOfFirst {
                    if (task.hermesId.isNotBlank()) it.hermesId == task.hermesId
                    else it.id == task.id
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconToggleRow(
                        HermesIcons.Cron, "أيقونة مهمة مجدولة",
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
                            val index = currentIndex()
                            if (index >= 0) {
                                state.cronAction(state.cronTasks[index], "delete")
                                state.cronTasks.removeAt(index)
                            }
                        }
                    }
                }
            }
            OutlinedTextField(
                value = newName, onValueChange = { newName = it },
                label = { Text("اسم مهمة جديدة") },
                leadingIcon = {
                    HermesIcon(
                        HermesIcons.Add,
                        contentDescription = "أيقونة إضافة مهمة",
                        modifier = Modifier.size(22.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(HermesRadius.md),
                singleLine = true
            )
            ChipRow(listOf("كل يوم 09:00", "كل ساعة", "كل اثنين 10:00", "كل 30 دقيقة"), newSchedule) {
                newSchedule = it
            }
            PrimaryAction("إضافة مهمة", Modifier.fillMaxWidth()) {
                // (2) إزالة محارف التحكم/الأسطر قبل أي بناء أمر shell في UiState
                // (الاقتباس الأحادي shq نفسه يلزم في UiState.cronAdd/cronAction).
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
                Row(
                    Modifier.fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusDot(if (proc.running) RunState.RUNNING else RunState.STOPPED)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(proc.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            proc.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconOutlinedButton(
                        if (proc.running) HermesIcons.Stop else HermesIcons.Play,
                        if (proc.running) "إيقاف" else "تشغيل"
                    ) { state.toggleProcess(index) }
                }
            }
        }

        SectionCard("وكلاء فرعيون (Subagents)", "حد متزامن مخفّض يناسب ذاكرة الهاتف وحرارته.") {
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
            Slider(
                value = state.subagentLimit,
                onValueChange = { state.subagentLimit = it },
                valueRange = 1f..6f,
                steps = 4,
                modifier = Modifier.heightIn(min = HermesIconSize.touchTarget)
                    .semantics {
                        contentDescription =
                            "الحد الأقصى للوكلاء الفرعيين المتزامنين: ${state.subagentLimit.roundToInt()}"
                    }
            )
            IconOutlinedButton(HermesIcons.Bot, "مراقبة الوكلاء") {
                state.banner = "مراقبة وإيقاف الوكلاء الفرعيين تُربط بـ Gateway."
            }
        }
    }
}

/** المهارات والذاكرة وبحث الجلسات. */
@Composable
fun SkillsScreen(state: HermesUiState) {
    var query by remember { mutableStateOf("") }
    var sessionQuery by remember { mutableStateOf("") }
    val filtered = state.skills.filter {
        query.isBlank() || it.name.contains(query, true) || it.description.contains(query)
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("المهارات والذاكرة", "Hermes يتعلم مهارات من عمله ويتذكر تفضيلاتك عبر الجلسات.")

        SectionCard("المهارات", "كتالوج مدمج + Hub + إنشاء ذاتي مع Curator.") {
            SearchField(
                value = query,
                onValueChange = { query = it },
                label = "ابحث في المهارات",
                clearDescription = "مسح بحث المهارات"
            )
            if (filtered.isEmpty()) {
                EmptyState(
                    HermesIcons.Skills, "لا نتائج",
                    "جرّب كلمة أخرى أو امسح البحث.", "مسح البحث"
                ) { query = "" }
            }
            filtered.forEach { skill ->
                IconToggleRow(
                    HermesIcons.Plugin, "أيقونة مهارة",
                    skill.name, skill.description, skill.enabled
                ) { checked ->
                    // (3) بحث بـdirPath وقت الحدث (الاسم احتياطاً للمهارات بلا مجلد).
                    val index = state.skills.indexOfFirst {
                        if (skill.dirPath.isNotEmpty()) it.dirPath == skill.dirPath
                        else it.name == skill.name
                    }
                    if (index >= 0) state.toggleSkill(index, checked)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(HermesIcons.Download, "فتح Hub", Modifier.weight(1f)) {
                    state.banner =
                        "اطلب من Hermes في المحادثة الرئيسية عرض Skills Hub وتثبيت ما تريد."
                }
                IconOutlinedButton(HermesIcons.Add, "مهارة جديدة", Modifier.weight(1f)) {
                    state.banner =
                        "اطلب من Hermes في المحادثة إنشاء Skill، أو أضف مجلداً في ~/.hermes/skills"
                }
            }
        }

        SectionCard("الذاكرة", "ملفا MEMORY وUSER يُحقنان في كل جلسة.") {
            OutlinedTextField(
                value = state.memoryText, onValueChange = { state.memoryText = it },
                label = { Text("MEMORY.md") },
                leadingIcon = {
                    HermesIcon(
                        HermesIcons.Memory,
                        contentDescription = "أيقونة ذاكرة Hermes",
                        modifier = Modifier.size(22.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(HermesRadius.md),
                minLines = 3
            )
            OutlinedTextField(
                value = state.userText, onValueChange = { state.userText = it },
                label = { Text("USER.md") },
                leadingIcon = {
                    HermesIcon(
                        HermesIcons.Bot,
                        contentDescription = "أيقونة ملف المستخدم",
                        modifier = Modifier.size(22.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(HermesRadius.md),
                minLines = 3
            )
            PrimaryAction("حفظ الذاكرة", Modifier.fillMaxWidth()) {
                state.saveMemory()
            }
        }

        SectionCard("بحث الجلسات", "بحث نصي كامل FTS5 في محادثات سابقة واستئنافها.") {
            SearchField(
                value = sessionQuery,
                onValueChange = { sessionQuery = it },
                label = "ابحث في جلسات سابقة",
                clearDescription = "مسح بحث الجلسات"
            )
            if (sessionQuery.isBlank()) {
                EmptyState(
                    HermesIcons.History, "لا جلسات معروضة",
                    "اكتب كلمة للبحث في تاريخ Hermes."
                )
            } else {
                EmptyState(
                    HermesIcons.Search, "لا نتائج محلية بعد",
                    "البحث الحقيقي يعمل بعد تثبيت Hermes وتراكم الجلسات."
                )
            }
        }
    }
}

/** حقل بحث بأيقونة بحث حقيقية وزر مسح 48dp بوصف عربي. */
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
            HermesIcon(
                HermesIcons.Search,
                contentDescription = "أيقونة بحث",
                modifier = Modifier.size(22.dp)
            )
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

/** بوابات المراسلة وAPI المحلي. */
@Composable
fun GatewaysScreen(state: HermesUiState) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("بوابات مراسلة", "عملية Gateway واحدة تخدم كل المنصات، والذاكرة واحدة أينما كلمته.")
        SectionCard(
            "حالة Gateway",
            "يعمل داخل Ubuntu وتحرسه خدمة الخلفية؛ بدونه تتوقف Cron والمراسلة."
        ) {
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = HermesIconSize.touchTarget),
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
        SectionCard("المنصات", "«بعيد» يعني حساباً/خدمة خارجية، و«مشروط» يحتاج إعداداً إضافياً.") {
            // (14) عرض فقط: الحالة الحقيقية من إعدادات Gateway؛ لا مفاتيح وهمية.
            Text(
                "الحالة المعروضة من تهيئة Gateway الحقيقية. لإعداد منصة اطلب من Hermes " +
                    "في المحادثة تهيئتها، ثم أعد تشغيل Gateway من الأعلى لتظهر هنا مفعّلة.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.gateways.forEach { platform ->
                Row(
                    Modifier.fillMaxWidth()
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
                    RowIconBox(HermesIcons.Gateways, "أيقونة بوابة مراسلة")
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
                        onCheckedChange = null, // عرض فقط — الحالة من Gateway الحقيقي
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
        }
        SectionCard("MCP وPlugins", "خوادم أدوات محلية stdio أو بعيدة HTTP/OAuth بموافقتك.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(HermesIcons.Webhook, "إضافة MCP", Modifier.weight(1f)) {
                    state.banner =
                        "اطلب من Hermes في المحادثة إضافة خادم MCP؛ سيطلب موافقتك قبل أي اتصال."
                }
                IconOutlinedButton(HermesIcons.HealthCheck, "اختبار MCP", Modifier.weight(1f)) {
                    state.banner =
                        "اطلب من Hermes في المحادثة اختبار خوادم MCP وعرض النتيجة هنا."
                }
            }
        }
    }
}
