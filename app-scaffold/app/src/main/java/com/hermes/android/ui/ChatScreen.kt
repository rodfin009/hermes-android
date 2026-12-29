package com.hermes.android.ui

import android.content.ClipData
import androidx.annotation.DrawableRes
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hermes.android.net.ChatActivity
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class ChatActivityStep(
    val id: String,
    val kind: Kind,
    val title: String,
    val detail: String = "",
    val result: String = "",
    val running: Boolean = false,
    val failed: Boolean = false
) { enum class Kind { REASONING, TOOL, STATUS } }

/** استنتاج فشل أداة من نص نتيجتها — فشل صريح فقط، لا تخمين على نتائج عادية. */
fun inferToolFailure(preview: String): Boolean {
    val t = preview.trim().lowercase()
    if (t.isEmpty()) return false
    if (Regex("""\"(error|failed|failure)\"\s*:\s*(true|\"|\{)""").containsMatchIn(t)) return true
    if (Regex("""exit[_ ]?code\s*[:=]?\s*[1-9]""").containsMatchIn(t)) return true
    return listOf(
        "traceback (most recent call last)", "exception:", "error:", "failed:",
        "command not found", "permission denied", "no such file or directory",
        "خطأ:", "فشل:", "تعذّر", "تعذّر"
    ).any { t.startsWith(it) || t.contains("\n$it") }
}

/** يغلق كل أداة ما تزال «قيد التنفيذ» — عودة التفكير/حالة/أداة جديدة تعني أن السابقة انتهت. */
fun MutableList<ChatActivityStep>.closeRunningTools(exceptId: String? = null) {
    for (i in indices) {
        val step = this[i]
        if (step.kind == ChatActivityStep.Kind.TOOL && step.running && step.id != exceptId) {
            this[i] = step.copy(running = false)
        }
    }
}

/** بدء نص الرد يعني انتهاء التفكير: أغلقه حتى لا يبقى «يفكّر…» أثناء الكتابة. */
fun MutableList<ChatActivityStep>.closeRunningReasoning() {
    for (i in indices) {
        val step = this[i]
        if (step.kind == ChatActivityStep.Kind.REASONING && step.running) {
            this[i] = step.copy(running = false)
        }
    }
}

/** يغلق كل ما يزال «قيد التنفيذ» — يُستدعى عند نهاية البثّ أو عند اكتمال النصّ. */
fun MutableList<ChatActivityStep>.finishChatActivity() {
    for (i in indices) if (this[i].running) this[i] = this[i].copy(running = false)
}

/** Regression guard: a completed tool is never left spinning; a tool followed by
 *  reasoning/status is closed; parallel tools without an intervening non-tool stay open. */
fun MutableList<ChatActivityStep>.enforceToolCompletionGuards() {
    for (i in indices) {
        val s = this[i]
        if (s.kind == ChatActivityStep.Kind.TOOL && s.running &&
            (s.result.isNotBlank() || s.failed)) {
            this[i] = s.copy(running = false)
        }
    }
    var sawNonToolAfter = false
    for (i in indices.reversed()) {
        val s = this[i]
        when (s.kind) {
            ChatActivityStep.Kind.REASONING,
            ChatActivityStep.Kind.STATUS -> sawNonToolAfter = true
            ChatActivityStep.Kind.TOOL -> if (sawNonToolAfter && s.running) {
                this[i] = s.copy(running = false)
            }
        }
    }
}


