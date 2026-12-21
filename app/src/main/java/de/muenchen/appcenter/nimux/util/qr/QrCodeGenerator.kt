package de.muenchen.appcenter.nimux.util.qr

/**
 * Minimal QR Code Model 2 encoder for a single 8-bit byte-mode segment at error
 * correction level M. Based on the ISO/IEC 18004 specification and Project
 * Nayuki's QR Code generator (MIT License).
 */
class QrCode(
    val version: Int,
    val size: Int,
    private val modules: Array<BooleanArray>,
) {
    fun isDark(row: Int, column: Int): Boolean = modules[row][column]
}

object QrCodeGenerator {
    private const val ECC_FORMAT_BITS_MEDIUM = 0
    private const val MIN_VERSION = 1
    private const val MAX_VERSION = 40
    private const val PENALTY_N1 = 3
    private const val PENALTY_N2 = 3
    private const val PENALTY_N3 = 40
    private const val PENALTY_N4 = 10

    // Error correction codewords per block for level M, indexed by version.
    private val eccCodewordsPerBlockMedium = intArrayOf(
        -1, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28,
        26, 26, 26, 26, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28, 28,
        28, 28, 28, 28, 28,
    )

    // Number of error correction blocks for level M, indexed by version.
    private val numErrorCorrectionBlocksMedium = intArrayOf(
        -1, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16, 17,
        17, 18, 20, 21, 23, 25, 26, 28, 29, 31, 33, 35, 37, 38, 40, 43, 45, 47, 49,
    )

    fun encode(text: String): QrCode {
        val data = text.toByteArray(Charsets.UTF_8)
        val version = chooseVersion(data.size)
        val capacityBits = getNumDataCodewords(version) * 8
        val bits = BitBuffer()
        bits.appendBits(0b0100, 4)
        bits.appendBits(data.size, if (version <= 9) 8 else 16)
        for (byte in data) {
            bits.appendBits(byte.toInt() and 0xFF, 8)
        }
        val terminatorLength = minOf(4, capacityBits - bits.length)
        bits.appendBits(0, terminatorLength)
        bits.appendBits(0, (8 - bits.length % 8) % 8)
        var padByte = 0xEC
        while (bits.length < capacityBits) {
            bits.appendBits(padByte, 8)
            padByte = padByte xor (0xEC xor 0x11)
        }
        val dataCodewords = bits.toByteArray()
        check(dataCodewords.size == getNumDataCodewords(version))
        val allCodewords = addEccAndInterleave(dataCodewords, version)
        return buildMatrix(version, allCodewords)
    }

    private fun chooseVersion(byteCount: Int): Int {
        for (version in MIN_VERSION..MAX_VERSION) {
            val countBits = if (version <= 9) 8 else 16
            val requiredBits = 4 + countBits + byteCount * 8
            if (requiredBits <= getNumDataCodewords(version) * 8) return version
        }
        throw IllegalArgumentException("QR payload too long")
    }

    fun getNumRawDataModules(version: Int): Int {
        var result = (16 * version + 128) * version + 64
        if (version >= 2) {
            val numAlign = version / 7 + 2
            result -= (25 * numAlign - 10) * numAlign - 55
            if (version >= 7) result -= 36
        }
        return result
    }

    private fun getNumDataCodewords(version: Int): Int {
        return getNumRawDataModules(version) / 8 -
            eccCodewordsPerBlockMedium[version] * numErrorCorrectionBlocksMedium[version]
    }

    private fun addEccAndInterleave(data: ByteArray, version: Int): ByteArray {
        val numBlocks = numErrorCorrectionBlocksMedium[version]
        val blockEccLen = eccCodewordsPerBlockMedium[version]
        val rawCodewords = getNumRawDataModules(version) / 8
        val numShortBlocks = numBlocks - rawCodewords % numBlocks
        val shortBlockLen = rawCodewords / numBlocks
        val shortDataLen = shortBlockLen - blockEccLen
        val rsDivisor = reedSolomonComputeDivisor(blockEccLen)
        val blocks = ArrayList<ByteArray>(numBlocks)
        var dataOffset = 0
        for (i in 0 until numBlocks) {
            val dataLen = shortDataLen + if (i < numShortBlocks) 0 else 1
            val blockData = data.copyOfRange(dataOffset, dataOffset + dataLen)
            dataOffset += dataLen
            val ecc = reedSolomonComputeRemainder(blockData, rsDivisor)
            val block = ByteArray(shortBlockLen + 1)
            System.arraycopy(blockData, 0, block, 0, blockData.size)
            System.arraycopy(ecc, 0, block, block.size - blockEccLen, blockEccLen)
            blocks.add(block)
        }
        val result = ByteArray(rawCodewords)
        var k = 0
        for (i in 0 until shortBlockLen + 1) {
            for (j in 0 until numBlocks) {
                if (i != shortDataLen || j >= numShortBlocks) {
                    result[k] = blocks[j][i]
                    k++
                }
            }
        }
        check(k == rawCodewords)
        return result
    }

