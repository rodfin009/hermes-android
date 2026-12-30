package com.hermes.android.ui

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * جلسات المحادثة الأخيرة — طبقة واجهة فقط فوق HermesUiState العام:
 * تُؤرشف الرسائل في SharedPreferences عند اكتمال كل رد وعند بدء محادثة
 * جديدة، وتُستعاد بالنقر من الدرج (الرسائل المستعادة تدخل تاريخ النموذج
 * لأن UiState يبني التاريخ من messages نفسها). معرّفات الرسائل المستعادة
 * تُبنى من الطابع الزمني حتى لا تتصادم مع عدّاد الرسائل الجديد.
 */
object ChatSessions {
    private const val FILE = "hermes_ui"
    private const val INDEX_KEY = "sessions_index"
    private const val CURRENT_KEY = "sessions_current"
    private const val MAX_SESSIONS = 6
    private const val MAX_MESSAGES = 200
    private const val MAX_TEXT = 20000

    data class Recent(val id: String, val title: String, val at: Long, val count: Int)

    private fun p(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun currentId(c: Context): String {
        p(c).getString(CURRENT_KEY, null)?.let { return it }
        val id = UUID.randomUUID().toString()
        p(c).edit().putString(CURRENT_KEY, id).apply()
        return id
    }

    fun rotate(c: Context) {
        p(c).edit().putString(CURRENT_KEY, UUID.randomUUID().toString()).apply()
    }

    private fun stepsToJson(steps: List<ChatActivityStep>): JSONArray {
        val arr = JSONArray()
        steps.forEach { s ->
            arr.put(
                JSONObject()
                    .put("id", s.id)
                    .put("kind", s.kind.name)
                    .put("title", s.title)
                    .put("detail", s.detail)
                    .put("result", s.result)
                    // جلسة مؤرشفة منتهية دائماً: لا خطوة «جارية» تُحفظ أو تُستعاد.
                    .put("running", false)
                    .put("failed", s.failed)
            )
        }
        return arr
    }

    private fun stepsFromJson(arr: JSONArray?): List<ChatActivityStep> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ChatActivityStep(
                id = o.optString("id", "step-$i"),
                kind = try {
                    ChatActivityStep.Kind.valueOf(o.optString("kind", "STATUS"))
                } catch (_: Exception) {
                    ChatActivityStep.Kind.STATUS
                },
                title = o.optString("title", ""),
                detail = o.optString("detail", ""),
                result = o.optString("result", ""),
                running = false,
                failed = o.optBoolean("failed", false)
            )
        }
    }

    fun archive(c: Context, messages: List<ChatMessage>, sessionId: String? = null) {
        val firstUser = messages.firstOrNull { it.fromUser && it.text.isNotBlank() } ?: return
        val id = sessionId ?: currentId(c)
        val kept = messages.filter {
            it.text.isNotBlank() || it.steps.isNotEmpty() || it.segments.isNotEmpty()
        }.takeLast(MAX_MESSAGES)
        if (kept.isEmpty()) return
        val body = JSONArray()
        kept.forEach { m ->
            body.put(
                JSONObject()
                    .put("u", m.fromUser)
                    .put("t", m.text.take(MAX_TEXT))
                    .put("at", m.at)
                    .put("err", m.isError)
                    .put("done", m.done)
                    .put("stop", m.stopped)
                    .put("inc", m.incompleteReason)
                    .put("disp", m.displayText)
                    .put("atts", m.attachmentCount)
                    .put("think", m.thinkingMs)
                    .put("steps", stepsToJson(m.steps))
                    .put("segments", JSONArray().apply {
                        m.segments.forEach { seg ->
                            put(
                                JSONObject()
                                    .put("text", seg.isText)
                                    .put("t", seg.text.take(MAX_TEXT))
                                    .put("steps", stepsToJson(seg.steps))
                            )
                        }
                    })
            )
        }
        val index = readIndex(c).toMutableList()
        index.removeAll { it.id == id }
        index.add(0, Recent(id, firstUser.text.trim().take(48), System.currentTimeMillis(), kept.size))
        val editor = p(c).edit()
        while (index.size > MAX_SESSIONS) {
            val dropped = index.removeAt(index.size - 1)
            editor.remove("session_${dropped.id}")
        }
        val arr = JSONArray()
        index.forEach { s ->
            arr.put(
                JSONObject().put("id", s.id).put("title", s.title).put("at", s.at).put("count", s.count)
            )
        }
        editor.putString(INDEX_KEY, arr.toString()).putString("session_$id", body.toString()).commit()
    }

    fun recent(c: Context): List<Recent> = readIndex(c)

    private fun readIndex(c: Context): List<Recent> = try {
        val arr = JSONArray(p(c).getString(INDEX_KEY, "[]") ?: "[]")
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Recent(
                o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null,
                o.optString("title", "محادثة"),
                o.optLong("at", 0L),
                o.optInt("count", 0)
            )
        }
    } catch (_: Exception) {
        emptyList()
    }

    /** استعادة جلسة إلى المحادثة. ترفض أثناء انشغال الوكيل حفاظاً على الرد الجاري. */
    fun restore(c: Context, state: HermesUiState, id: String): Boolean {
        if (state.chatBusy) return false
        val raw = p(c).getString("session_$id", null) ?: return false
        return try {
            val arr = JSONArray(raw)
            val base = System.currentTimeMillis()
            val restored = (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ChatMessage(
                    id = base + i,
                    fromUser = o.getBoolean("u"),
                    text = o.getString("t"),
                    done = true,
                    isError = o.optBoolean("err", false),
                    stopped = o.optBoolean("stop", false) || !o.optBoolean("done", true),
                    incompleteReason = o.optString("inc", "").ifBlank {
                        if (!o.optBoolean("done", true) && !o.getBoolean("u"))
                            "انقطع الرد بإغلاق التطبيق" else ""
                    },
                    displayText = o.optString("disp", ""),
                    attachmentCount = o.optInt("atts", 0),
                    at = o.optLong("at", base),
                    thinkingMs = o.optLong("think", 0L),
                    steps = stepsFromJson(o.optJSONArray("steps")),
                    segments = o.optJSONArray("segments")?.let { segs ->
                        (0 until segs.length()).mapNotNull { j ->
                            val so = segs.optJSONObject(j) ?: return@mapNotNull null
                            ChatSegment(
                                isText = so.optBoolean("text", true),
                                text = so.optString("t", ""),
                                steps = stepsFromJson(so.optJSONArray("steps"))
                            )
                        }
                    } ?: emptyList()
                )
            }
            if (restored.isEmpty()) return false
            p(c).edit().putString(CURRENT_KEY, id).apply()
            state.messages.clear()
            state.messages.addAll(restored)
            true
        } catch (_: Exception) {
            false
        }
    }
}

