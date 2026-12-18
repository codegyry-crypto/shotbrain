package com.example.shotbrain.data.media

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.shotbrain.data.local.dao.ScreenshotDao
import com.example.shotbrain.data.local.entity.ScreenshotEntity
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.search.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class SharedImageImporter(
    private val context: Context,
    private val screenshotDao: ScreenshotDao,
) {

    /**
     * Copies a shared ACTION_SEND image into app-private storage so temporary URI grants
     * never break viewing or re-indexing, deduplicating by SHA-256 content hash.
     */
    suspend fun importSharedUri(uri: Uri): Long? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
        if (bytes.isEmpty()) return@withContext null

        val sha256 = sha256Hex(bytes)
        screenshotDao.getByContentHash(sha256)?.let { existing ->
            return@withContext existing.id
        }

        val dir = File(context.filesDir, "shared_imports").apply { mkdirs() }
        val file = File(dir, "shared_${sha256.take(16)}.img")
        file.writeBytes(bytes)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)

        val displayName = resolveDisplayName(uri) ?: "Импорт_${sha256.take(6)}.png"
        val now = System.currentTimeMillis()
        // Negative mediaStoreId ensures MediaStore sync never prunes manually shared imports.
        val syntheticId = -((now and 0x7FFF_FFFF_FFFFL).coerceAtLeast(1L))
        val cleanName = displayName.substringBeforeLast('.').replace('_', ' ')

        screenshotDao.upsert(
            ScreenshotEntity(
                mediaStoreId = syntheticId,
                contentUri = Uri.fromFile(file).toString(),
                displayName = displayName,
                relativePath = "Импортировано",
                capturedAtEpochMs = now,
                modifiedAtEpochMs = now,
                sizeBytes = bytes.size.toLong(),
                widthPx = bounds.outWidth.coerceAtLeast(0),
                heightPx = bounds.outHeight.coerceAtLeast(0),
                contentHash = sha256,
                indexState = IndexState.PENDING,
                normalizedSearchText = TextNormalizer.normalizeForIndex(cleanName),
            ),
        )
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString(separator = "") { "%02x".format(it) }
}
