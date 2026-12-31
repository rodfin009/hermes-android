package com.hermes.android.ui

import android.app.DownloadManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.util.Base64
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.core.content.FileProvider
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.json.JSONArray
import org.json.JSONObject

data class BrowserTab(
    val id: String,
    val profile: String,
    var url: String,
    var title: String = "",
    var progress: Int = 0
)

/**
 * متصفح Hermes الوحيد: WebView أصلي خفيف، تبويبات بملفات حسابات منفصلة
 * (كوكيز/تخزين دائم في بيانات التطبيق)، تحكم مرئي للمستخدم، وجسر أداة
 * واحد للنموذج عبر خادم محلي على 127.0.0.1:8766 بمفتاح ملف داخل Ubuntu.
 * لا Chromium داخل Ubuntu ولا متصفح ثانٍ: المعاينة المحلية تبويب هنا.
 */
object HermesBrowser {
    val tabs = mutableStateListOf<BrowserTab>()
    var activeId by mutableStateOf<String?>(null)
        private set
    var userControl by mutableStateOf(false)
        private set
    var pendingPermissionHost by mutableStateOf<String?>(null)
        private set
    var lastActionAr by mutableStateOf("")
        private set
    var visibleRequest by mutableStateOf(0)
        private set
    var multiProfileSupported by mutableStateOf(false)
        private set

    private val webViews = mutableMapOf<String, WebView>()
    private var appContext: Context? = null
    private var serverStarted = false
    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private var pendingUploadUri: Uri? = null
    var fileChooserLauncher: ((Array<String>) -> Unit)? = null

