package com.example.shotbrain.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class NormalizedBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

@Serializable
data class OcrLine(
    val text: String,
    val box: NormalizedBox,
    val confidence: Float,
)

data class OcrBlock(
    val text: String,
    val lines: List<OcrLine>,
    val box: NormalizedBox,
)

data class OcrResult(
    val fullText: String,
    val blocks: List<OcrBlock>,
    val averageConfidence: Float,
) {
    val lines: List<OcrLine>
        get() = blocks.flatMap { it.lines }

    companion object {
        val Empty = OcrResult(fullText = "", blocks = emptyList(), averageConfidence = 0f)
    }
}
