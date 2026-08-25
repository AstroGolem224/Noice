package de.noice.app.stt

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import de.noice.app.BuildConfig
import de.noice.app.audio.Pcm16
import de.noice.app.audio.Recorder
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.SttModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.PriorityBlockingQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt

// Abtastrate kommt aus audio/Recorder.kt (einzige Quelle für 16 kHz).
private const val SAMPLE_RATE = Recorder.SAMPLE_RATE

/** Dekodiert ein PCM-16-LE-Segment zu Text; kapselt das eigentliche Modell (F29). */
internal fun interface PcmDecoder {
    fun decode(pcm: ByteArray): String
}

class NearRealtimeSttEngine(
    context: Context,
    private val model: SttModel,
) : SttEngine {
    private val factory = SherpaOfflineRecognizerFactory(context)

    override suspend fun open(language: SpeechLanguage): SttSession =
        withContext(Dispatchers.Default) {
            val recognizer = factory.create(model, language)
                ?: error("${model.label}-Modell fehlt. Bitte die lokalen KI-Modelle installieren.")
            NearRealtimeSession(
                pcmDecoder = PcmDecoder { pcm -> recognizer.decodePcm(pcm) },
                onClose = recognizer::release,
            )
        }
}

private fun OfflineRecognizer.decodePcm(pcm: ByteArray): String {
    val samples = Pcm16.toFloatArray(pcm)
    val stream = createStream()
    return try {
        stream.acceptWaveform(samples, SAMPLE_RATE)
        decode(stream)
        getResult(stream).text.trim()
    } finally {
        stream.release()
    }
}

