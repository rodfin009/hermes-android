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
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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

data class ChatActivityStep(
    val id: String, val kind: Kind, val title: String,
    val detail: String = "", val running: Boolean = false
) {
    enum class Kind { REASONING, TOOL, TOOL_RESULT, STATUS }
}

fun MutableList<ChatActivityStep>.applyChatActivity(event: ChatActivity) {
    fun closeReasoning() {
        val i = indexOfLast { it.kind == ChatActivityStep.Kind.REASONING && it.running }
        if (i >= 0) this[i] = this[i].copy(running = false)
    }
    when (event) {
        is ChatActivity.Reasoning -> {
            val last = lastOrNull()
            if (last?.kind == ChatActivityStep.Kind.REASONING && last.running)
                this[lastIndex] = last.copy(detail = (last.detail + event.delta).takeLast(4_000))
            else add(ChatActivityStep("reasoning-$size", ChatActivityStep.Kind.REASONING,
                "التفكير", event.delta, true))
        }
        is ChatActivity.ToolCallStarted -> {
            closeReasoning()
            val dup = any { it.kind == ChatActivityStep.Kind.TOOL && it.running &&
                ((event.id != null && it.id == event.id) || (event.id == null && it.title == event.name)) }
            if (!dup) add(ChatActivityStep(event.id ?: "tool-$size-${event.name}",
                ChatActivityStep.Kind.TOOL, event.name, "", true))
        }
        is ChatActivity.ToolCallArguments -> {
            val i = indexOfLast { it.kind == ChatActivityStep.Kind.TOOL &&
                (event.id == null || it.id == event.id) }
            if (i >= 0) {
                val s = this[i]; this[i] = s.copy(detail = (s.detail + event.delta).take(1_200))
            } else add(ChatActivityStep(event.id ?: "tool-$size",
                ChatActivityStep.Kind.TOOL, event.name ?: "أداة",
                event.delta.take(1_200), true))
        }
        is ChatActivity.ToolResult -> {
            closeReasoning()
            val i = indexOfLast { it.kind == ChatActivityStep.Kind.TOOL && it.running &&
                ((event.id != null && it.id == event.id) ||
                 (event.name != null && it.title == event.name) ||
                 (event.id == null && event.name == null)) }
            if (i >= 0) this[i] = this[i].copy(running = false)
            if (event.preview.isNotBlank()) add(ChatActivityStep("result-$size",
                ChatActivityStep.Kind.TOOL_RESULT,
                event.name?.let { "نتيجة $it" } ?: "نتيجة أداة", event.preview))
        }
        is ChatActivity.Status -> {
            closeReasoning()
            if (lastOrNull()?.title != event.text)
                add(ChatActivityStep("status-$size", ChatActivityStep.Kind.STATUS, event.text))
        }
        is ChatActivity.Event -> {
            closeReasoning()
            val t = event.detail ?: event.name
            if (lastOrNull()?.title != t)
                add(ChatActivityStep("event-$size", ChatActivityStep.Kind.STATUS, t,
                    if (event.detail != null) event.name else ""))
        }
        is ChatActivity.Finished -> {
            if (event.reason == "tool_calls") closeReasoning() else finishChatActivity()
        }
    }
}

fun MutableList<ChatActivityStep>.finishChatActivity() {
    for (i in indices) if (this[i].running) this[i] = this[i].copy(running = false)
}

/** عدد الخطوات بقواعد العربية (CLDR): خطوة/خطوتان/خطوات/خطوة. */
private fun arabicStepsLabel(count: Int): String = when {
    count <= 0 -> "لا خطوات"
    count == 1 -> "خطوة واحدة"
    count == 2 -> "خطوتان"
    count % 100 in 3..10 -> "$count خطوات"
    else -> "$count خطوة"
}

val DefaultChatSuggestions: List<String> = listOf(
    "شغّل مشروع Next.js", "لخّص ملفاتي", "جدول موجزاً صباحياً", "ابحث في الويب"
)

