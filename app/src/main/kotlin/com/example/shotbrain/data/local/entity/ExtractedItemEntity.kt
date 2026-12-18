package com.example.shotbrain.data.local.entity

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey
import com.example.shotbrain.domain.model.ExtractedItemType

@Entity(
    tableName = "extracted_items",
    foreignKeys = [
        ForeignKey(
            entity = ScreenshotEntity::class,
            parentColumns = ["id"],
            childColumns = ["screenshotId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["screenshotId"]),
        Index(value = ["type"]),
    ],
)
data class ExtractedItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val screenshotId: Long,
    val type: ExtractedItemType,
    val label: String,
    val value: String,
    val secondaryValue: String? = null,
)
