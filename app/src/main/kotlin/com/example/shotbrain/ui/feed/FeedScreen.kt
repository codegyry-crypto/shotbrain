package com.example.shotbrain.ui.feed

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.shotbrain.R
import com.example.shotbrain.domain.model.DateFilter
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.ui.components.ArchiveSearchBar
import com.example.shotbrain.ui.components.EmptyArchiveState
import com.example.shotbrain.ui.components.FeedFilter
import com.example.shotbrain.ui.components.FilterChipRow
import com.example.shotbrain.ui.components.ScreenshotCard
import com.example.shotbrain.ui.components.label
import com.example.shotbrain.ui.theme.ArchiveThemeTokens
import java.text.DateFormat
import java.util.Date
import java.util.Locale

data class IndexingBannerState(
    val processed: Int,
    val total: Int,
    val isPaused: Boolean,
)

sealed interface FeedContentState {
    data object Loading : FeedContentState
    data object NeedsPermission : FeedContentState
    data object Error : FeedContentState
    data class Ready(val screenshots: List<Screenshot>) : FeedContentState
}

data class FeedUiState(
    val query: String = "",
    val selectedFilter: FeedFilter = FeedFilter.All,
    val dateFilter: DateFilter = DateFilter.ALL,
    val filterCounts: Map<FeedFilter, Int> = emptyMap(),
    val hasPartialAccess: Boolean = false,
    val indexing: IndexingBannerState? = null,
    val content: FeedContentState = FeedContentState.NeedsPermission,
)

