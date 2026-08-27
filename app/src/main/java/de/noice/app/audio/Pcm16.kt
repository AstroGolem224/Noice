package de.noice.app.audio

/**
 * Einzige Stelle für die PCM-16-Bit-Little-Endian-Dekodierung (F31) –
 * ersetzt die mehrfach duplizierten `(b0 and 0xff) or (b1 shl 8)`-Schleifen.
 * Ein ungerades Restbyte am Ende von [length] wird ignoriert.
 */
internal object Pcm16 {
    private const val LOW_BYTE_MASK = 0xff
    private const val BITS_PER_BYTE = 8
    private const val PCM_16_SCALE = 32768.0f

    /** Dekodiert das Sample an Byte-Offset [byteIndex] (Little-Endian). */
    fun sampleAt(buffer: ByteArray, byteIndex: Int): Short =
        ((buffer[byteIndex].toInt() and LOW_BYTE_MASK) or
            (buffer[byteIndex + 1].toInt() shl BITS_PER_BYTE)).toShort()

    /** Ruft [block] für jedes vollständige Sample in den ersten [length] Bytes auf. */
    inline fun forEachSample(buffer: ByteArray, length: Int, block: (Short) -> Unit) {
        var byteIndex = 0
        while (byteIndex + 1 < length && byteIndex + 1 < buffer.size) {
            block(sampleAt(buffer, byteIndex))
            byteIndex += 2
        }
    }

    /** Normalisierte Float-Samples (-1.0..1.0) der ersten [length] Bytes. */
    fun toFloatArray(buffer: ByteArray, length: Int = buffer.size): FloatArray {
        val samples = FloatArray(minOf(length, buffer.size) / 2)
        var index = 0
        forEachSample(buffer, length) { sample ->
            samples[index] = sample / PCM_16_SCALE
            index += 1
        }
        return samples
    }
}