    private fun reedSolomonComputeDivisor(degree: Int): ByteArray {
        val result = ByteArray(degree)
        result[degree - 1] = 1
        var root = 1
        for (i in 0 until degree) {
            for (j in 0 until result.size) {
                result[j] = reedSolomonMultiply(result[j].toInt() and 0xFF, root).toByte()
                if (j + 1 < result.size) {
                    result[j] = (result[j].toInt() xor result[j + 1].toInt()).toByte()
                }
            }
            root = reedSolomonMultiply(root, 0x02)
        }
        return result
    }

    private fun reedSolomonComputeRemainder(data: ByteArray, divisor: ByteArray): ByteArray {
        val result = ByteArray(divisor.size)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor (result[0].toInt() and 0xFF)
            System.arraycopy(result, 1, result, 0, result.size - 1)
            result[result.size - 1] = 0
            for (i in result.indices) {
                result[i] = (result[i].toInt() xor reedSolomonMultiply(divisor[i].toInt() and 0xFF, factor)).toByte()
            }
        }
        return result
    }

    private fun reedSolomonMultiply(x: Int, y: Int): Int {
        var z = 0
        for (i in 7 downTo 0) {
            z = (z shl 1) xor ((z ushr 7) * 0x11D)
            z = z xor (((y ushr i) and 1) * x)
        }
        return z
    }

    private class BitBuffer {
        private val bits = ArrayList<Boolean>()

        val length: Int
            get() = bits.size

        fun appendBits(value: Int, length: Int) {
            for (i in length - 1 downTo 0) {
                bits.add(((value ushr i) and 1) != 0)
            }
        }

        fun toByteArray(): ByteArray {
            check(bits.size % 8 == 0)
            val result = ByteArray(bits.size / 8)
            for (i in bits.indices) {
                if (bits[i]) {
                    result[i ushr 3] = (result[i ushr 3].toInt() or (1 shl (7 - (i and 7)))).toByte()
                }
            }
            return result
        }
    }

    private fun buildMatrix(version: Int, codewords: ByteArray): QrCode {
        val size = version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        fun setFunctionModule(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                modules[y][x] = dark
                isFunction[y][x] = true
            }
        }

        fun drawFinderPattern(cx: Int, cy: Int) {
            for (dy in -4..4) {
                for (dx in -4..4) {
                    val distance = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    setFunctionModule(cx + dx, cy + dy, distance != 2 && distance != 4)
                }
            }
        }

        fun drawAlignmentPattern(cx: Int, cy: Int) {
            for (dy in -2..2) {
                for (dx in -2..2) {
                    val distance = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    setFunctionModule(cx + dx, cy + dy, distance != 1)
                }
            }
        }

        // Timing patterns
        for (i in 0 until size) {
            setFunctionModule(6, i, i % 2 == 0)
            setFunctionModule(i, 6, i % 2 == 0)
        }

        // Finder patterns with separators
        drawFinderPattern(3, 3)
        drawFinderPattern(size - 4, 3)
        drawFinderPattern(3, size - 4)

        // Alignment patterns
        val alignPositions = alignmentPatternPositions(version)
        for (i in alignPositions.indices) {
            for (j in alignPositions.indices) {
                val isFinderCorner = (i == 0 && j == 0) ||
                    (i == 0 && j == alignPositions.size - 1) ||
                    (i == alignPositions.size - 1 && j == 0)
                if (!isFinderCorner) {
                    drawAlignmentPattern(alignPositions[i], alignPositions[j])
                }
            }
        }

        // Reserve format bits with a dummy mask, then draw version bits
        drawFormatBits(modules, isFunction, size, 0)
        if (version >= 7) drawVersionBits(modules, isFunction, size, version)

        // Place data bits in zigzag pattern
        var bitIndex = 0
        val dataBitCount = codewords.size * 8
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                for (j in 0..1) {
                    val x = right - j
                    val upward = ((right + 1) and 2) == 0
                    val y = if (upward) size - 1 - vert else vert
                    if (!isFunction[y][x] && bitIndex < dataBitCount) {
                        val byte = codewords[bitIndex ushr 3].toInt()
                        modules[y][x] = ((byte ushr (7 - (bitIndex and 7))) and 1) != 0
                        bitIndex++
                    }
                }
            }
            right -= 2
        }

        // Apply the lowest-penalty mask
        var bestMask = 0
        var minPenalty = Int.MAX_VALUE
        for (mask in 0..7) {
            applyMask(modules, isFunction, size, mask)
            drawFormatBits(modules, isFunction, size, mask)
            val penalty = getPenaltyScore(modules, size)
            if (penalty < minPenalty) {
                minPenalty = penalty
                bestMask = mask
            }
            applyMask(modules, isFunction, size, mask)
        }
        applyMask(modules, isFunction, size, bestMask)
        drawFormatBits(modules, isFunction, size, bestMask)
        return QrCode(version, size, modules)
    }

    private fun alignmentPatternPositions(version: Int): IntArray {
        if (version == 1) return IntArray(0)
        val numAlign = version / 7 + 2
        val step = if (version == 32) {
            26
        } else {
            (version * 4 + numAlign * 2 + 1) / (numAlign * 2 - 2) * 2
        }
        val size = version * 4 + 17
        val result = IntArray(numAlign)
        result[0] = 6
        result[numAlign - 1] = size - 7
        for (i in numAlign - 2 downTo 1) {
            result[i] = result[numAlign - 1] - (numAlign - 1 - i) * step
        }
        return result
    }

    private fun drawFormatBits(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        size: Int,
        mask: Int,
    ) {
        val data = (ECC_FORMAT_BITS_MEDIUM shl 3) or mask
        var rem = data
        for (i in 0 until 10) {
            rem = (rem shl 1) xor ((rem ushr 9) * 0x537)
        }
        val bits = ((data shl 10) or rem) xor 0x5412
        fun draw(x: Int, y: Int, dark: Boolean) {
            if (x in 0 until size && y in 0 until size) {
                modules[y][x] = dark
                isFunction[y][x] = true
            }
        }
        fun bit(index: Int): Boolean = ((bits ushr index) and 1) != 0
        for (i in 0..5) draw(8, i, bit(i))
        draw(8, 7, bit(6))
        draw(8, 8, bit(7))
        draw(7, 8, bit(8))
        for (i in 9..14) draw(14 - i, 8, bit(i))
        for (i in 0..7) draw(size - 1 - i, 8, bit(i))
        for (i in 8..14) draw(8, size - 15 + i, bit(i))
        draw(8, size - 8, true)
    }

    private fun drawVersionBits(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        size: Int,
        version: Int,
    ) {
        var rem = version
        for (i in 0 until 12) {
            rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25)
        }
        val bits = (version shl 12) or rem
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) != 0
            val a = size - 11 + i % 3
            val b = i / 3
            if (a in 0 until size && b in 0 until size) {
                modules[b][a] = dark
                isFunction[b][a] = true
                modules[a][b] = dark
                isFunction[a][b] = true
            }
        }
    }

    private fun applyMask(
        modules: Array<BooleanArray>,
        isFunction: Array<BooleanArray>,
        size: Int,
        mask: Int,
    ) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (isFunction[y][x]) continue
                val invert = when (mask) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> (x / 3 + y / 2) % 2 == 0
                    5 -> x * y % 2 + x * y % 3 == 0
                    6 -> (x * y % 2 + x * y % 3) % 2 == 0
                    7 -> ((x + y) % 2 + x * y % 3) % 2 == 0
                    else -> throw IllegalArgumentException("Invalid mask")
                }
                if (invert) modules[y][x] = !modules[y][x]
            }
        }
    }

    private fun getPenaltyScore(modules: Array<BooleanArray>, size: Int): Int {
        var result = 0
        // Horizontal and vertical run penalties
        for (y in 0 until size) {
            var runColor = false
            var runLength = 0
            for (x in 0 until size) {
                if (modules[y][x] == runColor) {
                    runLength++
                } else {
                    if (runLength >= 5) result += PENALTY_N1 + (runLength - 5)
                    runColor = modules[y][x]
                    runLength = 1
                }
            }
            if (runLength >= 5) result += PENALTY_N1 + (runLength - 5)
        }
        for (x in 0 until size) {
            var runColor = false
            var runLength = 0
            for (y in 0 until size) {
                if (modules[y][x] == runColor) {
                    runLength++
                } else {
                    if (runLength >= 5) result += PENALTY_N1 + (runLength - 5)
                    runColor = modules[y][x]
                    runLength = 1
                }
            }
            if (runLength >= 5) result += PENALTY_N1 + (runLength - 5)
        }
        // 2x2 blocks
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val color = modules[y][x]
                if (color == modules[y][x + 1] && color == modules[y + 1][x] && color == modules[y + 1][x + 1]) {
                    result += PENALTY_N2
                }
            }
        }
        // Finder-like patterns
        val patternA = "10111010000"
        val patternB = "00001011101"
        for (y in 0 until size) {
            val row = buildString(size) { for (x in 0 until size) append(if (modules[y][x]) '1' else '0') }
            result += countOccurrences(row, patternA) * PENALTY_N3
            result += countOccurrences(row, patternB) * PENALTY_N3
        }
        for (x in 0 until size) {
            val col = buildString(size) { for (y in 0 until size) append(if (modules[y][x]) '1' else '0') }
            result += countOccurrences(col, patternA) * PENALTY_N3
            result += countOccurrences(col, patternB) * PENALTY_N3
        }
        // Balance
        var dark = 0
        for (y in 0 until size) {
            for (x in 0 until size) {
                if (modules[y][x]) dark++
            }
        }
        val total = size * size
        val k = (kotlin.math.abs(dark * 20 - total * 10) + total - 1) / total - 1
        result += k * PENALTY_N4
        return result
    }

    private fun countOccurrences(text: String, pattern: String): Int {
        var count = 0
        var index = text.indexOf(pattern)
        while (index >= 0) {
            count++
            index = text.indexOf(pattern, index + 1)
        }
        return count
    }
}