    fun activeTab(): BrowserTab? = tabs.firstOrNull { it.id == activeId }
    fun goBackActive(): Boolean {
        val wv = activeId?.let { webViews[it] } ?: return false
        return if (wv.canGoBack()) { wv.goBack(); true } else false
    }

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
        multiProfileSupported =
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        CookieManager.getInstance().setAcceptCookie(true)
        loadTabs()
        if (tabs.isEmpty()) openTab("about:blank", "default", activate = true)
        cleanupCacheIfNeeded()
        startServer()
    }

    private fun prefs() = appContext!!.getSharedPreferences("hermes_browser", Context.MODE_PRIVATE)

    private fun loadTabs() {
        runCatching {
            val arr = JSONArray(prefs().getString("tabs", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                tabs.add(
                    BrowserTab(
                        o.getString("id"), o.optString("profile", "default"),
                        o.optString("url", "about:blank"), o.optString("title", "")
                    )
                )
            }
            activeId = prefs().getString("active", tabs.firstOrNull()?.id)
        }
    }

    private fun saveTabs() {
        val arr = JSONArray()
        tabs.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("profile", it.profile)
                    .put("url", it.url).put("title", it.title)
            )
        }
        prefs().edit().putString("tabs", arr.toString())
            .putString("active", activeId).apply()
    }

    /** تنظيف الكاش فقط فوق 100MB؛ الكوكيز والتخزين لا يُمسّان أبداً هنا. */
    private fun cleanupCacheIfNeeded() {
        Thread {
            runCatching {
                val cache = appContext!!.cacheDir
                fun size(f: File): Long =
                    if (f.isDirectory) f.listFiles()?.sumOf { size(it) } ?: 0 else f.length()
                if (size(cache) > 100L * 1024 * 1024) {
                    cache.listFiles()?.forEach { it.deleteRecursively() }
                }
            }
        }.start()
    }

    fun openTab(url: String, profile: String = "default", activate: Boolean = true): BrowserTab {
        val tab = BrowserTab(UUID.randomUUID().toString().take(8), profile, url)
        tabs.add(tab)
        if (activate) activate(tab.id)
        saveTabs()
        return tab
    }

    fun activate(id: String) {
        activeId = id
        webViews.forEach { (tabId, wv) ->
            if (tabId == id) {
                wv.onResume(); wv.resumeTimers()
            } else {
                // تبويب واحد نشط فعلاً؛ الباقي مجمّد.
                wv.onPause()
            }
        }
        saveTabs()
    }

    fun closeTab(id: String) {
        webViews.remove(id)?.destroy()
        tabs.removeAll { it.id == id }
        if (activeId == id) activeId = tabs.lastOrNull()?.id
        if (tabs.isEmpty()) openTab("about:blank")
        saveTabs()
    }

    fun updateUserControl(v: Boolean) {
        userControl = v
        lastActionAr = if (v) "أنت تتحكم بالمتصفح الآن" else "النموذج يتحكم بالمتصفح"
    }

    /** إذن مثبّت على الأصل الكامل (scheme://host:port) لا المضيف وحده. */
    fun originOf(url: String): String = runCatching {
        val u = URI(url)
        val scheme = (u.scheme ?: "").lowercase()
        val host = (u.host ?: "").lowercase().trimEnd('.')
        val port = if (u.port > 0) u.port else if (scheme == "https") 443 else 80
        "$scheme://$host:$port"
    }.getOrDefault(url)

    fun permissionForUrl(url: String): String =
        prefs().getString("perm_${originOf(url)}", "ask") ?: "ask"

    fun setPermission(origin: String, value: String) {
        prefs().edit().putString("perm_$origin", value).apply()
        if (pendingPermissionHost == origin) pendingPermissionHost = null
    }
    fun isLoopbackHost(host: String): Boolean =
        host.equals("localhost", true) || host == "::1" || host.matches(Regex("""127\.\d{1,3}\.\d{1,3}\.\d{1,3}"""))
    /** قدرة معاينة يمنحها التطبيق/المستخدم لأصل محدد فقط؛ اسم profile
     *  الذي يرسله النموذج لا يمنح أي إذن بذاته. */
    fun grantPreviewOrigin(url: String) {
        val u = runCatching { URI(url) }.getOrNull() ?: return
        val port = if (u.port > 0) u.port else if (u.scheme == "https") 443 else 80
        if (!isLoopbackHost(u.host ?: "") || port == 8642) return
        val origins = prefs().getStringSet("preview_origins", emptySet())?.toMutableSet() ?: mutableSetOf()
        origins.add(originOf(url))
        prefs().edit().putStringSet("preview_origins", origins).apply()
    }
    fun isPreviewLoopback(tab: BrowserTab): Boolean {
        val u = runCatching { URI(tab.url) }.getOrNull() ?: return false
        val port = if (u.port > 0) u.port else if (u.scheme == "https") 443 else 80
        return tab.profile == "preview" && isLoopbackHost(u.host ?: "") && port != 8642 &&
            originOf(tab.url) in (prefs().getStringSet("preview_origins", emptySet()) ?: emptySet())
    }
    private fun isApprovedPreviewUrl(url: String): Boolean {
        val u = runCatching { URI(url) }.getOrNull() ?: return false
        val port = if (u.port > 0) u.port else if (u.scheme == "https") 443 else 80
        return isLoopbackHost(u.host ?: "") && port != 8642 &&
            originOf(url) in (prefs().getStringSet("preview_origins", emptySet()) ?: emptySet())
    }

    fun webViewFor(context: Context, tab: BrowserTab): WebView {
        webViews[tab.id]?.let { return it }
        val wv = WebView(context)
        if (multiProfileSupported && tab.profile != "default") {
            runCatching {
                ProfileStore.getInstance().getOrCreateProfile(tab.profile)
                WebViewCompat.setProfile(wv, tab.profile)
            }
        }
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            mediaPlaybackRequiresUserGesture = true
            @Suppress("DEPRECATION") allowFileAccess = false
            @Suppress("DEPRECATION") allowContentAccess = false
            @Suppress("DEPRECATION") allowFileAccessFromFileURLs = false
            @Suppress("DEPRECATION") allowUniversalAccessFromFileURLs = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            saveFormData = false
            userAgentString = userAgentString.replace("; wv", "")
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?, request: WebResourceRequest?
            ): Boolean {
                val u = request?.url?.toString() ?: return false
                if (u.startsWith("http://") || u.startsWith("https://") ||
                    u.startsWith("about:")
                ) return false
                // روابط OAuth/تطبيقات خارجية لا تُفتح من أداة النموذج.
                lastActionAr = "حُظر رابط غير ويب: ${u.take(60)}"
                return true
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                tab.url = url ?: tab.url; tab.progress = 5; saveTabs()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                tab.url = url ?: tab.url
                tab.title = view?.title ?: tab.title
                tab.progress = 100
                CookieManager.getInstance().flush()
                saveTabs()
            }
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                tab.progress = newProgress
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                tab.title = title ?: tab.title; saveTabs()
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                val pending = pendingUploadUri
                if (pending != null) {
                    pendingUploadUri = null
                    filePathCallback?.onReceiveValue(arrayOf(pending))
                    lastActionAr = "رفع ملفاً من مساحة العمل"
                    return true
                }
                fileChooserCallback?.onReceiveValue(null)
                fileChooserCallback = filePathCallback
                val launcher = fileChooserLauncher ?: return false
                // acceptTypes قد يحمل سلسلة فارغة فيعطّل المنتقي كل الملفات.
                val types = fileChooserParams?.acceptTypes
                    ?.filter { it.isNotBlank() }?.toTypedArray()
                launcher(if (types.isNullOrEmpty()) arrayOf("*/*") else types)
                return true
            }
        }
        wv.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            val dlHost = hostOf(url)
            if (!url.startsWith("https://") && !(url.startsWith("http://") && isLoopbackHost(dlHost))) return@setDownloadListener
            runCatching {
                val rawName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                val name = rawName.replace(Regex("[\\/:*?\"<>|]"), "_").trimStart('.').ifBlank { "download" }
                val req = DownloadManager.Request(Uri.parse(url))
                    .setTitle(name)
                    .apply {
                        CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                        if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
                    }
                    .setDestinationInExternalPublicDir(
                        Environment.DIRECTORY_DOWNLOADS, "Hermes/$name"
                    )
                    .setNotificationVisibility(
                        DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    )
                (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager)
                    .enqueue(req)
                lastActionAr = "بدأ تنزيل $name"
            }.onFailure { lastActionAr = "تعذّر بدء التنزيل. أعد المحاولة." }
        }
        webViews[tab.id] = wv
        if (tab.url.startsWith("http://") || tab.url.startsWith("https://") || tab.url == "about:blank") wv.loadUrl(tab.url)
        return wv
    }

    fun deliverFileChooser(uris: List<Uri>) {
        fileChooserCallback?.onReceiveValue(
            if (uris.isEmpty()) null else uris.toTypedArray()
        )
        fileChooserCallback = null
    }

    private fun hostOf(url: String): String =
        runCatching { URI(url).host ?: "" }.getOrDefault("")

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else Handler(Looper.getMainLooper()).post(block)
    }

    private fun evalJs(tab: BrowserTab, js: String): String {
        val latch = CountDownLatch(1)
        var result = ""
        onMain {
            val wv = webViews[tab.id]
            if (wv == null) {
                result = """{"error":"tab_not_open_in_ui","hint":"open browser screen"}"""
                latch.countDown()
            } else {
                wv.evaluateJavascript(js) { value ->
                    result = value ?: ""
                    latch.countDown()
                }
            }
        }
        latch.await(15, TimeUnit.SECONDS)
        // evaluateJavascript يعيد JSON string مقتبساً؛ فكّه إن أمكن.
        return runCatching {
            val v = org.json.JSONTokener(result).nextValue()
            if (v is String) v else result
        }.getOrDefault(result)
    }

    /** تنفيذ أمر النموذج الوحيد؛ يعيد JSON دائماً مع التبويب النشط صراحة. */
    fun execute(cmd: JSONObject): JSONObject {
        val action = cmd.optString("action", "state")
        val out = JSONObject()
        try {
            if (userControl && action != "state") {
                return out.put("error", "user_has_control")
                    .put("hint", "Riyad is controlling the browser; wait for return control")
            }
            when (action) {
                "state", "tabs" -> Unit
                "open" -> {
                    val url = cmd.optString("url")
                    if (!url.startsWith("https://") && !url.startsWith("http://")) {
                        return out.put("error", "scheme_forbidden")
                            .put("hint", "only http/https URLs may be opened by the model")
                    }
                    val rawProfile = cmd.optString("profile", "default")
                    if (rawProfile.isBlank() || rawProfile.contains("..")) {
                        return out.put("error", "profile_required")
                            .put("hint", "pass profile explicitly (default or account label)")
                    }
                    val profile = rawProfile.replace(Regex("[^A-Za-z0-9_-]"), "-")
                    val host = hostOf(url)
                    val previewLoopback = profile == "preview" && isApprovedPreviewUrl(url)
                    val perm = if (previewLoopback) "allow" else permissionForUrl(url)
                    if (isPrivateHost(host) && perm != "allow") {
                        pendingPermissionHost = originOf(url)
                        return out.put("error", "needs_user_approval").put("host", host)
                            .put("hint", "private/LAN/localhost need explicit user approval")
                    }
                    if (perm == "deny") return out.put("error", "site_denied").put("host", host)
                    if (perm == "ask") {
                        pendingPermissionHost = originOf(url)
                        onMain { visibleRequest++ }
                        return out.put("error", "needs_user_approval").put("host", host)
                            .put("hint", "ask Riyad to allow this site in the browser screen")
                    }
                    val latch = CountDownLatch(1)
                    onMain {
                        val existing = tabs.firstOrNull {
                            it.profile == profile && hostOf(it.url) == host && host.isNotBlank()
                        }
                        if (existing != null && !cmd.optBoolean("new_tab", false)) {
                            activate(existing.id)
                            webViews[existing.id]?.loadUrl(url)
                            existing.url = url
                        } else {
                            val tab = openTab(url, profile)
                            appContext?.let { webViewFor(it, tab) }
                        }
                        lastActionAr = "فتح $host"
                        visibleRequest++
                        latch.countDown()
                    }
                    latch.await(10, TimeUnit.SECONDS)
                }
                "switch" -> {
                    val id = cmd.optString("tab_id")
                    val target = tabs.firstOrNull { it.id == id }
                        ?: return out.put("error", "unknown_tab")
                    checkHostPermission(target)?.let { return it }
                    onMain { activate(id) }
                }
                "close" -> {
                    val target = tabs.firstOrNull { it.id == cmd.optString("tab_id", activeId ?: "") }
                    if (target != null) checkHostPermission(target)?.let { return it }
                    onMain { closeTab(cmd.optString("tab_id", activeId ?: "")) }
                }
                "back" -> {
                    activeTab()?.let { checkHostPermission(it)?.let { e -> return e } }
                    onMain { webViews[activeId]?.let { if (it.canGoBack()) it.goBack() } }
                }
                "reload" -> {
                    activeTab()?.let { checkHostPermission(it)?.let { e -> return e } }
                    onMain { webViews[activeId]?.reload() }
                }
                "read", "click", "type", "scroll", "screenshot", "tap", "press", "wait", "upload", "download" -> {
                    val tab = activeTab() ?: return out.put("error", "no_active_tab")
                    val host = hostOf(tab.url)
                    if (host.isNotBlank() && !isPreviewLoopback(tab)) {
                        when (permissionForUrl(tab.url)) {
                            "deny" -> return out.put("error", "site_denied").put("host", host)
                            "ask" -> {
                                pendingPermissionHost = originOf(tab.url)
                                return out.put("error", "needs_user_approval").put("host", host)
                            }
                        }
                    }
                    when (action) {
                        "read" -> {
                            val js = """(function(){var q='a,button,input,textarea,select,label,iframe,[role=button],[role=checkbox],[contenteditable=true]';var els=[].slice.call(document.querySelectorAll(q)).slice(0,120).map(function(e,i){e.setAttribute('data-hermes-ref',String(i));var r=e.getBoundingClientRect();var ac=(e.getAttribute('autocomplete')||'').toLowerCase();var nm=((e.name||'')+' '+(e.id||'')+' '+(e.placeholder||'')).toLowerCase();return {ref:i,tag:e.tagName.toLowerCase(),type:e.type||'',id:e.id||'',name:e.name||'',text:(e.innerText||e.placeholder||e.getAttribute('aria-label')||e.value&&e.type!=='password'&&e.type!=='file'?e.innerText||e.placeholder||e.getAttribute('aria-label')||'':'').trim().slice(0,120),href:e.href||e.src||'',checked:!!e.checked,disabled:!!e.disabled,sensitive:e.type==='password'||/cc-|one-time-code|otp|card|cvv|cvc/.test(ac+' '+nm),bbox:{x:r.x,y:r.y,w:r.width,h:r.height}}});var t=(document.body?document.body.innerText:'').slice(0,8000);return JSON.stringify({title:document.title,url:location.href,text:t,elements:els,viewport:{w:innerWidth,h:innerHeight,scrollY:scrollY},captcha:/captcha|are you human|verify you are human/i.test(t)||!!document.querySelector('iframe[src*=captcha],iframe[src*=recaptcha],iframe[src*=hcaptcha]')});})()"""
                            out.put("page", JSONObject(evalJs(tab, js)))
                            lastActionAr = "قرأ الصفحة"
                        }
                        "click" -> {
                            val text = JSONObject.quote(cmd.optString("text"))
                            val selector = JSONObject.quote(cmd.optString("selector"))
                            val ref = cmd.optInt("ref", -1)
                            val js = """(function(){var sel=$selector,txt=$text.toLowerCase();var e=sel?document.querySelector(sel):(txt===''?document.querySelector('[data-hermes-ref=\"'+$ref+'\"]'):[].slice.call(document.querySelectorAll('a,button,[role=button],input[type=submit],input[type=checkbox],input[type=radio],label,[role=checkbox]')).find(function(x){return ((x.innerText||x.value||x.getAttribute('aria-label')||'').trim().toLowerCase()).indexOf(txt)>=0}));if(!e)return JSON.stringify({error:'element_not_found'});var lbl=((e.innerText||e.value||e.getAttribute('aria-label')||'')+'').toLowerCase();if(e.type==='submit'||/pay|checkout|purchase|buy now|place order|شراء|دفع|ادفع|إتمام الشراء|تأكيد الدفع|إتمام الطلب|تأكيد الطلب/.test(lbl))return JSON.stringify({error:'sensitive_click_forbidden',hint:'Riyad confirms payment/submit himself'});e.scrollIntoView({block:'center'});e.click();return JSON.stringify({clicked:(e.innerText||e.value||e.tagName).trim().slice(0,120)});})()"""
                            out.put("result", JSONObject(evalJs(tab, js)))
                            lastActionAr = "نقر عنصراً"
                        }
                        "type" -> {
                            val selector = JSONObject.quote(cmd.optString("selector"))
                            val text = JSONObject.quote(cmd.optString("text"))
                            val ref = cmd.optInt("ref", -1)
                            val js = """(function(){var e=$selector?document.querySelector($selector):document.querySelector('[data-hermes-ref=\"'+$ref+'\"]');if(!e)return JSON.stringify({error:'element_not_found'});var ac=(e.getAttribute('autocomplete')||'').toLowerCase();var nm=((e.name||'')+' '+(e.id||'')+' '+(e.placeholder||'')).toLowerCase();if(e.type==='password'||e.type==='file'||/cc-|one-time-code|otp|card|cvv|cvc/.test(ac+' '+nm))return JSON.stringify({error:'sensitive_field_forbidden',hint:'Riyad types secrets himself; use upload for files'});e.focus();if(e.isContentEditable){document.execCommand('selectAll',false,null);document.execCommand('insertText',false,$text)}else{var proto=e.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:e.tagName==='SELECT'?HTMLSelectElement.prototype:HTMLInputElement.prototype;var d=Object.getOwnPropertyDescriptor(proto,'value');if(d&&d.set)d.set.call(e,$text);else e.value=$text}['input','change'].forEach(function(n){e.dispatchEvent(new Event(n,{bubbles:true}))});return JSON.stringify({typed:true});})()"""
                            out.put("result", JSONObject(evalJs(tab, js)))
                            lastActionAr = "كتب في حقل"
                        }
                        "scroll" -> {
                            val dy = cmd.optInt("dy", 700)
                            evalJs(tab, "window.scrollBy(0,$dy);'ok'")
                            lastActionAr = "مرّر الصفحة"
                        }
                        "tap" -> {
                            val latch = CountDownLatch(1); var err = ""
                            onMain {
                                val wv = webViews[tab.id]
                                if (wv == null || wv.width == 0) err = "tab_not_open_in_ui" else {
                                    val x = (cmd.optDouble("x", 500.0).coerceIn(0.0, 1000.0) / 1000.0 * wv.width).toFloat()
                                    val y = (cmd.optDouble("y", 500.0).coerceIn(0.0, 1000.0) / 1000.0 * wv.height).toFloat()
                                    val x2 = (cmd.optDouble("x2", cmd.optDouble("x", 500.0)).coerceIn(0.0, 1000.0) / 1000.0 * wv.width).toFloat()
                                    val y2 = (cmd.optDouble("y2", cmd.optDouble("y", 500.0)).coerceIn(0.0, 1000.0) / 1000.0 * wv.height).toFloat()
                                    val t = SystemClock.uptimeMillis()
                                    wv.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
                                    if (x2 != x || y2 != y) wv.dispatchTouchEvent(MotionEvent.obtain(t, t + 120, MotionEvent.ACTION_MOVE, x2, y2, 0))
                                    wv.dispatchTouchEvent(MotionEvent.obtain(t, t + 180, MotionEvent.ACTION_UP, x2, y2, 0))
                                }
                                latch.countDown()
                            }
                            latch.await(10, TimeUnit.SECONDS)
                            if (err.isNotEmpty()) out.put("error", err) else out.put("result", JSONObject().put("tapped", true))
                            lastActionAr = "نقر موضعاً في الصفحة"
                        }
                        "press" -> {
                            val code = when (cmd.optString("key").lowercase()) {
                                "enter" -> KeyEvent.KEYCODE_ENTER; "tab" -> KeyEvent.KEYCODE_TAB
                                "escape", "esc" -> KeyEvent.KEYCODE_ESCAPE; "back" -> KeyEvent.KEYCODE_BACK
                                "backspace", "delete" -> KeyEvent.KEYCODE_DEL; "space" -> KeyEvent.KEYCODE_SPACE
                                "up" -> KeyEvent.KEYCODE_DPAD_UP; "down" -> KeyEvent.KEYCODE_DPAD_DOWN
                                "left" -> KeyEvent.KEYCODE_DPAD_LEFT; "right" -> KeyEvent.KEYCODE_DPAD_RIGHT
                                else -> -1
                            }
                            if (code < 0) out.put("error", "unknown_key") else {
                                onMain { webViews[tab.id]?.let { it.requestFocus(); it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code)); it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code)) } }
                                out.put("result", JSONObject().put("pressed", cmd.optString("key")))
                            }
                            lastActionAr = "ضغط مفتاحاً"
                        }
                        "wait" -> {
                            Thread.sleep(cmd.optLong("ms", 1000).coerceIn(0, 10000))
                            out.put("result", JSONObject().put("url", tab.url).put("title", tab.title).put("progress", tab.progress))
                            lastActionAr = "انتظر تحميل الصفحة"
                        }
                        "upload" -> {
                            val raw = cmd.optString("path")
                            val rel = raw.removePrefix("~/workspace/").removePrefix("/root/workspace/").removePrefix("workspace/")
                            val ctx = appContext
                            val root = ctx?.let { File(it.filesDir, "projects").canonicalFile }
                            val file = root?.let { File(it, rel).canonicalFile }
                            if (ctx == null || root == null || file == null || !file.path.startsWith(root.path + File.separator) || !file.isFile) {
                                out.put("error", "upload_path_forbidden").put("hint", "path must be an existing file under ~/workspace")
                            } else {
                                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                                val cb = fileChooserCallback
                                if (cb != null) { fileChooserCallback = null; onMain { cb.onReceiveValue(arrayOf(uri)) } }
                                else {
                                    pendingUploadUri = uri
                                    val selector = JSONObject.quote(cmd.optString("selector", "input[type=file]"))
                                    val ref = cmd.optInt("ref", -1)
                                    val js = """(function(){var e=$selector?document.querySelector($selector):document.querySelector('[data-hermes-ref=\"'+$ref+'\"]');if(!e)return JSON.stringify({error:'element_not_found'});e.click();return JSON.stringify({clicked:true})})()"""
                                    val r = JSONObject(evalJs(tab, js))
                                    Thread.sleep(500)
                                    if (r.has("error")) { pendingUploadUri = null; out.put("result", r) }
                                }
                                if (!out.has("result")) out.put("result", JSONObject().put("uploaded", file.name))
                            }
                            lastActionAr = "رفع ملفاً من مساحة العمل"
                        }
                        "download" -> {
                            var url = cmd.optString("url")
                            if (url.isBlank()) {
                                val selector = JSONObject.quote(cmd.optString("selector"))
                                val ref = cmd.optInt("ref", -1)
                                val js = """(function(){var e=$selector?document.querySelector($selector):document.querySelector('[data-hermes-ref=\"'+$ref+'\"]');return JSON.stringify({href:e?(e.href||e.src||''):''})})()"""
                                url = JSONObject(evalJs(tab, js)).optString("href")
                            }
                            val dlHost = hostOf(url)
                            val ctx = appContext
                            if (ctx == null || (!url.startsWith("https://") && !(url.startsWith("http://") && isLoopbackHost(dlHost)))) {
                                out.put("error", "download_forbidden")
                            } else if (!isPreviewLoopback(tab) && permissionForUrl(url) != "allow") {
                                pendingPermissionHost = originOf(url)
                                out.put("error", "needs_user_approval").put("host", dlHost)
                            } else {
                                val name = URLUtil.guessFileName(url, null, null)
                                    .replace(Regex("[\\/:*?\"<>|]"), "_").trimStart('.').ifBlank { "download" }
                                val req = DownloadManager.Request(Uri.parse(url)).setTitle(name).apply {
                                    CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                                }.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "Hermes/$name")
                                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                val id = (ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                                out.put("result", JSONObject().put("download_id", id).put("file", name))
                            }
                            lastActionAr = "بدأ تنزيلاً"
                        }
                        "screenshot" -> {
                            val latch = CountDownLatch(1)
                            var b64 = ""
                            onMain {
                                val wv = webViews[tab.id]
                                if (wv != null && wv.width > 0 && wv.height > 0) {
                                    val bmp = Bitmap.createBitmap(
                                        wv.width, wv.height, Bitmap.Config.ARGB_8888
                                    )
                                    wv.draw(Canvas(bmp))
                                    val scaled = Bitmap.createScaledBitmap(
                                        bmp, 720,
                                        (720f * bmp.height / bmp.width).toInt().coerceAtLeast(1),
                                        true
                                    )
                                    val bos = ByteArrayOutputStream()
                                    scaled.compress(Bitmap.CompressFormat.JPEG, 55, bos)
                                    b64 = Base64.encodeToString(
                                        bos.toByteArray(), Base64.NO_WRAP
                                    )
                                }
                                latch.countDown()
                            }
                            latch.await(10, TimeUnit.SECONDS)
                            out.put("screenshot_jpeg_base64", b64).put("screenshot_width", 720)
                            lastActionAr = "التقط صورة للصفحة"
                        }
                    }
                }
                else -> return out.put("error", "unknown_action").put("action", action)
            }
        } catch (e: Exception) {
            out.put("error", "browser_error")
        }
        out.put("active_tab_id", activeId)
        out.put("user_control", userControl)
        out.put("multi_profile", multiProfileSupported)
        val arr = JSONArray()
        if (userControl) {
            out.put("tabs", arr)
            return out
        }
        tabs.forEach {
            arr.put(
                JSONObject().put("id", it.id).put("profile", it.profile)
                    .put("url", it.url).put("title", it.title)
                    .put("active", it.id == activeId)
            )
        }
        out.put("tabs", arr)
        return out
    }

    private fun isPrivateHost(host: String): Boolean {
        if (host == "localhost" || host == "127.0.0.1" || host == "::1") return true
        val parts = host.split(".").mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return false
        return parts[0] == 10 || parts[0] == 127 ||
            (parts[0] == 172 && parts[1] in 16..31) ||
            (parts[0] == 192 && parts[1] == 168) ||
            (parts[0] == 169 && parts[1] == 254)
    }

    private fun checkHostPermission(tab: BrowserTab): JSONObject? {
        val host = hostOf(tab.url)
        if (host.isBlank() || tab.url == "about:blank") return null
        if (isPreviewLoopback(tab)) return null
        return when (permissionForUrl(tab.url)) {
            "allow" -> null
            "deny" -> JSONObject().put("error", "site_denied").put("host", host)
            else -> {
                pendingPermissionHost = originOf(tab.url)
                JSONObject().put("error", "needs_user_approval").put("host", host)
            }
        }
    }

    private fun writeSecret0600(target: File, value: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(value)
        runCatching { android.system.Os.chmod(tmp.absolutePath, 0x180) }
        if (!tmp.renameTo(target)) { tmp.delete(); error("تعذّر حفظ الرمز") }
    }
    private fun token(): String {
        val f = File(appContext!!.filesDir, "browser-token")
        if (!f.exists()) writeSecret0600(f, UUID.randomUUID().toString())
        val token = f.readText().trim()
        runCatching {
            val dir = File(appContext!!.filesDir, "ubuntu-rootfs/root/.hermes")
            if (dir.exists()) writeSecret0600(File(dir, "browser-token"), token)
        }
        return token
    }

    private fun startServer() {
        if (serverStarted) return
        serverStarted = true
        runCatching { token() }
        Thread {
            runCatching {
                val server = ServerSocket(8766, 8, InetAddress.getByName("127.0.0.1"))
                while (true) {
                    val socket = server.accept()
                    Thread {
                        runCatching {
                            val reader = socket.getInputStream().bufferedReader()
                            val requestLine = reader.readLine() ?: ""
                            var length = 0
                            var auth = ""
                            while (true) {
                                val line = reader.readLine() ?: break
                                if (line.isEmpty()) break
                                if (line.startsWith("Content-Length:", true)) {
                                    length = line.substringAfter(':').trim().toIntOrNull() ?: 0
                                }
                                if (line.startsWith("X-Hermes-Browser-Token:", true)) {
                                    auth = line.substringAfter(':').trim()
                                }
                            }
                            val body = CharArray(length)
                            var read = 0
                            while (read < length) {
                                val n = reader.read(body, read, length - read)
                                if (n < 0) break
                                read += n
                            }
                            val response = when {
                                auth != token() -> JSONObject().put("error", "unauthorized")
                                requestLine.startsWith("POST /command") ->
                                    execute(JSONObject(String(body, 0, read)))
                                requestLine.startsWith("GET /state") ->
                                    execute(JSONObject().put("action", "state"))
                                else -> JSONObject().put("error", "not_found")
                            }
                            val bytes = response.toString().toByteArray(Charsets.UTF_8)
                            socket.getOutputStream().apply {
                                write(
                                    ("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                                        "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n")
                                        .toByteArray()
                                )
                                write(bytes); flush()
                            }
                        }
                        runCatching { socket.close() }
                    }.start()
                }
            }
        }.start()
    }
}

