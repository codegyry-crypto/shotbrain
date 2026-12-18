package com.example.shotbrain.ui.cleanup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.shotbrain.data.local.dao.ScreenshotDao
import com.example.shotbrain.data.local.entity.ExtractedItemEntity
import com.example.shotbrain.data.local.entity.ScreenshotEntity
import com.example.shotbrain.data.settings.ArchivePreferences
import com.example.shotbrain.domain.cleanup.CleanupAnalyzer
import com.example.shotbrain.domain.cleanup.CleanupCandidate
import com.example.shotbrain.domain.cleanup.CleanupReason
import com.example.shotbrain.domain.cleanup.CleanupSnapshot
import com.example.shotbrain.domain.model.ExtractedItem
import com.example.shotbrain.domain.model.Screenshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CleanupMode {
    QUEUE,
    GRID,
}

data class CleanupUiState(
    val mode: CleanupMode = CleanupMode.QUEUE,
    val selectedReason: CleanupReason? = null,
    val candidates: List<CleanupCandidate> = emptyList(),
    val visibleCandidates: List<CleanupCandidate> = emptyList(),
    val countByReason: Map<CleanupReason, Int> = emptyMap(),
    val totalReclaimableBytes: Long = 0L,
    val selectedIds: Set<Long> = emptySet(),
    val skippedIds: Set<Long> = emptySet(),
)

class CleanupViewModel(
    private val screenshotDao: ScreenshotDao,
    private val preferences: ArchivePreferences,
) : ViewModel() {

    private val modeFlow = MutableStateFlow(CleanupMode.QUEUE)
    private val reasonFlow = MutableStateFlow<CleanupReason?>(null)
    private val selectedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())
    private val skippedIdsFlow = MutableStateFlow<Set<Long>>(emptySet())

    private val summaryFlow = combine(
        screenshotDao.observeAll(category = null, pinnedOnly = false),
        screenshotDao.observeAllExtractedItems(),
        preferences.settingsFlow,
    ) { screenshots, items, settings ->
        val itemsByShot = items.groupBy { it.screenshotId }
        val snapshots = screenshots.map { entity ->
            CleanupSnapshot(
                screenshot = entity.toDomainBrief(),
                perceptualHash = entity.perceptualHash,
                extractedItems = itemsByShot[entity.id].orEmpty().map { it.toDomain() },
            )
        }
        CleanupAnalyzer.analyze(
            items = snapshots,
            policy = settings.cleanupPolicy,
            nowEpochMs = System.currentTimeMillis(),
        )
    }

    val uiState: StateFlow<CleanupUiState> = combine(
        summaryFlow,
        modeFlow,
        reasonFlow,
        selectedIdsFlow,
        skippedIdsFlow,
    ) { summary, mode, reason, selectedIds, skippedIds ->
        val unskipped = summary.candidates.filter { it.screenshot.id !in skippedIds }
        val visible = if (reason == null) unskipped else unskipped.filter { it.reason == reason }
        val validSelection = selectedIds.intersect(visible.map { it.screenshot.id }.toSet())

        CleanupUiState(
            mode = mode,
            selectedReason = reason,
            candidates = unskipped,
            visibleCandidates = visible,
            countByReason = unskipped.groupingBy { it.reason }.eachCount(),
            totalReclaimableBytes = unskipped.sumOf { it.screenshot.sizeBytes.coerceAtLeast(0L) },
            selectedIds = validSelection,
            skippedIds = skippedIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CleanupUiState(),
    )

    fun onModeChange(mode: CleanupMode) {
        modeFlow.value = mode
        if (mode == CleanupMode.QUEUE) {
            selectedIdsFlow.value = emptySet()
        }
    }

    fun onReasonChange(reason: CleanupReason?) {
        reasonFlow.value = reason
        selectedIdsFlow.value = emptySet()
    }

    fun onSkip(screenshotId: Long) {
        skippedIdsFlow.value = skippedIdsFlow.value + screenshotId
    }

    fun onPinAndKeep(screenshotId: Long) {
        viewModelScope.launch {
            screenshotDao.updatePinned(screenshotId, pinned = true)
        }
    }

    fun onToggleSelect(screenshotId: Long) {
        val current = selectedIdsFlow.value
        selectedIdsFlow.value = if (screenshotId in current) {
            current - screenshotId
        } else {
            current + screenshotId
        }
    }

    fun onSelectAllVisible() {
        val visibleIds = uiState.value.visibleCandidates.map { it.screenshot.id }.toSet()
        selectedIdsFlow.value = if (selectedIdsFlow.value.size == visibleIds.size) {
            emptySet()
        } else {
            visibleIds
        }
    }

    fun clearSelection() {
        selectedIdsFlow.value = emptySet()
    }

    companion object {
        fun factory(
            screenshotDao: ScreenshotDao,
            preferences: ArchivePreferences,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    CleanupViewModel(screenshotDao, preferences) as T
            }
    }
}

private fun ScreenshotEntity.toDomainBrief(): Screenshot = Screenshot(
    id = id,
    mediaStoreId = mediaStoreId,
    contentUri = contentUri,
    displayName = displayName,
    relativePath = relativePath,
    capturedAtEpochMs = capturedAtEpochMs,
    sizeBytes = sizeBytes,
    widthPx = widthPx,
    heightPx = heightPx,
    ocrText = ocrText,
    qrPayload = qrPayload,
    userNote = userNote,
    category = primaryCategory,
    indexState = indexState,
    isPinned = isPinned,
    isTrashed = isTrashed,
)

private fun ExtractedItemEntity.toDomain(): ExtractedItem = ExtractedItem(
    id = id,
    screenshotId = screenshotId,
    type = type,
    label = label,
    value = value,
    secondaryValue = secondaryValue,
)
