package com.bilind.admin

import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * توکن ب کلیلەکا Android Keystore دهێتە شفرەکرن (ژ مۆبایلێ دەرناکەڤیت)،
 * ۆ تنێ پشتی PIN یێ درست دهێتە بکارئینان. PIN ب خۆ ناهێتە پاراستن، تنێ PBKDF2 hash.
 */
class Vault(ctx: Context) {
    private val p = ctx.getSharedPreferences("vault", Context.MODE_PRIVATE)

    @Volatile var unlocked = false
        private set

    val hasPin get() = p.contains("pinHash")
    val hasToken get() = p.contains("token")

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build()
            )
            generateKey()
        }
    }

    fun saveToken(t: String) {
        check(unlocked)
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        val out = c.iv + c.doFinal(t.toByteArray())
        p.edit().putString("token", Base64.encodeToString(out, Base64.NO_WRAP)).apply()
    }

    fun token(): String? {
        if (!unlocked) return null
        val b = Base64.decode(p.getString("token", null) ?: return null, Base64.NO_WRAP)
        return runCatching {
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)) }
            String(c.doFinal(b, 12, b.size - 12))
        }.getOrNull()
    }

    private fun hash(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(PBEKeySpec(pin.toCharArray(), salt, 60_000, 256)).encoded

    /** دانانا PIN: تنێ جارا ئێکێ، یان پشتی ڤەکرنێ */
    fun setPin(pin: String): Boolean {
        if (!PIN.matches(pin) || (hasPin && !unlocked)) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        p.edit()
            .putString("pinSalt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pinHash", Base64.encodeToString(hash(pin, salt), Base64.NO_WRAP))
            .remove("fails").remove("until").apply()
        unlocked = true
        return true
    }

    /** چەند چرکە مایە هەتا بشێت جارەکا دی بنڤیسیت */
    fun waitSec(): Int {
        val until = p.getLong("until", 0L)
        val left = until - System.currentTimeMillis()
        // ئەگەر دەمژمێر هاتبیتە گوهۆڕین: ژ 30 خولەکان زێدەتر چاڤەڕێ نەکەت
        return if (left <= 0) 0 else (left.coerceAtMost(30 * 60_000L) / 1000).toInt() + 1
    }

    fun unlock(pin: String): Boolean {
        if (waitSec() > 0) return false
        val salt = Base64.decode(p.getString("pinSalt", null) ?: return false, Base64.NO_WRAP)
        val good = Base64.decode(p.getString("pinHash", null) ?: return false, Base64.NO_WRAP)
        if (MessageDigest.isEqual(hash(pin, salt), good)) {
            p.edit().remove("fails").remove("until").apply()
            unlocked = true
            return true
        }
        val n = p.getInt("fails", 0) + 1
        val e = p.edit().putInt("fails", n)
        if (n >= 5) e.putLong("until", System.currentTimeMillis() + when { n < 8 -> 60_000L; n < 11 -> 5 * 60_000L; else -> 30 * 60_000L })
        e.commit()
        return false
    }

    fun lock() { unlocked = false }

    fun wipe() {
        unlocked = false
        p.edit().clear().commit()
        runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS) }
    }

    // ---- قفلکرن دەمێ ئەپ دچیتە پاشیێ ----
    private var awaySince = 0L
    fun away() { awaySince = SystemClock.elapsedRealtime() }
    /** ڕاست ئەگەر ژ 3 خولەکان زێدەتر ل پاشیێ مابیت */
    fun back(): Boolean {
        val long = awaySince > 0 && SystemClock.elapsedRealtime() - awaySince > 3 * 60_000
        awaySince = 0
        if (long && unlocked && hasPin) { lock(); return true }
        return false
    }

    companion object {
        private const val ALIAS = "bilind_admin_token"
        private val PIN = Regex("\\d{4,6}")
    }
}
