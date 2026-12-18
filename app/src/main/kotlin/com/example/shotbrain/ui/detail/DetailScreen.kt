package com.example.shotbrain.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.example.shotbrain.R
import com.example.shotbrain.domain.model.ExtractedItem
import com.example.shotbrain.domain.model.ExtractedItemType
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.OcrLine
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.domain.model.Tag
import com.example.shotbrain.ui.components.label
import com.example.shotbrain.ui.theme.ArchiveThemeTokens
import com.example.shotbrain.ui.theme.archivePressScale
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    screenshot: Screenshot?,
    onBack: () -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onChangeCategory: (ScreenshotCategory) -> Unit = {},
    onNoteChange: (String) -> Unit,
    onAddTag: (String) -> Unit,
    onRemoveTag: (Long) -> Unit,
    onRescan: () -> Unit,
    onMoveToTrash: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val tokens = ArchiveThemeTokens.colors
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showTextOverlay by remember(screenshot?.id) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }

    val copiedMessage = stringResource(R.string.snackbar_copied)
    val rescanMessage = stringResource(R.string.snackbar_rescan_started)
    val noAppMessage = stringResource(R.string.snackbar_no_app)

    val dateFormatter = remember {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.forLanguageTag("ru-RU"))
    }

    fun copyAndNotify(label: String, text: String) {
        copyToClipboard(context, label, text)
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch { snackbarHostState.showSnackbar(copiedMessage) }
    }

    fun launchSafe(intent: Intent) {
        val launched = runCatching { context.startActivity(intent) }.isSuccess
        if (!launched) {
            scope.launch { snackbarHostState.showSnackbar(noAppMessage) }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = screenshot?.displayName?.substringBeforeLast('.')
                            ?: stringResource(R.string.detail_placeholder_title),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (screenshot != null) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTogglePin(!screenshot.isPinned)
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = if (screenshot.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                contentDescription = stringResource(
                                    if (screenshot.isPinned) R.string.action_unpin else R.string.action_pin,
                                ),
                                tint = if (screenshot.isPinned) {
                                    tokens.pinIcon
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        IconButton(
                            onClick = {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/*"
                                    putExtra(Intent.EXTRA_STREAM, screenshot.contentUri.toUri())
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                launchSafe(Intent.createChooser(shareIntent, null))
                            },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = stringResource(R.string.action_share),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = stringResource(R.string.action_more),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_rescan)) },
                                    leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onRescan()
                                        scope.launch { snackbarHostState.showSnackbar(rescanMessage) }
                                    },
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = stringResource(R.string.action_move_to_trash),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onMoveToTrash()
                                    },
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { innerPadding ->
        if (screenshot == null) return@Scaffold

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ZoomableScreenshotFrame(
                screenshot = screenshot,
                showTextOverlay = showTextOverlay,
                onTapOcrLine = { line -> copyAndNotify("Текст со скриншота", line.text) },
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CategoryPickerChip(
                    current = screenshot.category,
                    onSelect = { selected ->
                        onChangeCategory(selected)
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                context.getString(R.string.snackbar_category_updated),
                            )
                        }
                    },
                )

                if (screenshot.ocrLines.isNotEmpty()) {
                    val toggleInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { showTextOverlay = !showTextOverlay },
                        interactionSource = toggleInteraction,
                        shape = RoundedCornerShape(10.dp),
                        color = if (showTextOverlay) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        contentColor = if (showTextOverlay) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        border = BorderStroke(
                            1.dp,
                            if (showTextOverlay) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else tokens.borderSubtle,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .archivePressScale(toggleInteraction),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.TextFields,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_toggle_text_overlay),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }

            if (screenshot.extractedItems.isNotEmpty()) {
                QuickActionsSection(
                    items = screenshot.extractedItems,
                    onAction = { item ->
                        when (item.type) {
                            ExtractedItemType.WIFI_PASSWORD,
                            ExtractedItemType.OTP_OR_CODE,
                            ExtractedItemType.PRICE_TOTAL,
                            ExtractedItemType.QR_RAW,
                            -> copyAndNotify(item.label, item.value)

                            ExtractedItemType.PHONE -> {
                                launchSafe(Intent(Intent.ACTION_DIAL, "tel:${item.value}".toUri()))
                            }

                            ExtractedItemType.URL -> {
                                launchSafe(Intent(Intent.ACTION_VIEW, item.value.toUri()))
                            }

                            ExtractedItemType.EMAIL -> {
                                launchSafe(Intent(Intent.ACTION_SENDTO, "mailto:${item.value}".toUri()))
                            }

                            ExtractedItemType.ADDRESS -> {
                                val encoded = URLEncoder.encode(item.value, "UTF-8")
                                launchSafe(Intent(Intent.ACTION_VIEW, "geo:0,0?q=$encoded".toUri()))
                            }

                            ExtractedItemType.EVENT_DATE -> {
                                val startMs = item.secondaryValue?.toLongOrNull()
                                val calIntent = Intent(Intent.ACTION_INSERT).apply {
                                    data = CalendarContract.Events.CONTENT_URI
                                    putExtra(CalendarContract.Events.TITLE, screenshot.displayName.substringBeforeLast('.'))
                                    if (startMs != null) {
                                        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
                                    }
                                }
                                launchSafe(calIntent)
                            }
                        }
                    },
                )
            }

            NoteEditorCard(
                initialNote = screenshot.userNote,
                onNoteSaved = onNoteChange,
            )

            TagsSection(
                tags = screenshot.tags,
                onAddTag = onAddTag,
                onRemoveTag = onRemoveTag,
            )

            if (screenshot.qrPayload.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, tokens.borderSubtle),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_qr_section),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        SelectionContainer {
                            Text(
                                text = screenshot.qrPayload,
                                style = ArchiveThemeTokens.textStyles.machineCodeSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            OcrTextCard(
                indexState = screenshot.indexState,
                ocrText = screenshot.ocrText,
                onCopyAll = { copyAndNotify("Распознанный текст", screenshot.ocrText) },
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, tokens.borderSubtle),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MetadataRow(
                        label = stringResource(R.string.meta_date),
                        value = dateFormatter.format(Date(screenshot.capturedAtEpochMs)),
                    )
                    MetadataRow(
                        label = stringResource(R.string.meta_size),
                        value = formatSizeKbOrMb(screenshot.sizeBytes),
                    )
                    if (screenshot.widthPx > 0 && screenshot.heightPx > 0) {
                        MetadataRow(
                            label = stringResource(R.string.meta_resolution),
                            value = "${screenshot.widthPx} × ${screenshot.heightPx}",
                        )
                    }
                    if (screenshot.relativePath.isNotBlank()) {
                        MetadataRow(
                            label = stringResource(R.string.meta_folder),
                            value = screenshot.relativePath.trimEnd('/'),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ZoomableScreenshotFrame(
    screenshot: Screenshot,
    showTextOverlay: Boolean,
    onTapOcrLine: (OcrLine) -> Unit,
) {
    val tokens = ArchiveThemeTokens.colors
    var scale by remember(screenshot.id) { mutableFloatStateOf(1f) }
    var offset by remember(screenshot.id) { mutableStateOf(Offset.Zero) }
    val transformableState = rememberTransformableState { _, zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 3.5f)
        scale = nextScale
        offset = if (nextScale > 1f) offset + panChange else Offset.Zero
    }

    val shape = RoundedCornerShape(14.dp)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(screenshot.aspectRatio)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, tokens.imageHairline, shape)
            .pointerInput(screenshot.id) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.2f
                        }
                    },
                )
            }
            .transformable(state = transformableState, enabled = scale > 1f),
    ) {
        val boxW = constraints.maxWidth.toFloat()
        val boxH = constraints.maxHeight.toFloat()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        ) {
            AsyncImage(
                model = screenshot.contentUri,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )

            if (showTextOverlay) {
                val density = androidx.compose.ui.platform.LocalDensity.current
                screenshot.ocrLines.forEach { line ->
                    val leftPx = (line.box.left * boxW).roundToInt()
                    val topPx = (line.box.top * boxH).roundToInt()
                    val widthDp = with(density) { ((line.box.right - line.box.left) * boxW).coerceAtLeast(24f).toDp() }
                    val heightDp = with(density) { ((line.box.bottom - line.box.top) * boxH).coerceAtLeast(18f).toDp() }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset(leftPx, topPx) }
                            .size(width = widthDp, height = heightDp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .clickable(role = Role.Button) { onTapOcrLine(line) }
                            .semantics { contentDescription = line.text },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickActionsSection(
    items: List<ExtractedItem>,
    onAction: (ExtractedItem) -> Unit,
) {
    val tokens = ArchiveThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.detail_quick_actions),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { item ->
                val interactionSource = remember { MutableInteractionSource() }
                val isMachine = item.type == ExtractedItemType.WIFI_PASSWORD ||
                    item.type == ExtractedItemType.OTP_OR_CODE ||
                    item.type == ExtractedItemType.QR_RAW
                val isPrimaryEmphasis = item.type == ExtractedItemType.WIFI_PASSWORD ||
                    item.type == ExtractedItemType.OTP_OR_CODE

                Surface(
                    onClick = { onAction(item) },
                    interactionSource = interactionSource,
                    shape = RoundedCornerShape(12.dp),
                    color = if (isPrimaryEmphasis) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = if (isPrimaryEmphasis) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isPrimaryEmphasis) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        } else {
                            tokens.borderSubtle
                        },
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .archivePressScale(interactionSource),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = iconForEntity(item.type),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPrimaryEmphasis) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Text(
                                text = item.value,
                                style = if (isMachine) {
                                    ArchiveThemeTokens.textStyles.machineCodeSmall
                                } else {
                                    MaterialTheme.typography.labelLarge
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun iconForEntity(type: ExtractedItemType): ImageVector = when (type) {
    ExtractedItemType.WIFI_PASSWORD -> Icons.Outlined.Wifi
    ExtractedItemType.OTP_OR_CODE -> Icons.Outlined.ContentCopy
    ExtractedItemType.PHONE -> Icons.Outlined.Phone
    ExtractedItemType.URL -> Icons.AutoMirrored.Outlined.OpenInNew
    ExtractedItemType.EMAIL -> Icons.Outlined.Email
    ExtractedItemType.ADDRESS -> Icons.Outlined.Place
    ExtractedItemType.EVENT_DATE -> Icons.Outlined.Event
    ExtractedItemType.PRICE_TOTAL -> Icons.AutoMirrored.Outlined.ReceiptLong
    ExtractedItemType.QR_RAW -> Icons.Outlined.QrCode2
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsSection(
    tags: List<Tag>,
    onAddTag: (String) -> Unit,
    onRemoveTag: (Long) -> Unit,
) {
    val tokens = ArchiveThemeTokens.colors
    val inputState = rememberTextFieldState()

    fun commitTag() {
        val text = inputState.text.toString().trim()
        if (text.isNotEmpty()) {
            onAddTag(text)
            inputState.clearText()
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tokens.borderSubtle),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.detail_tags_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = tag.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                IconButton(
                                    onClick = { onRemoveTag(tag.id) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.cd_remove_tag, tag.name),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (inputState.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.detail_tags_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        state = inputState,
                        modifier = Modifier.fillMaxWidth(),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        onKeyboardAction = { commitTag() },
                    )
                }
                IconButton(
                    onClick = { commitTag() },
                    enabled = inputState.text.isNotBlank(),
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.action_add_tag),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryPickerChip(
    current: ScreenshotCategory,
    onSelect: (ScreenshotCategory) -> Unit,
) {
    val tokens = ArchiveThemeTokens.colors
    val interactionSource = remember { MutableInteractionSource() }
    var expanded by remember { mutableStateOf(false) }

    val orderedCategories = remember {
        listOf(
            ScreenshotCategory.CHATS,
            ScreenshotCategory.CODES_AND_PASSWORDS,
            ScreenshotCategory.RECEIPTS,
            ScreenshotCategory.LINKS,
            ScreenshotCategory.QR_AND_BARCODES,
            ScreenshotCategory.ADDRESSES,
            ScreenshotCategory.TICKETS,
            ScreenshotCategory.NO_TEXT,
            ScreenshotCategory.OTHER,
        )
    }

    Box {
        Surface(
            onClick = { expanded = true },
            interactionSource = interactionSource,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, tokens.borderSubtle),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .archivePressScale(interactionSource),
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = current.label(),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Outlined.ArrowDropDown,
                    contentDescription = stringResource(R.string.action_change_category),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            orderedCategories.forEach { category ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = category.label(),
                            color = if (category == current) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    },
                    onClick = {
                        expanded = false
                        if (category != current) {
                            onSelect(category)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun OcrTextCard(
    indexState: IndexState,
    ocrText: String,
    onCopyAll: () -> Unit,
) {
    val tokens = ArchiveThemeTokens.colors
    if (ocrText.isBlank() && indexState == IndexState.INDEXED) return

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tokens.borderSubtle),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.detail_ocr_section),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (ocrText.isNotBlank()) {
                    TextButton(
                        onClick = onCopyAll,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_copy_all_text),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            if (ocrText.isBlank()) {
                Text(
                    text = stringResource(
                        if (indexState == IndexState.FAILED) {
                            R.string.detail_indexing_failed
                        } else {
                            R.string.detail_indexing_pending
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                SelectionContainer {
                    Text(
                        text = ocrText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun NoteEditorCard(
    initialNote: String,
    onNoteSaved: (String) -> Unit,
) {
    val tokens = ArchiveThemeTokens.colors
    val textFieldState = rememberTextFieldState(initialText = initialNote)

    LaunchedEffect(initialNote) {
        if (textFieldState.text.toString() != initialNote) {
            textFieldState.setTextAndPlaceCursorAtEnd(initialNote)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .debounce(350L)
            .collect { current ->
                if (current != initialNote) {
                    onNoteSaved(current)
                }
            }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tokens.borderSubtle),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.detail_note_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (textFieldState.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.detail_note_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    state = textFieldState,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = ArchiveThemeTokens.textStyles.numericCounter,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun formatSizeKbOrMb(bytes: Long): String {
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) {
        String.format(Locale.forLanguageTag("ru-RU"), "%.1f МБ", kb / 1024.0)
    } else {
        String.format(Locale.forLanguageTag("ru-RU"), "%.0f КБ", kb.coerceAtLeast(1.0))
    }
}
