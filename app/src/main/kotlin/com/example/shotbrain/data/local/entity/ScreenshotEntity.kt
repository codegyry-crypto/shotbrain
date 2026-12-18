package com.example.shotbrain.data.local.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.ScreenshotCategory

@Entity(
    tableName = "screenshots",
    indices = [
        Index(value = ["mediaStoreId"], unique = true),
        Index(value = ["capturedAtEpochMs"]),
        Index(value = ["primaryCategory"]),
        Index(value = ["perceptualHash"]),
        Index(value = ["isTrashed", "isPinned"]),
    ],
)
data class ScreenshotEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val mediaStoreId: Long,
    val contentUri: String,
    val displayName: String,
    val relativePath: String,
    val capturedAtEpochMs: Long,
    val modifiedAtEpochMs: Long,
    val sizeBytes: Long,
    val widthPx: Int,
    val heightPx: Int,
    val contentHash: String,
    val perceptualHash: Long? = null,
    val ocrText: String = "",
    val ocrBlocksJson: String = "",
    val qrPayload: String = "",
    val userNote: String = "",
    val primaryCategory: ScreenshotCategory = ScreenshotCategory.OTHER,
    val isCategoryManual: Boolean = false,
    val indexState: IndexState = IndexState.PENDING,
    val isPinned: Boolean = false,
    val isTrashed: Boolean = false,
    val normalizedSearchText: String = "",
    val normalizedNote: String = "",
    val normalizedTags: String = "",
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB)
    val embeddingBlob: ByteArray? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ScreenshotEntity) return false
        return id == other.id &&
            mediaStoreId == other.mediaStoreId &&
            contentUri == other.contentUri &&
            displayName == other.displayName &&
            relativePath == other.relativePath &&
            capturedAtEpochMs == other.capturedAtEpochMs &&
            modifiedAtEpochMs == other.modifiedAtEpochMs &&
            sizeBytes == other.sizeBytes &&
            widthPx == other.widthPx &&
            heightPx == other.heightPx &&
            contentHash == other.contentHash &&
            perceptualHash == other.perceptualHash &&
            ocrText == other.ocrText &&
            ocrBlocksJson == other.ocrBlocksJson &&
            qrPayload == other.qrPayload &&
            userNote == other.userNote &&
            primaryCategory == other.primaryCategory &&
            isCategoryManual == other.isCategoryManual &&
            indexState == other.indexState &&
            isPinned == other.isPinned &&
            isTrashed == other.isTrashed &&
            normalizedSearchText == other.normalizedSearchText &&
            normalizedNote == other.normalizedNote &&
            normalizedTags == other.normalizedTags &&
            embeddingBlob.contentEquals(other.embeddingBlob)
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + mediaStoreId.hashCode()
        result = 31 * result + contentHash.hashCode()
        result = 31 * result + (embeddingBlob?.contentHashCode() ?: 0)
        return result
    }
}
