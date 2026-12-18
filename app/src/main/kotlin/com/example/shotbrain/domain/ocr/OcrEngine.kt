package com.example.shotbrain.domain.ocr

import android.graphics.Bitmap
import com.example.shotbrain.domain.model.OcrResult

interface OcrEngine {
    val engineName: String
    suspend fun recognize(bitmap: Bitmap): OcrResult
}
