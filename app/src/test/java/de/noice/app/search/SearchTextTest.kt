package de.noice.app.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SearchTextTest {
    @Test
    fun normalizesGermanAndEnglishKeyboardVariants() {
        assertEquals("uber grossen strassen", SearchText.normalize("  Über großen STRAẞEN! "))
        assertEquals("dont stop", SearchText.normalize("Don't—stop"))
        assertEquals("cafe idea 42", SearchText.normalize("Café\tIdea 42"))
    }

    @Test
    fun sourceHashIsStableButDetectsEverySourceFieldEdit() {
        val original = SearchText.sourceHash("Titel", "Text\nZeile")
        assertEquals(original, SearchText.sourceHash("Titel", "Text\nZeile"))
        assertNotEquals(original, SearchText.sourceHash("titel", "Text\nZeile"))
        assertNotEquals(original, SearchText.sourceHash("Titel", "Text Zeile"))
        assertNotEquals(
            SearchText.sourceHash("a", "bc"),
            SearchText.sourceHash("ab", "c"),
        )
    }

    @Test
    fun freshnessChecksModelDimensionContentAndTimestamp() {
        val metadata = StoredEmbeddingMetadata(
            modelId = "embeddinggemma-v1",
            dimension = 3,
            sourceHash = SearchText.sourceHash("Titel", "Inhalt"),
            sourceUpdatedAt = 7L,
        )
        assertEquals(
            EmbeddingFreshness.FRESH,
            EmbeddingStaleness.check(metadata, "embeddinggemma-v1", 3, "Titel", "Inhalt", 7L),
        )
        assertEquals(
            EmbeddingFreshness.MODEL_MISMATCH,
            EmbeddingStaleness.check(metadata, "other", 3, "Titel", "Inhalt", 7L),
        )
        assertEquals(
            EmbeddingFreshness.DIMENSION_MISMATCH,
            EmbeddingStaleness.check(metadata, "embeddinggemma-v1", 4, "Titel", "Inhalt", 7L),
        )
        assertEquals(
            EmbeddingFreshness.SOURCE_CHANGED,
            EmbeddingStaleness.check(metadata, "embeddinggemma-v1", 3, "Titel", "Neu", 7L),
        )
        assertEquals(
            EmbeddingFreshness.SOURCE_TIMESTAMP_MISMATCH,
            EmbeddingStaleness.check(metadata, "embeddinggemma-v1", 3, "Titel", "Inhalt", 8L),
        )
    }
}