@Composable
fun FeedScreen(
    state: FeedUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (FeedFilter) -> Unit,
    onDateFilterChange: (DateFilter) -> Unit = {},
    onResetFilters: () -> Unit,
    onScreenshotClick: (Long) -> Unit,
    onRequestPermission: () -> Unit,
    onSelectMorePhotos: () -> Unit,
    onToggleIndexingPause: () -> Unit,
    onRetry: () -> Unit,
    availableUpdateVersion: String? = null,
    onOpenUpdate: () -> Unit = {},
    onDismissUpdate: () -> Unit = {},
    autoFocusSearchNonce: Int = 0,
    modifier: Modifier = Modifier,
) {
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(autoFocusSearchNonce) {
        if (autoFocusSearchNonce > 0) {
            try {
                searchFocusRequester.requestFocus()
            } catch (_: IllegalStateException) {
                // FocusRequester not yet attached.
            }
        }
    }
    val dateFormatter = remember {
        DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag("ru-RU"))
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.feed_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            DateFilterMenuButton(
                selected = state.dateFilter,
                onSelect = onDateFilterChange,
            )
        }

        ArchiveSearchBar(
            query = state.query,
            onQueryChange = onQueryChange,
            focusRequester = searchFocusRequester,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(12.dp))

        FilterChipRow(
            selectedFilter = state.selectedFilter,
            onSelectFilter = onFilterChange,
            counts = state.filterCounts,
        )

        if (availableUpdateVersion != null) {
            Spacer(Modifier.height(12.dp))
            UpdateAvailableBanner(
                version = availableUpdateVersion,
                onOpenUpdate = onOpenUpdate,
                onDismiss = onDismissUpdate,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        if (state.hasPartialAccess) {
            Spacer(Modifier.height(12.dp))
            PartialAccessBanner(
                onChooseMore = onSelectMorePhotos,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        state.indexing?.let { banner ->
            Spacer(Modifier.height(12.dp))
            IndexingProgressStrip(
                banner = banner,
                onTogglePause = onToggleIndexingPause,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }

        Spacer(Modifier.height(12.dp))

        when (val content = state.content) {
            FeedContentState.Loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.5.dp,
                    )
                }
            }

            FeedContentState.NeedsPermission -> {
                EmptyArchiveState(
                    title = stringResource(R.string.empty_archive_title),
                    body = stringResource(R.string.empty_archive_body),
                    actionLabel = stringResource(R.string.action_grant_access),
                    onActionClick = onRequestPermission,
                )
            }

            FeedContentState.Error -> {
                EmptyArchiveState(
                    title = stringResource(R.string.error_load_title),
                    body = stringResource(R.string.error_load_body),
                    actionLabel = stringResource(R.string.action_retry),
                    onActionClick = onRetry,
                )
            }

            is FeedContentState.Ready -> {
                if (content.screenshots.isEmpty()) {
                    val hasActiveFilters = state.query.isNotBlank() ||
                        state.selectedFilter != FeedFilter.All ||
                        state.dateFilter != DateFilter.ALL
                    if (hasActiveFilters) {
                        EmptyArchiveState(
                            title = stringResource(R.string.search_results_empty_title),
                            body = stringResource(
                                R.string.search_results_empty_body,
                                state.query.ifBlank { state.selectedFilter.label() },
                            ),
                            actionLabel = stringResource(R.string.action_reset_filters),
                            onActionClick = onResetFilters,
                        )
                    } else {
                        EmptyArchiveState(
                            title = stringResource(R.string.empty_archive_title),
                            body = stringResource(R.string.empty_archive_body),
                            actionLabel = stringResource(R.string.action_grant_access),
                            onActionClick = onRequestPermission,
                        )
                    }
                } else {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Adaptive(minSize = 156.dp),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 4.dp,
                            bottom = 24.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 10.dp,
                    ) {
                        if (state.query.isNotBlank()) {
                            item(span = StaggeredGridItemSpan.FullLine, key = "results_count") {
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.search_results_count,
                                        content.screenshots.size,
                                        content.screenshots.size,
                                    ),
                                    style = ArchiveThemeTokens.textStyles.numericCounter,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(bottom = 4.dp)
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        }

                        items(
                            items = content.screenshots,
                            key = { it.id },
                        ) { screenshot ->
                            val dateLabel = remember(screenshot.capturedAtEpochMs) {
                                dateFormatter.format(Date(screenshot.capturedAtEpochMs))
                            }
                            ScreenshotCard(
                                screenshot = screenshot,
                                highlightQuery = state.query,
                                capturedDateLabel = dateLabel,
                                onClick = { onScreenshotClick(screenshot.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateAvailableBanner(
    version: String,
    onOpenUpdate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.update_available_banner, version),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onOpenUpdate,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_open_update),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(44.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun PartialAccessBanner(
    onChooseMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.partial_access_banner),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = onChooseMore,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_choose_more_photos),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun IndexingProgressStrip(
    banner: IndexingBannerState,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = if (banner.total > 0) {
        (banner.processed.toFloat() / banner.total.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.indexing_progress, banner.processed, banner.total),
                    style = ArchiveThemeTokens.textStyles.numericCounter,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = if (banner.isPaused) {
                            Icons.Outlined.PlayArrow
                        } else {
                            Icons.Outlined.Pause
                        },
                        contentDescription = stringResource(
                            if (banner.isPaused) {
                                R.string.action_resume_indexing
                            } else {
                                R.string.action_pause_indexing
                            },
                        ),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp)
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainer,
            )
        }
    }
}

@Composable
private fun DateFilterMenuButton(
    selected: DateFilter,
    onSelect: (DateFilter) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        TextButton(
            onClick = { expanded = true },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarToday,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected == DateFilter.ALL) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = dateFilterLabel(selected),
                style = MaterialTheme.typography.labelLarge,
                color = if (selected == DateFilter.ALL) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DateFilter.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(dateFilterLabel(option)) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun dateFilterLabel(filter: DateFilter): String = when (filter) {
    DateFilter.ALL -> stringResource(R.string.date_all)
    DateFilter.TODAY -> stringResource(R.string.date_today)
    DateFilter.LAST_7_DAYS -> stringResource(R.string.date_7_days)
    DateFilter.LAST_30_DAYS -> stringResource(R.string.date_30_days)
}
