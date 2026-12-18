package com.example.shotbrain.di

import android.content.Context
import com.example.shotbrain.BuildConfig
import com.example.shotbrain.data.backup.IndexBackupManager
import com.example.shotbrain.data.local.ArchiveDatabase
import com.example.shotbrain.data.media.MediaStoreScanner
import com.example.shotbrain.data.media.SharedImageImporter
import com.example.shotbrain.data.media.TrashManager
import com.example.shotbrain.data.ocr.ImageLoader
import com.example.shotbrain.data.ocr.PaddleOcrOnnxEngine
import com.example.shotbrain.data.ocr.ZxingBarcodeDecoder
import com.example.shotbrain.data.repository.LocalMediaRepository
import com.example.shotbrain.data.search.OnnxRuBertEmbeddingProvider
import com.example.shotbrain.data.settings.ArchivePreferences
import com.example.shotbrain.data.update.AppUpdateInstaller
import com.example.shotbrain.data.update.GitHubUpdater
import com.example.shotbrain.data.update.UpdateCoordinator
import com.example.shotbrain.data.worker.IndexScheduler
import com.example.shotbrain.data.worker.IndexingCoordinator
import com.example.shotbrain.domain.ocr.OcrEngine
import com.example.shotbrain.domain.repository.MediaRepository
import com.example.shotbrain.domain.search.EmbeddingProvider

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val preferences: ArchivePreferences by lazy {
        ArchivePreferences(appContext)
    }

    val database: ArchiveDatabase by lazy {
        ArchiveDatabase.create(appContext)
    }

    val imageLoader: ImageLoader by lazy {
        ImageLoader(appContext)
    }

    val ocrEngine: OcrEngine by lazy {
        PaddleOcrOnnxEngine(appContext)
    }

    val barcodeDecoder: ZxingBarcodeDecoder by lazy {
        ZxingBarcodeDecoder()
    }

    val embeddingProvider: EmbeddingProvider by lazy {
        OnnxRuBertEmbeddingProvider(appContext)
    }

    val indexingCoordinator: IndexingCoordinator by lazy {
        IndexingCoordinator()
    }

    val indexScheduler: IndexScheduler by lazy {
        IndexScheduler(appContext)
    }

    val mediaStoreScanner: MediaStoreScanner by lazy {
        MediaStoreScanner(
            context = appContext,
            screenshotDao = database.screenshotDao(),
            extraFoldersProvider = { preferences.currentSettings().extraFolders },
        )
    }

    val sharedImageImporter: SharedImageImporter by lazy {
        SharedImageImporter(appContext, database.screenshotDao())
    }

    val trashManager: TrashManager by lazy {
        TrashManager(appContext, database.screenshotDao())
    }

    val backupManager: IndexBackupManager by lazy {
        IndexBackupManager(appContext, database.screenshotDao())
    }

    val gitHubUpdater: GitHubUpdater by lazy {
        GitHubUpdater(
            context = appContext,
            repoSlug = BuildConfig.GITHUB_REPO,
            currentVersion = BuildConfig.VERSION_NAME,
        )
    }

    val updateInstaller: AppUpdateInstaller by lazy {
        AppUpdateInstaller(appContext)
    }

    val updateCoordinator: UpdateCoordinator by lazy {
        UpdateCoordinator(
            context = appContext,
            updater = gitHubUpdater,
            installer = updateInstaller,
        )
    }

    val mediaRepository: MediaRepository by lazy {
        LocalMediaRepository(
            screenshotDao = database.screenshotDao(),
            scanner = mediaStoreScanner,
            sharedImporter = sharedImageImporter,
            indexScheduler = indexScheduler,
            embeddingProvider = embeddingProvider,
            chargingOnlyProvider = { preferences.currentSettings().indexOnlyWhenCharging },
            semanticEnabledProvider = { preferences.currentSettings().semanticSearchEnabled },
        )
    }

    fun databaseSizeBytes(): Long {
        val dbFile = appContext.getDatabasePath("shotbrain_archive.db")
        val walFile = appContext.getDatabasePath("shotbrain_archive.db-wal")
        return (if (dbFile.exists()) dbFile.length() else 0L) +
            (if (walFile.exists()) walFile.length() else 0L)
    }
}
