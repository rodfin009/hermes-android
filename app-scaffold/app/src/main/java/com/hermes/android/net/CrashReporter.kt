package com.hermes.android.net

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * تتبع أخطاء فوري: يحفظ تقارير الانهيار محلياً في filesDir/crashes
 * ويرسلها عند الإقلاع التالي إلى قناة ntfy خاصة بالمشروع، ثم يحذفها.
 * التقرير: stack trace + إصدار التطبيق + موديل الجهاز + إصدار أندرويد فقط.
 * لا مفاتيح ولا بيانات شخصية ولا محتوى محادثات.
 */
object CrashReporter {

    private const val NTFY_URL = "" // burned 2026-12-29 strict eval; local-only until opt-in authenticated endpoint
    private const val MAX_REPORTS = 10
    private const val MAX_BODY_CHARS = 8_000

    @Volatile
    private var appContext: Context? = null

    /** يمنع إرسالين متزامنين لنفس التقارير (install + reportError). */
    private val flushing = AtomicBoolean(false)

    /** يُستدعى أول شي في MainActivity.onCreate. */
    private val installedOnce = AtomicBoolean(false)

    fun install(context: Context) {
        appContext = context.applicationContext
        if (!installedOnce.compareAndSet(false, true)) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                saveReport("crash-${thread.name}", throwable)
            } catch (_: Exception) {
            }
            previous?.uncaughtException(thread, throwable)
        }
        // إرسال تقارير معلقة من إقلاعات سابقة، مؤجلاً عن لحظة الإقلاع
        Thread {
            try { Thread.sleep(20_000) } catch (_: Exception) { }
            flushPending()
        }.apply { isDaemon = true }.start()
    }

    /** إبلاغ عن خطأ غير قاتل (مثل فشل التثبيت): حفظ + محاولة إرسال فورية. */
    fun reportError(tag: String, throwable: Throwable) {
        try {
            saveReport(tag, throwable)
        } catch (_: Exception) {
        }
        Thread { flushPending() }.apply { isDaemon = true }.start()
    }

    private fun crashesDir(): File? =
        appContext?.let { File(it.filesDir, "crashes").apply { mkdirs() } }

    private fun saveReport(tag: String, throwable: Throwable) {
        val dir = crashesDir() ?: return
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val safeTag = tag.replace(Regex("[^A-Za-z0-9-]"), "_")
        // كتابة ذرية: ملف مؤقت ثم إعادة تسمية، حتى لا يرسل flushPending
        // ملفاً فارغاً/مبتوراً إذا ماتت العملية أثناء الكتابة عند الانهيار.
        val file = File(dir, "$stamp-${System.currentTimeMillis() % 100_000}-$safeTag.txt")
        val tmp = File(dir, file.name + ".tmp")
        tmp.writeText(buildReport(tag, throwable))
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
        // حد أعلى لعدد التقارير المعلقة
        dir.listFiles { f -> f.name.endsWith(".txt") }
            ?.sortedBy { it.lastModified() }?.let { files ->
                if (files.size > MAX_REPORTS) {
                    files.take(files.size - MAX_REPORTS).forEach { it.delete() }
                }
            }
    }

    private fun buildReport(tag: String, throwable: Throwable): String {
        val ctx = appContext
        val version = try {
            ctx?.packageManager?.getPackageInfo(ctx.packageName, 0)?.let {
                "${it.versionName} (${
                    if (Build.VERSION.SDK_INT >= 28) it.longVersionCode
                    else @Suppress("DEPRECATION") it.versionCode
                })"
            } ?: "?"
        } catch (_: Exception) { "?" }
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return buildString {
            appendLine("Hermes Android crash report")
            appendLine("tag: $tag")
            appendLine("time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
            appendLine("app: $version")
            appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine()
            append(sw.toString())
        }
    }

    /** يرسل كل تقرير معلق إلى ntfy ويحذفه عند نجاح الإرسال فقط. */
    private fun flushPending() {
        if (NTFY_URL.isBlank()) return
        if (!flushing.compareAndSet(false, true)) return
        try {
            val dir = crashesDir() ?: return
            // ملفات .tmp القديمة بقايا كتابة منقطعة: احذفها ولا ترسلها
            // (الأحدث من دقيقة قد تكون كتابة جارية الآن)
            val cutoff = System.currentTimeMillis() - 60_000
            dir.listFiles { f -> f.name.endsWith(".tmp") && f.lastModified() < cutoff }
                ?.forEach { it.delete() }
            val files = dir.listFiles { f -> f.name.endsWith(".txt") }
                ?.sortedBy { it.lastModified() } ?: return
            for (file in files) {
                try {
                    val raw = file.readText().take(MAX_BODY_CHARS)
                    // لا ترسل جسماً فارغاً أبداً: تقرير فارغ يعني كتابة انقطعت
                    // عند الانهيار، فنرسل إشارة صريحة بذلك بدل POST فارغ.
                    val body = raw.ifBlank {
                        buildReport(
                            "empty-report-file",
                            RuntimeException("crash report file was empty: ${file.name}"),
                        )
                    }
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    val conn = URL(NTFY_URL).openConnection() as HttpURLConnection
                    conn.requestMethod = "POST"
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 15_000
                    conn.doOutput = true
                    conn.setRequestProperty("Title", "Hermes Android Crash")
                    conn.setRequestProperty("Tags", "warning")
                    conn.setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                    conn.setFixedLengthStreamingMode(bytes.size)
                    conn.outputStream.use { it.write(bytes) }
                    val code = conn.responseCode
                    conn.disconnect()
                    if (code in 200..299) file.delete() else return
                } catch (_: Exception) {
                    return // بلا شبكة: تبقى التقارير للإقلاع التالي
                }
            }
        } finally {
            flushing.set(false)
        }
    }
}
