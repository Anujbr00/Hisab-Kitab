package com.example.data

import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Fixed-format authenticated envelope. The inner JSON retains its own ledger schema version. */
object PortableBackup {
    private val random = SecureRandom()
    private const val format = "hisabkitab-protected-v1"

    fun protected(raw: String) = runCatching { JSONObject(raw).optString("format") == format }.getOrDefault(false)

    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        // PBKDF2WithHmacSHA1 is supported on the application's Android 7 minimum.
        val spec = PBEKeySpec(password, salt, 1_300_000, 256)
        return try {
            SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded, "AES")
        } finally { spec.clearPassword() }
    }

    fun encrypt(json: String, password: CharArray): String {
        val salt = ByteArray(16).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt))
        fun encode(value: ByteArray) = Base64.encodeToString(value, Base64.NO_WRAP)
        return JSONObject().put("format", format).put("salt", encode(salt)).put("iv", encode(cipher.iv))
            .put("data", encode(cipher.doFinal(json.toByteArray(Charsets.UTF_8)))).toString()
    }

    fun decrypt(raw: String, password: CharArray): String {
        val envelope = JSONObject(raw)
        require(envelope.getString("format") == format)
        fun bytes(name: String) = Base64.decode(envelope.getString(name), Base64.NO_WRAP)
        val salt = bytes("salt")
        val iv = bytes("iv")
        require(salt.size == 16 && iv.size == 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        return cipher.doFinal(bytes("data")).toString(Charsets.UTF_8)
    }
}
