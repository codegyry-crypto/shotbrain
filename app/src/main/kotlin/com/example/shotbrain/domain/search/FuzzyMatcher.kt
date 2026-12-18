package com.example.shotbrain.domain.search

import kotlin.math.min

/**
 * Lightweight Damerau-Levenshtein typo-tolerant fallback used only when FTS5 returns 0 hits.
 * Counts adjacent character transpositions (e.g. "пароьл" -> "пароль") as distance 1.
 */
object FuzzyMatcher {

    private val tokenRegex = Regex("[\\p{L}\\p{N}]+")

    fun matches(rawQuery: String, haystackNormalized: String): Boolean {
        val queryTokens = tokenRegex.findAll(TextNormalizer.normalizeForIndex(rawQuery))
            .map { it.value }
            .filter { it.length >= 3 }
            .toList()
        if (queryTokens.isEmpty()) return false

        val hayTokens = tokenRegex.findAll(haystackNormalized).map { it.value }.toList()
        if (hayTokens.isEmpty()) return false

        return queryTokens.all { q ->
            val maxDist = when {
                q.length <= 3 -> 0
                q.length <= 6 -> 1
                else -> 2
            }
            hayTokens.any { h ->
                h.startsWith(q) ||
                    (q.length >= 4 && h.contains(q)) ||
                    (maxDist > 0 && kotlin.math.abs(h.length - q.length) <= maxDist &&
                        damerauLevenshtein(q, h, maxDist) <= maxDist)
            }
        }
    }

    fun damerauLevenshtein(a: String, b: String, maxDistance: Int): Int {
        if (a == b) return 0
        if (kotlin.math.abs(a.length - b.length) > maxDistance) return maxDistance + 1

        val n = a.length
        val m = b.length
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in 0..n) dp[i][0] = i
        for (j in 0..m) dp[0][j] = j

        for (i in 1..n) {
            var rowMin = Int.MAX_VALUE
            for (j in 1..m) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var value = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost,
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    value = min(value, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = value
                if (value < rowMin) rowMin = value
            }
            if (rowMin > maxDistance) return maxDistance + 1
        }
        return dp[n][m]
    }
}
