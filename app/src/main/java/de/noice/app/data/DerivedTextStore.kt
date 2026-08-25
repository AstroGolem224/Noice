package de.noice.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

object DerivedTextPersistencePolicy {
    // Einzige Quelle für den Quell-ID-Separator (U+001F); alle Pakete nutzen diese Konstante.
    const val SOURCE_SEPARATOR = "\u001F"
    private val SHA256 = Regex("[0-9a-f]{64}")
    private val KINDS = setOf("SUMMARY", "SUGGESTIONS", "ESSENCE")

    fun sourceIds(value: DerivedTextEntity): List<String> {
        val ids = value.sourceEntryIds.split(SOURCE_SEPARATOR).filter(String::isNotBlank)
        require(ids.isNotEmpty()) { "Derived text must reference at least one source." }
        require(ids.distinct().size == ids.size) { "Derived text contains duplicate sources." }
        require(value.entryId in ids) { "The owning entry must be one of the sources." }
        return ids
    }

    fun validate(value: DerivedTextEntity): List<String> {
        require(value.id.isNotBlank() && value.entryId.isNotBlank())
        require(value.kind in KINDS) { "Unsupported derived-text kind ${value.kind}." }
        require(value.content.isNotBlank()) { "Derived text must not be blank." }
        require(SHA256.matches(value.sourceHash)) { "Invalid source hash." }
        require(SHA256.matches(value.modelHash)) { "Invalid model hash." }
        require(value.runtimeVersion.isNotBlank() && value.promptVersion.isNotBlank())
        require(value.createdAt >= 0)
        return sourceIds(value)
    }

    fun encodeSourceIds(ids: List<String>): String {
        require(ids.isNotEmpty())
        require(ids.none { it.isBlank() || SOURCE_SEPARATOR in it })
        require(ids.distinct().size == ids.size)
        return ids.joinToString(SOURCE_SEPARATOR)
    }
}

/**
 * Persistence boundary used after model generation. Once entered it completes
 * independently of a UI coroutine being cancelled, validates every source in
 * the same Room transaction and confirms the exact row by reading it back.
 */
class RoomDerivedTextStore(private val database: NoiceDatabase) {
    suspend fun persist(value: DerivedTextEntity): DerivedTextEntity =
        withContext(NonCancellable) {
            database.withTransaction {
                val sourceIds = DerivedTextPersistencePolicy.validate(value)
                sourceIds.forEach { sourceId ->
                    check(database.entryDao().getById(sourceId) != null) {
                        "Source $sourceId no longer exists."
                    }
                }
                database.featureDao().insertDerivedText(value)
                check(database.featureDao().derivedText(value.id) == value) {
                    "Derived text could not be verified after insertion."
                }
                value
            }
        }
}
