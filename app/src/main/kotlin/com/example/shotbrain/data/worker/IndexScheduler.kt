package com.example.shotbrain.data.worker

import android.content.Context
import android.provider.MediaStore
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class IndexScheduler(private val context: Context) {

    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    fun enqueueSyncAndIndex(
        requiresCharging: Boolean = false,
        forceReplace: Boolean = false,
    ) {
        val constraints = Constraints.Builder()
            .setRequiresCharging(requiresCharging)
            .build()
        val request = OneTimeWorkRequestBuilder<ScreenshotIndexWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(
            UNIQUE_SYNC_WORK,
            if (forceReplace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    fun enqueueReindexSingle(screenshotId: Long) {
        val request = OneTimeWorkRequestBuilder<ScreenshotIndexWorker>()
            .setInputData(workDataOf(ScreenshotIndexWorker.KEY_SINGLE_SCREENSHOT_ID to screenshotId))
            .build()
        workManager.enqueueUniqueWork(
            "${UNIQUE_SINGLE_PREFIX}_$screenshotId",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun scheduleContentUriObserver(replaceExisting: Boolean = false) {
        val constraints = Constraints.Builder()
            .addContentUriTrigger(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true)
            .setTriggerContentUpdateDelay(2, TimeUnit.SECONDS)
            .setTriggerContentMaxDelay(10, TimeUnit.SECONDS)
            .build()

        val request = OneTimeWorkRequestBuilder<ScreenshotIndexWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(ScreenshotIndexWorker.KEY_FROM_CONTENT_TRIGGER to true))
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_CONTENT_OBSERVER_WORK,
            if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    companion object {
        private const val UNIQUE_SYNC_WORK = "shotbrain_sync_and_index"
        private const val UNIQUE_CONTENT_OBSERVER_WORK = "shotbrain_mediastore_observer"
        private const val UNIQUE_SINGLE_PREFIX = "shotbrain_reindex_single"
    }
}
