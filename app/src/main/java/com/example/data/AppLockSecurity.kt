package com.example.data

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

object AppLockSecurity {
    private val rng = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(16)
        rng.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$salt:$pin".toByteArray(Charsets.UTF_8)
        val hashed = digest.digest(input)
        return Base64.encodeToString(hashed, Base64.NO_WRAP)
    }

    fun verifyPin(pin: String, expectedHash: String, salt: String): Boolean {
        if (pin.length != 4 || expectedHash.isBlank() || salt.isBlank()) return false
        val actual = hashPin(pin, salt)
        return MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), expectedHash.toByteArray(Charsets.UTF_8))
    }
}
