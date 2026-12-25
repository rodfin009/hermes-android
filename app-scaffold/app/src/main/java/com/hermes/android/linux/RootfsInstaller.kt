package com.hermes.android.linux

import android.content.Context
import android.system.Os
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * مثبّت أول تشغيل حقيقي:
 * 1) تنزيل Ubuntu Base 24.04.5 ARM64 الرسمي مع استئناف (Range).
 * 2) تحقق SHA-256 مثبّت.
 * 3) استخراج tar.gz بـ[TarExtractor] (symlinks/صلاحيات محفوظة).
 * 4) resolv.conf + نسخ سكربتات assets إلى rootfs/usr/local/bin.
 * 5) setup-ubuntu.sh ثم install-hermes.sh عبر PRoot مع بث المخرجات.
 * 6) علامة .hermes-installed أخيراً فقط عند نجاح كل شيء.
 */
class RootfsInstaller(private val context: Context) {

    val rootfsDir: File get() = File(context.filesDir, "ubuntu-rootfs")
    val isInstalled: Boolean get() = File(rootfsDir, ".hermes-installed").exists()
    val isRootfsExtracted: Boolean get() = File(rootfsDir, "bin/bash").exists()

    sealed interface Progress {
        data class Downloading(val percent: Int) : Progress
        data object Extracting : Progress
        data object ConfiguringUbuntu : Progress
        data object InstallingHermes : Progress
        data class Log(val line: String) : Progress
        data object Done : Progress
        data class Failed(val reason: String) : Progress
    }

    suspend fun install(onProgress: (Progress) -> Unit) = withContext(Dispatchers.IO) {
        val runner = ProotRunner(context)
        try {
            runner.ensureDirs()
            if (isInstalled) { onProgress(Progress.Done); return@withContext }

            if (!isRootfsExtracted) {
                val tarball = File(context.cacheDir, "ubuntu-base.tar.gz")
                download(tarball) { pct -> onProgress(Progress.Downloading(pct)) }
                onProgress(Progress.Log("التحقق من بصمة SHA-256…"))
                val actual = sha256(tarball)
                check(actual == ROOTFS_SHA256) {
                    "بصمة rootfs غير مطابقة (متوقع $ROOTFS_SHA256، فعلي $actual)"
                }
                onProgress(Progress.Extracting)
                var count = 0
                TarExtractor.extractGzip(tarball, rootfsDir) {
                    if (++count % 500 == 0) onProgress(Progress.Log("استخراج… $count ملف"))
                }
                tarball.delete()
                check(isRootfsExtracted) { "الاستخراج لم ينتج bin/bash" }
            }

            writeResolvConf()
            copyScripts()
            File(context.filesDir, "projects").mkdirs()
            File(rootfsDir, "root/projects").mkdirs()
            File(rootfsDir, "tmp").mkdirs()
            try { Os.chmod(File(rootfsDir, "tmp").absolutePath, 0x3FF) } catch (_: Exception) { }

            onProgress(Progress.ConfiguringUbuntu)
            val setupCode = runner.runStreaming(runner.execScript("setup-ubuntu.sh")) {
                onProgress(Progress.Log(it))
            }
            check(setupCode == 0) { "setup-ubuntu.sh فشل بكود $setupCode" }

            onProgress(Progress.InstallingHermes)
            val hermesCode = runner.runStreaming(runner.execScript("install-hermes.sh")) {
                onProgress(Progress.Log(it))
            }
            check(hermesCode == 0) { "install-hermes.sh فشل بكود $hermesCode" }

            File(rootfsDir, ".hermes-installed").writeText(
                "ubuntu=24.04.5\ninstalled=${System.currentTimeMillis()}\n"
            )
            onProgress(Progress.Done)
        } catch (e: Exception) {
            onProgress(Progress.Failed(e.message ?: e.javaClass.simpleName))
        }
    }

    private fun download(dest: File, onPercent: (Int) -> Unit) {
        var existing = if (dest.exists()) dest.length() else 0L
        val conn = (URL(ROOTFS_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }
        conn.connect()
        when (conn.responseCode) {
            HttpURLConnection.HTTP_OK -> existing = 0L // الخادم تجاهل Range
            HttpURLConnection.HTTP_PARTIAL -> Unit
            else -> error("تنزيل rootfs فشل: HTTP ${conn.responseCode}")
        }
        val total = existing + conn.contentLengthLong.coerceAtLeast(0)
        conn.inputStream.buffered(64 * 1024).use { input ->
            java.io.FileOutputStream(dest, existing > 0).buffered(64 * 1024).use { out ->
                val buf = ByteArray(64 * 1024)
                var done = existing
                var lastPct = -1
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (total > 0) {
                        val pct = (done * 100 / total).toInt()
                        if (pct != lastPct) { lastPct = pct; onPercent(pct) }
                    }
                }
            }
        }
        onPercent(100)
    }

    private fun writeResolvConf() {
        val etc = File(rootfsDir, "etc").apply { mkdirs() }
        val resolv = File(etc, "resolv.conf")
        // قد يكون symlink إلى systemd-resolved غير الموجود في PRoot؛ استبدله بملف.
        try {
            if (java.nio.file.Files.isSymbolicLink(resolv.toPath())) resolv.delete()
        } catch (_: Exception) { }
        resolv.writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n")
    }

    private fun copyScripts() {
        val binDir = File(rootfsDir, "usr/local/bin").apply { mkdirs() }
        val names = context.assets.list("scripts") ?: emptyArray()
        for (name in names) {
            val out = File(binDir, name)
            context.assets.open("scripts/$name").use { input ->
                out.outputStream().use { input.copyTo(it) }
            }
            try { Os.chmod(out.absolutePath, 0x1ED) } catch (_: Exception) { } // 0755
        }
    }

    companion object {
        const val ROOTFS_URL =
            "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04.5/release/" +
                "ubuntu-base-24.04.5-base-arm64.tar.gz"
        const val ROOTFS_SHA256 =
            "a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2"

        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    digest.update(buf, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
