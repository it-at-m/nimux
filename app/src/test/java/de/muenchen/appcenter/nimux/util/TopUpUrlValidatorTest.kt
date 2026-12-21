package de.muenchen.appcenter.nimux.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopUpUrlValidatorTest {

    @Test
    fun acceptsStaticHttpsLinks() {
        assertNull(TopUpUrlValidator.validate("https://pay.example.com/kiosk"))
        assertNull(TopUpUrlValidator.validate("https://pay.example.com:8443/path?x=1#top"))
        assertTrue(TopUpUrlValidator.isValid("https://example.org/pay/123"))
    }

    @Test
    fun rejectsNonHttpsAndDangerousSchemes() {
        assertEquals(TopUpUrlError.UNSUPPORTED_SCHEME, TopUpUrlValidator.validate("http://example.com/pay"))
        assertEquals(TopUpUrlError.UNSUPPORTED_SCHEME, TopUpUrlValidator.validate("javascript:alert(1)"))
        assertEquals(TopUpUrlError.UNSUPPORTED_SCHEME, TopUpUrlValidator.validate("intent://pay"))
        assertEquals(TopUpUrlError.UNSUPPORTED_SCHEME, TopUpUrlValidator.validate("file:///sdcard/pay"))
        assertEquals(TopUpUrlError.UNSUPPORTED_SCHEME, TopUpUrlValidator.validate("paypal.me/example"))
    }

    @Test
    fun rejectsEmbeddedCredentials() {
        assertEquals(
            TopUpUrlError.CREDENTIALS,
            TopUpUrlValidator.validate("https://user:secret@example.com/pay"),
        )
        assertEquals(
            TopUpUrlError.CREDENTIALS,
            TopUpUrlValidator.validate("https://user@example.com/pay"),
        )
    }

    @Test
    fun rejectsControlCharactersWhitespaceAndInvalidSyntax() {
        assertEquals(TopUpUrlError.BLANK, TopUpUrlValidator.validate("   "))
        assertEquals(TopUpUrlError.CONTROL_CHARACTERS, TopUpUrlValidator.validate("https://example.com/\u0007pay"))
        assertEquals(TopUpUrlError.INVALID_SYNTAX, TopUpUrlValidator.validate("https://example.com/pay page"))
        assertEquals(TopUpUrlError.INVALID_SYNTAX, TopUpUrlValidator.validate("https://exa mple.com"))
        assertEquals(TopUpUrlError.INVALID_SYNTAX, TopUpUrlValidator.validate("https://example.com:99999"))
        assertEquals(TopUpUrlError.MISSING_HOST, TopUpUrlValidator.validate("https:///path"))
        assertEquals(TopUpUrlError.TOO_LONG, TopUpUrlValidator.validate("https://example.com/" + "a".repeat(2100)))
    }

    @Test
    fun normalizesHttpsSchemeCase() {
        assertEquals("https://example.com/pay", TopUpUrlValidator.normalize("  HTTPS://example.com/pay "))
        assertTrue(TopUpUrlValidator.isValid(TopUpUrlValidator.normalize("HTTPS://example.com/pay")))
        assertFalse(TopUpUrlValidator.isValid("https://user@example.com"))
    }
}
