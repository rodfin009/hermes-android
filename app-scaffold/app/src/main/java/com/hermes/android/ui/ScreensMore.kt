package com.hermes.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** المزيد: مدخل Skills والبوابات والإعدادات بأزرار كبيرة واضحة. */
@Composable
fun MoreScreen(go: (Destination) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenTitle("المزيد", "كل قدرات Hermes مرتبة بأزرار، لا أوامر نصية فقط.")
        Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            QuickAction("✦", "Skills وذاكرة", "مهارات، MEMORY، جلسات", Modifier.weight(1f)) {
                go(Destination.SKILLS)
            }
            QuickAction("⇄", "بوابات مراسلة", "Telegram وDiscord وغيرهما", Modifier.weight(1f)) {
                go(Destination.GATEWAYS)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.md)) {
            QuickAction("⚙", "إعدادات وأذونات", "مظهر، خلفية، بطارية", Modifier.weight(1f)) {
                go(Destination.SETTINGS)
            }
            QuickAction("☰", "مهام وعمليات", "Cron وsubagents وسجلات", Modifier.weight(1f)) {
                go(Destination.TASKS)
            }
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
                EmptyState("☰", "لا مهام بعد", "أضف أول مهمة من النموذج بالأسفل.")
            }
            state.cronTasks.forEachIndexed { index, task ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToggleRow(task.name, "${task.schedule} — آخر تشغيل: ${task.lastRun}", task.enabled) {
                        state.cronTasks[index] = task.copy(enabled = it)
                        state.cronAction(task.copy(enabled = it), "toggle")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            state.cronTasks[index] = task.copy(lastRun = "الآن")
                            state.cronAction(task, "run")
                        }) { Text("تشغيل الآن") }
                        TextButton(onClick = {
                            state.cronAction(task, "delete")
                            state.cronTasks.removeAt(index)
                        }) { Text("حذف") }
                    }
                }
            }
            OutlinedTextField(
                value = newName, onValueChange = { newName = it },
                label = { Text("اسم مهمة جديدة") },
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
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                    OutlinedButton(onClick = { state.toggleProcess(index) }) {
                        Text(if (proc.running) "إيقاف" else "تشغيل")
                    }
                }
            }
        }

        SectionCard("وكلاء فرعيون (Subagents)", "حد متزامن مخفّض يناسب ذاكرة الهاتف وحرارته.") {
            Text("الحد الأقصى المتزامن: ${state.subagentLimit.roundToInt()}")
            Slider(
                value = state.subagentLimit,
                onValueChange = { state.subagentLimit = it },
                valueRange = 1f..6f,
                steps = 4
            )
            OutlinedButton(onClick = { state.banner = "مراقبة وإيقاف الوكلاء الفرعيين تُربط بـ Gateway." }) {
                Text("مراقبة الوكلاء")
            }
        }
    }
}

/** Skills والذاكرة وبحث الجلسات. */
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
        ScreenTitle("Skills وذاكرة", "Hermes يتعلم مهارات من عمله ويتذكر تفضيلاتك عبر الجلسات.")

        SectionCard("المهارات", "كتالوج مدمج + Hub + إنشاء ذاتي مع Curator.") {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                label = { Text("ابحث في المهارات") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(HermesRadius.md),
                singleLine = true
            )
            if (filtered.isEmpty()) {
                EmptyState("✦", "لا نتائج", "جرّب كلمة أخرى أو امسح البحث.", "مسح البحث") { query = "" }
            }
            filtered.forEach { skill ->
                val index = state.skills.indexOf(skill)
                ToggleRow(skill.name, skill.description, skill.enabled) {
                    state.toggleSkill(index, it)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    state.banner = "اطلب من Hermes في المحادثة الرئيسية عرض Skills Hub وتثبيت ما تريد."
                }) { Text("فتح Hub") }
                OutlinedButton(onClick = {
                    state.banner = "اطلب من Hermes في المحادثة إنشاء Skill، أو أضف مجلداً في ~/.hermes/skills"
                }) { Text("Skill جديد") }
            }
        }

        SectionCard("الذاكرة", "ملفا MEMORY وUSER يُحقنان في كل جلسة.") {
            OutlinedTextField(
                value = state.memoryText, onValueChange = { state.memoryText = it },
                label = { Text("MEMORY.md") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(HermesRadius.md),
                minLines = 3
            )
            OutlinedTextField(
                value = state.userText, onValueChange = { state.userText = it },
                label = { Text("USER.md") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(HermesRadius.md),
                minLines = 3
            )
            PrimaryAction("حفظ الذاكرة", Modifier.fillMaxWidth()) {
                state.saveMemory()
            }
        }

        SectionCard("بحث الجلسات", "بحث نصي كامل FTS5 في محادثات سابقة واستئنافها.") {
            OutlinedTextField(
                value = sessionQuery, onValueChange = { sessionQuery = it },
                label = { Text("ابحث في جلسات سابقة") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(HermesRadius.md),
                singleLine = true
            )
            if (sessionQuery.isBlank()) {
                EmptyState("⌕", "لا جلسات معروضة", "اكتب كلمة للبحث في تاريخ Hermes.")
            } else {
                EmptyState("⌕", "لا نتائج محلية بعد", "البحث الحقيقي يعمل بعد تثبيت Hermes وتراكم الجلسات.")
            }
        }
    }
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
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(platform.name, style = MaterialTheme.typography.bodyLarge)
                        androidx.compose.material3.Surface(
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
                    androidx.compose.material3.Switch(
                        checked = platform.enabled,
                        colors = androidx.compose.material3.SwitchDefaults.colors(
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        ),
                        onCheckedChange = {
                            state.gateways[index] = platform.copy(enabled = it)
                            if (it) state.banner =
                                "تهيئة ${platform.name}: اطلب من Hermes في المحادثة إعدادها، ثم أعد تشغيل Gateway من الأعلى."
                        }
                    )
                }
            }
        }
        SectionCard("MCP وPlugins", "خوادم أدوات محلية stdio أو بعيدة HTTP/OAuth بموافقتك.") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    state.banner = "اطلب من Hermes في المحادثة إضافة خادم MCP؛ سيطلب موافقتك قبل أي اتصال."
                }) { Text("إضافة MCP") }
                OutlinedButton(onClick = {
                    state.banner = "اطلب من Hermes في المحادثة اختبار خوادم MCP وعرض النتيجة هنا."
                }) { Text("اختبار MCP") }
            }
        }
    }
}

