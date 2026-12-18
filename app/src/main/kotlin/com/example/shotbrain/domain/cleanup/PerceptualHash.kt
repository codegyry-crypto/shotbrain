package com.example.shotbrain.domain.cleanup

/**
 * 64-bit difference hash (dHash) over a 9x8 grayscale grid.
 * Resilient to slight compression/brightness changes while catching near-duplicate screenshots.
 */
object PerceptualHash {

    const val GRID_WIDTH = 9
    const val GRID_HEIGHT = 8
    const val DEFAULT_DUPLICATE_THRESHOLD = 6

    fun computeFromGrayscale9x8(luma: IntArray): Long {
        require(luma.size == GRID_WIDTH * GRID_HEIGHT) {
            "Expected ${GRID_WIDTH * GRID_HEIGHT} grayscale samples, got ${luma.size}"
        }
        var hash = 0L
        var bit = 0
        for (y in 0 until GRID_HEIGHT) {
            val rowOffset = y * GRID_WIDTH
            for (x in 0 until GRID_WIDTH - 1) {
                if (luma[rowOffset + x] > luma[rowOffset + x + 1]) {
                    hash = hash or (1L shl bit)
                }
                bit++
            }
        }
        return hash
    }

    fun hammingDistance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)
}
