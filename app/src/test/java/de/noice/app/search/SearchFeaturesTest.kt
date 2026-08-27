package de.noice.app.search

import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.SpeechLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchFeaturesTest {
    @Test fun `highlight never splits surrogate pairs and folds accents`() {
        val source = "🙂 Übermorgen"
        assertEquals(listOf(3..5), SearchHighlight.ranges(source, "ube"))
        assertEquals(emptyList<IntRange>(), SearchHighlight.ranges(source, "🙂"))
        assertEquals(listOf(0..5), SearchHighlight.ranges("Straße", "strasse"))
    }

    @Test fun `facets keep archived entries opt-in and combine tag requirements`() {
        val entry = EntryEntity(
            title = "x", transcript = "x", language = SpeechLanguage.GERMAN,
            audioPath = "", durationMs = 0, kind = EntryKind.TASK, pinnedAt = 1,
        )
        assertTrue(
            SearchFacets(kinds = setOf(EntryKind.TASK), tags = setOf("arbeit"), favoritesOnly = true)
                .matches(entry, setOf("arbeit", "idee")),
        )
        assertFalse(SearchFacets(tags = setOf("fehlt")).matches(entry, setOf("arbeit")))
        assertFalse(SearchFacets().matches(entry.copy(archivedAt = 2), emptySet()))
        assertTrue(SearchFacets(includeArchived = true).matches(entry.copy(archivedAt = 2), emptySet()))
    }
}