/** إعدادات: مظهر واتجاه وخلفية وأذونات وتخزين وتحديث. */
@Composable
fun SettingsScreen(
    state: HermesUiState,
    /** بطاقة لون التمييز من HermesApp — داخل القائمة الواحدة لا فوقها. */
    header: @Composable () -> Unit = {}
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(HermesSpacing.screen),
        verticalArrangement = Arrangement.spacedBy(HermesSpacing.section)
    ) {
        ScreenTitle("إعدادات", "المظهر والخلفية والأذونات والتخزين — كلها بأزرار واضحة.")
        header()

        SectionCard("المظهر واللغة") {
            Text("المظهر", style = MaterialTheme.typography.labelLarge)
            ChipRow(ThemeMode.entries.map { it.label }, state.themeMode.label) { label ->
                state.themeMode = ThemeMode.entries.first { it.label == label }
            }
            ToggleRow("اتجاه عربي RTL", "قلب اتجاه الواجهة كاملة فوراً", state.rtl) { state.rtl = it }
        }

        SectionCard("التشغيل بالخلفية", "خدمة أمامية دائمة تقلّل قتل النظام، ولا ضمان مطلقاً ضد OEM.") {
            ToggleRow("خدمة دائمة", "Foreground Service بإشعار ثابت", state.backgroundAlways) {
                state.updateBackgroundAlways(it)
            }
            ToggleRow("WakeLock", "إبقاء المعالج مستيقظاً أثناء المهام", state.wakeLock) {
                state.updateWakeLock(it)
            }
            ToggleRow("بدء عند إقلاع الهاتف", "بعد فتح القفل", state.bootStart) {
                state.updateBootStart(it)
            }
            ToggleRow("إشعارات المهام", "Cron واكتمال وكلاء وطلبات موافقة", state.taskNotifications) {
                state.updateTaskNotifications(it)
            }
        }

        SectionCard("الأذونات", "اطلب كل إذن عند حاجته، وراجع حالته هنا.") {
            PermissionRow("إشعارات", state.notificationsGranted) {
                state.banner = "فعّل إشعارات Hermes من إعدادات أندرويد إن لم تظهر."
                state.refreshStatus()
            }
            PermissionRow("استثناء البطارية (Xiaomi/Redmi)", state.batteryExempt) {
                state.requestBatteryExemption()
            }
            PermissionRow("مشاركة تخزين الهاتف مع Ubuntu", state.storageShared) {
                state.storageShared = true
            }
        }

        SectionCard("التخزين والنسخ", "بيانات Hermes في ~/.hermes داخل Ubuntu.") {
            Text(
                state.storageText.ifEmpty { "حجم Ubuntu وHermes يظهر هنا بعد التثبيت." },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { state.backup() }) {
                    Text("نسخ احتياطي")
                }
                OutlinedButton(onClick = { state.banner = "استيراد نسخة سابقة مع تحقق." }) {
                    Text("استيراد")
                }
            }
        }

        SectionCard(
            "التحديثات",
            "تحديث فوري من GitHub: التطبيق عبر APK، والسكربتات مباشرة داخل Ubuntu بدون APK."
        ) {
            Text(
                state.appVersionText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { state.checkForUpdate() },
                    enabled = !state.updateBusy
                ) { Text("فحص تحديث التطبيق") }
                OutlinedButton(
                    onClick = { state.updateScripts() },
                    enabled = !state.updateBusy
                ) { Text("تحديث السكربتات") }
            }
            if (state.pendingUpdate != null) {
                Button(
                    onClick = { state.downloadAndInstallUpdate() },
                    enabled = !state.updateBusy,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(HermesRadius.md)
                ) {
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
                OutlinedButton(onClick = { state.banner = "فحص تحديث Hermes دون تثبيته تلقائياً." }) {
                    Text("فحص تحديث")
                }
                OutlinedButton(onClick = { state.banner = "مفاتيح API في Keystore، ولا تظهر في السجلات." }) {
                    Text("الأمان")
                }
            }
            Button(
                onClick = { state.emergencyStop() },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(HermesRadius.md),
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) { Text("إيقاف طارئ لكل شيء") }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PermissionRow(name: String, granted: Boolean, onRequest: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (granted) "ممنوح" else "غير ممنوح بعد",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedButton(onClick = onRequest, enabled = !granted) {
            Text(if (granted) "تم" else "طلب")
        }
    }
}
