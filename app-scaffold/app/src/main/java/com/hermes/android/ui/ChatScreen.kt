// ===== app-scaffold/app/src/main/java/com/hermes/android/ui/ChatScreen.kt =====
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
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hermes.android.net.ChatActivity
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChatActivityStep(
    val id: String,
    val kind: Kind,
    val title: String,
    val detail: String = "",
    val result: String = "",
    val running: Boolean = false
) {
    enum class Kind { REASONING, TOOL, STATUS }
}

fun MutableList<ChatActivityStep>.applyChatActivity(event: ChatActivity) {
    fun closeReasoning() {
        val i = indexOfLast { it.kind == ChatActivityStep.Kind.REASONING && it.running }
        if (i >= 0) this[i] = this[i].copy(running = false)
    }

    when (event) {
        is ChatActivity.Reasoning -> {
            val last = lastOrNull()
            if (last?.kind == ChatActivityStep.Kind.REASONING && last.running) {
                this[lastIndex] = last.copy(
                    detail = (last.detail + event.delta).takeLast(4_000)
                )
            } else {
                add(
                    ChatActivityStep(
                        "reasoning-$size",
                        ChatActivityStep.Kind.REASONING,
                        "التفكير",
                        event.delta,
                        running = true
                    )
                )
            }
        }

        is ChatActivity.ToolCallStarted -> {
            closeReasoning()
            val dup = any {
                it.kind == ChatActivityStep.Kind.TOOL && it.running &&
                    ((event.id != null && it.id == event.id) ||
                        (event.id == null && it.title == event.name))
            }
            if (!dup) {
                add(
                    ChatActivityStep(
                        event.id ?: "tool-$size-${event.name}",
                        ChatActivityStep.Kind.TOOL,
                        event.name,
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
                val s = this[i]
                this[i] = s.copy(detail = (s.detail + event.delta).take(1_200))
            } else {
                add(
                    ChatActivityStep(
                        event.id ?: "tool-$size",
                        ChatActivityStep.Kind.TOOL,
                        event.name ?: "أداة",
                        event.delta.take(1_200),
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
            if (i >= 0) {
                this[i] = this[i].copy(
                    running = false,
                    result = event.preview.take(2_000)
                )
            } else if (event.preview.isNotBlank()) {
                add(
                    ChatActivityStep(
                        "result-$size",
                        ChatActivityStep.Kind.TOOL,
                        event.name ?: "أداة",
                        result = event.preview.take(2_000)
                    )
                )
            }
        }

        is ChatActivity.Status -> {
            closeReasoning()
            if (lastOrNull()?.title != event.text) {
                add(
                    ChatActivityStep(
                        "status-$size",
                        ChatActivityStep.Kind.STATUS,
                        event.text
                    )
                )
            }
        }

        is ChatActivity.Event -> {
            closeReasoning()
            val t = event.detail ?: event.name
            if (lastOrNull()?.title != t) {
                add(
                    ChatActivityStep(
                        "event-$size",
                        ChatActivityStep.Kind.STATUS,
                        t,
                        if (event.detail != null) event.name else ""
                    )
                )
            }
        }

        is ChatActivity.Finished -> {
            if (event.reason == "tool_calls") closeReasoning()
            else finishChatActivity()
        }
    }
}

fun MutableList<ChatActivityStep>.finishChatActivity() {
    for (i in indices) {
        if (this[i].running) this[i] = this[i].copy(running = false)
    }
}

private fun secondsLabel(s: Int): String = when {
    s <= 1 -> "ثانية واحدة"
    s == 2 -> "ثانيتين"
    s in 3..10 -> "$s ثوانٍ"
    else -> "$s ثانية"
}

private fun toolsLabel(n: Int): String = when {
    n == 1 -> "أداة واحدة"
    n == 2 -> "أداتين"
    n in 3..10 -> "$n أدوات"
    else -> "$n أداة"
}

val DefaultChatSuggestions: List<String> = listOf(
    "شغّل مشروع Next.js",
    "لخّص ملفاتي",
    "جدول موجزاً صباحياً",
    "ابحث في الويب"
)

@Composable
fun ChatScreen(
    state: HermesUiState,
    modifier: Modifier = Modifier.fillMaxSize(),
    onStop: (() -> Unit)? = null,
    onOpenOptions: () -> Unit = {},
    onPreviewExpand: () -> Unit = {},
    onReasoningClick: () -> Unit = {},
    suggestions: List<String> = DefaultChatSuggestions
) {
    val spec = state.reasoningSpec()
    val reasoningLabel = if (spec == ReasoningSpec.None) null
    else ReasoningCatalog.labelOf(state.reasoningLevel.ifBlank { spec.default })

    ChatPanel(
        messages = state.messages,
        busy = state.chatBusy,
        onSend = { state.sendChat(it) },
        modifier = modifier,
        providerId = state.providerId(),
        providerName = state.provider,
        modelName = state.modelName,
        onStop = onStop,
        onOpenOptions = onOpenOptions,
        previewCard = state.previewCard,
        previewOpen = state.previewOpen,
        previewReloads = state.previewReloads,
        onPreviewExpand = onPreviewExpand,
        onPreviewDismiss = { state.dismissPreviewCard() },
        onPreviewRefresh = { state.refreshPreview() },
        reasoningLabel = reasoningLabel,
        onReasoningClick = onReasoningClick,
        suggestions = suggestions,
        onRetry = { state.retryReply(it) }
    )
}

@Composable
fun ChatPanel(
    messages: List<ChatMessage>,
    busy: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    providerId: String = "",
    providerName: String = "",
    modelName: String = "",
    onStop: (() -> Unit)? = null,
    onOpenOptions: () -> Unit = {},
    previewCard: PreviewCard? = null,
    previewOpen: Boolean = false,
    previewReloads: Int = 0,
    onPreviewExpand: () -> Unit = {},
    onPreviewDismiss: () -> Unit = {},
    onPreviewRefresh: () -> Unit = {},
    reasoningLabel: String? = null,
    onReasoningClick: () -> Unit = {},
    suggestions: List<String> = DefaultChatSuggestions,
    onRetry: (Long) -> Unit = {}
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val totalItems = messages.size + (if (previewCard != null) 1 else 0)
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

    val lastMsg = messages.lastOrNull()
    val lastTextLength = lastMsg?.text?.length ?: 0
    val lastStepsSize = lastMsg?.steps?.size ?: 0
    val lastDetailLength = lastMsg?.steps?.lastOrNull()?.detail?.length ?: 0
    LaunchedEffect(totalItems, lastTextLength, lastStepsSize, lastDetailLength) {
        if (totalItems == 0) stickToBottom = true
        else if (stickToBottom && !userDragging) {
            listState.scrollToItem(totalItems - 1)
            listState.scrollBy(Float.MAX_VALUE)
        }
    }

    val density = LocalDensity.current
    var bottomBarHeightPx by remember {
        mutableIntStateOf(with(density) { 88.dp.roundToPx() })
    }
    val bottomBarHeight = with(density) { bottomBarHeightPx.toDp() }

    // IMPORTANT: IME/navigation insets are applied once at the root. The
    // bottom bar itself has no inset padding, and its measured height does not
    // include the keyboard. This removes the huge gap that appeared when the
    // keyboard opened.
    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
    ) {
        if (messages.isEmpty()) {
            WelcomeEmpty(
                suggestions = suggestions,
                enabled = !busy,
                bottomPadding = bottomBarHeight + 16.dp,
                providerId = providerId,
                providerName = providerName,
                onPick = onSend
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = bottomBarHeight + 16.dp
                )
            ) {
                itemsIndexed(messages, key = { _, m -> m.id }) { index, msg ->
                    val prev = messages.getOrNull(index - 1)
                    val grouped = prev != null && prev.fromUser == msg.fromUser
                    Box(
                        Modifier
                            .animateItem(
                                fadeInSpec = tween(220),
                                placementSpec = tween(220),
                                fadeOutSpec = tween(180)
                            )
                            .padding(
                                top = when {
                                    index == 0 -> 0.dp
                                    grouped -> 6.dp
                                    else -> 18.dp
                                }
                            )
                    ) {
                        if (msg.fromUser) {
                            UserBubble(msg)
                        } else {
                            AssistantTurn(
                                msg = msg,
                                showHeader = prev?.fromUser != false,
                                providerId = providerId,
                                providerName = providerName,
                                modelName = modelName,
                                onRetry = onRetry
                            )
                        }
                    }
                }

                if (previewCard != null) {
                    item(key = "preview-card-${previewCard.port}") {
                        Box(
                            Modifier
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = tween(220),
                                    fadeOutSpec = tween(180)
                                )
                                .padding(top = 14.dp)
                        ) {
                            PreviewInlineCard(
                                previewCard,
                                previewOpen,
                                previewReloads,
                                onPreviewExpand,
                                onPreviewDismiss,
                                onPreviewRefresh
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !atBottom && !stickToBottom && messages.isNotEmpty(),
            enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.85f),
            exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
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
                modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "النزول إلى آخر رسالة" }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    HermesIcon(
                        HermesIcons.ScrollBottom,
                        "النزول إلى آخر رسالة",
                        modifier = Modifier.size(24.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            ChatInputBar(
                busy = busy,
                onSend = onSend,
                onStop = onStop,
                onOpenOptions = onOpenOptions,
                reasoningLabel = reasoningLabel,
                onReasoningClick = onReasoningClick,
                modifier = Modifier.onSizeChanged { bottomBarHeightPx = it.height }
            )
        }
    }
}

private fun suggestionIcon(s: String): Int = when {
    "Next" in s || "مشروع" in s -> HermesIcons.Code
    "ملفات" in s || "لخّص" in s -> HermesIcons.Folder
    "جدول" in s || "موجز" in s || "صباح" in s -> HermesIcons.Cron
    "ابحث" in s || "ويب" in s -> HermesIcons.Globe
    else -> HermesIcons.Skills
}

/**
 * The only empty state for chat.
 * Provider logo is used instead of a robot illustration.
 */
@Composable
private fun WelcomeEmpty(
    suggestions: List<String>,
    enabled: Boolean,
    bottomPadding: Dp,
    providerId: String,
    providerName: String,
    onPick: (String) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = bottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Appear {
            ProviderLogo(
                providerId = providerId.ifBlank { "custom" },
                displayName = providerName.ifBlank { "Hermes" },
                size = 80.dp
            )
        }
        Appear(60) {
            Text("مرحباً، أنا Hermes", style = MaterialTheme.typography.headlineSmall)
        }
        Appear(120) {
            Text(
                "وكيل يعمل داخل Ubuntu على هاتفك: يبني المشاريع، ينفّذ الأدوات، ويجدول المهام في الخلفية.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(8.dp))
        suggestions.forEachIndexed { index, suggestion ->
            Appear(delayMillis = 180 + index * 60) {
                Surface(
                    onClick = { if (enabled) onPick(suggestion) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .semantics {
                            contentDescription = suggestion
                            role = Role.Button
                        }
                ) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HermesIconTile(
                            suggestionIcon(suggestion),
                            null,
                            size = 40.dp,
                            iconSize = 20.dp,
                            active = true
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            suggestion,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        HermesForwardChevron()
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatInputBar(
    busy: Boolean,
    onSend: (String) -> Unit,
    onStop: (() -> Unit)?,
    onOpenOptions: () -> Unit,
    reasoningLabel: String?,
    onReasoningClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var input by rememberSaveable { mutableStateOf("") }

    fun submit() {
        val t = input.trim()
        if (t.isNotEmpty() && !busy) {
            onSend(t)
            input = ""
        }
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
        ),
        shadowElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            HermesIconButton(
                HermesIcons.Add,
                "خيارات المحادثة والنموذج",
                onOpenOptions,
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.primary
            )

            Box(
                Modifier
                    .weight(1f)
                    .padding(vertical = 12.dp),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "رسالة إلى Hermes" }
                        .onPreviewKeyEvent { e ->
                            if (e.key == Key.Enter && e.type == KeyEventType.KeyDown &&
                                !e.isShiftPressed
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
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(onSend = { submit() })
                )
            }

            if (reasoningLabel != null) {
                Surface(
                    onClick = onReasoningClick,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .heightIn(min = 40.dp)
                        .semantics {
                            contentDescription = "مستوى التفكير: $reasoningLabel — اضغط للتبديل"
                            role = Role.Button
                        }
                ) {
                    Column(
                        Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .widthIn(min = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        HermesIcon(
                            HermesIcons.Thinking,
                            null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            reasoningLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
            } else {
                Spacer(Modifier.width(6.dp))
            }

            SendStopButton(busy, input.isNotBlank(), { submit() }, onStop)
        }
    }
}

private enum class SendButtonState { SEND, STOP, LOADING }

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
            (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.8f))
                .togetherWith(fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.8f))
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
                HermesIcon(HermesIcons.Stop, "إيقاف الرد", modifier = Modifier.size(20.dp))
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
                    "جارٍ الرد",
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
                HermesIcon(HermesIcons.SendUp, "إرسال", modifier = Modifier.size(22.dp))
            }
        }
    }
}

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
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "loadingAngle"
    )
    HermesIcon(icon, contentDescription, modifier = modifier.rotate(angle), tint = tint)
}

@Composable
private fun UserBubble(msg: ChatMessage) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bubbleMax = maxWidth * 0.85f
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            val shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomEnd = 6.dp,
                bottomStart = 18.dp
            )
            Surface(
                shape = shape,
                color = Color.Transparent,
                contentColor = Color.White,
                modifier = Modifier
                    .widthIn(max = bubbleMax)
                    .clip(shape)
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
    }
}

/**
 * Assistant turn:
 *  - no robot avatar;
 *  - provider logo only;
 *  - thinking is a single expandable line, not a bordered box.
 */
@Composable
private fun AssistantTurn(
    msg: ChatMessage,
    showHeader: Boolean,
    providerId: String,
    providerName: String,
    modelName: String,
    onRetry: (Long) -> Unit
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (showHeader) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProviderLogo(providerId, providerName, size = 26.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        modelName.ifBlank { providerName.ifBlank { "Hermes" } },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (providerName.isNotBlank() && modelName.isNotBlank()) {
                        Text(
                            providerName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (msg.steps.isNotEmpty()) ThinkingPanel(msg)

        when {
            msg.isError -> ErrorTurn(msg, onRetry)
            msg.text.isNotBlank() -> MarkdownText(msg.text)
            !msg.done && msg.steps.isEmpty() -> TypingDots()
        }

        if (msg.done && msg.text.isNotBlank() && !msg.isError) {
            MessageActions(msg)
        }
    }
}

@Composable
private fun ErrorTurn(msg: ChatMessage, onRetry: (Long) -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(HermesRadius.lg),
        color = c.errorContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, c.error.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(HermesSpacing.md),
            verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
            ) {
                HermesIcon(
                    HermesIcons.Warning,
                    null,
                    modifier = Modifier.size(18.dp),
                    tint = c.error
                )
                Text(
                    "تعذّر إكمال الرد",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.error,
                    fontWeight = FontWeight.Bold
                )
            }
            SelectionContainer {
                Text(
                    msg.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.onSurface
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                TextButton(
                    onClick = { onRetry(msg.id) },
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .semantics {
                            contentDescription = "إعادة محاولة الرد"
                            role = Role.Button
                        }
                ) {
                    HermesIcon(
                        HermesIcons.Retry,
                        null,
                        modifier = Modifier.size(16.dp),
                        tint = c.error
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("إعادة المحاولة", color = c.error, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun MessageActions(msg: ChatMessage) {
    val context = LocalContext.current
    var copied by remember(msg.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }
    val time = remember(msg.at) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.at))
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
    ) {
        TextButton(
            onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("hermes-reply", msg.text))
                copied = true
            },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier
                .heightIn(min = 36.dp)
                .semantics {
                    contentDescription = if (copied) "نُسخ الرد" else "نسخ الرد"
                }
        ) {
            HermesIcon(
                if (copied) HermesIcons.Check else HermesIcons.Copy,
                null,
                modifier = Modifier.size(14.dp),
                tint = if (copied) MaterialTheme.semanticColors.success
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (copied) "نُسخ" else "نسخ",
                style = MaterialTheme.typography.labelSmall,
                color = if (copied) MaterialTheme.semanticColors.success
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (msg.stopped) {
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Text(
                    "أُوقف يدوياً",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.weight(1f))
        Text(
            time,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * One-line thinking summary with a chevron. Expanded content is plain,
 * borderless text, matching a modern chat UI.
 */
@Composable
private fun ThinkingPanel(msg: ChatMessage) {
    val steps = msg.steps
    val running = !msg.done && steps.any { it.running }
    var toggled by remember(msg.id) { mutableStateOf<Boolean?>(null) }
    val expanded = toggled ?: running
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "thinkChevron"
    )

    val toolCount = steps.count { it.kind == ChatActivityStep.Kind.TOOL }
    val hasReasoning = steps.any { it.kind == ChatActivityStep.Kind.REASONING }
    val summary = buildList {
        if (hasReasoning) add("تفكير")
        if (toolCount > 0) add(toolsLabel(toolCount))
        if (msg.thinkingMs > 0) {
            add(secondsLabel((msg.thinkingMs / 1000L).toInt().coerceAtLeast(1)))
        }
    }.joinToString(" · ")

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { toggled = !expanded }
                .padding(vertical = 6.dp)
                .semantics {
                    contentDescription = if (expanded) "إخفاء التفكير" else "عرض التفكير"
                    role = Role.Button
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            HermesIcon(
                HermesIcons.Thinking,
                null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (running) "يفكّر الآن" else "التفكير",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (summary.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            HermesIcon(
                HermesIcons.Expand,
                null,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(chevron),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(160))
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 23.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                steps.forEach { step ->
                    when (step.kind) {
                        ChatActivityStep.Kind.REASONING -> {
                            Text(
                                step.detail.ifBlank { "…" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        ChatActivityStep.Kind.TOOL -> {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    HermesIcon(
                                        HermesIcons.Tool,
                                        null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        step.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (step.running) {
                                        Text(
                                            "يعمل…",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (step.detail.isNotBlank()) {
                                    Text(
                                        step.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (step.result.isNotBlank()) {
                                    Text(
                                        "النتيجة: ${step.result}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        ChatActivityStep.Kind.STATUS -> {
                            Text(
                                step.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(3) { i ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(i * 120)
                ),
                label = "dot$i"
            )
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
                    )
            )
        }
    }
}

@Composable
private fun MarkdownText(text: String) {
    SelectionContainer {
        Markdown(
            content = text,
            colors = markdownColor(
                text = MaterialTheme.colorScheme.onSurface
            ),
            typography = markdownTypography(
                text = MaterialTheme.typography.bodyLarge
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}