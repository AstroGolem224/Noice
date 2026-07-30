package de.noice.app.text

import org.junit.Assert.assertEquals
import org.junit.Test

class TextMarkAnchorsTest {
    @Test
    fun exactSourceKeepsOffsets() {
        val text = "Die wichtige Stelle bleibt markiert."
        val anchor = TextMarkAnchors.create(text, 4, 20)

        assertEquals(
            ResolvedTextMark(4, 20, ResolvedTextMark.Status.EXACT),
            TextMarkAnchors.resolve(text, anchor),
        )
    }

    @Test
    fun insertionBeforeSelectionRelocatesMark() {
        val source = "Heute diese Idee weiterdenken und dann testen."
        val anchor = TextMarkAnchors.create(source, 6, 28)
        val edited = "Notiz: $source"

        assertEquals(
            ResolvedTextMark(13, 35, ResolvedTextMark.Status.RELOCATED),
            TextMarkAnchors.resolve(edited, anchor),
        )
    }

    @Test
    fun contextSelectsCorrectDuplicate() {
        val source = "Erstes Ziel prüfen. Zweites Ziel planen."
        val second = source.lastIndexOf("Ziel")
        val anchor = TextMarkAnchors.create(source, second, second + 4)
        val edited = "Ziel notieren. $source"

        assertEquals(
            edited.lastIndexOf("Ziel"),
            TextMarkAnchors.resolve(edited, anchor).startOffset,
        )
    }

    @Test
    fun removedSelectionBecomesOrphaned() {
        val source = "Behalte genau diese Aussage."
        val anchor = TextMarkAnchors.create(source, 14, 27)

        assertEquals(
            ResolvedTextMark.Status.ORPHANED,
            TextMarkAnchors.resolve("Behalte den Rest.", anchor).status,
        )
    }

    @Test
    fun equallyPlausibleDuplicateRequiresReview() {
        val anchor = TextMarkAnchor(
            startOffset = 5,
            endOffset = 6,
            selectedText = "a",
            prefix = "",
            suffix = "",
            sourceHash = "old",
        )

        assertEquals(
            ResolvedTextMark.Status.AMBIGUOUS,
            TextMarkAnchors.resolve("a123456789a", anchor).status,
        )
    }
}
