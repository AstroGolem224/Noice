package de.noice.app.data

import androidx.room.withTransaction
import de.noice.app.Limits
import de.noice.app.text.TextMarkAnchor
import de.noice.app.text.TextMarkAnchors
import de.noice.app.time.AppClock

/**
 * Bündelt Entry-Schreibzugriffe, die über die reine DAO-Ebene hinausgehen.
 *
 * Insbesondere die Neuverankerung von Text-Marks nach Bearbeitungen lebt
 * hier genau einmal – zuvor war sie in `MainViewModel.updateEntry` und
 * `NoiceSyncProvider.updateEntry` doppelt implementiert.
 */
/** Eingehende Änderung des Desktop-SyncProviders; `null` = Feld unverändert. */
data class SyncUpdate(
    val id: String,
    val title: String?,
    val transcript: String?,
    val kind: String?,
    val taskState: String?,
    val updatedAt: Long,
)

class EntryRepository(
    private val database: NoiceDatabase,
    private val clock: AppClock = AppClock.SYSTEM,
) {
    private val entryDao = database.entryDao()
    private val featureDao = database.featureDao()

    fun observeAll() = entryDao.observeAll()

    suspend fun getAll(): List<EntryEntity> = entryDao.getAll()

    suspend fun getById(id: String): EntryEntity? = entryDao.getById(id)

    suspend fun insert(entry: EntryEntity) = entryDao.insert(entry)

    /** Creates a local text note without entering the audio capture flow. */
    suspend fun createTextNote(title: String, text: String, language: SpeechLanguage) {
        val transcript = text.trim()
        require(transcript.isNotBlank()) { "A text note needs content." }
        val now = clock.nowMillis()
        entryDao.insert(
            EntryEntity(
                title = title.ifBlank { de.noice.app.text.TitleSuggester.suggest(transcript, language) },
                transcript = transcript,
                rawTranscript = transcript,
                processingModel = "Manual",
                kind = EntryKind.NOTE,
                language = language,
                audioPath = "",
                durationMs = 0L,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun setKind(entry: EntryEntity, kind: EntryKind) {
        entryDao.update(entry.copy(kind = kind, updatedAt = clock.nowMillis()))
    }

    suspend fun toggleTaskState(entry: EntryEntity) {
        val next = if (entry.taskState == TaskState.OPEN) TaskState.DONE else TaskState.OPEN
        entryDao.update(entry.copy(taskState = next, updatedAt = clock.nowMillis()))
    }

    /**
     * Lokale Bearbeitung: verankert alle Marks am neuen Text neu und
     * schreibt Entry und Marks in einer Transaktion.
     *
     * Ändert sich Titel oder Transkript, wird zuvor der BISHERIGE Stand
     * als Revision in `entry_revisions` gesichert (Ringpuffer:
     * [Limits.MAX_REVISIONS_PER_ENTRY] je Eintrag, P33). Nur hier – nicht
     * in [applySyncUpdate]: Die Historie soll lokale manuelle Edits
     * abbilden; Sync-Schreibzugriffe replizieren ohnehin denselben
     * Bestand und würden den Ringpuffer mit Fremdständen fluten.
     */
    /**
     * Schreibzugriff des Desktop-SyncProviders. Liefert "updated",
     * "stale" oder "missing". Marks und Entry werden transaktional
     * geschrieben, eingehende Texte auf [Limits.SYNC_MAX_TEXT_LENGTH]
     * begrenzt. Schreibt bewusst KEINE Revision – die Historie bildet
     * nur lokale manuelle Edits ab (siehe [updateEntry]).
     */
    suspend fun applySyncUpdate(update: SyncUpdate): String = database.withTransaction {
        val current = entryDao.getById(update.id) ?: return@withTransaction "missing"
        if (update.updatedAt < current.updatedAt) return@withTransaction "stale"
        val nextTranscript = (update.transcript ?: current.transcript)
            .take(Limits.SYNC_MAX_TEXT_LENGTH)
        reanchorMarks(current.id, nextTranscript)
        entryDao.update(
            current.copy(
                title = (update.title ?: current.title).take(Limits.SYNC_MAX_TEXT_LENGTH),
                transcript = nextTranscript,
                // Tolerantes Parsen: unbekannte Enum-Werte (z. B. von einer
                // neueren Desktop-Version) fallen auf den bisherigen Wert
                // zurück, statt das komplette Update fehlschlagen zu lassen.
                kind = update.kind
                    ?.takeIf(String::isNotBlank)
                    ?.let { runCatching { EntryKind.valueOf(it) }.getOrNull() } ?: current.kind,
                taskState = update.taskState
                    ?.takeIf(String::isNotBlank)
                    ?.let { runCatching { TaskState.valueOf(it) }.getOrNull() } ?: current.taskState,
                updatedAt = update.updatedAt,
            ),
        )
        "updated"
    }

    private suspend fun reanchorMarks(entryId: String, newText: String) {
        featureDao.marks(entryId).forEach { mark ->
            val resolved = TextMarkAnchors.resolve(
                newText,
                TextMarkAnchor(
                    startOffset = mark.startOffset,
                    endOffset = mark.endOffset,
                    selectedText = mark.selectedText,
                    prefix = mark.prefixAnchor,
                    suffix = mark.suffixAnchor,
                    sourceHash = mark.sourceHash,
                ),
            )
            featureDao.upsertMark(
                mark.copy(
                    startOffset = resolved.startOffset,
                    endOffset = resolved.endOffset,
                    status = resolved.status.name,
                    sourceHash = TextMarkAnchors.sha256(newText),
                ),
            )
        }
    }

}
