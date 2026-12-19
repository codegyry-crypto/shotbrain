package com.example.shotbrain.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

class ImageLoader(private val context: Context) {

    /**
     * Decodes a bitmap safely with bounded width/memory and correct EXIF orientation.
     * Preserves vertical resolution on tall scrolling screenshots so ImageTilePlanner can slice them.
     */
    suspend fun loadBitmap(
        uri: Uri,
        maxWidthPx: Int = 1440,
        maxTotalPixels: Long = 16_000_000L,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val opened = try {
            resolver.openInputStream(uri)?.use { stream ->
                // decodeStream with inJustDecodeBounds=true always returns null; return true explicitly.
                BitmapFactory.decodeStream(stream, null, bounds)
                true
            } ?: false
        } catch (_: Throwable) {
            false
        }
        if (!opened) return@withContext null

        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) return@withContext null

        var sampleSize = 1
        while (
            (srcW / sampleSize) > maxWidthPx ||
            ((srcW.toLong() / sampleSize) * (srcH.toLong() / sampleSize)) > maxTotalPixels
        ) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = try {
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
        } catch (_: Throwable) {
            null
        } ?: return@withContext null

        val rotationDegrees = readExifRotation(uri)
        if (rotationDegrees == 0) return@withContext decoded

        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) {
            decoded.recycle()
        }
        rotated
    }

    private fun readExifRotation(uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    }.getOrDefault(0)
}
