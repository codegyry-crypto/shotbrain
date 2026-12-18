package com.example.shotbrain.data.search

import com.example.shotbrain.domain.search.EmbeddingProvider

class NoOpEmbeddingProvider : EmbeddingProvider {
    override val isAvailable: Boolean = false
    override val dimensions: Int = 0
    override suspend fun embed(text: String): FloatArray? = null
}
