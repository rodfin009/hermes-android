package com.hermes.android.linux

import android.content.Context
import android.os.Build
import android.system.Os
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * مثبّت أول تشغيل حقيقي:
 * 1) تنزيل Ubuntu Base 24.04.5 الرسمي بمعمارية الجهاز (arm64 للهواتف،
 *    amd64 لمحاكي/أجهزة x86_64) مع استئناف (Range).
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

    // حارس على مستوى العملية: إعادة إنشاء الواجهة أثناء التثبيت تنشئ
    // HermesUiState جديداً فيبدأ تثبيتاً ثانياً متزامناً يتصارع على قفل
    // apt ("Unable to lock directory /var/lib/apt/lists/"). الـMutex يجعل
    // الثاني ينتظر، ثم يرى isInstalled فينتهي بـDone دون عمل مكرر.
    suspend fun install(onProgress: (Progress) -> Unit) = installMutex.withLock {
        installLocked(onProgress)
    }

    private suspend fun installLocked(onProgress: (Progress) -> Unit) =
        withContext(Dispatchers.IO) {
        val runner = ProotRunner(context)
        try {
            runner.ensureDirs()
            if (isInstalled) { onProgress(Progress.Done); return@withContext }
            val spec = rootfsSpec()

            // rootfs مستخرج بمعمارية خاطئة (مثلاً ARM64 على محاكي x86_64 من
            // محاولة سابقة) لا يمكن تشغيله؛ امسحه وأعد التنزيل بالصحيحة.
            if (isRootfsExtracted && !rootfsArchMatches(spec)) {
                onProgress(Progress.Log("ملف التثبيت غير مناسب لهذا الجهاز؛ إعادة التنزيل…"))
                rootfsDir.deleteRecursively()
                rootfsDir.mkdirs()
            }

            if (!isRootfsExtracted) {
                val free = context.filesDir.usableSpace
                check(free > 6L * 1024 * 1024 * 1024) {
                    "مساحة غير كافية: يلزم نحو 6 غيغابايت حرة، المتاح ${free / (1024 * 1024)} ميغابايت"
                }
                val tarball = File(context.cacheDir, "ubuntu-base-${spec.arch}.tar.gz")
                download(tarball, spec) { pct -> onProgress(Progress.Downloading(pct)) }
                onProgress(Progress.Log("التحقق من بصمة SHA-256…"))
                val actual = sha256(tarball)
                if (actual != spec.sha256) {
                    tarball.delete() // لا تحتفظ بملف فاسد يعيد الفشل للأبد
                    error("ملف التثبيت تالف؛ حُذف، أعد المحاولة")
                }
                onProgress(Progress.Extracting)
                val backup = File(context.filesDir, "ubuntu-rootfs.backup")
                if (!rootfsDir.exists() && backup.exists()) check(backup.renameTo(rootfsDir)) { "تعذّر استعادة ملفات النظام السابقة." }
                val staging = File(context.filesDir, "ubuntu-rootfs.staging")
                staging.deleteRecursively(); staging.mkdirs()
                var count = 0
                try {
                    TarExtractor.extractGzip(tarball, staging) {
                        if (++count % 500 == 0) onProgress(Progress.Log("استخراج… $count ملف"))
                    }
                    check(File(staging, "bin/bash").exists()) { "تعذّر استخراج ملفات النظام." }
                    File(staging, ".rootfs-manifest").writeText(
                        "arch=${spec.arch}\nsha256=${spec.sha256}\nfiles=$count\n")
                    backup.deleteRecursively()
                    if (rootfsDir.exists()) check(rootfsDir.renameTo(backup)) { "تعذّر تجهيز تحديث ملفات النظام." }
                    try {
                        check(staging.renameTo(rootfsDir)) { "تعذّر تثبيت ملفات النظام المستخرجة." }
                    } catch (e: Exception) {
                        if (!rootfsDir.exists() && backup.exists()) check(backup.renameTo(rootfsDir)) { "تعذّر استعادة ملفات النظام السابقة." }
                        throw e
                    }
                    backup.deleteRecursively()
                } catch (e: Exception) {
                    staging.deleteRecursively()
                    throw e
                }
                tarball.delete()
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
            check(setupCode == 0) { "تعذّر إعداد Ubuntu (رمز $setupCode)" }

            onProgress(Progress.InstallingHermes)
            val hermesCode = runner.runStreaming(runner.execScript("install-hermes.sh")) {
                onProgress(Progress.Log(it))
            }
            check(hermesCode == 0) { "install-hermes.sh فشل بكود $hermesCode" }

            File(rootfsDir, ".hermes-installed").writeText(
                "ubuntu=24.04.5\narch=${spec.arch}\ninstalled=${System.currentTimeMillis()}\n"
            )
            onProgress(Progress.Done)
        } catch (e: Exception) {
            onProgress(Progress.Failed(e.message?.takeIf { it.any { ch -> ch in '\u0600'..'\u06FF' } } ?: "تعذّر إتمام التثبيت. أعد المحاولة."))
        }
    }

    private fun download(dest: File, spec: RootfsSpec, onPercent: (Int) -> Unit) {
        var existing = if (dest.exists()) dest.length() else 0L
        val conn = (URL(spec.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            if (existing > 0) setRequestProperty("Range", "bytes=$existing-")
        }
        conn.connect()
        when (conn.responseCode) {
            HttpURLConnection.HTTP_OK -> existing = 0L // الخادم تجاهل Range
            HttpURLConnection.HTTP_PARTIAL -> Unit
            416 -> { dest.delete(); error("ملف تنزيل قديم غير صالح حُذف؛ أعد المحاولة") }
            else -> error("تعذّر تنزيل ملف التثبيت (${conn.responseCode}). أعد المحاولة.")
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

    /**
     * يحدّث سكربتات assets داخل rootfs إن تغيّرت (مقارنة بايتات،
     * 4 ملفات صغيرة): بدونها لا يصل أي إصلاح سكربت لتثبيت قائم
     * إلا بإعادة تثبيت Ubuntu كاملة. يُستدعى قبل إقلاع Gateway.
     */
    fun refreshScriptsIfChanged(): Boolean {
        if (!isInstalled) return false
        val binDir = File(rootfsDir, "usr/local/bin").apply { mkdirs() }
        val names = context.assets.list("scripts")?.filter { it.endsWith(".sh") || it.endsWith(".py") }
            ?: return false
        if ("hermes-browser-mcp.py" !in names || "hermes-supervisor.sh" !in names) return false
        for (name in names) {
            val bundled = context.assets.open("scripts/$name").use { it.readBytes() }
            val out = File(binDir, name)
            val current = if (out.exists()) out.readBytes() else null
            if (current == null || !current.contentEquals(bundled)) {
                val tmp = File(binDir, "$name.tmp")
                tmp.writeBytes(bundled)
                try { Os.chmod(tmp.absolutePath, 0x1ED) } catch (_: Exception) { }
                // renameTo may fail over an existing file on upgrade; replace explicitly.
                java.nio.file.Files.move(
                    tmp.toPath(), out.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE
                )
            }
            try { Os.chmod(out.absolutePath, 0x1ED) } catch (_: Exception) { }
            if (!out.exists() || !out.readBytes().contentEquals(bundled)) return false
        }
        return true
    }

    private fun copyScripts() {
        val binDir = File(rootfsDir, "usr/local/bin").apply { mkdirs() }
        val names = context.assets.list("scripts")?.filter { it.endsWith(".sh") || it.endsWith(".py") }?.toTypedArray() ?: emptyArray()
        for (name in names) {
            val out = File(binDir, name)
            val tmp = File(binDir, "$name.tmp")
            context.assets.open("scripts/$name").use { input ->
                tmp.outputStream().use { input.copyTo(it) }
            }
            try { Os.chmod(tmp.absolutePath, 0x1ED) } catch (_: Exception) { } // 0755
            if (!tmp.renameTo(out)) { tmp.delete(); error("تعذّر تثبيت $name") }
        }
    }

    /** مواصفات rootfs لمعمارية واحدة: رابط وبصمة مثبّتان من SHA256SUMS الرسمي. */
    data class RootfsSpec(val arch: String, val elfMachine: Int, val sha256: String) {
        val url: String
            get() = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04.5/release/" +
                "ubuntu-base-24.04.5-base-$arch.tar.gz"
    }

    /** يختار rootfs حسب ABI الجهاز؛ PRoot المضمّن يغطي arm64-v8a وx86_64 فقط. */
    private fun rootfsSpec(): RootfsSpec =
        when (val abi = Build.SUPPORTED_ABIS.firstOrNull()) {
            "arm64-v8a" -> RootfsSpec(
                "arm64", 0xB7,
                "a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2"
            )
            "x86_64" -> RootfsSpec(
                "amd64", 0x3E,
                "e77b6f10c2590cef872b33ee9f635a0e3fd1f57fb074c0e52b5c7f56147a0c86"
            )
            else -> error("معمارية غير مدعومة: $abi (المدعوم: arm64-v8a وx86_64)")
        }

    /** يقارن e_machine في ترويسة ELF لملف bin/bash مع معمارية الـrootfs المطلوبة. */
    private fun rootfsArchMatches(spec: RootfsSpec): Boolean = try {
        val header = ByteArray(20)
        File(rootfsDir, "bin/bash").inputStream().use { input ->
            var read = 0
            while (read < header.size) {
                val n = input.read(header, read, header.size - read)
                if (n < 0) break
                read += n
            }
            read == header.size
        } && header[0] == 0x7F.toByte() &&
            ((header[18].toInt() and 0xFF) or ((header[19].toInt() and 0xFF) shl 8)) ==
            spec.elfMachine
    } catch (_: Exception) {
        false
    }

    companion object {

        private val installMutex = Mutex()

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