private fun profileLabelAr(profile: String): String = when (profile) {
    "default" -> "الأساسي"
    "preview" -> "معاينة"
    else -> profile.replace("account-", "حساب ")
}

@Composable
fun BrowserScreen(state: HermesUiState, onBack: () -> Unit, preview: Boolean = false) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        HermesBrowser.init(context)
        val card = state.previewCard
        if (preview) {
            // المعاينة تبويب localhost في نفس المتصفح، لا صفحة فارغة.
            val url = card?.url ?: "http://localhost:3000"
            HermesBrowser.grantPreviewOrigin(url)
            val existing = HermesBrowser.tabs.firstOrNull { it.url == url }
            if (existing != null) HermesBrowser.activate(existing.id)
            else HermesBrowser.openTab(url, "preview")
        } else if (card != null && HermesBrowser.tabs.none { it.url == card.url }) {
            HermesBrowser.grantPreviewOrigin(card.url)
            HermesBrowser.openTab(card.url, "preview", activate = false)
        }
    }
    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> HermesBrowser.deliverFileChooser(uris) }
    LaunchedEffect(fileLauncher) {
        HermesBrowser.fileChooserLauncher = { types ->
            runCatching { fileLauncher.launch(types) }
        }
    }
    val tab = HermesBrowser.activeTab()
    BackHandler { if (!HermesBrowser.goBackActive()) onBack() }
    var address by remember(tab?.id) { mutableStateOf(tab?.url ?: "") }
    LaunchedEffect(tab?.url) { if (tab != null) address = tab.url }
    var profileName by remember { mutableStateOf("حساب-2") }

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BackIconButton(onClick = onBack)
            Text(
                "المتصفح", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = { HermesBrowser.updateUserControl(!HermesBrowser.userControl) },
                shape = CircleShape,
                color = if (HermesBrowser.userControl)
                    MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.semantics {
                    contentDescription =
                        if (HermesBrowser.userControl) "إعادة التحكم إلى الوكيل"
                        else "تولّي التحكم بالمتصفح"
                    role = Role.Button
                }
            ) {
                Text(
                    if (HermesBrowser.userControl) "إعادة التحكم إلى الوكيل"
                    else "تولَّ التحكم",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = { HermesBrowser.openTab("about:blank", profileName) },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.semantics {
                    contentDescription = "تبويب جديد"; role = Role.Button
                }
            ) {
                Text(
                    "+ تبويب", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            HermesBrowser.tabs.forEach { t ->
                Surface(
                    onClick = { HermesBrowser.activate(t.id) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (t.id == HermesBrowser.activeId)
                        MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.semantics {
                        contentDescription = "تبويب ${t.profile} ${t.title.ifBlank { t.url }}"
                        role = Role.Button
                    }
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${profileLabelAr(t.profile)} · ${t.title.ifBlank { t.url }.take(28)}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "×", style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.clickable { HermesBrowser.closeTab(t.id) }
                                .semantics {
                                    contentDescription = "إغلاق التبويب"; role = Role.Button
                                }.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides
                    androidx.compose.ui.unit.LayoutDirection.Ltr
            ) {
                OutlinedTextField(
                    value = address, onValueChange = { address = it },
                    singleLine = true, modifier = Modifier.weight(1f),
                    label = { Text("العنوان") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        textDirection = androidx.compose.ui.text.style.TextDirection.Ltr
                    )
                )
            }
            TextButton(onClick = {
                val a = address.trim()
                val host = a.substringBefore('/').substringBefore(':').lowercase()
                val url = when {
                    a.startsWith("http://") || a.startsWith("https://") -> a
                    // مواقع التطوير المحلية HTTP عادة؛ فرض HTTPS يكسرها (TLS إلى خادم HTTP)
                    host == "localhost" || host == "127.0.0.1" || host == "[::1]" -> "http://$a"
                    else -> "https://$a"
                }
                tab?.let {
                    it.url = url
                    HermesBrowser.webViewFor(context, it).loadUrl(url)
                }
            }) { Text("فتح") }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            TextButton(onClick = {
                tab?.let {
                    val wv = HermesBrowser.webViewFor(context, it)
                    if (wv.canGoBack()) wv.goBack()
                }
            }) { Text("السابق") }
            TextButton(onClick = {
                tab?.let { HermesBrowser.webViewFor(context, it).reload() }
            }) { Text("تحديث") }
            OutlinedTextField(
                value = profileName, onValueChange = { profileName = it },
                singleLine = true, modifier = Modifier.width(130.dp),
                label = { Text("حساب/ملف") }
            )
            Spacer(Modifier.weight(1f))
            if (HermesBrowser.lastActionAr.isNotBlank()) {
                Text(
                    HermesBrowser.lastActionAr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        HermesBrowser.pendingPermissionHost?.let { host ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "يطلب الوكيل فتح $host؟",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium
                    )
                    TextButton(onClick = { HermesBrowser.setPermission(host, "allow") }) {
                        Text("سماح")
                    }
                    TextButton(onClick = { HermesBrowser.setPermission(host, "deny") }) {
                        Text("رفض")
                    }
                }
            }
        }
        tab?.let { t ->
            val host = runCatching { URI(t.url).host ?: "" }.getOrDefault("")
            if (host.isNotBlank() && host != "localhost" && host != "127.0.0.1") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "إذن الموقع: " + when (HermesBrowser.permissionForUrl(t.url)) {
                            "allow" -> "سماح"; "deny" -> "رفض"; else -> "اسأل"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    listOf("allow" to "سماح", "ask" to "اسأل", "deny" to "رفض")
                        .forEach { (value, label) ->
                            val selected = HermesBrowser.permissionForUrl(t.url) == value
                            Surface(
                                onClick = { HermesBrowser.setPermission(HermesBrowser.originOf(t.url), value) },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) when (value) {
                                    "allow" -> MaterialTheme.semanticColors.success
                                    "deny" -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary
                                } else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            ) {
                                Text(
                                    label,
                                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (tab != null) {
                androidx.compose.runtime.key(tab.id) {
                AndroidView(
                    factory = { ctx -> HermesBrowser.webViewFor(ctx, tab) },
                    update = { },
                    modifier = Modifier.fillMaxSize()
                )
                }
            }
        }
        Text(
            if (HermesBrowser.multiProfileSupported)
                "الجلسات محفوظة لكل ملف حساب ولا تُمسح مع الكاش."
            else
                "جلسة واحدة محفوظة؛ حساب ثانٍ قد يشاركها.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}
