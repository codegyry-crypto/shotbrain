package com.example.shotbrain.domain.cleanup

import com.example.shotbrain.domain.model.ExtractedItem
import com.example.shotbrain.domain.model.ExtractedItemType
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.domain.model.ScreenshotCategory

enum class CleanupReason {
    DUPLICATE,
    EXPIRED_CODE,
    EXPIRED_TICKET,
    OLD_RECEIPT,
    OLD_NO_TEXT,
}

data class CleanupPolicy(
    val otpRetentionDays: Int = 7,
    val receiptRetentionDays: Int = 30,
    val noTextRetentionDays: Int = 30,
    val expiredTicketGraceDays: Int = 2,
    val duplicateHammingThreshold: Int = PerceptualHash.DEFAULT_DUPLICATE_THRESHOLD,
)

data class CleanupCandidate(
    val screenshot: Screenshot,
    val reason: CleanupReason,
    val perceptualHash: Long?,
)

data class CleanupSnapshot(
    val screenshot: Screenshot,
    val perceptualHash: Long?,
    val extractedItems: List<ExtractedItem>,
)

data class CleanupSummary(
    val candidates: List<CleanupCandidate>,
    val totalReclaimableBytes: Long,
    val countByReason: Map<CleanupReason, Int>,
)

object CleanupAnalyzer {

    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun analyze(
        items: List<CleanupSnapshot>,
        policy: CleanupPolicy,
        nowEpochMs: Long,
    ): CleanupSummary {
        val active = items.filter { !it.screenshot.isTrashed }
        val flaggedIds = HashSet<Long>()
        val candidates = mutableListOf<CleanupCandidate>()

        // 1. Visual duplicate clustering via 64-bit dHash.
        // Keep the pinned or highest-resolution copy; flag redundant unpinned copies.
        val hashed = active.filter { it.perceptualHash != null }
        val visited = HashSet<Long>()
        for (i in hashed.indices) {
            val anchor = hashed[i]
            if (!visited.add(anchor.screenshot.id)) continue

            val cluster = mutableListOf(anchor)
            val anchorHash = anchor.perceptualHash!!
            for (j in i + 1 until hashed.size) {
                val other = hashed[j]
                if (other.screenshot.id in visited) continue
                val dist = PerceptualHash.hammingDistance(anchorHash, other.perceptualHash!!)
                if (dist <= policy.duplicateHammingThreshold) {
                    visited += other.screenshot.id
                    cluster += other
                }
            }

            if (cluster.size > 1) {
                val keeper = cluster.maxWith(
                    compareBy<CleanupSnapshot> { it.screenshot.isPinned }
                        .thenBy { it.screenshot.widthPx.toLong() * it.screenshot.heightPx.toLong() }
                        .thenByDescending { it.screenshot.capturedAtEpochMs },
                )
                for (member in cluster) {
                    if (member.screenshot.id != keeper.screenshot.id && !member.screenshot.isPinned) {
                        if (flaggedIds.add(member.screenshot.id)) {
                            candidates += CleanupCandidate(
                                screenshot = member.screenshot,
                                reason = CleanupReason.DUPLICATE,
                                perceptualHash = member.perceptualHash,
                            )
                        }
                    }
                }
            }
        }

        // 2. Age & TTL rules (never touch pinned screenshots or Wi-Fi passwords).
        for (entry in active) {
            val shot = entry.screenshot
            if (shot.isPinned || shot.id in flaggedIds) continue
            val ageMs = (nowEpochMs - shot.capturedAtEpochMs).coerceAtLeast(0L)
            val types = entry.extractedItems.map { it.type }.toSet()

            val reason: CleanupReason? = when {
                shot.category == ScreenshotCategory.CODES_AND_PASSWORDS &&
                    ExtractedItemType.WIFI_PASSWORD !in types &&
                    ageMs >= policy.otpRetentionDays * DAY_MS -> CleanupReason.EXPIRED_CODE

                (shot.category == ScreenshotCategory.TICKETS || shot.category == ScreenshotCategory.QR_AND_BARCODES) &&
                    isExpiredEventOrQr(entry, nowEpochMs, policy) -> CleanupReason.EXPIRED_TICKET

                shot.category == ScreenshotCategory.RECEIPTS &&
                    ageMs >= policy.receiptRetentionDays * DAY_MS -> CleanupReason.OLD_RECEIPT

                shot.category == ScreenshotCategory.NO_TEXT &&
                    ageMs >= policy.noTextRetentionDays * DAY_MS -> CleanupReason.OLD_NO_TEXT

                else -> null
            }

            if (reason != null && flaggedIds.add(shot.id)) {
                candidates += CleanupCandidate(
                    screenshot = shot,
                    reason = reason,
                    perceptualHash = entry.perceptualHash,
                )
            }
        }

        val sorted = candidates.sortedByDescending { it.screenshot.sizeBytes }
        return CleanupSummary(
            candidates = sorted,
            totalReclaimableBytes = sorted.sumOf { it.screenshot.sizeBytes.coerceAtLeast(0L) },
            countByReason = sorted.groupingBy { it.reason }.eachCount(),
        )
    }

    private fun isExpiredEventOrQr(
        entry: CleanupSnapshot,
        nowEpochMs: Long,
        policy: CleanupPolicy,
    ): Boolean {
        val eventEpochs = entry.extractedItems
            .filter { it.type == ExtractedItemType.EVENT_DATE }
            .mapNotNull { it.secondaryValue?.toLongOrNull() }

        if (eventEpochs.isNotEmpty()) {
            val latestEvent = eventEpochs.max()
            return nowEpochMs >= latestEvent + policy.expiredTicketGraceDays * DAY_MS
        }

        val ageMs = (nowEpochMs - entry.screenshot.capturedAtEpochMs).coerceAtLeast(0L)
        return ageMs >= policy.receiptRetentionDays * DAY_MS
    }
}
