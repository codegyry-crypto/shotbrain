package com.example.shotbrain.data.local.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import androidx.room3.Update
import com.example.shotbrain.data.local.entity.ExtractedItemEntity
import com.example.shotbrain.data.local.entity.ScreenshotEntity
import com.example.shotbrain.data.local.entity.ScreenshotTagCrossRef
import com.example.shotbrain.data.local.entity.TagEntity
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.ScreenshotCategory
import kotlinx.coroutines.flow.Flow

data class ScreenshotVectorRow(
    val id: Long,
    val embeddingBlob: ByteArray,
)

data class CategoryCountRow(
    val primaryCategory: ScreenshotCategory,
    val count: Int,
)

@Dao
interface ScreenshotDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScreenshotEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<ScreenshotEntity>): List<Long>

    @Update
    suspend fun update(entity: ScreenshotEntity)

    @Query("SELECT * FROM screenshots WHERE id = :id")
    fun observeById(id: Long): Flow<ScreenshotEntity?>

    @Query("SELECT * FROM screenshots WHERE id = :id")
    suspend fun getById(id: Long): ScreenshotEntity?

    @Query("SELECT * FROM screenshots WHERE mediaStoreId = :mediaStoreId LIMIT 1")
    suspend fun getByMediaStoreId(mediaStoreId: Long): ScreenshotEntity?

    @Query("SELECT * FROM screenshots WHERE contentHash = :contentHash LIMIT 1")
    suspend fun getByContentHash(contentHash: String): ScreenshotEntity?

    @Query(
        """
        SELECT * FROM screenshots
        WHERE isTrashed = 0
          AND capturedAtEpochMs >= :minCapturedAtMs
          AND (:category IS NULL OR primaryCategory = :category)
          AND (:pinnedOnly = 0 OR isPinned = 1)
        ORDER BY capturedAtEpochMs DESC
        """,
    )
    fun observeAll(
        category: ScreenshotCategory?,
        pinnedOnly: Boolean,
        minCapturedAtMs: Long = 0L,
    ): Flow<List<ScreenshotEntity>>

    @Query(
        """
        SELECT * FROM screenshots
        WHERE isTrashed = 0
          AND capturedAtEpochMs >= :minCapturedAtMs
          AND (:category IS NULL OR primaryCategory = :category)
          AND (:pinnedOnly = 0 OR isPinned = 1)
        ORDER BY capturedAtEpochMs DESC
        """,
    )
    suspend fun getAllActiveOnce(
        category: ScreenshotCategory?,
        pinnedOnly: Boolean,
        minCapturedAtMs: Long = 0L,
    ): List<ScreenshotEntity>

    @Query(
        """
        SELECT screenshots.* FROM screenshots
        INNER JOIN screenshots_fts ON screenshots.id = screenshots_fts.rowid
        WHERE screenshots_fts MATCH :ftsQuery
          AND screenshots.isTrashed = 0
          AND screenshots.capturedAtEpochMs >= :minCapturedAtMs
          AND (:category IS NULL OR screenshots.primaryCategory = :category)
          AND (:pinnedOnly = 0 OR screenshots.isPinned = 1)
        ORDER BY bm25(screenshots_fts), screenshots.capturedAtEpochMs DESC
        """,
    )
    fun searchFts(
        ftsQuery: String,
        category: ScreenshotCategory?,
        pinnedOnly: Boolean,
        minCapturedAtMs: Long = 0L,
    ): Flow<List<ScreenshotEntity>>

    @Query(
        """
        SELECT screenshots.* FROM screenshots
        INNER JOIN screenshots_fts ON screenshots.id = screenshots_fts.rowid
        WHERE screenshots_fts MATCH :ftsQuery
          AND screenshots.isTrashed = 0
        ORDER BY bm25(screenshots_fts), screenshots.capturedAtEpochMs DESC
        """,
    )
    suspend fun searchFtsOnce(ftsQuery: String): List<ScreenshotEntity>

    @Query(
        """
        SELECT * FROM screenshots
        WHERE isTrashed = 0 AND indexState = :state
        ORDER BY capturedAtEpochMs DESC
        LIMIT :limit
        """,
    )
    suspend fun getByIndexState(state: IndexState, limit: Int): List<ScreenshotEntity>

    @Query("SELECT COUNT(*) FROM screenshots WHERE isTrashed = 0 AND indexState = :state")
    suspend fun countByIndexState(state: IndexState): Int

    @Query("SELECT COUNT(*) FROM screenshots WHERE isTrashed = 0")
    suspend fun countAllActive(): Int

    @Query(
        """
        SELECT id, embeddingBlob FROM screenshots
        WHERE isTrashed = 0
          AND embeddingBlob IS NOT NULL
          AND capturedAtEpochMs >= :minCapturedAtMs
          AND (:category IS NULL OR primaryCategory = :category)
          AND (:pinnedOnly = 0 OR isPinned = 1)
        """,
    )
    suspend fun getVectorsOnce(
        category: ScreenshotCategory?,
        pinnedOnly: Boolean,
        minCapturedAtMs: Long = 0L,
    ): List<ScreenshotVectorRow>

    @Query("SELECT * FROM screenshots WHERE id IN (:ids) AND isTrashed = 0")
    suspend fun getByIdsOnce(ids: List<Long>): List<ScreenshotEntity>

    @Query(
        """
        UPDATE screenshots
        SET ocrText = :ocrText,
            ocrBlocksJson = :ocrBlocksJson,
            qrPayload = :qrPayload,
            perceptualHash = :perceptualHash,
            embeddingBlob = :embeddingBlob,
            primaryCategory = :category,
            normalizedSearchText = :normalizedSearchText,
            indexState = :indexState
        WHERE id = :id
        """,
    )
    suspend fun updateOcrResult(
        id: Long,
        ocrText: String,
        ocrBlocksJson: String,
        qrPayload: String,
        perceptualHash: Long?,
        embeddingBlob: ByteArray?,
        category: ScreenshotCategory,
        normalizedSearchText: String,
        indexState: IndexState,
    )

    @Query("UPDATE screenshots SET embeddingBlob = :embeddingBlob WHERE id = :id")
    suspend fun updateEmbedding(id: Long, embeddingBlob: ByteArray?)

    @Query("SELECT * FROM extracted_items")
    fun observeAllExtractedItems(): Flow<List<ExtractedItemEntity>>

    @Query("SELECT COUNT(*) FROM screenshots WHERE isTrashed = 0 AND indexState = :state")
    fun observeCountByIndexState(state: IndexState): Flow<Int>

    @Query("SELECT COUNT(*) FROM screenshots WHERE isTrashed = 0")
    fun observeCountAllActive(): Flow<Int>

    @Query("SELECT COUNT(*) FROM screenshots WHERE isTrashed = 0 AND isPinned = 1")
    fun observePinnedCount(): Flow<Int>

    @Query(
        """
        SELECT primaryCategory, COUNT(*) AS count
        FROM screenshots
        WHERE isTrashed = 0
        GROUP BY primaryCategory
        """,
    )
    fun observeCategoryCounts(): Flow<List<CategoryCountRow>>

    @Query("SELECT * FROM screenshots WHERE isTrashed = 0 AND indexState = :state")
    suspend fun getAllByIndexStateOnce(state: IndexState): List<ScreenshotEntity>

    @Query("UPDATE screenshots SET primaryCategory = :category, isCategoryManual = :manual WHERE id = :id")
    suspend fun updateCategory(id: Long, category: ScreenshotCategory, manual: Boolean)

    @Query("UPDATE screenshots SET indexState = :pending WHERE isTrashed = 0 AND indexState = :failed")
    suspend fun resetFailedToPending(
        pending: IndexState = IndexState.PENDING,
        failed: IndexState = IndexState.FAILED,
    )

    @Query("UPDATE screenshots SET indexState = :pending WHERE isTrashed = 0")
    suspend fun markAllPendingForReindex(pending: IndexState = IndexState.PENDING)

    @Query("DELETE FROM screenshots")
    suspend fun clearAllScreenshots()

    @Query("UPDATE screenshots SET indexState = :state WHERE id = :id")
    suspend fun updateIndexState(id: Long, state: IndexState)

    @Query("UPDATE screenshots SET isPinned = :pinned WHERE id = :id")
    suspend fun updatePinned(id: Long, pinned: Boolean)

    @Query("UPDATE screenshots SET userNote = :note, normalizedNote = :normalizedNote WHERE id = :id")
    suspend fun updateNote(id: Long, note: String, normalizedNote: String)

    @Query("UPDATE screenshots SET isTrashed = :trashed WHERE id IN (:ids)")
    suspend fun markTrashed(ids: List<Long>, trashed: Boolean)

    @Query("SELECT mediaStoreId FROM screenshots WHERE mediaStoreId > 0")
    suspend fun getAllMediaStoreIdsOnce(): List<Long>

    @Query("DELETE FROM screenshots WHERE mediaStoreId IN (:mediaStoreIds)")
    suspend fun deleteByMediaStoreIds(mediaStoreIds: List<Long>)

    // Keep negative mediaStoreIds (manually shared imports stored inside app filesDir).
    @Query("DELETE FROM screenshots WHERE mediaStoreId > 0 AND mediaStoreId NOT IN (:activeMediaStoreIds)")
    suspend fun deleteMissingMedia(activeMediaStoreIds: List<Long>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExtractedItems(items: List<ExtractedItemEntity>)

    @Query("DELETE FROM extracted_items WHERE screenshotId = :screenshotId")
    suspend fun deleteExtractedItems(screenshotId: Long)

    @Query("SELECT * FROM extracted_items WHERE screenshotId = :screenshotId")
    fun observeExtractedItems(screenshotId: Long): Flow<List<ExtractedItemEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Query("SELECT * FROM tags WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun findTagByNormalizedName(normalizedName: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attachTag(crossRef: ScreenshotTagCrossRef)

    @Query("DELETE FROM screenshot_tags WHERE screenshotId = :screenshotId AND tagId = :tagId")
    suspend fun detachTag(screenshotId: Long, tagId: Long)

    @Query(
        """
        SELECT tags.* FROM tags
        INNER JOIN screenshot_tags ON tags.id = screenshot_tags.tagId
        WHERE screenshot_tags.screenshotId = :screenshotId
        ORDER BY tags.name ASC
        """,
    )
    fun observeTagsForScreenshot(screenshotId: Long): Flow<List<TagEntity>>

    @Query(
        """
        SELECT tags.* FROM tags
        INNER JOIN screenshot_tags ON tags.id = screenshot_tags.tagId
        WHERE screenshot_tags.screenshotId = :screenshotId
        ORDER BY tags.name ASC
        """,
    )
    suspend fun getTagsForScreenshotOnce(screenshotId: Long): List<TagEntity>

    @Query("UPDATE screenshots SET normalizedTags = :normalizedTags WHERE id = :screenshotId")
    suspend fun updateNormalizedTags(screenshotId: Long, normalizedTags: String)

    @Transaction
    suspend fun replaceExtractedItems(screenshotId: Long, items: List<ExtractedItemEntity>) {
        deleteExtractedItems(screenshotId)
        if (items.isNotEmpty()) {
            insertExtractedItems(items)
        }
    }
}
