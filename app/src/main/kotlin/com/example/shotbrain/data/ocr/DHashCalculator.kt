package com.example.shotbrain.data.ocr

import android.graphics.Bitmap
import com.example.shotbrain.domain.cleanup.PerceptualHash

object DHashCalculator {

    fun compute(bitmap: Bitmap): Long {
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            PerceptualHash.GRID_WIDTH,
            PerceptualHash.GRID_HEIGHT,
            true,
        )
        val pixels = IntArray(PerceptualHash.GRID_WIDTH * PerceptualHash.GRID_HEIGHT)
        scaled.getPixels(
            pixels,
            0,
            PerceptualHash.GRID_WIDTH,
            0,
            0,
            PerceptualHash.GRID_WIDTH,
            PerceptualHash.GRID_HEIGHT,
        )
        if (scaled !== bitmap) scaled.recycle()

        val luma = IntArray(pixels.size) { idx ->
            val px = pixels[idx]
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            (299 * r + 587 * g + 114 * b) / 1000
        }
        return PerceptualHash.computeFromGrayscale9x8(luma)
    }
}
