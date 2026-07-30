package de.noice.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRunStatusTest {
    @Test
    fun `second run is rejected until active run finishes`() {
        var now = 1_000L
        val coordinator = AiRunCoordinator { now }
        val first = coordinator.tryStart("Zusammenfassung", "Vorbereiten")

        assertNotNull(first)
        assertNull(coordinator.tryStart("Entscheidung", "Vorbereiten"))
        assertTrue(coordinator.finish(first!!))
        assertNotNull(coordinator.tryStart("Entscheidung", "Vorbereiten"))
    }

    @Test
    fun `phase and monotonic elapsed time belong to matching token`() {
        var now = 10_000L
        val coordinator = AiRunCoordinator { now }
        val token = coordinator.tryStart("Ideen", "Vorbereiten")!!
        now += 12_300

        val status = coordinator.updatePhase(token, "Gemma erzeugt Ideen")!!

        assertEquals("Ideen", status.feature)
        assertEquals("Gemma erzeugt Ideen", status.phase)
        assertEquals(12_300, status.elapsedMs)
        assertNull(coordinator.updatePhase(token + 1, "Veraltet"))
        assertFalse(coordinator.finish(token + 1))
    }

    @Test
    fun `cancel invalidates old completion and elapsed formatting is stable`() {
        val coordinator = AiRunCoordinator { 0L }
        val token = coordinator.tryStart("Essenz", "Suche")!!

        assertTrue(coordinator.cancel())
        assertFalse(coordinator.finish(token))
        assertEquals("00:00", formatAiElapsed(-2))
        assertEquals("02:05", formatAiElapsed(125_999))
    }

    @Test
    fun `derived artifact is visible for owner and every source`() {
        val sources = listOf("source-a", "source-b").joinToString("\u001F")

        assertTrue(artifactBelongsToEntry("owner", "owner", sources))
        assertTrue(artifactBelongsToEntry("source-a", "owner", sources))
        assertTrue(artifactBelongsToEntry("source-b", "owner", sources))
        assertFalse(artifactBelongsToEntry("other", "owner", sources))
    }

    @Test
    fun `workspace is visible for every exact source only`() {
        val sources = listOf("source-a", "source-b").joinToString("\u001F")

        assertTrue(workspaceBelongsToEntry("source-a", sources))
        assertTrue(workspaceBelongsToEntry("source-b", sources))
        assertFalse(workspaceBelongsToEntry("source", sources))
        assertFalse(workspaceBelongsToEntry("", sources))
    }
}
