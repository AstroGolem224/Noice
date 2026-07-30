package de.noice.app.speaker

import android.content.Context
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import de.noice.app.stt.TranscriptUpdate
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SpeakerSettingsState(
    val enabled: Boolean = false,
    val modelInstalled: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val message: String? = null,
)

class SpeakerSettingsStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES,
        Context.MODE_PRIVATE,
    )

    var enabled: Boolean
        get() = preferences.getBoolean(ENABLED, false)
        set(value) {
            preferences.edit().putBoolean(ENABLED, value).apply()
        }

    private companion object {
        const val PREFERENCES = "speaker_diarization"
        const val ENABLED = "enabled"
    }
}

object TitaNetModel {
    const val DISPLAY_NAME = "TitaNet Small"
    const val DOWNLOAD_BYTES = 40_257_283L
    const val DOWNLOAD_SHA256 =
        "ad4a1802485d8b34c722d2a9d04249662f2ece5d28a7a039063ca22f515a789e"
    private const val DOWNLOAD_URL =
        "https://github.com/k2-fsa/sherpa-onnx/releases/download/" +
            "speaker-recongition-models/nemo_en_titanet_small.onnx"
    private const val MODEL_DIRECTORY = "models/speaker"
    private const val MODEL_FILE = "nemo_en_titanet_small.onnx"

    fun file(context: Context): File =
        File(context.filesDir, "$MODEL_DIRECTORY/$MODEL_FILE")

    fun isInstalled(context: Context): Boolean {
        val model = file(context)
        return model.isFile && model.length() == DOWNLOAD_BYTES
    }

    suspend fun install(context: Context, onProgress: (Float) -> Unit) =
        withContext(Dispatchers.IO) {
            val target = file(context)
            target.parentFile?.mkdirs()
            val partial = File(target.parentFile, "$MODEL_FILE.partial")
            if (partial.exists()) partial.delete()
            val connection = (URL(DOWNLOAD_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            try {
                check(connection.responseCode in 200..299) {
                    "TitaNet-Download fehlgeschlagen (${connection.responseCode})."
                }
                val digest = MessageDigest.getInstance("SHA-256")
                var written = 0L
                connection.inputStream.use { input ->
                    FileOutputStream(partial).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            written += read
                            onProgress((written.toFloat() / DOWNLOAD_BYTES).coerceIn(0f, 1f))
                        }
                        output.fd.sync()
                    }
                }
                check(written == DOWNLOAD_BYTES) {
                    "Das TitaNet-Modell ist unvollständig ($written von $DOWNLOAD_BYTES Bytes)."
                }
                val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                check(actualHash == DOWNLOAD_SHA256) {
                    "Die TitaNet-Prüfsumme stimmt nicht."
                }
                if (target.exists()) target.delete()
                check(partial.renameTo(target)) { "TitaNet konnte nicht installiert werden." }
                onProgress(1f)
            } catch (error: Throwable) {
                partial.delete()
                throw error
            } finally {
                connection.disconnect()
            }
        }
}

interface SpeakerTracker : Closeable {
    fun acceptPcm(buffer: ByteArray, length: Int)
    fun currentSpeaker(): Int?
}

