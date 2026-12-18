package com.example.shotbrain.domain.ocr

import com.example.shotbrain.domain.model.NormalizedBox
import com.example.shotbrain.domain.model.OcrLine
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class VerticalTile(
    val topPx: Int,
    val heightPx: Int,
)

object ImageTilePlanner {

    private const val TALL_ASPECT_THRESHOLD = 2.5f
    private const val TILE_HEIGHT_ASPECT = 1.8f
    private const val OVERLAP_RATIO = 0.15f

    /**
     * Splits tall scrolling screenshots into overlapping vertical tiles so OCR
     * never downscales narrow tall captures into unreadable text.
     */
    fun planTiles(widthPx: Int, heightPx: Int): List<VerticalTile> {
        if (widthPx <= 0 || heightPx <= 0) return emptyList()
        val aspect = heightPx.toFloat() / widthPx.toFloat()
        if (aspect <= TALL_ASPECT_THRESHOLD) {
            return listOf(VerticalTile(topPx = 0, heightPx = heightPx))
        }

        val tileHeight = (widthPx * TILE_HEIGHT_ASPECT).roundToInt().coerceAtLeast(1)
        val overlap = (tileHeight * OVERLAP_RATIO).roundToInt().coerceAtLeast(1)
        val step = (tileHeight - overlap).coerceAtLeast(1)

        val tiles = mutableListOf<VerticalTile>()
        var y = 0
        while (y < heightPx) {
            val h = min(tileHeight, heightPx - y)
            tiles += VerticalTile(topPx = y, heightPx = h)
            if (y + h >= heightPx) break
            y += step
        }
        return tiles
    }

    fun remapLineToFullImage(
        line: OcrLine,
        tile: VerticalTile,
        fullHeightPx: Int,
    ): OcrLine {
        val fullH = fullHeightPx.coerceAtLeast(1).toFloat()
        val top = ((tile.topPx + line.box.top * tile.heightPx) / fullH).coerceIn(0f, 1f)
        val bottom = ((tile.topPx + line.box.bottom * tile.heightPx) / fullH).coerceIn(top, 1f)
        return line.copy(
            box = NormalizedBox(
                left = line.box.left.coerceIn(0f, 1f),
                top = top,
                right = line.box.right.coerceIn(0f, 1f),
                bottom = bottom,
            ),
        )
    }

    /**
     * Removes duplicate lines captured in the 15% tile overlap, keeping the higher-confidence reading.
     */
    fun mergeAndDeduplicate(lines: List<OcrLine>): List<OcrLine> {
        if (lines.size <= 1) return lines
        val sorted = lines.sortedWith(compareBy<OcrLine> { it.box.top }.thenBy { it.box.left })
        val kept = mutableListOf<OcrLine>()

        for (candidate in sorted) {
            val duplicateIdx = kept.indexOfFirst { existing ->
                verticalOverlapRatio(existing.box, candidate.box) >= 0.55f &&
                    horizontalOverlapRatio(existing.box, candidate.box) >= 0.45f &&
                    isSimilarText(existing.text, candidate.text)
            }
            if (duplicateIdx >= 0) {
                if (candidate.confidence > kept[duplicateIdx].confidence) {
                    kept[duplicateIdx] = candidate
                }
            } else {
                kept += candidate
            }
        }
        return kept
    }

    private fun verticalOverlapRatio(a: NormalizedBox, b: NormalizedBox): Float {
        val overlap = min(a.bottom, b.bottom) - max(a.top, b.top)
        if (overlap <= 0f) return 0f
        val minHeight = min(a.bottom - a.top, b.bottom - b.top).coerceAtLeast(1e-5f)
        return overlap / minHeight
    }

    private fun horizontalOverlapRatio(a: NormalizedBox, b: NormalizedBox): Float {
        val overlap = min(a.right, b.right) - max(a.left, b.left)
        if (overlap <= 0f) return 0f
        val minWidth = min(a.right - a.left, b.right - b.left).coerceAtLeast(1e-5f)
        return overlap / minWidth
    }

    private fun isSimilarText(a: String, b: String): Boolean {
        val cleanA = a.trim().lowercase()
        val cleanB = b.trim().lowercase()
        if (cleanA == cleanB) return true
        if (cleanA.isEmpty() || cleanB.isEmpty()) return false
        return cleanA.contains(cleanB) || cleanB.contains(cleanA)
    }
}
