package com.hermes.android.oauth

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class OAuthFlowType { DEVICE, PKCE_CUSTOM_SCHEME, PKCE_LOOPBACK, GOOGLE_AUTHORIZATION }

data class OAuthService(
    val id: String, val displayNameAr: String, val flowType: OAuthFlowType,
    val clientId: String, val authUrl: String = "", val tokenUrl: String = "",
    val deviceCodeUrl: String = "", val redirectUri: String = "",
    val scopes: List<String> = emptyList(), val writeScopes: List<String> = emptyList(), val envKeyAccess: String,
    val envKeyRefresh: String = "", val revocationUrl: String = "",
    val extraAuthParams: Map<String, String> = emptyMap(),
    val scopeParamName: String = "scope", val scopeSeparator: String = " "
)

/** Public client_ids only (registered once by the owner); never any secret. Blank = not configured. */
object HermesOAuthClients {
    const val GITHUB_CLIENT_ID = "Ov23litXKg77wiBvkVQb"
    const val GITLAB_CLIENT_ID = "0f97f2890edc4bd0e3e2bd3072d7e97d5ee00142c16a0f74afb1dd877b7847fc"
    const val SLACK_CLIENT_ID = "13023521420980.13013604439459"
    const val LINEAR_CLIENT_ID = ""
    /** غير مستخدم: عميل loopback يحتاج سراً؛ الربط الفعلي بالعميل الأندرويدي أدناه. */
    const val GOOGLE_CLIENT_ID = ""
    /** Android-type client (package+SHA-1 bound); used via AuthorizationClient, not loopback. */
    const val GOOGLE_ANDROID_CLIENT_ID = "444689264680-d9eudchv8iq7qvd7eig0fu57nfpqu1t9.apps.googleusercontent.com"
    const val OUTLOOK_CLIENT_ID = ""
}

