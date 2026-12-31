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
    @Volatile var appForeground: Boolean = true
    @Volatile var chatTurnActive: Boolean = false

    data class ApprovalRequest(
        val serviceId: String, val serviceName: String, val accountLabel: String,
        val kind: String, val method: String, val path: String, val bodyPreview: String = ""
    )

    /** تعيّنه الواجهة: يعرض حوار موافقة ويرجع true عند السماح. */
    @Volatile var approvalHandler: ((ApprovalRequest) -> Boolean)? = null

    private val started = AtomicBoolean(false)
    private val pool = Executors.newFixedThreadPool(8)
    private val approvalSemaphore = java.util.concurrent.Semaphore(1)
    private val refreshLocks = java.util.concurrent.ConcurrentHashMap<String, Any>()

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

    // قائمة نقاط نهاية مغلقة لكل خدمة: أي طريقة/مسار خارجها يُرفض
    // قبل الأذونات والحساب (fail-closed)، فلا يمر مسار مجهول بتصنيف كتابة.
    private val endpointAllowlist: Map<String, List<Regex>> = mapOf(
        "github" to listOf(
            Regex("^(GET|HEAD) /(user|user/repos|user/orgs|repos/[^/]+/[^/]+(/.*)?|orgs/[^/]+(/.*)?|search/(repositories|issues|code|users))$"),
            Regex("^(POST|PATCH|PUT|DELETE) /(user/repos|repos/[^/]+/[^/]+(/.*)?|orgs/[^/]+/repos)$")
        ),
        "gitlab" to listOf(
            Regex("^(GET|HEAD) /(user|projects(/.*)?|groups(/.*)?)$"),
            Regex("^(POST|PATCH|PUT|DELETE) /(projects(/.*)?|groups/[^/]+/projects)$")
        ),
        "slack" to listOf(
            Regex("^(GET|HEAD) /(auth\\.test|channels\\.list|conversations\\.(list|history|replies)|users\\.(list|info))$"),
            Regex("^POST /(chat\\.postMessage|conversations\\.(open|join|leave)|reactions\\.add)$")
        ),
        "linear" to listOf(Regex("^POST /graphql$")),
        "gmail" to listOf(
            Regex("^(GET|HEAD) /gmail/v1/users/me/(messages(/.*)?|labels(/.*)?|profile)$"),
            Regex("^POST /gmail/v1/users/me/messages/(send|trash|untrash|modify)$")
        ),
        "calendar" to listOf(
            Regex("^(GET|HEAD) /(calendars/[^/]+/events(/.*)?|users/me/calendarList)$"),
            Regex("^(POST|PATCH|PUT|DELETE) /calendars/[^/]+/events(/.*)?$")
        ),
        "drive" to listOf(
            Regex("^(GET|HEAD) /files(/.*)?$"),
            Regex("^(POST|PATCH|PUT|DELETE) /files(/.*)?$")
        ),
        "docs" to listOf(
            Regex("^(GET|HEAD) /documents/[^/]+$"),
            Regex("^POST /documents(/[^/]+:batchUpdate)?$")
        ),
        "sheets" to listOf(
            Regex("^(GET|HEAD) /spreadsheets/[^/]+(/values/.*)?$"),
            Regex("^(POST|PUT|PATCH) /spreadsheets(/[^/]+(/values/.*|:batchUpdate))?$")
        ),
        "contacts" to listOf(
            Regex("^(GET|HEAD) /people(/.*)?$"),
            Regex("^(POST|PATCH|PUT|DELETE) /people(/.*)?$")
        ),
        "tasks" to listOf(
            Regex("^(GET|HEAD) /lists(/.*)?$"),
            Regex("^(POST|PATCH|PUT|DELETE) /lists(/.*)?$")
        ),
        "outlook" to listOf(
            Regex("^(GET|HEAD) /me/(messages(/.*)?|events(/.*)?|contacts(/.*)?|drive(/.*)?)$"),
            Regex("^(POST|PATCH|PUT|DELETE) /me/(sendMail|messages(/.*)?|events(/.*)?|contacts(/.*)?)$")
        )
    )

    fun start(ctx: Context) {
        if (!started.compareAndSet(false, true)) return
        val appCtx = ctx.applicationContext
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
        socket.soTimeout = 10_000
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
        if (!requestLine.startsWith("POST /api")) {
            reply(404, JSONObject().put("error", "not_found")); return
        }
        if (secret.isBlank() || !java.security.MessageDigest.isEqual(secret.toByteArray(Charsets.UTF_8), TokenVault.brokerSecret(ctx).toByteArray(Charsets.UTF_8))) {
            reply(403, JSONObject().put("error", "bad_broker_token")); return
        }
        val req = runCatching { JSONObject(body) }.getOrElse {
            reply(400, JSONObject().put("error", "bad_json")); return
        }
        val serviceId = req.optString("service")
        val method = req.optString("method", "GET").uppercase()
        val path = req.optString("path")
        val base = apiBase[serviceId]
        val lowerPath = path.lowercase()
        if (base == null || !path.startsWith("/") || path.contains("://") || path.contains("..") ||
            lowerPath.contains("%2e") || path.contains("/./") || path.contains("\\") || path.contains("#")) {
            reply(400, JSONObject().put("error", "bad_service_or_path")); return
        }

        val pathOnlyEarly = path.substringBefore('?')
        val allowed = endpointAllowlist[serviceId]?.any { it.matches("$method $pathOnlyEarly") } == true
        if (!allowed) {
            reply(403, JSONObject().put("error", "endpoint_not_allowed")
                .put("hint", "نقطة النهاية غير مسموحة لهذه الخدمة")); return
        }
        val account = req.optString("account").takeIf { it.isNotBlank() }
            ?.let { id -> TokenVault.accounts(ctx, serviceId).firstOrNull { it.id == id || it.label == id } }
            ?: TokenVault.activeAccount(ctx, serviceId)
        if (account == null) {
            reply(409, JSONObject().put("error", "not_connected")
                .put("hint", "الخدمة غير مربوطة. اربطها من «الروابط».")); return
        }
        // تصنيف مغلق: GET لا يُعد قراءة إلا لمسارات قراءة معروفة؛
        // مسارات كتابة GET (مثل Slack) أو المجهولة تُعامل كتابة.
        val readPrefixes = listOf("/user","/repos/","/orgs/","/search/","/projects","/groups","/channels.list","/conversations.list","/conversations.history","/users.list","/users.info","/auth.test","/gmail/v1/users/me/messages","/gmail/v1/users/me/labels","/calendars","/files","/documents/","/spreadsheets/","/people/","/lists","/me/")
        val pathOnly = path.substringBefore('?')
        val mutating = Regex("(post|send|create|update|delete|trash|modify|insert|patch|write|upload|move|copy|star|archive|mark|set|add|remove|invite|kick|join|leave|open|close|react|pin|unpin)", RegexOption.IGNORE_CASE).containsMatchIn(pathOnly)
        val kind = if ((method == "GET" || method == "HEAD") && !mutating && readPrefixes.any { pathOnly.startsWith(it) }) "read" else "write"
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
        val svc = HermesOAuthServices.byId(serviceId)
        if (svc != null && account.scopes.isNotEmpty()) {
            val required = if (kind == "write") svc.writeScopes else svc.scopes
            if (required.isNotEmpty() && !account.scopes.containsAll(required)) {
                reply(403, JSONObject().put("error", if (kind == "write") "needs_step_up" else "scope_not_granted")
                    .put("hint", "نطاقات الحساب الممنوحة لا تكفي لهذا الإجراء")); return
            }
        }
        if (kind == "write" && !account.writeGranted) {
            reply(403, JSONObject().put("error", "needs_step_up")
                .put("hint", "الكتابة تحتاج موافقة إضافية من «الروابط»")); return
        }
        if (needsAsk) {
            val handler = approvalHandler
            val approved = handler?.invoke(
                ApprovalRequest(serviceId, serviceId, account.label, kind, method, path, req.optJSONObject("body")?.toString()?.take(500) ?: "")
            ) ?: false
            if (!approved) {
                reply(403, JSONObject().put("error", "permission_not_approved").put("kind", kind)
                    .put("hint", "لم توافق على هذا الإجراء")); return
            }
        }
        var acct: VaultAccount = account
        if (acct.expiresAtMs in 1..(System.currentTimeMillis() + 60_000L)) {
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
        c.instanceFollowRedirects = false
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
        val lock = refreshLocks.computeIfAbsent("$serviceId/${account.id}") { Any() }
        return synchronized(lock) { refreshLocked(ctx, serviceId, account) }
    }
    private fun refreshLocked(ctx: Context, serviceId: String, accountIn: VaultAccount): VaultAccount? {
        val current = TokenVault.accounts(ctx, serviceId).firstOrNull { it.id == accountIn.id }
        val account = if (current != null && current.accessToken != accountIn.accessToken &&
            (current.expiresAtMs == 0L || current.expiresAtMs > System.currentTimeMillis() + 60_000L)) return current else accountIn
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
        approvalSemaphore.acquire()
        try {
        val latch = CountDownLatch(1)
        val result = AtomicReference(false)
        show(request) { ok -> result.set(ok); latch.countDown() }
        latch.await(60, TimeUnit.SECONDS)
        return result.get()
        } finally { approvalSemaphore.release() }
    }
}
