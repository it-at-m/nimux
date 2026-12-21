package de.muenchen.appcenter.nimux.util

import java.net.URI
import java.net.URISyntaxException

enum class TopUpUrlError {
    BLANK,
    TOO_LONG,
    CONTROL_CHARACTERS,
    INVALID_SYNTAX,
    UNSUPPORTED_SCHEME,
    CREDENTIALS,
    MISSING_HOST,
}

object TopUpUrlValidator {
    const val MAX_LENGTH = 2048
    private const val HTTPS_PREFIX = "https://"
    private val forbiddenSchemePrefix = Regex("^(javascript|intent|file):", RegexOption.IGNORE_CASE)

    fun validate(raw: String): TopUpUrlError? {
        if (raw.isBlank()) return TopUpUrlError.BLANK
        if (raw.length > MAX_LENGTH) return TopUpUrlError.TOO_LONG
        if (raw.any { it.code < 0x20 || it.code == 0x7F }) return TopUpUrlError.CONTROL_CHARACTERS
        if (raw.any { it.isWhitespace() }) return TopUpUrlError.INVALID_SYNTAX
        if (forbiddenSchemePrefix.containsMatchIn(raw)) return TopUpUrlError.UNSUPPORTED_SCHEME

        val uri = try {
            URI(raw)
        } catch (e: URISyntaxException) {
            return TopUpUrlError.INVALID_SYNTAX
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return TopUpUrlError.UNSUPPORTED_SCHEME
        if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) {
            return TopUpUrlError.CREDENTIALS
        }
        if (uri.isAbsolute && uri.rawAuthority.isNullOrEmpty()) return TopUpUrlError.MISSING_HOST
        val host = uri.host
        if (host.isNullOrEmpty()) return TopUpUrlError.MISSING_HOST
        if (uri.port == 0 || uri.port > 65535 || uri.port < -1) return TopUpUrlError.INVALID_SYNTAX
        return null
    }

    fun isValid(raw: String): Boolean = validate(raw) == null

    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith(HTTPS_PREFIX, ignoreCase = true)) {
            HTTPS_PREFIX + trimmed.substring(HTTPS_PREFIX.length)
        } else {
            trimmed
        }
    }
}
