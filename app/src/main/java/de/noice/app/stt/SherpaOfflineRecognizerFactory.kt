package de.noice.app.stt

import android.content.Context
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.SttModel
import java.io.File

class SherpaOfflineRecognizerFactory(context: Context) {
    private val modelsDirectory = File(context.applicationContext.filesDir, "models")

    fun create(model: SttModel, language: SpeechLanguage): OfflineRecognizer? {
        val config = when (model) {
            SttModel.PARAKEET -> parakeetConfig()
        } ?: return null
        return OfflineRecognizer(assetManager = null, config = config)
    }

    private fun parakeetConfig(): OfflineRecognizerConfig? {
        val directory = File(modelsDirectory, "parakeet")
        val encoder = File(directory, "encoder.int8.onnx")
        val decoder = File(directory, "decoder.int8.onnx")
        val joiner = File(directory, "joiner.int8.onnx")
        val tokens = File(directory, "tokens.txt")
        if (!encoder.isFile || !decoder.isFile || !joiner.isFile || !tokens.isFile) return null
        return OfflineRecognizerConfig(
            modelConfig = OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = encoder.absolutePath,
                    decoder = decoder.absolutePath,
                    joiner = joiner.absolutePath,
                ),
                tokens = tokens.absolutePath,
                numThreads = THREADS,
                provider = "cpu",
                modelType = "nemo_transducer",
            ),
        )
    }

    private companion object {
        const val THREADS = 4
    }
}
