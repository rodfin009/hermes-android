package com.hermes.android.linux

import android.content.Context
import java.io.File
import java.security.MessageDigest

/**
 * First-run installer stub: download Ubuntu ARM64 rootfs, verify SHA-256,
 * extract into app-private storage, then run assets/scripts/setup-ubuntu.sh
 * and install-hermes.sh inside PRoot.
 *
 * Not implemented yet — the rootfs source/URL, pinned version and checksum
 * must come from the research phase (licensing + reproducibility), and the
 * download must support resume + progress reporting to the UI.
 */
class RootfsInstaller(private val context: Context) {

    val rootfsDir: File get() = File(context.filesDir, "ubuntu-rootfs")
    val isInstalled: Boolean get() = File(rootfsDir, ".hermes-installed").exists()

    sealed interface Progress {
        data class Downloading(val percent: Int) : Progress
        data object Extracting : Progress
        data object ConfiguringUbuntu : Progress
        data object InstallingHermes : Progress
        data object Done : Progress
        data class Failed(val reason: String) : Progress
    }

    suspend fun install(onProgress: (Progress) -> Unit) {
        // TODO(research): pin ROOTFS_URL + ROOTFS_SHA256, stream-download with
        // resume, verify checksum, extract tarball (preserve symlinks/perms),
        // write resolv.conf, then ProotRunner.runScript("setup-ubuntu.sh")
        // and ProotRunner.runScript("install-hermes.sh").
        onProgress(Progress.Failed("RootfsInstaller is a scaffold stub"))
    }

    companion object {
        // Placeholders — fill from research, never guess a checksum.
        const val ROOTFS_URL = "" // e.g. Ubuntu base ARM64 tarball
        const val ROOTFS_SHA256 = ""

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
