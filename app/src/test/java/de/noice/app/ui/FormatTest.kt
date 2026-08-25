package de.noice.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun `formatDuration formatiert Minuten und Sekunden zweistellig`() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("00:59", formatDuration(59_000))
        assertEquals("01:05", formatDuration(65_000))
    }

    @Test
    fun `formatDuration laeuft ueber eine Stunde hinaus ohne Stundenfeld`() {
        assertEquals("60:00", formatDuration(3_600_000))
        assertEquals("62:05", formatDuration(3_725_000))
    }

    @Test
    fun `formatDuration klemmt negative Werte nicht`() {
        // Tatsächliches Verhalten: negative Sekunden werden vorzeichenbehaftet
        // formatiert (Kotlin rundet Division und Rest gegen null).
        assertEquals("00:-1", formatDuration(-1_000))
        assertEquals("-1:-1", formatDuration(-61_000))
    }

    @Test
    fun `safeFilename ersetzt Sonderzeichen durch Unterstriche`() {
        assertEquals("Hallo_Welt_Teil_1", safeFilename("Hallo Welt! (Teil 1)"))
        // Buchstaben mit Umlauten und erlaubte Zeichen bleiben erhalten.
        assertEquals("Ärger_über_Größe-final.txt", safeFilename("Ärger über Größe-final.txt"))
    }

    @Test
    fun `safeFilename begrenzt auf 80 Zeichen`() {
        val filename = safeFilename("a".repeat(200))

        assertEquals(80, filename.length)
        assertEquals("a".repeat(80), filename)
    }

    @Test
    fun `safeFilename faellt auf noice-export zurueck`() {
        assertEquals("noice-export", safeFilename(""))
        assertEquals("noice-export", safeFilename("   "))
        // Nur unerlaubte Zeichen: nach Ersetzung und trim('_') bleibt nichts.
        assertEquals("noice-export", safeFilename("!§$%"))
        assertEquals("noice-export", safeFilename("___"))
    }
}
