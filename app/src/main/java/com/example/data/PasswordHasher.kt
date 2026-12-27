package com.example.data

import android.util.Base64
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class HashedPassword(
    val hashBase64: String,
    val saltBase64: String,
    val algorithm: String
)

/**
 * Derives and verifies salted password hashes using PBKDF2.
 * Uses PBKDF2WithHmacSHA256 when supported by the runtime (API 26+) and falls back
 * gracefully to PBKDF2WithHmacSHA1 on older API 24-25 devices, storing the algorithm
 * alongside the salt and hash so verification always matches.
 */
object PasswordHasher {
    private const val ALG_SHA256 = "PBKDF2WithHmacSHA256"
    private const val ALG_SHA1 = "PBKDF2WithHmacSHA1"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    private val random = SecureRandom()

    fun hash(passwordChars: CharArray): HashedPassword {
        val salt = ByteArray(SALT_BYTES)
        random.nextBytes(salt)
        val algorithm = resolveSupportedAlgorithm()
        val derived = derive(passwordChars, salt, algorithm)
        return HashedPassword(
            hashBase64 = Base64.encodeToString(derived, Base64.NO_WRAP),
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            algorithm = algorithm
        )
    }

    fun verify(
        passwordChars: CharArray,
        expectedHashBase64: String,
        saltBase64: String,
        algorithm: String
    ): Boolean {
        return runCatching {
            val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            val actual = derive(passwordChars, salt, algorithm)
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }

    private fun resolveSupportedAlgorithm(): String {
        return try {
            SecretKeyFactory.getInstance(ALG_SHA256)
            ALG_SHA256
        } catch (_: NoSuchAlgorithmException) {
            ALG_SHA1
        }
    }

    private fun derive(passwordChars: CharArray, salt: ByteArray, algorithm: String): ByteArray {
        val spec = PBEKeySpec(passwordChars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(algorithm)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
