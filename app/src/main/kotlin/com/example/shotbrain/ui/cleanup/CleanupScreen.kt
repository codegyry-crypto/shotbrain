package com.example.shotbrain.ui.cleanup

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.shotbrain.R
import com.example.shotbrain.domain.cleanup.CleanupCandidate
import com.example.shotbrain.domain.cleanup.CleanupReason
import com.example.shotbrain.ui.components.EmptyArchiveState
import com.example.shotbrain.ui.theme.ArchiveMotion
import com.example.shotbrain.ui.theme.ArchiveThemeTokens
import com.example.shotbrain.ui.theme.archivePressScale
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CleanupScreen(
    state: CleanupUiState,
    onModeChange: (CleanupMode) -> Unit,
    onReasonChange: (CleanupReason?) -> Unit,
    onTrashIds: (List<Long>) -> Unit,
    onSkip: (Long) -> Unit,
    onPinAndKeep: (Long) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onSelectAllVisible: () -> Unit,
    onOpenScreenshot: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.cleanup_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            if (state.candidates.isNotEmpty()) {
                CleanupModeToggle(
                    mode = state.mode,
                    onModeChange = onModeChange,
                )
            }
        }

        if (state.candidates.isEmpty()) {
            EmptyArchiveState(
                title = stringResource(R.string.cleanup_empty_title),
                body = stringResource(R.string.cleanup_empty_body),
                actionLabel = null,
                onActionClick = null,
            )
            return
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = formatReclaimableBytes(state.totalReclaimableBytes),
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.cleanup_waiting_count,
                    state.candidates.size,
                    state.candidates.size,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(14.dp))

        ReasonFilterRow(
            selectedReason = state.selectedReason,
            countByReason = state.countByReason,
            totalCount = state.candidates.size,
            onSelect = onReasonChange,
        )

        Spacer(Modifier.height(14.dp))

        when (state.mode) {
            CleanupMode.QUEUE -> {
                val topCandidate = state.visibleCandidates.firstOrNull()
                if (topCandidate != null) {
                    ReviewQueuePane(
                        candidate = topCandidate,
                        remainingCount = state.visibleCandidates.size,
                        onTrash = { onTrashIds(listOf(topCandidate.screenshot.id)) },
                        onSkip = { onSkip(topCandidate.screenshot.id) },
                        onPinAndKeep = { onPinAndKeep(topCandidate.screenshot.id) },
                        onOpen = { onOpenScreenshot(topCandidate.screenshot.id) },
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp),
                    )
                }
            }

            CleanupMode.GRID -> {
                BatchSelectPane(
                    candidates = state.visibleCandidates,
                    selectedIds = state.selectedIds,
                    onToggleSelect = onToggleSelect,
                    onSelectAll = onSelectAllVisible,
                    onTrashSelected = { onTrashIds(state.selectedIds.toList()) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CleanupModeToggle(
    mode: CleanupMode,
    onModeChange: (CleanupMode) -> Unit,
) {
    val tokens = ArchiveThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tokens.borderSubtle),
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            listOf(
                CleanupMode.QUEUE to R.string.cleanup_mode_queue,
                CleanupMode.GRID to R.string.cleanup_mode_grid,
            ).forEach { (option, labelRes) ->
                val active = mode == option
                Surface(
                    onClick = { onModeChange(option) },
                    shape = RoundedCornerShape(7.dp),
                    color = if (active) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = if (active) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .semantics {
                            selected = active
                            role = Role.Tab
                        },
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasonFilterRow(
    selectedReason: CleanupReason?,
    countByReason: Map<CleanupReason, Int>,
    totalCount: Int,
    onSelect: (CleanupReason?) -> Unit,
) {
    val activeReasons = CleanupReason.entries.filter { (countByReason[it] ?: 0) > 0 }
    val options: List<Pair<CleanupReason?, Int>> = buildList {
        add(null to totalCount)
        activeReasons.forEach { add(it to (countByReason[it] ?: 0)) }
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options, key = { it.first?.name ?: "ALL" }) { (reason, count) ->
            val isSelected = selectedReason == reason
            val label = if (reason == null) {
                stringResource(R.string.category_all)
            } else {
                reasonLabel(reason)
            }
            Surface(
                onClick = { onSelect(reason) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                contentColor = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                border = BorderStroke(
                    1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else ArchiveThemeTokens.colors.borderSubtle,
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .semantics {
                        selected = isSelected
                        role = Role.Tab
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(text = label, style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = count.toString(),
                        style = ArchiveThemeTokens.textStyles.numericCounter,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReviewQueuePane(
    candidate: CleanupCandidate,
    remainingCount: Int,
    onTrash: () -> Unit,
    onSkip: () -> Unit,
    onPinAndKeep: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = ArchiveThemeTokens.colors
    val reducedMotion = ArchiveThemeTokens.reducedMotion
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetX = remember(candidate.screenshot.id) { Animatable(0f) }
    val commitThresholdPx = with(LocalDensity.current) { 120.dp.toPx() }
    val dateFormatter = remember {
        DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag("ru-RU"))
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .offset { IntOffset(if (reducedMotion) 0 else offsetX.value.roundToInt(), 0) }
                .graphicsLayer {
                    if (!reducedMotion) {
                        rotationZ = (offsetX.value / commitThresholdPx).coerceIn(-1f, 1f) * 3.5f
                    }
                }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val next = (offsetX.value + delta).coerceIn(-commitThresholdPx * 1.4f, commitThresholdPx * 1.4f)
                            offsetX.snapTo(next)
                        }
                    },
                    onDragStopped = {
                        scope.launch {
                            when {
                                offsetX.value <= -commitThresholdPx -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onTrash()
                                    offsetX.snapTo(0f)
                                }

                                offsetX.value >= commitThresholdPx -> {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSkip()
                                    offsetX.snapTo(0f)
                                }

                                else -> offsetX.animateTo(0f, ArchiveMotion.settledSpring())
                            }
                        }
                    },
                ),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, tokens.borderSubtle),
        ) {
            Column(modifier = Modifier.padding(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.dp, tokens.imageHairline, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onOpen),
                ) {
                    AsyncImage(
                        model = candidate.screenshot.contentUri,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (abs(offsetX.value) > 24f) {
                        val isTrashSwipe = offsetX.value < 0f
                        Surface(
                            modifier = Modifier
                                .align(if (isTrashSwipe) Alignment.TopEnd else Alignment.TopStart)
                                .padding(12.dp),
                            shape = RoundedCornerShape(8.dp),
                            color = if (isTrashSwipe) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    if (isTrashSwipe) R.string.action_move_to_trash else R.string.action_keep,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isTrashSwipe) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = reasonLabel(candidate.reason),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = dateFormatter.format(Date(candidate.screenshot.capturedAtEpochMs)),
                            style = ArchiveThemeTokens.textStyles.numericCounter,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = formatReclaimableBytes(candidate.screenshot.sizeBytes),
                        style = ArchiveThemeTokens.textStyles.numericCounter,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Mandatory single-tap buttons mirroring every drag action for full accessibility.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val trashInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onTrash()
                },
                interactionSource = trashInteraction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .archivePressScale(trashInteraction),
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_move_to_trash),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }

            OutlinedButton(
                onClick = onSkip,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_keep),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
            }

            OutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onPinAndKeep()
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PushPin,
                    contentDescription = stringResource(R.string.action_pin),
                    tint = tokens.pinIcon,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Text(
            text = pluralStringResource(R.plurals.cleanup_remaining_in_queue, remainingCount, remainingCount),
            style = ArchiveThemeTokens.textStyles.numericCounter,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun BatchSelectPane(
    candidates: List<CleanupCandidate>,
    selectedIds: Set<Long>,
    onToggleSelect: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onTrashSelected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = ArchiveThemeTokens.colors
    val allSelected = candidates.isNotEmpty() && selectedIds.size == candidates.size

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = pluralStringResource(R.plurals.cleanup_selected_count, selectedIds.size, selectedIds.size),
                style = ArchiveThemeTokens.textStyles.numericCounter,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = onSelectAll,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(
                        if (allSelected) R.string.action_clear_selection else R.string.action_select_all,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 112.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(candidates, key = { it.screenshot.id }) { item ->
                val isSelected = item.screenshot.id in selectedIds
                val shape = RoundedCornerShape(12.dp)
                Box(
                    modifier = Modifier
                        .aspectRatio(0.75f)
                        .clip(shape)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.error else tokens.imageHairline,
                            shape = shape,
                        )
                        .clickable(role = Role.Checkbox) { onToggleSelect(item.screenshot.id) }
                        .semantics { selected = isSelected },
                ) {
                    AsyncImage(
                        model = item.screenshot.contentUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    tokens.scrimStrong
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        if (selectedIds.isNotEmpty()) {
            val trashInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = onTrashSelected,
                interactionSource = trashInteraction,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .heightIn(min = 48.dp)
                    .archivePressScale(trashInteraction),
            ) {
                Text(
                    text = stringResource(R.string.action_move_selected_to_trash, selectedIds.size),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun reasonLabel(reason: CleanupReason): String = when (reason) {
    CleanupReason.DUPLICATE -> stringResource(R.string.cleanup_reason_duplicate)
    CleanupReason.EXPIRED_CODE -> stringResource(R.string.cleanup_reason_code)
    CleanupReason.EXPIRED_TICKET -> stringResource(R.string.cleanup_reason_ticket)
    CleanupReason.OLD_RECEIPT -> stringResource(R.string.cleanup_reason_receipt)
    CleanupReason.OLD_NO_TEXT -> stringResource(R.string.cleanup_reason_no_text)
}

private fun formatReclaimableBytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.forLanguageTag("ru-RU"), "%.2f ГБ", mb / 1024.0)
    } else if (mb >= 1.0) {
        String.format(Locale.forLanguageTag("ru-RU"), "%.1f МБ", mb)
    } else {
        val kb = (bytes / 1024.0).coerceAtLeast(1.0)
        String.format(Locale.forLanguageTag("ru-RU"), "%.0f КБ", kb)
    }
}
