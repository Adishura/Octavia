package com.adishura.octavia.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keeps the token encrypted with an AES key held in the Android Keystore.
 * If the Keystore fails (rare, some devices), it falls back to app-private
 * storage instead of crashing.
 */
class TokenStore(context: Context) {
    private val prefs = context.getSharedPreferences("octavia", Context.MODE_PRIVATE)

    var token: String?
        get() {
            prefs.getString(CIPHER, null)?.let { ct ->
                val iv = prefs.getString(IV, null) ?: return null
                return runCatching { decrypt(ct, iv) }.getOrElse {
                    // Key was lost (e.g. device restore): ask for a new sign-in.
                    prefs.edit().remove(CIPHER).remove(IV).apply()
                    null
                }
            }
            // RC I stored the token in plain text: move it into the Keystore.
            val legacy = prefs.getString(LEGACY, null) ?: return null
            token = legacy
            return legacy
        }
        set(value) {
            val e = prefs.edit().remove(CIPHER).remove(IV).remove(LEGACY)
            if (value != null) {
                runCatching { encrypt(value) }
                    .onSuccess { (ct, iv) -> e.putString(CIPHER, ct).putString(IV, iv) }
                    .onFailure { e.putString(LEGACY, value) }
            }
            e.apply()
        }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    private fun encrypt(plain: String): Pair<String, String> {
        val c = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return b64(ct) to b64(c.iv)
    }

    private fun decrypt(ct: String, iv: String): String {
        val c = Cipher.getInstance(TRANSFORM).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, unb64(iv)))
        }
        return String(c.doFinal(unb64(ct)), Charsets.UTF_8)
    }

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)

    private companion object {
        const val ALIAS = "octavia_token_key"
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val CIPHER = "token_ct"
        const val IV = "token_iv"
        const val LEGACY = "token"
    }
}