object HermesOAuthServices {
    val all = listOf(
        OAuthService("github", "GitHub", OAuthFlowType.DEVICE, HermesOAuthClients.GITHUB_CLIENT_ID,
            tokenUrl = "https://github.com/login/oauth/access_token",
            deviceCodeUrl = "https://github.com/login/device/code",
            scopes = listOf("read:org"), writeScopes = listOf("repo"), envKeyAccess = "GITHUB_PERSONAL_ACCESS_TOKEN"),
        OAuthService("gitlab", "GitLab", OAuthFlowType.PKCE_CUSTOM_SCHEME, HermesOAuthClients.GITLAB_CLIENT_ID,
            authUrl = "https://gitlab.com/oauth/authorize", tokenUrl = "https://gitlab.com/oauth/token",
            redirectUri = "hermes://oauth/gitlab", scopes = listOf("read_api", "read_repository"), writeScopes = listOf("api"),
            envKeyAccess = "GITLAB_PERSONAL_ACCESS_TOKEN", envKeyRefresh = "GITLAB_REFRESH_TOKEN",
            revocationUrl = "https://gitlab.com/oauth/revoke"),
        OAuthService("slack", "Slack", OAuthFlowType.PKCE_CUSTOM_SCHEME, HermesOAuthClients.SLACK_CLIENT_ID,
            authUrl = "https://slack.com/oauth/v2/authorize", tokenUrl = "https://slack.com/api/oauth.v2.access",
            redirectUri = "hermes://oauth/slack", scopes = listOf("channels:read"), writeScopes = listOf("chat:write"),
            envKeyAccess = "LINK_SLACK_TOKEN", envKeyRefresh = "LINK_SLACK_REFRESH_TOKEN",
            revocationUrl = "https://slack.com/api/auth.revoke",
            scopeParamName = "user_scope", scopeSeparator = ","),
        OAuthService("linear", "Linear", OAuthFlowType.PKCE_CUSTOM_SCHEME, HermesOAuthClients.LINEAR_CLIENT_ID,
            authUrl = "https://linear.app/oauth/authorize", tokenUrl = "https://api.linear.app/oauth/token",
            redirectUri = "hermes://oauth/linear", scopes = listOf("read"), writeScopes = listOf("write"),
            envKeyAccess = "LINEAR_API_KEY", envKeyRefresh = "LINEAR_REFRESH_TOKEN",
            revocationUrl = "https://api.linear.app/oauth/revoke", scopeSeparator = ","),
        OAuthService("gmail", "Gmail", OAuthFlowType.GOOGLE_AUTHORIZATION, HermesOAuthClients.GOOGLE_ANDROID_CLIENT_ID,
            scopes = listOf("https://www.googleapis.com/auth/gmail.readonly", "https://www.googleapis.com/auth/userinfo.email"),
            writeScopes = listOf("https://www.googleapis.com/auth/gmail.send"), envKeyAccess = "GOOGLE_GMAIL_ACCESS_TOKEN",
            revocationUrl = "https://oauth2.googleapis.com/revoke"),
        OAuthService("calendar", "Google Calendar", OAuthFlowType.GOOGLE_AUTHORIZATION, HermesOAuthClients.GOOGLE_ANDROID_CLIENT_ID,
            scopes = listOf("https://www.googleapis.com/auth/calendar.readonly", "https://www.googleapis.com/auth/userinfo.email"),
            writeScopes = listOf("https://www.googleapis.com/auth/calendar.events"), envKeyAccess = "GOOGLE_CALENDAR_ACCESS_TOKEN",
            revocationUrl = "https://oauth2.googleapis.com/revoke"),
        OAuthService("drive", "Google Drive", OAuthFlowType.GOOGLE_AUTHORIZATION, HermesOAuthClients.GOOGLE_ANDROID_CLIENT_ID,
            scopes = listOf("https://www.googleapis.com/auth/drive.metadata.readonly", "https://www.googleapis.com/auth/userinfo.email"), writeScopes = listOf("https://www.googleapis.com/auth/drive.file"),
            envKeyAccess = "GOOGLE_DRIVE_ACCESS_TOKEN",
            revocationUrl = "https://oauth2.googleapis.com/revoke"),
        OAuthService("docs", "Google Docs", OAuthFlowType.GOOGLE_AUTHORIZATION, HermesOAuthClients.GOOGLE_ANDROID_CLIENT_ID,
            scopes = listOf("https://www.googleapis.com/auth/documents.readonly", "https://www.googleapis.com/auth/userinfo.email"),
            writeScopes = listOf("https://www.googleapis.com/auth/documents"), envKeyAccess = "GOOGLE_DOCS_ACCESS_TOKEN",
            revocationUrl = "https://oauth2.googleapis.com/revoke"),
        OAuthService("sheets", "Google Sheets", OAuthFlowType.GOOGLE_AUTHORIZATION, HermesOAuthClients.GOOGLE_ANDROID_CLIENT_ID,
            scopes = listOf("https://www.googleapis.com/auth/spreadsheets.readonly", "https://www.googleapis.com/auth/userinfo.email"),
            writeScopes = listOf("https://www.googleapis.com/auth/spreadsheets"), envKeyAccess = "GOOGLE_SHEETS_ACCESS_TOKEN",
            revocationUrl = "https://oauth2.googleapis.com/revoke"),
        OAuthService("contacts", "Google Contacts", OAuthFlowType.GOOGLE_AUTHORIZATION, HermesOAuthClients.GOOGLE_ANDROID_CLIENT_ID,
            scopes = listOf("https://www.googleapis.com/auth/contacts.readonly", "https://www.googleapis.com/auth/userinfo.email"),
            envKeyAccess = "GOOGLE_CONTACTS_ACCESS_TOKEN",
            revocationUrl = "https://oauth2.googleapis.com/revoke"),
        OAuthService("tasks", "Google Tasks", OAuthFlowType.GOOGLE_AUTHORIZATION, HermesOAuthClients.GOOGLE_ANDROID_CLIENT_ID,
            scopes = listOf("https://www.googleapis.com/auth/tasks.readonly", "https://www.googleapis.com/auth/userinfo.email"),
            writeScopes = listOf("https://www.googleapis.com/auth/tasks"), envKeyAccess = "GOOGLE_TASKS_ACCESS_TOKEN",
            revocationUrl = "https://oauth2.googleapis.com/revoke"),
        OAuthService("outlook", "Outlook", OAuthFlowType.PKCE_LOOPBACK, HermesOAuthClients.OUTLOOK_CLIENT_ID,
            authUrl = "https://login.microsoftonline.com/common/oauth2/v2.0/authorize",
            tokenUrl = "https://login.microsoftonline.com/common/oauth2/v2.0/token",
            redirectUri = "http://localhost:8765/oauth2redirect",
            scopes = listOf("Mail.Read", "Calendars.Read", "User.Read", "offline_access"), writeScopes = listOf("Mail.Send", "Calendars.ReadWrite"),
            envKeyAccess = "OUTLOOK_ACCESS_TOKEN", envKeyRefresh = "OUTLOOK_REFRESH_TOKEN")
    )
    fun byId(id: String) = all.firstOrNull { it.id == id }
}

