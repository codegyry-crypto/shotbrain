package com.example.shotbrain.domain.search

import java.util.Locale

object TextNormalizer {

    private val russianLocale = Locale.forLanguageTag("ru-RU")
    private val whitespaceRegex = Regex("\\s+")
    private val tokenSplitRegex = Regex("[^\\p{L}\\p{N}]+")

    fun normalizeForIndex(text: String): String =
        text.trim()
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
