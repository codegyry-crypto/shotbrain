package com.example.shotbrain.domain.ocr

import com.example.shotbrain.domain.model.NormalizedBox
import kotlin.math.max
import kotlin.math.min

/**
 * Extracts axis-aligned text line boxes from a DBNet probability map without OpenCV.
 * Mobile screenshots are predominantly horizontal, so connected components + unclip
 * expansion is fast, dependency-free, and accurate.
 */
object DbNetPostProcessor {

    private const val PROB_THRESHOLD = 0.30f
    private const val MIN_BOX_SCORE = 0.42f
    private const val MIN_PIXELS = 8
    private const val MIN_HEIGHT_PX = 3
    private const val MIN_WIDTH_PX = 6
    private const val UNCLIP_VERTICAL_RATIO = 0.50f
    private const val UNCLIP_HORIZONTAL_RATIO = 0.42f

    fun extractBoxes(
        probMap: FloatArray,
        width: Int,
        height: Int,
    ): List<NormalizedBox> {
        if (width <= 0 || height <= 0 || probMap.size < width * height) return emptyList()

        val visited = BooleanArray(width * height)
        val queue = IntArray(width * height)
        val rawBoxes = mutableListOf<NormalizedBox>()

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val idx = rowOffset + x
                if (visited[idx] || probMap[idx] < PROB_THRESHOLD) continue

                var head = 0
                var tail = 0
                queue[tail++] = idx
                visited[idx] = true

                var minX = x
                var maxX = x
                var minY = y
                var maxY = y
                var count = 0
                var scoreSum = 0f

                while (head < tail) {
                    val current = queue[head++]
                    val cy = current / width
                    val cx = current % width
                    count++
                    scoreSum += probMap[current]
                    if (cx < minX) minX = cx
                    if (cx > maxX) maxX = cx
                    if (cy < minY) minY = cy
                    if (cy > maxY) maxY = cy

                    // 4-connected neighbors
                    if (cx > 0) {
                        val n = current - 1
                        if (!visited[n] && probMap[n] >= PROB_THRESHOLD) {
                            visited[n] = true
                            queue[tail++] = n
                        }
                    }
                    if (cx + 1 < width) {
                        val n = current + 1
                        if (!visited[n] && probMap[n] >= PROB_THRESHOLD) {
                            visited[n] = true
                            queue[tail++] = n
                        }
                    }
                    if (cy > 0) {
                        val n = current - width
                        if (!visited[n] && probMap[n] >= PROB_THRESHOLD) {
                            visited[n] = true
                            queue[tail++] = n
                        }
                    }
                    if (cy + 1 < height) {
                        val n = current + width
                        if (!visited[n] && probMap[n] >= PROB_THRESHOLD) {
                            visited[n] = true
                            queue[tail++] = n
                        }
                    }
                }

                val boxW = maxX - minX + 1
                val boxH = maxY - minY + 1
                val meanScore = scoreSum / count
                if (count < MIN_PIXELS || boxW < MIN_WIDTH_PX || boxH < MIN_HEIGHT_PX || meanScore < MIN_BOX_SCORE) {
                    continue
                }

                // DBNet predicts shrunk text kernels; expand vertically and horizontally so glyphs aren't clipped.
                val padY = max(2f, boxH * UNCLIP_VERTICAL_RATIO)
                val padX = max(3f, boxH * UNCLIP_HORIZONTAL_RATIO)
                val left = ((minX - padX) / width.toFloat()).coerceIn(0f, 1f)
                val top = ((minY - padY) / height.toFloat()).coerceIn(0f, 1f)
                val right = ((maxX + 1 + padX) / width.toFloat()).coerceIn(left, 1f)
                val bottom = ((maxY + 1 + padY) / height.toFloat()).coerceIn(top, 1f)

                rawBoxes += NormalizedBox(left = left, top = top, right = right, bottom = bottom)
            }
        }

        return sortReadingOrder(rawBoxes)
    }

    private fun sortReadingOrder(boxes: List<NormalizedBox>): List<NormalizedBox> {
        if (boxes.size <= 1) return boxes
        val sortedByTop = boxes.sortedBy { it.top }
        val lines = mutableListOf<MutableList<NormalizedBox>>()

        for (box in sortedByTop) {
            val boxMidY = (box.top + box.bottom) / 2f
            val targetRow = lines.firstOrNull { row ->
                val ref = row.first()
                val refHeight = (ref.bottom - ref.top).coerceAtLeast(0.005f)
                val refMidY = (ref.top + ref.bottom) / 2f
                kotlin.math.abs(boxMidY - refMidY) <= refHeight * 0.55f
            }
            if (targetRow != null) {
                targetRow += box
            } else {
                lines += mutableListOf(box)
            }
        }

        return lines.flatMap { row -> row.sortedBy { it.left } }
    }
}
