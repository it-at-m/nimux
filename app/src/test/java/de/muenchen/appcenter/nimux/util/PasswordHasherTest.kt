package de.muenchen.appcenter.nimux.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    @Test
    fun hashedPasswordVerifiesOnlyMatchingSecret() {
        val hash = PasswordHasher.hash("secret", iterations = 1000)
        assertTrue(PasswordHasher.isHashed(hash))
        assertTrue(PasswordHasher.verify("secret", hash))
        assertFalse(PasswordHasher.verify("wrong", hash))
        assertFalse(PasswordHasher.verify(null, hash))
        assertFalse(PasswordHasher.verify("secret", null))
        assertFalse(PasswordHasher.verify("secret", ""))
    }

    @Test
    fun hashesUseUniqueSalts() {
        val first = PasswordHasher.hash("1234", iterations = 1000)
        val second = PasswordHasher.hash("1234", iterations = 1000)
        assertNotEquals(first, second)
        assertTrue(PasswordHasher.verify("1234", first))
        assertTrue(PasswordHasher.verify("1234", second))
    }

    @Test
    fun malformedHashesAreRejectedWithoutThrowing() {
        listOf(
            "pbkdf2_sha256\$notanumber\$c2FsdA\$aGFzaA",
            "pbkdf2_sha256\$1000\$***\$aGFzaA",
            "pbkdf2_sha256\$1000\$c2FsdA\$***",
            "pbkdf2_sha256\$1000\$c2FsdA",
        ).forEach { assertFalse(PasswordHasher.verify("secret", it)) }
    }

    @Test
    fun outOfRangeIterationCountsAreRejected() {
        val salt = "c2FsdA"
        val hash = "aGFzaA"
        listOf(
            "pbkdf2_sha256\$0\$$salt\$$hash",
            "pbkdf2_sha256\$-1\$$salt\$$hash",
            "pbkdf2_sha256\$1000001\$$salt\$$hash",
        ).forEach { assertFalse(PasswordHasher.verify("secret", it)) }
    }

    @Test
    fun legacyMd5PinHashesStillVerify() {
        val legacy = md5("1234")
        assertFalse(PasswordHasher.isHashed(legacy))
        assertTrue(PasswordHasher.verify("1234", legacy))
        assertFalse(PasswordHasher.verify("0000", legacy))
    }
}
