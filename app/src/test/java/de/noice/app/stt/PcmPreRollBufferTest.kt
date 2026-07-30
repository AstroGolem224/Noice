package de.noice.app.stt

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class PcmPreRollBufferTest {
    @Test
    fun `keeps only newest bytes when capacity is exceeded`() {
        val buffer = PcmPreRollBuffer(4)

        buffer.append(byteArrayOf(1, 2, 3), 3)
        buffer.append(byteArrayOf(4, 5, 6), 3)

        assertArrayEquals(byteArrayOf(3, 4, 5, 6), buffer.snapshot())
    }

    @Test
    fun `large chunk keeps its tail`() {
        val buffer = PcmPreRollBuffer(3)

        buffer.append(byteArrayOf(1, 2, 3, 4, 5), 5)

        assertArrayEquals(byteArrayOf(3, 4, 5), buffer.snapshot())
    }

    @Test
    fun `clear removes buffered silence`() {
        val buffer = PcmPreRollBuffer(3)
        buffer.append(byteArrayOf(1, 2), 2)

        buffer.clear()

        assertArrayEquals(byteArrayOf(), buffer.snapshot())
    }
}
