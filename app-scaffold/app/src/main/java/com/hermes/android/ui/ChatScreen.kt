package com.hermes.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hermes.android.net.ChatActivity
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import kotlinx.coroutines.launch

/**
 * شاشة محادثة Hermes الحديثة (عربي RTL، أيقونات Lucide حقيقية عبر
 * [HermesIcons]، وMarkdown عبر mikepenz ‏m3 ‏0.43.0).
 *
 * لا شريط وسيط بين الرسائل والإدخال: سطر المزوّد/النموذج وزر جلسة جديدة
 * داخل حبة الإدخال العائمة نفسها، والاقتراحات رقائق عائمة فوقها، وحشوة
 * سفلية مقاسة بارتفاع الشريط العائم فلا يحجب آخر رسالة.
 *
 * الربط الأدنى من القائد: استبدل `ChatCard(state)` بـ`ChatScreen(state)`
 * داخل حاوية ذات ارتفاع محدود (الأفضل شاشة كاملة؛ أو
 * `ChatScreen(state, Modifier.height(560.dp))` داخل عمود قابل للتمرير —
 * لا تضعها بلا ارتفاع داخل verticalScroll وإلا انهار LazyColumn).
 *
 * لعرض نشاط الوكيل الحي (تفكير/أدوات): أضف في UiState
 * `val chatActivity = mutableStateListOf<ChatActivityStep>()`، امسحها عند
 * بدء الإرسال، ومرّر لـapi.chat ‏`onActivity = { chatActivity.applyChatActivity(it) }`،
 * وفي finally ‏`chatActivity.finishChatActivity()`، ثم
 * `ChatScreen(state, activity = state.chatActivity, onStop = { … })`.
 * زر الإيقاف يظهر فقط إن مُرِّر onStop (إلغاء Job الإرسال؛ عميل API
 * يقطع الاتصال عند الإلغاء فعلياً). بدونه يظهر مؤشر انشغال صادق.
 */

/** خطوة نشاط واحدة معروضة في خانة «نشاط الوكيل» القابلة للطي. */
data class ChatActivityStep(
    val id: String,
    val kind: Kind,
    val title: String,
    val detail: String = "",
    val running: Boolean = false
) {
    enum class Kind { REASONING, TOOL, TOOL_RESULT, STATUS }
}

/**
 * يدمج حدث نشاط خام من [ChatActivity] في قائمة الخطوات: أجزاء التفكير
 * والوسائط تُلحق بخطوتها الجارية بدل إغراق القائمة، ونتيجة الأداة
 * تُنهي خطوة أداتها. يُستدعى على الخيط الرئيسي (كما يسلّم العميل).
 */