sealed class OAuthUiState {
    data class DeviceCode(val userCode: String, val verificationUri: String, val expiresInSec: Int) : OAuthUiState()
    data class OpenBrowser(val url: String) : OAuthUiState()
    object Waiting : OAuthUiState()
    data class Success(val accessToken: String, val refreshToken: String = "", val expiresInSec: Int = 0, val writeGranted: Boolean = false, val scopes: List<String> = emptyList()) : OAuthUiState()
    data class Error(val message: String) : OAuthUiState()
}

/** Browser OAuth / device flow only — no personal token entry anywhere. Call from IO. */
object OAuthEngine {
    private data class PendingPkce(val state: String, val verifier: String, val write: Boolean = false, val createdAt: Long = System.currentTimeMillis())
    @Volatile var deviceWrite: Boolean = false
    private val pending = ConcurrentHashMap<String, PendingPkce>()
    private const val STATE_TTL_MS = 10 * 60 * 1000L

    fun grantedScopes(json: JSONObject, service: OAuthService, write: Boolean): List<String> {
        val raw = json.optString("scope").ifBlank { json.optString("granted_scopes") }
            .ifBlank { json.optString("grantedScopes") }
            .ifBlank { json.optJSONObject("authed_user")?.optString("scope").orEmpty() }
        val parsed = raw.split(Regex("[\\s,]+")).filter { it.isNotBlank() }
        return parsed.ifEmpty { service.scopes + if (write) service.writeScopes else emptyList() }
    }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun b64(b: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    private fun verifier(): String { val b = ByteArray(32); SecureRandom().nextBytes(b); return b64(b) }
    private fun challenge(v: String) = b64(MessageDigest.getInstance("SHA-256").digest(v.toByteArray(Charsets.US_ASCII)))

    private fun httpForm(url: String, body: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.connectTimeout = 15000; c.readTimeout = 30000
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.setRequestProperty("Accept", "application/json")
        c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val text = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)
            .bufferedReader().use(BufferedReader::readText)
        return JSONObject(text.ifBlank { "{}" })
    }

    fun startDeviceFlow(service: OAuthService, write: Boolean = false, emit: (OAuthUiState) -> Unit) {
        deviceWrite = write
        if (service.clientId.isBlank()) { emit(OAuthUiState.Error("الربط غير مهيأ بعد لهذه الخدمة.")); return }
        try {
            val json = httpForm(service.deviceCodeUrl,
                "client_id=${enc(service.clientId)}&scope=${enc((service.scopes + if (write) service.writeScopes else emptyList()).joinToString(" "))}")
            val deviceCode = json.optString("device_code"); val userCode = json.optString("user_code")
            if (deviceCode.isBlank() || userCode.isBlank()) { emit(OAuthUiState.Error("تعذّر بدء الربط عبر المتصفح.")); return }
            emit(OAuthUiState.DeviceCode(userCode, json.optString("verification_uri"), json.optInt("expires_in", 900)))
            pollDevice(service, deviceCode, json.optInt("interval", 5), json.optInt("expires_in", 900), emit)
        } catch (_: Exception) { emit(OAuthUiState.Error("تعذّر الاتصال بخدمة ${service.displayNameAr}.")) }
    }

    private fun pollDevice(service: OAuthService, deviceCode: String, intervalSec: Int, expiresSec: Int, emit: (OAuthUiState) -> Unit) {
        val deadline = System.currentTimeMillis() + expiresSec * 1000L
        var interval = intervalSec
        while (System.currentTimeMillis() < deadline) {
            Thread.sleep(interval * 1000L)
            try {
                val json = httpForm(service.tokenUrl,
                    "client_id=${enc(service.clientId)}&device_code=${enc(deviceCode)}" +
                        "&grant_type=${enc("urn:ietf:params:oauth:grant-type:device_code")}")
                val token = json.optString("access_token")
                if (token.isNotBlank()) { emit(OAuthUiState.Success(token, json.optString("refresh_token"), json.optInt("expires_in", 0), deviceWrite, grantedScopes(json, service, deviceWrite))); return }
                when (json.optString("error")) {
                    "authorization_pending" -> Unit
                    "slow_down" -> interval += 5
                    "expired_token" -> { emit(OAuthUiState.Error("انتهت صلاحية رمز الربط. أعد المحاولة.")); return }
                    "access_denied" -> { emit(OAuthUiState.Error("رُفض التفويض.")); return }
                    else -> { emit(OAuthUiState.Error("تعذّر إتمام الربط عبر المتصفح.")); return }
                }
            } catch (_: Exception) { emit(OAuthUiState.Error("تعذّر التحقق من التفويض.")); return }
        }
        emit(OAuthUiState.Error("انتهت مهلة التفويض."))
    }

