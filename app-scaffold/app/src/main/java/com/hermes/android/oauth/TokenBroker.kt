package com.hermes.android.oauth

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * وسيط الأذونات خارج الضيف (127.0.0.1:8767). أداة الربط الوحيدة للوكيل
 * تطلب هنا؛ الوسيط يفرض Allow/Ask/Deny للقراءة/الكتابة/الخلفية فعلياً،
 * يحقن ترويسة التفويض من الخزنة، يجدد بالrefresh عند الانتهاء/401،
 * ولا يعيد الرمز أبداً. الخلفية = التطبيق غير ظاهر أو لا دور محادثة نشط.
 */
object TokenBroker {
    const val PORT = 8767
    /** منفذ Wabi المحلي: POST /wabi على 127.0.0.1 (جلسة متصفح، لا OAuth). */
    const val WABI_PORT = 8771
    const val WABI_CLIENT_ID = "6c270a38-bb03-4c8a-90e5-44f67fbc8257"
    @Volatile var appForeground: Boolean = true
    @Volatile var chatTurnActive: Boolean = false

    data class ApprovalRequest(
        val serviceId: String, val serviceName: String, val accountLabel: String,
        val kind: String, val method: String, val path: String
    )

    /** تعيّنه الواجهة: يعرض حوار موافقة ويرجع true عند السماح. */
    @Volatile var approvalHandler: ((ApprovalRequest) -> Boolean)? = null

    private val started = AtomicBoolean(false)
    private val pool = Executors.newCachedThreadPool()

    private val apiBase = mapOf(
        "github" to "https://api.github.com",
        "gitlab" to "https://gitlab.com/api/v4",
        "slack" to "https://slack.com/api",
        "linear" to "https://api.linear.app",
        "gmail" to "https://gmail.googleapis.com",
        "calendar" to "https://www.googleapis.com/calendar/v3",
        "drive" to "https://www.googleapis.com/drive/v3",
        "docs" to "https://docs.googleapis.com/v1",
        "sheets" to "https://sheets.googleapis.com/v4",
        "contacts" to "https://people.googleapis.com/v1",
        "tasks" to "https://tasks.googleapis.com/tasks/v1",
        "outlook" to "https://graph.microsoft.com/v1.0"
    )

    fun start(ctx: Context) {
        if (!started.compareAndSet(false, true)) return
        val appCtx = ctx.applicationContext
        pool.execute {
            runCatching {
                ServerSocket(WABI_PORT, 8, InetAddress.getByName("127.0.0.1")).use { server ->
                    while (true) {
                        val socket = server.accept()
                        pool.execute {
                            runCatching { handle(appCtx, socket) }
                            runCatching { socket.close() }
                        }
                    }
                }
            }
        }
        pool.execute {
            runCatching {
                ServerSocket(PORT, 8, InetAddress.getByName("127.0.0.1")).use { server ->
                    while (true) {
                        val socket = server.accept()
                        pool.execute {
                            runCatching { handle(appCtx, socket) }
                            runCatching { socket.close() }
                        }
                    }
                }
            }
            started.set(false)
        }
    }

