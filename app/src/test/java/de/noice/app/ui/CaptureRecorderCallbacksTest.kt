package de.noice.app.ui

import de.noice.app.data.SpeechLanguage
import de.noice.app.data.SttModel
import de.noice.app.stt.TranscriptUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM-Tests für die Recorder-Callback-Brücke (F39): Verspätete Updates nach
 * `stopRecording()` (der Recorder publiziert `session.finish()` noch aus der
 * Read-Schleife heraus) dürfen `Finalizing`/`Error` nicht zurück nach
 * `Recording` kippen; der finale Text wird trotzdem übernommen.
 */
class CaptureRecorderCallbacksTest {
    private val committed = mutableListOf<String>()

    private fun harness(initial: CaptureState): Pair<CaptureStateAccess, de.noice.app.audio.RecorderCallbacks> {
        var current = initial
        val access = CaptureStateAccess(
            current = { current },
            set = { current = it },
        )
        return access to buildRecorderCallbacks(
            state = access,
            onCommittedText = { committed += it },
            onFinished = {},
        )
    }

    private fun recording() = CaptureState.Recording(
        committedText = "alt",
        partialText = "teil",
        elapsedMs = 5_000,
        audioLevel = 0.5f,
        isPaused = true,
        language = SpeechLanguage.GERMAN,
        sttModel = SttModel.PARAKEET,
    )

    @Test
    fun updateDuringRecordingKeepsRuntimeFields() {
        val (access, callbacks) = harness(recording())

        callbacks.onUpdate(TranscriptUpdate(committedText = "neu", partialText = "…"))

        val state = access.current() as CaptureState.Recording
        assertEquals("neu", state.committedText)
        assertEquals("…", state.partialText)
        // Laufzeitfelder (Timer, Pegel, Pause) bleiben unberührt.
        assertEquals(5_000, state.elapsedMs)
        assertEquals(0.5f, state.audioLevel)
        assertTrue(state.isPaused)
        assertEquals(listOf("neu"), committed)
    }

    @Test
    fun lateUpdateAfterStopDoesNotDowngradeFinalizing() {
        val finalizing = CaptureState.Finalizing(
            transcript = "fertig",
            language = SpeechLanguage.GERMAN,
            sttModel = SttModel.PARAKEET,
        )
        val (access, callbacks) = harness(finalizing)

        callbacks.onUpdate(TranscriptUpdate(committedText = "fertig", partialText = ""))

        // State bleibt Finalizing, aber der finale Text wird persistiert.
        assertEquals(finalizing, access.current())
        assertEquals(listOf("fertig"), committed)
    }

    @Test
    fun lateUpdateDoesNotOverwriteError() {
        val error = CaptureState.Error("Mikrofon weg")
        val (access, callbacks) = harness(error)

        callbacks.onUpdate(TranscriptUpdate(committedText = "rest", partialText = ""))

        assertEquals(error, access.current())
        assertEquals(listOf("rest"), committed)
    }
}
