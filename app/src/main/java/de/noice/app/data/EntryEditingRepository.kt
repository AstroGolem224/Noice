package de.noice.app.data

import androidx.room.withTransaction
import de.noice.app.Limits
import de.noice.app.text.TextMarkAnchor
import de.noice.app.text.TextMarkAnchors
import de.noice.app.time.AppClock
import java.time.LocalDate

class EntryEditingRepository(
    private val database: NoiceDatabase,
    private val clock: AppClock = AppClock.SYSTEM,
) {
    private val entries = database.entryDao()
    private val features = database.featureDao()
    private val revisions = database.entryRevisionDao()

    suspend fun updateTaskEntry(
        entryId: String,
        title: String,
        transcript: String,
        priority: Int,
        dueDate: String?,
    ) {
        require(priority in 0..2) { "task priority must be between 0 and 2" }
        dueDate?.let(LocalDate::parse)
        database.withTransaction {
            val current = entries.getById(entryId) ?: return@withTransaction
            updateInTransaction(current, title, transcript, priority, dueDate)
        }
    }

    suspend fun updateEntry(entry: EntryEntity, title: String, transcript: String) = database.withTransaction {
        val current = entries.getById(entry.id) ?: return@withTransaction
        updateInTransaction(current, title, transcript, current.taskPriority, current.dueDate)
    }

    suspend fun restoreRevision(entryId: String, revisionId: String): Boolean = database.withTransaction {
        check(!isLockedByActiveCleanup(entryId)) {
            "Undo the active cleanup action before restoring a revision."
        }
        val current = entries.getById(entryId) ?: return@withTransaction false
        val revision = revisions.revisionsFor(entryId).firstOrNull { it.id == revisionId }
            ?: return@withTransaction false
        revisions.insert(
            EntryRevisionEntity(
                entryId = current.id,
                title = current.title,
                transcript = current.transcript,
                editedAt = clock.nowMillis(),
            ),
        )
        revisions.pruneToNewest(current.id, Limits.MAX_REVISIONS_PER_ENTRY)
        reanchorMarks(current.id, revision.transcript)
        entries.update(
            current.copy(
                title = revision.title,
                transcript = revision.transcript,
                updatedAt = clock.nowMillis(),
            ),
        )
        true
    }

    suspend fun revisionsFor(entryId: String): List<EntryRevisionEntity> = revisions.revisionsFor(entryId)

    private suspend fun updateInTransaction(
        current: EntryEntity,
        title: String,
        transcript: String,
        priority: Int,
        dueDate: String?,
    ) {
        val normalizedTranscript = transcript.trim()
        val nextTitle = title.ifBlank {
            de.noice.app.text.TitleSuggester.suggest(normalizedTranscript, current.language)
        }
        if (nextTitle != current.title || normalizedTranscript != current.transcript) {
            revisions.insert(
                EntryRevisionEntity(
                    entryId = current.id,
                    title = current.title,
                    transcript = current.transcript,
                    editedAt = clock.nowMillis(),
                ),
            )
            revisions.pruneToNewest(current.id, Limits.MAX_REVISIONS_PER_ENTRY)
        }
        reanchorMarks(current.id, normalizedTranscript)
        entries.update(
            current.copy(
                title = nextTitle,
                transcript = normalizedTranscript,
                taskPriority = priority,
                dueDate = dueDate,
                updatedAt = clock.nowMillis(),
            ),
        )
    }

    private suspend fun reanchorMarks(entryId: String, newText: String) {
        features.marks(entryId).forEach { mark ->
            val resolved = TextMarkAnchors.resolve(
                newText,
                TextMarkAnchor(
                    mark.startOffset,
                    mark.endOffset,
                    mark.selectedText,
                    mark.prefixAnchor,
                    mark.suffixAnchor,
                    mark.sourceHash,
                ),
            )
            features.upsertMark(
                mark.copy(
                    startOffset = resolved.startOffset,
                    endOffset = resolved.endOffset,
                    status = resolved.status.name,
                    sourceHash = TextMarkAnchors.sha256(newText),
                ),
            )
        }
    }

    private suspend fun isLockedByActiveCleanup(entryId: String): Boolean =
        features.allCleanupActions().asSequence().filter { it.status == "ACTIVE" }
            .any { action -> features.cleanupSnapshots(action.id).any { it.entryId == entryId } }
}
