package com.example.shotbrain.data.local.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Fts5
import androidx.room3.FtsOptions
import androidx.room3.PrimaryKey

@Fts5(
    contentEntity = ScreenshotEntity::class,
    contentRowId = "id",
    tokenizer = FtsOptions.TOKENIZER_UNICODE61,
    prefix = [2, 3],
)
@Entity(tableName = "screenshots_fts")
data class ScreenshotFtsEntity(
    @PrimaryKey
    @ColumnInfo(name = "rowid")
    val rowid: Long = 0L,
    val normalizedSearchText: String,
    val normalizedNote: String,
    val normalizedTags: String,
    val displayName: String,
)
