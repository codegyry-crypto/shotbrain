package com.example.shotbrain.domain.search

data class TokenizedInput(
    val inputIds: LongArray,
    val attentionMask: LongArray,
    val tokenTypeIds: LongArray,
)

/**
 * Cased BERT WordPiece tokenizer matching cointegrated/rubert-tiny2 vocab.txt:
 * [PAD]=0, [UNK]=1, [CLS]=2, [SEP]=3, do_lower_case=false.
 */
class WordPieceTokenizer(
    private val vocab: Map<String, Int>,
    private val maxLength: Int = 128,
) {

    private val unkId: Int = vocab["[UNK]"] ?: 1
    private val clsId: Int = vocab["[CLS]"] ?: 2
    private val sepId: Int = vocab["[SEP]"] ?: 3

    fun tokenize(text: String): TokenizedInput {
        val ids = ArrayList<Long>(minOf(maxLength, 32))
        ids += clsId.toLong()

        val maxBodyTokens = (maxLength - 2).coerceAtLeast(1)
        val basicTokens = basicSplit(text)
        outer@ for (word in basicTokens) {
            if (ids.size - 1 >= maxBodyTokens) break
            val subTokens = wordPieceSplit(word)
            for (subId in subTokens) {
                if (ids.size - 1 >= maxBodyTokens) break@outer
                ids += subId.toLong()
            }
        }
        ids += sepId.toLong()

        val seqLen = ids.size
        val inputIds = LongArray(seqLen) { ids[it] }
        val attentionMask = LongArray(seqLen) { 1L }
        val tokenTypeIds = LongArray(seqLen) { 0L }
        return TokenizedInput(inputIds, attentionMask, tokenTypeIds)
    }

    private fun basicSplit(text: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            if (current.isNotEmpty()) {
                out += current.toString()
                current.clear()
            }
        }

        for (ch in text) {
            when {
                ch.isWhitespace() || ch.isISOControl() -> flush()
                isPunctuation(ch) -> {
                    flush()
                    out += ch.toString()
                }

                else -> current.append(ch)
            }
        }
        flush()
        return out
    }

    private fun wordPieceSplit(token: String): List<Int> {
        if (token.length > MAX_WORD_CHARS) return listOf(unkId)
        vocab[token]?.let { return listOf(it) }

        val subIds = mutableListOf<Int>()
        var start = 0
        while (start < token.length) {
            var end = token.length
            var matchedId: Int? = null
            while (start < end) {
                val substr = if (start == 0) {
                    token.substring(start, end)
                } else {
                    "##" + token.substring(start, end)
                }
                val id = vocab[substr]
                if (id != null) {
                    matchedId = id
                    break
                }
                end--
            }
            if (matchedId == null) {
                return listOf(unkId)
            }
            subIds += matchedId
            start = end
        }
        return subIds
    }

    private fun isPunctuation(ch: Char): Boolean {
        val cp = ch.code
        if ((cp in 33..47) || (cp in 58..64) || (cp in 91..96) || (cp in 123..126)) return true
        val type = Character.getType(ch)
        return type == Character.CONNECTOR_PUNCTUATION.toInt() ||
            type == Character.DASH_PUNCTUATION.toInt() ||
            type == Character.START_PUNCTUATION.toInt() ||
            type == Character.END_PUNCTUATION.toInt() ||
            type == Character.OTHER_PUNCTUATION.toInt() ||
            type == Character.INITIAL_QUOTE_PUNCTUATION.toInt() ||
            type == Character.FINAL_QUOTE_PUNCTUATION.toInt()
    }

    companion object {
        private const val MAX_WORD_CHARS = 100

        fun fromVocabLines(lines: List<String>, maxLength: Int = 128): WordPieceTokenizer {
            val map = HashMap<String, Int>(lines.size * 2)
            lines.forEachIndexed { idx, token ->
                if (token.isNotEmpty()) map[token] = idx
            }
            return WordPieceTokenizer(map, maxLength)
        }
    }
}
