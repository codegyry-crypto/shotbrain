package com.example.shotbrain.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.shotbrain.R
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.domain.search.TextNormalizer
import com.example.shotbrain.ui.theme.ArchiveThemeTokens
import com.example.shotbrain.ui.theme.archivePressScale

@Composable
fun ScreenshotCard(
    screenshot: Screenshot,
    highlightQuery: String,
    capturedDateLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = ArchiveThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    val showSnippet = !screenshot.matchedSnippet.isNullOrBlank()
    val openLabel = stringResource(R.string.cd_open_screenshot, capturedDateLabel)

    if (showSnippet) {
        // Concentric corners: 12.dp inner image + 4.dp inset = 16.dp outer container.
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .archivePressScale(interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = openLabel,
                    onClick = onClick,
                ),
            shape = RoundedCornerShape(16.dp),
            color = tokens.snippetBackground,
            border = BorderStroke(1.dp, tokens.borderSubtle),
        ) {
            Column(modifier = Modifier.padding(4.dp)) {
                ThumbnailFrame(
                    screenshot = screenshot,
                    cornerRadiusDp = 12,
                )
                MatchedSnippetStrip(
                    snippet = screenshot.matchedSnippet.orEmpty(),
                    query = highlightQuery,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
        }
    } else {
        ThumbnailFrame(
            screenshot = screenshot,
            cornerRadiusDp = 12,
            modifier = modifier
                .archivePressScale(interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = openLabel,
                    onClick = onClick,
                ),
        )
    }
}

@Composable
private fun ThumbnailFrame(
    screenshot: Screenshot,
    cornerRadiusDp: Int,
    modifier: Modifier = Modifier,
) {
    val tokens = ArchiveThemeTokens.colors
    val shape = RoundedCornerShape(cornerRadiusDp.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(screenshot.aspectRatio)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(width = 1.dp, color = tokens.imageHairline, shape = shape),
    ) {
        if (screenshot.contentUri.startsWith("content://") || screenshot.contentUri.startsWith("file://")) {
            AsyncImage(
                model = screenshot.contentUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Archival preview surface when rendering Compose @Preview without MediaStore URIs.
            PreviewScreenshotSheet(screenshot = screenshot)
        }

        if (screenshot.isPinned) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tokens.pinContainer)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = stringResource(R.string.cd_screenshot_pinned),
                    tint = tokens.pinIcon,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun MatchedSnippetStrip(
    snippet: String,
    query: String,
    modifier: Modifier = Modifier,
) {
    val tokens = ArchiveThemeTokens.colors
    val annotated = remember(snippet, query, tokens) {
        buildHighlightedSnippet(
            snippet = snippet,
            query = query,
            highlightSpan = SpanStyle(
                background = tokens.snippetHighlightBackground,
                color = tokens.snippetHighlightText,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }

    Text(
        text = annotated,
        style = ArchiveThemeTokens.textStyles.snippetBody,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

private fun buildHighlightedSnippet(
    snippet: String,
    query: String,
    highlightSpan: SpanStyle,
) = buildAnnotatedString {
    append(snippet)
    val queryTokens = TextNormalizer.normalizeForIndex(query)
        .split(' ')
        .filter { it.length >= 2 }
    if (queryTokens.isEmpty()) return@buildAnnotatedString

    val normalizedSnippet = TextNormalizer.normalizeForIndex(snippet)
    for (token in queryTokens) {
        var index = normalizedSnippet.indexOf(token)
        while (index >= 0 && index + token.length <= snippet.length) {
            addStyle(highlightSpan, start = index, end = index + token.length)
            index = normalizedSnippet.indexOf(token, startIndex = index + token.length)
        }
    }
}

@Composable
private fun PreviewScreenshotSheet(screenshot: Screenshot) {
    val extraStyles = ArchiveThemeTokens.textStyles
    val isCodeLike = screenshot.category == ScreenshotCategory.CODES_AND_PASSWORDS ||
        screenshot.category == ScreenshotCategory.QR_AND_BARCODES

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text(
                text = screenshot.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = screenshot.ocrText.ifBlank { screenshot.userNote },
                style = if (isCodeLike) extraStyles.machineCodeSmall else MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (screenshot.userNote.isNotBlank() && screenshot.ocrText.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = screenshot.userNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
