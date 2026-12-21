package de.muenchen.appcenter.nimux.util

import de.muenchen.appcenter.nimux.util.qr.QrCode
import de.muenchen.appcenter.nimux.util.qr.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeGeneratorTest {

    @Test
    fun choosesVersionByPayloadLength() {
        val tiny = QrCodeGenerator.encode("a")
        assertEquals(1, tiny.version)
        assertEquals(21, tiny.size)

        val url = QrCodeGenerator.encode("https://example.com/pay")
        assertEquals(2, url.version)
        assertEquals(25, url.size)

        val longerUrl = QrCodeGenerator.encode("https://example.com/kiosk/pay")
        assertEquals(3, longerUrl.version)
        assertEquals(29, longerUrl.size)

        val longUrl = QrCodeGenerator.encode("https://example.com/" + "a".repeat(500))
        assertTrue(longUrl.version > 2)
        assertEquals(longUrl.version * 4 + 17, longUrl.size)
    }

    @Test
    fun rejectsPayloadBeyondVersion40Capacity() {
        var threw = false
        try {
            QrCodeGenerator.encode("a".repeat(3000))
        } catch (e: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun drawsFinderTimingAlignmentAndFormatStructure() {
        val code = QrCodeGenerator.encode("https://example.com/pay")
        // Finder patterns in all three corners
        for ((row, col) in listOf(0 to 0, 0 to code.size - 7, code.size - 7 to 0)) {
            for (dy in 0 until 7) {
                for (dx in 0 until 7) {
                    val distance = maxOf(kotlin.math.abs(dx - 3), kotlin.math.abs(dy - 3))
                    assertEquals(distance != 2, code.isDark(row + dy, col + dx))
                }
            }
        }
        // Timing patterns
        for (i in 8 until code.size - 8) {
            assertEquals(i % 2 == 0, code.isDark(6, i))
            assertEquals(i % 2 == 0, code.isDark(i, 6))
        }
        // Version 2 alignment pattern at (18, 18)
        assertTrue(code.isDark(18, 18))
        assertFalse(code.isDark(17, 18))
        assertTrue(code.isDark(16, 18))
        // Dark module is always set
        assertTrue(code.isDark(code.size - 8, 8))
        // Both copies of format info must match
        val firstCopy = BooleanArray(15)
        for (i in 0..5) firstCopy[i] = code.isDark(i, 8)
        firstCopy[6] = code.isDark(7, 8)
        firstCopy[7] = code.isDark(8, 8)
        firstCopy[8] = code.isDark(8, 7)
        for (i in 9..14) firstCopy[i] = code.isDark(8, 14 - i)
        val secondCopy = BooleanArray(15)
        for (i in 0..7) secondCopy[i] = code.isDark(8, code.size - 1 - i)
        for (i in 8..14) secondCopy[i] = code.isDark(code.size - 15 + i, 8)
        assertTrue(firstCopy.contentEquals(secondCopy))
        // A QR code should not be an empty single-color matrix
        assertTrue(countDark(code) in 1 until code.size * code.size)
    }

    @Test
    fun versionSevenIncludesVersionInformation() {
        val code = QrCodeGenerator.encode("https://example.com/" + "a".repeat(120))
        assertTrue(code.version >= 7)
        // Version information is present in both copies; compare 3x6 blocks.
        for (i in 0 until 18) {
            val a = code.size - 11 + i % 3
            val b = i / 3
            assertEquals(code.isDark(b, a), code.isDark(a, b))
        }
    }

    private fun countDark(code: QrCode): Int {
        var count = 0
        for (row in 0 until code.size) {
            for (column in 0 until code.size) {
                if (code.isDark(row, column)) count++
            }
        }
        return count
    }
}
