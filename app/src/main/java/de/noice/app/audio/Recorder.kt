package de.noice.app.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import de.noice.app.Limits
import de.noice.app.time.AppClock
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.SttModel
import de.noice.app.stt.SttEngine
import de.noice.app.stt.SttSession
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

/** Callback-Bündel für [Recorder.start] – hält die Signatur schmal. */
class RecorderCallbacks(
    val onUpdate: (TranscriptUpdate) -> Unit,
    val onAudioLevel: (AudioLevel) -> Unit,
    val onFinished: (Result<RecordingResult>) -> Unit,
    val onInterruption: () -> Unit = {},
)

class Recorder(
    private val context: Context,
    private val sttEngine: SttEngine,
    private val sttModel: SttModel,
    private val speakerTracker: SpeakerTracker? = null,
    private val clock: AppClock = AppClock.SYSTEM,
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
        callbacks: RecorderCallbacks,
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
            callbacks.onUpdate(displayed)
            return displayed
        }

        val bufferSize = computeBufferSize()
        val recorder = createAudioRecord(bufferSize)
        audioRecord = recorder
        val audioManager = context.getSystemService(AudioManager::class.java)
        val focusRequest = requestAudioFocus(audioManager, callbacks.onInterruption)
        synchronized(durationLock) {
            activeStartedAt = clock.nowMillis()
            accumulatedActiveMs = 0L
        }

        job = scope.launch(Dispatchers.IO) {
            val result = runCatching {
                recorder.startRecording()
                recordLoop(session, recorder, bufferSize, ::publish, callbacks.onAudioLevel)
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
            if (focusRequest != null && audioManager != null) {
                audioManager.abandonAudioFocusRequest(focusRequest)
            }
            session.close()
            speakerTracker?.close()
            audioRecord = null
            state.force(RecorderState.FINISHED)
            withContext(Dispatchers.Main) { callbacks.onFinished(result) }
        }
    }

    private fun computeBufferSize(): Int = maxOf(
        AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ),
        SAMPLE_RATE / 2,
    )

    private fun createAudioRecord(bufferSize: Int): AudioRecord {
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize * 2,
        )
        check(recorder.state == AudioRecord.STATE_INITIALIZED) { "Mikrofon konnte nicht geöffnet werden." }
        return recorder
    }

    /**
     * Audio-Fokus: Bei Anruf oder anderer App mit Mikrofonpriorität wird
     * pausiert und die UI über `onInterruption` informiert, statt die
     * Aufnahme still ins Leere laufen zu lassen.
     */
    private fun requestAudioFocus(
        audioManager: AudioManager?,
        onInterruption: () -> Unit,
    ): AudioFocusRequest? {
        if (audioManager == null) return null
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS ||
                    change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                ) {
                    if (pause()) onInterruption()
                }
            }
            .build()
        return request.takeIf {
            audioManager.requestAudioFocus(it) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun CoroutineScope.recordLoop(
        session: SttSession,
        recorder: AudioRecord,
        bufferSize: Int,
        publish: (TranscriptUpdate) -> TranscriptUpdate,
        onAudioLevel: (AudioLevel) -> Unit,
    ) {
        val buffer = ByteArray(bufferSize)
        var lastLevelUpdate = 0L
        var smoothedRms = 0f
        var consecutiveEmptyReads = 0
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
            when {
                read > 0 -> {
                    consecutiveEmptyReads = 0
                    speakerTracker?.acceptPcm(buffer, read)
                    val level = AudioLevelAnalyzer.analyze(buffer, read)
                    smoothedRms = if (lastLevelUpdate == 0L) {
                        level.relativeRms
                    } else {
                        smoothedRms * 0.72f + level.relativeRms * 0.28f
                    }
                    val now = clock.nowMillis()
                    if (now - lastLevelUpdate >= Limits.LEVEL_UPDATE_INTERVAL_MS) {
                        onAudioLevel(level.copy(relativeRms = smoothedRms))
                        lastLevelUpdate = now
                    }
                    publish(session.acceptPcm(buffer, read))
                }
                read < 0 -> error("AudioRecord-Fehler: $read")
                else -> {
                    // Watchdog: Manche Geräte liefern nach Unterbrechungen
                    // dauerhaft 0 Bytes – statt Endlosschleife klar fehlschlagen.
                    consecutiveEmptyReads += 1
                    if (consecutiveEmptyReads >= Limits.RECORDER_MAX_EMPTY_READS) {
                        error(
                            "Das Mikrofon liefert keine Daten. " +
                                "Bitte beende die Aufnahme und starte sie neu.",
                        )
                    }
                }
            }
        }
    }

    fun pause(): Boolean {
        if (!state.transition(RecorderState.RECORDING, RecorderState.PAUSED)) return false
        synchronized(durationLock) {
            accumulatedActiveMs += clock.nowMillis() - activeStartedAt
        }
        flushRequested.set(true)
        return true
    }

    fun resume(): Boolean {
        if (!state.transition(RecorderState.PAUSED, RecorderState.RECORDING)) return false
        synchronized(durationLock) {
            activeStartedAt = clock.nowMillis()
        }
        return true
    }

    fun stop() {
        val previous = state.stop()
        if (previous == RecorderState.RECORDING) {
            synchronized(durationLock) {
                accumulatedActiveMs += clock.nowMillis() - activeStartedAt
            }
        }
    }

    fun cancel() {
        state.force(RecorderState.STOPPING)
        job?.cancel()
    }

    fun activeDurationMs(now: Long = clock.nowMillis()): Long =
        synchronized(durationLock) {
            accumulatedActiveMs + if (state.current() == RecorderState.RECORDING) {
                now - activeStartedAt
            } else {
                0L
            }
        }

    companion object {
        const val SAMPLE_RATE = 16_000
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
