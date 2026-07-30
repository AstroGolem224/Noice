package de.noice.app.search

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

object SearchText {
    private val combiningMarks = Regex("\\p{M}+")
    private val apostrophes = Regex("['’ʼ]")
    private val tokens = Regex("[\\p{L}\\p{N}]+")
    private val whitespace = Regex("\\s+")

    /**
     * Locale-neutral DE/EN search form. Diacritics are folded for forgiving
     * keyboard input while the stored source text remains untouched.
     */
    fun normalize(value: String): String {
        val compatibilityNormalized = Normalizer.normalize(value, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace("ß", "ss")
            .replace(apostrophes, "")
        val accentFolded = Normalizer.normalize(
            compatibilityNormalized,
            Normalizer.Form.NFD,
        ).replace(combiningMarks, "")
        return tokens.findAll(accentFolded)
            .joinToString(" ") { it.value }
            .replace(whitespace, " ")
            .trim()
    }

    fun tokenSet(normalized: String): Set<String> =
        normalized.split(' ').filterTo(linkedSetOf(), String::isNotBlank)

    /**
     * Hashes the exact title/text pair with length framing. This intentionally
     * does not use the forgiving search normalization: every source edit must
     * invalidate its old embedding.
     */
    fun sourceHash(title: String, text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        listOf(title, text).forEach { value ->
            val bytes = value.toByteArray(Charsets.UTF_8)
            digest.update(ByteBuffer.allocate(Int.SIZE_BYTES).putInt(bytes.size).array())
            digest.update(bytes)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

data class StoredEmbeddingMetadata(
    val modelId: String,
    val dimension: Int,
    val sourceHash: String,
    val sourceUpdatedAt: Long,
)

enum class EmbeddingFreshness {
    FRESH,
    MODEL_MISMATCH,
    DIMENSION_MISMATCH,
    SOURCE_CHANGED,
    SOURCE_TIMESTAMP_MISMATCH,
}

object EmbeddingStaleness {
    fun check(
        metadata: StoredEmbeddingMetadata,
        expectedModelId: String,
        expectedDimension: Int,
        currentTitle: String,
        currentText: String,
        currentUpdatedAt: Long,
    ): EmbeddingFreshness = when {
        metadata.modelId != expectedModelId -> EmbeddingFreshness.MODEL_MISMATCH
        metadata.dimension != expectedDimension -> EmbeddingFreshness.DIMENSION_MISMATCH
        metadata.sourceHash != SearchText.sourceHash(currentTitle, currentText) ->
            EmbeddingFreshness.SOURCE_CHANGED
        metadata.sourceUpdatedAt != currentUpdatedAt ->
            EmbeddingFreshness.SOURCE_TIMESTAMP_MISMATCH
        else -> EmbeddingFreshness.FRESH
    }
}