fun MutableList<ChatActivityStep>.applyChatActivity(event: ChatActivity) {
    fun closeReasoning() {
        val i = indexOfLast { it.kind == ChatActivityStep.Kind.REASONING && it.running }
        if (i >= 0) this[i] = this[i].copy(running = false)
    }

    /** تطابق بالمعرّف أولاً ثم بالاسم؛ runningOnly يقيّد على الأدوات الجارية. */
    fun findToolIndex(id: String?, name: String?, runningOnly: Boolean): Int {
        if (id != null) {
            val byId = indexOfLast {
                it.kind == ChatActivityStep.Kind.TOOL &&
                    (!runningOnly || it.running) && it.id == id
            }
            if (byId >= 0) return byId
        }
        if (name != null) {
            val byName = indexOfLast {
                it.kind == ChatActivityStep.Kind.TOOL &&
                    (!runningOnly || it.running) && it.title == name
            }
            if (byName >= 0) return byName
        }
        return -1
    }

    /**
     * نتيجة أداة: تُغلق الأداة الجارية المطابقة (id ثم name)، أو تُلحق بأداة أُغلقت
     * سابقاً بسبب تفكير/حالة/أداة جديدة، أو تُنسب لأقدم أداة جارية عند غياب/اختلاف
     * المعرّف، وأخيراً تُسجّل خطوة نتيجة مكتملة حتى لا تضيع النتيجة ولا يبقى دوّار.
     */
    fun attachToolResult(id: String?, name: String?, preview: String) {
        val failed = inferToolFailure(preview)
        var i = findToolIndex(id, name, runningOnly = true)
        if (i < 0) i = findToolIndex(id, name, runningOnly = false)
        if (i >= 0) {
            // نتيجة فارغة تُغلق الأداة أيضاً — لا دوّار بلا نهاية.
            this[i] = this[i].copy(
                running = false, result = preview.take(2_000),
                failed = this[i].failed || failed
            )
            return
        }
        // لا تطابق (خادم أسقط/بدّل المعرّف): أغلق أقدم أداة جارية بدل تركها تدور.
        i = indexOfFirst { it.kind == ChatActivityStep.Kind.TOOL && it.running }
        if (i >= 0) {
            this[i] = this[i].copy(
                running = false, result = preview.take(2_000),
                failed = this[i].failed || failed
            )
            return
        }
        if (preview.isNotBlank()) {
            add(
                ChatActivityStep(
                    "result-$size", ChatActivityStep.Kind.TOOL,
                    name ?: "أداة", result = preview.take(2_000), failed = failed
                )
            )
        }
    }

    when (event) {
        is ChatActivity.Reasoning -> {
            closeRunningTools()
            val last = lastOrNull()
            if (last?.kind == ChatActivityStep.Kind.REASONING && last.running)
                this[lastIndex] = last.copy(detail = (last.detail + event.delta).takeLast(4_000))
            else add(
                ChatActivityStep(
                    "reasoning-$size", ChatActivityStep.Kind.REASONING,
                    "التفكير", event.delta, running = true
                )
            )
        }
        is ChatActivity.ToolCallStarted -> {
            closeReasoning()
            // أحداث بلا معرّف تُفترض تسلسلية: الأداة الجديدة تُنهي السابقة.
            // أحداث تحمل معرّفاً قد تكون متوازية، فلا نغلق الجيران.
            if (event.id == null) closeRunningTools()
            // إعادة إعلان بدء أداة مكتملة (نفس المعرّف) لا تعيد تدويرها أبداً.
            val alreadyDone = event.id != null && any {
                it.kind == ChatActivityStep.Kind.TOOL && it.id == event.id &&
                    !it.running && (it.result.isNotBlank() || it.failed)
            }
            val dup = alreadyDone || any {
                it.kind == ChatActivityStep.Kind.TOOL && it.running &&
                    ((event.id != null && it.id == event.id) ||
                        (event.id == null && it.title == event.name))
            }
            if (!dup) add(
                ChatActivityStep(
                    event.id ?: "tool-$size-${event.name}",
                    ChatActivityStep.Kind.TOOL, event.name, running = true
                )
            )
        }
        is ChatActivity.ToolCallArguments -> {
            // المعطيات تخصّ أداتها فقط؛ لا تُغلق أداة شقيقة (توازٍ).
            val i = indexOfLast {
                it.kind == ChatActivityStep.Kind.TOOL &&
                    (if (event.id != null) it.id == event.id else it.running)
            }
            if (i >= 0) {
                val s = this[i]
                // معطيات متأخرة بعد الاكتمال/الفشل تُتجاهل — لا لمس لأداة منتهية.
                if (s.running) this[i] = s.copy(detail = (s.detail + event.delta).take(1_200))
            } else add(
                ChatActivityStep(
                    event.id ?: "tool-$size", ChatActivityStep.Kind.TOOL,
                    event.name ?: "أداة", event.delta.take(1_200), running = true
                )
            )
        }
        is ChatActivity.ToolResult -> {
            closeReasoning()
            attachToolResult(event.id, event.name, event.preview)
        }
        is ChatActivity.Status -> {
            closeReasoning()
            closeRunningTools()
            if (lastOrNull()?.title != event.text)
                add(ChatActivityStep("status-$size", ChatActivityStep.Kind.STATUS, event.text))
        }
        is ChatActivity.Event -> {
            closeReasoning()
            closeRunningTools()
            val t = event.detail ?: event.name
            if (lastOrNull()?.title != t)
                add(
                    ChatActivityStep(
                        "event-$size", ChatActivityStep.Kind.STATUS, t,
                        if (event.detail != null) event.name else ""
                    )
                )
        }
        is ChatActivity.Finished -> {
            if (event.reason == "tool_calls") closeReasoning() else finishChatActivity()
        }
    }
    enforceToolCompletionGuards()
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

/** دلالة أداة الوكيل: أيقونة Lucide حقيقية + عنوان عربي بشري — لا اسم خام وحده أبداً. */
data class HermesToolSpec(@DrawableRes val icon: Int, val titleAr: String)

/** تطبيع الاسم: إسقاط بادئة الخادم/النطاق (mcp__fs__read_file / functions.read_file / fs/read)
 *  ثم إبقاء الأحرف والأرقام فقط، فتتطابق read_file و readFile و file-read. */
private fun normalizeToolName(raw: String): String {
    val s = raw.trim().lowercase()
    val mcp = s.lastIndexOf("__")
    val sep = maxOf(s.lastIndexOf('.'), s.lastIndexOf('/'), s.lastIndexOf(':'))
    val cut = if (mcp > 0 && s.indexOf("__") != mcp) mcp else sep
    val body = if (cut in 0 until s.lastIndex) s.substring(cut + 1) else s
    return body.filter { it.isLetterOrDigit() }
}

/** قواعد مرتبة من الأخص إلى الأعم.
 *  مثال: read_file / readFile / file_read / mcp__fs__read_file ← قراءة ملف + FileText. */
fun hermesToolSpec(rawName: String?): HermesToolSpec {
    val raw = rawName?.trim().orEmpty()
    val n = normalizeToolName(raw)
    if (n.isEmpty() || raw == "أداة") return HermesToolSpec(HermesIcons.Tool, "استدعاء أداة")
    fun has(vararg k: String) = k.any { it in n }
    return when {
        // Git
        n.startsWith("git") || has("github", "gitlab", "commit", "pullrequest") || n == "diff" || n == "merge" || n == "branch" ->
            HermesToolSpec(HermesIcons.Git, "عملية Git")
        // ذاكرة ومهارات
        has("memory", "remember", "recall") -> HermesToolSpec(HermesIcons.Memory, "الذاكرة")
        has("skill") -> HermesToolSpec(HermesIcons.Skills, "مهارة")
        // جدولة ومهام ووكلاء فرعيون
        has("cron", "schedule", "reminder") || n == "timer" || (has("task") && has("create", "add", "new")) ->
            HermesToolSpec(HermesIcons.Schedule, "جدولة مهمة")
        has("subagent", "delegate", "dispatch", "spawn") || n == "task" || n == "agent" ->
            HermesToolSpec(HermesIcons.Workflow, "وكيل فرعي")
        has("todo") || (has("task") && has("list", "status")) -> HermesToolSpec(HermesIcons.Tasks, "قائمة مهام")
        // رسائل وتواصل
        has("send", "message", "telegram", "email", "mail", "notify", "sms", "slack", "discord", "whatsapp") ->
            if (has("send", "notify")) HermesToolSpec(HermesIcons.Send, "إرسال رسالة")
            else HermesToolSpec(HermesIcons.Chat, "الرسائل")
        n.startsWith("ask") || has("followup") -> HermesToolSpec(HermesIcons.Chat, "سؤال للمتابعة")
        // قواعد بيانات
        has("database", "sql", "sqlite", "postgres", "mysql", "mongo", "redis") || n.startsWith("db") || n.endsWith("db") ->
            HermesToolSpec(HermesIcons.Database, "قاعدة بيانات")
        // بحث داخل الملفات قبل بحث الويب (search_files لا يبتلعها الويب)
        has("grep", "ripgrep", "searchfile", "filesearch", "findfile", "findinfiles", "searchinfiles") ->
            HermesToolSpec(HermesIcons.FileSearch, "بحث في الملفات")
        // تصفح وويب
        has("browser", "browse", "fetch", "http", "url", "goto", "navigate", "webpage", "curl", "visit") ->
            HermesToolSpec(HermesIcons.Browser, "تصفح رابط")
        (has("search") && has("web", "internet", "online")) || has("google", "bing", "duckduckgo", "perplexity") || n == "web" || n == "internet" ->
            HermesToolSpec(HermesIcons.Globe, "بحث في الويب")
        // ملفات ومجلدات
        has("mkdir") -> HermesToolSpec(HermesIcons.Folder, "إنشاء مجلد")
        has("listdir", "readdir", "folder", "directory", "tree", "glob", "filelist") ||
            (has("list") && has("file", "dir")) || n == "ls" || n == "dir" || n == "pwd" ->
            HermesToolSpec(HermesIcons.FileList, "استعراض مجلد")
        has("delete", "remove", "unlink", "trash", "erase", "rmdir") || n == "rm" ->
            HermesToolSpec(HermesIcons.Delete, when { has("dir", "folder") -> "حذف مجلد"; has("file") -> "حذف ملف"; else -> "حذف" })
        // نقل قبل القراءة: download_file يحوي loadfile فلا يجوز أن يسبقه قانون القراءة
        has("upload", "putfile") -> HermesToolSpec(HermesIcons.Upload, "رفع ملف")
        has("download", "wget") -> HermesToolSpec(HermesIcons.Download, "تنزيل ملف")
        // وسائط قبل تحرير/قراءة الملفات: read_image صورة لا ملف نصي
        has("screenshot", "image", "img", "photo", "picture", "vision", "dalle") ->
            HermesToolSpec(HermesIcons.Image, when {
                has("generat", "draw", "dalle", "create") -> "توليد صورة"
                has("edit", "modify") -> "تعديل صورة"
                else -> "عرض صورة"
            })
        has("video", "film", "movie") -> HermesToolSpec(HermesIcons.Video, "فيديو")
        has("audio", "music", "speech", "tts", "transcri") -> HermesToolSpec(HermesIcons.Audio, "صوت")
        has("computer") -> HermesToolSpec(HermesIcons.Preview, "تحكم بالحاسوب")
        // تنفيذ شيفرة وطرفية
        has("code") && has("search", "find") -> HermesToolSpec(HermesIcons.FileSearch, "بحث في الشيفرة")
        has("code", "python", "jupyter", "interpreter", "repl", "compile") -> HermesToolSpec(HermesIcons.Code, "تشغيل شيفرة")
        has("terminal", "shell", "exec", "bash", "powershell", "command", "cmd", "zsh") || n == "sh" || n == "run" ->
            HermesToolSpec(HermesIcons.Terminal, "أمر طرفية")
        // تحرير/إنشاء/قراءة الملفات
        has("edit", "patch", "modify", "replace", "append", "diff") || (has("update") && has("file")) ->
            HermesToolSpec(HermesIcons.FileEdit, "تعديل ملف")
        has("writefile", "filewrite", "createfile", "filecreate", "newfile", "savefile") ||
            n == "write" || n == "save" || n == "touch" || n == "create" ->
            HermesToolSpec(HermesIcons.FileWrite, "إنشاء ملف")
        n.startsWith("read") || has("fileread", "filecontent", "openfile", "viewfile", "getfile", "loadfile") ||
            n == "cat" || n == "head" || n == "tail" ->
            HermesToolSpec(HermesIcons.FileRead, "قراءة ملف")
        // معاينة وخوادم
        has("preview", "localhost") -> HermesToolSpec(HermesIcons.PreviewWindow, "معاينة")
        has("server", "deploy", "host", "port") -> HermesToolSpec(HermesIcons.Server, "الخادم")
        // بحث عام
        has("search", "find", "query") -> HermesToolSpec(HermesIcons.Search, "بحث")
        // ارتداد قوي: أيقونة أداة + عنوان بشري يحمل الاسم المنظَّف
        else -> {
            val clean = raw.substringAfterLast('.').substringAfterLast("__")
                .replace('_', ' ').replace('-', ' ').trim()
            HermesToolSpec(HermesIcons.Tool, if (clean.isEmpty()) "استدعاء أداة" else "أداة $clean")
        }
    }
}

val DefaultChatSuggestions: List<String> = listOf(
    "شغّل مشروع Next.js", "لخّص ملفاتي", "جدول موجزاً صباحياً", "ابحث في الويب"
)

@Composable
fun HermesMark(size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val dark = c.background.luminance() < 0.5f
    val primary = if (dark) lerp(c.primary, c.surfaceContainerHigh, 0.22f) else lerp(c.primary, c.primaryContainer, 0.12f)
    val tertiary = if (dark) lerp(c.tertiary, c.surfaceContainerHigh, 0.22f) else lerp(c.tertiary, c.tertiaryContainer, 0.12f)
    val glyph = c.onPrimary
    val shape = RoundedCornerShape(size * 0.30f)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(primary, tertiary))),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val s = this.size.minDimension
            val stroke = s * 0.10f
            val xL = s * 0.30f
            val xR = s * 0.66f
            val yT = s * 0.28f
            val yB = s * 0.72f
            drawLine(glyph, Offset(xL, yT), Offset(xL, yB), stroke, StrokeCap.Round)
            drawLine(glyph, Offset(xR, yT), Offset(xR, yB), stroke, StrokeCap.Round)
            drawLine(glyph, Offset(xL, s * 0.56f), Offset(xR, s * 0.44f), stroke, StrokeCap.Round)
            drawCircle(glyph, radius = s * 0.055f, center = Offset(s * 0.80f, s * 0.22f))
        }
    }
}