    fun pkceAuthUrl(service: OAuthService, write: Boolean = false): String? {
        if (service.clientId.isBlank()) return null
        val state = UUID.randomUUID().toString().replace("-", "")
        val v = verifier()
        pending[service.id] = PendingPkce(state, v, write)
        return Uri.parse(service.authUrl).buildUpon()
            .appendQueryParameter("client_id", service.clientId)
            .appendQueryParameter("redirect_uri", service.redirectUri)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter(service.scopeParamName, (service.scopes + if (write) service.writeScopes else emptyList()).joinToString(service.scopeSeparator))
            .appendQueryParameter("state", state)
            .appendQueryParameter("code_challenge", challenge(v))
            .appendQueryParameter("code_challenge_method", "S256")
            .apply { service.extraAuthParams.forEach { (k, value) -> appendQueryParameter(k, value) } }
            .build().toString()
    }

    fun handleRedirect(service: OAuthService, uri: Uri, emit: (OAuthUiState) -> Unit) {
        val stored = pending.remove(service.id)
        if (stored == null || System.currentTimeMillis() - stored.createdAt > STATE_TTL_MS) {
            emit(OAuthUiState.Error("حالة الربط غير صالحة أو منتهية.")); return
        }
        if (uri.getQueryParameter("state") != stored.state) { emit(OAuthUiState.Error("تعذّر التحقق من حالة الربط.")); return }
        uri.getQueryParameter("error")?.let { emit(OAuthUiState.Error("رُفض التفويض.")); return }
        val code = uri.getQueryParameter("code") ?: run { emit(OAuthUiState.Error("لم يُعد رمز التفويض.")); return }
        try {
            val json = httpForm(service.tokenUrl,
                "client_id=${enc(service.clientId)}&code=${enc(code)}&code_verifier=${enc(stored.verifier)}" +
                    "&grant_type=authorization_code&redirect_uri=${enc(service.redirectUri)}")
            val authedUser = json.optJSONObject("authed_user")
            val token = json.optString("access_token")
                .ifBlank { authedUser?.optString("access_token").orEmpty() }
            val refresh = json.optString("refresh_token")
                .ifBlank { authedUser?.optString("refresh_token").orEmpty() }
            if (token.isBlank() || json.optBoolean("ok", true).not())
                emit(OAuthUiState.Error("تعذّر إتمام الربط عبر المتصفح."))
            else emit(OAuthUiState.Success(token, refresh, json.optInt("expires_in", 0), stored.write, grantedScopes(json, service, stored.write)))
        } catch (_: Exception) { emit(OAuthUiState.Error("تعذّر إتمام الربط عبر المتصفح.")) }
    }

    /** Google Drive loopback: one request on 127.0.0.1:8765, 3-minute timeout. Call from IO. */
    fun awaitLoopback(service: OAuthService, emit: (OAuthUiState) -> Unit) {
        try {
            ServerSocket(8765, 1, InetAddress.getByName("127.0.0.1")).use { server ->
                server.soTimeout = 180_000
                server.accept().use { socket ->
                    val line = socket.getInputStream().bufferedReader().readLine().orEmpty()
                    val path = line.split(" ").getOrNull(1).orEmpty()
                    val body = "<html><body dir=rtl><h3>تم الربط — ارجع إلى Hermes</h3></body></html>"
                    socket.getOutputStream().write(
                        ("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\n" +
                            "Content-Length: ${body.toByteArray().size}\r\nConnection: close\r\n\r\n" + body).toByteArray())
                    handleRedirect(service, Uri.parse("http://127.0.0.1:8765$path"), emit)
                }
            }
        } catch (_: Exception) { emit(OAuthUiState.Error("انتهت مهلة الربط عبر المتصفح.")) }
    }

    /** تجديد رمز الوصول بالrefresh token (بلا سر عميل للعملاء العامين). */
    fun refreshToken(service: OAuthService, refresh: String): Triple<String, String, Int>? {
        if (service.tokenUrl.isBlank() || refresh.isBlank()) return null
        return runCatching {
            val json = httpForm(service.tokenUrl,
                "client_id=" + enc(service.clientId) + "&grant_type=refresh_token" +
                    "&refresh_token=" + enc(refresh))
            val token = json.optString("access_token")
            if (token.isBlank()) null
            else Triple(token, json.optString("refresh_token"), json.optInt("expires_in", 0))
        }.getOrNull()
    }

