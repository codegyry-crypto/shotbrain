package com.example.shotbrain.data.backup

import android.content.Context
import android.net.Uri
import com.example.shotbrain.data.local.dao.ScreenshotDao
import com.example.shotbrain.data.local.entity.ScreenshotTagCrossRef
import com.example.shotbrain.data.local.entity.TagEntity
import com.example.shotbrain.domain.search.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class BackupEntry(
    val mediaStoreId: Long,
    val contentHash: String,
    val displayName: String,
    val isPinned: Boolean,
    val userNote: String,
    val tags: List<String>,
)

@Serializable
data class ArchiveBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtEpochMs: Long,
    val entries: List<BackupEntry>,
)

object IndexBackupCodec {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun encode(payload: ArchiveBackupPayload): String = json.encodeToString(payload)

    fun decode(raw: String): ArchiveBackupPayload = json.decodeFromString(raw)
}

class IndexBackupManager(
    private val context: Context,
    private val screenshotDao: ScreenshotDao,
) {

    suspend fun exportToUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val all = screenshotDao.getAllActiveOnce(category = null, pinnedOnly = false)
        val entries = all.mapNotNull { entity ->
            val tags = screenshotDao.getTagsForScreenshotOnce(entity.id).map { it.name }
            if (!entity.isPinned && entity.userNote.isBlank() && tags.isEmpty()) {
                null
            } else {
                BackupEntry(
                    mediaStoreId = entity.mediaStoreId,
                    contentHash = entity.contentHash,
                    displayName = entity.displayName,
                    isPinned = entity.isPinned,
                    userNote = entity.userNote,
                    tags = tags,
                )
            }
        }

        val payload = ArchiveBackupPayload(
            exportedAtEpochMs = System.currentTimeMillis(),
            entries = entries,
        )
        val encoded = IndexBackupCodec.encode(payload)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(encoded.toByteArray(Charsets.UTF_8))
        } ?: error("Не удалось открыть файл для записи")
        entries.size
    }

    suspend fun importFromUri(uri: Uri): Int = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: error("Не удалось прочитать файл")

        val payload = IndexBackupCodec.decode(raw)
        var restored = 0
        for (entry in payload.entries) {
            val target = screenshotDao.getByContentHash(entry.contentHash)
                ?: screenshotDao.getByMediaStoreId(entry.mediaStoreId)
                ?: continue

            screenshotDao.updatePinned(target.id, entry.isPinned)
            if (entry.userNote.isNotBlank()) {
                screenshotDao.updateNote(
                    id = target.id,
                    note = entry.userNote.trim(),
                    normalizedNote = TextNormalizer.normalizeForIndex(entry.userNote),
                )
            }
            for (tagName in entry.tags) {
                val normalized = TextNormalizer.normalizeForIndex(tagName)
                if (normalized.isEmpty()) continue
                val existing = screenshotDao.findTagByNormalizedName(normalized)
                val tagId = existing?.id ?: screenshotDao.insertTag(
                    TagEntity(name = tagName.trim(), normalizedName = normalized),
                ).takeIf { it > 0L } ?: screenshotDao.findTagByNormalizedName(normalized)?.id ?: continue
                screenshotDao.attachTag(ScreenshotTagCrossRef(target.id, tagId))
            }
            val syncedTags = screenshotDao.getTagsForScreenshotOnce(target.id)
            screenshotDao.updateNormalizedTags(
                target.id,
                syncedTags.joinToString(" ") { it.normalizedName },
            )
            restored++
        }
        restored
    }
}