fun MutableList<ChatActivityStep>.applyChatActivity(event: ChatActivity) {
    fun closeReasoning() {
        val i = indexOfLast { it.kind == ChatActivityStep.Kind.REASONING && it.running }
        if (i >= 0) this[i] = this[i].copy(running = false)
    }
    when (event) {
        is ChatActivity.Reasoning -> {
            val last = lastOrNull()
            if (last?.kind == ChatActivityStep.Kind.REASONING && last.running) {
                this[lastIndex] = last.copy(detail = (last.detail + event.delta).takeLast(4_000))
            } else {
                add(
                    ChatActivityStep(
                        id = "reasoning-$size",
                        kind = ChatActivityStep.Kind.REASONING,
                        title = "التفكير",
                        detail = event.delta,
                        running = true
                    )
                )
            }
        }
        is ChatActivity.ToolCallStarted -> {
            closeReasoning()
            val duplicate = any {
                it.kind == ChatActivityStep.Kind.TOOL && it.running &&
                    ((event.id != null && it.id == event.id) ||
                        (event.id == null && it.title == event.name))
            }
            if (!duplicate) {
                add(
                    ChatActivityStep(
                        id = event.id ?: "tool-$size-${event.name}",
                        kind = ChatActivityStep.Kind.TOOL,
                        title = event.name,
                        running = true
                    )
                )
            }
        }
        is ChatActivity.ToolCallArguments -> {
            val i = indexOfLast {
                it.kind == ChatActivityStep.Kind.TOOL &&
                    (event.id == null || it.id == event.id)
            }
            if (i >= 0) {
                val step = this[i]
                this[i] = step.copy(detail = (step.detail + event.delta).take(1_200))
            } else {
                add(
                    ChatActivityStep(
                        id = event.id ?: "tool-$size",
                        kind = ChatActivityStep.Kind.TOOL,
                        title = event.name ?: "أداة",
                        detail = event.delta.take(1_200),
                        running = true
                    )
                )
            }
        }
        is ChatActivity.ToolResult -> {
            closeReasoning()
            val i = indexOfLast {
                it.kind == ChatActivityStep.Kind.TOOL && it.running &&
                    ((event.id != null && it.id == event.id) ||
                        (event.name != null && it.title == event.name) ||
                        (event.id == null && event.name == null))
            }
            if (i >= 0) this[i] = this[i].copy(running = false)
            if (event.preview.isNotBlank()) {
                add(
                    ChatActivityStep(
                        id = "result-$size",
                        kind = ChatActivityStep.Kind.TOOL_RESULT,
                        title = event.name?.let { "نتيجة $it" } ?: "نتيجة أداة",
                        detail = event.preview
                    )
                )
            }
        }
        is ChatActivity.Status -> {
            closeReasoning()
            if (lastOrNull()?.title != event.text) {
                add(
                    ChatActivityStep(
                        id = "status-$size",
                        kind = ChatActivityStep.Kind.STATUS,
                        title = event.text
                    )
                )
            }
        }
        is ChatActivity.Event -> {
            closeReasoning()
            val title = event.detail ?: event.name
            if (lastOrNull()?.title != title) {
                add(
                    ChatActivityStep(
                        id = "event-$size",
                        kind = ChatActivityStep.Kind.STATUS,
                        title = title,
                        detail = if (event.detail != null) event.name else ""
                    )
                )
            }
        }
        is ChatActivity.Finished -> {
            // tool_calls: الأدوات بانتظار نتائجها، لا تُنهِها بعد.
            if (event.reason == "tool_calls") closeReasoning() else finishChatActivity()
        }
    }
}

/** ينهي كل الخطوات الجارية (يُستدعى عند اكتمال/فشل/إيقاف الطلب). */
fun MutableList<ChatActivityStep>.finishChatActivity() {
    for (i in indices) {
        if (this[i].running) this[i] = this[i].copy(running = false)
    }
}

val DefaultChatSuggestions: List<String> = listOf(
    "شغّل مشروع Next.js",
    "لخّص ملفاتي",
    "جدول موجزاً صباحياً",
    "ابحث في الويب"
)

/**
 * نقطة الدخول المربوطة بـ[HermesUiState] الحالي دون أي تغيير فيه.
 * [onNewChat] null يعني الافتراضي: مسح الرسائل (تظهر الحالة الترحيبية).
 */
@Composable
fun ChatScreen(
    state: HermesUiState,
    modifier: Modifier = Modifier.fillMaxSize(),
    activity: List<ChatActivityStep> = emptyList(),
    onStop: (() -> Unit)? = null,
    onNewChat: (() -> Unit)? = null,
    suggestions: List<String> = DefaultChatSuggestions
) {
    ChatPanel(
        messages = state.messages,
        busy = state.chatBusy,
        onSend = { state.sendChat(it) },
        modifier = modifier,
        activity = activity,
        onStop = onStop,
        onNewChat = onNewChat ?: { state.messages.clear() },
        statusLine = listOf(state.provider, state.modelName)
            .filter { it.isNotBlank() }.joinToString(" · "),
        suggestions = suggestions
    )
}

/**
 * النسخة عديمة الحالة (للمعاينة/الاختبار أو ربط مختلف).
 * [modifier] يجب أن يعطي ارتفاعاً محدوداً (fillMaxSize أو height).
 */
