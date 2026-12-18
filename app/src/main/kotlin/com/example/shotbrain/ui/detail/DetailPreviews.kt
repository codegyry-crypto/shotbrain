package com.example.shotbrain.ui.detail

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.shotbrain.domain.model.ExtractedItem
import com.example.shotbrain.domain.model.ExtractedItemType
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.NormalizedBox
import com.example.shotbrain.domain.model.OcrLine
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.domain.model.Tag
import com.example.shotbrain.ui.theme.ArchiveTheme

private val sampleDetailScreenshot = Screenshot(
    id = 1L,
    mediaStoreId = 101L,
    contentUri = "preview://detail_wifi",
    displayName = "Wi-Fi_роутер_Сереги.png",
    relativePath = "Pictures/Screenshots/",
    capturedAtEpochMs = 1_797_600_000_000L,
    sizeBytes = 412_000L,
    widthPx = 1080,
    heightPx = 1520,
    ocrText = "Сеть: DomRu-5G\nПароль от роутера: 94kT-71pM\nул. Покровка, 19, подъезд 3",
    ocrLines = listOf(
        OcrLine("Сеть: DomRu-5G", NormalizedBox(0.08f, 0.14f, 0.64f, 0.20f), 0.94f),
        OcrLine("Пароль от роутера: 94kT-71pM", NormalizedBox(0.08f, 0.24f, 0.85f, 0.30f), 0.91f),
    ),
    qrPayload = "WIFI:T:WPA;S:DomRu-5G;P:94kT-71pM;;",
    userNote = "Роутер в коридоре на верхней полке",
    category = ScreenshotCategory.CODES_AND_PASSWORDS,
    indexState = IndexState.INDEXED,
    isPinned = true,
    isTrashed = false,
    tags = listOf(Tag(1L, "дом"), Tag(2L, "интернет")),
    extractedItems = listOf(
        ExtractedItem(1L, 1L, ExtractedItemType.WIFI_PASSWORD, "Wi-Fi DomRu-5G", "94kT-71pM", "DomRu-5G"),
        ExtractedItem(2L, 1L, ExtractedItemType.ADDRESS, "Адрес", "ул. Покровка, 19, подъезд 3"),
    ),
)

@Preview(name = "Detail Light", showBackground = true, widthDp = 392, heightDp = 844)
@Composable
private fun DetailLightPreview() {
    ArchiveTheme(darkTheme = false) {
        DetailScreen(
            screenshot = sampleDetailScreenshot,
            onBack = {},
            onTogglePin = {},
            onNoteChange = {},
            onAddTag = {},
            onRemoveTag = {},
            onRescan = {},
        )
    }
}

@Preview(
    name = "Detail Dark",
    showBackground = true,
    widthDp = 392,
    heightDp = 844,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun DetailDarkPreview() {
    ArchiveTheme(darkTheme = true) {
        DetailScreen(
            screenshot = sampleDetailScreenshot,
            onBack = {},
            onTogglePin = {},
            onNoteChange = {},
            onAddTag = {},
            onRemoveTag = {},
            onRescan = {},
        )
    }
}
