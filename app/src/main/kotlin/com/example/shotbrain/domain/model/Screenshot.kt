package com.example.shotbrain.domain.model

enum class ScreenshotCategory {
    CODES_AND_PASSWORDS,
    QR_AND_BARCODES,
    RECEIPTS,
    ADDRESSES,
    LINKS,
    TICKETS,
    CHATS,
    NO_TEXT,
    OTHER,
}

enum class ExtractedItemType {
    WIFI_PASSWORD,
    OTP_OR_CODE,
    PHONE,
    URL,
    EMAIL,
    ADDRESS,
    EVENT_DATE,
    PRICE_TOTAL,
    QR_RAW,
}

enum class IndexState {
    PENDING,
    INDEXED,
    FAILED,
}

data class ExtractedItem(
    val id: Long = 0L,
    val screenshotId: Long,
    val type: ExtractedItemType,
    val label: String,
    val value: String,
    val secondaryValue: String? = null,
)

data class Tag(
    val id: Long = 0L,
    val name: String,
)

enum class DateFilter {
    ALL,
    TODAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
}

data class Screenshot(
    val id: Long,
    val mediaStoreId: Long,
    val contentUri: String,
    val displayName: String,
    val relativePath: String,
    val capturedAtEpochMs: Long,
    val sizeBytes: Long,
    val widthPx: Int,
    val heightPx: Int,
    val ocrText: String,
    val ocrLines: List<OcrLine> = emptyList(),
    val qrPayload: String,
    val userNote: String,
    val category: ScreenshotCategory,
    val isCategoryManual: Boolean = false,
    val indexState: IndexState,
    val isPinned: Boolean,
    val isTrashed: Boolean,
    val matchedSnippet: String? = null,
    val tags: List<Tag> = emptyList(),
    val extractedItems: List<ExtractedItem> = emptyList(),
) {
    val aspectRatio: Float
        get() = if (widthPx > 0 && heightPx > 0) {
            (widthPx.toFloat() / heightPx.toFloat()).coerceIn(0.45f, 1.8f)
        } else {
            0.56f
        }
}
