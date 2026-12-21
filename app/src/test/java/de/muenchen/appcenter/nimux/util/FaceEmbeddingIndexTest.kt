package de.muenchen.appcenter.nimux.util

import de.muenchen.appcenter.nimux.util.recognition.FaceEmbeddingIndex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceEmbeddingIndexTest {

    @Test
    fun findsNearestAcrossMultipleUsersAndEmbeddings() {
        val aliceFirst = floatArrayOf(1f, 0f, 0f)
        val aliceSecond = floatArrayOf(0.9f, 0.1f, 0f)
        val bob = floatArrayOf(0f, 1f, 0f)
        val index = FaceEmbeddingIndex.build(
            mapOf(
                "alice" to arrayOf(aliceFirst, aliceSecond),
                "bob" to arrayOf(bob),
            )
        )
        assertEquals(3, index.embeddingCount)

        val aliceMatch = index.findNearest(floatArrayOf(0.8f, 0.2f, 0f))!!
        assertEquals("alice", aliceMatch.userId)
        assertEquals(0.02f, aliceMatch.squaredDistance, 0.0001f)
        assertEquals(kotlin.math.sqrt(0.02f), aliceMatch.distance, 0.0001f)

        val bobMatch = index.findNearest(floatArrayOf(0f, 2f, 0f))!!
        assertEquals("bob", bobMatch.userId)
        assertEquals(1f, bobMatch.squaredDistance, 0.0001f)
        assertEquals(1f, bobMatch.distance, 0.0001f)
    }

    @Test
    fun ignoresInvalidMismatchedAndEmptyEmbeddings() {
        val index = FaceEmbeddingIndex.build(
            mapOf(
                "valid" to arrayOf(floatArrayOf(1f, 2f, 3f)),
                "wrong-size" to arrayOf(floatArrayOf(1f, 2f)),
                "empty" to emptyArray(),
            )
        )
        assertEquals(1, index.embeddingCount)
        assertEquals("valid", index.findNearest(floatArrayOf(1f, 2f, 3f))!!.userId)
        assertNull(index.findNearest(floatArrayOf(1f, 2f)))
        assertNull(index.findNearest(floatArrayOf(1f, 2f, 3f, 4f)))
    }

    @Test
    fun emptyIndexReturnsNoMatch() {
        val empty = FaceEmbeddingIndex.empty()
        assertEquals(0, empty.embeddingCount)
        assertNull(empty.findNearest(floatArrayOf(1f, 0f)))
        assertTrue(empty.findNearest(floatArrayOf(1f, 0f)) == null)
        val builtEmpty = FaceEmbeddingIndex.build(
            mapOf("user" to arrayOf(floatArrayOf()))
        )
        assertEquals(0, builtEmpty.embeddingCount)
    }
}
