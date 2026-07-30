package de.noice.app.search

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Stable Room blob format for embedding vectors: IEEE-754 float32 values in
 * little-endian order. The codec rejects malformed and non-finite data rather
 * than allowing it to poison the ranking.
 */
object EmbeddingVectorCodec {
    private const val BYTES_PER_FLOAT = Float.SIZE_BYTES
    const val MAX_DIMENSION = 4_096

    fun encode(vector: FloatArray): ByteArray {
        require(vector.size in 1..MAX_DIMENSION) { "Unsupported embedding dimension" }
        require(vector.all(Float::isFinite)) { "Embedding contains a non-finite value" }
        return ByteBuffer.allocate(vector.size * BYTES_PER_FLOAT)
            .order(ByteOrder.LITTLE_ENDIAN)
            .also { buffer -> vector.forEach(buffer::putFloat) }
            .array()
    }

    fun decode(blob: ByteArray, dimension: Int): FloatArray? {
        if (dimension !in 1..MAX_DIMENSION) return null
        if (blob.size != dimension * BYTES_PER_FLOAT) return null
        val buffer = ByteBuffer.wrap(blob).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(dimension) { buffer.float }
            .takeIf { vector -> vector.all(Float::isFinite) }
    }
}
