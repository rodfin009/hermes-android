package com.hermes.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hermes.android.net.ChatActivity
import kotlinx.coroutines.launch

/**
 * شاشة محادثة Hermes الحديثة (عربي RTL، بلا مكتبات جديدة ولا أيقونات —
 * رموز نصية كما في بقية التطبيق).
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

    Column(modifier.imePadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty()) {
                WelcomeEmpty(suggestions = suggestions, enabled = !busy, onPick = onSend)
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    itemsIndexed(messages) { index, msg ->
                        val prev = messages.getOrNull(index - 1)
                        val grouped = prev != null && prev.fromUser == msg.fromUser
                        val isPlaceholder = !msg.fromUser && index == messages.lastIndex &&
                            busy && (msg.text.isBlank() || msg.text == "…")
                        Box(Modifier.padding(top = if (index == 0) 0.dp else if (grouped) 4.dp else 14.dp)) {
                            MessageRow(
                                msg = msg,
                                showHeader = !msg.fromUser && prev?.fromUser != false,
                                typing = isPlaceholder
                            )
                        }
                    }
                    if (showActivity) {
                        item(key = "activity") {
                            Box(Modifier.padding(top = 14.dp, start = 42.dp)) {
                                ActivityPanel(activity = activity, busy = busy)
                            }
                        }
                    }
                    if (showTypingRow) {
                        item(key = "typing") {
                            Box(Modifier.padding(top = 14.dp)) {
                                MessageRow(
                                    msg = ChatMessage(false, ""),
                                    showHeader = true,
                                    typing = true
                                )
                            }
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = !atBottom && messages.isNotEmpty(),
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(150)),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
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
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "↓",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (messages.size == 1 && !busy && suggestions.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(suggestions) { suggestion ->
                    SuggestionChip(
                        onClick = { onSend(suggestion) },
                        label = { Text(suggestion) }
                    )
                }
            }
        }

        if (!statusLine.isNullOrBlank() || onNewChat != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    statusLine.orEmpty(),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (onNewChat != null) {
                    TextButton(
                        onClick = onNewChat,
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) { Text("جلسة جديدة") }
                }
            }
        }

        ChatInputBar(busy = busy, onSend = onSend, onStop = onStop)
    }
}

/** حالة فارغة ترحيبية مع اقتراحات تُرسل مباشرة عند الضغط. */
@Composable
private fun WelcomeEmpty(
    suggestions: List<String>,
    enabled: Boolean,
    onPick: (String) -> Unit
) {
    val glyphs = listOf("▶", "⧉", "☰", "◎", "✦")
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(72.dp).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "◉",
                fontSize = 34.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        glyphs[index % glyphs.size],
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(suggestion, style = MaterialTheme.typography.bodyLarge)
                }
            }
            }
        }
    }
}

