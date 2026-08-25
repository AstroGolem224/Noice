package de.noice.app.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM-Tests für den UtteranceTracker (F28): Generations-Token in den
 * Utterance-IDs, Stale-Callbacks verworfener Generationen werden ignoriert.
 */
class UtteranceTrackerTest {
    @Test
    fun `ids carry generation and index`() {
        val tracker = UtteranceTracker()

        tracker.start(3)

        assertEquals("1:0", tracker.utteranceId(0))
        assertEquals("1:2", tracker.utteranceId(2))
        assertEquals(3, tracker.count())
        assertEquals(0, tracker.currentIndexOf("1:0"))
        assertEquals(2, tracker.currentIndexOf("1:2"))
    }

    @Test
    fun `stale callbacks from a discarded generation are ignored`() {
        val tracker = UtteranceTracker()
        tracker.start(2)
        tracker.start(1) // neues speak() verwirft Generation 1 per QUEUE_FLUSH

        assertNull(tracker.currentIndexOf("1:0"))
        assertFalse(tracker.finishIfLast("1:1"))
        assertEquals(0, tracker.currentIndexOf("2:0"))
        assertTrue(tracker.finishIfLast("2:0"))
    }

    @Test
    fun `only the last callback of the current generation reports finished`() {
        val tracker = UtteranceTracker()
        tracker.start(3)

        assertFalse(tracker.finishIfLast(tracker.utteranceId(0)))
        assertFalse(tracker.finishIfLast(tracker.utteranceId(1)))
        assertTrue(tracker.finishIfLast(tracker.utteranceId(2)))
        // Nach dem Abschluss sind späte Callbacks derselben Generation veraltet.
        assertFalse(tracker.finishIfLast("1:2"))
        assertNull(tracker.currentIndexOf("1:0"))
    }

    @Test
    fun `reset discards outstanding callbacks`() {
        val tracker = UtteranceTracker()
        tracker.start(1)

        tracker.reset()

        assertEquals(0, tracker.count())
        assertNull(tracker.currentIndexOf("1:0"))
        assertFalse(tracker.finishIfLast("1:0"))
    }

    @Test
    fun `malformed ids are ignored`() {
        val tracker = UtteranceTracker()
        tracker.start(2)

        assertNull(tracker.currentIndexOf(null))
        assertNull(tracker.currentIndexOf(""))
        assertNull(tracker.currentIndexOf("keine-id"))
        assertNull(tracker.currentIndexOf("1:x"))
        assertNull(tracker.currentIndexOf("1:5")) // Index außerhalb der Generation
        assertFalse(tracker.finishIfLast(null))
    }
}
