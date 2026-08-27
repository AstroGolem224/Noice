package de.noice.app.ui.home

import de.noice.app.data.EntryEntity
import de.noice.app.data.SpeechLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class BulkSelectionTest {
    @Test fun `cleanup locked and already archived entries are never archive eligible`() {
        fun entry(id: String) = EntryEntity(
            id = id, title = id, transcript = id, language = SpeechLanguage.GERMAN,
            audioPath = "", durationMs = 0,
        )
        val open = entry("open")
        val locked = entry("locked")
        val archived = entry("old").copy(archivedAt = 1)
        assertEquals(listOf(open), BulkSelection.eligibleForArchive(listOf(open, locked, archived), setOf("locked")))
    }
}
