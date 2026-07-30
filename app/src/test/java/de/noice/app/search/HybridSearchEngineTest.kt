package de.noice.app.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridSearchEngineTest {
    @Test
    fun lexicalFallbackWorksForGermanAndEnglishWithoutModel() {
        val documents = sequenceOf(
            document("de", "Fahrrad", "Morgen den Reifen aufpumpen"),
            document("en", "Groceries", "Buy oat milk after work"),
            document("other", "Urlaub", "Zug nach Hamburg"),
        )

        val german = HybridSearchEngine.search("FAHRRAD reifen", documents)
        val english = HybridSearchEngine.search(
            "buy oat milk",
            sequenceOf(
                document("de", "Fahrrad", "Morgen den Reifen aufpumpen"),
                document("en", "Groceries", "Buy oat milk after work"),
            ),
        )

        assertEquals("de", german.results.single().document.id)
        assertEquals(SearchMatchKind.LEXICAL, german.results.single().matchKind)
        assertFalse(german.semanticRankingUsed)
        assertEquals("en", english.results.first().document.id)
    }

    @Test
    fun freshEmbeddingsAddHonestSemanticAndHybridMatches() {
        val related = document(
            id = "semantic",
            title = "Mobilität",
            text = "Der Drahtesel braucht Luft",
            vector = floatArrayOf(1f, 0f, 0f),
        )
        val exact = document(
            id = "hybrid",
            title = "Fahrrad reparieren",
            text = "Reifen prüfen",
            vector = floatArrayOf(0.9f, 0.1f, 0f),
        )

        val response = HybridSearchEngine.search(
            query = "Fahrrad reparieren",
            documents = sequenceOf(related, exact),
            queryEmbedding = floatArrayOf(1f, 0f, 0f),
            embeddingModelId = MODEL,
        )

        assertTrue(response.semanticRankingUsed)
        assertEquals(SearchMatchKind.HYBRID, response.results[0].matchKind)
        assertEquals(SearchMatchKind.SEMANTIC, response.results[1].matchKind)
        assertTrue(response.results[1].cosineSimilarity!! > 0.99)
    }

    @Test
    fun staleWrongModelAndMalformedVectorsNeverClaimSemanticRanking() {
        val stale = document(
            id = "stale",
            title = "Exact query",
            text = "Body",
            vector = floatArrayOf(1f, 0f),
        ).copy(updatedAt = 2L)
        val wrongModel = document(
            id = "wrong",
            title = "Exact query",
            text = "Body",
            vector = floatArrayOf(1f, 0f),
        ).let {
            it.copy(embedding = it.embedding!!.copy(
                metadata = it.embedding.metadata.copy(modelId = "wrong"),
            ))
        }
        val malformed = document(
            id = "bad",
            title = "Exact query",
            text = "Body",
            vector = floatArrayOf(1f, 0f),
        ).let {
            it.copy(embedding = it.embedding!!.copy(vectorBlob = ByteArray(3)))
        }

        val response = HybridSearchEngine.search(
            "exact query",
            sequenceOf(stale, wrongModel, malformed),
            floatArrayOf(1f, 0f),
            MODEL,
        )

        assertFalse(response.semanticRankingUsed)
        assertEquals(3, response.rejectedEmbeddings)
        assertTrue(response.results.all { it.matchKind == SearchMatchKind.LEXICAL })
    }

    @Test
    fun boundsScanningCandidatesAndResultMemory() {
        val response = HybridSearchEngine.search(
            query = "gemeinsam",
            documents = generateSequence(0) { it + 1 }
                .map { document(it.toString(), "Gemeinsam $it", "Text") },
            config = SearchConfig(
                resultLimit = 3,
                candidateLimit = 5,
                documentScanLimit = 20,
            ),
        )

        assertEquals(20, response.scannedDocuments)
        assertTrue(response.scanLimitReached)
        assertEquals(3, response.results.size)
    }

    @Test
    fun cosineRejectsZeroDimensionsAndNonFiniteValues() {
        assertEquals(null, HybridSearchEngine.cosineSimilarity(floatArrayOf(), floatArrayOf()))
        assertEquals(
            null,
            HybridSearchEngine.cosineSimilarity(floatArrayOf(0f), floatArrayOf(1f)),
        )
        assertEquals(
            null,
            HybridSearchEngine.cosineSimilarity(floatArrayOf(Float.NaN), floatArrayOf(1f)),
        )
    }

    private fun document(
        id: String,
        title: String,
        text: String,
        vector: FloatArray? = null,
    ): SearchDocument {
        val updatedAt = 1L
        return SearchDocument(
            id = id,
            title = title,
            text = text,
            updatedAt = updatedAt,
            embedding = vector?.let {
                SearchEmbedding(
                    StoredEmbeddingMetadata(
                        modelId = MODEL,
                        dimension = it.size,
                        sourceHash = SearchText.sourceHash(title, text),
                        sourceUpdatedAt = updatedAt,
                    ),
                    EmbeddingVectorCodec.encode(it),
                )
            },
        )
    }

    companion object {
        private const val MODEL = "embeddinggemma-v1"
    }
}