/** شريط إدخال مدوّر متعدد الأسطر مع زر إرسال/إيقاف دائري. */
@Composable
private fun ChatInputBar(
    busy: Boolean,
    onSend: (String) -> Unit,
    onStop: (() -> Unit)?
) {
    var input by rememberSaveable { mutableStateOf("") }
    fun submit() {
        val text = input.trim()
        if (text.isNotEmpty() && !busy) {
            onSend(text)
            input = ""
        }
    }
    // composer pill واحد: الحقل وزر الإرسال داخل سطح عائم واحد (§2)،
    // لا حقل مؤطّر وزر منفصل عنه.
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
    Row(
        Modifier.padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            Modifier.weight(1f).padding(vertical = 11.dp),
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
                modifier = Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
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
        when {
            busy && onStop != null -> FilledIconButton(
                onClick = onStop,
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) { Text("■", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            busy -> FilledIconButton(
                onClick = {},
                enabled = false,
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                CircularProgressIndicator(
                    Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            else -> FilledIconButton(
                onClick = { submit() },
                enabled = input.isNotBlank(),
                modifier = Modifier.size(46.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) { Text("↑", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
        }
    }
    }
}

/** فقاعة رسالة: المستخدم ممتلئة بلون الأساسي، والوكيل هادئة مع صورة واسم. */
@Composable
private fun MessageRow(msg: ChatMessage, showHeader: Boolean, typing: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bubbleMax = maxWidth * 0.86f
        if (msg.fromUser) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 20.dp, topEnd = 20.dp,
                        bottomEnd = 6.dp, bottomStart = 20.dp
                    ),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.widthIn(max = bubbleMax)
                ) {
                    SelectionContainer {
                        Text(
                            msg.text,
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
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
                        Text(
                            "◉",
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold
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
                Modifier.fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        "✦",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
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
                Text(
                    "⌄",
                    modifier = Modifier.rotate(chevron),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(240)) + fadeIn(tween(240)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(160))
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
    val glyph = when (step.kind) {
        ChatActivityStep.Kind.REASONING -> "✦"
        ChatActivityStep.Kind.TOOL -> "⚙"
        ChatActivityStep.Kind.TOOL_RESULT -> "✓"
        ChatActivityStep.Kind.STATUS -> "•"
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
                CircularProgressIndicator(Modifier.size(13.dp), strokeWidth = 1.8.dp)
            } else {
                Text(
                    glyph,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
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
                            Modifier.clickable { detailOpen = !detailOpen }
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
                    Text(
                        if (detailOpen) "⌃" else "⌄",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            AnimatedVisibility(
                visible = detailOpen && step.detail.isNotBlank(),
                enter = expandVertically(tween(200)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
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
// Markdown بسيط بلا مكتبات: عناوين، قوائم، اقتباس، كود (``` و`)،
// عريض/مائل/مشطوب، روابط ملوّنة، جداول كنص أحادي المسافة.
// متسامح مع البث الجزئي (أسوار/علامات غير مغلقة تظهر حرفياً).
// ---------------------------------------------------------------------

private sealed interface MdBlock {
    data class Paragraph(val text: String) : MdBlock
    data class Heading(val level: Int, val text: String) : MdBlock
    data class ListItem(val marker: String, val text: String, val indent: Int) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
    data class Table(val text: String) : MdBlock
    data object Divider : MdBlock
}

private val HeadingRegex = Regex("""^(#{1,4})\s+(.*)$""")
private val BulletRegex = Regex("""^(\s*)[-*•]\s+(.*)$""")
private val NumberedRegex = Regex("""^(\s*)(\d{1,3})[.)]\s+(.*)$""")
private val DividerRegex = Regex("""^\s*(-{3,}|\*{3,}|_{3,})\s*$""")

private fun parseMarkdown(source: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val lines = source.lines()
    var i = 0
    fun isBlockStart(line: String): Boolean =
        line.trimStart().startsWith("```") || HeadingRegex.matches(line) ||
            BulletRegex.matches(line) || NumberedRegex.matches(line) ||
            DividerRegex.matches(line) || line.trimStart().startsWith(">") ||
            line.trimStart().startsWith("|")
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> i++
            trimmed.startsWith("```") -> {
                val language = trimmed.removePrefix("```").trim()
                val code = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    code.appendLine(lines[i])
                    i++
                }
                if (i < lines.size) i++ // سطر الإغلاق إن وُجد (البث قد لا يغلقه بعد)
                blocks += MdBlock.Code(language, code.toString().trimEnd('\n'))
            }
            HeadingRegex.matches(line) -> {
                val match = HeadingRegex.matchEntire(line)!!
                blocks += MdBlock.Heading(match.groupValues[1].length, match.groupValues[2])
                i++
            }
            DividerRegex.matches(line) -> {
                blocks += MdBlock.Divider
                i++
            }
            trimmed.startsWith(">") -> {
                val quote = StringBuilder()
                while (i < lines.size && lines[i].trimStart().startsWith(">")) {
                    quote.appendLine(lines[i].trimStart().removePrefix(">").trim())
                    i++
                }
                blocks += MdBlock.Quote(quote.toString().trim())
            }
            trimmed.startsWith("|") -> {
                val table = StringBuilder()
                while (i < lines.size && lines[i].trimStart().startsWith("|")) {
                    table.appendLine(lines[i].trim())
                    i++
                }
                blocks += MdBlock.Table(table.toString().trim())
            }
            BulletRegex.matches(line) -> {
                val match = BulletRegex.matchEntire(line)!!
                blocks += MdBlock.ListItem(
                    "•", match.groupValues[2], match.groupValues[1].length / 2
                )
                i++
            }
            NumberedRegex.matches(line) -> {
                val match = NumberedRegex.matchEntire(line)!!
                blocks += MdBlock.ListItem(
                    "${match.groupValues[2]}.", match.groupValues[3],
                    match.groupValues[1].length / 2
                )
                i++
            }
            else -> {
                val paragraph = StringBuilder(line)
                i++
                while (i < lines.size && lines[i].isNotBlank() && !isBlockStart(lines[i])) {
                    paragraph.append('\n').append(lines[i])
                    i++
                }
                blocks += MdBlock.Paragraph(paragraph.toString())
            }
        }
    }
    return blocks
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
    val blocks = remember(source) { parseMarkdown(source) }
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            blocks.forEachIndexed { index, block ->
                when (block) {
                    is MdBlock.Paragraph -> Text(
                        inlineMarkdown(block.text),
                        style = MaterialTheme.typography.bodyLarge,
                        color = color
                    )
                    is MdBlock.Heading -> Text(
                        inlineMarkdown(block.text),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = when (block.level) {
                                1 -> 20.sp
                                2 -> 18.sp
                                3 -> 16.sp
                                else -> 15.sp
                            },
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = if (index == 0) 0.dp else 6.dp)
                    )
                    is MdBlock.ListItem -> Row(
                        Modifier.padding(start = (block.indent.coerceAtMost(4) * 14).dp)
                    ) {
                        Text(
                            block.marker,
                            modifier = Modifier.width(22.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            inlineMarkdown(block.text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = color,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is MdBlock.Quote -> Row(Modifier.height(IntrinsicSize.Max)) {
                        Box(
                            Modifier.width(3.dp).fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            inlineMarkdown(block.text),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontStyle = FontStyle.Italic
                            ),
                            color = color,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    is MdBlock.Code -> CodeBlock(block.language, block.code)
                    is MdBlock.Table -> CodeBlock("", block.text, fontSize = 12)
                    MdBlock.Divider -> HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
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
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    if (copied) "نُسخ ✓" else "نسخ",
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

/** تنسيق داخلي: **عريض**، *مائل*، ~~مشطوب~~، `كود`، [رابط](url). */
@Composable
private fun inlineMarkdown(text: String): AnnotatedString {
    val codeBackground = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
    val linkColor = MaterialTheme.colorScheme.primary
    return remember(text, codeBackground, linkColor) {
        buildAnnotatedString { appendInline(text, codeBackground, linkColor, depth = 0) }
    }
}

private fun AnnotatedString.Builder.appendInline(
    text: String,
    codeBackground: Color,
    linkColor: Color,
    depth: Int
) {
    var i = 0
    while (i < text.length) {
        val rest = text.substring(i)
        when {
            rest.startsWith("**") || rest.startsWith("__") -> {
                val marker = rest.substring(0, 2)
                val end = rest.indexOf(marker, 2)
                if (end > 2 && depth < 3) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        appendInline(rest.substring(2, end), codeBackground, linkColor, depth + 1)
                    }
                    i += end + 2
                } else {
                    append(marker)
                    i += 2
                }
            }
            rest.startsWith("~~") -> {
                val end = rest.indexOf("~~", 2)
                if (end > 2 && depth < 3) {
                    withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                        appendInline(rest.substring(2, end), codeBackground, linkColor, depth + 1)
                    }
                    i += end + 2
                } else {
                    append("~~")
                    i += 2
                }
            }
            rest.startsWith("`") -> {
                val end = rest.indexOf('`', 1)
                if (end > 1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = codeBackground
                        )
                    ) { append(rest.substring(1, end)) }
                    i += end + 1
                } else {
                    append('`')
                    i++
                }
            }
            rest.startsWith("[") -> {
                val closeBracket = rest.indexOf("](")
                val closeParen = if (closeBracket > 1) {
                    rest.indexOf(')', closeBracket + 2)
                } else -1
                if (closeBracket > 1 && closeParen > closeBracket + 2) {
                    withStyle(
                        SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline
                        )
                    ) { append(rest.substring(1, closeBracket)) }
                    i += closeParen + 1
                } else {
                    append('[')
                    i++
                }
            }
            rest.startsWith("*") || rest.startsWith("_") -> {
                val marker = rest[0]
                // _ داخل كلمة (snake_case) ليس مائلاً.
                val prevOk = i == 0 || !text[i - 1].isLetterOrDigit()
                val end = if (prevOk) rest.indexOf(marker, 1) else -1
                if (end > 1 && depth < 3 && !rest.substring(1, end).contains('\n')) {
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        appendInline(rest.substring(1, end), codeBackground, linkColor, depth + 1)
                    }
                    i += end + 1
                } else {
                    append(marker)
                    i++
                }
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}
