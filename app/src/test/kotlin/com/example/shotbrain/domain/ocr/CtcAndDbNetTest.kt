package com.example.shotbrain.domain.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CtcAndDbNetTest {

    @Test
    fun ctcDecoder_collapsesRepeatsBlanksAndMapsSpace() {
        // dict size = 3 => indices: 0=blank, 1='К', 2='о', 3='д', 4=' '
        val dict = listOf("К", "о", "д")
        fun step(activeIdx: Int, score: Float): FloatArray = FloatArray(5) { idx ->
            if (idx == activeIdx) score else 0.01f
        }

        val logits = arrayOf(
            step(0, 0.9f),
            step(1, 0.95f),
            step(1, 0.92f),
            step(2, 0.90f),
            step(0, 0.99f),
            step(3, 0.88f),
            step(4, 0.91f),
            step(1, 0.94f),
        )

        val decoded = CtcDecoder.decode(logits, dict)
        assertEquals("Код К", decoded.text)
        assertTrue(decoded.confidence > 0.85f)
    }

    @Test
    fun dbNetPostProcessor_extractsTwoLinesInReadingOrder() {
        val w = 100
        val h = 100
        val map = FloatArray(w * h)

        // Top line: y in 12..20, x in 10..60
        for (y in 12..20) {
            for (x in 10..60) map[y * w + x] = 0.85f
        }
        // Bottom line: y in 55..63, x in 15..80
        for (y in 55..63) {
            for (x in 15..80) map[y * w + x] = 0.90f
        }

        val boxes = DbNetPostProcessor.extractBoxes(map, w, h)
        assertEquals(2, boxes.size)
        assertTrue(boxes[0].top < boxes[1].top)
        assertTrue(boxes[0].left < 0.15f && boxes[0].right > 0.55f)
        assertTrue(boxes[1].top > 0.45f && boxes[1].right > 0.75f)
    }
}
