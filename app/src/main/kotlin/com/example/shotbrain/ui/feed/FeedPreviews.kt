package com.example.shotbrain.ui.feed

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.ui.components.FeedFilter
import com.example.shotbrain.ui.theme.ArchiveTheme

private val sampleScreenshots = listOf(
    Screenshot(
        id = 1L,
        mediaStoreId = 101L,
        contentUri = "preview://wifi",
        displayName = "Wi-Fi на кухне",
        relativePath = "Pictures/Screenshots/",
        capturedAtEpochMs = 1_797_600_000_000L,
        sizeBytes = 412_000L,
        widthPx = 1080,
        heightPx = 1520,
        ocrText = "Сеть: DomRu-5G\nПароль от роутера: 94kT-71pM",
        qrPayload = "",
        userNote = "Роутер у Серёги",
        category = ScreenshotCategory.CODES_AND_PASSWORDS,
        indexState = IndexState.INDEXED,
        isPinned = true,
        isTrashed = false,
    ),
    Screenshot(
        id = 2L,
        mediaStoreId = 102L,
        contentUri = "preview://intercom",
        displayName = "Домофон подъезд 3",
        relativePath = "Pictures/Screenshots/",
        capturedAtEpochMs = 1_797_510_000_000L,
        sizeBytes = 289_000L,
        widthPx = 1080,
        heightPx = 1180,
        ocrText = "Подъезд 3, код домофона #4829, 6 этаж налево",
        qrPayload = "",
        userNote = "",
        category = ScreenshotCategory.ADDRESSES,
        indexState = IndexState.INDEXED,
        isPinned = false,
        isTrashed = false,
    ),
    Screenshot(
        id = 3L,
        mediaStoreId = 103L,
        contentUri = "preview://pharmacy",
        displayName = "Чек из аптеки",
        relativePath = "Pictures/Screenshots/",
        capturedAtEpochMs = 1_797_420_000_000L,
        sizeBytes = 530_000L,
        widthPx = 1080,
        heightPx = 1920,
        ocrText = "Аптека 36.6\nИбупрофен 400 мг — 215 ₽\nВитамин D3 — 640 ₽\nИТОГО: 855 ₽",
        qrPayload = "",
        userNote = "",
        category = ScreenshotCategory.RECEIPTS,
        indexState = IndexState.INDEXED,
        isPinned = false,
        isTrashed = false,
    ),
    Screenshot(
        id = 4L,
        mediaStoreId = 104L,
        contentUri = "preview://train",
        displayName = "Билет на поезд 022А",
        relativePath = "Pictures/Screenshots/",
        capturedAtEpochMs = 1_797_300_000_000L,
        sizeBytes = 610_000L,
        widthPx = 1080,
        heightPx = 1600,
        ocrText = "Москва — Санкт-Петербург\nВагон 07, место 14\nОтправление 24.12 в 23:55",
        qrPayload = "",
        userNote = "Посадка с Ленинградского",
        category = ScreenshotCategory.TICKETS,
        indexState = IndexState.INDEXED,
        isPinned = true,
        isTrashed = false,
    ),
)

@Composable
private fun PreviewHost(
    darkTheme: Boolean,
    state: FeedUiState,
) {
    ArchiveTheme(darkTheme = darkTheme, reducedMotion = false) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            FeedScreen(
                state = state,
                onQueryChange = {},
                onFilterChange = {},
                onResetFilters = {},
                onScreenshotClick = {},
                onRequestPermission = {},
                onSelectMorePhotos = {},
                onToggleIndexingPause = {},
                onRetry = {},
            )
        }
    }
}

@Preview(name = "Populated Light", showBackground = true, widthDp = 392, heightDp = 844)
@Composable
private fun FeedPopulatedLightPreview() {
    PreviewHost(
        darkTheme = false,
        state = FeedUiState(content = FeedContentState.Ready(sampleScreenshots)),
    )
}

@Preview(
    name = "Populated Dark",
    showBackground = true,
    widthDp = 392,
    heightDp = 844,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun FeedPopulatedDarkPreview() {
    PreviewHost(
        darkTheme = true,
        state = FeedUiState(content = FeedContentState.Ready(sampleScreenshots)),
    )
}

@Preview(name = "Search Highlight Light", showBackground = true, widthDp = 392, heightDp = 844)
@Composable
private fun FeedSearchHighlightLightPreview() {
    val searchHit = sampleScreenshots.first().copy(
        matchedSnippet = "…Пароль от роутера: 94kT-71pM",
    )
    PreviewHost(
        darkTheme = false,
        state = FeedUiState(
            query = "пароль",
            content = FeedContentState.Ready(listOf(searchHit)),
        ),
    )
}

@Preview(name = "Partial Access + Indexing", showBackground = true, widthDp = 392, heightDp = 844)
@Composable
private fun FeedIndexingPartialPreview() {
    PreviewHost(
        darkTheme = false,
        state = FeedUiState(
            hasPartialAccess = true,
            indexing = IndexingBannerState(processed = 37, total = 124, isPaused = false),
            content = FeedContentState.Ready(sampleScreenshots),
        ),
    )
}

@Preview(name = "Empty Permission Light", showBackground = true, widthDp = 392, heightDp = 844)
@Composable
private fun FeedEmptyPermissionPreview() {
    PreviewHost(
        darkTheme = false,
        state = FeedUiState(content = FeedContentState.NeedsPermission),
    )
}

@Preview(name = "Empty Search Dark", showBackground = true, widthDp = 392, heightDp = 844)
@Composable
private fun FeedEmptySearchDarkPreview() {
    PreviewHost(
        darkTheme = true,
        state = FeedUiState(
            query = "велосипед",
            selectedFilter = FeedFilter.ByCategory(ScreenshotCategory.RECEIPTS),
            content = FeedContentState.Ready(emptyList()),
        ),
    )
}

@Preview(name = "Error State", showBackground = true, widthDp = 392, heightDp = 844)
@Composable
private fun FeedErrorPreview() {
    PreviewHost(
        darkTheme = false,
        state = FeedUiState(content = FeedContentState.Error),
    )
}

@Preview(
    name = "Font Scale 2.0 Narrow",
    showBackground = true,
    widthDp = 360,
    heightDp = 800,
    fontScale = 2.0f,
)
@Composable
private fun FeedFontScale200Preview() {
    PreviewHost(
        darkTheme = false,
        state = FeedUiState(
            hasPartialAccess = true,
            indexing = IndexingBannerState(processed = 12, total = 48, isPaused = true),
            content = FeedContentState.Ready(sampleScreenshots.take(2)),
        ),
    )
}
