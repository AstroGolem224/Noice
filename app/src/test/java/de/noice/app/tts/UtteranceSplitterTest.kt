package de.noice.app.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM-Tests für das Utterance-Splitting (P47): Lange Texte werden an
 * Satzgrenzen geteilt, kein Stück überschreitet das Limit, kein Text geht
 * verloren. Läuft ohne Android-Framework.
 */
class UtteranceSplitterTest {
    @Test
    fun `empty and blank text yields no utterances`() {
        assertEquals(emptyList<String>(), UtteranceSplitter.split("", 100))
        assertEquals(emptyList<String>(), UtteranceSplitter.split("   ", 100))
    }

    @Test
    fun `short text stays a single trimmed utterance`() {
        assertEquals(
            listOf("Kurzer Satz."),
            UtteranceSplitter.split("  Kurzer Satz.  ", 100),
        )
    }

    @Test
    fun `long text splits at sentence boundaries within the limit`() {
        val sentence = "Dies ist ein längerer Beispielsatz mit zwanzig Wörtern und Inhalt."
        val text = List(20) { sentence }.joinToString(" ")
        val chunks = UtteranceSplitter.split(text, 150)
        assertTrue(chunks.size > 1)
        chunks.forEach { chunk ->
            assertTrue("chunk too long: ${chunk.length}", chunk.length <= 150)
            assertTrue(chunk.endsWith("."))
        }
        assertEquals(text, chunks.joinToString(" "))
    }

    @Test
    fun `oversized single sentence splits at the last whitespace before the limit`() {
        val word = "wort"
        val text = List(50) { word }.joinToString(" ")
        val chunks = UtteranceSplitter.split(text, 40)
        chunks.forEach { chunk ->
            assertTrue("chunk too long: ${chunk.length}", chunk.length <= 40)
            assertFalse(chunk.startsWith(" "))
            assertFalse(chunk.endsWith(" "))
        }
        assertEquals(text, chunks.joinToString(" "))
    }

    @Test
    fun `single word longer than the limit is cut hard`() {
        val chunks = UtteranceSplitter.split("a".repeat(25), 10)
        assertEquals(listOf("a".repeat(10), "a".repeat(10), "a".repeat(5)), chunks)
    }

    @Test
    fun `paragraph breaks act as sentence boundaries`() {
        val text = "Erster Absatz.\n\nZweiter Absatz."
        val chunks = UtteranceSplitter.split(text, 20)
        assertEquals(listOf("Erster Absatz.", "Zweiter Absatz."), chunks)
    }
}
