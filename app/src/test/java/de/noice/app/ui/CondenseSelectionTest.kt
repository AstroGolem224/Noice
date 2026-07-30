package de.noice.app.ui

import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.SpeechLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CondenseSelectionTest {
    @Test
    fun `candidates exclude base archived and blank while allowing mixed kinds`() {
        val base = entry("base", EntryKind.NOTE, "Ausgang")
        val task = entry("task", EntryKind.TASK, "Nächster Schritt", updatedAt = 4)
        val dream = entry("dream", EntryKind.DREAM, "Traumbild", updatedAt = 3)
        val archived = entry("archived", EntryKind.NOTE, "Alt", archivedAt = 2)
        val blank = entry("blank", EntryKind.INBOX, " ")

        val result = CondenseSelection.candidates(
            base,
            listOf(base, archived, dream, blank, task),
        )

        assertEquals(listOf("task", "dream"), result.map { it.id })
    }

    @Test
    fun `filter matches title transcript and kind`() {
        val note = entry("note", EntryKind.NOTE, "Bäckerei", title = "Einkauf")
        val task = entry("task", EntryKind.TASK, "Folien bauen", title = "Meeting")
        val values = listOf(note, task)

        assertEquals(listOf("note"), CondenseSelection.filter(values, "bäck").map { it.id })
        assertEquals(listOf("task"), CondenseSelection.filter(values, "task").map { it.id })
        assertEquals(values, CondenseSelection.filter(values, " "))
    }

    @Test
    fun `toggle removes existing and enforces maximum`() {
        val full = (1..CondenseSelection.MAX_ADDITIONAL_SOURCES)
            .mapTo(linkedSetOf()) { "id-$it" }

        assertEquals(full, CondenseSelection.toggle(full, "overflow"))
        assertFalse("id-2" in CondenseSelection.toggle(full, "id-2"))
        assertTrue("new" in CondenseSelection.toggle(emptySet(), "new"))
    }

    private fun entry(
        id: String,
        kind: EntryKind,
        transcript: String,
        title: String = id,
        updatedAt: Long = 1,
        archivedAt: Long? = null,
    ) = EntryEntity(
        id = id,
        title = title,
        transcript = transcript,
        rawTranscript = transcript,
        processingModel = "Parakeet live",
        kind = kind,
        language = SpeechLanguage.GERMAN,
        audioPath = "",
        durationMs = 0,
        updatedAt = updatedAt,
        archivedAt = archivedAt,
    )
}
