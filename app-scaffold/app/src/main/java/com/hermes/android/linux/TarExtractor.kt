package com.hermes.android.linux

import android.system.Os
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * مستخرج tar.gz مكتوب بـKotlin (لا يوجد tar قبل وجود rootfs).
 * يعالج ustar (prefix) وpax extended headers (path/linkpath/size)
 * وGNU longname/longlink ('L'/'K')، ويحفظ symlinks وhardlinks
 * وصلاحيات الملفات (modes) عبر Os.chmod/symlink/link.
 * يتجاهل أجهزة char/block وfifos (لا يمكن إنشاؤها بدون root؛
 * /dev يُربط من المضيف عبر PRoot أصلاً).
 */
object TarExtractor {

    fun extractGzip(tarGz: File, destDir: File, onEntry: (String) -> Unit = {}) {
        destDir.mkdirs()
        GZIPInputStream(FileInputStream(tarGz).buffered(64 * 1024)).use { input ->
            extract(input, destDir, onEntry)
        }
    }

    private fun extract(input: InputStream, destDir: File, onEntry: (String) -> Unit) {
        val header = ByteArray(512)
        var paxPath: String? = null
        var paxLink: String? = null
        var paxSize: Long? = null
        var gnuLongName: String? = null
        var gnuLongLink: String? = null
        val deferredDirs = mutableListOf<Pair<File, Int>>()

        while (true) {
            if (!readFully(input, header)) break
            if (header.all { it == 0.toByte() }) break // نهاية الأرشيف

            var name = cstr(header, 0, 100)
            val mode = octal(header, 100, 8)
            var size = octalLong(header, 124, 12)
            val type = header[156].toInt().toChar()
            var linkName = cstr(header, 157, 100)
            val magic = cstr(header, 257, 6)
            if (magic.startsWith("ustar")) {
                val prefix = cstr(header, 345, 155)
                if (prefix.isNotEmpty()) name = "$prefix/$name"
            }
            // أحجام base-256 (GNU) للأحجام الكبيرة
            if (header[124].toInt() and 0x80 != 0) size = base256(header, 124, 12)

            when (type) {
                'L' -> { gnuLongName = readDataString(input, size); continue }
                'K' -> { gnuLongLink = readDataString(input, size); continue }
                'x', 'g' -> {
                    val data = readDataString(input, size)
                    if (type == 'x') {
                        parsePax(data).let { pax ->
                            paxPath = pax["path"] ?: paxPath
                            paxLink = pax["linkpath"] ?: paxLink
                            paxSize = pax["size"]?.toLongOrNull() ?: paxSize
                        }
                    }
                    continue
                }
            }

            name = paxPath ?: gnuLongName ?: name
            linkName = paxLink ?: gnuLongLink ?: linkName
            if (paxSize != null) size = paxSize!!
            paxPath = null; paxLink = null; paxSize = null
            gnuLongName = null; gnuLongLink = null

            val clean = name.trimStart('.', '/')
            if (clean.isEmpty() || clean.contains("..")) { skipData(input, size); continue }
            val out = File(destDir, clean)
            val destCanonical = destDir.canonicalFile.path + File.separator
            if (!out.canonicalFile.path.startsWith(destCanonical)) { skipData(input, size); continue }
            onEntry(clean)

            when (type) {
                '5' -> { // مجلد
                    out.mkdirs()
                    deferredDirs.add(out to mode)
                    skipData(input, size)
                }
                '2' -> { // symlink
                    out.parentFile?.mkdirs()
                    deleteIfExists(out)
                    try { Os.symlink(linkName, out.absolutePath) } catch (_: Exception) { }
                    skipData(input, size)
                }
                '1' -> { // hardlink
                    out.parentFile?.mkdirs()
                    deleteIfExists(out)
                    val linkClean = linkName.trimStart('.', '/')
                    if (linkClean.contains("..")) { skipData(input, size); continue }
                    val target = File(destDir, linkClean)
                    if (!target.canonicalFile.path.startsWith(destCanonical)) { skipData(input, size); continue }
                    try {
                        Os.link(target.absolutePath, out.absolutePath)
                    } catch (_: Exception) {
                        if (target.exists()) target.copyTo(out, overwrite = true)
                    }
                    skipData(input, size)
                }
                '0', '\u0000', '7' -> { // ملف عادي
                    out.parentFile?.mkdirs()
                    deleteIfExists(out)
                    out.outputStream().buffered(64 * 1024).use { fos ->
                        copyData(input, fos, size)
                    }
                    chmod(out, mode)
                }
                else -> skipData(input, size) // أجهزة/fifo/غيرها: تُتخطى
            }
        }
        // صلاحيات المجلدات أخيراً حتى لا تُقفل قبل كتابة محتوياتها
        deferredDirs.asReversed().forEach { (dir, mode) -> chmod(dir, mode) }
    }

