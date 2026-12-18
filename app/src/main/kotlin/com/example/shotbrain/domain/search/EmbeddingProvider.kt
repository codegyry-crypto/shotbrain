package com.example.shotbrain.domain.search

/**
 * Extension hook for Stage 3 on-device semantic search (ONNX Runtime / LiteRT).
 * Intentionally unimplemented in MVP to keep APK lean and indexing fast.
 */
interface EmbeddingProvider {
    val isAvailable: Boolean
    val dimensions: Int
    suspend fun embed(text: String): FloatArray?
}
