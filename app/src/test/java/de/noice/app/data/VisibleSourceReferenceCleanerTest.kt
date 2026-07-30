package de.noice.app.data

import kotlin.test.Test
import kotlin.test.assertEquals

class VisibleSourceReferenceCleanerTest {
    @Test
    fun removesLegacySourceIdsWithoutChangingText() {
        val id = "685a4155-54c1-4f55-9a2b-7b390588b9ef"
        val input = """
            - **Checkliste:** Zutaten prüfen. _(Quellen: $id)_
            - **Nächster Schritt:** Rezept suchen. _(Ausgangspunkt: $id)_
            - **Teilidee:** Brühe ergänzen. _(KI-Vorschlag; Quellen: $id)_
            - Risiko _(Annahme: $id)_
        """.trimIndent()

        assertEquals(
            """
            - **Checkliste:** Zutaten prüfen.
            - **Nächster Schritt:** Rezept suchen.
            - **Teilidee:** Brühe ergänzen. _(KI-Vorschlag)_
            - Risiko _(Annahme)_
            """.trimIndent(),
            VisibleSourceReferenceCleaner.clean(input),
        )
    }

    @Test
    fun isIdempotent() {
        val clean = "- **Checkliste:** Zutaten prüfen."
        assertEquals(clean, VisibleSourceReferenceCleaner.clean(clean))
    }
}