private data class DrawerEntrySpec(
    val route: HermesRoute, @DrawableRes val icon: Int, val title: String
)

private val MAIN_ENTRIES = listOf(HermesRoute.CHAT, HermesRoute.TASKS, HermesRoute.SKILLS)
private val TOOL_ENTRIES = listOf(
    HermesRoute.BROWSER, HermesRoute.PROVIDERS, HermesRoute.GATEWAYS, HermesRoute.LINKS, HermesRoute.TERMINAL,
    HermesRoute.MORE, HermesRoute.SETTINGS
)

private fun badgeFor(state: HermesUiState, route: HermesRoute): String? = when (route) {
    HermesRoute.PREVIEW -> if (state.previewOpen) ":${state.previewPort}" else null
    HermesRoute.TASKS -> state.cronTasks.count { it.enabled }.takeIf { it > 0 }?.toString()
    HermesRoute.SKILLS -> state.skills.size.takeIf { it > 0 }?.toString()
    HermesRoute.LINKS -> state.connectedLinksCount().takeIf { it > 0 }?.toString()
    else -> null
}

private fun sessionTimeLabel(at: Long): String {
    val diff = System.currentTimeMillis() - at
    return when {
        diff < 60_000L -> "الآن"
        diff < 3_600_000L -> "قبل ${diff / 60_000L} د"
        diff < 86_400_000L -> "قبل ${diff / 3_600_000L} س"
        else -> SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(Date(at))
    }
}

private fun messageCountLabel(n: Int): String = when {
    n == 1 -> "رسالة واحدة"
    n == 2 -> "رسالتان"
    n in 3..10 -> "$n رسائل"
    else -> "$n رسالة"
}

/**
 * الدرج المثبّت (عيب الجولة 7/4): هوية + محادثة جديدة + تنقّل + جلسات أخيرة
 * ظاهرة دائماً (وسطر Placeholder واحد عند عدم وجود جلسات بعد).
 * بلا أي تذييل أسفل الدرج: لا حالة Gateway ولا اسم نموذج (رفض صريح من رياض).
 */
