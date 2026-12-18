package com.example.shotbrain.domain.cleanup

import com.example.shotbrain.domain.model.ExtractedItem
import com.example.shotbrain.domain.model.ExtractedItemType
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.domain.model.ScreenshotCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanupAnalyzerTest {

    private val dayMs = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    @Test
    fun protectsPinnedScreenshotsAndWifiPasswords() {
        val pinnedReceipt = snapshot(
            id = 1L,
            category = ScreenshotCategory.RECEIPTS,
            ageDays = 90,
            isPinned = true,
        )
        val oldWifi = snapshot(
            id = 2L,
            category = ScreenshotCategory.CODES_AND_PASSWORDS,
            ageDays = 40,
            items = listOf(ExtractedItem(1L, 2L, ExtractedItemType.WIFI_PASSWORD, "Wi-Fi", "pass123")),
        )
        val oldOtp = snapshot(
            id = 3L,
            category = ScreenshotCategory.CODES_AND_PASSWORDS,
            ageDays = 10,
            sizeBytes = 500_000L,
            items = listOf(ExtractedItem(2L, 3L, ExtractedItemType.OTP_OR_CODE, "Код", "491022")),
        )

        val summary = CleanupAnalyzer.analyze(
            items = listOf(pinnedReceipt, oldWifi, oldOtp),
            policy = CleanupPolicy(otpRetentionDays = 7),
            nowEpochMs = now,
        )

        assertEquals(1, summary.candidates.size)
        assertEquals(3L, summary.candidates.first().screenshot.id)
        assertEquals(CleanupReason.EXPIRED_CODE, summary.candidates.first().reason)
        assertEquals(500_000L, summary.totalReclaimableBytes)
    }

    @Test
    fun clustersVisualDuplicatesKeepingHighestResolutionCopy() {
        val hiRes = snapshot(
            id = 10L,
            category = ScreenshotCategory.OTHER,
            ageDays = 1,
            width = 1440,
            height = 3120,
            dHash = 0b1010_1100_0011_1111L,
        )
        val lowResCopy = snapshot(
            id = 11L,
            category = ScreenshotCategory.OTHER,
            ageDays = 1,
            width = 720,
            height = 1560,
            sizeBytes = 350_000L,
            dHash = 0b1010_1100_0011_1110L, // Hamming distance = 1
        )

        val summary = CleanupAnalyzer.analyze(
            items = listOf(hiRes, lowResCopy),
            policy = CleanupPolicy(duplicateHammingThreshold = 6),
            nowEpochMs = now,
        )

        assertEquals(1, summary.candidates.size)
        assertEquals(11L, summary.candidates.first().screenshot.id)
        assertEquals(CleanupReason.DUPLICATE, summary.candidates.first().reason)
        assertFalse(summary.candidates.any { it.screenshot.id == 10L })
    }

    @Test
    fun detectsExpiredTicketsAndOldReceiptsAndNoText() {
        val expiredTicket = snapshot(
            id = 20L,
            category = ScreenshotCategory.TICKETS,
            ageDays = 5,
            items = listOf(
                ExtractedItem(
                    id = 1L,
                    screenshotId = 20L,
                    type = ExtractedItemType.EVENT_DATE,
                    label = "Событие",
                    value = "01.12",
                    secondaryValue = (now - 4 * dayMs).toString(),
                ),
            ),
        )
        val futureTicket = snapshot(
            id = 21L,
            category = ScreenshotCategory.TICKETS,
            ageDays = 1,
            items = listOf(
                ExtractedItem(
                    id = 2L,
                    screenshotId = 21L,
                    type = ExtractedItemType.EVENT_DATE,
                    label = "Событие",
                    value = "25.12",
                    secondaryValue = (now + 5 * dayMs).toString(),
                ),
            ),
        )
        val oldNoText = snapshot(id = 22L, category = ScreenshotCategory.NO_TEXT, ageDays = 45)

        val summary = CleanupAnalyzer.analyze(
            items = listOf(expiredTicket, futureTicket, oldNoText),
            policy = CleanupPolicy(noTextRetentionDays = 30, expiredTicketGraceDays = 2),
            nowEpochMs = now,
        )

        assertTrue(summary.candidates.any { it.screenshot.id == 20L && it.reason == CleanupReason.EXPIRED_TICKET })
        assertTrue(summary.candidates.any { it.screenshot.id == 22L && it.reason == CleanupReason.OLD_NO_TEXT })
        assertFalse(summary.candidates.any { it.screenshot.id == 21L })
    }

    private fun snapshot(
        id: Long,
        category: ScreenshotCategory,
        ageDays: Int,
        isPinned: Boolean = false,
        width: Int = 1080,
        height: Int = 1920,
        sizeBytes: Long = 400_000L,
        dHash: Long? = null,
        items: List<ExtractedItem> = emptyList(),
    ): CleanupSnapshot = CleanupSnapshot(
        screenshot = Screenshot(
            id = id,
            mediaStoreId = id + 1000L,
            contentUri = "content://media/$id",
            displayName = "shot_$id.png",
            relativePath = "Pictures/Screenshots/",
            capturedAtEpochMs = now - ageDays * dayMs,
            sizeBytes = sizeBytes,
            widthPx = width,
            heightPx = height,
            ocrText = "",
            qrPayload = "",
            userNote = "",
            category = category,
            indexState = IndexState.INDEXED,
            isPinned = isPinned,
            isTrashed = false,
        ),
        perceptualHash = dHash,
        extractedItems = items,
    )
}
