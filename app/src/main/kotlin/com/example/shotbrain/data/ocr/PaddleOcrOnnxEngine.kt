package com.example.shotbrain.data.ocr

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import com.example.shotbrain.domain.model.NormalizedBox
import com.example.shotbrain.domain.model.OcrBlock
import com.example.shotbrain.domain.model.OcrLine
import com.example.shotbrain.domain.model.OcrResult
import com.example.shotbrain.domain.ocr.CtcDecoder
import com.example.shotbrain.domain.ocr.DbNetPostProcessor
import com.example.shotbrain.domain.ocr.ImageTilePlanner
import com.example.shotbrain.domain.ocr.OcrEngine
import com.example.shotbrain.domain.search.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 100% offline Cyrillic + Latin OCR engine backed by ONNX Runtime Mobile:
 * - det_v4_mobile.onnx (PP-OCRv4 mobile DBNet detector)
 * - rec_eslav.onnx (PP-OCRv5 East Slavic recognizer: Russian, English, digits, symbols; input H=48)
 */
class PaddleOcrOnnxEngine(
    private val context: Context,
) : OcrEngine {

    override val engineName: String = "paddleocr-eslav-onnx"

    private val initMutex = Mutex()
    private var ortEnv: OrtEnvironment? = null
    private var detSession: OrtSession? = null
    private var recSession: OrtSession? = null
    private var dictionary: List<String> = emptyList()

    override suspend fun recognize(bitmap: Bitmap): OcrResult = withContext(Dispatchers.Default) {
        ensureInitialized()
        val env = ortEnv ?: return@withContext OcrResult.Empty
        val det = detSession ?: return@withContext OcrResult.Empty
        val rec = recSession ?: return@withContext OcrResult.Empty

        val tiles = ImageTilePlanner.planTiles(bitmap.width, bitmap.height)
        val collectedLines = mutableListOf<OcrLine>()

        for (tile in tiles) {
            val slice = if (tiles.size == 1) {
                bitmap
            } else {
                Bitmap.createBitmap(bitmap, 0, tile.topPx, bitmap.width, tile.heightPx)
            }

            try {
                val tileLines = recognizeSingleTile(env, det, rec, slice)
                for (line in tileLines) {
                    collectedLines += if (tiles.size == 1) {
                        line
                    } else {
                        ImageTilePlanner.remapLineToFullImage(line, tile, bitmap.height)
                    }
                }
            } finally {
                if (slice !== bitmap) slice.recycle()
            }
        }

        val merged = ImageTilePlanner.mergeAndDeduplicate(collectedLines)
            .filter { it.text.isNotBlank() && it.confidence >= MIN_LINE_CONFIDENCE }

        if (merged.isEmpty()) return@withContext OcrResult.Empty

        val blocks = groupLinesIntoBlocks(merged)
        val fullText = blocks.joinToString(separator = "\n") { it.text }
        val avgConf = merged.map { it.confidence }.average().toFloat()
        OcrResult(fullText = fullText, blocks = blocks, averageConfidence = avgConf)
    }

    private suspend fun ensureInitialized() {
        if (detSession != null && recSession != null) return
        initMutex.withLock {
            if (detSession != null && recSession != null) return

            val env = OrtEnvironment.getEnvironment()
            val modelDir = File(context.filesDir, "ocr_models").apply { mkdirs() }
            val detFile = ensureAssetCopied("ocr/det_v4_mobile.onnx", File(modelDir, "det_v4_mobile.onnx"))
            val recFile = ensureAssetCopied("ocr/rec_eslav.onnx", File(modelDir, "rec_eslav.onnx"))

            val dictLines = context.assets.open("ocr/eslav_dict.txt").bufferedReader(Charsets.UTF_8).use { reader ->
                reader.readLines()
            }

            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(threads)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }

            ortEnv = env
            dictionary = dictLines
            detSession = env.createSession(detFile.absolutePath, opts)
            recSession = env.createSession(recFile.absolutePath, opts)
        }
    }

    private fun ensureAssetCopied(assetPath: String, target: File): File {
        val expectedLength = runCatching {
            context.assets.openFd(assetPath).use { it.length }
        }.getOrDefault(-1L)

        if (target.exists() && target.length() > 0L && (expectedLength <= 0L || target.length() == expectedLength)) {
            return target
        }
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            context.assets.open(assetPath).use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
        return target
    }

    private fun recognizeSingleTile(
        env: OrtEnvironment,
        det: OrtSession,
        rec: OrtSession,
        tileBitmap: Bitmap,
    ): List<OcrLine> {
        val boxes = detectTextBoxes(env, det, tileBitmap)
        if (boxes.isEmpty()) return emptyList()

        val result = mutableListOf<OcrLine>()
        for (box in boxes) {
            val x1 = (box.left * tileBitmap.width).roundToInt().coerceIn(0, tileBitmap.width - 1)
            val y1 = (box.top * tileBitmap.height).roundToInt().coerceIn(0, tileBitmap.height - 1)
            val x2 = (box.right * tileBitmap.width).roundToInt().coerceIn(x1 + 1, tileBitmap.width)
            val y2 = (box.bottom * tileBitmap.height).roundToInt().coerceIn(y1 + 1, tileBitmap.height)

            val cropW = x2 - x1
            val cropH = y2 - y1
            if (cropW < 4 || cropH < 4) continue

            val crop = Bitmap.createBitmap(tileBitmap, x1, y1, cropW, cropH)
            try {
                val decoded = recognizeCrop(env, rec, crop)
                val cleanedText = TextNormalizer.fixMixedCyrillicHomoglyphs(decoded.text)
                if (cleanedText.isNotBlank()) {
                    result += OcrLine(
                        text = cleanedText,
                        box = box,
                        confidence = decoded.confidence,
                    )
                }
            } finally {
                crop.recycle()
            }
        }
        return result
    }

    private fun detectTextBoxes(
        env: OrtEnvironment,
        det: OrtSession,
        bitmap: Bitmap,
    ): List<NormalizedBox> {
        val maxSide = max(bitmap.width, bitmap.height)
        val scale = if (maxSide > DET_MAX_SIDE) DET_MAX_SIDE.toFloat() / maxSide else 1f
        val targetW = ((bitmap.width * scale) / 32f).roundToInt().coerceAtLeast(1) * 32
        val targetH = ((bitmap.height * scale) / 32f).roundToInt().coerceAtLeast(1) * 32

        val resized = if (bitmap.width == targetW && bitmap.height == targetH) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        }

        val pixels = IntArray(targetW * targetH)
        resized.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)
        if (resized !== bitmap) resized.recycle()

        val planeSize = targetW * targetH
        val tensorData = FloatArray(3 * planeSize)
        // PaddleOCR DBNet expects BGR CHW normalized with ImageNet mean/std.
        for (i in 0 until planeSize) {
            val px = pixels[i]
            val r = ((px shr 16) and 0xFF) / 255f
            val g = ((px shr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f

            tensorData[i] = (b - 0.406f) / 0.225f
            tensorData[planeSize + i] = (g - 0.456f) / 0.224f
            tensorData[2 * planeSize + i] = (r - 0.485f) / 0.229f
        }

        val inputName = det.inputNames.first()
        val shape = longArrayOf(1L, 3L, targetH.toLong(), targetW.toLong())
        OnnxTensor.createTensor(env, FloatBuffer.wrap(tensorData), shape).use { inputTensor ->
            det.run(mapOf(inputName to inputTensor)).use { output ->
                val raw = output[0].value
                val probMap = flattenProbMap(raw, targetW, targetH) ?: return emptyList()
                return DbNetPostProcessor.extractBoxes(probMap, targetW, targetH)
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun flattenProbMap(raw: Any?, width: Int, height: Int): FloatArray? {
        val arr4d = raw as? Array<Array<Array<FloatArray>>> ?: return null
        val map2d = arr4d.firstOrNull()?.firstOrNull() ?: return null
        val out = FloatArray(width * height)
        for (y in 0 until min(height, map2d.size)) {
            val row = map2d[y]
            System.arraycopy(row, 0, out, y * width, min(width, row.size))
        }
        return out
    }

    @Suppress("UNCHECKED_CAST")
    private fun recognizeCrop(
        env: OrtEnvironment,
        rec: OrtSession,
        crop: Bitmap,
    ) = run {
        val aspect = crop.width.toFloat() / crop.height.toFloat().coerceAtLeast(1f)
        val targetH = REC_INPUT_HEIGHT
        val targetW = (targetH * aspect).roundToInt().coerceIn(REC_MIN_WIDTH, REC_MAX_WIDTH)
        val alignedW = ((targetW + 3) / 4) * 4

        val scaled = Bitmap.createScaledBitmap(crop, alignedW, targetH, true)
        val pixels = IntArray(alignedW * targetH)
        scaled.getPixels(pixels, 0, alignedW, 0, 0, alignedW, targetH)
        scaled.recycle()

        val planeSize = alignedW * targetH
        val tensorData = FloatArray(3 * planeSize)
        // PP-OCRv5 recognition expects BGR CHW normalized to [-1, 1].
        for (i in 0 until planeSize) {
            val px = pixels[i]
            val r = ((px shr 16) and 0xFF) / 255f
            val g = ((px shr 8) and 0xFF) / 255f
            val b = (px and 0xFF) / 255f

            tensorData[i] = (b - 0.5f) / 0.5f
            tensorData[planeSize + i] = (g - 0.5f) / 0.5f
            tensorData[2 * planeSize + i] = (r - 0.5f) / 0.5f
        }

        val inputName = rec.inputNames.first()
        val shape = longArrayOf(1L, 3L, targetH.toLong(), alignedW.toLong())
        OnnxTensor.createTensor(env, FloatBuffer.wrap(tensorData), shape).use { inputTensor ->
            rec.run(mapOf(inputName to inputTensor)).use { output ->
                val arr3d = output[0].value as? Array<Array<FloatArray>>
                val steps = arr3d?.firstOrNull() ?: emptyArray()
                CtcDecoder.decode(steps, dictionary)
            }
        }
    }

    private fun groupLinesIntoBlocks(lines: List<OcrLine>): List<OcrBlock> {
        val rows = mutableListOf<MutableList<OcrLine>>()
        for (line in lines) {
            val lastRow = rows.lastOrNull()
            if (lastRow == null) {
                rows += mutableListOf(line)
            } else {
                val prev = lastRow.last()
                val prevH = (prev.box.bottom - prev.box.top).coerceAtLeast(0.005f)
                val sameLine = kotlin.math.abs(
                    ((line.box.top + line.box.bottom) / 2f) - ((prev.box.top + prev.box.bottom) / 2f),
                ) <= prevH * 0.55f
                if (sameLine) {
                    lastRow += line
                } else {
                    rows += mutableListOf(line)
                }
            }
        }

        return rows.map { row ->
            val ordered = row.sortedBy { it.box.left }
            OcrBlock(
                text = ordered.joinToString(separator = " ") { it.text },
                lines = ordered,
                box = NormalizedBox(
                    left = ordered.minOf { it.box.left },
                    top = ordered.minOf { it.box.top },
                    right = ordered.maxOf { it.box.right },
                    bottom = ordered.maxOf { it.box.bottom },
                ),
            )
        }
    }

    companion object {
        private const val DET_MAX_SIDE = 960
        private const val REC_INPUT_HEIGHT = 48
        private const val REC_MIN_WIDTH = 32
        private const val REC_MAX_WIDTH = 1280
        private const val MIN_LINE_CONFIDENCE = 0.40f
    }
}
