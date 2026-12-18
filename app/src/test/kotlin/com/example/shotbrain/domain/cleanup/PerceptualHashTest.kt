package com.example.shotbrain.domain.cleanup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerceptualHashTest {

    @Test
    fun identicalAndBrightnessShiftedGridsHaveZeroDistance() {
        val base = IntArray(PerceptualHash.GRID_WIDTH * PerceptualHash.GRID_HEIGHT) { i ->
            val x = i % PerceptualHash.GRID_WIDTH
            val y = i / PerceptualHash.GRID_WIDTH
            (x * 22 + y * 5).coerceIn(0, 255)
        }
        val brighter = IntArray(base.size) { i -> (base[i] + 20).coerceIn(0, 255) }

        val h1 = PerceptualHash.computeFromGrayscale9x8(base)
        val h2 = PerceptualHash.computeFromGrayscale9x8(brighter)
        assertEquals(0, PerceptualHash.hammingDistance(h1, h2))
    }

    @Test
    fun invertedGradientHasLargeHammingDistance() {
        val leftToRight = IntArray(PerceptualHash.GRID_WIDTH * PerceptualHash.GRID_HEIGHT) { i ->
            (i % PerceptualHash.GRID_WIDTH) * 28
        }
        val rightToLeft = IntArray(leftToRight.size) { i ->
            (8 - (i % PerceptualHash.GRID_WIDTH)) * 28
        }

        val h1 = PerceptualHash.computeFromGrayscale9x8(leftToRight)
        val h2 = PerceptualHash.computeFromGrayscale9x8(rightToLeft)
        assertTrue(PerceptualHash.hammingDistance(h1, h2) >= 56)
    }
}
