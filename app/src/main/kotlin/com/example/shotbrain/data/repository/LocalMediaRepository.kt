package com.example.shotbrain.data.repository

import android.net.Uri
import com.example.shotbrain.data.local.dao.ScreenshotDao
import com.example.shotbrain.data.local.entity.ExtractedItemEntity
import com.example.shotbrain.data.local.entity.ScreenshotEntity
import com.example.shotbrain.data.local.entity.ScreenshotTagCrossRef
import com.example.shotbrain.data.local.entity.TagEntity
import com.example.shotbrain.data.media.MediaStoreScanner
import com.example.shotbrain.data.media.SharedImageImporter
import com.example.shotbrain.data.worker.IndexScheduler
import com.example.shotbrain.domain.model.DateFilter
import com.example.shotbrain.domain.model.ExtractedItem
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.OcrLine
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.domain.model.Tag
import com.example.shotbrain.domain.repository.MediaRepository
import com.example.shotbrain.domain.search.EmbeddingProvider
import com.example.shotbrain.domain.search.FuzzyMatcher
import com.example.shotbrain.domain.search.HybridRanker
import com.example.shotbrain.domain.search.ScoredHit
import com.example.shotbrain.domain.search.TextNormalizer
import com.example.shotbrain.domain.search.VectorCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import java.util.Calendar

class LocalMediaRepository(
    private val screenshotDao: ScreenshotDao,
    private val scanner: MediaStoreScanner,
    private val sharedImporter: SharedImageImporter,
    private val indexScheduler: IndexScheduler,
    private val embeddingProvider: EmbeddingProvider,
    private val chargingOnlyProvider: suspend () -> Boolean = { false },
    private val semanticEnabledProvider: suspend () -> Boolean = { true },
) : MediaRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override fun observeFeed(
        query: String,
        category: ScreenshotCategory?,
        pinnedOnly: Boolean,
        dateFilter: DateFilter,
    ): Flow<List<Screenshot>> {
        val minCapturedAt = minEpochMsFor(dateFilter)
        val ftsQuery = TextNormalizer.toFts5PrefixQuery(query)

        if (ftsQuery.isEmpty()) {
            return screenshotDao.observeAll(
                category = category,
                pinnedOnly = pinnedOnly,
                minCapturedAtMs = minCapturedAt,
            ).map { list -> list.map { it.toDomain(matchedSnippet = null, json = json) } }
        }

        return screenshotDao.searchFts(
            ftsQuery = ftsQuery,
            category = category,
            pinnedOnly = pinnedOnly,
            minCapturedAtMs = minCapturedAt,
        ).map { ftsMatches ->
            val semanticOn = query.trim().length >= 3 &&
                embeddingProvider.isAvailable &&
                semanticEnabledProvider()

            val hybridResolved: List<ScreenshotEntity> = if (semanticOn) {
                val queryVec = runCatching { embeddingProvider.embed(query) }.getOrNull()
                if (queryVec != null) {
                    val vectors = screenshotDao.getVectorsOnce(
                        category = category,
                        pinnedOnly = pinnedOnly,
                        minCapturedAtMs = minCapturedAt,
                    )
                    val scored = vectors.map { row ->
                        ScoredHit(
                            screenshotId = row.id,
                            score = VectorCodec.cosineSimilarity(queryVec, VectorCodec.decode(row.embeddingBlob)),
                        )
                    }
                    val fusedIds = HybridRanker.fuse(
                        ftsRankedIds = ftsMatches.map { it.id },
                        semanticHits = scored,
                    )
                    if (fusedIds.isNotEmpty()) {
                        val existingById = ftsMatches.associateBy { it.id }
                        val missingIds = fusedIds.filter { it !in existingById }
                        val fetched = if (missingIds.isNotEmpty()) {
                            screenshotDao.getByIdsOnce(missingIds).associateBy { it.id }
                        } else {
                            emptyMap()
                        }
                        fusedIds.mapNotNull { id -> existingById[id] ?: fetched[id] }
                    } else {
                        emptyList()
                    }
                } else {
                    ftsMatches
                }
            } else {
                ftsMatches
            }

            val resolved = if (hybridResolved.isNotEmpty()) {
                hybridResolved
            } else {
                // Typo-tolerant fallback only when both FTS5 and semantic search return nothing.
                val candidates = screenshotDao.getAllActiveOnce(
                    category = category,
                    pinnedOnly = pinnedOnly,
                    minCapturedAtMs = minCapturedAt,
                )
                candidates.filter { entity ->
                    val haystack = "${entity.normalizedSearchText} ${entity.normalizedNote} ${entity.normalizedTags}"
                    FuzzyMatcher.matches(query, haystack)
                }
            }
            resolved.map { entity ->
                entity.toDomain(
                    matchedSnippet = buildSnippet(entity, query),
                    json = json,
                )
            }
        }
    }

    override fun observeScreenshot(id: Long): Flow<Screenshot?> =
        combine(
            screenshotDao.observeById(id),
            screenshotDao.observeExtractedItems(id),
            screenshotDao.observeTagsForScreenshot(id),
        ) { entity, items, tags ->
            entity?.toDomain(
                matchedSnippet = null,
                json = json,
                items = items.map { it.toDomain() },
                tags = tags.map { it.toDomain() },
            )
        }

    override fun observeCategoryCounts(): Flow<Map<ScreenshotCategory, Int>> =
        screenshotDao.observeCategoryCounts().map { rows ->
            rows.associate { it.primaryCategory to it.count }
        }

    override fun observeTotalActiveCount(): Flow<Int> =
        screenshotDao.observeCountAllActive()

    override fun observePinnedCount(): Flow<Int> =
        screenshotDao.observePinnedCount()

    override suspend fun syncFromMediaStore(): Int {
        val insertedCount = scanner.syncScreenshots()
        val pendingCount = screenshotDao.countByIndexState(IndexState.PENDING)
        if (insertedCount > 0 || pendingCount > 0) {
            indexScheduler.enqueueSyncAndIndex(requiresCharging = chargingOnlyProvider(), forceReplace = false)
        }
        indexScheduler.scheduleContentUriObserver()
        return insertedCount
    }

    override suspend fun importSharedImage(uri: Uri): Long? {
        val id = sharedImporter.importSharedUri(uri) ?: return null
        indexScheduler.enqueueReindexSingle(id)
        return id
    }

    override suspend fun togglePin(id: Long, pinned: Boolean) {
        screenshotDao.updatePinned(id = id, pinned = pinned)
    }

    override suspend fun setManualCategory(id: Long, category: ScreenshotCategory) {
        screenshotDao.updateCategory(id = id, category = category, manual = true)
    }

    override suspend fun updateUserNote(id: Long, note: String) {
        screenshotDao.updateNote(
            id = id,
            note = note.trim(),
            normalizedNote = TextNormalizer.normalizeForIndex(note),
        )
    }

    override suspend fun addTag(screenshotId: Long, tagName: String) {
        val clean = tagName.trim()
        val normalized = TextNormalizer.normalizeForIndex(clean)
        if (normalized.isEmpty()) return

        val existing = screenshotDao.findTagByNormalizedName(normalized)
        val tagId = existing?.id ?: run {
            val inserted = screenshotDao.insertTag(TagEntity(name = clean, normalizedName = normalized))
            if (inserted > 0L) inserted else screenshotDao.findTagByNormalizedName(normalized)?.id ?: return
        }

        screenshotDao.attachTag(ScreenshotTagCrossRef(screenshotId = screenshotId, tagId = tagId))
        syncNormalizedTags(screenshotId)
    }

    override suspend fun removeTag(screenshotId: Long, tagId: Long) {
        screenshotDao.detachTag(screenshotId = screenshotId, tagId = tagId)
        syncNormalizedTags(screenshotId)
    }

    override suspend fun requestReindex(screenshotId: Long) {
        screenshotDao.updateIndexState(screenshotId, IndexState.PENDING)
        indexScheduler.enqueueReindexSingle(screenshotId)
    }

    private suspend fun syncNormalizedTags(screenshotId: Long) {
        val tags = screenshotDao.getTagsForScreenshotOnce(screenshotId)
        val combined = tags.joinToString(separator = " ") { it.normalizedName }
        screenshotDao.updateNormalizedTags(screenshotId, combined)
    }

    private fun minEpochMsFor(filter: DateFilter): Long {
        val cal = Calendar.getInstance()
        return when (filter) {
            DateFilter.ALL -> 0L
            DateFilter.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }

            DateFilter.LAST_7_DAYS -> System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
            DateFilter.LAST_30_DAYS -> System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
        }
    }

    private fun buildSnippet(entity: ScreenshotEntity, rawQuery: String): String? {
        val cleanName = entity.displayName.substringBeforeLast('.').replace('_', ' ')
        val token = TextNormalizer.normalizeForIndex(rawQuery)
            .split(' ')
            .firstOrNull { it.isNotBlank() }

        val candidates = listOf(entity.userNote, entity.ocrText, entity.qrPayload, cleanName)
            .filter { it.isNotBlank() }
        if (candidates.isEmpty()) return null

        val matchedSource = if (token != null) {
            candidates.firstOrNull { TextNormalizer.normalizeForIndex(it).contains(token) } ?: candidates.first()
        } else {
            candidates.first()
        }

        if (token == null) return matchedSource.take(84)
        val normalizedSource = TextNormalizer.normalizeForIndex(matchedSource)
        val matchIndex = normalizedSource.indexOf(token)
        if (matchIndex < 0) return matchedSource.take(84)

        val start = (matchIndex - 24).coerceAtLeast(0)
        val end = (matchIndex + token.length + 56).coerceAtMost(matchedSource.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < matchedSource.length) "…" else ""
        return prefix + matchedSource.substring(start, end).replace('\n', ' ').trim() + suffix
    }
}

