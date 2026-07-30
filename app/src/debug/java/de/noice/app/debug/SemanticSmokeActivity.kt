package de.noice.app.debug

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import androidx.room.Room
import de.noice.app.NoiceApplication
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.NoiceDatabase
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.SttModel
import de.noice.app.search.HybridSearchEngine
import de.noice.app.search.LocalEmbeddingGemma
import de.noice.app.search.LocalSemanticSearch
import de.noice.app.stt.NearRealtimeSttEngine
import kotlinx.coroutines.launch

/** Debug-only device validation with synthetic text and no user data. */
class SemanticSmokeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        preferences.edit().clear().putString("status", "running").apply()
        lifecycleScope.launch {
            val started = SystemClock.elapsedRealtime()
            runCatching {
                LocalEmbeddingGemma(this@SemanticSmokeActivity).use { engine ->
                    check(engine.isInstalled)
                    val german = scores(
                        engine,
                        "Brot für morgen einkaufen",
                        "Morgen muss ich beim Bäcker Brot kaufen.",
                        "Die Servermigration benötigt ein Datenbankbackup.",
                    )
                    val english = scores(
                        engine,
                        "prepare presentation for meeting",
                        "Create the slides before the team meeting.",
                        "The bicycle needs a new tire.",
                    )
                    check(german.first > german.second + MINIMUM_MARGIN)
                    check(english.first > english.second + MINIMUM_MARGIN)
                    val database = Room.inMemoryDatabaseBuilder(
                        this@SemanticSmokeActivity,
                        NoiceDatabase::class.java,
                    ).build()
                    try {
                        val entries = listOf(
                            syntheticEntry(
                                "bread",
                                "Einkauf",
                                "Morgen muss ich beim Bäcker Brot kaufen.",
                            ),
                            syntheticEntry(
                                "server",
                                "Migration",
                                "Die Servermigration benötigt ein Datenbankbackup.",
                            ),
                            syntheticEntry(
                                "holiday",
                                "Urlaub",
                                "Im Urlaub möchte ich am Meer schwimmen.",
                            ),
                        )
                        database.entryDao().upsertAll(entries)
                        LocalSemanticSearch(this@SemanticSmokeActivity, database).use { search ->
                            // No query token occurs in the relevant document:
                            // this must be a genuinely semantic, not lexical, hit.
                            val outcome = search.search("Backwaren besorgen", entries)
                            check(outcome.semanticRankingUsed)
                            check(outcome.indexedEntries == entries.size)
                            check(outcome.entryIds.firstOrNull() == "bread")
                            check(database.featureDao().allEmbeddings().size == entries.size)
                        }
                    } finally {
                        database.close()
                    }
                    val liveDatabase =
                        (application as NoiceApplication).database
                    val liveEntries = liveDatabase.entryDao().getAll()
                    LocalSemanticSearch(this@SemanticSmokeActivity, liveDatabase).use { search ->
                        val outcome = search.search("Notiz", liveEntries)
                        check(outcome.indexedEntries == liveEntries.size)
                        check(
                            liveDatabase.featureDao().allEmbeddings().size >=
                                liveEntries.count {
                                    it.title.isNotBlank() || it.transcript.isNotBlank()
                                },
                        )
                    }
                    NearRealtimeSttEngine(this@SemanticSmokeActivity, SttModel.PARAKEET)
                        .open(SpeechLanguage.GERMAN)
                        .close()
                    german to english
                }
            }.onSuccess { (german, english) ->
                preferences.edit()
                    .putString("status", "ok")
                    .putLong("durationMs", SystemClock.elapsedRealtime() - started)
                    .putFloat("germanRelevant", german.first.toFloat())
                    .putFloat("germanUnrelated", german.second.toFloat())
                    .putFloat("englishRelevant", english.first.toFloat())
                    .putFloat("englishUnrelated", english.second.toFloat())
                    .putString("hybridSearchStatus", "ok")
                    .putInt("indexedEntries", 3)
                    .putInt(
                        "liveIndexedEntries",
                        (application as NoiceApplication).database.featureDao()
                            .allEmbeddings().size,
                    )
                    .putString("parakeetStatus", "ok")
                    .apply()
            }.onFailure { error ->
                preferences.edit()
                    .putString("status", "error")
                    .putLong("durationMs", SystemClock.elapsedRealtime() - started)
                    .putString("error", "${error.javaClass.simpleName}: ${error.message}")
                    .apply()
            }
            finish()
        }
    }

    private suspend fun scores(
        engine: LocalEmbeddingGemma,
        query: String,
        relevant: String,
        unrelated: String,
    ): Pair<Double, Double> {
        val queryVector = engine.embed("task: search result | query: $query")
        val relevantVector = engine.embed("title: none | text: $relevant")
        val unrelatedVector = engine.embed("title: none | text: $unrelated")
        return checkNotNull(HybridSearchEngine.cosineSimilarity(queryVector, relevantVector)) to
            checkNotNull(HybridSearchEngine.cosineSimilarity(queryVector, unrelatedVector))
    }

    private fun syntheticEntry(id: String, title: String, transcript: String) = EntryEntity(
        id = id,
        title = title,
        transcript = transcript,
        rawTranscript = transcript,
        processingModel = "debug-synthetic",
        kind = EntryKind.NOTE,
        language = SpeechLanguage.GERMAN,
        audioPath = "",
        durationMs = 0,
    )

    private companion object {
        const val PREFERENCES = "semantic_smoke"
        const val MINIMUM_MARGIN = 0.20
    }
}
