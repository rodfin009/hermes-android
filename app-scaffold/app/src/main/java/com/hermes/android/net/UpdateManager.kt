package com.hermes.android.net

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.system.Os
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * تحديث فوري بدون إعادة بناء يدوية:
 * - فحص manifest على GitHub وتنزيل APK الأحدث وفتح مثبّت النظام.
 * - استعادة سكربتات Ubuntu المضمّنة في APK الموقّع فقط؛ لا سكربتات بعيدة غير موقعة.
 */
class UpdateManager(private val context: Context) {

    data class UpdateInfo(
        val versionCode: Long,
        val versionName: String,
        val apkUrl: String,
        val notes: String,
        val sha256: String = "",
        val sizeBytes: Long = 0
    )

    val currentVersionCode: Long
        get() = try {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
            else @Suppress("DEPRECATION") info.versionCode.toLong()
        } catch (_: Exception) { 0L }

    val currentVersionName: String
        get() = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
        } catch (_: Exception) { "?" }

    /** يجلب manifest؛ يعيد UpdateInfo إن كان أحدث، وnull إن كان الحالي هو الأحدث. يرمي عند فشل الشبكة. */
    fun checkForUpdate(): UpdateInfo? {
        val json = JSONObject(fetchText(MANIFEST_URL))
        val info = UpdateInfo(
            versionCode = json.optLong("versionCode", 0),
            versionName = json.optString("versionName", "?"),
            apkUrl = json.optString("apkUrl", ""),
            notes = json.optString("notes", ""),
            sha256 = json.optString("sha256", ""),
            sizeBytes = json.optLong("sizeBytes", 0)
        )
        val urlOk = info.apkUrl.startsWith(
            "https://github.com/rodfin009/hermes-android/releases/download/"
        )
        return if (info.versionCode > currentVersionCode && urlOk &&
            info.sha256.length == 64 && info.sizeBytes > 0) info else null
    }

    /** ينزّل APK إلى cacheDir/updates ويعيد الملف. onProgress: 0..1 أو -1 إن غاب الحجم. */
    fun downloadApk(info: UpdateInfo, onProgress: (Float) -> Unit): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val out = File(dir, "hermes-android-$safeName.apk")
        val conn = open(info.apkUrl)
        try {
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        done += n
                        if (done > 300L * 1024 * 1024) throw IllegalStateException("ملف التحديث غير صالح؛ رُفض التثبيت.")
                        onProgress(if (total > 0) done.toFloat() / total else -1f)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        if (out.length() == 0L) throw IllegalStateException("APK فارغ بعد التنزيل")
        if (out.length() != info.sizeBytes) {
            out.delete(); throw IllegalStateException("ملف التحديث غير صالح؛ رُفض التثبيت.")
        }
        if (true) {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
            out.inputStream().use { ins ->
                val b = ByteArray(64 * 1024)
                while (true) { val n = ins.read(b); if (n < 0) break; digest.update(b, 0, n) }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            if (!hex.equals(info.sha256, ignoreCase = true)) {
                out.delete(); throw IllegalStateException("ملف التحديث غير صالح؛ رُفض التثبيت.")
            }
        }
        return out
    }

    fun canInstallPackages(): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    /** يفتح إعدادات «تثبيت تطبيقات غير معروفة» لهذا التطبيق. */
    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** يفتح مثبّت النظام للـAPK المنزّل عبر FileProvider. */
    fun installApk(file: File) {
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * يستعيد السكربتات المضمّنة في APK الموقّع إلى rootfs/usr/local/bin.
     * قرار أمان: لا تُجلب سكربتات قابلة للتنفيذ من فرع بعيد بلا توقيع أو
     * بصمة مثبتة؛ تحديثها يكون عبر APK موقّع جديد فقط.
     */
    fun updateScripts(): String {
        val binDir = File(context.filesDir, "ubuntu-rootfs/usr/local/bin")
        if (!File(context.filesDir, "ubuntu-rootfs/bin/bash").exists()) {
            return "Ubuntu غير مثبّت بعد — ثبّته أولاً ثم حدّث السكربتات."
        }
        binDir.mkdirs()
        val names = context.assets.list("scripts")?.filter { it.endsWith(".sh") || it.endsWith(".py") }?.sorted().orEmpty()
        if (names.isEmpty()) return "تعذّر تحديث السكربتات."
        val results = mutableListOf<String>()
        for (name in names) {
            try {
                val bytes = context.assets.open("scripts/$name").use { it.readBytes() }
                if (!bytes.decodeToString().startsWith("#!")) throw IllegalStateException("محتوى غير صالح")
                val target = File(binDir, name)
                val tmp = File(binDir, "$name.tmp")
                tmp.writeBytes(bytes)
                try { Os.chmod(tmp.absolutePath, 0x1ED) } catch (_: Exception) {
                    tmp.setExecutable(true, false)
                }
                if (!tmp.renameTo(target)) {
                    tmp.delete()
                    throw IllegalStateException("تعذّر تحديث $name")
                }
                results += "✓ $name"
            } catch (e: Exception) {
                results += "✗ $name: تعذّر التحديث"
            }
        }
        return "تحديث السكربتات:\n" + results.joinToString("\n")
    }

    private fun fetchText(url: String): String {
        val conn = open(url)
        try {
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "HermesAndroid-Updater")
        conn.setRequestProperty("Cache-Control", "no-cache")
        if (conn.responseCode !in 200..299) {
            throw IllegalStateException("HTTP ${conn.responseCode} من $url")
        }
        return conn
    }

    companion object {
        const val MANIFEST_URL =
            "https://raw.githubusercontent.com/rodfin009/hermes-android/main/update.json"
    }
}
