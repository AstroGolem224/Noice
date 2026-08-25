package de.noice.app.search

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LocalEmbeddingGemmaTest {
    @Test
    fun fitDimensionKeepsExactVectors() {
        val vector = FloatArray(LocalEmbeddingGemma.DIMENSION) { it.toFloat() }

        val fitted = LocalEmbeddingGemma.fitDimension(vector)

        assertArrayEquals(vector, fitted, 0f)
    }

    @Test
    fun fitDimensionTruncatesLongerMrlVectors() {
        val vector = FloatArray(LocalEmbeddingGemma.DIMENSION + 512) { it.toFloat() }

        val fitted = LocalEmbeddingGemma.fitDimension(vector)

        assertTrue(fitted.size == LocalEmbeddingGemma.DIMENSION)
        assertArrayEquals(vector.copyOf(LocalEmbeddingGemma.DIMENSION), fitted, 0f)
    }

    @Test
    fun fitDimensionRejectsShortVectorsInsteadOfZeroPadding() {
        val short = FloatArray(LocalEmbeddingGemma.DIMENSION - 1)

        try {
            LocalEmbeddingGemma.fitDimension(short)
            fail("Expected IllegalArgumentException for a short model vector")
        } catch (error: IllegalArgumentException) {
            assertTrue(error.message.orEmpty().contains("${short.size}"))
        }
    }
}
