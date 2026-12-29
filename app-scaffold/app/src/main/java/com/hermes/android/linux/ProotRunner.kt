package com.hermes.android.linux

import android.content.Context
import android.os.Build
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

/**
 * جسر العمليات الحقيقي: يشغّل أوامر داخل Ubuntu rootfs عبر PRoot
 * (فرع Termux). الثنائيات في jniLibs/<abi> لكل من arm64-v8a وx86_64
 * وتُستخرج إلى
 * nativeLibraryDir بفضل useLegacyPackaging، وPROOT_LOADER يشير
 * إلى libproot-loader.so هناك، وPROOT_TMP_DIR لمجلد قابل للكتابة.
 */
class ProotRunner(private val context: Context) {

    val rootfsDir: File get() = File(context.filesDir, "ubuntu-rootfs")
    private val nativeDir: File get() = File(context.applicationInfo.nativeLibraryDir)
    private val prootBin: File get() = File(nativeDir, "libproot.so")
    private val loaderBin: File get() = File(nativeDir, "libproot-loader.so")
    private val prootTmp: File get() = File(context.cacheDir, "proot-tmp")

    /** ينشئ مجلدات الـbind قبل أي تشغيل حتى لا يفشل PRoot (مرة لكل عملية). */
    fun ensureDirs() {
        if (dirsReady) return
        synchronized(dirsLock) {
        if (dirsReady) return
        File(context.filesDir, "projects").mkdirs()
        File(context.cacheDir, "tmp").mkdirs()
        prootTmp.mkdirs()
        rootfsDir.mkdirs()
        File(rootfsDir, "root/workspace").mkdirs()
        File(rootfsDir, "root/projects").mkdirs()
        migrateLegacyWorkspace()
        dirsReady = true
        }
    }

    /**
     * مساحة عمل واحدة: ~/workspace مربوطة على filesDir/projects نفسه
     * (نفس مجلد /root/projects القديم). قبل أول ربط ننقل محتوى
     * rootfs/root/workspace القديم حتى لا يختفي خلف الربط.
     */
    private fun migrateLegacyWorkspace() {
        val marker = File(context.filesDir, ".workspace-migrated")
        if (marker.exists()) return
        runCatching {
            val legacy = File(rootfsDir, "root/workspace")
            val dest = File(context.filesDir, "projects")
            legacy.listFiles()?.forEach { child ->
                var target = File(dest, child.name)
                var n = 1
                while (target.exists()) {
                    target = File(dest, "${child.name}-old${n++}")
                }
                child.copyRecursively(target, overwrite = false)
            }
            marker.writeText("1")
        }
    }

    private companion object {
        @Volatile var dirsReady = false
        val dirsLock = Any()
    }

    private fun bindArgs(): List<String> = listOf(
        "--link2symlink",
        "-b", "/dev",
        "-b", "/proc",
        "-b", "/sys",
        "-b", "${File(context.filesDir, "projects").absolutePath}:/root/projects",
        "-b", "${File(context.filesDir, "projects").absolutePath}:/root/workspace",
        "-b", "${File(context.cacheDir, "tmp").absolutePath}:/tmp"
    )

    fun command(argv: List<String>): List<String> =
        listOf(
            prootBin.absolutePath,
            "-r", rootfsDir.absolutePath,
            "-0",
            "-w", "/root"
        ) + bindArgs() + argv

    /**
     * يشغّل أمراً داخل Ubuntu. stdout وstderr مدموجان حتى لا يحدث
     * pipe deadlock؛ على المستدعي تصريف المخرجات أو استخدام
     * [runCapture]/[runStreaming].
     */
    fun exec(argv: List<String>, env: Map<String, String> = emptyMap()): Process {
        ensureDirs()
        check(prootBin.exists() && loaderBin.exists()) {
            "PRoot غير مضمّن لمعمارية هذا الجهاز " +
                "(${Build.SUPPORTED_ABIS.joinToString()}); " +
                "المدعوم: arm64-v8a وx86_64"
        }
        val pb = ProcessBuilder(command(argv))
        pb.redirectErrorStream(true)
        pb.environment().putAll(
            mapOf(
                "HOME" to "/root",
                "USER" to "root",
                "TERM" to "xterm-256color",
                "LANG" to "C.UTF-8",
                "PATH" to "/root/.local/bin:/root/.hermes/bin:/usr/local/sbin:" +
                    "/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
                "PROOT_LOADER" to loaderBin.absolutePath,
                "PROOT_TMP_DIR" to prootTmp.absolutePath,
                "TMPDIR" to "/tmp",
                // Cron/Gateway use device timezone, never guest UTC default.
                "TZ" to java.util.TimeZone.getDefault().id
            ) + env
        )
        pb.directory(context.filesDir)
        return pb.start()
    }

    // bash -c لا -lc: البيئة (PATH/HOME) مضبوطة صراحة في exec، وقراءة
    // ملفات login profile في كل أمر كانت كلفة إقلاع زائدة. الطرفية
    // التفاعلية تطلب login shell بنفسها داخل أمرها.
    fun execShell(script: String, env: Map<String, String> = emptyMap()): Process =
        exec(listOf("/bin/bash", "-c", script), env)

    /** يشغّل سكربتاً مثبّتاً في /usr/local/bin داخل Ubuntu. */
    fun execScript(name: String, vararg args: String): Process =
        exec(listOf("/bin/bash", "/usr/local/bin/$name") + args)

    data class Result(val exitCode: Int, val output: String)

    /** تشغيل مع بث كل سطر إلى [onLine]، وإرجاع كود الخروج. */
    fun runStreaming(process: Process, onLine: (String) -> Unit): Int {
        BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
            while (true) {
                val line = reader.readLine() ?: break
                onLine(line)
            }
        }
        return process.waitFor()
    }

    /** تشغيل والتقاط المخرجات كاملة (للأوامر القصيرة). */
    fun runCapture(argv: List<String>, env: Map<String, String> = emptyMap()): Result {
        val sb = StringBuilder()
        val code = runStreaming(exec(argv, env)) { sb.appendLine(it) }
        return Result(code, sb.toString())
    }

    fun runShellCapture(script: String): Result =
        runCapture(listOf("/bin/bash", "-c", script))

    /** مثل runShellCapture لكن الحمولة عبر stdin لا سطر الأوامر (لا تظهر في ps). */
    fun runShellCaptureStdin(script: String, stdin: String): Result {
        val process = execShell(script)
        val writer = Thread {
            try {
                process.outputStream.use { it.write(stdin.toByteArray(Charsets.UTF_8)) }
            } catch (_: Exception) {
            }
        }
        writer.isDaemon = true
        writer.start()
        val sb = StringBuilder()
        val code = runStreaming(process) { sb.appendLine(it) }
        writer.join(2000)
        return Result(code, sb.toString())
    }
}
