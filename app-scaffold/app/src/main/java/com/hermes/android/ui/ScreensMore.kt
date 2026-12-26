package com.hermes.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** المزيد: مدخل كل القدرات بأزرار كبيرة وأيقونات حقيقية، لا رموز Unicode. */
@Composable
fun MoreScreen(go: (Destination) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("المزيد", "كل قدرات Hermes مرتبة بأزرار، لا أوامر نصية فقط.")
        Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            QuickAction(
                HermesIcons.Skills, "المهارات والذاكرة",
                "مهارات، MEMORY، جلسات", Modifier.weight(1f)
            ) { go(Destination.SKILLS) }
            QuickAction(
                HermesIcons.Gateways, "بوابات مراسلة",
                "Telegram وDiscord وغيرهما", Modifier.weight(1f)
            ) { go(Destination.GATEWAYS) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            QuickAction(
                HermesIcons.Providers, "المزوّدون والنماذج",
                "41 مزوّداً أصيلاً + Custom", Modifier.weight(1f)
            ) { go(Destination.PROVIDERS) }
            QuickAction(
                HermesIcons.Tasks, "مهام وعمليات",
                "Cron وsubagents وسجلات", Modifier.weight(1f)
            ) { go(Destination.TASKS) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            QuickAction(
                HermesIcons.Preview, "معاينة localhost",
                "مشاريعك على المنافذ المحلية", Modifier.weight(1f)
            ) { go(Destination.PREVIEW) }
            QuickAction(
                HermesIcons.Settings, "إعدادات وأذونات",
                "مظهر، خلفية، بطارية", Modifier.weight(1f)
            ) { go(Destination.SETTINGS) }
        }
    }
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
            state.cronTasks.forEachIndexed { index, task ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconToggleRow(
                        HermesIcons.Cron, "أيقونة مهمة مجدولة",
                        task.name,
                        "${task.schedule} — آخر تشغيل: ${task.lastRun}",
                        task.enabled
                    ) {
                        state.cronTasks[index] = task.copy(enabled = it)
                        state.cronAction(task.copy(enabled = it), "toggle")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconOutlinedButton(HermesIcons.Play, "تشغيل الآن") {
                            state.cronTasks[index] = task.copy(lastRun = "الآن")
                            state.cronAction(task, "run")
                        }
                        IconOutlinedButton(HermesIcons.Delete, "حذف") {
                            state.cronAction(task, "delete")
                            state.cronTasks.removeAt(index)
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
                if (newName.isNotBlank()) {
                    val nextId = (state.cronTasks.maxOfOrNull { it.id } ?: 0) + 1
                    state.cronTasks.add(CronTask(nextId, newName.trim(), newSchedule, true, "لم يعمل بعد"))
                    state.cronAdd(newName.trim(), newSchedule)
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
                val index = state.skills.indexOf(skill)
                IconToggleRow(
                    HermesIcons.Plugin, "أيقونة مهارة",
                    skill.name, skill.description, skill.enabled
                ) { state.toggleSkill(index, it) }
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
            state.gateways.forEachIndexed { index, platform ->
                Row(
                    Modifier.fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(RoundedCornerShape(HermesRadius.md))
                        .clickable(role = Role.Switch) {
                            val enabled = !platform.enabled
                            state.gateways[index] = platform.copy(enabled = enabled)
                            if (enabled) state.banner =
                                "تهيئة ${platform.name}: اطلب من Hermes في المحادثة إعدادها، ثم أعد تشغيل Gateway من الأعلى."
                        }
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
                        onCheckedChange = null, // الصف كله يبدّل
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

/**
 * إعدادات قائمة واحدة: المظهر مدمج فيها (لون التمييز من [header] +
 * وضع المظهر + الاتجاه في قسم واحد)، ثم الخلفية والأذونات والتخزين
 * والتحديثات والأمان، وصف الطرفية أخيراً كما في الخطة — الطرفية
 * ليست قسماً رئيسياً. لكل صف أيقونة حقيقية وهدف لمس ≥48dp.
 *
 * ملاحظة دمج: [go] جديد لتنقّل صفَّي المزوّدين والطرفية؛ يلزم تمريره
 * من HermesApp، مثال:
 * `SettingsScreen(state, go = { goFromScreen(it.toRoute()) }) { AccentPickerCard(...) }`
 * بدونه يبقى الصفان بلا تنقّل (قيمة افتراضية فارغة حتى لا ينكسر النداء الحالي).
 */
@Composable
fun SettingsScreen(
    state: HermesUiState,
    go: (Destination) -> Unit = {},
    /** الاتجاه البصري الحالي ومبدّله (حبر الليل افتراضياً). */
    direction: VisualDirection = VisualDirection.NIGHT_INK,
    onDirection: (VisualDirection) -> Unit = {},
    /** بطاقة لون التمييز من HermesApp — تُدمج داخل قسم المظهر لا فوق القائمة. */
    header: @Composable () -> Unit = {}
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("إعدادات", "المظهر والخلفية والأذونات والتخزين — كلها بأزرار واضحة.")

        // قسم مظهر واحد مدمج: الاتجاه البصري + لون التمييز + وضع
        // المظهر + اتجاه الواجهة. بطاقات الأقسام بزوايا 24dp
        // (HermesRadius.settingsCard عبر SectionCard).
        SectionCard("المظهر واللغة", "الاتجاه البصري ولون التمييز ووضع المظهر واتجاه الواجهة في مكان واحد.") {
            Text("الاتجاه البصري", style = MaterialTheme.typography.bodyLarge)
            ChipRow(
                VisualDirection.entries.map { it.label },
                direction.label
            ) { label ->
                onDirection(VisualDirection.entries.first { it.label == label })
            }
            Text(
                "«حبر الليل» هو الافتراضي؛ «ورق النهار» و«فوسفور» بديلان يُحفظ اختيارك لهما. وضع «النظام» يتبع طبيعة الاتجاه.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            header()
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
            ) {
                RowIconBox(HermesIcons.Eye, "أيقونة المظهر")
                Text("وضع المظهر", style = MaterialTheme.typography.bodyLarge)
            }
            ChipRow(ThemeMode.entries.map { it.label }, state.themeMode.label) { label ->
                state.themeMode = ThemeMode.entries.first { it.label == label }
            }
            IconToggleRow(
                HermesIcons.Globe, "أيقونة اللغة والاتجاه",
                "اتجاه عربي RTL", "قلب اتجاه الواجهة كاملة فوراً", state.rtl
            ) { state.rtl = it }
        }

        SectionCard("المزوّد والنموذج", "41 مزوّداً أصيلاً + Custom، من الواجهة مباشرة بلا طرفية.") {
            IconNavRow(
                icon = HermesIcons.Providers,
                iconDescription = "أيقونة المزوّدين والنماذج",
                title = state.provider.ifBlank { "لم يُختر مزوّد بعد" },
                subtitle = "النموذج: ${state.modelName.ifBlank { "لم يُختر بعد" }} · مفتاح API واكتشاف نماذج"
            ) { go(Destination.PROVIDERS) }
        }

        SectionCard("التشغيل بالخلفية", "خدمة أمامية دائمة تقلّل قتل النظام، ولا ضمان مطلقاً ضد OEM.") {
            IconToggleRow(
                HermesIcons.Power, "أيقونة خدمة الخلفية",
                "خدمة دائمة", "Foreground Service بإشعار ثابت", state.backgroundAlways
            ) { state.updateBackgroundAlways(it) }
            IconToggleRow(
                HermesIcons.Resources, "أيقونة إبقاء المعالج مستيقظاً",
                "WakeLock", "إبقاء المعالج مستيقظاً أثناء المهام", state.wakeLock
            ) { state.updateWakeLock(it) }
            IconToggleRow(
                HermesIcons.Refresh, "أيقونة البدء عند الإقلاع",
                "بدء عند إقلاع الهاتف", "بعد فتح القفل", state.bootStart
            ) { state.updateBootStart(it) }
            IconToggleRow(
                HermesIcons.Notifications, "أيقونة إشعارات المهام",
                "إشعارات المهام", "Cron واكتمال وكلاء وطلبات موافقة", state.taskNotifications
            ) { state.updateTaskNotifications(it) }
        }

        SectionCard("الأذونات", "اطلب كل إذن عند حاجته، وراجع حالته هنا.") {
            PermissionRow(
                HermesIcons.Notifications, "أيقونة إذن الإشعارات",
                "إشعارات", state.notificationsGranted
            ) {
                state.banner = "فعّل إشعارات Hermes من إعدادات أندرويد إن لم تظهر."
                state.refreshStatus()
            }
            PermissionRow(
                HermesIcons.Resources, "أيقونة استثناء البطارية",
                "استثناء البطارية (Xiaomi/Redmi)", state.batteryExempt
            ) { state.requestBatteryExemption() }
            PermissionRow(
                HermesIcons.Folder, "أيقونة مشاركة التخزين",
                "مشاركة تخزين الهاتف مع Ubuntu", state.storageShared
            ) { state.storageShared = true }
        }

        SectionCard("التخزين والنسخ", "بيانات Hermes في ~/.hermes داخل Ubuntu.") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
            ) {
                RowIconBox(HermesIcons.Folder, "أيقونة تخزين Hermes")
                Text(
                    state.storageText.ifEmpty { "حجم Ubuntu وHermes يظهر هنا بعد التثبيت." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(HermesIcons.Backup, "نسخ احتياطي", Modifier.weight(1f)) {
                    state.backup()
                }
                IconOutlinedButton(HermesIcons.Restore, "استيراد", Modifier.weight(1f)) {
                    state.banner = "استيراد نسخة سابقة مع تحقق."
                }
            }
        }

        SectionCard(
            "التحديثات",
            "تحديث فوري من GitHub: التطبيق عبر APK، والسكربتات مباشرة داخل Ubuntu بدون APK."
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
            ) {
                RowIconBox(HermesIcons.Download, "أيقونة تحديثات التطبيق")
                Text(
                    state.appVersionText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(
                    HermesIcons.Refresh, "فحص تحديث التطبيق",
                    Modifier.weight(1f), enabled = !state.updateBusy
                ) { state.checkForUpdate() }
                IconOutlinedButton(
                    HermesIcons.Code, "تحديث السكربتات",
                    Modifier.weight(1f), enabled = !state.updateBusy
                ) { state.updateScripts() }
            }
            if (state.pendingUpdate != null) {
                Button(
                    onClick = { state.downloadAndInstallUpdate() },
                    enabled = !state.updateBusy,
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = HermesIconSize.touchTarget),
                    shape = RoundedCornerShape(HermesRadius.md)
                ) {
                    HermesIcon(
                        HermesIcons.Download,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Text("تنزيل وتثبيت ${state.pendingUpdate?.versionName ?: ""}")
                }
            }
            if (state.updateStatus.isNotEmpty()) {
                Text(
                    state.updateStatus,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionCard("أمان وإيقاف طارئ", "إصدار Hermes مثبّت، والتحديث اختياري مع snapshot وتراجع.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconOutlinedButton(HermesIcons.Verified, "فحص تحديث", Modifier.weight(1f)) {
                    state.banner = "فحص تحديث Hermes دون تثبيته تلقائياً."
                }
                IconOutlinedButton(HermesIcons.Key, "الأمان", Modifier.weight(1f)) {
                    state.banner = "مفاتيح API في Keystore، ولا تظهر في السجلات."
                }
            }
            Button(
                onClick = { state.emergencyStop() },
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = HermesIconSize.touchTarget),
                shape = RoundedCornerShape(HermesRadius.md),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                HermesIcon(
                    HermesIcons.Power,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(HermesSpacing.sm))
                Text("إيقاف طارئ لكل شيء")
            }
        }

        // الطرفية صف أخير داخل الإعدادات فقط — ليست قسماً رئيسياً،
        // والوكيل وحده يملك طرفية فعلياً لتنفيذ مهامه.
        SectionCard("متقدم") {
            IconNavRow(
                icon = HermesIcons.Terminal,
                iconDescription = "أيقونة الطرفية",
                title = "الطرفية (متقدم)",
                subtitle = "bash داخل Ubuntu للتشخيص فقط — كل شيء آخر من الواجهة"
            ) { go(Destination.TERMINAL) }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PermissionRow(
    @DrawableRes icon: Int,
    iconDescription: String,
    name: String,
    granted: Boolean,
    onRequest: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)
    ) {
        RowIconBox(icon, iconDescription)
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (granted) "ممنوح" else "غير ممنوح بعد",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconOutlinedButton(
            if (granted) HermesIcons.Check else HermesIcons.Add,
            if (granted) "تم" else "طلب",
            enabled = !granted,
            onClick = onRequest
        )
    }
}
