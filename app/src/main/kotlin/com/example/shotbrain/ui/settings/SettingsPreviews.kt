package com.example.shotbrain.ui.settings

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.example.shotbrain.data.settings.ArchiveSettings
import com.example.shotbrain.ui.theme.ArchiveTheme

@Preview(name = "Settings Light", showBackground = true, widthDp = 392, heightDp = 844)
@Composable
private fun SettingsLightPreview() {
    ArchiveTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SettingsScreen(
                state = SettingsUiState(
                    settings = ArchiveSettings(
                        indexOnlyWhenCharging = true,
                        extraFolders = setOf("Pictures/Telegram"),
                    ),
                    discoveredFolders = listOf("Pictures/Screenshots", "Pictures/Telegram", "Download"),
                    totalActiveCount = 214,
                    indexedCount = 208,
                    pendingCount = 6,
                    databaseSizeBytes = 2_450_000L,
                ),
                onToggleChargingOnly = {},
                onToggleExtraFolder = {},
                onSetOtpRetention = {},
                onSetReceiptRetention = {},
                onSetNoTextRetention = {},
                onToggleIndexingPause = {},
                onRunSyncNow = {},
                onReindexAll = {},
                onExportBackup = {},
                onImportBackup = {},
                onResetIndex = {},
            )
        }
    }
}

@Preview(
    name = "Settings Dark FontScale 1.5",
    showBackground = true,
    widthDp = 360,
    heightDp = 844,
    fontScale = 1.5f,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun SettingsDarkLargeFontPreview() {
    ArchiveTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            SettingsScreen(
                state = SettingsUiState(
                    discoveredFolders = listOf("Pictures/Screenshots", "Download"),
                    totalActiveCount = 84,
                    indexedCount = 84,
                    pendingCount = 0,
                    databaseSizeBytes = 890_000L,
                ),
                onToggleChargingOnly = {},
                onToggleExtraFolder = {},
                onSetOtpRetention = {},
                onSetReceiptRetention = {},
                onSetNoTextRetention = {},
                onToggleIndexingPause = {},
                onRunSyncNow = {},
                onReindexAll = {},
                onExportBackup = {},
                onImportBackup = {},
                onResetIndex = {},
            )
        }
    }
}
