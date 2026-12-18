package com.example.shotbrain.data.worker

import com.example.shotbrain.ui.feed.IndexingBannerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class IndexingCoordinator {

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _bannerState = MutableStateFlow<IndexingBannerState?>(null)
    val bannerState: StateFlow<IndexingBannerState?> = _bannerState.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun updateProgress(processed: Int, total: Int) {
        if (total <= 0 || processed >= total) {
            _bannerState.value = null
        } else {
            _bannerState.value = IndexingBannerState(
                processed = processed,
                total = total,
                isPaused = _isPaused.value,
            )
        }
    }

    fun reportError(message: String?) {
        _lastError.value = message
    }

    fun clearError() {
        _lastError.value = null
    }

    fun clear() {
        _bannerState.value = null
    }

    fun togglePause(): Boolean {
        val next = !_isPaused.value
        _isPaused.value = next
        _bannerState.value = _bannerState.value?.copy(isPaused = next)
        return next
    }
}
