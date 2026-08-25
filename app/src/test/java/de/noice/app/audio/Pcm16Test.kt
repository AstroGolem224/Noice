package de.noice.app.audio

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * JVM-Tests für die PCM-16-LE-Dekodierung (F31): Byte-Reihenfolge,
 * Vorzeichen und Verhalten bei ungerader Byte-Länge.
 */
class Pcm16Test {
    @Test
    fun `samples decode little endian`() {
        val buffer = byteArrayOf(0x01, 0x00, 0x00, 0x01)

        assertEquals(1, Pcm16.sampleAt(buffer, 0).toInt())
        assertEquals(256, Pcm16.sampleAt(buffer, 2).toInt())
    }

    @Test
    fun `samples decode as signed values`() {
        val buffer = byteArrayOf(0xFF.toByte(), 0xFF.toByte(), 0x00, 0x80.toByte())

        assertEquals(-1, Pcm16.sampleAt(buffer, 0).toInt())
        assertEquals(Short.MIN_VALUE, Pcm16.sampleAt(buffer, 2))
    }

    @Test
    fun `odd trailing byte is ignored`() {
        val buffer = byteArrayOf(0x2C, 0x01, 0x7F) // Sample 300 + Restbyte

        val seen = mutableListOf<Short>()
        Pcm16.forEachSample(buffer, buffer.size) { seen += it }

        assertEquals(listOf<Short>(300), seen)
        assertEquals(1, Pcm16.toFloatArray(buffer).size)
    }

    @Test
    fun `toFloatArray normalizes to full scale`() {
        val buffer = byteArrayOf(0x00, 0x80.toByte(), 0xFF.toByte(), 0x7F)

        val samples = Pcm16.toFloatArray(buffer)

        assertEquals(-1.0f, samples[0], 0.0001f)
        assertEquals(32767f / 32768f, samples[1], 0.0001f)
    }
}
