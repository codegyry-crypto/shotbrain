package com.example.shotbrain.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.shotbrain.R
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.ui.theme.ArchiveMotion
import com.example.shotbrain.ui.theme.ArchiveThemeTokens
import com.example.shotbrain.ui.theme.archivePressScale

sealed interface FeedFilter {
    data object All : FeedFilter
    data object Pinned : FeedFilter
    data class ByCategory(val category: ScreenshotCategory) : FeedFilter
}

@Composable
fun FilterChipRow(
    selectedFilter: FeedFilter,
    onSelectFilter: (FeedFilter) -> Unit,
    counts: Map<FeedFilter, Int> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    val filters = remember {
        listOf(
            FeedFilter.All,
            FeedFilter.Pinned,
            FeedFilter.ByCategory(ScreenshotCategory.CHATS),
            FeedFilter.ByCategory(ScreenshotCategory.CODES_AND_PASSWORDS),
            FeedFilter.ByCategory(ScreenshotCategory.RECEIPTS),
            FeedFilter.ByCategory(ScreenshotCategory.LINKS),
            FeedFilter.ByCategory(ScreenshotCategory.QR_AND_BARCODES),
            FeedFilter.ByCategory(ScreenshotCategory.ADDRESSES),
            FeedFilter.ByCategory(ScreenshotCategory.TICKETS),
            FeedFilter.ByCategory(ScreenshotCategory.NO_TEXT),
            FeedFilter.ByCategory(ScreenshotCategory.OTHER),
        )
    }

    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(filters, key = { it.toString() }) { filter ->
            val isSelected = filter == selectedFilter
            ArchiveFilterChip(
                label = filter.label(),
                count = counts[filter] ?: 0,
                selected = isSelected,
                isPinFilter = filter is FeedFilter.Pinned,
                onClick = { onSelectFilter(filter) },
            )
        }
    }
}

@Composable
private fun ArchiveFilterChip(
    label: String,
    count: Int,
    selected: Boolean,
    isPinFilter: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val background by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = ArchiveMotion.fastEaseOut(),
        label = "chip_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = ArchiveMotion.fastEaseOut(),
        label = "chip_fg",
    )
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .archivePressScale(interactionSource)
            .semantics {
                this.selected = selected
                role = Role.Tab
            },
        shape = RoundedCornerShape(10.dp),
        color = background,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isPinFilter) {
                Icon(
                    imageVector = if (selected) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
            if (count > 0) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = count.toString(),
                    style = ArchiveThemeTokens.textStyles.numericCounter,
                    color = contentColor.copy(alpha = 0.72f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun FeedFilter.label(): String = when (this) {
    FeedFilter.All -> stringResource(R.string.category_all)
    FeedFilter.Pinned -> stringResource(R.string.category_pinned)
    is FeedFilter.ByCategory -> category.label()
}

@Composable
fun ScreenshotCategory.label(): String = when (this) {
    ScreenshotCategory.CODES_AND_PASSWORDS -> stringResource(R.string.category_codes)
    ScreenshotCategory.QR_AND_BARCODES -> stringResource(R.string.category_qr)
    ScreenshotCategory.RECEIPTS -> stringResource(R.string.category_receipts)
    ScreenshotCategory.ADDRESSES -> stringResource(R.string.category_addresses)
    ScreenshotCategory.LINKS -> stringResource(R.string.category_links)
    ScreenshotCategory.TICKETS -> stringResource(R.string.category_tickets)
    ScreenshotCategory.CHATS -> stringResource(R.string.category_chats)
    ScreenshotCategory.NO_TEXT -> stringResource(R.string.category_no_text)
    ScreenshotCategory.OTHER -> stringResource(R.string.category_other)
}