private fun ScreenshotEntity.toDomain(
    matchedSnippet: String?,
    json: Json,
    items: List<ExtractedItem> = emptyList(),
    tags: List<Tag> = emptyList(),
): Screenshot {
    val parsedLines = if (ocrBlocksJson.isBlank()) {
        emptyList()
    } else {
        runCatching { json.decodeFromString<List<OcrLine>>(ocrBlocksJson) }.getOrDefault(emptyList())
    }
    return Screenshot(
        id = id,
        mediaStoreId = mediaStoreId,
        contentUri = contentUri,
        displayName = displayName,
        relativePath = relativePath,
        capturedAtEpochMs = capturedAtEpochMs,
        sizeBytes = sizeBytes,
        widthPx = widthPx,
        heightPx = heightPx,
        ocrText = ocrText,
        ocrLines = parsedLines,
        qrPayload = qrPayload,
        userNote = userNote,
        category = primaryCategory,
        isCategoryManual = isCategoryManual,
        indexState = indexState,
        isPinned = isPinned,
        isTrashed = isTrashed,
        matchedSnippet = matchedSnippet,
        tags = tags,
        extractedItems = items,
    )
}

private fun ExtractedItemEntity.toDomain(): ExtractedItem = ExtractedItem(
    id = id,
    screenshotId = screenshotId,
    type = type,
    label = label,
    value = value,
    secondaryValue = secondaryValue,
)

private fun TagEntity.toDomain(): Tag = Tag(
    id = id,
    name = name,
)