@Composable
fun ChatScreen(
    state: HermesUiState,
    modifier: Modifier = Modifier.fillMaxSize(),
    activity: List<ChatActivityStep> = emptyList(),
    onStop: (() -> Unit)? = null,
    onNewChat: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    suggestions: List<String> = DefaultChatSuggestions
) {
    ChatPanel(
        messages = state.messages, busy = state.chatBusy,
        onSend = { state.sendChat(it) }, modifier = modifier,
        activity = activity, onStop = onStop,
        onNewChat = onNewChat ?: { state.newChat() },
        provider = state.provider, modelName = state.modelName,
        onOpenSettings = onOpenSettings, suggestions = suggestions
    )
}

@Composable
fun ChatPanel(
    messages: List<ChatMessage>,
    busy: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    activity: List<ChatActivityStep> = emptyList(),
    onStop: (() -> Unit)? = null,
    onNewChat: (() -> Unit)? = null,
    provider: String = "",
    modelName: String = "",
    onOpenSettings: (() -> Unit)? = null,
    suggestions: List<String> = DefaultChatSuggestions
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showActivity = activity.isNotEmpty()
    val showTypingRow = busy && messages.lastOrNull()?.fromUser == true
    val lastAssistantIndex = messages.indexOfLast { !it.fromUser }
    // ✨ التفكير/الأدوات تظهر فوق فقاعة الوكيل الجارية (أو فوق صف الكتابة).
    val activityInline = showActivity && lastAssistantIndex >= 0 &&
        lastAssistantIndex == messages.lastIndex
    val activityAtEnd = showActivity && !activityInline
    val totalItems = messages.size + (if (activityAtEnd) 1 else 0) +
        (if (showTypingRow) 1 else 0)

    // القاع الحقيقي: آخر عنصر مرئي ونهايته داخل نافذة العرض — لا يكفي
    // أن يكون مرئياً، فقد يكون أطول من الشاشة ونهايته بعيدة تحتها.
    val atBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            if (info.totalItemsCount == 0) true
            else {
                val last = info.visibleItemsInfo.lastOrNull()
                last != null && last.index >= info.totalItemsCount - 1 &&
                    last.offset + last.size <= info.viewportEndOffset + 8
            }
        }
    }
    var stickToBottom by remember { mutableStateOf(true) }
    var userDragging by remember { mutableStateOf(false) }
    // سحب المستخدم نفسه يفك الالتصاق فوراً (لا التمرير البرمجي)،
    // فلا نقفز للأسفل أثناء قراءته؛ والعودة للقاع تعيد الالتصاق.
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    userDragging = true
                    stickToBottom = false
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    userDragging = false
                    if (atBottom) stickToBottom = true
                }
            }
        }
    }
    LaunchedEffect(atBottom, userDragging) {
        if (atBottom && !userDragging) stickToBottom = true
    }
    val lastTextLength = messages.lastOrNull()?.text?.length ?: 0
    val lastDetailLength = activity.lastOrNull()?.detail?.length ?: 0
    LaunchedEffect(totalItems, lastTextLength, activity.size, lastDetailLength) {
        if (totalItems == 0) {
            stickToBottom = true
        } else if (stickToBottom && !userDragging) {
            // scrollToItem يركّب آخر عنصر ويقيسه، وscrollBy(MAX) ينزل
            // لنهايته الفعلية حتى لو كان أطول من الشاشة.
            listState.scrollToItem(totalItems - 1)
            listState.scrollBy(Float.MAX_VALUE)
        }
    }

    val density = LocalDensity.current
    var bottomBarHeightPx by remember { mutableIntStateOf(with(density) { 96.dp.roundToPx() }) }
    val bottomBarHeight = with(density) { bottomBarHeightPx.toDp() }
    val showSuggestions = messages.size == 1 && !busy && suggestions.isNotEmpty()

    Box(modifier.imePadding()) {
        if (messages.isEmpty()) {
            WelcomeEmpty(
                suggestions = suggestions, enabled = !busy,
                bottomPadding = bottomBarHeight + 16.dp, onPick = onSend
            )
        } else {
            LazyColumn(
                state = listState, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 12.dp,
                    bottom = bottomBarHeight + 16.dp
                )
            ) {
                itemsIndexed(messages, key = { idx, _ -> "msg-$idx" }) { index, msg ->
                    val prev = messages.getOrNull(index - 1)
                    val grouped = prev != null && prev.fromUser == msg.fromUser
                    val isPlaceholder = !msg.fromUser && index == messages.lastIndex &&
                        busy && (msg.text.isBlank() || msg.text == "…")
                    val activityHere = activityInline && index == lastAssistantIndex
                    Box(
                        Modifier.animateItem(
                            fadeInSpec = tween(220), placementSpec = tween(220),
                            fadeOutSpec = tween(180)
                        ).padding(top = if (index == 0) 0.dp else if (grouped) 4.dp else 14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (activityHere) {
                                ActivityPanel(activity = activity, busy = busy)
                            }
                            MessageRow(
                                msg = msg,
                                showHeader = !msg.fromUser && prev?.fromUser != false,
                                typing = isPlaceholder
                            )
                        }
                    }
                }
                if (activityAtEnd) {
                    item(key = "activity-end") {
                        Box(
                            Modifier.animateItem(
                                fadeInSpec = tween(220), placementSpec = tween(220),
                                fadeOutSpec = tween(180)
                            ).padding(top = 14.dp, start = 42.dp)
                        ) {
                            ActivityPanel(activity = activity, busy = busy)
                        }
                    }
                }
                if (showTypingRow) {
                    item(key = "typing") {
                        Box(
                            Modifier.animateItem(
                                fadeInSpec = tween(220), placementSpec = tween(220),
                                fadeOutSpec = tween(180)
                            ).padding(top = 14.dp)
                        ) {
                            MessageRow(
                                msg = ChatMessage(false, ""),
                                showHeader = true, typing = true
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = !atBottom && !stickToBottom && messages.isNotEmpty(),
                enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.85f),
                exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.85f),
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = bottomBarHeight + 10.dp)
            ) {
                Surface(
                    onClick = {
                        stickToBottom = true
                        scope.launch {
                            if (totalItems > 0) {
                                listState.animateScrollToItem(totalItems - 1)
                                if (stickToBottom) listState.scrollBy(Float.MAX_VALUE)
                            }
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(48.dp)
                        .semantics { contentDescription = "النزول إلى آخر رسالة" }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        HermesIcon(HermesIcons.Expand, "النزول إلى آخر رسالة",
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .onSizeChanged { bottomBarHeightPx = it.height }
        ) {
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
                                HermesIcon(suggestionIcon(suggestion),
                                    suggestionIconLabel(suggestion),
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.primary)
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
                busy = busy, onSend = onSend, onStop = onStop,
                provider = provider, modelName = modelName,
                onNewChat = onNewChat, onOpenSettings = onOpenSettings
            )
        }
    }
}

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

@Composable
private fun WelcomeEmpty(
    suggestions: List<String>, enabled: Boolean,
    bottomPadding: Dp, onPick: (String) -> Unit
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
            HermesIcon(HermesIcons.Bot, "Hermes",
                modifier = Modifier.size(36.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer)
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
                            HermesIcon(suggestionIcon(suggestion),
                                suggestionIconLabel(suggestion),
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer)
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
 * حبة الإدخال العائمة: شريحة نموذج قابلة للضغط أعلاها تفتح المزوّدين،
 * وحقل نص متعدد الأسطر، وزر جلسة جديدة، وزر إرسال/إيقاف/تحميل.
 */
@Composable
private fun ChatInputBar(
    busy: Boolean,
    onSend: (String) -> Unit,
    onStop: (() -> Unit)?,
    provider: String,
    modelName: String,
    onNewChat: (() -> Unit)?,
    onOpenSettings: (() -> Unit)?
) {
    var input by rememberSaveable { mutableStateOf("") }
    fun submit() {
        val text = input.trim()
        if (text.isNotEmpty() && !busy) { onSend(text); input = "" }
    }
    val chipText = listOf(provider, modelName)
        .filter { it.isNotBlank() }.joinToString(" · ")
        .ifBlank { "اختر المزوّد والنموذج" }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column {
            run {
                Row(
                    Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = { onOpenSettings?.invoke() },
                        enabled = onOpenSettings != null,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.heightIn(min = 32.dp).semantics {
                            contentDescription =
                                "المزوّد والنموذج: $chipText — اضغط للتغيير"
                            role = Role.Button
                        }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HermesIcon(HermesIcons.Bot, "النموذج",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary)
                            Text(chipText, style = MaterialTheme.typography.labelMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (onOpenSettings != null) {
                                HermesIcon(HermesIcons.Expand, "تغيير المزوّد",
                                    modifier = Modifier.size(12.dp).rotate(90f),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.padding(
                    start = 6.dp, end = 6.dp,
                    top = if (chipText.isBlank()) 6.dp else 4.dp, bottom = 6.dp
                ),
                verticalAlignment = Alignment.Bottom
            ) {
                if (onNewChat != null) {
                    // متاح أثناء البث أيضاً: newChat يوقف البث بأمان أولاً.
                    IconButton(onClick = onNewChat,
                        modifier = Modifier.size(48.dp)) {
                        HermesIcon(HermesIcons.NewChat, "جلسة جديدة",
                            modifier = Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.primary)
                    }
                } else Spacer(Modifier.width(12.dp))
                Box(
                    Modifier.weight(1f).padding(vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (input.isEmpty()) {
                        Text("اكتب لـ Hermes…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth()
                            .semantics { contentDescription = "رسالة إلى Hermes" }
                            .onPreviewKeyEvent { event ->
                                if (event.key == Key.Enter &&
                                    event.type == KeyEventType.KeyDown &&
                                    !event.isShiftPressed
                                ) { submit(); true } else false
                            },
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp, lineHeight = 24.sp
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        maxLines = 6,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences
                        )
                    )
                }
                Spacer(Modifier.width(8.dp))
                SendStopButton(busy = busy, canSend = input.isNotBlank(),
                    onSend = { submit() }, onStop = onStop)
            }
        }
    }
}

private enum class SendButtonState { SEND, STOP, LOADING }

@Composable
private fun SendStopButton(
    busy: Boolean, canSend: Boolean,
    onSend: () -> Unit, onStop: (() -> Unit)?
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
                modifier = Modifier.size(48.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            ) {
                HermesIcon(HermesIcons.Stop, "إيقاف الرد", modifier = Modifier.size(20.dp))
            }
            SendButtonState.LOADING -> FilledIconButton(
                onClick = {}, enabled = false,
                modifier = Modifier.size(48.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                SpinningIcon(HermesIcons.Loading, "جارٍ الرد",
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.primary)
            }
            SendButtonState.SEND -> FilledIconButton(
                onClick = onSend, enabled = canSend,
                modifier = Modifier.size(48.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                HermesIcon(HermesIcons.SendUp, "إرسال", modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun SpinningIcon(
    icon: Int, contentDescription: String?,
    modifier: Modifier = Modifier, tint: Color
) {
    val transition = rememberInfiniteTransition(label = "loadingSpin")
    val angle by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loadingAngle"
    )
    HermesIcon(icon, contentDescription, modifier = modifier.rotate(angle), tint = tint)
}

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
                    shape = bubbleShape, color = Color.Transparent,
                    contentColor = Color.White,
                    modifier = Modifier.widthIn(max = bubbleMax)
                        .clip(bubbleShape).background(hermesUserBubbleBrush())
                ) {
                    SelectionContainer {
                        Text(msg.text,
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White)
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
                        HermesIcon(HermesIcons.Bot, "Hermes",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                } else Spacer(Modifier.size(32.dp))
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
                            if (typing) TypingDots() else MarkdownText(msg.text)
                        }
                    }
                }
            }
        }
    }
}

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
                initialValue = 0.25f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(650),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * 160)
                ),
                label = "dot$index"
            )
            Box(
                Modifier.size(8.dp).offset(y = (-2f * a).dp).scale(0.85f + 0.2f * a)
                    .alpha(a).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun ActivityPanel(activity: List<ChatActivityStep>, busy: Boolean) {
    var expanded by remember { mutableStateOf(false) }
    val runningStep = activity.lastOrNull { it.running }
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220), label = "chevron"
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
    val stepsLabel = arabicStepsLabel(activity.size)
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
                    SpinningIcon(HermesIcons.Loading, "جارٍ العمل",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary)
                } else {
                    HermesIcon(HermesIcons.Selected, "اكتمل نشاط الوكيل",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (busy) "Hermes يعمل…" else "نشاط الوكيل",
                        style = MaterialTheme.typography.labelLarge)
                    if (summary.isNotBlank()) {
                        Text(summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text(stepsLabel, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                HermesIcon(HermesIcons.Expand,
                    if (expanded) "طي" else "توسيع",
                    modifier = Modifier.size(22.dp).rotate(chevron),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                SpinningIcon(HermesIcons.Loading, "جارية: $stepIconLabel",
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.primary)
            } else {
                HermesIcon(stepIcon, stepIconLabel,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            var detailOpen by remember(step.id) { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().then(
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
                ).padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(step.title, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f))
                if (step.detail.isNotBlank()) {
                    HermesIcon(
                        if (detailOpen) HermesIcons.Collapse else HermesIcons.Expand,
                        if (detailOpen) "إخفاء" else "إظهار",
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            maxLines = 8, overflow = TextOverflow.Ellipsis
                        )
                        ChatActivityStep.Kind.STATUS -> Text(
                            step.detail,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private sealed interface MdSegment {
    data class Text(val markdown: String) : MdSegment
    data class Code(val language: String, val code: String) : MdSegment
}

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
                code.appendLine(lines[i]); i++
            }
            if (i < lines.size) i++
            segments += MdSegment.Code(language, code.toString().trimEnd('\n'))
        } else { text.appendLine(lines[i]); i++ }
    }
    flushText()
    return segments
}

@Composable
private fun MarkdownText(source: String) {
    val color = MaterialTheme.colorScheme.onSurface
    if (source.length > 30_000) {
        SelectionContainer { Text(source, style = MaterialTheme.typography.bodyLarge, color = color) }
        return
    }
    val segments = remember(source) { splitFencedCode(source) }
    val colors = markdownColor(
        text = color,
        inlineCodeBackground = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        dividerColor = MaterialTheme.colorScheme.outlineVariant
    )
    val typography = markdownTypography(
        h1 = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
        h2 = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
        h3 = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
        paragraph = MaterialTheme.typography.bodyLarge
    )
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            segments.forEachIndexed { index, segment ->
                key(index, segment is MdSegment.Code) {
                    when (segment) {
                        is MdSegment.Code -> CodeBlock(segment.language, segment.code)
                        is MdSegment.Text -> Markdown(
                            content = segment.markdown,
                            colors = colors, typography = typography
                        )
                    }
                }
            }
        }
    }
}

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
            Text(language.ifBlank { "code" },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = Color(0xFF9FB4D8),
                modifier = Modifier.weight(1f))
            TextButton(
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("code", code))
                    copied = true
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                HermesIcon(if (copied) HermesIcons.Check else HermesIcons.Copy,
                    if (copied) "نُسخ الكود" else "نسخ الكود",
                    modifier = Modifier.size(16.dp),
                    tint = Color(0xFFD6E4FF))
                Spacer(Modifier.width(6.dp))
                Text(if (copied) "نُسخ" else "نسخ",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFD6E4FF))
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(code,
                modifier = Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = fontSize.sp, lineHeight = (fontSize + 6).sp
                ),
                fontFamily = FontFamily.Monospace,
                color = Color(0xFFD6E4FF))
        }
    }
}