internal class NearRealtimeSession(
    private val pcmDecoder: PcmDecoder,
    private val onClose: () -> Unit = {},
) : SttSession {
    private val lock = Any()
    private val taskSequence = AtomicLong()
    private val decoder = ThreadPoolExecutor(
        1,
        1,
        0L,
        TimeUnit.MILLISECONDS,
        PriorityBlockingQueue(),
        { task -> Thread(task, "noice-near-realtime-stt").apply { isDaemon = true } },
    )
    private val currentAudio = ByteArrayOutputStream()
    private val preRoll = PcmPreRollBuffer(PRE_ROLL_BYTES)
    private val committedSegments = mutableListOf<String>()
    private var speechDetected = false
    private var trailingSilenceSamples = 0
    private var samplesSincePreview = 0
    private var generation = 0
    private var previewScheduled = false
    private var partialText = ""
    private var finished = false

    override fun acceptPcm(buffer: ByteArray, length: Int): TranscriptUpdate {
        synchronized(lock) {
            if (finished) return updateLocked()
            val sampleCount = length / 2
            val speaking = rms(buffer, length) >= SPEECH_RMS_THRESHOLD
            if (speaking) {
                if (!speechDetected) {
                    preRoll.copyTo(currentAudio)
                    preRoll.clear()
                }
                currentAudio.write(buffer, 0, length)
                speechDetected = true
                trailingSilenceSamples = 0
            } else if (speechDetected) {
                currentAudio.write(buffer, 0, length)
                trailingSilenceSamples += sampleCount
            } else {
                preRoll.append(buffer, length)
            }
            if (speechDetected) samplesSincePreview += sampleCount

            if (speechDetected &&
                trailingSilenceSamples >= ENDPOINT_SILENCE_SAMPLES &&
                currentAudio.size() >= MIN_SEGMENT_BYTES
            ) {
                enqueueFinalLocked(currentAudio.toByteArray())
                currentAudio.reset()
                preRoll.clear()
                speechDetected = false
                trailingSilenceSamples = 0
                samplesSincePreview = 0
                partialText = ""
                generation += 1
            } else if (
                speechDetected &&
                samplesSincePreview >= PREVIEW_INTERVAL_SAMPLES &&
                !previewScheduled
            ) {
                enqueuePreviewLocked(currentAudio.toByteArray(), generation)
                samplesSincePreview = 0
            }
            return updateLocked()
        }
    }

    override fun finish(): TranscriptUpdate {
        synchronized(lock) {
            if (!finished) {
                if (speechDetected && currentAudio.size() >= MIN_SEGMENT_BYTES) {
                    enqueueFinalLocked(currentAudio.toByteArray())
                }
                currentAudio.reset()
                finished = true
            }
        }
        decoder.shutdown()
        // Läuft ein Final-Decode in den Timeout, würde das Segment sonst still
        // verworfen – zumindest warnend loggen.
        if (!decoder.awaitTermination(MAX_FINISH_WAIT_SECONDS, TimeUnit.SECONDS)) {
            Log.w(
                LOG_TAG,
                "finish() timed out after ${MAX_FINISH_WAIT_SECONDS}s; " +
                    "remaining segment dropped",
            )
        }
        return synchronized(lock) { updateLocked().copy(partialText = "") }
    }

    override fun flushSegment(): TranscriptUpdate {
        val completed = CountDownLatch(1)
        synchronized(lock) {
            if (finished) return updateLocked()
            if (speechDetected && currentAudio.size() >= MIN_SEGMENT_BYTES) {
                enqueueFinalLocked(currentAudio.toByteArray(), completed)
            } else {
                completed.countDown()
            }
            resetSegmentLocked()
        }
        completed.await(MAX_FINISH_WAIT_SECONDS, TimeUnit.SECONDS).also { completedInTime ->
            if (!completedInTime) {
                Log.w(
                    LOG_TAG,
                    "flushSegment() timed out after ${MAX_FINISH_WAIT_SECONDS}s",
                )
            }
        }
        return synchronized(lock) { updateLocked().copy(partialText = "") }
    }

    private fun enqueuePreviewLocked(audio: ByteArray, audioGeneration: Int) {
        previewScheduled = true
        val queuedAt = SystemClock.elapsedRealtime()
        decoder.execute(PrioritizedTask(PREVIEW_PRIORITY, taskSequence.getAndIncrement()) {
            val text = pcmDecoder.decode(audio)
            synchronized(lock) {
                if (!finished && generation == audioGeneration && speechDetected) {
                    partialText = text
                }
                previewScheduled = false
            }
            logDecodeMetric("preview", audio.size, queuedAt)
        })
    }

    private fun enqueueFinalLocked(audio: ByteArray, completed: CountDownLatch? = null) {
        val queuedAt = SystemClock.elapsedRealtime()
        decoder.execute(PrioritizedTask(FINAL_PRIORITY, taskSequence.getAndIncrement()) {
            try {
                val text = pcmDecoder.decode(audio)
                if (text.isNotBlank()) {
                    synchronized(lock) {
                        committedSegments += text
                        partialText = ""
                    }
                }
                logDecodeMetric("final", audio.size, queuedAt)
            } finally {
                completed?.countDown()
            }
        })
    }

    private fun resetSegmentLocked() {
        currentAudio.reset()
        preRoll.clear()
        speechDetected = false
        trailingSilenceSamples = 0
        samplesSincePreview = 0
        partialText = ""
        generation += 1
    }

    private fun logDecodeMetric(kind: String, bytes: Int, startedAt: Long) {
        if (BuildConfig.DEBUG) {
            Log.d(
                LOG_TAG,
                "$kind decode finished; audioMs=${bytes / BYTES_PER_MILLISECOND}; " +
                    "elapsedMs=${SystemClock.elapsedRealtime() - startedAt}; queued=${decoder.queue.size}",
            )
        }
    }

    private fun updateLocked(): TranscriptUpdate = TranscriptUpdate(
        committedText = committedSegments.joinToString(" ").replace(WHITESPACE, " ").trim(),
        partialText = partialText.replace(WHITESPACE, " ").trim(),
    )

    override fun close() {
        // finished unter dem Lock setzen, damit späte acceptPcm-/flushSegment-
        // Aufrufe No-ops werden, statt nach dem Shutdown eine
        // RejectedExecutionException zu werfen.
        synchronized(lock) { finished = true }
        if (!decoder.isShutdown) decoder.shutdownNow()
        onClose()
    }

    private fun rms(buffer: ByteArray, length: Int): Double {
        var sumSquares = 0.0
        var samples = 0
        Pcm16.forEachSample(buffer, length) { sample ->
            val value = sample.toDouble()
            sumSquares += value * value
            samples += 1
        }
        return if (samples == 0) 0.0 else sqrt(sumSquares / samples)
    }

    private companion object {
        const val SPEECH_RMS_THRESHOLD = 380.0
        const val ENDPOINT_SILENCE_SAMPLES = SAMPLE_RATE * 3 / 4
        const val PREVIEW_INTERVAL_SAMPLES = SAMPLE_RATE * 3
        const val BYTES_PER_MILLISECOND = SAMPLE_RATE * 2 / 1_000

        // Mindestlänge eines Segments: 500 ms Audio (16-Bit-Samples, 2 Bytes).
        const val MIN_SEGMENT_BYTES = BYTES_PER_MILLISECOND * 500
        const val PRE_ROLL_BYTES = SAMPLE_RATE * 2 / 4
        const val FINAL_PRIORITY = 0
        const val PREVIEW_PRIORITY = 1
        const val MAX_FINISH_WAIT_SECONDS = 120L
        const val LOG_TAG = "NoiceSTT"
        val WHITESPACE = Regex("\\s+")
    }
}

internal class PcmPreRollBuffer(private val capacity: Int) {
    private var bytes = ByteArray(capacity)
    private var size = 0

    fun append(source: ByteArray, length: Int) {
        val safeLength = length.coerceIn(0, source.size)
        if (safeLength >= capacity) {
            source.copyInto(bytes, 0, safeLength - capacity, safeLength)
            size = capacity
            return
        }
        val overflow = (size + safeLength - capacity).coerceAtLeast(0)
        if (overflow > 0) {
            bytes.copyInto(bytes, 0, overflow, size)
            size -= overflow
        }
        source.copyInto(bytes, size, 0, safeLength)
        size += safeLength
    }

    fun copyTo(target: ByteArrayOutputStream) {
        target.write(bytes, 0, size)
    }

    fun clear() {
        size = 0
    }

    internal fun snapshot(): ByteArray = bytes.copyOf(size)
}

private class PrioritizedTask(
    private val priority: Int,
    private val sequence: Long,
    private val block: () -> Unit,
) : Runnable, Comparable<PrioritizedTask> {
    override fun run() = block()

    override fun compareTo(other: PrioritizedTask): Int =
        compareValuesBy(this, other, PrioritizedTask::priority, PrioritizedTask::sequence)
}
