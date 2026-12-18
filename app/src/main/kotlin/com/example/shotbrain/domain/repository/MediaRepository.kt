package com.example.shotbrain.domain.repository

import android.net.Uri
import com.example.shotbrain.domain.model.DateFilter
import com.example.shotbrain.domain.model.Screenshot
import com.example.shotbrain.domain.model.ScreenshotCategory
import kotlinx.coroutines.flow.Flow

interface MediaRepository {
    fun observeFeed(
        query: String,
        category: ScreenshotCategory?,
        pinnedOnly: Boolean,
        dateFilter: DateFilter = DateFilter.ALL,
    ): Flow<List<Screenshot>>

    fun observeScreenshot(id: Long): Flow<Screenshot?>
    fun observeCategoryCounts(): Flow<Map<ScreenshotCategory, Int>>
    fun observeTotalActiveCount(): Flow<Int>
    fun observePinnedCount(): Flow<Int>
    suspend fun syncFromMediaStore(): Int
    suspend fun importSharedImage(uri: Uri): Long?
    suspend fun togglePin(id: Long, pinned: Boolean)
    suspend fun setManualCategory(id: Long, category: ScreenshotCategory)
    suspend fun updateUserNote(id: Long, note: String)
    suspend fun addTag(screenshotId: Long, tagName: String)
    suspend fun removeTag(screenshotId: Long, tagId: Long)
    suspend fun requestReindex(screenshotId: Long)
}
