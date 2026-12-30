package com.hermes.android.oauth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * خزنة رموز الروابط خارج الضيف: ملف خاص بالتطبيق (filesDir، لا rootfs)
 * مشفر AES-GCM بمفتاح Android Keystore لا يغادر الجهاز. الوكيل داخل
 * Ubuntu لا يرى الرموز أبداً؛ يطلب عبر TokenBroker فقط.
 * لكل خدمة حسابات متعددة مستقلة + حساب نشط + أذونات + نطاقات ممنوحة.
 */
data class VaultAccount(
    val id: String,
    val label: String,
    val accessToken: String,
    val refreshToken: String = "",
    val expiresAtMs: Long = 0L,
    val scopes: List<String> = emptyList(),
    val writeGranted: Boolean = false
)

data class VaultPermissions(
    val read: String = "ALLOW",
    val write: String = "ASK",
    val background: String = "ASK"
)

object TokenVault {
    private const val ALIAS = "hermes_link_vault"
    private const val FILE = "link-vault.bin"
    private val lock = Any()
    @Volatile private var cache: JSONObject? = null
    @Volatile private var loadFailed = false

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun load(ctx: Context): JSONObject {
        cache?.let { return it }
        val f = File(ctx.noBackupFilesDir, FILE)
        fun decrypt(file: File): JSONObject {
            val raw = file.readBytes()
            val iv = raw.copyOfRange(0, 12)
            val ct = raw.copyOfRange(12, raw.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
            return JSONObject(String(cipher.doFinal(ct), Charsets.UTF_8))
        }
        val root = if (!f.exists()) JSONObject()
        else runCatching { decrypt(f) }.recoverCatching {
            val bak = File(ctx.noBackupFilesDir, "$FILE.bak")
            if (!bak.exists()) throw it
            decrypt(bak).also { recovered -> bak.copyTo(f, overwrite = true) }
        }.getOrElse { loadFailed = true; JSONObject() }
        cache = root
        return root
    }

    private fun save(ctx: Context) {
        if (loadFailed) return // فشل فك التشفير لا يمسح الخزنة أبداً
        val root = cache ?: return
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val out = cipher.iv + cipher.doFinal(root.toString().toByteArray(Charsets.UTF_8))
        val f = File(ctx.noBackupFilesDir, FILE)
        val tmp = File(ctx.noBackupFilesDir, "$FILE.tmp")
        java.io.FileOutputStream(tmp).use { fos -> fos.write(out); fos.fd.sync() }
        if (f.exists()) f.copyTo(File(ctx.noBackupFilesDir, "$FILE.bak"), overwrite = true)
        if (!tmp.renameTo(f)) { tmp.copyTo(f, overwrite = true); tmp.delete() }
    }

    private fun service(ctx: Context, id: String): JSONObject {
        val root = load(ctx)
        return root.optJSONObject(id) ?: JSONObject().also { root.put(id, it) }
    }

    fun accounts(ctx: Context, serviceId: String): List<VaultAccount> = synchronized(lock) {
        val arr = service(ctx, serviceId).optJSONArray("accounts") ?: return emptyList()
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            VaultAccount(
                id = o.optString("id"), label = o.optString("label"),
                accessToken = o.optString("access"), refreshToken = o.optString("refresh"),
                expiresAtMs = o.optLong("expiresAt"),
                scopes = o.optJSONArray("scopes")?.let { s ->
                    (0 until s.length()).map { s.optString(it) }
                } ?: emptyList(),
                writeGranted = o.optBoolean("writeGranted")
            )
        }
    }

    fun activeAccount(ctx: Context, serviceId: String): VaultAccount? = synchronized(lock) {
        val all = accounts(ctx, serviceId)
        val activeId = service(ctx, serviceId).optString("active")
        all.firstOrNull { it.id == activeId } ?: all.firstOrNull()
    }

    fun putAccount(ctx: Context, serviceId: String, account: VaultAccount, makeActive: Boolean = true) {
        synchronized(lock) {
            val svc = service(ctx, serviceId)
            val arr = svc.optJSONArray("accounts") ?: JSONArray().also { svc.put("accounts", it) }
            var replaced = false
            for (i in 0 until arr.length()) {
                if (arr.optJSONObject(i)?.optString("id") == account.id) {
                    arr.put(i, accountJson(account)); replaced = true; break
                }
            }
            if (!replaced) arr.put(accountJson(account))
            if (makeActive) svc.put("active", account.id)
            save(ctx)
        }
    }

    private fun accountJson(a: VaultAccount) = JSONObject()
        .put("id", a.id).put("label", a.label).put("access", a.accessToken)
        .put("refresh", a.refreshToken).put("expiresAt", a.expiresAtMs)
        .put("scopes", JSONArray(a.scopes)).put("writeGranted", a.writeGranted)

    fun removeAccount(ctx: Context, serviceId: String, accountId: String) {
        synchronized(lock) {
            val svc = service(ctx, serviceId)
            val arr = svc.optJSONArray("accounts") ?: return
            val kept = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("id") != accountId) kept.put(o)
            }
            svc.put("accounts", kept)
            if (svc.optString("active") == accountId) {
                svc.put("active", kept.optJSONObject(0)?.optString("id") ?: "")
            }
            save(ctx)
        }
    }

    fun setActive(ctx: Context, serviceId: String, accountId: String) {
        synchronized(lock) {
            service(ctx, serviceId).put("active", accountId)
            save(ctx)
        }
    }

    fun permissions(ctx: Context, serviceId: String): VaultPermissions = synchronized(lock) {
        val p = service(ctx, serviceId).optJSONObject("permissions") ?: return VaultPermissions()
        VaultPermissions(
            p.optString("read", "ALLOW"), p.optString("write", "ASK"),
            p.optString("background", "ASK")
        )
    }

    fun setPermissions(ctx: Context, serviceId: String, p: VaultPermissions) {
        synchronized(lock) {
            service(ctx, serviceId).put("permissions", JSONObject()
                .put("read", p.read).put("write", p.write).put("background", p.background))
            save(ctx)
        }
    }

    /** تدوير سر الوسيط عند فصل حساب: النسخ القديمة بالضيف تموت. */
    fun rotateBrokerSecret(ctx: Context): String = synchronized(lock) {
        val root = load(ctx)
        val b = ByteArray(32); java.security.SecureRandom().nextBytes(b)
        val s = Base64.encodeToString(b, Base64.NO_WRAP or Base64.URL_SAFE)
        root.put("brokerSecret", s); save(ctx)
        s
    }

    /** سر الوسيط: يمنع تطبيقات محلية أخرى؛ الوكيل يستطيع النداء لكن الوسيط يفرض الأذونات ولا يعيد الرمز. */
    fun brokerSecret(ctx: Context): String = synchronized(lock) {
        val root = load(ctx)
        var s = root.optString("brokerSecret")
        if (s.isBlank()) {
            val b = ByteArray(32); java.security.SecureRandom().nextBytes(b)
            s = Base64.encodeToString(b, Base64.NO_WRAP or Base64.URL_SAFE)
            root.put("brokerSecret", s); save(ctx)
        }
        s
    }
}
