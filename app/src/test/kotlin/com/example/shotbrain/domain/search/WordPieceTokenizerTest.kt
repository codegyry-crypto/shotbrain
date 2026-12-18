package com.example.shotbrain.domain.search

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordPieceTokenizerTest {

    @Test
    fun tokenizesRussianWordsWithSubwordsAndSpecialTokens() {
        val vocab = listOf(
            "[PAD]",
            "[UNK]",
            "[CLS]",
            "[SEP]",
            "[MASK]",
            "Пароль",
            "от",
            "роут",
            "##ера",
            ":",
            "94",
        )
        val tokenizer = WordPieceTokenizer.fromVocabLines(vocab, maxLength = 16)
        val result = tokenizer.tokenize("Пароль от роутера: 94")

        // [CLS]=2, Пароль=5, от=6, роут=7, ##ера=8, :=9, 94=10, [SEP]=3
        assertArrayEquals(longArrayOf(2L, 5L, 6L, 7L, 8L, 9L, 10L, 3L), result.inputIds)
        assertEquals(result.inputIds.size, result.attentionMask.size)
        assertTrue(result.attentionMask.all { it == 1L })
        assertTrue(result.tokenTypeIds.all { it == 0L })
    }

    @Test
    fun respectsMaxLengthAndKeepsClosingSep() {
        val vocab = listOf("[PAD]", "[UNK]", "[CLS]", "[SEP]", "слово")
        val tokenizer = WordPieceTokenizer.fromVocabLines(vocab, maxLength = 5)
        val result = tokenizer.tokenize("слово слово слово слово слово")

        assertEquals(5, result.inputIds.size)
        assertEquals(2L, result.inputIds.first())
        assertEquals(3L, result.inputIds.last())
    }
}
