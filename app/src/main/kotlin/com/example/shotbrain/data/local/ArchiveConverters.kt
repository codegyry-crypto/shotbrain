package com.example.shotbrain.data.local

import androidx.room3.ColumnTypeConverter
import com.example.shotbrain.domain.model.ExtractedItemType
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.ScreenshotCategory

class ArchiveConverters {

    @ColumnTypeConverter
    fun fromCategory(value: ScreenshotCategory): String = value.name

    @ColumnTypeConverter
    fun toCategory(value: String): ScreenshotCategory =
        ScreenshotCategory.entries.firstOrNull { it.name == value } ?: ScreenshotCategory.OTHER

    @ColumnTypeConverter
    fun fromIndexState(value: IndexState): String = value.name

    @ColumnTypeConverter
    fun toIndexState(value: String): IndexState =
        IndexState.entries.firstOrNull { it.name == value } ?: IndexState.PENDING

    @ColumnTypeConverter
    fun fromExtractedType(value: ExtractedItemType): String = value.name

    @ColumnTypeConverter
    fun toExtractedType(value: String): ExtractedItemType =
        ExtractedItemType.entries.firstOrNull { it.name == value } ?: ExtractedItemType.QR_RAW
}
