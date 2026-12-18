package com.example.shotbrain.data.backup

import org.junit.Assert.assertEquals
import org.junit.Test

class IndexBackupCodecTest {

    @Test
    fun roundTripsRussianNotesTagsAndPins() {
        val original = ArchiveBackupPayload(
            exportedAtEpochMs = 1_797_600_000_000L,
            entries = listOf(
                BackupEntry(
                    mediaStoreId = 42L,
                    contentHash = "abc123",
                    displayName = "Wi-Fi_кухня.png",
                    isPinned = true,
                    userNote = "Роутер у Серёги на верхней полке",
                    tags = listOf("дом", "вайфай"),
                ),
            ),
        )

        val encoded = IndexBackupCodec.encode(original)
        val decoded = IndexBackupCodec.decode(encoded)
        assertEquals(original, decoded)
    }
}