    private fun chmod(file: File, mode: Int) {
        if (mode == 0) return
        try { Os.chmod(file.absolutePath, mode and 0xFFF) } catch (_: Exception) { }
    }

    private fun deleteIfExists(f: File) {
        try {
            if (f.exists() || isSymlink(f)) {
                if (f.isDirectory && !isSymlink(f)) f.deleteRecursively() else f.delete()
            }
        } catch (_: Exception) { }
    }

    private fun isSymlink(f: File): Boolean =
        try { Os.lstat(f.absolutePath); java.nio.file.Files.isSymbolicLink(f.toPath()) }
        catch (_: Exception) { false }

    private fun cstr(buf: ByteArray, off: Int, len: Int): String {
        var end = off
        while (end < off + len && buf[end] != 0.toByte()) end++
        return String(buf, off, end - off, Charsets.UTF_8).trim()
    }

    private fun octal(buf: ByteArray, off: Int, len: Int): Int =
        cstr(buf, off, len).toIntOrNull(8) ?: 0

    private fun octalLong(buf: ByteArray, off: Int, len: Int): Long =
        cstr(buf, off, len).toLongOrNull(8) ?: 0L

    private fun base256(buf: ByteArray, off: Int, len: Int): Long {
        var v = 0L
        for (i in off until off + len) {
            v = (v shl 8) or (buf[i].toLong() and 0xFF)
        }
        return v and ((1L shl ((len - 1) * 8)) - 1)
    }

    private fun parsePax(data: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        var i = 0
        while (i < data.length) {
            val sp = data.indexOf(' ', i)
            if (sp < 0) break
            val recLen = data.substring(i, sp).toIntOrNull() ?: break
            if (recLen <= 0 || i + recLen > data.length) break
            val rec = data.substring(sp + 1, i + recLen).trimEnd('\n')
            val eq = rec.indexOf('=')
            if (eq > 0) map[rec.substring(0, eq)] = rec.substring(eq + 1)
            i += recLen
        }
        return map
    }

    private fun readFully(input: InputStream, buf: ByteArray): Boolean {
        var read = 0
        while (read < buf.size) {
            val n = input.read(buf, read, buf.size - read)
            if (n < 0) return read > 0
            read += n
        }
        return true
    }

    private fun padded(size: Long): Long = ((size + 511) / 512) * 512

    private fun readDataString(input: InputStream, size: Long): String {
        if (size < 0 || size > 16L * 1024 * 1024) { skipData(input, size.coerceAtLeast(0)); return "" }
        val bytes = ByteArray(size.toInt())
        var read = 0
        while (read < bytes.size) {
            val n = input.read(bytes, read, bytes.size - read)
            if (n < 0) break
            read += n
        }
        skipBytes(input, padded(size) - size)
        return String(bytes, 0, read, Charsets.UTF_8).trimEnd('\u0000', '\n')
    }

    private fun copyData(input: InputStream, out: java.io.OutputStream, size: Long) {
        var remaining = size
        val buf = ByteArray(64 * 1024)
        while (remaining > 0) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
            if (n < 0) throw java.io.EOFException("tar truncated at $remaining/$size bytes")
            out.write(buf, 0, n)
            remaining -= n
        }
        skipBytes(input, padded(size) - size)
    }

    private fun skipData(input: InputStream, size: Long) = skipBytes(input, padded(size))

    private fun skipBytes(input: InputStream, count: Long) {
        var remaining = count
        val buf = ByteArray(8192)
        while (remaining > 0) {
            val skipped = input.skip(remaining)
            if (skipped > 0) { remaining -= skipped; continue }
            val n = input.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
            if (n < 0) throw java.io.EOFException("tar truncated at $remaining/$count bytes")
            remaining -= n
        }
    }
}
