package com.example.shotbrain.data.worker

import android.content.Context
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.shotbrain.ShotBrainApp
import com.example.shotbrain.data.local.entity.ExtractedItemEntity
import com.example.shotbrain.data.local.entity.ScreenshotEntity
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.parser.CategoryClassifier
import com.example.shotbrain.domain.parser.EntityExtractor
import com.example.shotbrain.domain.search.TextNormalizer
import com.example.shotbrain.ui.permissions.MediaAccessLevel
import com.example.shotbrain.ui.permissions.MediaPermissions
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ScreenshotIndexWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun doWork(): Result {
        val app = applicationContext as? ShotBrainApp ?: return Result.failure()
        val container = app.container
        val dao = container.database.screenshotDao()
        val coordinator = container.indexingCoordinator

        val singleScreenshotId = inputData.getLong(KEY_SINGLE_SCREENSHOT_ID, -1L)
        val isContentTrigger = inputData.getBoolean(KEY_FROM_CONTENT_TRIGGER, false)

        return try {
            if (singleScreenshotId > 0L) {
                val target = dao.getById(singleScreenshotId)
                if (target != null) {
                    indexSingle(target)
                }
                return Result.success()
            }

            if (MediaPermissions.checkAccess(applicationContext) != MediaAccessLevel.NONE) {
                container.mediaStoreScanner.syncScreenshots()
            }

            migrateClassifierIfNeeded(container)

            val pendingAtStart = dao.countByIndexState(IndexState.PENDING)
            if (coordinator.isPaused.value) {
                if (pendingAtStart > 0) {
                    coordinator.updateProgress(processed = 0, total = pendingAtStart)
                }
                return Result.success()
            }

            if (pendingAtStart == 0) {
                coordinator.clear()
                return Result.success()
            }

            var processedInRun = 0
            var pendingBatch = dao.getByIndexState(IndexState.PENDING, limit = BATCH_SIZE)
            while (pendingBatch.isNotEmpty() && !isStopped && !coordinator.isPaused.value) {
                for (entity in pendingBatch) {
                    if (isStopped || coordinator.isPaused.value) break
                    val remaining = dao.countByIndexState(IndexState.PENDING)
                    val totalForBanner = maxOf(pendingAtStart, processedInRun + remaining)
                    coordinator.updateProgress(
                        processed = processedInRun,
                        total = totalForBanner,
                    )
                    indexSingle(entity)
                    processedInRun++
                }
                pendingBatch = dao.getByIndexState(IndexState.PENDING, limit = BATCH_SIZE)
            }

            val remainingAfter = dao.countByIndexState(IndexState.PENDING)
            if (remainingAfter == 0) {
                coordinator.clear()
            } else {
                coordinator.updateProgress(
                    processed = processedInRun,
                    total = maxOf(pendingAtStart, processedInRun + remainingAfter),
                )
            }

            Result.success()
        } catch (_: SecurityException) {
            coordinator.clear()
            Result.success()
        } catch (_: Throwable) {
            Result.retry()
        } finally {
            // ContentUriTriggers fire once per WorkRequest; always re-arm continuous observation.
            if (isContentTrigger) {
                container.indexScheduler.scheduleContentUriObserver(replaceExisting = true)
            }
        }
    }

    private suspend fun indexSingle(entity: ScreenshotEntity) {
        val container = (applicationContext as ShotBrainApp).container
        val dao = container.database.screenshotDao()

        val bitmap = container.imageLoader.loadBitmap(entity.contentUri.toUri())
        if (bitmap == null) {
            container.indexingCoordinator.reportError("ImageDecodeFailed")
            dao.updateIndexState(entity.id, IndexState.FAILED)
            return
        }

        try {
            val ocrResult = try {
                container.ocrEngine.recognize(bitmap)
            } catch (t: Throwable) {
                container.indexingCoordinator.reportError(t::class.java.simpleName.ifBlank { "OcrError" })
                dao.updateIndexState(entity.id, IndexState.FAILED)
                return
            }
            container.indexingCoordinator.clearError()

            val qrPayload = runCatching { container.barcodeDecoder.decode(bitmap) }.getOrDefault("")
            val dHash = runCatching { com.example.shotbrain.data.ocr.DHashCalculator.compute(bitmap) }.getOrNull()

            val extracted = EntityExtractor.extract(
                screenshotId = entity.id,
                ocrText = ocrResult.fullText,
                qrPayload = qrPayload,
            )
            val category = if (entity.isCategoryManual) {
                entity.primaryCategory
            } else {
                CategoryClassifier.classify(
                    ocrText = ocrResult.fullText,
                    qrPayload = qrPayload,
                    items = extracted,
                )
            }
            val blocksJson = if (ocrResult.lines.isEmpty()) {
                ""
            } else {
                runCatching { json.encodeToString(ocrResult.lines) }.getOrDefault("")
            }

            val cleanName = entity.displayName.substringBeforeLast('.').replace('_', ' ')
            val searchable = listOf(ocrResult.fullText, qrPayload, cleanName)
                .filter { it.isNotBlank() }
                .joinToString(separator = " ")

            val settings = container.preferences.currentSettings()
            val embeddingBlob = if (settings.semanticSearchEnabled && container.embeddingProvider.isAvailable) {
                val semanticInput = listOf(entity.userNote, ocrResult.fullText, cleanName)
                    .filter { it.isNotBlank() }
                    .joinToString(separator = " ")
                runCatching { container.embeddingProvider.embed(semanticInput) }
                    .getOrNull()
                    ?.let { com.example.shotbrain.domain.search.VectorCodec.encode(it) }
            } else {
                null
            }

            dao.updateOcrResult(
                id = entity.id,
                ocrText = ocrResult.fullText,
                ocrBlocksJson = blocksJson,
                qrPayload = qrPayload,
                perceptualHash = dHash,
                embeddingBlob = embeddingBlob,
                category = category,
                normalizedSearchText = TextNormalizer.normalizeForIndex(searchable),
                indexState = IndexState.INDEXED,
            )

            dao.replaceExtractedItems(
                screenshotId = entity.id,
                items = extracted.map { item ->
                    ExtractedItemEntity(
                        screenshotId = entity.id,
                        type = item.type,
                        label = item.label,
                        value = item.value,
                        secondaryValue = item.secondaryValue,
                    )
                },
            )
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun migrateClassifierIfNeeded(container: com.example.shotbrain.di.AppContainer) {
        val settings = container.preferences.currentSettings()
        if (settings.classifierVersion >= CURRENT_CLASSIFIER_VERSION) return

        val dao = container.database.screenshotDao()
        dao.resetFailedToPending()

        val indexed = dao.getAllByIndexStateOnce(IndexState.INDEXED)
        for (entity in indexed) {
            // Never reset already-indexed screenshots back to PENDING on app updates.
            if (entity.ocrText.isBlank() && entity.qrPayload.isBlank()) {
                continue
            }
            val extracted = EntityExtractor.extract(
                screenshotId = entity.id,
                ocrText = entity.ocrText,
                qrPayload = entity.qrPayload,
            )
            dao.replaceExtractedItems(
                screenshotId = entity.id,
                items = extracted.map { item ->
                    ExtractedItemEntity(
                        screenshotId = entity.id,
                        type = item.type,
                        label = item.label,
                        value = item.value,
                        secondaryValue = item.secondaryValue,
                    )
                },
            )
            if (!entity.isCategoryManual) {
                val category = CategoryClassifier.classify(
                    ocrText = entity.ocrText,
                    qrPayload = entity.qrPayload,
                    items = extracted,
                )
                if (category != entity.primaryCategory) {
                    dao.updateCategory(entity.id, category, manual = false)
                }
            }
        }

        container.preferences.setClassifierVersion(CURRENT_CLASSIFIER_VERSION)
    }

    companion object {
        const val KEY_SINGLE_SCREENSHOT_ID = "single_screenshot_id"
        const val KEY_FROM_CONTENT_TRIGGER = "from_content_trigger"
        private const val BATCH_SIZE = 8
        private const val CURRENT_CLASSIFIER_VERSION = 3
    }
}
