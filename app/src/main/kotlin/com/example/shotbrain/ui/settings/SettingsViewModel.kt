package com.example.shotbrain.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.shotbrain.BuildConfig
import com.example.shotbrain.data.local.dao.ScreenshotDao
import com.example.shotbrain.data.media.MediaStoreScanner
import com.example.shotbrain.data.settings.ArchivePreferences
import com.example.shotbrain.data.settings.ArchiveSettings
import com.example.shotbrain.data.update.AppUpdateState
import com.example.shotbrain.data.update.UpdateCoordinator
import com.example.shotbrain.data.worker.IndexScheduler
import com.example.shotbrain.data.worker.IndexingCoordinator
import com.example.shotbrain.domain.model.IndexState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: ArchiveSettings = ArchiveSettings(),
    val discoveredFolders: List<String> = emptyList(),
    val totalActiveCount: Int = 0,
    val indexedCount: Int = 0,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val lastIndexingError: String? = null,
    val databaseSizeBytes: Long = 0L,
    val isIndexingPaused: Boolean = false,
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val githubRepo: String = BuildConfig.GITHUB_REPO,
    val updateState: AppUpdateState = AppUpdateState.Idle,
)

class SettingsViewModel(
    private val screenshotDao: ScreenshotDao,
    private val preferences: ArchivePreferences,
    private val scanner: MediaStoreScanner,
    private val indexScheduler: IndexScheduler,
    private val indexingCoordinator: IndexingCoordinator,
    private val updateCoordinator: UpdateCoordinator,
    private val databaseSizeProvider: () -> Long,
) : ViewModel() {

    private val discoveredFoldersFlow = MutableStateFlow<List<String>>(emptyList())

    private val statsFlow = combine(
        screenshotDao.observeCountAllActive(),
        screenshotDao.observeCountByIndexState(IndexState.INDEXED),
        screenshotDao.observeCountByIndexState(IndexState.PENDING),
        screenshotDao.observeCountByIndexState(IndexState.FAILED),
        indexingCoordinator.lastError,
    ) { total, indexed, pending, failed, lastError ->
        IndexStats(total, indexed, pending, failed, lastError)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences.settingsFlow,
        discoveredFoldersFlow,
        statsFlow,
        indexingCoordinator.isPaused,
        updateCoordinator.state,
    ) { settings, folders, stats, paused, updateState ->
        SettingsUiState(
            settings = settings,
            discoveredFolders = folders,
            totalActiveCount = stats.total,
            indexedCount = stats.indexed,
            pendingCount = stats.pending,
            failedCount = stats.failed,
            lastIndexingError = stats.lastError,
            databaseSizeBytes = databaseSizeProvider(),
            isIndexingPaused = paused,
            currentVersion = BuildConfig.VERSION_NAME,
            githubRepo = BuildConfig.GITHUB_REPO,
            updateState = updateState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    init {
        refreshFolders()
    }

    fun refreshFolders() {
        viewModelScope.launch {
            discoveredFoldersFlow.value = scanner.discoverFolders()
        }
    }

    fun onToggleChargingOnly(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setIndexOnlyWhenCharging(enabled)
        }
    }

    fun onToggleSemanticSearch(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setSemanticSearchEnabled(enabled)
        }
    }

    fun onToggleAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setAutoCheckUpdates(enabled)
        }
    }

    fun onCheckUpdates() {
        updateCoordinator.checkForUpdates(silent = false)
    }

    fun onDownloadUpdate() {
        updateCoordinator.startDownloadAndInstall()
    }

    fun onCancelDownload() {
        updateCoordinator.cancelDownload()
    }

    fun onInstallUpdate() {
        updateCoordinator.retryInstallIfReady()
    }

    fun onToggleExtraFolder(folderPath: String) {
        viewModelScope.launch {
            preferences.toggleExtraFolder(folderPath)
            val charging = preferences.currentSettings().indexOnlyWhenCharging
            indexScheduler.enqueueSyncAndIndex(requiresCharging = charging, forceReplace = true)
        }
    }

    fun onSetOtpRetention(days: Int) {
        viewModelScope.launch { preferences.setOtpRetentionDays(days) }
    }

    fun onSetReceiptRetention(days: Int) {
        viewModelScope.launch { preferences.setReceiptRetentionDays(days) }
    }

    fun onSetNoTextRetention(days: Int) {
        viewModelScope.launch { preferences.setNoTextRetentionDays(days) }
    }

    fun onToggleIndexingPause() {
        val paused = indexingCoordinator.togglePause()
        if (!paused) {
            viewModelScope.launch {
                val charging = preferences.currentSettings().indexOnlyWhenCharging
                indexScheduler.enqueueSyncAndIndex(requiresCharging = charging, forceReplace = true)
            }
        }
    }

    fun onRunSyncNow(onResult: (Int) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { scanner.syncScreenshots() }
            screenshotDao.resetFailedToPending()
            indexingCoordinator.clearError()
            val pending = screenshotDao.countByIndexState(IndexState.PENDING)
            if (pending > 0) {
                indexScheduler.enqueueSyncAndIndex(requiresCharging = false, forceReplace = false)
            }
            onResult(pending)
        }
    }

    fun onReindexAll() {
        viewModelScope.launch {
            screenshotDao.markAllPendingForReindex()
            indexingCoordinator.clearError()
            indexScheduler.enqueueSyncAndIndex(requiresCharging = false, forceReplace = true)
        }
    }

    fun onResetIndex() {
        viewModelScope.launch {
            screenshotDao.clearAllScreenshots()
            indexingCoordinator.clear()
            indexingCoordinator.clearError()
        }
    }

    private data class IndexStats(
        val total: Int,
        val indexed: Int,
        val pending: Int,
        val failed: Int,
        val lastError: String?,
    )

    companion object {
        fun factory(
            screenshotDao: ScreenshotDao,
            preferences: ArchivePreferences,
            scanner: MediaStoreScanner,
            indexScheduler: IndexScheduler,
            indexingCoordinator: IndexingCoordinator,
            updateCoordinator: UpdateCoordinator,
            databaseSizeProvider: () -> Long,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SettingsViewModel(
                        screenshotDao = screenshotDao,
                        preferences = preferences,
                        scanner = scanner,
                        indexScheduler = indexScheduler,
                        indexingCoordinator = indexingCoordinator,
                        updateCoordinator = updateCoordinator,
                        databaseSizeProvider = databaseSizeProvider,
                    ) as T
            }
    }
}
