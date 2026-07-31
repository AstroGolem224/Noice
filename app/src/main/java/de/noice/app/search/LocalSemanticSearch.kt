package de.noice.app.search

import android.content.Context
import de.noice.app.Limits
import de.noice.app.data.EntryEmbeddingEntity
import de.noice.app.data.EntryEntity
import de.noice.app.data.NoiceDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable

data class SemanticSearchOutcome(
    val entryIds: List<String>,
    val semanticRankingUsed: Boolean,
    val indexedEntries: Int,
    val modelInstalled: Boolean,
)

class LocalSemanticSearch(
    context: Context,
    private val database: NoiceDatabase,
) : Closeable {
    private val engine = LocalEmbeddingGemma(context)

    /** Serialisiert Indexierung und Suche pro Instanz (statt früher global). */
    private val mutex = Mutex()

    /**
     * Indexiert die übergebenen Einträge inkrementell (Quellhash/Modell/
     * Dimension entscheiden). Wird nach Insert/Update im Hintergrund
     * aufgerufen; [search] nutzt dieselbe Routine als Fallback für
     * Restbestände. Liefert die Zahl der berücksichtigten Einträge.
     */
    suspend fun indexEntries(entries: List<EntryEntity>): Int = mutex.withLock {
        if (!engine.isInstalled) return@withLock 0
        withContext(Dispatchers.IO) {
            indexEntriesLocked(entries)
        }
    }

    /** Muss unter [mutex] und auf einem Hintergrund-Dispatcher laufen. */
    private suspend fun indexEntriesLocked(
        entries: List<EntryEntity>,
        stored: MutableMap<String, EntryEmbeddingEntity>? = null,
    ): Int {
        val featureDao = database.featureDao()
        val byId = stored ?: featureDao.allEmbeddings()
            .associateBy { it.entryId }
            .toMutableMap()
        var indexed = 0
        entries.asSequence()
            .filter { it.transcript.isNotBlank() || it.title.isNotBlank() }
            .take(Limits.MAX_INDEXED_ENTRIES)
            .forEach { entry ->
                val metadata = byId[entry.id]?.metadata()
                if (metadata == null || EmbeddingStaleness.check(
                        metadata = metadata,
                        expectedModelId = LocalEmbeddingGemma.MODEL_ID,
                        expectedDimension = LocalEmbeddingGemma.DIMENSION,
                        currentTitle = entry.title,
                        currentText = entry.transcript,
                        currentUpdatedAt = entry.updatedAt,
                    ) != EmbeddingFreshness.FRESH
                ) {
                    val vector = engine.embed(documentPrompt(entry))
                    val replacement = EntryEmbeddingEntity(
                        entryId = entry.id,
                        modelId = LocalEmbeddingGemma.MODEL_ID,
                        dimension = LocalEmbeddingGemma.DIMENSION,
                        sourceHash = SearchText.sourceHash(entry.title, entry.transcript),
                        sourceUpdatedAt = entry.updatedAt,
                        vector = EmbeddingVectorCodec.encode(vector),
                    )
                    featureDao.upsertEmbedding(replacement)
                    byId[entry.id] = replacement
                }
                indexed += 1
            }
        return indexed
    }

    suspend fun search(query: String, entries: List<EntryEntity>): SemanticSearchOutcome =
        mutex.withLock {
            if (!engine.isInstalled || query.isBlank()) {
                val response = lexical(query, entries)
                return@withLock SemanticSearchOutcome(
                    entryIds = response.results.map { it.document.id },
                    semanticRankingUsed = false,
                    indexedEntries = 0,
                    modelInstalled = engine.isInstalled,
                )
            }
            withContext(Dispatchers.IO) {
                val stored = database.featureDao().allEmbeddings()
                    .associateBy { it.entryId }
                    .toMutableMap()
                val indexed = indexEntriesLocked(entries, stored)
                val queryVector = engine.embed("task: search result | query: ${query.trim()}")
                val response = HybridSearchEngine.search(
                    query = query,
                    documents = entries.asSequence().map { entry ->
                        SearchDocument(
                            id = entry.id,
                            title = entry.title,
                            text = entry.transcript,
                            updatedAt = entry.updatedAt,
                            embedding = stored[entry.id]?.let {
                                SearchEmbedding(it.metadata(), it.vector)
                            },
                        )
                    },
                    queryEmbedding = queryVector,
                    embeddingModelId = LocalEmbeddingGemma.MODEL_ID,
                    config = SearchConfig(
                        semanticWeight = 0.45,
                        // Calibrated on a balanced DE/EN retrieval smoke set.
                        // Relevant paraphrases ranged from 0.398 to 0.718.
                        semanticMatchThreshold = 0.35,
                    ),
                )
                SemanticSearchOutcome(
                    entryIds = response.results.map { it.document.id },
                    semanticRankingUsed = response.semanticRankingUsed,
                    indexedEntries = indexed,
                    modelInstalled = true,
                )
            }
        }

    val isInstalled: Boolean
        get() = engine.isInstalled

    override fun close() = engine.close()

    private fun lexical(query: String, entries: List<EntryEntity>) =
        HybridSearchEngine.search(
            query,
            entries.asSequence().map {
                SearchDocument(it.id, it.title, it.transcript, it.updatedAt)
            },
        )

    private fun documentPrompt(entry: EntryEntity): String =
        "title: ${entry.title.ifBlank { "none" }} | text: ${entry.transcript}"

    private fun EntryEmbeddingEntity.metadata() = StoredEmbeddingMetadata(
        modelId = modelId,
        dimension = dimension,
        sourceHash = sourceHash,
        sourceUpdatedAt = sourceUpdatedAt,
    )


}
