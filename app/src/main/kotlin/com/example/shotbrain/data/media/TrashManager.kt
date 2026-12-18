package com.example.shotbrain.data.media

import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.shotbrain.data.local.dao.ScreenshotDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TrashRequestOutcome(
    val intentSender: IntentSender?,
    val mediaStoreScreenshotIds: List<Long>,
    val privateScreenshotIds: List<Long>,
)

class TrashManager(
    private val context: Context,
    private val screenshotDao: ScreenshotDao,
) {

    /**
     * Prepares a system Trash / Untrash request via MediaStore.createTrashRequest (API 30+).
     * Private imported copies (mediaStoreId < 0) are soft-trashed directly in the local DB.
     */
    suspend fun prepareTrashRequest(
        screenshotIds: List<Long>,
        trash: Boolean,
    ): TrashRequestOutcome = withContext(Dispatchers.IO) {
        val mediaUris = mutableListOf<Uri>()
        val mediaIds = mutableListOf<Long>()
        val privateIds = mutableListOf<Long>()

        for (id in screenshotIds) {
            val entity = screenshotDao.getById(id) ?: continue
            if (entity.mediaStoreId > 0L) {
                mediaIds += entity.id
                mediaUris += ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    entity.mediaStoreId,
                )
            } else {
                privateIds += entity.id
            }
        }

        if (privateIds.isNotEmpty()) {
            screenshotDao.markTrashed(privateIds, trashed = trash)
        }

        if (mediaUris.isEmpty()) {
            return@withContext TrashRequestOutcome(
                intentSender = null,
                mediaStoreScreenshotIds = emptyList(),
                privateScreenshotIds = privateIds,
            )
        }

        val sender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createTrashRequest(context.contentResolver, mediaUris, trash).intentSender
        } else {
            // Below API 30, system Trash API does not exist; fall back to reversible local hiding.
            screenshotDao.markTrashed(mediaIds, trashed = trash)
            null
        }

        TrashRequestOutcome(
            intentSender = sender,
            mediaStoreScreenshotIds = mediaIds,
            privateScreenshotIds = privateIds,
        )
    }

    /**
     * Re-queries MediaStore IS_TRASHED column after user approves createTrashRequest
     * so OEM gallery quirks (e.g., Samsung One UI) stay synced with real MediaStore state.
     */
    suspend fun confirmTrashStateFromMediaStore(
        screenshotIds: List<Long>,
        expectedTrashed: Boolean,
    ) = withContext(Dispatchers.IO) {
        if (screenshotIds.isEmpty()) return@withContext
        val confirmedIds = mutableListOf<Long>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val resolver = context.contentResolver
            val projection = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.IS_TRASHED)
            for (id in screenshotIds) {
                val entity = screenshotDao.getById(id) ?: continue
                if (entity.mediaStoreId <= 0L) continue
                val uri = ContentUris.withAppendedId(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    entity.mediaStoreId,
                )
                val queryMatch = runCatching {
                    resolver.query(uri, projection, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val isTrashed = c.getInt(1) == 1
                            isTrashed == expectedTrashed
                        } else {
                            expectedTrashed
                        }
                    } ?: expectedTrashed
                }.getOrDefault(expectedTrashed)

                if (queryMatch) confirmedIds += id
            }
        } else {
            confirmedIds += screenshotIds
        }

        if (confirmedIds.isNotEmpty()) {
            screenshotDao.markTrashed(confirmedIds, trashed = expectedTrashed)
        }
    }
}
