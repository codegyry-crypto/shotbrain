package com.example.shotbrain.domain.search

import java.util.Locale

object TextNormalizer {

    private val russianLocale = Locale.forLanguageTag("ru-RU")
    private val whitespaceRegex = Regex("\\s+")
    private val tokenSplitRegex = Regex("[^\\p{L}\\p{N}]+")
    private val wordRunRegex = Regex("[\\p{L}]+")

    private val latinToCyrillicHomoglyphs = mapOf(
        'A' to 'А',
        'a' to 'а',
        'B' to 'В',
        'C' to 'С',
        'c' to 'с',
        'E' to 'Е',
        'e' to 'е',
        'H' to 'Н',
        'K' to 'К',
        'k' to 'к',
        'M' to 'М',
        'O' to 'О',
        'o' to 'о',
        'P' to 'Р',
        'p' to 'р',
        'T' to 'Т',
        'X' to 'Х',
        'x' to 'х',
        'Y' to 'У',
        'y' to 'у',
    )

    /**
     * Repairs mixed-script OCR glitches where Cyrillic words contain visually identical
     * Latin lookalikes (e.g. "Пapoль" -> "Пароль"), while leaving pure Latin words untouched.
     */
    fun fixMixedCyrillicHomoglyphs(text: String): String {
        if (text.isEmpty()) return text
        return wordRunRegex.replace(text) { match ->
            val word = match.value
            var hasCyrillic = false
            var hasHomoglyphLatin = false
            var hasOtherLatin = false
            for (ch in word) {
                when {
                    ch in '\u0400'..'\u04FF' -> hasCyrillic = true
                    ch in latinToCyrillicHomoglyphs -> hasHomoglyphLatin = true
                    ch in 'A'..'Z' || ch in 'a'..'z' -> hasOtherLatin = true
                }
            }
            if (hasCyrillic && hasHomoglyphLatin && !hasOtherLatin) {
                buildString(word.length) {
                    for (ch in word) {
                        append(latinToCyrillicHomoglyphs[ch] ?: ch)
                    }
                }
            } else {
                word
            }
        }
    }

    fun normalizeForIndex(text: String): String =
        fixMixedCyrillicHomoglyphs(text)
            .trim()
            .lowercase(russianLocale)
            .replace('ё', 'е')
            .replace(whitespaceRegex, " ")

    /**
     * Converts user input into a safe FTS5 MATCH expression with prefix matching per token
     * so "парол" matches "пароль", "пароля", "пароли" and never breaks on FTS5 operators/punctuation.
     */
    fun toFts5PrefixQuery(rawQuery: String): String {
        val normalized = normalizeForIndex(rawQuery)
        if (normalized.isBlank()) return ""

        return normalized
            .split(tokenSplitRegex)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(separator = " AND ") { token -> "\"$token\"*" }
    }
}