@Composable
fun ChatScreen(
    state: HermesUiState,
    modifier: Modifier = Modifier.fillMaxSize(),
    onStop: (() -> Unit)? = null,
    onOpenOptions: () -> Unit = {},
    onPreviewExpand: () -> Unit = {},
    onOpenProviders: () -> Unit = {},
    suggestions: List<String> = DefaultChatSuggestions
) {
    ChatPanel(
        messages = state.messages, busy = state.chatBusy, onSend = { state.sendChatWithAttachments(it) },
        modifier = modifier, providerId = state.providerId(), providerName = state.provider,
        modelName = state.modelName, onStop = onStop, onOpenOptions = onOpenOptions,
        previewCard = state.previewCard, previewOpen = state.previewOpen, previewReloads = state.previewReloads,
        onPreviewExpand = onPreviewExpand, onPreviewDismiss = { state.dismissPreviewCard() },
        onPreviewRefresh = { state.refreshPreview() },
        suggestions = suggestions, onRetry = { state.retryReply(it) },
        providerMissingKey = state.providerMissingKey,
        onOpenProviders = onOpenProviders,
        pendingAttachments = state.pendingAttachments,
        onRemoveAttachment = { state.removeAttachment(it) },
        queuedText = state.queuedPromptText,
        onCancelQueued = { state.cancelQueuedPrompt() }
    )
}

private suspend fun LazyListState.scrollToTrueBottom() {
    val lastIndex = layoutInfo.totalItemsCount - 1
    if (lastIndex < 0) return
    runCatching { scrollToItem(lastIndex) }
    var attempts = 0
    while (canScrollForward && attempts < 8) {
        val step = (layoutInfo.viewportSize.height.takeIf { it > 0 } ?: 2000).toFloat()
        runCatching { scrollBy(step) }
        attempts++
    }
}

private suspend fun LazyListState.animateToTrueBottom() {
    val lastIndex = layoutInfo.totalItemsCount - 1
    if (lastIndex < 0) return
    runCatching { animateScrollToItem(lastIndex) }
    var attempts = 0
    while (canScrollForward && attempts < 8) {
        val step = (layoutInfo.viewportSize.height.takeIf { it > 0 } ?: 2000).toFloat()
        runCatching { animateScrollBy(step) }
        attempts++
    }
}

