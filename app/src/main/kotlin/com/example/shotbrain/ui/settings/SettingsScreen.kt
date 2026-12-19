package com.example.shotbrain.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.shotbrain.R
import com.example.shotbrain.data.update.AppUpdateState
import com.example.shotbrain.ui.theme.ArchiveThemeTokens
import java.util.Locale

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onToggleChargingOnly: (Boolean) -> Unit,
    onToggleSemanticSearch: (Boolean) -> Unit = {},
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onToggleExtraFolder: (String) -> Unit,
    onSetOtpRetention: (Int) -> Unit,
    onSetReceiptRetention: (Int) -> Unit,
    onSetNoTextRetention: (Int) -> Unit,
    onToggleIndexingPause: () -> Unit,
    onRunSyncNow: () -> Unit,
    onReindexAll: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onResetIndex: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showResetConfirm by remember { mutableStateOf(false) }
    var showReindexAllConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )

        // Indexing & Battery
        SettingsSectionCard(title = stringResource(R.string.settings_section_indexing)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(role = Role.Switch) {
                        onToggleChargingOnly(!state.settings.indexOnlyWhenCharging)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_charging_only),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Switch(
                    checked = state.settings.indexOnlyWhenCharging,
                    onCheckedChange = onToggleChargingOnly,
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Switch) {
                        onToggleSemanticSearch(!state.settings.semanticSearchEnabled)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.settings_semantic_search),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.settings_semantic_search_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.settings.semanticSearchEnabled,
                    onCheckedChange = onToggleSemanticSearch,
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onRunSyncNow,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_index_now),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                OutlinedButton(
                    onClick = onToggleIndexingPause,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (state.isIndexingPaused) R.string.action_resume_short else R.string.action_pause_short,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            TextButton(
                onClick = { showReindexAllConfirm = true },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_reindex_all),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        // Folders
        SettingsSectionCard(title = stringResource(R.string.settings_section_folders)) {
            Text(
                text = stringResource(R.string.settings_folders_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.discoveredFolders.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                state.discoveredFolders.forEach { folder ->
                    val isDefaultScreenshots = folder.lowercase(Locale.ROOT).contains("screenshot")
                    val checked = isDefaultScreenshots || folder in state.settings.extraFolders
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable(
                                enabled = !isDefaultScreenshots,
                                role = Role.Checkbox,
                            ) { onToggleExtraFolder(folder) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = if (isDefaultScreenshots) null else { _ -> onToggleExtraFolder(folder) },
                            enabled = !isDefaultScreenshots,
                        )
                        Text(
                            text = folder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isDefaultScreenshots) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }

        // Cleanup TTL rules
        SettingsSectionCard(title = stringResource(R.string.settings_section_ttl)) {
            TtlSelectorRow(
                label = stringResource(R.string.settings_ttl_otp),
                optionsDays = listOf(3, 7, 14),
                selectedDays = state.settings.cleanupPolicy.otpRetentionDays,
                onSelect = onSetOtpRetention,
            )
            Spacer(Modifier.height(12.dp))
            TtlSelectorRow(
                label = stringResource(R.string.settings_ttl_receipts),
                optionsDays = listOf(14, 30, 90),
                selectedDays = state.settings.cleanupPolicy.receiptRetentionDays,
                onSelect = onSetReceiptRetention,
            )
            Spacer(Modifier.height(12.dp))
            TtlSelectorRow(
                label = stringResource(R.string.settings_ttl_no_text),
                optionsDays = listOf(14, 30, 90),
                selectedDays = state.settings.cleanupPolicy.noTextRetentionDays,
                onSelect = onSetNoTextRetention,
            )
        }

        // Local Backup via SAF
        SettingsSectionCard(title = stringResource(R.string.settings_section_backup)) {
            Text(
                text = stringResource(R.string.settings_backup_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onExportBackup,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_export_backup),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
                OutlinedButton(
                    onClick = onImportBackup,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = stringResource(R.string.action_import_backup),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // GitHub App Updates
        SettingsSectionCard(title = stringResource(R.string.settings_section_updates)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_current_version, state.currentVersion),
                    style = ArchiveThemeTokens.textStyles.numericCounter,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "GitHub: ${state.githubRepo}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Switch) {
                        onToggleAutoCheckUpdates(!state.settings.autoCheckUpdates)
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.settings_auto_check_updates),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Switch(
                    checked = state.settings.autoCheckUpdates,
                    onCheckedChange = onToggleAutoCheckUpdates,
                )
            }

            Spacer(Modifier.height(10.dp))

            when (val upd = state.updateState) {
                AppUpdateState.Idle -> {
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_check_updates),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                AppUpdateState.Checking -> {
                    Text(
                        text = stringResource(R.string.update_checking),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainer,
                    )
                }

                AppUpdateState.UpToDate -> {
                    Text(
                        text = stringResource(R.string.update_up_to_date),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_check_updates),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                is AppUpdateState.Available -> {
                    Text(
                        text = stringResource(R.string.update_available_title, upd.release.version),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (upd.release.releaseNotes.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = upd.release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    upd.release.apkAsset?.sizeBytes?.takeIf { it > 0L }?.let { bytes ->
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatDbSize(bytes),
                            style = ArchiveThemeTokens.textStyles.numericCounter,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onDownloadUpdate,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_download_update),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                is AppUpdateState.Downloading -> {
                    val statusText = if (upd.totalBytes > 0L) {
                        stringResource(
                            R.string.update_downloading,
                            formatDbSize(upd.downloadedBytes),
                            formatDbSize(upd.totalBytes),
                        )
                    } else {
                        stringResource(R.string.update_downloading_unknown, formatDbSize(upd.downloadedBytes))
                    }
                    Text(
                        text = statusText,
                        style = ArchiveThemeTokens.textStyles.numericCounter,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Spacer(Modifier.height(8.dp))
                    if (upd.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { (upd.downloadedBytes.toFloat() / upd.totalBytes.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainer,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainer,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onCancelDownload,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel_download),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                is AppUpdateState.ReadyToInstall -> {
                    Text(
                        text = stringResource(
                            if (upd.needsInstallPermission) {
                                R.string.update_need_install_permission
                            } else {
                                R.string.update_ready_install
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onInstallUpdate,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_install_update),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                is AppUpdateState.Error -> {
                    Text(
                        text = stringResource(R.string.update_error_prefix, upd.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_check_updates),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        // Privacy & Stats + Reset
        SettingsSectionCard(title = stringResource(R.string.settings_offline_title)) {
            Text(
                text = stringResource(R.string.settings_offline_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            StatLine(stringResource(R.string.stats_indexed), state.indexedCount.toString())
            StatLine(stringResource(R.string.stats_pending), state.pendingCount.toString())
            if (state.failedCount > 0) {
                StatLine(stringResource(R.string.stats_failed), state.failedCount.toString())
            }
            StatLine(stringResource(R.string.stats_db_size), formatDbSize(state.databaseSizeBytes))
            state.lastIndexingError?.let { err ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = err,
                    style = ArchiveThemeTokens.textStyles.machineCodeSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = { showResetConfirm = true },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    text = stringResource(R.string.action_reset_index),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showReindexAllConfirm) {
        AlertDialog(
            onDismissRequest = { showReindexAllConfirm = false },
            title = {
                Text(
                    text = stringResource(R.string.dialog_reindex_all_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = pluralStringResource(
                        R.plurals.dialog_reindex_all_body,
                        state.totalActiveCount,
                        state.totalActiveCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReindexAllConfirm = false
                        onReindexAll()
                    },
                ) {
                    Text(stringResource(R.string.action_reindex_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReindexAllConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = {
                Text(
                    text = stringResource(R.string.dialog_reset_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = pluralStringResource(
                        R.plurals.dialog_reset_body,
                        state.totalActiveCount,
                        state.totalActiveCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        onResetIndex()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text(stringResource(R.string.action_reset_index))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ArchiveThemeTokens.colors.borderSubtle),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TtlSelectorRow(
    label: String,
    optionsDays: List<Int>,
    selectedDays: Int,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            optionsDays.forEach { days ->
                val isSelected = selectedDays == days
                Surface(
                    onClick = { onSelect(days) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .semantics {
                            selected = isSelected
                            role = Role.RadioButton
                        },
                ) {
                    Text(
                        text = pluralStringResource(R.plurals.days_count, days, days),
                        style = ArchiveThemeTokens.textStyles.numericCounter,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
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

private fun formatDbSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.forLanguageTag("ru-RU"), "%.1f МБ", mb)
    } else {
        val kb = (bytes / 1024.0).coerceAtLeast(1.0)
        String.format(Locale.forLanguageTag("ru-RU"), "%.0f КБ", kb)
    }
}
