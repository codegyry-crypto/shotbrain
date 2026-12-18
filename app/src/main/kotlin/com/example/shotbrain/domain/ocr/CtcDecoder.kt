package com.example.shotbrain.domain.ocr

data class DecodedText(
    val text: String,
    val confidence: Float,
)

/**
 * Greedy CTC decoder for PaddleOCR PP-OCRv5 East Slavic recognition output:
 * index 0 = CTC blank, 1..dictionary.size = dictionary glyphs, dictionary.size + 1 = space.
 */
object CtcDecoder {

    fun decode(
        logits: Array<FloatArray>,
        dictionary: List<String>,
    ): DecodedText {
        if (logits.isEmpty()) return DecodedText("", 0f)

        val sb = StringBuilder()
        var lastIndex = 0
        var probSum = 0f
        var emittedCount = 0
        val spaceIndex = dictionary.size + 1

        for (step in logits) {
            if (step.isEmpty()) continue
            var bestIdx = 0
            var bestVal = step[0]
            for (c in 1 until step.size) {
                if (step[c] > bestVal) {
                    bestVal = step[c]
                    bestIdx = c
                }
            }

            if (bestIdx != 0 && bestIdx != lastIndex) {
                val glyph = when {
                    bestIdx in 1..dictionary.size -> dictionary[bestIdx - 1]
                    bestIdx == spaceIndex -> " "
                    else -> null
                }
                if (glyph != null) {
                    sb.append(glyph)
                    probSum += bestVal.coerceIn(0f, 1f)
                    emittedCount++
                }
            }
            lastIndex = bestIdx
        }

        val confidence = if (emittedCount > 0) probSum / emittedCount else 0f
        return DecodedText(text = sb.toString().trim(), confidence = confidence)
    }
}
