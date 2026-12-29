package com.hermes.android.linux

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * جلسات Terminal حقيقية تعيش في singleton (لا تموت بتدوير الشاشة
 * أو مغادرة الواجهة). كل جلسة عملية bash داخل Ubuntu عبر PRoot؛
 * إن توفر util-linux `script` يُستخدم لتخصيص PTY حقيقي (Ctrl+C
 * وإشارات وisatty)، وإلا أنابيب عادية مع بايتات تحكم حقيقية.
 * المخرجات تُنظَّف من تسلسلات ANSI للعرض النصي الحالي.
 */
object TerminalManager {

    class Session(val id: Int) {
        val lines = mutableStateListOf<String>()
        @Volatile var process: Process? = null
        @Volatile var stdin: OutputStream? = null
        val alive: Boolean get() = process?.isAlive == true

        fun append(text: String) {
            synchronized(lines) {
                // ادمج مع آخر سطر إن لم ينتهِ بسطر جديد (مطالبات bash)
                val parts = text.split("\n")
                parts.forEachIndexed { i, part ->
                    if (i == 0 && lines.isNotEmpty()) {
                        lines[lines.lastIndex] = lines.last() + part
                    } else {
                        lines.add(part)
                    }
                }
                while (lines.size > 600) lines.removeAt(0)
            }
        }

        fun send(bytes: ByteArray) {
            try {
                stdin?.write(bytes)
                stdin?.flush()
            } catch (_: Exception) { }
        }

        fun sendLine(line: String) = send((line + "\n").toByteArray(Charsets.UTF_8))

        fun stop() {
            try { process?.destroy() } catch (_: Exception) { }
            process = null
            stdin = null
        }
    }

    private val sessions = ConcurrentHashMap<Int, Session>()

    fun session(id: Int): Session = sessions.getOrPut(id) { Session(id) }

    /** إيقاف طارئ: كل الجلسات المعروفة، لا الجلسة الحالية فقط.
     *  تبقى السطور والجلسة نفسها ليعيد ensureStarted تشغيلها عند الطلب. */
    fun stopAll() {
        sessions.values.forEach { it.stop() }
    }

    @Synchronized
    fun ensureStarted(context: Context, id: Int): Session {
        val s = session(id)
        if (s.alive) return s
        val installer = RootfsInstaller(context)
        if (!installer.isInstalled) {
            s.append("Ubuntu/Hermes غير مثبّت بعد — ابدأ التثبيت من شاشة Hermes أولاً.")
            return s
        }
        val runner = ProotRunner(context)
        // script -qec يخصص PTY؛ عند غيابه bash تفاعلي على الأنابيب.
        val cmd = "if command -v script >/dev/null 2>&1; then " +
            "exec script -qec \"/bin/bash -l\" /dev/null; " +
            "else exec /bin/bash -li; fi"
        val p = runner.execShell(cmd)
        s.process = p
        s.stdin = p.outputStream
        Thread {
            try {
                val buf = CharArray(4096)
                val input = java.io.InputStreamReader(p.inputStream, Charsets.UTF_8)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    s.append(stripAnsi(String(buf, 0, n)))
                }
            } catch (_: Exception) { }
            s.append("\n[انتهت الجلسة]")
        }.apply { isDaemon = true; name = "hermes-term-$id" }.start()
        return s
    }

    fun sendKey(context: Context, id: Int, key: String) {
        val s = ensureStarted(context, id)
        when (key) {
            "Esc" -> s.send(byteArrayOf(0x1B))
            "Tab" -> s.send(byteArrayOf(0x09))
            "Ctrl+C" -> s.send(byteArrayOf(0x03))
            "Ctrl+B" -> s.send(byteArrayOf(0x02))
            "↑" -> s.send("\u001B[A".toByteArray())
            "↓" -> s.send("\u001B[B".toByteArray())
            else -> s.send(key.toByteArray(Charsets.UTF_8))
        }
    }

    private val ansiRegex = Regex("\u001B\\[[0-9;?]*[ -/]*[@-~]|\u001B\\][^\u0007]*\u0007|\u001B[()][0-9A-B]|\r")
    fun stripAnsi(text: String): String = ansiRegex.replace(text, "")
}
