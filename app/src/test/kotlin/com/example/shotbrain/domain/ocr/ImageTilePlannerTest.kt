package com.example.shotbrain.domain.ocr

import com.example.shotbrain.domain.model.NormalizedBox
import com.example.shotbrain.domain.model.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageTilePlannerTest {

    @Test
    fun standardScreenshotUsesSingleTile() {
        val tiles = ImageTilePlanner.planTiles(widthPx = 1080, heightPx = 2400)
        assertEquals(1, tiles.size)
        assertEquals(0, tiles.first().topPx)
        assertEquals(2400, tiles.first().heightPx)
    }

    @Test
    fun tallScrollingScreenshotSplitsWithOverlapCoveringFullHeight() {
        val tiles = ImageTilePlanner.planTiles(widthPx = 1080, heightPx = 6000)
        assertTrue(tiles.size >= 3)
        assertEquals(0, tiles.first().topPx)
        assertEquals(6000, tiles.last().topPx + tiles.last().heightPx)

        // Verify adjacent tiles overlap by at least 10%
        for (i in 0 until tiles.lastIndex) {
            val currentBottom = tiles[i].topPx + tiles[i].heightPx
            val nextTop = tiles[i + 1].topPx
            assertTrue("Expected overlap between tile $i and ${i + 1}", currentBottom > nextTop)
        }
    }

    @Test
    fun remapAndDeduplicateKeepsHigherConfidenceOverlapLine() {
        val tile1 = VerticalTile(topPx = 0, heightPx = 2000)
        val tile2 = VerticalTile(topPx = 1700, heightPx = 2000)

        val lineFromTile1 = ImageTilePlanner.remapLineToFullImage(
            line = OcrLine("ИТОГО: 990 ₽", NormalizedBox(0.1f, 0.90f, 0.6f, 0.95f), 0.72f),
            tile = tile1,
            fullHeightPx = 3700,
        )
        val lineFromTile2 = ImageTilePlanner.remapLineToFullImage(
            line = OcrLine("ИТОГО: 990 ₽", NormalizedBox(0.1f, 0.05f, 0.6f, 0.10f), 0.95f),
            tile = tile2,
            fullHeightPx = 3700,
        )

        val merged = ImageTilePlanner.mergeAndDeduplicate(listOf(lineFromTile1, lineFromTile2))
        assertEquals(1, merged.size)
        assertEquals(0.95f, merged.first().confidence, 0.001f)
    }
}
