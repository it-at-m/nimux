package de.muenchen.appcenter.nimux.util.recognition

import kotlin.math.sqrt

/**
 * Immutable, flattened embedding snapshot for a tenant. Matching scans contiguous floats with
 * squared Euclidean distance and computes a square root only once for the winning candidate.
 */
class FaceEmbeddingIndex private constructor(
    private val flattenedEmbeddings: FloatArray,
    private val embeddingDimension: Int,
    private val ownerUserIds: Array<String>,
) {
    val embeddingCount: Int get() = ownerUserIds.size

    data class Match(
        val userId: String,
        val squaredDistance: Float,
        val distance: Float,
    )

    fun findNearest(query: FloatArray): Match? {
        val dimension = embeddingDimension
        if (dimension <= 0 || query.size != dimension || ownerUserIds.isEmpty()) return null

        var bestSquared = Float.MAX_VALUE
        var bestIndex = -1
        val candidateCount = ownerUserIds.size
        var candidate = 0
        while (candidate < candidateCount) {
            val offset = candidate * dimension
            var sum = 0f
            var i = 0
            while (i < dimension) {
                val diff = query[i] - flattenedEmbeddings[offset + i]
                sum += diff * diff
                if (sum >= bestSquared) break
                i++
            }
            if (i == dimension && sum < bestSquared) {
                bestSquared = sum
                bestIndex = candidate
            }
            candidate++
        }
        if (bestIndex < 0) return null
        return Match(
            userId = ownerUserIds[bestIndex],
            squaredDistance = bestSquared,
            distance = sqrt(bestSquared),
        )
    }

    companion object {
        private val EMPTY = FaceEmbeddingIndex(FloatArray(0), 0, emptyArray())

        @JvmStatic
        fun empty(): FaceEmbeddingIndex = EMPTY

        @JvmStatic
        fun build(embeddingsByUser: Map<String, Array<FloatArray>>): FaceEmbeddingIndex {
            var dimension = 0
            outer@ for (embeddings in embeddingsByUser.values) {
                for (embedding in embeddings) {
                    if (embedding != null && embedding.isNotEmpty()) {
                        dimension = embedding.size
                        break@outer
                    }
                }
            }
            if (dimension == 0) return EMPTY

            var count = 0
            for (embeddings in embeddingsByUser.values) {
                for (embedding in embeddings) {
                    if (embedding != null && embedding.size == dimension) count++
                }
            }
            if (count == 0) return EMPTY

            val flattened = FloatArray(count * dimension)
            val owners = Array(count) { "" }
            var index = 0
            for ((userId, embeddings) in embeddingsByUser) {
                for (embedding in embeddings) {
                    if (embedding == null || embedding.size != dimension) continue
                    System.arraycopy(embedding, 0, flattened, index * dimension, dimension)
                    owners[index] = userId
                    index++
                }
            }
            return FaceEmbeddingIndex(flattened, dimension, owners)
        }
    }
}
