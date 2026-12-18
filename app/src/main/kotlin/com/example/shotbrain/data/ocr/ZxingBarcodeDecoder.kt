package com.example.shotbrain.data.ocr

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

class ZxingBarcodeDecoder {

    private val hints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
        DecodeHintType.POSSIBLE_FORMATS to listOf(
            BarcodeFormat.QR_CODE,
            BarcodeFormat.AZTEC,
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.PDF_417,
            BarcodeFormat.EAN_13,
            BarcodeFormat.EAN_8,
            BarcodeFormat.CODE_128,
            BarcodeFormat.CODE_39,
        ),
    )

    suspend fun decode(bitmap: Bitmap): String = withContext(Dispatchers.Default) {
        val maxSide = max(bitmap.width, bitmap.height)
        val working = if (maxSide > 1200) {
            val scale = 1200f / maxSide
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).roundToInt().coerceAtLeast(1),
                (bitmap.height * scale).roundToInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }

        try {
            val w = working.width
            val h = working.height
            val pixels = IntArray(w * h)
            working.getPixels(pixels, 0, w, 0, 0, w, h)

            val source = RGBLuminanceSource(w, h, pixels)
            val reader = MultiFormatReader().apply { setHints(hints) }

            runCatching { reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text }
                .getOrElse {
                    // Retry inverted luminance for white-on-black QR codes in dark themes.
                    runCatching {
                        reader.reset()
                        reader.decodeWithState(BinaryBitmap(HybridBinarizer(source.invert()))).text
                    }.getOrDefault("")
                }
        } finally {
            if (working !== bitmap) working.recycle()
        }
    }
}