@Composable
fun ChatPanel(
    messages: List<ChatMessage>,
    busy: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    activity: List<ChatActivityStep> = emptyList(),
    onStop: (() -> Unit)? = null,
    onNewChat: (() -> Unit)? = null,
    statusLine: String? = null,
    suggestions: List<String> = DefaultChatSuggestions
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showActivity = activity.isNotEmpty()
    // مؤشر كتابة مستقل فقط إن لم توجد فقاعة وكيل نائبة أصلاً (UiState يضيف "…").
    val showTypingRow = busy && messages.lastOrNull()?.fromUser == true
    val totalItems = messages.size + (if (showActivity) 1 else 0) +
        (if (showTypingRow) 1 else 0)

    val atBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount == 0 || lastVisible >= info.totalItemsCount - 1
        }
    }
    // التصق بالأسفل أثناء البث ما لم يصعد المستخدم عمداً لقراءة السابق.
    var stickToBottom by remember { mutableStateOf(true) }
    LaunchedEffect(atBottom, listState.isScrollInProgress) {
        if (atBottom) stickToBottom = true
        else if (listState.isScrollInProgress) stickToBottom = false
    }
    val lastTextLength = messages.lastOrNull()?.text?.length ?: 0
    val lastDetailLength = activity.lastOrNull()?.detail?.length ?: 0
    LaunchedEffect(totalItems, lastTextLength, activity.size, lastDetailLength) {
        if (stickToBottom && totalItems > 0) {
            if (busy) listState.scrollToItem(totalItems - 1)
            else listState.animateScrollToItem(totalItems - 1)
        }
    }

    // الشريط السفلي عائم فوق الرسائل (لا شريط وسيط مزدحم): نقيس ارتفاعه
    // فعلياً ونضعه حشوة سفلية للقائمة، فلا يحجب آخر رسالة أبداً مهما
    // تعددت أسطر الإدخال أو ظهرت رقائق الاقتراحات.
    val density = LocalDensity.current
    // تقدير أولي بارتفاع حبة الإدخال حتى لا تقفز الحشوة بعد أول قياس.
    var bottomBarHeightPx by remember {
        mutableIntStateOf(with(density) { 96.dp.roundToPx() })
    }
    val bottomBarHeight = with(density) { bottomBarHeightPx.toDp() }
    val showSuggestions = messages.size == 1 && !busy && suggestions.isNotEmpty()

    Box(modifier.imePadding()) {
        if (messages.isEmpty()) {
            WelcomeEmpty(
                suggestions = suggestions,
                enabled = !busy,
                bottomPadding = bottomBarHeight + 16.dp,
                onPick = onSend
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 12.dp,
                    bottom = bottomBarHeight + 16.dp
                )
            ) {
                itemsIndexed(
                    messages,
                    key = { index, _ -> "msg-$index" }
                ) { index, msg ->
                    val prev = messages.getOrNull(index - 1)
                    val grouped = prev != null && prev.fromUser == msg.fromUser
                    val isPlaceholder = !msg.fromUser && index == messages.lastIndex &&
                        busy && (msg.text.isBlank() || msg.text == "…")
                    Box(
                        Modifier
                            .animateItem(
                                fadeInSpec = tween(220),
                                placementSpec = tween(220),
                                fadeOutSpec = tween(180)
                            )
                            .padding(top = if (index == 0) 0.dp else if (grouped) 4.dp else 14.dp)
                    ) {
                        MessageRow(
                            msg = msg,
                            showHeader = !msg.fromUser && prev?.fromUser != false,
                            typing = isPlaceholder
                        )
                    }
                }
                if (showActivity) {
                    item(key = "activity") {
                        Box(
                            Modifier
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = tween(220),
                                    fadeOutSpec = tween(180)
                                )
                                .padding(top = 14.dp, start = 42.dp)
                        ) {
                            ActivityPanel(activity = activity, busy = busy)
                        }
                    }
                }
                if (showTypingRow) {
                    item(key = "typing") {
                        Box(
                            Modifier
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = tween(220),
                                    fadeOutSpec = tween(180)
                                )
                                .padding(top = 14.dp)
                        ) {
                            MessageRow(
                                msg = ChatMessage(false, ""),
                                showHeader = true,
                                typing = true
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = !atBottom && messages.isNotEmpty(),
                enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.85f),
                exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.85f),
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = bottomBarHeight + 10.dp)
            ) {
                Surface(
                    onClick = {
                        stickToBottom = true
                        scope.launch {
                            if (totalItems > 0) listState.animateScrollToItem(totalItems - 1)
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(48.dp)
                        .semantics { contentDescription = "النزول إلى آخر رسالة" }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        HermesIcon(
                            HermesIcons.Expand,
                            contentDescription = "النزول إلى آخر رسالة",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { bottomBarHeightPx = it.height }
        ) {
            // اقتراحات عائمة فوق الإدخال بعد أول رسالة (كانت شريطاً وسيطاً).
            AnimatedVisibility(
                visible = showSuggestions,
                enter = fadeIn(tween(220)) + expandVertically(tween(220)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(180))
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(suggestions) { suggestion ->
                        SuggestionChip(
                            onClick = { onSend(suggestion) },
                            label = { Text(suggestion) },
                            icon = {
                                HermesIcon(
                                    suggestionIcon(suggestion),
                                    contentDescription = suggestionIconLabel(suggestion),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
            ChatInputBar(
                busy = busy,
                onSend = onSend,
                onStop = onStop,
                statusLine = statusLine,
                onNewChat = onNewChat
            )
        }
    }
}

/** أيقونة دلالية لاقتراح بحسب نصه (الافتراضية والحرّة معاً). */
private fun suggestionIcon(suggestion: String): Int = when {
    "Next" in suggestion || "مشروع" in suggestion -> HermesIcons.Code
    "ملفات" in suggestion || "لخّص" in suggestion -> HermesIcons.Folder
    "جدول" in suggestion || "موجز" in suggestion || "صباح" in suggestion -> HermesIcons.Cron
    "ابحث" in suggestion || "ويب" in suggestion -> HermesIcons.Globe
    else -> HermesIcons.Skills
}

private fun suggestionIconLabel(suggestion: String): String = when {
    "Next" in suggestion || "مشروع" in suggestion -> "مشروع"
    "ملفات" in suggestion || "لخّص" in suggestion -> "ملفات"
    "جدول" in suggestion || "موجز" in suggestion || "صباح" in suggestion -> "جدولة"
    "ابحث" in suggestion || "ويب" in suggestion -> "بحث في الويب"
    else -> "اقتراح"
}

/** حالة فارغة ترحيبية مع اقتراحات تُرسل مباشرة عند الضغط. */
@Composable
private fun WelcomeEmpty(
    suggestions: List<String>,
    enabled: Boolean,
    bottomPadding: Dp,
    onPick: (String) -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = bottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(72.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            HermesIcon(
                HermesIcons.Bot,
                contentDescription = "Hermes",
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Text("مرحباً، أنا Hermes", style = MaterialTheme.typography.headlineSmall)
        Text(
            "وكيلك يعمل داخل Ubuntu على هاتفك. اسأل، ابحث، ابنِ مشروعاً، أو جدول مهمة — وسترى خطواتي وأدواتي أثناء العمل.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        suggestions.forEachIndexed { index, suggestion ->
            Appear(delayMillis = index * 60) {
            Surface(
                onClick = { if (enabled) onPick(suggestion) },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        HermesIcon(
                            suggestionIcon(suggestion),
                            contentDescription = suggestionIconLabel(suggestion),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(suggestion, style = MaterialTheme.typography.bodyLarge)
                }
            }
            }
        }
    }
}

/**
 * حبة إدخال عائمة واحدة: سطر المزوّد/النموذج وزر جلسة جديدة داخلها
 * (بدل الشريط الوسيط المحذوف)، وحقل متعدد الأسطر، وزر إرسال/إيقاف/تحميل
 * يتبدّل بـ[AnimatedContent]. كل أهداف اللمس 48dp على الأقل.
 */
@Composable
private fun ChatInputBar(
    busy: Boolean,
    onSend: (String) -> Unit,
    onStop: (() -> Unit)?,
    statusLine: String?,
    onNewChat: (() -> Unit)?
) {
    var input by rememberSaveable { mutableStateOf("") }
    fun submit() {
        val text = input.trim()
        if (text.isNotEmpty() && !busy) {
            onSend(text)
            input = ""
        }
    }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
    Column {
        if (!statusLine.isNullOrBlank()) {
            Row(
                Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HermesIcon(
                    HermesIcons.Bot,
                    contentDescription = "المزوّد والنموذج",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    statusLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    Row(
        Modifier.padding(
            start = 6.dp, end = 6.dp,
            top = if (statusLine.isNullOrBlank()) 6.dp else 2.dp, bottom = 6.dp
        ),
        verticalAlignment = Alignment.Bottom
    ) {
        if (onNewChat != null) {
            IconButton(
                onClick = onNewChat,
                enabled = !busy,
                modifier = Modifier.size(48.dp)
            ) {
                HermesIcon(
                    HermesIcons.NewChat,
                    contentDescription = "جلسة جديدة",
                    modifier = Modifier.size(22.dp),
                    tint = if (busy) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.primary
                )
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Box(
            Modifier.weight(1f).padding(vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (input.isEmpty()) {
                Text(
                    "اكتب لـ Hermes…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BasicTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.fillMaxWidth()
                    .semantics { contentDescription = "رسالة إلى Hermes" }
                    .onPreviewKeyEvent { event ->
                    // Enter للإرسال من لوحة مفاتيح فعلية؛ Shift+Enter لسطر جديد.
                    if (event.key == Key.Enter && event.type == KeyEventType.KeyDown &&
                        !event.isShiftPressed
                    ) {
                        submit()
                        true
                    } else false
                },
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 16.sp,
                    lineHeight = 24.sp
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 6,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                )
            )
        }
        Spacer(Modifier.width(8.dp))
        SendStopButton(
            busy = busy,
            canSend = input.isNotBlank(),
            onSend = { submit() },
            onStop = onStop
        )
    }
    }
    }
}

/** حالات زر الإدخال الدائري الثلاث. */
private enum class SendButtonState { SEND, STOP, LOADING }

/**
 * زر إرسال/إيقاف/تحميل واحد يتبدّل بـ[AnimatedContent] ‏(180-220ms،
 * تلاشٍ وتكبير خفيف) بدل القفز الفوري بين ثلاثة أزرار.
 */
@Composable
private fun SendStopButton(
    busy: Boolean,
    canSend: Boolean,
    onSend: () -> Unit,
    onStop: (() -> Unit)?
) {
    val state = when {
        busy && onStop != null -> SendButtonState.STOP
        busy -> SendButtonState.LOADING
        else -> SendButtonState.SEND
    }
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.8f)) togetherWith
                (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.8f))
        },
        label = "sendStopButton"
    ) { current ->
        when (current) {
            SendButtonState.STOP -> FilledIconButton(
                onClick = { onStop?.invoke() },
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                HermesIcon(
                    HermesIcons.Stop,
                    contentDescription = "إيقاف الرد",
                    modifier = Modifier.size(20.dp)
                )
            }
            SendButtonState.LOADING -> FilledIconButton(
                onClick = {},
                enabled = false,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                SpinningIcon(
                    HermesIcons.Loading,
                    contentDescription = "جارٍ الرد",
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            SendButtonState.SEND -> FilledIconButton(
                onClick = onSend,
                enabled = canSend,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                HermesIcon(
                    HermesIcons.SendUp,
                    contentDescription = "إرسال",
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/** أيقونة تحميل دوّارة (Lucide loader) — دوران مستمر، لا حركة انتقال. */
@Composable
private fun SpinningIcon(
    icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color
) {
    val transition = rememberInfiniteTransition(label = "loadingSpin")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loadingAngle"
    )
    HermesIcon(
        icon,
        contentDescription = contentDescription,
        modifier = modifier.rotate(angle),
        tint = tint
    )
}

/** فقاعة رسالة: المستخدم متدرّجة بلون التمييز (نيلي→بنفسجي في حبر
 *  الليل، نص أبيض ≥4.5:1 فوق كل طرف)، والوكيل هادئة مع صورة واسم. */
@Composable
private fun MessageRow(msg: ChatMessage, showHeader: Boolean, typing: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bubbleMax = maxWidth * 0.86f
        if (msg.fromUser) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                val bubbleShape = RoundedCornerShape(
                    topStart = 20.dp, topEnd = 20.dp,
                    bottomEnd = 6.dp, bottomStart = 20.dp
                )
                Surface(
                    shape = bubbleShape,
                    color = Color.Transparent,
                    contentColor = Color.White,
                    modifier = Modifier
                        .widthIn(max = bubbleMax)
                        .clip(bubbleShape)
                        .background(hermesUserBubbleBrush())
                ) {
                    SelectionContainer {
                        Text(
                            msg.text,
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White
                        )
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                if (showHeader) {
                    Box(
                        Modifier.size(32.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        HermesIcon(
                            HermesIcons.Bot,
                            contentDescription = "Hermes",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                } else {
                    Spacer(Modifier.size(32.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.widthIn(max = bubbleMax - 42.dp)) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 20.dp, topEnd = 20.dp,
                            bottomEnd = 20.dp, bottomStart = 6.dp
                        ),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Box(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            if (typing) TypingDots()
                            else MarkdownText(msg.text)
                        }
                    }
                }
            }
        }
    }
}

/** ثلاث نقاط نابضة متدرجة — تظهر فقط أثناء انتظار أول جزء من الرد. */
@Composable
private fun TypingDots() {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        Modifier.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val a by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(650),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * 160)
                ),
                label = "dot$index"
            )
            Box(
                Modifier.size(8.dp)
                    .offset(y = (-2f * a).dp)
                    .scale(0.85f + 0.2f * a)
                    .alpha(a)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

/**
 * خانة التفكير/النشاط الحية: مفتوحة أثناء العمل، تنطوي تلقائياً عند
 * الانتهاء (وتبقى قابلة للفتح لمراجعة الخطوات والأدوات ونتائجها).
 */
@Composable
private fun ActivityPanel(activity: List<ChatActivityStep>, busy: Boolean) {
    // ثلاث طبقات (§5): سطر الحالة في الترويسة، ملخص الخطوة هنا،
    // والخطوات/التفاصيل الخام لا تظهر إلا بضغط المستخدم — حتى أثناء العمل.
    var expanded by remember { mutableStateOf(false) }
    val runningStep = activity.lastOrNull { it.running }
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220),
        label = "chevron"
    )
    val summary = when {
        busy && runningStep != null ->
            if (runningStep.kind == ChatActivityStep.Kind.REASONING) "يفكّر…"
            else runningStep.title
        busy -> activity.lastOrNull()?.title.orEmpty()
        else -> {
            val tools = activity
                .filter { it.kind == ChatActivityStep.Kind.TOOL }
                .map { it.title }.distinct()
            if (tools.isNotEmpty()) "أدوات: ${tools.joinToString("، ")}"
            else activity.lastOrNull()?.title.orEmpty()
        }
    }
    val stepsLabel = when (activity.size) {
        1 -> "خطوة واحدة"
        2 -> "خطوتان"
        else -> "${activity.size} خطوات"
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .semantics {
                        role = Role.Button
                        contentDescription =
                            if (expanded) "طي نشاط الوكيل" else "توسيع نشاط الوكيل"
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (busy) {
                    SpinningIcon(
                        HermesIcons.Loading,
                        contentDescription = "جارٍ العمل",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                } else {
                    HermesIcon(
                        HermesIcons.Selected,
                        contentDescription = "اكتمل نشاط الوكيل",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (busy) "Hermes يعمل…" else "نشاط الوكيل",
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (summary.isNotBlank()) {
                        Text(
                            summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    stepsLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                HermesIcon(
                    HermesIcons.Expand,
                    contentDescription =
                        if (expanded) "طي نشاط الوكيل" else "توسيع نشاط الوكيل",
                    modifier = Modifier.size(22.dp).rotate(chevron),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(240)) + fadeIn(tween(240)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(180))
            ) {
                Column(
                    Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    activity.forEach { step -> ActivityStepRow(step) }
                }
            }
        }
    }
}

@Composable
private fun ActivityStepRow(step: ChatActivityStep) {
    val (stepIcon, stepIconLabel) = when (step.kind) {
        ChatActivityStep.Kind.REASONING -> HermesIcons.Thinking to "تفكير"
        ChatActivityStep.Kind.TOOL -> HermesIcons.Tool to "أداة"
        ChatActivityStep.Kind.TOOL_RESULT -> HermesIcons.ToolResult to "نتيجة أداة"
        ChatActivityStep.Kind.STATUS -> HermesIcons.Info to "حالة"
    }
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(
                if (step.running) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface
            ),
            contentAlignment = Alignment.Center
        ) {
            if (step.running) {
                SpinningIcon(
                    HermesIcons.Loading,
                    contentDescription = "جارية: $stepIconLabel",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            } else {
                HermesIcon(
                    stepIcon,
                    contentDescription = stepIconLabel,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            var detailOpen by remember(step.id) { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth()
                    .then(
                        if (step.detail.isNotBlank())
                            Modifier.heightIn(min = 48.dp)
                                .clickable { detailOpen = !detailOpen }
                                .semantics {
                                    role = Role.Button
                                    contentDescription =
                                        if (detailOpen) "إخفاء تفاصيل ${step.title}"
                                        else "إظهار تفاصيل ${step.title}"
                                }
                        else Modifier
                    )
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    step.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (step.detail.isNotBlank()) {
                    HermesIcon(
                        if (detailOpen) HermesIcons.Collapse else HermesIcons.Expand,
                        contentDescription =
                            if (detailOpen) "إخفاء التفاصيل" else "إظهار التفاصيل",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AnimatedVisibility(
                visible = detailOpen && step.detail.isNotBlank(),
                enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
            ) {
                SelectionContainer {
                    when (step.kind) {
                        ChatActivityStep.Kind.REASONING -> Text(
                            // ذيل التفكير هو الأحدث أثناء البث.
                            if (step.detail.length > 900) "…" + step.detail.takeLast(900)
                            else step.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ChatActivityStep.Kind.TOOL,
                        ChatActivityStep.Kind.TOOL_RESULT -> Text(
                            step.detail,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis
                        )
                        ChatActivityStep.Kind.STATUS -> Text(
                            step.detail,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// Markdown عبر mikepenz multiplatform-markdown-renderer-m3 0.43.0
// (بدل المحلّل اليدوي السابق): عناوين، قوائم، اقتباس، جداول GFM، روابط،
// عريض/مائل/مشطوب، كود داخلي — بتحليل JetBrains Markdown المتسامح مع
// البث الجزئي. الاستثناء الوحيد كتل الكود المسوّرة (```): تُفصل قبل
// المكتبة وتُعرض بـ[CodeBlock] الخاصة بنا حفاظاً على زر النسخ والاتجاه
// LTR والهوية الداكنة، فلا تُحذف ميزة. الكود المُزاح (indented) والجداول
// تذهب للمكتبة كما هي.
// ---------------------------------------------------------------------

/** مقطع من رد الوكيل: نص Markdown للمكتبة، أو كتلة كود مسوّرة لنا. */
private sealed interface MdSegment {
    data class Text(val markdown: String) : MdSegment
    data class Code(val language: String, val code: String) : MdSegment
}

/**
 * يفصل كتل ``` عن بقية النص. سور غير مغلق (بث جارٍ) يجعل الباقي كوداً
 * حتى يصل الإغلاق — نفس سلوك المحلّل اليدوي السابق.
 */
private fun splitFencedCode(source: String): List<MdSegment> {
    val segments = mutableListOf<MdSegment>()
    val text = StringBuilder()
    fun flushText() {
        val chunk = text.toString().trim('\n')
        if (chunk.isNotBlank()) segments += MdSegment.Text(chunk)
        text.clear()
    }
    val lines = source.lines()
    var i = 0
    while (i < lines.size) {
        val trimmed = lines[i].trim()
        if (trimmed.startsWith("```")) {
            flushText()
            val language = trimmed.removePrefix("```").trim()
            val code = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                code.appendLine(lines[i])
                i++
            }
            if (i < lines.size) i++ // سطر الإغلاق إن وُجد
            segments += MdSegment.Code(language, code.toString().trimEnd('\n'))
        } else {
            text.appendLine(lines[i])
            i++
        }
    }
    flushText()
    return segments
}

@Composable
private fun MarkdownText(source: String) {
    val color = MaterialTheme.colorScheme.onSurface
    if (source.length > 30_000) {
        // حماية أداء: نص ضخم يُعرض حرفياً بدل تحليله كل إطار بث.
        SelectionContainer {
            Text(source, style = MaterialTheme.typography.bodyLarge, color = color)
        }
        return
    }
    val segments = remember(source) { splitFencedCode(source) }
    // ألوان/خطوط m3 متناسقة مع فقاعة الوكيل، وعناوين مضغوطة لحجم الفقاعة
    // (بدل مقاسات المستند الافتراضية الضخمة).
    val colors = markdownColor(
        text = color,
        inlineCodeBackground = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        dividerColor = MaterialTheme.colorScheme.outlineVariant
    )
    val typography = markdownTypography(
        h1 = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 20.sp, fontWeight = FontWeight.Bold
        ),
        h2 = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 18.sp, fontWeight = FontWeight.Bold
        ),
        h3 = MaterialTheme.typography.bodyLarge.copy(
            fontSize = 16.sp, fontWeight = FontWeight.Bold
        ),
        paragraph = MaterialTheme.typography.bodyLarge
    )
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            segments.forEachIndexed { index, segment ->
                key(index, segment is MdSegment.Code) {
                    when (segment) {
                        is MdSegment.Code -> CodeBlock(segment.language, segment.code)
                        is MdSegment.Text -> {
                            // retainState: أثناء البث يبقى المعروض ظاهراً ريثما
                            // يُحلَّل الجديد (لا وميض حالة تحميل)، وimmediate
                            // لأن الفقاعات صغيرة فلا تومض عند أول ظهور/تدوير.
                            Markdown(
                                content = segment.markdown,
                                colors = colors,
                                typography = typography
                            )
                        }
                    }
                }
            }
        }
    }
}

/** كتلة كود داكنة (كهوية Terminal) باتجاه LTR وزر نسخ. */
@Composable
private fun CodeBlock(language: String, code: String, fontSize: Int = 13) {
    val context = LocalContext.current
    var copied by remember(code) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0B0D14))
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                language.ifBlank { "code" },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFF9FB4D8),
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = {
                    val clipboard =
                        context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("code", code))
                    copied = true
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                HermesIcon(
                    if (copied) HermesIcons.Check else HermesIcons.Copy,
                    contentDescription = if (copied) "نُسخ الكود" else "نسخ الكود",
                    modifier = Modifier.size(16.dp),
                    tint = Color(0xFFD6E4FF)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (copied) "نُسخ" else "نسخ",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD6E4FF)
                )
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                code,
                modifier = Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize + 6).sp
                ),
                fontFamily = FontFamily.Monospace,
                color = Color(0xFFD6E4FF)
            )
        }
    }
}
