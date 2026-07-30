package de.noice.app.search

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class EmbeddingVectorCodecTest {
    @Test
    fun roundTripsLittleEndianFloatVector() {
        val vector = floatArrayOf(1.0f, -2.5f, 0.125f)
        val encoded = EmbeddingVectorCodec.encode(vector)

        assertArrayEquals(
            byteArrayOf(0, 0, -128, 63, 0, 0, 32, -64, 0, 0, 0, 62),
            encoded,
        )
        assertArrayEquals(vector, EmbeddingVectorCodec.decode(encoded, 3), 0.0f)
    }

    @Test
    fun rejectsMalformedOrUnsafeVectors() {
        assertNull(EmbeddingVectorCodec.decode(ByteArray(7), 2))
        assertNull(EmbeddingVectorCodec.decode(ByteArray(4), 0))
        assertThrows(IllegalArgumentException::class.java) {
            EmbeddingVectorCodec.encode(floatArrayOf(Float.NaN))
        }
        assertEquals(null, EmbeddingVectorCodec.decode(
            byteArrayOf(0, 0, -64, 127),
            1,
        ))
    }
}
