package com.example.shotbrain.domain.search

import org.junit.Assert.assertEquals
import org.junit.Test

class TextNormalizerTest {

    @Test
    fun normalizeForIndex_lowercasesAndReplacesYoWithYe() {
        assertEquals(
            "пароль от роутера у сереги",
            TextNormalizer.normalizeForIndex("  Пароль   от роутера у СЕРЁГИ  "),
        )
    }

    @Test
    fun toFts5PrefixQuery_buildsSafePrefixTokens() {
        assertEquals(
            "\"парол\"* AND \"серег\"*",
            TextNormalizer.toFts5PrefixQuery("Парол Серёг"),
        )
    }

    @Test
    fun toFts5PrefixQuery_stripsOperatorsAndPunctuation() {
        assertEquals(
            "\"wi\"* AND \"fi\"* AND \"4829\"* AND \"test\"*",
            TextNormalizer.toFts5PrefixQuery("Wi-Fi: (#4829) * \"test\" - "),
        )
    }

    @Test
    fun toFts5PrefixQuery_returnsEmptyForBlankInput() {
        assertEquals("", TextNormalizer.toFts5PrefixQuery("   ... — ! "))
    }

    @Test
    fun fixMixedCyrillicHomoglyphs_repairsOcrMixedScriptWithoutTouchingLatin() {
        // Latin a/p/o inside Cyrillic "Пароль", Latin T/O inside "ИТОГО", pure Latin preserved.
        assertEquals(
            "Пароль: Home2026! ИТОГО github.com",
            TextNormalizer.fixMixedCyrillicHomoglyphs("Пapoль: Home2026! ИTOГO github.com"),
        )
    }
}
