package com.example.shotbrain.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.shotbrain.data.worker.IndexScheduler
import com.example.shotbrain.data.worker.IndexingCoordinator
import com.example.shotbrain.domain.model.DateFilter
import com.example.shotbrain.domain.repository.MediaRepository
import com.example.shotbrain.ui.components.FeedFilter
import com.example.shotbrain.ui.permissions.MediaAccessLevel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class FeedViewModel(
    private val repository: MediaRepository,
    private val indexingCoordinator: IndexingCoordinator,
    private val indexScheduler: IndexScheduler,
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val filterFlow = MutableStateFlow<FeedFilter>(FeedFilter.All)
    private val dateFilterFlow = MutableStateFlow(DateFilter.ALL)
    private val accessLevelFlow = MutableStateFlow(MediaAccessLevel.NONE)

    private val resultsFlow = combine(
        queryFlow.debounce(120L),
        filterFlow,
        dateFilterFlow,
        accessLevelFlow,
    ) { query, filter, dateFilter, access ->
        QueryParams(query, filter, dateFilter, access)
    }.flatMapLatest { params ->
        if (params.access == MediaAccessLevel.NONE) {
            flowOf(FeedContentState.NeedsPermission)
        } else {
            val category = (params.filter as? FeedFilter.ByCategory)?.category
            val pinnedOnly = params.filter is FeedFilter.Pinned
            repository.observeFeed(
                query = params.query,
                category = category,
                pinnedOnly = pinnedOnly,
                dateFilter = params.dateFilter,
            )
                .map<_, FeedContentState> { FeedContentState.Ready(it) }
                .catch { emit(FeedContentState.Error) }
        }
    }

    private val countsFlow = combine(
        repository.observeTotalActiveCount(),
        repository.observePinnedCount(),
        repository.observeCategoryCounts(),
    ) { total, pinned, byCategory ->
        buildMap<FeedFilter, Int> {
            put(FeedFilter.All, total)
            put(FeedFilter.Pinned, pinned)
            byCategory.forEach { (category, count) ->
                put(FeedFilter.ByCategory(category), count)
            }
        }
    }

    val uiState: StateFlow<FeedUiState> = combine(
        queryFlow,
        filterFlow,
        dateFilterFlow,
        accessLevelFlow,
        indexingCoordinator.bannerState,
        resultsFlow,
        countsFlow,
    ) { values ->
        val query = values[0] as String
        val filter = values[1] as FeedFilter
        val dateFilter = values[2] as DateFilter
        val access = values[3] as MediaAccessLevel
        val indexing = values[4] as IndexingBannerState?
        val content = values[5] as FeedContentState
        @Suppress("UNCHECKED_CAST")
        val counts = values[6] as Map<FeedFilter, Int>

        FeedUiState(
            query = query,
            selectedFilter = filter,
            dateFilter = dateFilter,
            filterCounts = counts,
            hasPartialAccess = access == MediaAccessLevel.PARTIAL,
            indexing = indexing,
            content = content,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FeedUiState(content = FeedContentState.Loading),
    )

    fun onAccessUpdated(level: MediaAccessLevel) {
        accessLevelFlow.value = level
        if (level != MediaAccessLevel.NONE) {
            syncGallery()
        }
    }

    fun syncGallery() {
        viewModelScope.launch {
            try {
                repository.syncFromMediaStore()
            } catch (_: SecurityException) {
                // Permission can be revoked while app is backgrounded.
            }
        }
    }

    fun onToggleIndexingPause() {
        val paused = indexingCoordinator.togglePause()
        if (!paused) {
            indexScheduler.enqueueSyncAndIndex()
        }
    }

    fun onQueryChange(value: String) {
        queryFlow.value = value
    }

    fun onFilterChange(filter: FeedFilter) {
        filterFlow.value = filter
    }

    fun onDateFilterChange(filter: DateFilter) {
        dateFilterFlow.value = filter
    }

    fun onResetFilters() {
        queryFlow.value = ""
        filterFlow.value = FeedFilter.All
        dateFilterFlow.value = DateFilter.ALL
    }

    private data class QueryParams(
        val query: String,
        val filter: FeedFilter,
        val dateFilter: DateFilter,
        val access: MediaAccessLevel,
    )

    companion object {
        fun factory(
            repository: MediaRepository,
            indexingCoordinator: IndexingCoordinator,
            indexScheduler: IndexScheduler,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FeedViewModel(repository, indexingCoordinator, indexScheduler) as T
            }
    }
}
