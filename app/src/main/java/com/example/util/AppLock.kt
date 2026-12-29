package com.example.util

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN storage for App Lock and the hidden-apps vault.
 *
 * New hashes use salted PBKDF2-HMAC-SHA256 in the format
 * `v2:<iterations>:<salt-hex>:<hash-hex>`. Legacy unsalted SHA-256 hashes
 * are still accepted by [pinMatches] so existing users are not locked out;
 * callers should replace them with [hashPin] after a successful verify when
 * [needsUpgrade] returns true. The plaintext PIN is never stored.
 */
object AppLock {

    private const val PREFIX = "v2"
    private const val ITERATIONS = 120_000
    private const val MIN_ACCEPTED_ITERATIONS = 10_000
    private const val MAX_ACCEPTED_ITERATIONS = 500_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256

    /** A PIN is 4-6 digits, nothing else. */
    fun isValidPin(pin: String): Boolean =
        pin.length in 4..6 && pin.all { it.isDigit() }

    /** Creates a new salted slow hash for [pin]. */
    fun hashPin(pin: String): String {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val hash = pbkdf2(pin, salt, ITERATIONS)
        return "$PREFIX:$ITERATIONS:${salt.toHex()}:${hash.toHex()}"
    }

    /** True when [storedHash] is a legacy hash that should be replaced. */
    fun needsUpgrade(storedHash: String): Boolean =
        storedHash.isNotEmpty() && !storedHash.startsWith("$PREFIX:")

    /** True when the typed PIN matches a new or legacy stored hash. */
    fun pinMatches(pin: String, storedHash: String): Boolean {
        if (pin.isEmpty() || storedHash.isEmpty()) return false
        return try {
            if (storedHash.startsWith("$PREFIX:")) {
                val parts = storedHash.split(":")
                if (parts.size != 4) return false
                val iterations = parts[1].toIntOrNull() ?: return false
                if (iterations !in MIN_ACCEPTED_ITERATIONS..MAX_ACCEPTED_ITERATIONS) return false
                val salt = parts[2].hexToBytesOrNull() ?: return false
                val expected = parts[3].hexToBytesOrNull() ?: return false
                if (salt.isEmpty() || expected.isEmpty()) return false
                MessageDigest.isEqual(pbkdf2(pin, salt, iterations), expected)
            } else {
                // Legacy format: unsalted SHA-256 hex.
                val digest = MessageDigest.getInstance("SHA-256")
                    .digest(pin.toByteArray(Charsets.UTF_8))
                MessageDigest.isEqual(digest, storedHash.hexToBytesOrNull() ?: return false)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun pbkdf2(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0 || any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) {
            return null
        }
        return ByteArray(length / 2) { index ->
            substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}
