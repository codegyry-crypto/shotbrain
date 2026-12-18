package com.example.shotbrain.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.shotbrain.domain.cleanup.CleanupPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.archiveDataStore: DataStore<Preferences> by preferencesDataStore(name = "archive_settings")

data class ArchiveSettings(
    val indexOnlyWhenCharging: Boolean = false,
    val semanticSearchEnabled: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val classifierVersion: Int = 0,
    val extraFolders: Set<String> = emptySet(),
    val cleanupPolicy: CleanupPolicy = CleanupPolicy(),
)

class ArchivePreferences(private val context: Context) {

    private val dataStore = context.archiveDataStore

    val settingsFlow: Flow<ArchiveSettings> = dataStore.data.map { prefs ->
        ArchiveSettings(
            indexOnlyWhenCharging = prefs[KEY_CHARGING_ONLY] ?: false,
            semanticSearchEnabled = prefs[KEY_SEMANTIC_SEARCH] ?: true,
            autoCheckUpdates = prefs[KEY_AUTO_CHECK_UPDATES] ?: true,
            classifierVersion = prefs[KEY_CLASSIFIER_VERSION] ?: 0,
            extraFolders = prefs[KEY_EXTRA_FOLDERS] ?: emptySet(),
            cleanupPolicy = CleanupPolicy(
                otpRetentionDays = prefs[KEY_OTP_DAYS] ?: 7,
                receiptRetentionDays = prefs[KEY_RECEIPT_DAYS] ?: 30,
                noTextRetentionDays = prefs[KEY_NO_TEXT_DAYS] ?: 30,
            ),
        )
    }

    suspend fun currentSettings(): ArchiveSettings = settingsFlow.first()

    suspend fun setIndexOnlyWhenCharging(enabled: Boolean) {
        dataStore.edit { it[KEY_CHARGING_ONLY] = enabled }
    }

    suspend fun setSemanticSearchEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_SEMANTIC_SEARCH] = enabled }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setClassifierVersion(version: Int) {
        dataStore.edit { it[KEY_CLASSIFIER_VERSION] = version }
    }

    suspend fun toggleExtraFolder(folderPath: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_EXTRA_FOLDERS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(folderPath)) {
                current.remove(folderPath)
            }
            prefs[KEY_EXTRA_FOLDERS] = current
        }
    }

    suspend fun setOtpRetentionDays(days: Int) {
        dataStore.edit { it[KEY_OTP_DAYS] = days.coerceIn(1, 365) }
    }

    suspend fun setReceiptRetentionDays(days: Int) {
        dataStore.edit { it[KEY_RECEIPT_DAYS] = days.coerceIn(7, 365) }
    }

    suspend fun setNoTextRetentionDays(days: Int) {
        dataStore.edit { it[KEY_NO_TEXT_DAYS] = days.coerceIn(7, 365) }
    }

    companion object {
        private val KEY_CHARGING_ONLY = booleanPreferencesKey("index_charging_only")
        private val KEY_SEMANTIC_SEARCH = booleanPreferencesKey("semantic_search_enabled")
        private val KEY_AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates")
        private val KEY_CLASSIFIER_VERSION = intPreferencesKey("classifier_version")
        private val KEY_EXTRA_FOLDERS = stringSetPreferencesKey("extra_folders")
        private val KEY_OTP_DAYS = intPreferencesKey("ttl_otp_days")
        private val KEY_RECEIPT_DAYS = intPreferencesKey("ttl_receipt_days")
        private val KEY_NO_TEXT_DAYS = intPreferencesKey("ttl_no_text_days")
    }
}
