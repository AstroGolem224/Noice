package de.noice.app.stt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * JVM-Tests (Robolectric wegen SystemClock/Log) für die Segmentierungs-
 * Zustandsmaschine der [NearRealtimeSession] (F29) mit Fake-[PcmDecoder].
 * Die Schwellen spiegeln die Produktiv-Konstanten bei 16 kHz: 500 ms
 * Mindestsegment (16_000 Bytes), 750 ms Silence-Endpoint (24_000 Bytes),
 * 3 s Preview-Intervall (96_000 Bytes).
 */
@RunWith(RobolectricTestRunner::class)
class NearRealtimeSessionTest {
    private val minSegmentBytes = 16_000
    private val endpointSilenceBytes = 24_000
    private val previewIntervalBytes = 96_000

    /** Lautes Signal (RMS 1000, über der Schwelle 380) als PCM-16-LE. */
    private fun speech(bytes: Int): ByteArray = ByteArray(bytes).also { buffer ->
        var index = 0
        while (index + 1 < bytes) {
            buffer[index] = 0xE8.toByte() // 1000 little-endian
            buffer[index + 1] = 0x03
            index += 2
        }
    }

    private fun silence(bytes: Int) = ByteArray(bytes)

    private fun feed(session: SttSession, chunk: ByteArray, times: Int) {
        repeat(times) { session.acceptPcm(chunk, chunk.size) }
    }

    @Test
    fun `segment at exactly min bytes is committed on finish`() {
        val session = NearRealtimeSession(PcmDecoder { pcm -> "segment(${pcm.size})" })
        feed(session, speech(2_000), minSegmentBytes / 2_000)

        val update = session.finish()

        assertEquals("segment($minSegmentBytes)", update.committedText)
    }

    @Test
    fun `segment below min bytes is dropped on finish`() {
        val calls = AtomicInteger()
        val session = NearRealtimeSession(PcmDecoder { calls.incrementAndGet().toString() })
        feed(session, speech(2_000), minSegmentBytes / 2_000 - 1) // 2_000 Bytes zu wenig

        val update = session.finish()

        assertEquals("", update.committedText)
        assertEquals(0, calls.get())
    }

    @Test
    fun `endpoint right after speech start commits the segment`() {
        val session = NearRealtimeSession(PcmDecoder { "segment" })
        feed(session, speech(2_000), 2) // kurze Sprache
        feed(session, silence(2_000), endpointSilenceBytes / 2_000) // 750 ms Stille

        val update = session.finish()

        assertEquals("segment", update.committedText)
        assertEquals("", update.partialText)
    }

    @Test
    fun `preview from a discarded generation is dropped`() {
        val previewStarted = CountDownLatch(1)
        val releasePreview = CountDownLatch(1)
        val finalStarted = CountDownLatch(1)
        val session = NearRealtimeSession(
            PcmDecoder {
                if (previewStarted.count > 0) {
                    // Erster Aufruf = Preview: blockiert, bis der Endpoint die
                    // Generation verworfen hat.
                    previewStarted.countDown()
                    releasePreview.await(5, TimeUnit.SECONDS)
                    "veralteter-preview"
                } else {
                    // Finaler Decode: leeres Ergebnis – kein Commit, lässt
                    // partialText unberührt, damit der Preview-Discard sichtbar wird.
                    finalStarted.countDown()
                    ""
                }
            },
        )
        feed(session, speech(2_000), previewIntervalBytes / 2_000) // plant die Preview
        assertTrue(previewStarted.await(5, TimeUnit.SECONDS))
        feed(session, silence(2_000), endpointSilenceBytes / 2_000) // Endpoint: Generation++
        releasePreview.countDown()
        // Single-Thread-Decoder: Läuft das Finale an, ist die Preview fertig.
        assertTrue(finalStarted.await(5, TimeUnit.SECONDS))

        val update = session.acceptPcm(silence(200), 200)

        assertEquals("", update.partialText)
        assertEquals("", update.committedText)
        session.finish()
    }

    @Test
    fun `flushSegment without speech decodes nothing`() {
        val calls = AtomicInteger()
        val session = NearRealtimeSession(PcmDecoder { calls.incrementAndGet().toString() })
        feed(session, silence(2_000), 2) // nur Pre-Roll, keine Sprache

        val update = session.flushSegment()

        assertEquals("", update.committedText)
        assertEquals("", update.partialText)
        assertEquals(0, calls.get())
        session.finish()
    }
}
