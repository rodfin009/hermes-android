package com.hermes.android.net

import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * حدث نشاط حقيقي وصل من الخادم أثناء البث — لا يُخترع أي حدث:
 * كل قيمة هنا مأخوذة حرفياً من إطار SSE فعلي (أي صيغة
 * OpenAI-compatible شائعة: reasoning_content / tool_calls /
 * رسائل role=tool / أحداث SSE مسمّاة / حقول status-type).
 * إن لم يرسل الخادم شيئاً من هذا، لا يصل أي حدث إطلاقاً.
 */
sealed interface ChatActivity {
    /** جزء من نص التفكير (reasoning_content / reasoning / thinking). */
    data class Reasoning(val delta: String) : ChatActivity

    /** بدأ استدعاء أداة؛ [name] اسمها كما أرسله الخادم. */
    data class ToolCallStarted(val id: String?, val name: String) : ChatActivity

    /** جزء متدفق من وسائط استدعاء أداة (arguments fragment). */
    data class ToolCallArguments(
        val id: String?,
        val name: String?,
        val delta: String
    ) : ChatActivity

    /** نتيجة أداة عادت للوكيل (role=tool أو tool_result)؛ [preview] مقتطف منها. */
    data class ToolResult(
        val id: String?,
        val name: String?,
        val preview: String
    ) : ChatActivity

    /** حالة نصية صريحة من الخادم (حقل status/progress/message بلا choices). */
    data class Status(val text: String) : ChatActivity

    /**
     * حدث SSE مسمّى (سطر `event:`) أو حقل `type` مخصص لم يُفسَّر
     * أعلاه؛ [detail] أول نص وصفي وُجد فيه إن وُجد.
     */
    data class Event(val name: String, val detail: String?) : ChatActivity

    /** finish_reason من الخادم (stop / tool_calls / length …). */
    data class Finished(val reason: String) : ChatActivity
}

/**
 * عميل HTTP لخادم Hermes API المحلي (OpenAI-compatible) على
 * 127.0.0.1:8642، بـHttpURLConnection فقط (صفر اعتماديات).
 * المفتاح يُقرأ من rootfs/root/.hermes/.env (API_SERVER_KEY)
 * ولا يُسجَّل أبداً.
 */
class HermesApiClient(private val context: Context) {

    private val base = "http://127.0.0.1:8642"

    fun apiKey(): String? {
        val env = File(context.filesDir, "ubuntu-rootfs/root/.hermes/.env")
        if (!env.exists()) return null
        return env.readLines()
            .firstOrNull { it.startsWith("API_SERVER_KEY=") }
            ?.substringAfter('=')?.trim()?.trim('"', '\'')
            ?.takeIf { it.isNotEmpty() }
    }

