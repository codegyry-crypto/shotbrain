package com.example.shotbrain.data.search

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import com.example.shotbrain.domain.search.EmbeddingProvider
import com.example.shotbrain.domain.search.VectorCodec
import com.example.shotbrain.domain.search.WordPieceTokenizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.LongBuffer

/**
 * Offline Russian + English semantic embedder backed by INT8 quantized rubert-tiny2
 * (312-dim CLS pooling, L2-normalized). Runs entirely on-device via ONNX Runtime Mobile.
 */
class OnnxRuBertEmbeddingProvider(
    private val context: Context,
) : EmbeddingProvider {

    override val isAvailable: Boolean = true
    override val dimensions: Int = EMBEDDING_DIM

    private val initMutex = Mutex()
    private val cacheLock = Any()
    private val queryCache = object : LinkedHashMap<String, FloatArray>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FloatArray>?): Boolean = size > 24
    }

    private var ortEnv: OrtEnvironment? = null
    private var session: OrtSession? = null
    private var tokenizer: WordPieceTokenizer? = null

    @Suppress("UNCHECKED_CAST")
    override suspend fun embed(text: String): FloatArray? = withContext(Dispatchers.Default) {
        val cleaned = text.trim()
        if (cleaned.length < 2) return@withContext null

        synchronized(cacheLock) {
            queryCache[cleaned]?.let { return@withContext it.copyOf() }
        }

        ensureInitialized()
        val env = ortEnv ?: return@withContext null
        val ortSession = session ?: return@withContext null
        val wp = tokenizer ?: return@withContext null

        val tokens = wp.tokenize(cleaned)
        val seqLen = tokens.inputIds.size.toLong()
        val shape = longArrayOf(1L, seqLen)

        val inputIdsTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(tokens.inputIds), shape)
        val maskTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(tokens.attentionMask), shape)
        val typeTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(tokens.tokenTypeIds), shape)

        try {
            val inputs = mapOf(
                "input_ids" to inputIdsTensor,
                "attention_mask" to maskTensor,
                "token_type_ids" to typeTensor,
            )
            ortSession.run(inputs).use { outputs ->
                val hidden = outputs[0].value as? Array<Array<FloatArray>> ?: return@withContext null
                val clsVector = hidden.firstOrNull()?.firstOrNull() ?: return@withContext null
                val normalized = VectorCodec.l2Normalize(clsVector)
                synchronized(cacheLock) { queryCache[cleaned] = normalized }
                normalized.copyOf()
            }
        } finally {
            inputIdsTensor.close()
            maskTensor.close()
            typeTensor.close()
        }
    }

    private suspend fun ensureInitialized() {
        if (session != null && tokenizer != null) return
        initMutex.withLock {
            if (session != null && tokenizer != null) return

            val env = OrtEnvironment.getEnvironment()
            val modelDir = File(context.filesDir, "embed_models").apply { mkdirs() }
            val modelFile = ensureAssetCopied("embed/rubert_tiny2_int8.onnx", File(modelDir, "rubert_tiny2_int8.onnx"))

            val vocabLines = context.assets.open("embed/vocab.txt")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readLines() }

            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            val opts = OrtSession.SessionOptions().apply {
                setIntraOpNumThreads(threads)
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            }

            ortEnv = env
            tokenizer = WordPieceTokenizer.fromVocabLines(vocabLines, maxLength = MAX_TOKENS)
            session = env.createSession(modelFile.absolutePath, opts)
        }
    }

    private fun ensureAssetCopied(assetPath: String, target: File): File {
        val expectedLength = runCatching {
            context.assets.openFd(assetPath).use { it.length }
        }.getOrDefault(-1L)

        if (target.exists() && target.length() > 0L && (expectedLength <= 0L || target.length() == expectedLength)) {
            return target
        }
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            context.assets.open(assetPath).use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
        } catch (t: Throwable) {
            tmp.delete()
            throw t
        }
        return target
    }

    companion object {
        private const val EMBEDDING_DIM = 312
        private const val MAX_TOKENS = 128
    }
}
