package de.noice.app.search

import java.util.PriorityQueue
import kotlin.math.sqrt

data class SearchEmbedding(
    val metadata: StoredEmbeddingMetadata,
    val vectorBlob: ByteArray,
)

data class SearchDocument(
    val id: String,
    val title: String,
    val text: String,
    val updatedAt: Long,
    val embedding: SearchEmbedding? = null,
)

data class SearchConfig(
    val resultLimit: Int = 20,
    val candidateLimit: Int = 128,
    val documentScanLimit: Int = 5_000,
    val semanticWeight: Double = 0.35,
    val semanticMatchThreshold: Double = 0.62,
) {
    init {
        require(resultLimit > 0)
        require(candidateLimit >= resultLimit)
        require(documentScanLimit >= candidateLimit)
        require(semanticWeight in 0.0..1.0)
        require(semanticMatchThreshold in -1.0..1.0)
    }
}

enum class SearchMatchKind {
    LEXICAL,
    HYBRID,
    SEMANTIC,
}

data class SearchResult(
    val document: SearchDocument,
    val score: Double,
    val lexicalScore: Double,
    val cosineSimilarity: Double?,
    val matchKind: SearchMatchKind,
)

data class SearchResponse(
    val results: List<SearchResult>,
    /** True only when at least one fresh, compatible stored vector was scored. */
    val semanticRankingUsed: Boolean,
    val scannedDocuments: Int,
    val scanLimitReached: Boolean,
    val rejectedEmbeddings: Int,
)

/**
 * Bounded-memory hybrid ranker. It streams documents, decodes at most one
 * vector at a time and retains only [SearchConfig.candidateLimit] candidates.
 * Embedding generation and persistence intentionally live outside this core.
 */
object HybridSearchEngine {
    fun search(
        query: String,
        documents: Sequence<SearchDocument>,
        queryEmbedding: FloatArray? = null,
        embeddingModelId: String? = null,
        config: SearchConfig = SearchConfig(),
    ): SearchResponse {
        val normalizedQuery = SearchText.normalize(query)
        if (normalizedQuery.isBlank()) {
            return SearchResponse(emptyList(), false, 0, false, 0)
        }
        val validQueryEmbedding = queryEmbedding?.takeIf {
            it.size in 1..EmbeddingVectorCodec.MAX_DIMENSION &&
                it.all(Float::isFinite) &&
                squaredNorm(it) > 0.0 &&
                !embeddingModelId.isNullOrBlank()
        }
        val queryTokens = SearchText.tokenSet(normalizedQuery)
        val worstFirst = compareBy<SearchResult>({ it.score }, { it.lexicalScore })
            .thenByDescending { it.document.id }
        val candidates = PriorityQueue(worstFirst)
        var scanned = 0
        var semanticUsed = false
        var rejectedEmbeddings = 0

        val iterator = documents.iterator()
        while (iterator.hasNext() && scanned < config.documentScanLimit) {
            val document = iterator.next()
            scanned += 1
            val normalizedTitle = SearchText.normalize(document.title)
            val normalizedText = SearchText.normalize(document.text)
            val lexical = lexicalScore(
                normalizedQuery,
                queryTokens,
                normalizedTitle,
                normalizedText,
            )
            val cosine = if (validQueryEmbedding != null) {
                cosineFor(
                    document,
                    validQueryEmbedding,
                    embeddingModelId.orEmpty(),
                ).also {
                    if (document.embedding != null && it == null) rejectedEmbeddings += 1
                    if (it != null) semanticUsed = true
                }
            } else {
                null
            }
            if (lexical <= 0.0 && (cosine == null || cosine < config.semanticMatchThreshold)) {
                continue
            }
            val semanticContribution = cosine?.coerceAtLeast(0.0) ?: 0.0
            val score = lexical * (1.0 - config.semanticWeight) +
                semanticContribution * config.semanticWeight
            val kind = when {
                cosine != null && cosine >= config.semanticMatchThreshold && lexical > 0.0 ->
                    SearchMatchKind.HYBRID
                cosine != null && cosine >= config.semanticMatchThreshold ->
                    SearchMatchKind.SEMANTIC
                else -> SearchMatchKind.LEXICAL
            }
            val result = SearchResult(document, score, lexical, cosine, kind)
            if (candidates.size < config.candidateLimit) {
                candidates += result
            } else if (worstFirst.compare(result, candidates.peek()) > 0) {
                candidates.poll()
                candidates += result
            }
        }
        val scanLimitReached = scanned == config.documentScanLimit && iterator.hasNext()
        val results = candidates
            .toList()
            .sortedWith(
                compareByDescending<SearchResult> { it.score }
                    .thenByDescending { it.lexicalScore }
                    .thenBy { it.document.id },
            )
            .take(config.resultLimit)
        return SearchResponse(
            results = results,
            semanticRankingUsed = semanticUsed,
            scannedDocuments = scanned,
            scanLimitReached = scanLimitReached,
            rejectedEmbeddings = rejectedEmbeddings,
        )
    }

    private fun lexicalScore(
        query: String,
        queryTokens: Set<String>,
        title: String,
        text: String,
    ): Double {
        if (queryTokens.isEmpty()) return 0.0
        var score = 0.0
        if (title == query) score += 8.0
        else if (title.contains(query)) score += 5.0
        if (text.contains(query)) score += 3.0
        val documentTokens = SearchText.tokenSet("$title $text")
        val matched = queryTokens.count(documentTokens::contains)
        if (matched > 0) {
            val coverage = matched.toDouble() / queryTokens.size
            score += coverage * 2.0
            if (matched == queryTokens.size) score += 1.0
        }
        return score
    }

    private fun cosineFor(
        document: SearchDocument,
        queryVector: FloatArray,
        modelId: String,
    ): Double? {
        val embedding = document.embedding ?: return null
        if (
            EmbeddingStaleness.check(
                metadata = embedding.metadata,
                expectedModelId = modelId,
                expectedDimension = queryVector.size,
                currentTitle = document.title,
                currentText = document.text,
                currentUpdatedAt = document.updatedAt,
            ) != EmbeddingFreshness.FRESH
        ) {
            return null
        }
        val vector = EmbeddingVectorCodec.decode(
            embedding.vectorBlob,
            embedding.metadata.dimension,
        ) ?: return null
        return cosineSimilarity(queryVector, vector)
    }

    internal fun cosineSimilarity(left: FloatArray, right: FloatArray): Double? {
        if (left.size != right.size || left.isEmpty()) return null
        var dot = 0.0
        var leftNorm = 0.0
        var rightNorm = 0.0
        for (index in left.indices) {
            val l = left[index].toDouble()
            val r = right[index].toDouble()
            if (!l.isFinite() || !r.isFinite()) return null
            dot += l * r
            leftNorm += l * l
            rightNorm += r * r
        }
        if (leftNorm == 0.0 || rightNorm == 0.0) return null
        return (dot / (sqrt(leftNorm) * sqrt(rightNorm))).coerceIn(-1.0, 1.0)
    }

    private fun squaredNorm(vector: FloatArray): Double =
        vector.sumOf { value -> value.toDouble() * value.toDouble() }
}