@Composable
fun ChatPanel(
    messages: List<ChatMessage>, busy: Boolean, onSend: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxSize(),
    providerId: String = "", providerName: String = "", modelName: String = "",
    onStop: (() -> Unit)? = null,
    onOpenOptions: () -> Unit = {},
    previewCard: PreviewCard? = null, previewOpen: Boolean = false, previewReloads: Int = 0,
    onPreviewExpand: () -> Unit = {}, onPreviewDismiss: () -> Unit = {}, onPreviewRefresh: () -> Unit = {},
    suggestions: List<String> = DefaultChatSuggestions,
    onRetry: (Long) -> Unit = {},
    providerMissingKey: Boolean = false,
    onOpenProviders: () -> Unit = {},
    pendingAttachments: List<PendingAttachment> = emptyList(),
    onRemoveAttachment: (String) -> Unit = {},
    queuedText: String? = null,
    onCancelQueued: () -> Unit = {}
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // حالة الطيّ/الفتح لكل عنصر (تفكير/أداة/نتيجة) تعيش على مستوى اللوحة لا داخل عنصر LazyColumn،
    // حتى لا تُفقد عند خروج العنصر من نطاق التكوين أثناء التمرير.
    val expandedStates = remember { mutableStateMapOf<String, Boolean>() }
    val totalItems = messages.size + (if (previewCard != null) 1 else 0)
    val atBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            if (info.totalItemsCount == 0) true
            else {
                val last = info.visibleItemsInfo.lastOrNull()
                !listState.canScrollForward && last != null &&
                    last.index >= info.totalItemsCount - 1 &&
                    last.offset + last.size + info.afterContentPadding <= info.viewportEndOffset + 4
            }
        }
    }
    var stickToBottom by remember { mutableStateOf(true) }
    var userDragging by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> { userDragging = true; stickToBottom = false }
                is DragInteraction.Stop, is DragInteraction.Cancel -> { userDragging = false; if (atBottom) stickToBottom = true }
            }
        }
    }
    LaunchedEffect(atBottom, userDragging) { if (atBottom && !userDragging) stickToBottom = true }
    // تنظيف حالات الرسائل المحذوفة/المسح (محادثة جديدة).
    LaunchedEffect(messages.size) {
        val validIds = messages.map { it.id }.toSet()
        val stale = expandedStates.keys.filter { key ->
            val idPart = key.substringBefore(':').toLongOrNull()
            idPart == null || idPart !in validIds
        }
        stale.forEach { expandedStates.remove(it) }
    }
    // إرسال رسالة جديدة ينزل دائماً إلى الأسفل حتى لو كان المستخدم
    // صاعداً لقراءة جزء سابق؛ وإلا يبقى الرد الجديد خارج الشاشة.
    val lastUserMessageId = messages.lastOrNull { it.fromUser }?.id
    LaunchedEffect(lastUserMessageId) {
        if (lastUserMessageId != null) {
            stickToBottom = true
            listState.scrollToTrueBottom()
        }
    }
    val lastMsg = messages.lastOrNull()
    val lastTextLength = lastMsg?.text?.length ?: 0
    val lastStepsSize = lastMsg?.steps?.size ?: 0
    val lastDetailLength = lastMsg?.steps?.lastOrNull()?.detail?.length ?: 0
    LaunchedEffect(totalItems, lastTextLength, lastStepsSize, lastDetailLength) {
        if (totalItems == 0) stickToBottom = true
        else if (stickToBottom && !userDragging && !listState.isScrollInProgress) {
            listState.scrollToTrueBottom()
        }
    }
    Column(
        modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty()) {
                WelcomeEmpty(
                    suggestions, !busy, providerId, providerName, onSend,
                    providerMissingKey, onOpenProviders
                )
            } else {
                LazyColumn(
                    state = listState, modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 64.dp)
                ) {
                    itemsIndexed(messages, key = { _, m -> m.id }, contentType = { _, m -> if (m.fromUser) "user" else "assistant" }) { index, msg ->
                        val prev = messages.getOrNull(index - 1)
                        val grouped = prev != null && prev.fromUser == msg.fromUser
                        Box(
                            Modifier.padding(top = if (index == 0) 0.dp else if (grouped) 6.dp else 18.dp)
                        ) {
                            if (msg.fromUser) UserBubble(msg)
                            else AssistantTurn(
                                msg, showHeader = prev?.fromUser != false,
                                onRetry = onRetry, expandedStates = expandedStates,
                                isLast = index == messages.lastIndex && !busy
                            )
                        }
                    }
                    if (previewCard != null) {
                        item(key = "preview-card-${previewCard.port}") {
                            Box(
                                Modifier.padding(top = 14.dp)
                            ) {
                                PreviewInlineCard(previewCard, previewOpen, previewReloads, onPreviewExpand, onPreviewDismiss, onPreviewRefresh)
                            }
                        }
                    }
                }
                if (!atBottom && messages.isNotEmpty()) {
                    Box(Modifier.align(Alignment.BottomEnd).padding(bottom = 12.dp, end = 12.dp)) {
                        Surface(
                            onClick = {
                                stickToBottom = true
                                scope.launch { listState.animateToTrueBottom() }
                            },
                            shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier.size(36.dp).semantics { contentDescription = "النزول إلى آخر رسالة" }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                HermesIcon(HermesIcons.ScrollBottom, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        ChatInputBar(
            busy, onSend, onStop, onOpenOptions, pendingAttachments,
            onRemoveAttachment, queuedText, onCancelQueued
        )
    }
}

private fun suggestionIcon(s: String): Int = when {
    "Next" in s || "مشروع" in s -> HermesIcons.Code
    "ملفات" in s || "لخّص" in s -> HermesIcons.Folder
    "جدول" in s || "موجز" in s || "صباح" in s -> HermesIcons.Cron
    "ابحث" in s || "ويب" in s -> HermesIcons.Globe
    else -> HermesIcons.Skills
}

@Composable
private fun WelcomeEmpty(
    suggestions: List<String>, enabled: Boolean,
    providerId: String, providerName: String, onPick: (String) -> Unit,
    providerMissingKey: Boolean = false, onOpenProviders: () -> Unit = {}
) {
    val accentTints = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.primary
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Appear { WelcomeLogo() }
                Spacer(Modifier.height(16.dp))
                Appear(60) {
                    Text(
                        "بمَ أبدأ؟",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
                if (providerMissingKey) {
                    Spacer(Modifier.height(12.dp))
                    MissingKeyWarning(providerName, onOpenProviders)
                }
            }
            Spacer(Modifier.height(28.dp))
            Column {
                suggestions.chunked(2).forEachIndexed { rowIndex, row ->
                    Appear(140 + rowIndex * 60) {
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Max).padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val first = row.getOrNull(0)
                            val second = row.getOrNull(1)
                            if (first != null) {
                                SuggestionCell(
                                    first, accentTints[(rowIndex * 2) % accentTints.size],
                                    enabled, onPick, Modifier.weight(1f)
                                )
                            }
                            if (second != null) {
                                SuggestionCell(
                                    second, accentTints[(rowIndex * 2 + 1) % accentTints.size],
                                    enabled, onPick, Modifier.weight(1f)
                                )
                            } else {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingKeyWarning(providerName: String, onOpenProviders: () -> Unit) {
    val warning = MaterialTheme.semanticColors.warning
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = warning.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, warning.copy(alpha = 0.4f)),
        modifier = Modifier.semantics {
            contentDescription = "أدخل مفتاح API لـ$providerName للمتابعة"
        }
    ) {
        Row(
            Modifier.padding(start = HermesSpacing.md, end = HermesSpacing.xs, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            HermesIcon(HermesIcons.Warning, null, modifier = Modifier.size(16.dp), tint = warning)
            Text(
                "أدخل مفتاح API",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Surface(
                onClick = onOpenProviders,
                shape = RoundedCornerShape(999.dp),
                color = warning.copy(alpha = 0.10f),
                contentColor = warning,
                border = BorderStroke(1.dp, warning.copy(alpha = 0.35f)),
                modifier = Modifier.heightIn(min = 32.dp).semantics {
                    contentDescription = "إضافة مفتاح API"; role = Role.Button
                }
            ) {
                Text(
                    "إضافة",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = warning, maxLines = 1,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SuggestionCell(
    s: String, tint: Color, enabled: Boolean,
    onPick: (String) -> Unit, modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = { onPick(s) },
        enabled = enabled,
        interactionSource = interaction,
        shape = RoundedCornerShape(HermesRadius.md),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
        ),
        shadowElevation = rememberPressElevation(interaction, rest = 6.dp, pressed = 1.dp),
        modifier = modifier.fillMaxHeight().heightIn(min = 64.dp).pressScale(interaction)
            .semantics { contentDescription = s; role = Role.Button }
    ) {
        Row(
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to tint.copy(alpha = 0.14f),
                        0.55f to Color.Transparent
                    )
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HermesIcon(suggestionIcon(s), null, modifier = Modifier.size(20.dp), tint = tint)
            Text(
                s, style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 19.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun WelcomeLogo() {
    val transition = rememberInfiniteTransition(label = "welcomeHalo")
    val pulse by transition.animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(2800), RepeatMode.Reverse), label = "haloPulse"
    )
    val glow = MaterialTheme.colorScheme.primary
    Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(88.dp).drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(glow.copy(alpha = 0.20f * pulse), Color.Transparent),
                        center = center, radius = size.minDimension / 2f
                    ),
                    radius = size.minDimension / 2f, center = center
                )
            }
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                HermesMark(size = 56.dp)
            }
        }
    }
}

/**
 * المؤلِّف المدمج والنحيف: صندوق واحد بصف واحد — إرفاق (+)، حقل نص، زر إرسال.
 * شريحة «التفكير» أُزيلت من هنا؛ مستوى التفكير يعيش في UiState ويُعرض داخل ورقة «+» فقط.
 */
private fun formatAttachmentSize(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
private fun AttachmentPreviewStrip(
    attachments: List<PendingAttachment>,
    onRemove: (String) -> Unit
) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        attachments.forEach { att ->
            if (att.isImage) {
                Box(Modifier.size(56.dp)) {
                    Surface(
                        shape = RoundedCornerShape(HermesRadius.md),
                        color = c.surfaceContainerHigh,
                        border = BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (att.thumbnail != null) {
                            Image(
                                bitmap = att.thumbnail,
                                contentDescription = att.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                HermesIcon(
                                    HermesIcons.Image,
                                    att.name,
                                    modifier = Modifier.size(22.dp),
                                    tint = c.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = { onRemove(att.id) },
                        shape = CircleShape,
                        color = c.surfaceContainerHighest,
                        border = BorderStroke(1.dp, c.outlineVariant),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 4.dp, y = (-4).dp)
                            .size(20.dp)
                            .semantics {
                                contentDescription = "إزالة ${att.name}"
                                role = Role.Button
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            HermesIcon(
                                HermesIcons.Close,
                                null,
                                modifier = Modifier.size(12.dp),
                                tint = c.onSurface
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(HermesRadius.md),
                    color = c.surfaceContainerHigh,
                    border = BorderStroke(1.dp, c.outlineVariant.copy(alpha = 0.65f)),
                    modifier = Modifier.height(56.dp).widthIn(min = 120.dp, max = 210.dp)
                ) {
                    Row(
                        Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HermesIcon(
                            HermesIcons.FileRead,
                            null,
                            modifier = Modifier.size(18.dp),
                            tint = c.primary
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                att.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = c.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val sizeLabel = formatAttachmentSize(att.sizeBytes)
                            if (sizeLabel.isNotEmpty()) {
                                Text(
                                    sizeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                        HermesIconButton(
                            HermesIcons.Close,
                            "إزالة ${att.name}",
                            onClick = { onRemove(att.id) },
                            size = 24.dp,
                            iconSize = 14.dp,
                            containerColor = Color.Transparent,
                            contentColor = c.onSurfaceVariant
                        )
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
    pendingAttachments: List<PendingAttachment> = emptyList(),
    onRemoveAttachment: (String) -> Unit = {},
    queuedText: String? = null,
    onCancelQueued: () -> Unit = {}
) {
    var input by rememberSaveable { mutableStateOf("") }
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val canSend = input.isNotBlank() || pendingAttachments.isNotEmpty()
    fun submit() {
        val t = input.trim()
        if (t.isNotEmpty() || pendingAttachments.isNotEmpty()) {
            // أثناء الرد تُحجز الرسالة في قائمة الانتظار بدل ابتلاع الضغطة.
            onSend(t)
            input = ""
        }
    }
    Column(Modifier.fillMaxWidth()) {
        if (queuedText != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "في الانتظار: $queuedText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onCancelQueued,
                    modifier = Modifier.semantics {
                        contentDescription = "إلغاء الرسالة المحجوزة"; role = Role.Button
                    }
                ) { Text("إلغاء الحجز") }
            }
        }
        AnimatedVisibility(
            visible = pendingAttachments.isNotEmpty(),
            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(140)) + fadeOut(tween(120))
        ) {
            AttachmentPreviewStrip(pendingAttachments, onRemoveAttachment)
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    top = 2.dp,
                    bottom = if (imeVisible) 2.dp else 6.dp
                )
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HermesIconButton(
                    HermesIcons.Add, "خيارات المحادثة", onOpenOptions,
                    modifier = Modifier.size(40.dp),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (input.isEmpty()) Text(
                        "رسالة إلى Hermes…", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    BasicTextField(
                        value = input, onValueChange = { input = it },
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "رسالة إلى Hermes" }
                            .onPreviewKeyEvent { e ->
                                if (e.key == Key.Enter && e.type == KeyEventType.KeyDown && !e.isShiftPressed) { submit(); true } else false
                            },
                        textStyle = TextStyle(
                            color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, lineHeight = 22.sp,
                            textAlign = if (input.firstOrNull { it.isLetter() }?.let {
                                    it in 'a'..'z' || it in 'A'..'Z'
                                } == true) TextAlign.Left else TextAlign.Right
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary), maxLines = 5,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Send
                        ),
                        keyboardActions = KeyboardActions(onSend = { submit() })
                    )
                }
                if (busy && canSend) {
                    FilledIconButton(
                        onClick = { submit() }, modifier = Modifier.size(40.dp), shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        HermesIcon(
                            HermesIcons.SendUp, "حجز الرسالة بعد الرد الحالي",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                SendStopButton(busy, canSend, { submit() }, onStop)
            }
        }
        if (busy && canSend) {
            Text(
                "ستُرسل بعد انتهاء الرد الحالي",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
            )
        }
    }
}

private enum class SendButtonState { SEND, STOP, LOADING }

@Composable
private fun SendStopButton(busy: Boolean, canSend: Boolean, onSend: () -> Unit, onStop: (() -> Unit)?) {
    // «إيقاف» يظهر فقط أثناء busy ومع وجود onStop؛ وإلا إرسال/تحميل.
    val state = when {
        busy && onStop != null -> SendButtonState.STOP
        busy -> SendButtonState.LOADING
        else -> SendButtonState.SEND
    }
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            // عند العودة إلى الإرسال يُبدَّل فوراً: لا يُسمح لزر «الإيقاف» بالبقاء مرئياً/قابلاً للنقر
            // خلال انتقال الخروج بعد أن يصبح التطبيق غير مشغول.
            if (targetState == SendButtonState.SEND) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.8f)) togetherWith
                    (fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.8f))
            }
        }, label = "sendStopButton"
    ) { current ->
        when (current) {
            SendButtonState.STOP -> FilledIconButton(
                onClick = { if (busy) onStop?.invoke() }, modifier = Modifier.size(40.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) { HermesIcon(HermesIcons.Stop, "إيقاف الرد", modifier = Modifier.size(17.dp)) }
            SendButtonState.LOADING -> FilledIconButton(
                onClick = {}, enabled = false, modifier = Modifier.size(40.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) { SpinningIcon(HermesIcons.Loading, "جارٍ الرد", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary) }
            SendButtonState.SEND -> FilledIconButton(
                onClick = onSend, enabled = canSend, modifier = Modifier.size(40.dp), shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                )
            ) { HermesIcon(HermesIcons.SendUp, "إرسال الرسالة", modifier = Modifier.size(18.dp)) }
        }
    }
}

@Composable
private fun SpinningIcon(icon: Int, contentDescription: String?, modifier: Modifier = Modifier, tint: Color) {
    val transition = rememberInfiniteTransition(label = "loadingSpin")
    val angle by transition.animateFloat(
        0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "loadingAngle"
    )
    HermesIcon(icon, contentDescription, modifier = modifier.rotate(angle), tint = tint)
}

@Composable
private fun UserBubble(msg: ChatMessage) {
    val bubbleContent = hermesOnAccent()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bubbleMax = maxWidth * 0.85f
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                contentColor = bubbleContent,
                modifier = Modifier.widthIn(max = bubbleMax)
                    .clip(RoundedCornerShape(20.dp))
                    .background(hermesUserBubbleBrush())
            ) {
                SelectionContainer {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            msg.displayText.ifBlank { msg.text },
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 24.sp),
                            color = bubbleContent
                        )
                        if (msg.attachmentCount > 0) {
                            Text(
                                "مرفقات: ${msg.attachmentCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = bubbleContent.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantTurn(
    msg: ChatMessage, showHeader: Boolean,
    onRetry: (Long) -> Unit,
    expandedStates: MutableMap<String, Boolean>,
    isLast: Boolean = false
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (showHeader) HermesMark(size = 20.dp)
        if (msg.segments.isNotEmpty()) {
            // ترتيب زمني حرفي: تفكير ثم كلام ثم تفكير جديد أسفله وهكذا.
            msg.segments.forEachIndexed { segIndex, seg ->
                if (seg.isText) {
                    if (seg.text.isNotBlank()) {
                        if (!msg.done && segIndex == msg.segments.lastIndex) {
                            SelectionContainer {
                                Text(
                                    seg.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else MarkdownText(seg.text)
                    }
                } else if (seg.steps.isNotEmpty()) {
                    ThinkingPanel(
                        msg.copy(steps = seg.steps), expandedStates,
                        keySuffix = ":seg$segIndex"
                    )
                }
            }
            if (msg.incompleteReason.isNotBlank()) IncompleteTurn(msg, onRetry, isLast)
            if (!msg.done && msg.text.isBlank() &&
                msg.segments.none { !it.isText && it.steps.any { s -> s.running } }
            ) WaitingForReply(msg)
        } else {
        if (msg.steps.isNotEmpty()) ThinkingPanel(msg, expandedStates)
        when {
            msg.incompleteReason.isNotBlank() && msg.text.isNotBlank() -> {
                MarkdownText(msg.text)
                IncompleteTurn(msg, onRetry, isLast)
            }
            msg.isError -> ErrorTurn(msg, onRetry, isLast)
            // أثناء البث: نص عادي فقط. إعادة تحليل Markdown كاملاً مع
            // كل رمز O(n²) وهي سبب رئيسي لبطء ظهور النص؛ التنسيق
            // الكامل يظهر مرة واحدة عند اكتمال الرد.
            msg.text.isNotBlank() && !msg.done -> SelectionContainer {
                Text(
                    msg.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            msg.text.isNotBlank() -> MarkdownText(msg.text)
            !msg.done && msg.steps.isEmpty() -> WaitingForReply(msg)
        }
        }
        if (msg.done && msg.text.isNotBlank() && !msg.isError) {
            MessageActions(msg, onRegenerate = if (isLast) onRetry else null)
        }
    }
}

@Composable
private fun IncompleteTurn(msg: ChatMessage, onRetry: (Long) -> Unit, isLast: Boolean = true) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(HermesRadius.lg),
        color = c.errorContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, c.error.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(start = HermesSpacing.md, end = HermesSpacing.xs, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)
        ) {
            HermesIcon(HermesIcons.Warning, null, modifier = Modifier.size(16.dp), tint = c.error)
            Text(
                msg.incompleteReason,
                style = MaterialTheme.typography.labelMedium, color = c.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (isLast) TextButton(
                onClick = { onRetry(msg.id) },
                modifier = Modifier.heightIn(min = 40.dp)
                    .semantics { contentDescription = "إعادة توليد الرد"; role = Role.Button }
            ) {
                HermesIcon(HermesIcons.Retry, null, modifier = Modifier.size(15.dp), tint = c.error)
                Spacer(Modifier.width(5.dp))
                Text("إعادة توليد", color = c.error, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun WaitingForReply(msg: ChatMessage) {
    var elapsed by remember(msg.id) { mutableStateOf(0) }
    LaunchedEffect(msg.id) {
        while (true) {
            elapsed = ((System.currentTimeMillis() - msg.at) / 1000L).toInt().coerceAtLeast(0)
            delay(1_000L)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TypingDots()
        if (elapsed >= 3) {
            Text(
                "بانتظار الرد… ${elapsed}ث",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorTurn(msg: ChatMessage, onRetry: (Long) -> Unit, isLast: Boolean = true) {
    val c = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(HermesRadius.lg),
        color = c.errorContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, c.error.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(HermesSpacing.md), verticalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
                HermesIcon(HermesIcons.Warning, null, modifier = Modifier.size(18.dp), tint = c.error)
                Text("تعذّر إكمال الرد", style = MaterialTheme.typography.labelLarge, color = c.error, fontWeight = FontWeight.Bold)
            }
            SelectionContainer {
                Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = c.onSurface)
            }
            if (isLast) TextButton(
                onClick = { onRetry(msg.id) },
                modifier = Modifier.heightIn(min = 40.dp).semantics { contentDescription = "إعادة محاولة الرد"; role = Role.Button }
            ) {
                HermesIcon(HermesIcons.Retry, null, modifier = Modifier.size(16.dp), tint = c.error)
                Spacer(Modifier.width(6.dp))
                Text("إعادة المحاولة", color = c.error, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MessageActions(msg: ChatMessage, onRegenerate: ((Long) -> Unit)? = null) {
    val context = LocalContext.current
    var copied by remember(msg.id) { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1600); copied = false } }
    val time = remember(msg.at) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.at)) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HermesSpacing.sm)) {
        TextButton(
            onClick = {
                context.getSystemService(ClipboardManager::class.java)
                    ?.setPrimaryClip(ClipData.newPlainText("hermes-reply", msg.text))
                copied = true
            },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            modifier = Modifier.heightIn(min = 36.dp).semantics { contentDescription = if (copied) "نُسخ الرد" else "نسخ الرد" }
        ) {
            HermesIcon(
                if (copied) HermesIcons.Check else HermesIcons.Copy, null,
                modifier = Modifier.size(14.dp),
                tint = if (copied) MaterialTheme.semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (copied) "نُسخ" else "نسخ", style = MaterialTheme.typography.labelSmall,
                color = if (copied) MaterialTheme.semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (onRegenerate != null) {
            TextButton(
                onClick = { onRegenerate(msg.id) },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.heightIn(min = 36.dp)
                    .semantics { contentDescription = "إعادة توليد الرد" }
            ) {
                HermesIcon(
                    HermesIcons.Retry, null, modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "إعادة توليد", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (msg.stopped) {
            Surface(shape = CircleShape, color = Color.Transparent, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Text(
                    "أُوقف يدوياً", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.weight(1f))
        Text(time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ThinkingPanel(
    msg: ChatMessage,
    expandedStates: MutableMap<String, Boolean>,
    keySuffix: String = ""
) {
    val steps = msg.steps
    val running = !msg.done && steps.any { it.running }
    val thinkKey = "${msg.id}:thinking$keySuffix"
    val expanded = expandedStates[thinkKey] ?: (running && steps.any { it.running })
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "thinkChevron")
    val toolCount = steps.count { it.kind == ChatActivityStep.Kind.TOOL }
    val hasReasoning = steps.any { it.kind == ChatActivityStep.Kind.REASONING }
    val runningStep = if (msg.done) null else steps.lastOrNull { it.running }
    val status = when {
        running && runningStep?.kind == ChatActivityStep.Kind.REASONING -> "يفكّر…"
        running && runningStep != null ->
            if (runningStep.kind == ChatActivityStep.Kind.TOOL) "يشغّل ${hermesToolSpec(runningStep.title).titleAr}…"
            else "يشغّل ${runningStep.title}…"
        running -> "جارٍ التنفيذ…"
        else -> buildString {
            if (hasReasoning) {
                append("فكّر")
                if (msg.thinkingMs > 0 && (keySuffix.isEmpty() || keySuffix == ":0")) append(" لمدة ${secondsLabel((msg.thinkingMs / 1000).toInt().coerceAtLeast(1))}")
            }
            if (toolCount > 0) {
                if (isNotEmpty()) append(" · ")
                append("استخدم ${toolsLabel(toolCount)}")
                if (steps.any { it.failed }) append(" · فشلت أداة")
            }
            if (isEmpty()) {
                val lastStep = steps.lastOrNull()
                append(
                    if (lastStep?.kind == ChatActivityStep.Kind.TOOL) hermesToolSpec(lastStep.title).titleAr
                    else lastStep?.title ?: "الخطوات"
                )
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 36.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { expandedStates[thinkKey] = !expanded }
                .semantics { role = Role.Button; contentDescription = if (expanded) "طي التفكير والخطوات" else "عرض التفكير والخطوات" }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (running) SpinningIcon(HermesIcons.Loading, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
            else HermesIcon(HermesIcons.Thinking, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(8.dp))
            Text(
                status, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // النص يملأ العرض والسهم عند الطرف المقابل — صف متماسك بعرض المحادثة.
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(6.dp))
            HermesIcon(
                HermesIcons.Expand, null,
                modifier = Modifier.size(16.dp).rotate(chevron),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
        ) {
            val lineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
            Surface(
                shape = RoundedCornerShape(HermesRadius.md),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)
            ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                steps.forEachIndexed { index, step ->
                    if (index > 0) {
                        // وصلة قصيرة في الفراغ بين الصفوف فقط — لا تخترق الأيقونات ولا النص.
                        Box(
                            Modifier.height(8.dp).width(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(Modifier.width(1.5.dp).fillMaxHeight().background(lineColor))
                        }
                    }
                    when (step.kind) {
                        ChatActivityStep.Kind.REASONING -> SelectionContainer {
                            // تفكير Nemotron طويل وإنجليزي غالباً: أثناء الجريان اعرض
                            // الذيل فقط حتى لا يبتلع الشاشة، وبعد الانتهاء النص الأوسع
                            // عند فتح المستخدم. الاتجاه بحسب لغة التفكير نفسه.
                            val cap = if (step.running && !msg.done) 420 else 1200
                            val shown = if (step.detail.length > cap)
                                "…" + step.detail.takeLast(cap) else step.detail
                            val latin = shown.count { it in 'a'..'z' || it in 'A'..'Z' }
                            val arabic = shown.count { it in '\u0600'..'\u06FF' }
                            val ltr = latin > arabic
                            CompositionLocalProvider(
                                LocalLayoutDirection provides
                                    if (ltr) LayoutDirection.Ltr else LayoutDirection.Rtl
                            ) {
                                Text(
                                    shown,
                                    modifier = Modifier.fillMaxWidth()
                                        .padding(start = 36.dp),
                                    style = MaterialTheme.typography.bodySmall
                                        .copy(lineHeight = 20.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = if (ltr) TextAlign.Left else TextAlign.Right
                                )
                            }
                        }
                        ChatActivityStep.Kind.TOOL -> ToolStepRow(step, msg.id, expandedStates, messageDone = msg.done, messageStopped = msg.stopped)
                        ChatActivityStep.Kind.STATUS -> Text(
                            step.title + if (step.detail.isNotBlank()) " — ${step.detail}" else "",
                            modifier = Modifier.padding(start = 36.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun ToolStepRow(
    step: ChatActivityStep, messageId: Long,
    expandedStates: MutableMap<String, Boolean>,
    messageDone: Boolean = false,
    messageStopped: Boolean = false
) {
    val isRunning = step.running && !messageDone && step.result.isBlank() && !step.failed
    val openKey = "$messageId:${step.id}:open"
    val open = expandedStates[openKey] ?: false
    val spec = remember(step.title) { hermesToolSpec(step.title) }
    val hasDetail = step.detail.isNotBlank() || step.result.isNotBlank()
    val c = MaterialTheme.colorScheme
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 36.dp)
                .clip(RoundedCornerShape(HermesRadius.sm))
                .then(
                    if (hasDetail) Modifier.clickable { expandedStates[openKey] = !open }.semantics {
                        role = Role.Button
                        contentDescription = if (open) "إخفاء تفاصيل ${spec.titleAr}" else "إظهار تفاصيل ${spec.titleAr}"
                    } else Modifier
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // بلاطة الأداة: الأيقونة الدلالية ثابتة، لا يحل محلها مؤشر الحالة أبداً
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(HermesRadius.sm))
                    .background(if (isRunning) c.primary.copy(alpha = 0.12f) else c.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                HermesIcon(
                    spec.icon, null,
                    modifier = Modifier.size(16.dp),
                    tint = if (isRunning) c.primary else c.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                spec.titleAr, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                color = c.onSurface, modifier = Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(6.dp))
            // الحالة عند نهاية الصف: دوران أثناء العمل، أخضر عند الاكتمال، تحذير عند الفشل
            when {
                isRunning -> SpinningIcon(HermesIcons.Loading, "قيد التنفيذ", modifier = Modifier.size(15.dp), tint = c.primary)
                step.failed -> HermesIcon(
                    HermesIcons.Warning, "فشلت",
                    modifier = Modifier.size(16.dp), tint = MaterialTheme.semanticColors.warning
                )
                messageStopped && step.result.isBlank() -> HermesIcon(
                    HermesIcons.Stop, "أُوقفت",
                    modifier = Modifier.size(14.dp), tint = c.onSurfaceVariant
                )
                else -> SuccessCheck(contentDescription = "اكتملت", modifier = Modifier.size(16.dp))
            }
            if (hasDetail) {
                Spacer(Modifier.width(4.dp))
                HermesIcon(
                    if (open) HermesIcons.Collapse else HermesIcons.Expand, null,
                    modifier = Modifier.size(16.dp), tint = c.onSurfaceVariant
                )
            }
        }
        AnimatedVisibility(
            visible = open && hasDetail,
            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
            exit = shrinkVertically(tween(140)) + fadeOut(tween(120))
        ) {
            Column(
                Modifier.padding(start = 36.dp, top = 2.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    step.title,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = c.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                if (step.detail.isNotBlank()) ToolBlock(
                    "المعطيات", step.detail,
                    "$messageId:${step.id}:detail:full", expandedStates
                )
                if (step.result.isNotBlank()) ToolBlock(
                    "النتيجة", step.result,
                    "$messageId:${step.id}:result:full", expandedStates
                )
            }
        }
    }
}

@Composable
private fun ToolBlock(
    label: String, text: String,
    fullKey: String, expandedStates: MutableMap<String, Boolean>
) {
    val context = LocalContext.current
    var copied by remember(text) { mutableStateOf(false) }
    val full = expandedStates[fullKey] ?: false
    LaunchedEffect(copied) { if (copied) { delay(1600); copied = false } }
    val long = text.lines().size > 10 || text.length > 600
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            if (long) {
                TextButton(
                    onClick = { expandedStates[fullKey] = !full },
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 32.dp)
                ) { Text(if (full) "طي" else "عرض الكل", style = MaterialTheme.typography.labelSmall) }
            }
            TextButton(
                onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        ?.setPrimaryClip(ClipData.newPlainText("hermes-tool", text))
                    copied = true
                },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 32.dp).semantics { contentDescription = "نسخ $label" }
            ) {
                HermesIcon(
                    if (copied) HermesIcons.Check else HermesIcons.Copy, null,
                    modifier = Modifier.size(12.dp),
                    tint = if (copied) MaterialTheme.semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (copied) "نُسخ" else "نسخ", style = MaterialTheme.typography.labelSmall,
                    color = if (copied) MaterialTheme.semanticColors.success else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        SelectionContainer {
            Text(
                text,
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer).padding(8.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 16.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (full) Int.MAX_VALUE else 10, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TypingDots() {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val a by transition.animateFloat(
                0.25f, 1f, infiniteRepeatable(tween(650), RepeatMode.Reverse, StartOffset(index * 160)), label = "dot$index"
            )
            Box(
                Modifier.size(8.dp).offset(y = (-2f * a).dp).scale(0.85f + 0.2f * a).alpha(a)
                    .clip(CircleShape).background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

private sealed interface MdSegment {
    data class Text(val markdown: String) : MdSegment
    data class Code(val language: String, val code: String) : MdSegment
    data class Table(val rows: List<List<String>>) : MdSegment
}

private fun parseTableRow(line: String): List<String> =
    line.trim().trim('|').split('|').map { it.trim() }

private fun isTableSeparator(line: String): Boolean {
    val cells = parseTableRow(line)
    return cells.isNotEmpty() && cells.all { cell ->
        cell.isNotEmpty() && cell.all { it == '-' || it == ':' || it == ' ' }
    }
}

private fun splitFencedCode(source: String): List<MdSegment> {
    val segments = mutableListOf<MdSegment>()
    val text = StringBuilder()
    fun flushText() {
        val chunk = text.toString().trim('\n')
        if (chunk.isNotBlank()) segments += MdSegment.Text(chunk)
        text.clear()
    }
    val lines = source.lines(); var i = 0
    while (i < lines.size) {
        val trimmed = lines[i].trim()
        if (trimmed.startsWith("|") && i + 1 < lines.size && isTableSeparator(lines[i + 1])) {
            flushText()
            val rows = mutableListOf(parseTableRow(lines[i])); i += 2
            while (i < lines.size && lines[i].trim().startsWith("|")) {
                rows += parseTableRow(lines[i]); i++
            }
            segments += MdSegment.Table(rows)
        } else if (trimmed.startsWith("```")) {
            flushText()
            val language = trimmed.removePrefix("```").trim()
            val code = StringBuilder(); i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) { code.appendLine(lines[i]); i++ }
            if (i < lines.size) i++
            segments += MdSegment.Code(language, code.toString().trimEnd('\n'))
        } else { text.appendLine(lines[i]); i++ }
    }
    flushText(); return segments
}

/** عزل اتجاه الكود داخل سطر عربي حتى لا تنعكس الأقواس حوله. */
private fun isolateInlineCode(markdown: String): String =
    Regex("`([^`\n]+)`").replace(markdown) { m -> "`\u2066${m.groupValues[1]}\u2069`" }

@Composable
private fun MarkdownTable(rows: List<List<String>>) {
    if (rows.isEmpty()) return
    val cols = rows.maxOf { it.size }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.horizontalScroll(rememberScrollState())) {
            rows.forEachIndexed { r, row ->
                Row {
                    for (c in 0 until cols) {
                        Text(
                            row.getOrElse(c) { "" },
                            modifier = Modifier.width(if (cols <= 3) 118.dp else 150.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (r < rows.lastIndex) {
                    Box(
                        Modifier.width(((if (cols <= 3) 118 else 150) * cols).dp).height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    )
                }
            }
        }
    }
}

@Composable
private fun MarkdownText(source: String) {
    val color = MaterialTheme.colorScheme.onSurface
    if (source.length > 30_000) {
        SelectionContainer { Text(source, style = MaterialTheme.typography.bodyLarge, color = color) }; return
    }
    val segments = remember(source) { splitFencedCode(source) }
    val colors = markdownColor(
        text = color,
        inlineCodeBackground = MaterialTheme.colorScheme.surfaceContainerHigh,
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
                        is MdSegment.Table -> MarkdownTable(segment.rows)
                        is MdSegment.Text -> Markdown(
                            isolateInlineCode(segment.markdown),
                            colors = colors, typography = typography
                        )
                    }
                }
            }
        }
    }
}

private fun highlightCode(code: String, language: String): AnnotatedString {
    val lang = language.lowercase().trim()
    val hashComments = lang in setOf("sh", "bash", "shell", "zsh", "python", "py", "yaml", "yml", "toml", "ruby", "rb", "perl", "r", "elixir", "ex", "dockerfile", "makefile")
    val keywords = setOf(
        "fun", "val", "var", "if", "else", "when", "return", "for", "while", "class", "object",
        "import", "package", "def", "function", "const", "let", "new", "true", "false", "null",
        "none", "nil", "async", "await", "try", "catch", "except", "finally", "throw", "raise",
        "public", "private", "protected", "static", "void", "int", "float", "double", "string",
        "bool", "boolean", "interface", "type", "enum", "extends", "implements", "from", "as",
        "in", "is", "not", "and", "or", "with", "lambda", "yield", "break", "continue", "pass",
        "self", "this", "super", "export", "default", "switch", "case", "do", "done", "fi",
        "then", "elif", "echo", "cd", "sudo", "apt", "npm", "npx", "git", "struct", "impl", "match"
    )
    val base = SpanStyle(color = HermesCodeSurface.text)
    val kw = SpanStyle(color = HermesCodeSurface.keyword, fontWeight = FontWeight.Medium)
    val str = SpanStyle(color = HermesCodeSurface.string)
    val num = SpanStyle(color = HermesCodeSurface.number)
    val com = SpanStyle(color = HermesCodeSurface.comment)
    return buildAnnotatedString {
        withStyle(base) {
            var i = 0
            var inBlock = false
            val n = code.length
            while (i < n) {
                val ch = code[i]
                val next = if (i + 1 < n) code[i + 1] else ' '
                when {
                    inBlock -> {
                        val end = code.indexOf("*/", i)
                        val stop = if (end >= 0) end + 2 else n
                        withStyle(com) { append(code.substring(i, stop)) }
                        inBlock = false; i = stop
                    }
                    !hashComments && ch == '/' && next == '*' -> {
                        inBlock = true
                        withStyle(com) { append("/*") }; i += 2
                    }
                    !hashComments && ch == '/' && next == '/' -> {
                        val end = code.indexOf('\n', i).let { if (it >= 0) it else n }
                        withStyle(com) { append(code.substring(i, end)) }; i = end
                    }
                    hashComments && ch == '#' -> {
                        val end = code.indexOf('\n', i).let { if (it >= 0) it else n }
                        withStyle(com) { append(code.substring(i, end)) }; i = end
                    }
                    ch == '"' || ch == '\'' || ch == '`' -> {
                        var j = i + 1
                        while (j < n && code[j] != ch) { if (code[j] == '\\') j++; j++ }
                        val stop = (j + 1).coerceAtMost(n)
                        withStyle(str) { append(code.substring(i, stop)) }; i = stop
                    }
                    ch.isDigit() && (i == 0 || !code[i - 1].isLetterOrDigit()) -> {
                        var j = i
                        while (j < n && (code[j].isDigit() || code[j] == '.' || code[j] == 'x' || code[j] in 'a'..'f' || code[j] in 'A'..'F')) j++
                        withStyle(num) { append(code.substring(i, j)) }; i = j
                    }
                    ch.isLetter() || ch == '_' -> {
                        var j = i
                        while (j < n && (code[j].isLetterOrDigit() || code[j] == '_' || code[j] == '-')) j++
                        val word = code.substring(i, j)
                        if (word.lowercase() in keywords) withStyle(kw) { append(word) } else append(word)
                        i = j
                    }
                    else -> { append(ch); i++ }
                }
            }
        }
    }
}

@Composable
private fun CodeBlock(language: String, code: String, fontSize: Int = 13) {
    val context = LocalContext.current
    var copied by remember(code) { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1600); copied = false } }
    val annotated = remember(code, language) { highlightCode(code, language) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(HermesCodeSurface.background)) {
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(
                    language.ifBlank { "code" },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace, color = HermesCodeSurface.muted
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = {
                    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("code", code))
                    copied = true
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                HermesIcon(
                    if (copied) HermesIcons.Check else HermesIcons.Copy,
                    if (copied) "نُسخ الكود" else "نسخ الكود",
                    modifier = Modifier.size(16.dp),
                    tint = if (copied) MaterialTheme.semanticColors.success else HermesCodeSurface.text
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (copied) "نُسخ" else "نسخ", style = MaterialTheme.typography.bodySmall,
                    color = if (copied) MaterialTheme.semanticColors.success else HermesCodeSurface.text
                )
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
                annotated, modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = fontSize.sp, lineHeight = (fontSize + 6).sp),
                fontFamily = FontFamily.Monospace
            )
        }
    }
}