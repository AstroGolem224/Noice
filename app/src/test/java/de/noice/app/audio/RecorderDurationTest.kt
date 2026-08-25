package de.noice.app.audio

import de.noice.app.time.AppClock
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * JVM-Tests für die Pausen-/Dauerbuchhaltung des Recorders (F30), extrahiert
 * als [PauseAwareDurationTracker]: Pausen zählen nicht, `stop()` aus PAUSED
 * addiert nichts, doppeltes pause() ist ein No-op.
 */
class RecorderDurationTest {
    private class FakeClock(var now: Long = 0L) : AppClock {
        override fun nowMillis(): Long = now
        override fun elapsedRealtime(): Long = now
    }

    @Test
    fun `record 1s, pause 5s, resume 2s, stop yields 3s active`() {
        val clock = FakeClock()
        val tracker = PauseAwareDurationTracker(clock)

        tracker.start()
        clock.now = 1_000
        tracker.pause()
        clock.now = 6_000
        tracker.resume()
        clock.now = 8_000
        tracker.stop()

        assertEquals(3_000L, tracker.activeDurationMs())
    }

    @Test
    fun `stop from paused adds nothing`() {
        val clock = FakeClock()
        val tracker = PauseAwareDurationTracker(clock)

        tracker.start()
        clock.now = 1_000
        tracker.pause()
        clock.now = 6_000
        tracker.stop()

        assertEquals(1_000L, tracker.activeDurationMs())
    }

    @Test
    fun `double pause is a no-op`() {
        val clock = FakeClock()
        val tracker = PauseAwareDurationTracker(clock)

        tracker.start()
        clock.now = 1_000
        tracker.pause()
        clock.now = 5_000
        tracker.pause() // No-op: darf die Pause nicht erneut addieren
        clock.now = 6_000
        tracker.resume()
        clock.now = 8_000
        tracker.stop()

        assertEquals(3_000L, tracker.activeDurationMs())
    }

    @Test
    fun `running stretch counts, paused stretch does not`() {
        val clock = FakeClock()
        val tracker = PauseAwareDurationTracker(clock)

        tracker.start()
        clock.now = 1_500
        assertEquals(1_500L, tracker.activeDurationMs())

        tracker.pause()
        clock.now = 9_000
        assertEquals(1_500L, tracker.activeDurationMs())
    }
}