    /**
     * إلغاء لدى المزوّد نفسه عند الفصل. يرجع true عند قبول المزوّد.
     * GitHub بلا نقطة إلغاء بلا سر عميل: يرجع false بصراحة ويُحذف محلياً فقط.
     */
    fun revoke(service: OAuthService, token: String): Boolean {
        if (service.revocationUrl.isBlank() || token.isBlank()) return false
        return runCatching {
            val body = when (service.id) {
                "gitlab", "linear" ->
                    "client_id=" + enc(service.clientId) + "&token=" + enc(token)
                else -> "token=" + enc(token)
            }
            val json = httpForm(service.revocationUrl, body)
            json.optBoolean("ok", true) && json.optString("error").isBlank()
        }.getOrDefault(false)
    }
}

/**
 * ربط Google الحقيقي عبر Play services AuthorizationClient بالعميل الأندرويدي
 * المسجل (حزمة + SHA-1): بلا متصفح، بلا سر عميل، بلا رمز شخصي. يُرجع رمز
 * وصول قصير العمر فقط (لا refresh token)؛ عند انتهائه يُجدَّد صامتاً ما دامت
 * الموافقة قائمة، وإلا يضغط المستخدم «ربط» من جديد.
 */
object GoogleAuthorization {

    fun authorize(
        context: Context,
        service: OAuthService,
        write: Boolean = false,
        onResolution: (PendingIntent) -> Unit,
        emit: (OAuthUiState) -> Unit
    ) {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes((service.scopes + if (write) service.writeScopes else emptyList()).map { Scope(it) })
            .build()
        Identity.getAuthorizationClient(context).authorize(request)
            .addOnSuccessListener { result -> emitResult(result, onResolution, emit, write) }
            .addOnFailureListener { e -> emit(OAuthUiState.Error(errorMessage(e))) }
    }

    /** نتيجة واجهة موافقة Google بعد إغلاقها (موافقة/رفض/إلغاء). */
    @Volatile var pendingWrite: Boolean = false
    fun handleIntent(context: Context, data: Intent?, emit: (OAuthUiState) -> Unit) {
        if (data == null) {
            emit(OAuthUiState.Error("أُلغي ربط Google قبل إتمام الموافقة."))
            return
        }
        try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            emitResult(result, onResolution = {
                emit(OAuthUiState.Error("تعذّر إتمام موافقة Google. أعد المحاولة."))
            }, emit, pendingWrite)
        } catch (e: Exception) {
            emit(OAuthUiState.Error(errorMessage(e)))
        }
    }

    /** إبطال الرمز المخزن محلياً عند فصل الخدمة (المنحة نفسها تبقى عند Google). */
    fun clearToken(context: Context, token: String) {
        if (token.isBlank()) return
        runCatching {
            Identity.getAuthorizationClient(context)
                .clearToken(ClearTokenRequest.builder().setToken(token).build())
        }
    }

    private fun emitResult(
        result: AuthorizationResult,
        onResolution: (PendingIntent) -> Unit,
        emit: (OAuthUiState) -> Unit,
        write: Boolean = false
    ) {
        if (result.hasResolution()) {
            val pending = result.pendingIntent
            if (pending != null) onResolution(pending)
            else emit(OAuthUiState.Error("تعذّر فتح واجهة موافقة Google."))
            return
        }
        val token = result.accessToken.orEmpty()
        if (token.isBlank()) {
            emit(OAuthUiState.Error("لم تُعد Google رمز وصول. أعد المحاولة."))
        } else {
            emit(OAuthUiState.Success(token, "", 3600, write, result.grantedScopes.map { it.getScopeUri() }))
        }
    }

    private fun errorMessage(e: Exception): String {
        val code = (e as? ApiException)?.statusCode
        return when (code) {
            CommonStatusCodes.CANCELED -> "أُلغي ربط Google قبل إتمام الموافقة."
            CommonStatusCodes.NETWORK_ERROR ->
                "تعذّر الاتصال بـGoogle. تحقق من الإنترنت ثم أعد المحاولة."
            CommonStatusCodes.DEVELOPER_ERROR ->
                "رفضت Google الربط (${code}). إعداد التطبيق لا يطابق التسجيل."
            CommonStatusCodes.API_NOT_CONNECTED, CommonStatusCodes.SERVICE_DISABLED,
            CommonStatusCodes.SERVICE_VERSION_UPDATE_REQUIRED ->
                "خدمات Google Play غير متاحة أو تحتاج تحديثاً على هذا الجهاز (رمز ${code})."
            null -> "تعذّر ربط Google على هذا الجهاز."
            else -> "تعذّر ربط Google (رمز خطأ Google: ${code})."
        }
    }
}
