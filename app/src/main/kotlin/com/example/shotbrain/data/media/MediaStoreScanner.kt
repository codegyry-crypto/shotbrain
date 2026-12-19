package com.example.shotbrain.data.media

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.example.shotbrain.data.local.dao.ScreenshotDao
import com.example.shotbrain.data.local.entity.ScreenshotEntity
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.domain.search.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

class MediaStoreScanner(
    private val context: Context,
    private val screenshotDao: ScreenshotDao,
    private val extraFoldersProvider: suspend () -> Set<String> = { emptySet() },
) {

    suspend fun discoverFolders(): List<String> = withContext(Dispatchers.IO) {
        val folders = linkedSetOf<String>()
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            arrayOf(MediaStore.Images.Media.RELATIVE_PATH, MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        } else {
            arrayOf(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
        }
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val path = c.getString(0)?.trimEnd('/').orEmpty()
                    if (path.isNotBlank()) folders += path
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet.
        }
        folders.sorted()
    }

    suspend fun syncScreenshots(): Int = withContext(Dispatchers.IO) {
        val extraFolders = extraFoldersProvider().map { it.trimEnd('/').lowercase(Locale.ROOT) }.toSet()
        val resolver = context.contentResolver
        val uri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

        val projection = buildList {
            add(MediaStore.Images.Media._ID)
            add(MediaStore.Images.Media.DISPLAY_NAME)
            add(MediaStore.Images.Media.DATE_ADDED)
            add(MediaStore.Images.Media.DATE_MODIFIED)
            add(MediaStore.Images.Media.DATE_TAKEN)
            add(MediaStore.Images.Media.SIZE)
            add(MediaStore.Images.Media.WIDTH)
            add(MediaStore.Images.Media.HEIGHT)
            add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Images.Media.IS_TRASHED)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
        val discovered = mutableListOf<ScreenshotEntity>()
        val activeMediaIds = mutableListOf<Long>()

        resolver.query(uri, projection, null, null, sortOrder)?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val addedIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val modifiedIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val takenIdx = cursor.getColumnIndex(MediaStore.Images.Media.DATE_TAKEN)
            val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val widthIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightIdx = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val bucketIdx = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val relPathIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
            } else {
                -1
            }
            val trashedIdx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Images.Media.IS_TRASHED)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val isTrashed = trashedIdx >= 0 && cursor.getInt(trashedIdx) == 1
                if (isTrashed) continue

                val displayName = cursor.getString(nameIdx).orEmpty()
                val bucket = if (bucketIdx >= 0) cursor.getString(bucketIdx).orEmpty() else ""
                val relativePath = if (relPathIdx >= 0) cursor.getString(relPathIdx).orEmpty() else bucket

                val cleanRel = relativePath.trimEnd('/').lowercase(Locale.ROOT)
                val inExtraFolder = cleanRel.isNotEmpty() && extraFolders.contains(cleanRel)
                if (!inExtraFolder && !isScreenshotCandidate(relativePath = relativePath, bucket = bucket, name = displayName)) {
                    continue
                }

                val mediaId = cursor.getLong(idIdx)
                activeMediaIds += mediaId

                val dateAddedMs = cursor.getLong(addedIdx) * 1_000L
                val dateTakenMs = if (takenIdx >= 0) cursor.getLong(takenIdx) else 0L
                val capturedMs = if (dateTakenMs > 0L) dateTakenMs else dateAddedMs
                val modifiedMs = cursor.getLong(modifiedIdx) * 1_000L
                val sizeBytes = cursor.getLong(sizeIdx)
                val widthPx = cursor.getInt(widthIdx)
                val heightPx = cursor.getInt(heightIdx)
                val contentUri = ContentUris.withAppendedId(uri, mediaId).toString()

                val cleanName = displayName.substringBeforeLast('.').replace('_', ' ')
                discovered += ScreenshotEntity(
                    mediaStoreId = mediaId,
                    contentUri = contentUri,
                    displayName = displayName,
                    relativePath = relativePath,
                    capturedAtEpochMs = capturedMs,
                    modifiedAtEpochMs = modifiedMs,
                    sizeBytes = sizeBytes,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    contentHash = "${mediaId}_${sizeBytes}_${modifiedMs}",
                    primaryCategory = inferInitialCategory(cleanName),
                    indexState = IndexState.PENDING,
                    normalizedSearchText = TextNormalizer.normalizeForIndex(cleanName),
                )
            }
        }

        val existingIds = screenshotDao.getAllMediaStoreIdsOnce().toHashSet()
        val newEntries = discovered.filter { it.mediaStoreId !in existingIds }
        if (newEntries.isNotEmpty()) {
            screenshotDao.insertAll(newEntries)
        }

        if (activeMediaIds.isNotEmpty()) {
            val activeSet = activeMediaIds.toHashSet()
            val missingIds = existingIds.filter { it > 0L && it !in activeSet }
            if (missingIds.isNotEmpty()) {
                missingIds.chunked(500).forEach { chunk ->
                    screenshotDao.deleteByMediaStoreIds(chunk)
                }
            }
        }
        newEntries.size
    }

    private fun isScreenshotCandidate(relativePath: String, bucket: String, name: String): Boolean {
        val hay = "$relativePath $bucket $name".lowercase(Locale.ROOT)
        return hay.contains("screenshot") ||
            hay.contains("screen_shot") ||
            hay.contains("screencap") ||
            hay.contains("скриншот") ||
            hay.contains("снимки экрана") ||
            hay.contains("снимок экрана")
    }

    private fun inferInitialCategory(cleanName: String): ScreenshotCategory {
        val lower = TextNormalizer.normalizeForIndex(cleanName)
        return when {
            lower.contains("парол") || lower.contains("wifi") || lower.contains("код") ->
                ScreenshotCategory.CODES_AND_PASSWORDS
            lower.contains("чек") || lower.contains("аптек") || lower.contains("оплат") ->
                ScreenshotCategory.RECEIPTS
            lower.contains("qr") || lower.contains("штрих") ->
                ScreenshotCategory.QR_AND_BARCODES
            lower.contains("адрес") || lower.contains("карт") || lower.contains("домофон") ->
                ScreenshotCategory.ADDRESSES
            lower.contains("билет") || lower.contains("поезд") || lower.contains("рейс") ->
                ScreenshotCategory.TICKETS
            else -> ScreenshotCategory.OTHER
        }
    }
}
