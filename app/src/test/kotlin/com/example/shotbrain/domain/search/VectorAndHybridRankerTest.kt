package com.example.shotbrain.domain.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VectorAndHybridRankerTest {

    @Test
    fun vectorCodecRoundTripsAndComputesCosine() {
        val a = VectorCodec.l2Normalize(floatArrayOf(3f, 4f, 0f))
        val b = VectorCodec.l2Normalize(floatArrayOf(0f, 0f, 5f))

        val decoded = VectorCodec.decode(VectorCodec.encode(a))
        assertEquals(3, decoded.size)
        assertEquals(0.6f, decoded[0], 0.0001f)
        assertEquals(0.8f, decoded[1], 0.0001f)

        assertEquals(1.0f, VectorCodec.cosineSimilarity(a, decoded), 0.0001f)
        assertEquals(0.0f, VectorCodec.cosineSimilarity(a, b), 0.0001f)
    }

    @Test
    fun hybridRankerBoostsDualHitsAndFiltersLowCosineNoise() {
        val fts = listOf(10L, 20L)
        val semantic = listOf(
            ScoredHit(20L, 0.89f), // In both FTS and top semantic -> should win #1!
            ScoredHit(30L, 0.78f), // Semantic-only strong hit -> included
            ScoredHit(40L, 0.21f), // Below minCosine threshold -> dropped
        )

        val fused = HybridRanker.fuse(
            ftsRankedIds = fts,
            semanticHits = semantic,
            minCosine = 0.48f,
        )

        assertEquals(listOf(20L, 10L, 30L), fused)
        assertTrue(40L !in fused)
    }
}
