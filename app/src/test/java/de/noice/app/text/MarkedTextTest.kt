package de.noice.app.text

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkedTextTest {
    @Test
    fun markdownBoldsValidRangesWithoutChangingPlainSource() {
        val source = "Eine wichtige Stelle bleibt."
        assertEquals(
            "Eine **wichtige** Stelle bleibt.",
            MarkedText.markdown(source, listOf(MarkRange(5, 13, "wichtige"))),
        )
        assertEquals("Eine wichtige Stelle bleibt.", source)
    }

    @Test
    fun ignoresOrphanedInvalidAndOverlappingRanges() {
        assertEquals(
            "**abc** def",
            MarkedText.markdown(
                "abc def",
                listOf(
                    MarkRange(0, 3, "abc"),
                    MarkRange(1, 3, "bc"),
                    MarkRange(-1, -1, "gone", active = false),
                    MarkRange(4, 7, "wrong"),
                ),
            ),
        )
    }
}
