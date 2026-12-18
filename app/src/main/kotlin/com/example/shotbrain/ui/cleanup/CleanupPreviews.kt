package com.example.shotbrain.ui.cleanup

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.shotbrain.domain.cleanup.CleanupCandidate
import com.example.shotbrain.domain.cleanup.CleanupReason
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.ui.theme.ArchiveTheme

private val sampleCleanupCandidates = listOf(
    CleanupCandidate(
        screenshot = Screenshot(
            id = 11L,
            mediaStoreId = 201L,
            contentUri = "preview://otp_old",
            displayName = "OTP_код_банка.png",
            relativePath = "Pictures/Screenshots/",
            capturedAtEpochMs = 1_796_000_000_000L,
            sizeBytes = 640_000L,
            widthPx = 1080,
            heightPx = 1920,
            ocrText = "Код подтверждения 491022",
            qrPayload = "",
            userNote = "",
            category = ScreenshotCategory.CODES_AND_PASSWORDS,
            indexState = IndexState.INDEXED,
            isPinned = false,
            isTrashed = false,
        ),
        reason = CleanupReason.EXPIRED_CODE,
        perceptualHash = 1234L,
    ),
    CleanupCandidate(
        screenshot = Screenshot(
            id = 12L,
            mediaStoreId = 202L,
            contentUri = "preview://dup",
            displayName = "Чек_копия.png",
            relativePath = "Pictures/Screenshots/",
            capturedAtEpochMs = 1_795_000_000_000L,
            sizeBytes = 1_450_000L,
            widthPx = 1080,
            heightPx = 1920,
            ocrText = "ИТОГО: 990 ₽",
            qrPayload = "",
            userNote = "",
            category = ScreenshotCategory.RECEIPTS,
            indexState = IndexState.INDEXED,
            isPinned = false,
            isTrashed = false,
        ),
        reason = CleanupReason.DUPLICATE,
        perceptualHash = 1235L,
    ),
)

@Preview(name = "Cleanup Queue Light", showBackground = true, widthDp = 392, heightDp = 844)
@Composable
private fun CleanupQueueLightPreview() {
    ArchiveTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CleanupScreen(
                state = CleanupUiState(
                    mode = CleanupMode.QUEUE,
                    candidates = sampleCleanupCandidates,
                    visibleCandidates = sampleCleanupCandidates,
                    countByReason = mapOf(
                        CleanupReason.EXPIRED_CODE to 1,
                        CleanupReason.DUPLICATE to 1,
                    ),
                    totalReclaimableBytes = 2_090_000L,
                ),
                onModeChange = {},
                onReasonChange = {},
                onTrashIds = {},
                onSkip = {},
                onPinAndKeep = {},
                onToggleSelect = {},
                onSelectAllVisible = {},
                onOpenScreenshot = {},
            )
        }
    }
}

@Preview(
    name = "Cleanup Grid Dark",
    showBackground = true,
    widthDp = 392,
    heightDp = 844,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun CleanupGridDarkPreview() {
    ArchiveTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CleanupScreen(
                state = CleanupUiState(
                    mode = CleanupMode.GRID,
                    candidates = sampleCleanupCandidates,
                    visibleCandidates = sampleCleanupCandidates,
                    countByReason = mapOf(
                        CleanupReason.EXPIRED_CODE to 1,
                        CleanupReason.DUPLICATE to 1,
                    ),
                    totalReclaimableBytes = 2_090_000L,
                    selectedIds = setOf(11L),
                ),
                onModeChange = {},
                onReasonChange = {},
                onTrashIds = {},
                onSkip = {},
                onPinAndKeep = {},
                onToggleSelect = {},
                onSelectAllVisible = {},
                onOpenScreenshot = {},
            )
        }
    }
}
