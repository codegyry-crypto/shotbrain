package com.example.shotbrain.data.ocr

import android.graphics.Bitmap
import com.example.shotbrain.domain.model.OcrResult
import com.example.shotbrain.domain.ocr.OcrEngine

/**
 * Stage 0 placeholder engine until PaddleOCR Cyrillic (ONNX) / Tesseract rus+eng is wired in Stage 1.
 */
class StubOcrEngine : OcrEngine {
    override val engineName: String = "stub"

    override suspend fun recognize(bitmap: Bitmap): OcrResult = OcrResult.Empty
}
