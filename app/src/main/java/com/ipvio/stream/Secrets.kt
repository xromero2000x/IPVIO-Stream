package com.ipvio.stream

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts small texts (e.g. playlist addresses with login data) with a key from the
 * Android Keystore. The key never leaves the device. Without a keystore (some boxes) encrypt() returns null,
 * and the app then stores plain text as before – so nothing is ever lost.
 */
object Secrets {
    /** True once a value had to be stored as plain text because the keystore is unavailable. */
    @Volatile var plainFallback = false

    /**
     * T-639: no new key is created while true, also not for writing: the saved playlists could not be read at this start, and the real
     * key may only be late. A new key would take its place for good. Set and released by [PlaylistStore].
     */
    @Volatile var holdKey = false

    private const val ALIAS = "ipvio_secrets_v1"
    private const val PREFIX = "v1:"

    private fun key(mayCreate: Boolean): SecretKey? = try {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(ALIAS, null) as? SecretKey
        // #112: never create a new key over an alias that still exists, see SecretsLogic
        when (SecretsLogic.keyAction(existing != null, ks.containsAlias(ALIAS), mayCreate && !holdKey)) {
            SecretsLogic.KeyAction.USE -> existing
            SecretsLogic.KeyAction.UNAVAILABLE -> null
            SecretsLogic.KeyAction.GENERATE -> KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(
                    KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                generateKey()
            }
        }
    } catch (e: Exception) {
        null
    }

    fun encrypt(plain: String): String? = try {
        val k = key(mayCreate = true) ?: run { plainFallback = true; return null }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, k)
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        PREFIX + Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }

    /**
     * T-633: like [encrypt], but the result is read back first. A value this device cannot read again counts as "no keystore"
     * (null), so the caller stores it the way it does then instead of losing it.
     */
    fun encryptChecked(plain: String): String? {
        val token = encrypt(plain) ?: return null
        if (decrypt(token) == plain) return token
        plainFallback = true
        return null
    }

    fun decrypt(token: String): String? = try {
        if (!token.startsWith(PREFIX)) null
        else {
            val parts = token.removePrefix(PREFIX).split(":")
            val k = key(mayCreate = false) ?: return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(128, iv))
            String(c.doFinal(ct), Charsets.UTF_8)
        }
    } catch (e: Exception) {
        null
    }
}
