package com.example.shotbrain.domain.search

data class ScoredHit(
    val screenshotId: Long,
    val score: Float,
)

/**
 * Reciprocal Rank Fusion (RRF) combining exact/prefix FTS5 matches with
 * on-device semantic cosine-similarity hits.
 */
object HybridRanker {

    private const val RRF_K = 60f
    private const val FTS_WEIGHT = 1.45f
    private const val SEMANTIC_WEIGHT = 1.0f
    const val DEFAULT_MIN_COSINE = 0.48f

    fun fuse(
        ftsRankedIds: List<Long>,
        semanticHits: List<ScoredHit>,
        minCosine: Float = DEFAULT_MIN_COSINE,
    ): List<Long> {
        val scores = LinkedHashMap<Long, Float>()

        ftsRankedIds.forEachIndexed { idx, id ->
            val contribution = FTS_WEIGHT / (RRF_K + idx + 1)
            scores[id] = (scores[id] ?: 0f) + contribution
        }

        val filteredSemantic = semanticHits
            .filter { it.score >= minCosine }
            .sortedByDescending { it.score }

        filteredSemantic.forEachIndexed { idx, hit ->
            val contribution = SEMANTIC_WEIGHT / (RRF_K + idx + 1)
            scores[hit.screenshotId] = (scores[hit.screenshotId] ?: 0f) + contribution
        }

        return scores.entries
            .sortedByDescending { it.value }
            .map { it.key }
    }
}