@Composable
fun AppDrawerContent(
    state: HermesUiState,
    currentRoute: HermesRoute,
    onNavigate: (HermesRoute) -> Unit,
    onNewChat: () -> Unit
) {
    fun spec(route: HermesRoute) = DrawerEntrySpec(route, route.iconRes(), route.labelAr())
    val context = LocalContext.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val drawerShape = if (rtl) RoundedCornerShape(topEnd = HermesRadius.drawer, bottomEnd = HermesRadius.drawer)
    else RoundedCornerShape(topStart = HermesRadius.drawer, bottomStart = HermesRadius.drawer)
    // تُعاد قراءة الجلسات عند تغيّر المحادثة؛ تثبيتها عند أول تركيب
    // كان يبقي الدرج فارغاً/قديماً طوال عمر العملية.
    val recentSessions = remember(context, state.messages.size, state.chatBusy) {
        ChatSessions.recent(context)
    }
    val currentSessionId = remember(context, state.messages.size) {
        ChatSessions.currentId(context)
    }
    ModalDrawerSheet(
        modifier = Modifier.fillMaxWidth(HermesLayout.DRAWER_WIDTH_FRACTION),
        drawerShape = drawerShape,
        windowInsets = WindowInsets(0, 0, 0, 0),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.fillMaxHeight().hermesBackdrop().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(
                    start = HermesSpacing.xl, end = HermesSpacing.xl,
                    top = HermesSpacing.md, bottom = HermesSpacing.sm
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HermesMark(size = 40.dp)
                Spacer(Modifier.width(HermesSpacing.md))
                Text("Hermes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            // زر مدمج محيطي: واضح أنه إجراء، بلا كتلة لونية تطغى على التنقل.
            Surface(
                onClick = onNewChat,
                shape = RoundedCornerShape(HermesRadius.md),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = HermesSpacing.lg)
                    .defaultMinSize(minHeight = 42.dp)
                    .semantics { contentDescription = "محادثة جديدة"; role = Role.Button }
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .padding(horizontal = HermesSpacing.lg, vertical = HermesSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    HermesIcon(HermesIcons.NewChat, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(HermesSpacing.sm))
                    Text(
                        "محادثة جديدة",
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(HermesSpacing.sm))
            WorkspaceCard(state)
            Spacer(Modifier.height(HermesSpacing.sm))
            Column(
                Modifier.weight(1f).fillMaxWidth()
                    .padding(horizontal = HermesSpacing.md)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                    DrawerSectionTitle("الجلسات الأخيرة")
                    if (recentSessions.isNotEmpty()) {
                        recentSessions.take(6).forEach { session ->
                            RecentSessionRow(
                                session = session,
                                isCurrent = session.id == currentSessionId,
                                onOpen = {
                                    if (state.chatBusy) {
                                        state.banner = "أوقف الرد الحالي قبل فتح جلسة أخرى."
                                    } else if (ChatSessions.restore(context, state, session.id)) {
                                        onNavigate(HermesRoute.CHAT)
                                    } else {
                                        state.banner = "تعذّر فتح هذه الجلسة."
                                    }
                                }
                            )
                        }
                    } else {
                        // سطر واحد يملأ فراغ الجلسات قبل وجودها — بلا بطاقة ضخمة.
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(start = HermesSpacing.md, top = HermesSpacing.sm, bottom = HermesSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
                        ) {
                            HermesIcon(
                                HermesIcons.History, null, modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "تُحفظ جلساتك هنا بعد أول محادثة.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(HermesSpacing.sm))
                    DrawerSectionTitle("الأقسام")
                    MAIN_ENTRIES.map(::spec).forEach { entry ->
                        DrawerEntry(entry, currentRoute, badgeFor(state, entry.route)) { onNavigate(entry.route) }
                    }
                    Spacer(Modifier.height(HermesSpacing.sm))
                    HorizontalDivider(
                        Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    DrawerSectionTitle("الضبط والأدوات")
                    TOOL_ENTRIES.map(::spec).forEach { entry ->
                        DrawerEntry(entry, currentRoute, badgeFor(state, entry.route)) { onNavigate(entry.route) }
                    }
                    Spacer(Modifier.height(HermesSpacing.md))
            }
        }
    }
}

@Composable
private fun DrawerSectionTitle(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = HermesSpacing.md, top = HermesSpacing.xs, bottom = 2.dp),
        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun DrawerEntry(entry: DrawerEntrySpec, current: HermesRoute, badge: String?, onNavigate: (HermesRoute) -> Unit) {
    val selected = entry.route == current
    val indicator: Brush = if (selected) hermesAccentBrush() else SolidColor(Color.Transparent)
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = { onNavigate(entry.route) },
        shape = RoundedCornerShape(HermesRadius.md),
        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth().pressScale(interaction).semantics(mergeDescendants = true) {
            this.selected = selected
            contentDescription = if (badge != null) "${entry.title}، $badge" else entry.title
        }
    ) {
        Row(
            Modifier.defaultMinSize(minHeight = 44.dp)
                .padding(horizontal = HermesSpacing.sm, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.width(3.dp).height(20.dp).clip(CircleShape)
                    .background(indicator)
            )
            Spacer(Modifier.width(HermesSpacing.sm))
            HermesIcon(
                entry.icon, null, modifier = Modifier.size(21.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(HermesSpacing.md))
            Text(
                entry.title, modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        badge,
                        modifier = Modifier.padding(horizontal = HermesSpacing.sm, vertical = HermesSpacing.xs),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentSessionRow(session: ChatSessions.Recent, isCurrent: Boolean, onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(HermesRadius.md),
        color = if (isCurrent) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "جلسة: ${session.title}، ${messageCountLabel(session.count)}" +
                if (isCurrent) "، الجلسة الحالية" else ""
            role = Role.Button
        }
    ) {
        Row(
            Modifier.defaultMinSize(minHeight = 42.dp)
                .padding(horizontal = HermesSpacing.sm, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HermesIcon(
                HermesIcons.History, null, modifier = Modifier.size(16.dp),
                tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(HermesSpacing.md))
            Column(Modifier.weight(1f)) {
                Text(
                    session.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${sessionTimeLabel(session.at)} · ${messageCountLabel(session.count)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            if (isCurrent) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        "الحالية",
                        modifier = Modifier.padding(horizontal = HermesSpacing.sm, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkspaceCard(state: HermesUiState) {
    var dialogOpen by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var initGit by remember { mutableStateOf(true) }
    var gitName by remember { mutableStateOf(state.gitIdentity().first) }
    var gitEmail by remember { mutableStateOf(state.gitIdentity().second) }
    LaunchedEffect(state.workspacePath) { state.refreshWorkspace() }
    Surface(
        onClick = { state.refreshWorkspace(); dialogOpen = true },
        shape = RoundedCornerShape(HermesRadius.md),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = HermesSpacing.lg)
            .semantics { contentDescription = "مساحة العمل ${state.workspacePath}"; role = Role.Button }
    ) {
        Row(
            Modifier.padding(horizontal = HermesSpacing.md, vertical = HermesSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            HermesIcon(HermesIcons.Folder, null, modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text("مساحة العمل", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(state.workspacePath, style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
                Text(state.workspaceRepoStatus, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
            Text("تغيير", style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }
    }
    if (dialogOpen) {
        AlertDialog(
            onDismissRequest = { dialogOpen = false },
            title = { Text("مجلد المشروع") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text("تُحفظ ملفات كل مشروع في مجلده داخل مساحة العمل. " +
                        "الحالي: ${state.workspacePath} · ${state.workspaceRepoStatus}")
                    if (state.workspaceProjects.isNotEmpty()) {
                        Text("مشاريع موجودة", style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold)
                        state.workspaceProjects.forEach { project ->
                            val current = state.workspacePath == "~/workspace/${project.name}"
                            Surface(
                                onClick = {
                                    if (state.setWorkspaceProject(project.name, false)) {
                                        dialogOpen = false
                                    }
                                },
                                shape = RoundedCornerShape(HermesRadius.sm),
                                color = if (current)
                                    MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                                    .semantics { contentDescription = "مشروع ${project.name}" }
                            ) {
                                Row(
                                    Modifier.padding(
                                        horizontal = HermesSpacing.md,
                                        vertical = HermesSpacing.sm
                                    ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    HermesIcon(HermesIcons.Folder, null,
                                        modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(HermesSpacing.sm))
                                    Text(project.name, Modifier.weight(1f),
                                        style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        project.branch?.let { "Git · $it" } ?: "بلا مستودع",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                    OutlinedTextField(
                        value = name, onValueChange = { name = it },
                        label = { Text("اسم مجلد جديد (عربي مسموح)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = initGit, onCheckedChange = { initGit = it })
                        Text("إنشاء مستودع Git")
                    }
                    OutlinedTextField(
                        value = gitName, onValueChange = { gitName = it },
                        label = { Text("اسم Git") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gitEmail, onValueChange = { gitEmail = it },
                        label = { Text("بريد Git") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (gitName.isNotBlank() || gitEmail.isNotBlank()) {
                        state.saveGitIdentity(gitName, gitEmail)
                    }
                    if (name.isBlank()) {
                        dialogOpen = false
                    } else if (state.setWorkspaceProject(name, initGit)) {
                        dialogOpen = false
                    }
                }) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { dialogOpen = false }) { Text("إلغاء") }
            }
        )
    }
}