class TitaNetSpeakerTracker(context: Context) : SpeakerTracker {
    private val extractor = SpeakerEmbeddingExtractor(
        null,
        SpeakerEmbeddingExtractorConfig(
            model = TitaNetModel.file(context).absolutePath,
            numThreads = 2,
            debug = false,
            provider = "cpu",
        ),
    )
    private val classifier = OnlineSpeakerClassifier()
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "noice-titanet").apply { isDaemon = true }
    }
    private val closed = AtomicBoolean(false)
    private val processing = AtomicBoolean(false)
    private val speaker = AtomicInteger(0)
    private val samples = FloatArray(WINDOW_SAMPLES)
    private var sampleCount = 0
    private var writeIndex = 0
    private var samplesSinceAnalysis = 0

    @Synchronized
    override fun acceptPcm(buffer: ByteArray, length: Int) {
        if (closed.get()) return
        var byteIndex = 0
        while (byteIndex + 1 < length && byteIndex + 1 < buffer.size) {
            val value = ((buffer[byteIndex].toInt() and 0xff) or
                (buffer[byteIndex + 1].toInt() shl 8)).toShort()
            append(value / 32768f)
            byteIndex += 2
        }
        if (sampleCount == WINDOW_SAMPLES &&
            samplesSinceAnalysis >= ANALYSIS_HOP_SAMPLES &&
            processing.compareAndSet(false, true)
        ) {
            samplesSinceAnalysis = 0
            val window = snapshot()
            worker.execute {
                try {
                    if (rms(window) >= MINIMUM_RMS) {
                        val stream = extractor.createStream()
                        try {
                            stream.acceptWaveform(window, SAMPLE_RATE)
                            stream.inputFinished()
                            if (extractor.isReady(stream)) {
                                speaker.set(classifier.classify(extractor.compute(stream)))
                            }
                        } finally {
                            stream.release()
                        }
                    }
                } finally {
                    processing.set(false)
                }
            }
        }
    }

    override fun currentSpeaker(): Int? = speaker.get().takeIf { it > 0 }

    @Synchronized
    private fun append(value: Float) {
        samples[writeIndex] = value
        writeIndex = (writeIndex + 1) % samples.size
        if (sampleCount < samples.size) sampleCount += 1
        samplesSinceAnalysis += 1
    }

    private fun snapshot(): FloatArray {
        if (sampleCount < samples.size) return samples.copyOf(sampleCount)
        return FloatArray(samples.size) { index ->
            samples[(writeIndex + index) % samples.size]
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        worker.shutdown()
        runCatching { worker.awaitTermination(3, java.util.concurrent.TimeUnit.SECONDS) }
        if (!worker.isTerminated) worker.shutdownNow()
        extractor.release()
    }

    private fun rms(values: FloatArray): Float {
        var sum = 0.0
        values.forEach { sum += it * it }
        return sqrt(sum / values.size).toFloat()
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val WINDOW_SAMPLES = SAMPLE_RATE * 2
        const val ANALYSIS_HOP_SAMPLES = SAMPLE_RATE
        const val MINIMUM_RMS = 0.008f
    }
}

internal class OnlineSpeakerClassifier(
    private val threshold: Float = 0.62f,
    private val maximumSpeakers: Int = 8,
) {
    private data class Centroid(var vector: FloatArray, var observations: Int)
    private val centroids = mutableListOf<Centroid>()

    @Synchronized
    fun classify(embedding: FloatArray): Int {
        val normalized = normalize(embedding)
        val best = centroids.indices.maxByOrNull { cosine(normalized, centroids[it].vector) }
        if (best != null && cosine(normalized, centroids[best].vector) >= threshold) {
            val centroid = centroids[best]
            val count = centroid.observations
            centroid.vector = normalize(
                FloatArray(normalized.size) { index ->
                    (centroid.vector[index] * count + normalized[index]) / (count + 1)
                },
            )
            centroid.observations += 1
            return best + 1
        }
        if (centroids.size < maximumSpeakers) {
            centroids += Centroid(normalized, 1)
            return centroids.size
        }
        return (best ?: 0) + 1
    }

    private fun normalize(vector: FloatArray): FloatArray {
        val norm = sqrt(vector.sumOf { (it * it).toDouble() }).toFloat()
        return if (norm <= 0f) vector.copyOf() else FloatArray(vector.size) { vector[it] / norm }
    }

    private fun cosine(left: FloatArray, right: FloatArray): Float {
        if (left.size != right.size) return -1f
        var result = 0f
        left.indices.forEach { result += left[it] * right[it] }
        return result
    }
}

internal class SpeakerTranscriptAttributor {
    private var previousRaw = ""
    private val labeled = StringBuilder()
    private var lastSpeaker: Int? = null

    fun apply(update: TranscriptUpdate, speaker: Int?): TranscriptUpdate {
        val currentRaw = update.committedText
        if (currentRaw != previousRaw) {
            val delta = if (currentRaw.startsWith(previousRaw)) {
                currentRaw.removePrefix(previousRaw).trim()
            } else {
                labeled.clear()
                lastSpeaker = null
                currentRaw
            }
            if (delta.isNotBlank()) {
                append(delta, speaker)
            }
            previousRaw = currentRaw
        }
        val partial = update.partialText.takeIf(String::isNotBlank)?.let {
            if (speaker == null) it else "Sprecher $speaker: $it"
        }.orEmpty()
        return TranscriptUpdate(labeled.toString(), partial)
    }

    fun labeledCommitted(): String = labeled.toString().trim()

    private fun append(text: String, speaker: Int?) {
        if (labeled.isNotEmpty()) labeled.append(if (speaker == lastSpeaker) " " else "\n")
        if (speaker != null && speaker != lastSpeaker) labeled.append("Sprecher $speaker: ")
        labeled.append(text)
        lastSpeaker = speaker
    }
}
