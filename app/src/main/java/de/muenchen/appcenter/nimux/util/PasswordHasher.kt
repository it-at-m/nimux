package de.muenchen.appcenter.nimux.util

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Hashes secrets with PBKDF2-HMAC-SHA256 and verifies legacy MD5 PIN hashes for backward
 * compatibility. Legacy plaintext admin passwords are verified by OtherDataSource and migrated
 * on first successful verification; legacy PINs are upgraded when a user changes their PIN.
 */
object PasswordHasher {

    private const val PREFIX = "pbkdf2_sha256"
    private const val DEFAULT_ITERATIONS = 120_000
    private const val MIN_ITERATIONS = 1_000
    private const val MAX_ITERATIONS = 1_000_000
    private const val SALT_BYTES = 16
    private const val KEY_LENGTH_BITS = 256

    fun hash(secret: String, iterations: Int = DEFAULT_ITERATIONS): String {
        require(iterations in MIN_ITERATIONS..MAX_ITERATIONS) {
            "iterations must be between $MIN_ITERATIONS and $MAX_ITERATIONS"
        }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = derive(secret, salt, iterations)
        val encoder = Base64.getEncoder().withoutPadding()
        return "$PREFIX$$iterations$${encoder.encodeToString(salt)}$${encoder.encodeToString(derived)}"
    }

    fun verify(secret: String?, stored: String?): Boolean {
        if (secret == null || stored.isNullOrEmpty()) {
            return false
        }
        val parts = stored.split('$')
        if (parts.size == 4 && parts[0] == PREFIX) {
            val iterations = parts[1].toIntOrNull() ?: return false
            if (iterations !in MIN_ITERATIONS..MAX_ITERATIONS) {
                return false
            }
            val salt = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
            val expected = runCatching { Base64.getDecoder().decode(parts[3]) }.getOrNull()
                ?: return false
            val actual = derive(secret, salt, iterations)
            return MessageDigest.isEqual(expected, actual)
        }
        return MessageDigest.isEqual(
            stored.toByteArray(Charsets.UTF_8),
            md5(secret).toByteArray(Charsets.UTF_8)
        )
    }

    fun isHashed(stored: String?): Boolean {
        return stored?.startsWith("$PREFIX$") == true
    }

    private fun derive(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
