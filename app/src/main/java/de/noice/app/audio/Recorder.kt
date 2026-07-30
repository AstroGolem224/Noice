package de.noice.app.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.SttModel
import de.noice.app.stt.SttEngine
import de.noice.app.stt.TranscriptUpdate
import de.noice.app.speaker.SpeakerTracker
import de.noice.app.speaker.SpeakerTranscriptAttributor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class RecordingResult(
    val transcript: String,
    val speakerTranscript: String? = null,
    val durationMs: Long,
    val sttModel: SttModel,
)

enum class RecorderState {
    IDLE,
    RECORDING,
    PAUSED,
    STOPPING,
    FINISHED,
}

class Recorder(
    private val context: Context,
    private val sttEngine: SttEngine,
    private val sttModel: SttModel,
    private val speakerTracker: SpeakerTracker? = null,
) {
    private val state = RecorderStateMachine()
    private val flushRequested = AtomicBoolean(false)
    private var job: Job? = null
    private var audioRecord: AudioRecord? = null
    private val durationLock = Any()
    private var activeStartedAt = 0L
    private var accumulatedActiveMs = 0L

    @SuppressLint("MissingPermission")
    suspend fun start(
        scope: CoroutineScope,
        language: SpeechLanguage,
        onUpdate: (TranscriptUpdate) -> Unit,
        onAudioLevel: (AudioLevel) -> Unit,
        onFinished: (Result<RecordingResult>) -> Unit,
    ) {
        check(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED)
        check(state.transition(RecorderState.IDLE, RecorderState.RECORDING)) {
            "Aufnahme läuft bereits."
        }

        val session = try {
            sttEngine.open(language)
        } catch (error: Throwable) {
            state.force(RecorderState.IDLE)
            throw error
        }
        val speakerAttributor = speakerTracker?.let { SpeakerTranscriptAttributor() }
        fun publish(update: TranscriptUpdate): TranscriptUpdate {
            val displayed = speakerAttributor?.apply(update, speakerTracker.currentSpeaker()) ?: update
            onUpdate(displayed)
            return displayed
        }

        val minimumBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val bufferSize = maxOf(minimumBuffer, SAMPLE_RATE / 2)
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize * 2,
        )
        check(recorder.state == AudioRecord.STATE_INITIALIZED) { "Mikrofon konnte nicht geöffnet werden." }
        audioRecord = recorder
        synchronized(durationLock) {
            activeStartedAt = System.currentTimeMillis()
            accumulatedActiveMs = 0L
        }

        job = scope.launch(Dispatchers.IO) {
            val result = runCatching {
                recorder.startRecording()
                val buffer = ByteArray(bufferSize)
                var lastLevelUpdate = 0L
                var smoothedRms = 0f
                while (isActive && state.current() != RecorderState.STOPPING) {
                    if (flushRequested.compareAndSet(true, false)) {
                        publish(session.flushSegment())
                    }
                    if (state.current() == RecorderState.PAUSED) {
                        val discarded = recorder.read(buffer, 0, buffer.size)
                        if (discarded < 0) error("AudioRecord-Fehler während Pause: $discarded")
                        continue
                    }
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        speakerTracker?.acceptPcm(buffer, read)
                        val level = AudioLevelAnalyzer.analyze(buffer, read)
                        smoothedRms = if (lastLevelUpdate == 0L) {
                            level.relativeRms
                        } else {
                            smoothedRms * 0.72f + level.relativeRms * 0.28f
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastLevelUpdate >= LEVEL_UPDATE_INTERVAL_MS) {
                            onAudioLevel(level.copy(relativeRms = smoothedRms))
                            lastLevelUpdate = now
                        }
                        publish(session.acceptPcm(buffer, read))
                    } else if (read < 0) {
                        error("AudioRecord-Fehler: $read")
                    }
                }
                val finalTranscript = session.finish().also(::publish).committedText
                RecordingResult(
                    transcript = finalTranscript,
                    speakerTranscript = speakerAttributor?.labeledCommitted()
                        ?.takeIf(String::isNotBlank),
                    durationMs = activeDurationMs(),
                    sttModel = sttModel,
                )
            }
            runCatching { recorder.stop() }
            recorder.release()
            session.close()
            speakerTracker?.close()
            audioRecord = null
            state.force(RecorderState.FINISHED)
            withContext(Dispatchers.Main) { onFinished(result) }
        }
    }

    fun pause(): Boolean {
        if (!state.transition(RecorderState.RECORDING, RecorderState.PAUSED)) return false
        synchronized(durationLock) {
            accumulatedActiveMs += System.currentTimeMillis() - activeStartedAt
        }
        flushRequested.set(true)
        return true
    }

    fun resume(): Boolean {
        if (!state.transition(RecorderState.PAUSED, RecorderState.RECORDING)) return false
        synchronized(durationLock) {
            activeStartedAt = System.currentTimeMillis()
        }
        return true
    }

    fun stop() {
        val previous = state.stop()
        if (previous == RecorderState.RECORDING) {
            synchronized(durationLock) {
                accumulatedActiveMs += System.currentTimeMillis() - activeStartedAt
            }
        }
    }

    fun cancel() {
        state.force(RecorderState.STOPPING)
        job?.cancel()
    }

    fun activeDurationMs(now: Long = System.currentTimeMillis()): Long =
        synchronized(durationLock) {
            accumulatedActiveMs + if (state.current() == RecorderState.RECORDING) {
                now - activeStartedAt
            } else {
                0L
            }
        }

    fun currentState(): RecorderState = state.current()

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val LEVEL_UPDATE_INTERVAL_MS = 100L
    }
}

internal class RecorderStateMachine {
    private val value = AtomicReference(RecorderState.IDLE)

    fun current(): RecorderState = value.get()

    fun transition(expected: RecorderState, next: RecorderState): Boolean =
        value.compareAndSet(expected, next)

    fun stop(): RecorderState = value.getAndSet(RecorderState.STOPPING)

    fun force(next: RecorderState) {
        value.set(next)
    }
}
