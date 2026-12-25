package com.hermes.android.linux

import android.content.Context
import java.io.File

/**
 * Process bridge stub: builds PRoot command lines and spawns processes
 * inside the Ubuntu rootfs.
 *
 * PRoot binary delivery: ship an ARM64 `libproot.so` (plus its loader) in
 * app/src/main/jniLibs/arm64-v8a/ so Android extracts it to nativeLibraryDir
 * with execute permission — files in filesDir are NOT executable on modern
 * Android (W^X). Licensing (GPL) must be reviewed before distribution.
 */
class ProotRunner(private val context: Context) {

    private val rootfsDir: File get() = File(context.filesDir, "ubuntu-rootfs")
    private val prootBin: File
        get() = File(context.applicationInfo.nativeLibraryDir, "libproot.so")

    /** Bind mounts shared between Android and Ubuntu. */
    private fun bindArgs(): List<String> = listOf(
        "-b", "/dev", "-b", "/proc", "-b", "/sys",
        "-b", "${File(context.filesDir, "projects").absolutePath}:/root/projects",
        "-b", "${File(context.cacheDir, "tmp").absolutePath}:/tmp"
        // Optional, user-granted: "-b", "/sdcard:/root/sdcard"
    )

    fun command(argv: List<String>): List<String> =
        listOf(
            prootBin.absolutePath,
            "-r", rootfsDir.absolutePath,
            "-0", // fake root inside the userland
            "-w", "/root"
        ) + bindArgs() + argv

    /**
     * Runs a command inside Ubuntu. Caller owns stdout/stderr handling;
     * for the terminal UI this will be replaced by a PTY-backed session.
     */
    fun exec(argv: List<String>, env: Map<String, String> = emptyMap()): Process {
        val pb = ProcessBuilder(command(argv))
        pb.environment().putAll(
            mapOf(
                "HOME" to "/root",
                "TERM" to "xterm-256color",
                "LANG" to "C.UTF-8",
                // PRoot needs a writable tmp for its loader.
                "PROOT_TMP_DIR" to context.cacheDir.absolutePath
            ) + env
        )
        pb.directory(context.filesDir)
        return pb.start()
    }

    fun execShell(script: String): Process =
        exec(listOf("/bin/bash", "-lc", script))
}