    private fun connection(path: String, method: String): HttpURLConnection =
        (URL(base + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 5_000
            readTimeout = 600_000
            setRequestProperty("Accept", "application/json")
            apiKey()?.let { setRequestProperty("Authorization", "Bearer $it") }
        }

    /** GET /health — true إن كان API server حياً. */
    suspend fun health(): Boolean = withContext(Dispatchers.IO) {
        try {
            // /health عام: بلا قراءة .env ولا مفتاح في كل فحص.
            val conn = (URL(base + "/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 1_500
                readTimeout = 3_000
            }
            val ok = conn.responseCode in 200..299
            conn.disconnect()
            ok
        } catch (_: Exception) {
            false
        }
    }

    data class ChatTurn(
        val role: String,
        val content: String,
        val imageDataUris: List<String> = emptyList()
    )

    /**
     * POST /v1/chat/completions مع بث SSE؛ كل جزء نصي يصل إلى
     * [onDelta]، وأحداث النشاط الحقيقية (تفكير/أدوات/حالة) تصل
     * إلى [onActivity] إن مُرِّر. [onActivity] قبل [onDelta] عمداً
     * حتى يبقى النداء الحالي `chat(history, model) { … }` صالحاً.
     * النداءان على الخيط الرئيسي. إلغاء الـcoroutine يقطع الاتصال
     * فعلياً (زر الإيقاف). يعيد النص الكامل، أو يرمي استثناء
     * برسالة مفهومة (منها أخطاء `error` داخل البث نفسه).
     */
    suspend fun chat(
        history: List<ChatTurn>,
        model: String?,
        onActivity: ((ChatActivity) -> Unit)? = null,
        onDelta: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("model", model?.takeIf { it.isNotBlank() } ?: "hermes")
            put("stream", true)
            put("messages", JSONArray().apply {
                history.forEach { turn ->
                    val message = JSONObject().put("role", turn.role)
                    if (turn.imageDataUris.isEmpty()) {
                        message.put("content", turn.content)
                    } else {
                        val parts = JSONArray().apply {
                            put(JSONObject().put("type", "text").put("text", turn.content))
                            turn.imageDataUris.forEach { dataUri ->
                                put(
                                    JSONObject()
                                        .put("type", "image_url")
                                        .put("image_url", JSONObject().put("url", dataUri))
                                )
                            }
                        }
                        message.put("content", parts)
                    }
                    put(message)
                }
            })
        }
        val conn = connection("/v1/chat/completions", "POST").apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "text/event-stream")
        }
        // إلغاء المهمة (زر إيقاف) يجب أن يحرّر readLine المحجوب فوراً.
        val job = currentCoroutineContext()[Job]
        val cancelHandle = job?.invokeOnCompletion { cause -> if (cause != null) runCatching { conn.disconnect() } }
        try {
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = try {
                    conn.errorStream?.bufferedReader()?.readText()?.take(400) ?: ""
                } catch (_: Exception) { "" }
                val detail = runCatching {
                    val root = JSONObject(err)
                    root.optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() }
                        ?: root.optString("message").takeIf { it.isNotBlank() }
                        ?: root.optString("detail").takeIf { it.isNotBlank() }
                }.getOrNull() ?: err
                error("Hermes API أعاد HTTP $code" + if (detail.isNotBlank()) ": $detail" else "")
            }
            val full = StringBuilder()
            val parser = ChunkParser()
            var done = false
            var sawFinish = false

            suspend fun dispatch(eventName: String?, data: String) {
                if (data == "[DONE]") {
                    done = true
                    return
                }
                val parsed = parser.parse(data, eventName)
                if (parsed.activities.any { it is ChatActivity.Finished }) sawFinish = true
                if (parsed.delta.isEmpty() && parsed.activities.isEmpty()) return
                if (parsed.delta.isNotEmpty()) full.append(parsed.delta)
                withContext(Dispatchers.Main) {
                    if (onActivity != null) parsed.activities.forEach(onActivity)
                    if (parsed.delta.isNotEmpty()) onDelta(parsed.delta)
                }
            }

            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                var eventName: String? = null
                val dataLines = StringBuilder()
                val bareJson = StringBuilder() // رد JSON كامل بلا SSE (ربما متعدد الأسطر)
                while (!done) {
                    val line = reader.readLine() ?: break
                    when {
                        line.isBlank() -> {
                            // نهاية إطار SSE
                            if (dataLines.isNotEmpty()) {
                                dispatch(eventName, dataLines.toString().trim())
                                dataLines.setLength(0)
                            }
                            eventName = null
                        }
                        line.startsWith(":") -> Unit // تعليق/keepalive — ليس نشاطاً
                        line.startsWith("event:") ->
                            eventName = line.removePrefix("event:").trim().ifEmpty { null }
                        line.startsWith("data:") -> {
                            if (dataLines.isNotEmpty()) dataLines.append('\n')
                            dataLines.append(line.removePrefix("data:").trim())
                        }
                        else -> {
                            // سطر عارٍ: JSON كامل بلا بث، أو بقية إطار بلا سطر فارغ.
                            val trimmed = line.trim()
                            if (dataLines.isNotEmpty()) {
                                dispatch(eventName, dataLines.toString().trim())
                                dataLines.setLength(0)
                                eventName = null
                            }
                            if (trimmed.startsWith("{") || bareJson.isNotEmpty()) {
                                bareJson.append(trimmed)
                                // جرّب فوراً (رد من سطر واحد)؛ وإن فشل انتظر بقية الأسطر.
                                if (runCatching { JSONObject(bareJson.toString()) }.isSuccess) {
                                    dispatch(null, bareJson.toString())
                                    bareJson.setLength(0)
                                }
                            }
                        }
                    }
                }
                if (!done && dataLines.isNotEmpty()) {
                    dispatch(eventName, dataLines.toString().trim())
                }
                if (bareJson.isNotEmpty()) {
                    // parse يتسامح مع JSON غير صالح؛ خطأ الخادم الصريح يمرّ.
                    dispatch(null, bareJson.toString())
                }
            }
            if (!done && !sawFinish) throw java.io.IOException("انتهى البث قبل اكتمال الرد")
            full.toString()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (job?.isCancelled == true) throw CancellationException("أُوقف الطلب")
            throw e
        } finally {
            cancelHandle?.dispose()
            conn.disconnect()
        }
    }

    private data class ParsedChunk(
        val delta: String = "",
        val activities: List<ChatActivity> = emptyList()
    )

    /**
     * مفسّر إطارات البث لطلب واحد: يتتبع استدعاءات الأدوات
     * الجارية (بـid أو index) حتى لا يتكرر حدث البدء مع كل جزء
     * وسائط، ويربط أجزاء الوسائط باسم أداتها.
     */
    private class ChunkParser {
        private val toolNames = mutableMapOf<String, String>()
        private val startedTools = mutableSetOf<String>()
        // بعض النماذج/البوابات تضع التفكير داخل content بوسم <think> بدل
        // reasoning_content. نفصله فقط إن بدأ الرد به، حتى لا نمس كوداً
        // يذكره لاحقاً داخل الرد نفسه.
        private var thinkState = 0 // 0 لم يُحسم، 1 داخل التفكير، 2 رد عادي
        private var thinkPending = ""

        private fun splitThinkTags(
            delta: String,
            activities: MutableList<ChatActivity>,
            finishing: Boolean = false
        ): String {
            if (thinkState == 2) return delta
            var buf = thinkPending + delta
            thinkPending = ""
            val out = StringBuilder()
            while (buf.isNotEmpty()) {
                if (thinkState == 0) {
                    val trimmed = buf.trimStart()
                    val open = listOf("<think>", "<thinking>")
                        .firstOrNull { trimmed.startsWith(it) }
                    when {
                        open != null -> {
                            thinkState = 1
                            buf = trimmed.removePrefix(open)
                        }
                        trimmed.isEmpty() ||
                            listOf("<think>", "<thinking>").any { it.startsWith(trimmed) } -> {
                            if (finishing) {
                                thinkState = 2; out.append(buf); buf = ""
                            } else {
                                thinkPending = buf; buf = ""
                            }
                        }
                        else -> {
                            thinkState = 2; out.append(buf); buf = ""
                        }
                    }
                } else { // داخل التفكير
                    val close = listOf("</think>", "</thinking>")
                        .map { it to buf.indexOf(it) }
                        .filter { it.second >= 0 }
                        .minByOrNull { it.second }
                    if (close != null) {
                        val (tag, idx) = close
                        if (idx > 0) activities += ChatActivity.Reasoning(buf.substring(0, idx))
                        thinkState = 2
                        buf = buf.substring(idx + tag.length).trimStart('\n', '\r')
                        out.append(buf); buf = ""
                    } else if (finishing) {
                        if (buf.isNotEmpty()) activities += ChatActivity.Reasoning(buf)
                        buf = ""
                    } else {
                        // احتفظ بذيل قد يكون بداية وسم إغلاق مقطوع بين قطعتين.
                        var keep = 0
                        for (tag in listOf("</think>", "</thinking>")) {
                            for (k in 1 until tag.length) {
                                if (buf.endsWith(tag.substring(0, k))) keep = maxOf(keep, k)
                            }
                        }
                        val emit = if (keep > 0) buf.dropLast(keep) else buf
                        if (emit.isNotEmpty()) activities += ChatActivity.Reasoning(emit)
                        thinkPending = if (keep > 0) buf.takeLast(keep) else ""
                        buf = ""
                    }
                }
            }
            return out.toString()
        }

        fun parse(json: String, eventName: String?): ParsedChunk {
            val root = try {
                JSONObject(json)
            } catch (_: Exception) {
                // بيانات غير JSON داخل حدث مسمّى: انقلها كما هي، لا تخترع تفسيراً.
                return if (eventName != null && json.isNotBlank()) {
                    ParsedChunk(activities = listOf(ChatActivity.Event(eventName, json.take(300))))
                } else ParsedChunk()
            }

            // خطأ صريح داخل البث: أظهره بدل رد فارغ صامت.
            root.optJSONObject("error")?.let { err ->
                val msg = str(err, "message") ?: err.toString().take(300)
                error("Hermes API: $msg")
            }
            if (str(root, "type") == "error") {
                error("Hermes API: ${detailOf(root) ?: json.take(300)}")
            }

            val activities = mutableListOf<ChatActivity>()
            var delta = ""
            val choices = root.optJSONArray("choices")
            val first = choices?.optJSONObject(0)
            if (first != null) {
                val part = first.optJSONObject("delta") ?: first.optJSONObject("message")
                if (part != null) {
                    delta = parsePart(part, activities)
                }
                val finish = str(first, "finish_reason")
                delta = splitThinkTags(delta, activities, finishing = finish != null)
                finish?.let {
                    activities += ChatActivity.Finished(it)
                }
            }

            // أحداث مخصصة بلا choices (Hermes/وكلاء آخرون): type/status/…
            val custom = when {
                first != null -> null
                root.has("type") || root.has("status") || root.has("progress") ||
                    root.has("tool") || root.has("tool_name") -> root
                else -> root.optJSONObject("data")?.takeIf {
                    it.has("type") || it.has("status") || it.has("tool") || it.has("tool_name")
                }
            }
            if (custom != null) {
                val type = str(custom, "type")
                val tool = str(custom, "tool") ?: str(custom, "tool_name")
                when {
                    tool != null && type?.contains("result") == true ->
                        activities += ChatActivity.ToolResult(
                            str(custom, "id") ?: str(custom, "tool_call_id"),
                            tool,
                            (detailOf(custom) ?: "").take(400)
                        )
                    tool != null ->
                        activities += ChatActivity.ToolCallStarted(
                            str(custom, "id") ?: str(custom, "tool_call_id"), tool
                        )
                    type != null ->
                        activities += ChatActivity.Event(type, detailOf(custom))
                    else ->
                        detailOf(custom)?.let { activities += ChatActivity.Status(it) }
                }
            }

            // حدث SSE مسمّى لم يُفسَّر أعلاه: انقله باسمه الحقيقي.
            if (eventName != null && eventName != "message" && activities.isEmpty()) {
                activities += ChatActivity.Event(eventName, detailOf(root))
            }
            return ParsedChunk(delta, activities)
        }

        /** يفسّر delta/message واحداً؛ يعيد نص المحتوى فقط. */
        private fun parsePart(part: JSONObject, activities: MutableList<ChatActivity>): String {
            val role = str(part, "role")
            val toolCallId = str(part, "tool_call_id")

            // تفكير: حقول شائعة بصيغ مختلفة.
            for (key in listOf("reasoning_content", "reasoning", "thinking", "thought")) {
                val value = part.opt(key) ?: continue
                val text = when (value) {
                    is String -> value
                    is JSONObject -> str(value, "text") ?: str(value, "content") ?: ""
                    else -> ""
                }
                if (text.isNotEmpty()) activities += ChatActivity.Reasoning(text)
            }

            // استدعاءات أدوات (حديثة) + function_call القديمة.
            part.optJSONArray("tool_calls")?.let { calls ->
                for (i in 0 until calls.length()) {
                    calls.optJSONObject(i)?.let { parseToolCall(it, activities) }
                }
            }
            part.optJSONObject("function_call")?.let { fn ->
                parseToolCall(
                    JSONObject().put("function", fn).put("index", 0), activities
                )
            }

            val content = contentText(part.opt("content"), activities)
            if (role == "tool" || (toolCallId != null && content.isNotEmpty())) {
                // نتيجة أداة: نشاط يُعرض، لا جزء من رد الوكيل النصي.
                if (content.isNotEmpty()) {
                    activities += ChatActivity.ToolResult(
                        toolCallId, str(part, "name"), content.take(400)
                    )
                }
                return ""
            }
            return content
        }

        private fun parseToolCall(call: JSONObject, activities: MutableList<ChatActivity>) {
            val fn = call.optJSONObject("function")
            val id = str(call, "id")
            val index = if (call.has("index") && !call.isNull("index")) {
                call.optInt("index", -1).takeIf { it >= 0 }
            } else null
            val name = fn?.let { str(it, "name") } ?: str(call, "name")
            val key = id ?: index?.let { "index:$it" } ?: name ?: return
            if (name != null) toolNames[key] = name
            val knownName = toolNames[key]
            if (knownName != null && startedTools.add(key)) {
                activities += ChatActivity.ToolCallStarted(id, knownName)
            }
            val argsValue = fn?.opt("arguments") ?: call.opt("arguments") ?: call.opt("input")
            val args = when (argsValue) {
                is String -> argsValue
                is JSONObject -> argsValue.toString()
                is JSONArray -> argsValue.toString()
                else -> ""
            }
            if (args.isNotEmpty()) {
                activities += ChatActivity.ToolCallArguments(id, knownName, args)
            }
        }

        /**
         * محتوى نصي أو مصفوفة أجزاء ({type:text|output_text|reasoning…}).
         * أجزاء التفكير تذهب للنشاط لا للنص.
         */
        private fun contentText(value: Any?, activities: MutableList<ChatActivity>): String =
            when (value) {
                is String -> value
                is JSONArray -> buildString {
                    for (i in 0 until value.length()) {
                        val item = value.optJSONObject(i) ?: continue
                        val type = str(item, "type") ?: ""
                        val text = str(item, "text") ?: str(item, "content") ?: ""
                        when {
                            text.isEmpty() -> Unit
                            type.contains("reasoning") || type.contains("thinking") ->
                                activities += ChatActivity.Reasoning(text)
                            type == "tool_result" ->
                                activities += ChatActivity.ToolResult(
                                    str(item, "tool_use_id") ?: str(item, "id"),
                                    str(item, "name"),
                                    text.take(400)
                                )
                            else -> append(text)
                        }
                    }
                }
                is JSONObject -> str(value, "text") ?: str(value, "content") ?: ""
                else -> ""
            }

        /** أول نص وصفي معقول في كائن حدث مخصص. */
        private fun detailOf(obj: JSONObject): String? {
            for (key in listOf("message", "status", "detail", "text", "description", "progress")) {
                val v = obj.opt(key) ?: continue
                val text = when (v) {
                    is String -> v
                    is Number, is Boolean -> v.toString()
                    else -> continue
                }
                if (text.isNotBlank()) return text.take(300)
            }
            return null
        }

        /** optString آمن ضد JSONObject.NULL والقيم غير النصية. */
        private fun str(obj: JSONObject, key: String): String? {
            if (!obj.has(key) || obj.isNull(key)) return null
            val v = obj.opt(key)
            return (v as? String)?.takeIf { it.isNotEmpty() }
        }
    }
}
