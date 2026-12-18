package com.example.shotbrain.data.local

import android.content.Context
import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.example.shotbrain.data.local.dao.ScreenshotDao
import com.example.shotbrain.data.local.entity.ExtractedItemEntity
import com.example.shotbrain.data.local.entity.ScreenshotEntity
import com.example.shotbrain.data.local.entity.ScreenshotFtsEntity
import com.example.shotbrain.data.local.entity.ScreenshotTagCrossRef
import com.example.shotbrain.data.local.entity.TagEntity
import kotlinx.coroutines.Dispatchers

@Database(
    entities = [
        ScreenshotEntity::class,
        ScreenshotFtsEntity::class,
        ExtractedItemEntity::class,
        TagEntity::class,
        ScreenshotTagCrossRef::class,
    ],
    version = 2,
    exportSchema = true,
)
@ColumnTypeConverters(ArchiveConverters::class)
abstract class ArchiveDatabase : RoomDatabase() {
    abstract fun screenshotDao(): ScreenshotDao

    companion object {
        private const val DB_NAME = "shotbrain_archive.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override suspend fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "ALTER TABLE screenshots ADD COLUMN isCategoryManual INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        /**
         * Uses BundledSQLiteDriver so FTS5 works uniformly regardless of vendor SQLite builds.
         */
        fun create(context: Context): ArchiveDatabase =
            Room.databaseBuilder<ArchiveDatabase>(
                context = context.applicationContext,
                name = context.applicationContext.getDatabasePath(DB_NAME).absolutePath,
            )
                .setDriver(BundledSQLiteDriver())
                .addMigrations(MIGRATION_1_2)
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()

        fun createInMemory(): ArchiveDatabase =
            Room.inMemoryDatabaseBuilder<ArchiveDatabase>()
                .setDriver(BundledSQLiteDriver())
                .addMigrations(MIGRATION_1_2)
                .setQueryCoroutineContext(Dispatchers.IO)
                .build()
    }
}
