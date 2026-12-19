package com.example.shotbrain.data.local

import com.example.shotbrain.data.local.dao.ScreenshotDao
import com.example.shotbrain.data.local.entity.ExtractedItemEntity
import com.example.shotbrain.data.local.entity.ScreenshotEntity
import com.example.shotbrain.domain.model.ExtractedItemType
import com.example.shotbrain.domain.model.IndexState
import com.example.shotbrain.domain.model.ScreenshotCategory
import com.example.shotbrain.domain.search.TextNormalizer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ArchiveDatabaseFts5Test {

    private lateinit var database: ArchiveDatabase
    private lateinit var dao: ScreenshotDao

    @Before
    fun setUp() {
        database = ArchiveDatabase.createInMemory()
        dao = database.screenshotDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun fts5_searchesCyrillicWithPrefixAndYoNormalization() = runTest {
        val wifiText = "Сеть: DomRu-5G. Пароль от роутера у Серёги: 94kT-71pM"
        val receiptText = "Аптека 36.6 Ибупрофен 215 ₽ ИТОГО 855 ₽"

        dao.upsert(
            sampleEntity(
                mediaStoreId = 1L,
                displayName = "Screenshot_wifi.png",
                ocrText = wifiText,
                category = ScreenshotCategory.CODES_AND_PASSWORDS,
            ),
        )
        dao.upsert(
            sampleEntity(
                mediaStoreId = 2L,
                displayName = "Screenshot_receipt.png",
                ocrText = receiptText,
                category = ScreenshotCategory.RECEIPTS,
            ),
        )

        val byPrefix = dao.searchFtsOnce(TextNormalizer.toFts5PrefixQuery("парол"))
        assertEquals(1, byPrefix.size)
        assertEquals(1L, byPrefix.first().mediaStoreId)

        val byYeForYo = dao.searchFtsOnce(TextNormalizer.toFts5PrefixQuery("Сереги"))
        assertEquals(1, byYeForYo.size)
        assertEquals(1L, byYeForYo.first().mediaStoreId)

        val byReceipt = dao.searchFtsOnce(TextNormalizer.toFts5PrefixQuery("ибупроф"))
        assertEquals(1, byReceipt.size)
        assertEquals(2L, byReceipt.first().mediaStoreId)
    }

    @Test
    fun fts5_syncsUpdatedUserNoteAndExcludesTrashedItems() = runTest {
        val id = dao.upsert(
            sampleEntity(
                mediaStoreId = 10L,
                displayName = "Screenshot_door.png",
                ocrText = "Подъезд 3, код #4829",
                category = ScreenshotCategory.ADDRESSES,
            ),
        )

        val note = "Квартира бабушки на Пёстрой улице"
        dao.updateNote(id = id, note = note, normalizedNote = TextNormalizer.normalizeForIndex(note))

        val foundByNote = dao.searchFtsOnce(TextNormalizer.toFts5PrefixQuery("пестрой"))
        assertEquals(1, foundByNote.size)
        assertEquals(id, foundByNote.first().id)

        dao.markTrashed(ids = listOf(id), trashed = true)
        val afterTrash = dao.searchFtsOnce(TextNormalizer.toFts5PrefixQuery("пестрой"))
        assertTrue(afterTrash.isEmpty())
    }

    @Test
    fun extractedItems_cascadeDeleteWithScreenshot() = runTest {
        val id = dao.upsert(
            sampleEntity(
                mediaStoreId = 20L,
                displayName = "Screenshot_code.png",
                ocrText = "Код подтверждения 739104",
                category = ScreenshotCategory.CODES_AND_PASSWORDS,
            ),
        )
        dao.replaceExtractedItems(
            screenshotId = id,
            items = listOf(
                ExtractedItemEntity(
                    screenshotId = id,
                    type = ExtractedItemType.OTP_OR_CODE,
                    label = "Код",
                    value = "739104",
                ),
            ),
        )
        assertEquals(1, dao.observeExtractedItems(id).first().size)

        dao.deleteMissingMedia(activeMediaStoreIds = listOf(999L))
        assertTrue(dao.observeExtractedItems(id).first().isEmpty())
    }

    @Test
    fun vectorBlob_persistsAndQueriesThroughBundledSqlite() = runTest {
        val id = dao.upsert(
            sampleEntity(
                mediaStoreId = 30L,
                displayName = "Screenshot_coffee.png",
                ocrText = "Кофейня Свет фильтр-кофе",
                category = ScreenshotCategory.ADDRESSES,
            ),
        )
        val vec = com.example.shotbrain.domain.search.VectorCodec.l2Normalize(floatArrayOf(1f, 2f, 3f, 4f))
        dao.updateEmbedding(id, com.example.shotbrain.domain.search.VectorCodec.encode(vec))

        val rows = dao.getVectorsOnce(category = null, pinnedOnly = false)
        assertEquals(1, rows.size)
        assertEquals(id, rows.first().id)
        val restored = com.example.shotbrain.domain.search.VectorCodec.decode(rows.first().embeddingBlob)
        assertEquals(1.0f, com.example.shotbrain.domain.search.VectorCodec.cosineSimilarity(vec, restored), 0.0001f)
    }

    @Test
    fun incrementalSync_neverResetsAlreadyIndexedScreenshots() = runTest {
        val indexedId = dao.upsert(
            sampleEntity(
                mediaStoreId = 100L,
                displayName = "Screenshot_20261219_100.png",
                ocrText = "Привет, как дела?",
                category = ScreenshotCategory.CHATS,
            ),
        )
        val existingIds = dao.getAllMediaStoreIdsOnce().toHashSet()
        assertTrue(100L in existingIds)

        val incoming = listOf(
            sampleEntity(
                mediaStoreId = 100L,
                displayName = "Screenshot_20261219_100.png",
                ocrText = "",
                category = ScreenshotCategory.OTHER,
            ).copy(indexState = IndexState.PENDING),
            sampleEntity(
                mediaStoreId = 101L,
                displayName = "Screenshot_20261219_101.png",
                ocrText = "",
                category = ScreenshotCategory.OTHER,
            ).copy(indexState = IndexState.PENDING),
        )

        val newOnly = incoming.filter { it.mediaStoreId !in existingIds }
        assertEquals(1, newOnly.size)
        assertEquals(101L, newOnly.first().mediaStoreId)
        dao.insertAll(newOnly)

        val kept = dao.getById(indexedId)
        assertEquals(IndexState.INDEXED, kept?.indexState)
        assertEquals(ScreenshotCategory.CHATS, kept?.primaryCategory)
        assertEquals("Привет, как дела?", kept?.ocrText)
        assertEquals(1, dao.countByIndexState(IndexState.PENDING))
        assertEquals(1, dao.countByIndexState(IndexState.INDEXED))
    }

    private fun sampleEntity(
        mediaStoreId: Long,
        displayName: String,
        ocrText: String,
        category: ScreenshotCategory,
    ): ScreenshotEntity = ScreenshotEntity(
        mediaStoreId = mediaStoreId,
        contentUri = "content://media/external/images/media/$mediaStoreId",
        displayName = displayName,
        relativePath = "Pictures/Screenshots/",
        capturedAtEpochMs = 1_797_600_000_000L + mediaStoreId,
        modifiedAtEpochMs = 1_797_600_000_000L + mediaStoreId,
        sizeBytes = 320_000L,
        widthPx = 1080,
        heightPx = 1920,
        contentHash = "hash_$mediaStoreId",
        ocrText = ocrText,
        primaryCategory = category,
        indexState = IndexState.INDEXED,
        normalizedSearchText = TextNormalizer.normalizeForIndex("$ocrText $displayName"),
    )
}
