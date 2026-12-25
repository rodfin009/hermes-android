package com.hermes.android.net

import android.content.Context
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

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
            readTimeout = 120_000
            setRequestProperty("Accept", "application/json")
            apiKey()?.let { setRequestProperty("Authorization", "Bearer $it") }
        }

    /** GET /health — true إن كان API server حياً. */
    suspend fun health(): Boolean = withContext(Dispatchers.IO) {
        try {
            val conn = connection("/health", "GET")
            conn.readTimeout = 3_000
            val ok = conn.responseCode in 200..299
            conn.disconnect()
            ok
        } catch (_: Exception) {
            false
        }
    }

    data class ChatTurn(val role: String, val content: String)

    /**
     * POST /v1/chat/completions مع بث SSE؛ كل جزء نصي يصل إلى
     * [onDelta]. إن لم يدعم الخادم البث يُقرأ الرد الكامل دفعة واحدة.
     * يعيد النص الكامل، أو يرمي استثناء برسالة مفهومة.
     */
    suspend fun chat(
        history: List<ChatTurn>,
        model: String?,
        onDelta: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("model", model?.takeIf { it.isNotBlank() } ?: "hermes")
            put("stream", true)
            put("messages", JSONArray().apply {
                history.forEach { turn ->
                    put(JSONObject().put("role", turn.role).put("content", turn.content))
                }
            })
        }
        val conn = connection("/v1/chat/completions", "POST").apply {
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "text/event-stream")
        }
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        if (code !in 200..299) {
            val err = try {
                conn.errorStream?.bufferedReader()?.readText()?.take(400) ?: ""
            } catch (_: Exception) { "" }
            conn.disconnect()
            error("Hermes API أعاد HTTP $code $err")
        }
        val full = StringBuilder()
        BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
            while (true) {
                val line = reader.readLine() ?: break
                val trimmed = line.trim()
                if (trimmed.isEmpty()) continue
                if (trimmed.startsWith("data:")) {
                    val data = trimmed.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    val delta = parseDelta(data)
                    if (delta.isNotEmpty()) {
                        full.append(delta)
                        withContext(Dispatchers.Main) { onDelta(delta) }
                    }
                } else if (trimmed.startsWith("{")) {
                    // رد JSON كامل بلا بث
                    val text = parseFull(trimmed)
                    if (text.isNotEmpty()) {
                        full.append(text)
                        withContext(Dispatchers.Main) { onDelta(text) }
                    }
                }
            }
        }
        conn.disconnect()
        full.toString()
    }

    private fun parseDelta(json: String): String = try {
        val choices = JSONObject(json).optJSONArray("choices")
        val first = choices?.optJSONObject(0)
        first?.optJSONObject("delta")?.optString("content", "") ?: ""
    } catch (_: Exception) { "" }

    private fun parseFull(json: String): String = try {
        val choices = JSONObject(json).optJSONArray("choices")
        val first = choices?.optJSONObject(0)
        first?.optJSONObject("message")?.optString("content", "") ?: ""
    } catch (_: Exception) { "" }
}
