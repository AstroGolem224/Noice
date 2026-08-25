package de.noice.app.search

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.extensions.OrtxPackage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import kotlin.math.sqrt

/**
 * Process-local ONNX Runtime owner for EmbeddingGemma. Inputs are embedded one
 * at a time so indexing has bounded memory and can be cancelled between notes.
 */
class LocalEmbeddingGemma(context: Context) : Closeable {
    private val modelDirectory = File(context.applicationContext.filesDir, "models/semantic")
    private val modelFile = File(modelDirectory, MODEL_FILE)
    private val modelDataFile = File(modelDirectory, MODEL_DATA_FILE)
    private val tokenizerFile = File(modelDirectory, TOKENIZER_FILE)
    // Lazy: Die native ONNX-Bibliothek wird erst beim ersten Embedding
    // geladen – hält App-Start und JVM-Unit-Tests frei von nativem Code.
    private val environment: OrtEnvironment by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OrtEnvironment.getEnvironment()
    }
    private var tokenizerSession: OrtSession? = null
    private var modelSession: OrtSession? = null

    val isInstalled: Boolean
        get() = modelFile.isFile && modelFile.length() >= MINIMUM_GRAPH_BYTES &&
            modelDataFile.isFile && modelDataFile.length() >= MINIMUM_WEIGHT_BYTES &&
            tokenizerFile.isFile && tokenizerFile.length() >= MINIMUM_TOKENIZER_BYTES

    suspend fun embed(text: String): FloatArray = mutex.withLock {
        require(text.isNotBlank()) { "Embedding text must not be blank." }
        check(isInstalled) { "EmbeddingGemma ist nicht vollständig installiert." }
        withContext(Dispatchers.IO) {
            ensureSessions()
            OnnxTensor.createTensor(environment, arrayOf(text), longArrayOf(1)).use { input ->
                tokenizerSession!!.run(mapOf("input_text" to input)).use { tokenized ->
                    val ids = (tokenized.get("token_ids").orElseThrow().value as Array<*>)
                        .single() as LongArray
                    val mask = (tokenized.get("mask").orElseThrow().value as Array<*>)
                        .single() as LongArray
                    OnnxTensor.createTensor(environment, arrayOf(ids)).use { idTensor ->
                        OnnxTensor.createTensor(environment, arrayOf(mask)).use { maskTensor ->
                            modelSession!!.run(
                                mapOf(
                                    "input_ids" to idTensor,
                                    "attention_mask" to maskTensor,
                                ),
                            ).use { result ->
                                val full = (result.get("sentence_embedding").orElseThrow().value
                                    as Array<*>).single() as FloatArray
                                normalize(fitDimension(full))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun ensureSessions() {
        if (tokenizerSession != null && modelSession != null) return
        val tokenizerOptions = OrtSession.SessionOptions().apply {
            registerCustomOpLibrary(OrtxPackage.getLibraryPath())
            setIntraOpNumThreads(2)
        }
        tokenizerSession = try {
            environment.createSession(tokenizerFile.absolutePath, tokenizerOptions)
        } finally {
            tokenizerOptions.close()
        }
        val modelOptions = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(4)
            setInterOpNumThreads(1)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
        }
        modelSession = try {
            environment.createSession(modelFile.absolutePath, modelOptions)
        } catch (error: Throwable) {
            tokenizerSession?.close()
            tokenizerSession = null
            throw error
        } finally {
            modelOptions.close()
        }
    }

    override fun close() {
        modelSession?.close()
        tokenizerSession?.close()
        modelSession = null
        tokenizerSession = null
    }

    private fun normalize(vector: FloatArray): FloatArray {
        val norm = sqrt(vector.sumOf { it.toDouble() * it.toDouble() })
        check(norm > 0.0 && norm.isFinite()) { "EmbeddingGemma returned an invalid vector." }
        return vector.also { values ->
            values.indices.forEach { index -> values[index] = (values[index] / norm).toFloat() }
        }
    }

    companion object {
        const val MODEL_ID = "embeddinggemma-300m-onnx-q4-mrl256-v1"
        const val DIMENSION = 256
        const val MODEL_FILE = "model_q4.onnx"
        const val MODEL_DATA_FILE = "model_q4.onnx_data"
        const val TOKENIZER_FILE = "tokenizer.onnx"
        private const val MINIMUM_GRAPH_BYTES = 400_000L
        private const val MINIMUM_WEIGHT_BYTES = 190_000_000L
        private const val MINIMUM_TOKENIZER_BYTES = 4_000_000L
        private val mutex = Mutex()

        /**
         * Kürzt MRL-Vektoren auf [DIMENSION]. Liefert das Modell weniger
         * Werte, wird laut gefehlt statt still mit Nullen aufzufüllen –
         * solche Kurz-Vektoren würden den Index vergiften.
         */
        internal fun fitDimension(full: FloatArray): FloatArray {
            require(full.size >= DIMENSION) {
                "EmbeddingGemma lieferte ${full.size} Werte, " +
                    "erwartet werden mindestens $DIMENSION."
            }
            return if (full.size == DIMENSION) full else full.copyOf(DIMENSION)
        }
    }
}