    private fun handle(ctx: Context, socket: java.net.Socket) {
        val reader = socket.getInputStream().bufferedReader()
        val requestLine = reader.readLine().orEmpty()
        var length = 0
        var secret = ""
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isBlank()) break
            val parts = line.split(":", limit = 2)
            if (parts.size == 2) when (parts[0].trim().lowercase()) {
                "content-length" -> length = parts[1].trim().toIntOrNull() ?: 0
                "x-hermes-broker-token" -> secret = parts[1].trim()
            }
        }
        val body = if (length > 0) {
            val buf = CharArray(length.coerceAtMost(1_000_000))
            var read = 0
            while (read < buf.size) {
                val n = reader.read(buf, read, buf.size - read)
                if (n <= 0) break
                read += n
            }
            String(buf, 0, read)
        } else ""
        val out = socket.getOutputStream()
        fun reply(code: Int, json: JSONObject) {
            val b = json.toString().toByteArray(Charsets.UTF_8)
            out.write(("HTTP/1.1 $code OK\r\nContent-Type: application/json\r\n" +
                "Content-Length: ${b.size}\r\nConnection: close\r\n\r\n").toByteArray())
            out.write(b); out.flush()
        }
        val isWabi = requestLine.startsWith("POST /wabi")
        if (!isWabi && !requestLine.startsWith("POST /api")) {
            reply(404, JSONObject().put("error", "not_found")); return
        }
        if (secret.isBlank() || secret != TokenVault.brokerSecret(ctx)) {
            reply(403, JSONObject().put("error", "bad_broker_token")); return
        }
        val req = runCatching { JSONObject(body) }.getOrElse {
            reply(400, JSONObject().put("error", "bad_json")); return
        }
        val serviceId = if (isWabi) "wabi" else req.optString("service")
        val method = req.optString("method", "GET").uppercase()
        val path = if (isWabi) "/wabi" else req.optString("path")
        if (isWabi) {
            val account = TokenVault.activeAccount(ctx, "wabi")
            if (account == null) {
                reply(409, JSONObject().put("error", "not_connected")
                    .put("hint", "اربط Wabi من «الروابط» وسجّل الدخول في متصفح التطبيق.")); return
            }
            val kind = if (method == "GET" || method == "HEAD") "read" else "write"
            val perms = TokenVault.permissions(ctx, "wabi")
            val background = !appForeground || !chatTurnActive
            val decision = when {
                background && perms.background == "DENY" -> "DENY"
                kind == "read" -> perms.read
                else -> perms.write
            }
            if (decision == "DENY") {
                reply(403, JSONObject().put("error", "permission_denied").put("kind", kind)
                    .put("background", background)
                    .put("hint", "رفضتَ هذا الإجراء في «الروابط»")); return
            }
            val needsAsk = decision == "ASK" ||
                (background && perms.background == "ASK" && decision != "DENY")
            if (needsAsk) {
                val approved = approvalHandler?.invoke(
                    ApprovalRequest("wabi", "Wabi", account.label, kind, method, path)
                ) ?: false
                if (!approved) {
                    reply(403, JSONObject().put("error", "permission_not_approved")
                        .put("kind", kind).put("hint", "لم توافق على هذا الإجراء")); return
                }
            }
            reply(200, JSONObject().put("status", 200).put("service", "wabi")
                .put("account", account.label).put("kind", kind)
                .put("data", JSONObject()
                    .put("mode", "browser-session")
                    .put("client_id", WABI_CLIENT_ID)
                    .put("port", WABI_PORT)
                    .put("url", "https://wabi.ai")))
            return
        }
        val base = apiBase[serviceId]
        if (base == null || !path.startsWith("/") || path.contains("://") || path.contains("..")) {
            reply(400, JSONObject().put("error", "bad_service_or_path")); return
        }
        val account = req.optString("account").takeIf { it.isNotBlank() }
            ?.let { id -> TokenVault.accounts(ctx, serviceId).firstOrNull { it.id == id || it.label == id } }
            ?: TokenVault.activeAccount(ctx, serviceId)
        if (account == null) {
            reply(409, JSONObject().put("error", "not_connected")
                .put("hint", "الخدمة غير مربوطة. اربطها من «الروابط».")); return
        }
        val kind = if (method == "GET" || method == "HEAD") "read" else "write"
        val perms = TokenVault.permissions(ctx, serviceId)
        val background = !appForeground || !chatTurnActive
        val decision = when {
            background && perms.background == "DENY" -> "DENY"
            kind == "read" -> perms.read
            else -> perms.write
        }
        val needsAsk = decision == "ASK" || (background && perms.background == "ASK" && decision != "DENY")
        if (decision == "DENY") {
            reply(403, JSONObject().put("error", "permission_denied").put("kind", kind)
                .put("background", background)
                .put("hint", "رفضتَ هذا الإجراء في «الروابط»")); return
        }
        if (needsAsk) {
            val handler = approvalHandler
            val approved = handler?.invoke(
                ApprovalRequest(serviceId, serviceId, account.label, kind, method, path)
            ) ?: false
            if (!approved) {
                reply(403, JSONObject().put("error", "permission_not_approved").put("kind", kind)
                    .put("hint", "لم توافق على هذا الإجراء")); return
            }
        }
        if (kind == "write" && !account.writeGranted) {
            reply(403, JSONObject().put("error", "needs_step_up")
                .put("hint", "الكتابة تحتاج موافقة إضافية من «الروابط»")); return
        }
        var acct: VaultAccount = account
        if (acct.expiresAtMs in 1..System.currentTimeMillis()) {
            refresh(ctx, serviceId, acct)?.let { acct = it }
        }
        var (code, text) = upstream(base, method, path, req.optJSONObject("body"), acct.accessToken, serviceId)
        if (code == 401) {
            refresh(ctx, serviceId, acct)?.let { fresh ->
                acct = fresh
                val retry = upstream(base, method, path, req.optJSONObject("body"), acct.accessToken, serviceId)
                code = retry.first; text = retry.second
            }
        }
        val payload = runCatching { JSONObject(text) }
            .getOrElse { JSONObject().put("raw", text.take(20000)) }
        reply(if (code in 200..599) code else 502, JSONObject()
            .put("status", code).put("service", serviceId)
            .put("account", acct.label).put("kind", kind).put("data", payload))
    }

    private fun upstream(
        base: String, method: String, path: String, body: JSONObject?,
        token: String, serviceId: String
    ): Pair<Int, String> {
        val c = URL(base + path).openConnection() as HttpURLConnection
        c.requestMethod = method
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("Accept", "application/json")
        c.setRequestProperty("Authorization", "Bearer $token")
        if (serviceId == "github") c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        if (body != null && method != "GET" && method != "HEAD") {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        // انقطاع المنبع (EOF/مهلة/لا شبكة) يجب أن يرجع 502 صريحاً للوكيل،
        // لا أن يغلق مقبس الوسيط بلا رد فينهار العميل. responseCode نفسه
        // قد يرمي IOException، لذا يُقرأ داخل runCatching مرة واحدة.
        return runCatching {
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val buf = ByteArray(2_000_000)
            var total = 0
            stream?.use { ins ->
                while (total < buf.size) {
                    val n = ins.read(buf, total, buf.size - total)
                    if (n <= 0) break
                    total += n
                }
            }
            code to String(buf, 0, total, Charsets.UTF_8)
        }.getOrElse { e ->
            502 to JSONObject().put("error", "upstream_unreachable")
                .put("detail", e.javaClass.simpleName).toString()
        }
    }

    /** تجديد بالrefresh token من الخزنة؛ Google بلا refresh (تجديد صامت بالواجهة). */
    fun refresh(ctx: Context, serviceId: String, account: VaultAccount): VaultAccount? {
        if (account.refreshToken.isBlank()) return null
        val svc = HermesOAuthServices.byId(serviceId) ?: return null
        if (svc.tokenUrl.isBlank()) return null
        val json = OAuthEngine.refreshToken(svc, account.refreshToken) ?: return null
        val fresh = account.copy(
            accessToken = json.first,
            refreshToken = json.second.ifBlank { account.refreshToken },
            expiresAtMs = if (json.third > 0) System.currentTimeMillis() + json.third * 1000L else 0L
        )
        TokenVault.putAccount(ctx, serviceId, fresh, makeActive = false)
        return fresh
    }

    /** موافقة متزامنة من خيط الوسيط مع مهلة؛ الواجهة تعرض الحوار. */
    fun awaitApproval(
        request: ApprovalRequest,
        show: (ApprovalRequest, (Boolean) -> Unit) -> Unit
    ): Boolean {
        val latch = CountDownLatch(1)
        val result = AtomicReference(false)
        show(request) { ok -> result.set(ok); latch.countDown() }
        latch.await(60, TimeUnit.SECONDS)
        return result.get()
    }
}
