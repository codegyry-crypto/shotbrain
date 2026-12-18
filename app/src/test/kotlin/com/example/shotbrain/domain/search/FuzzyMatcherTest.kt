package com.example.shotbrain.domain.search

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyMatcherTest {

    @Test
    fun matchesMinorRussianTyposAndYoEquivalence() {
        val haystack = TextNormalizer.normalizeForIndex("Пароль от роутера у Серёги ибупрофен аптека")

        assertTrue(FuzzyMatcher.matches("пароьл", haystack))
        assertTrue(FuzzyMatcher.matches("ибупрафен", haystack))
        assertTrue(FuzzyMatcher.matches("сереги", haystack))
        assertFalse(FuzzyMatcher.matches("велосипед", haystack))
    }
}
