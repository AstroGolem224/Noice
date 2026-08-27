package de.noice.app.data

import androidx.room.withTransaction
import de.noice.app.time.AppClock
import java.time.LocalDate
import java.util.Locale

class EntryFeatureRepository(
    private val database: NoiceDatabase,
    private val clock: AppClock = AppClock.SYSTEM,
) {
    private val entries = database.entryDao()
    private val features = database.featureDao()

    suspend fun togglePinned(entry: EntryEntity) {
        val pinnedAt = entry.pinnedAt?.let { null } ?: clock.nowMillis()
        entries.update(entry.copy(pinnedAt = pinnedAt, updatedAt = clock.nowMillis()))
    }

    suspend fun setTags(entry: EntryEntity, labels: Collection<String>) = database.withTransaction {
        val current = entries.getById(entry.id) ?: return@withTransaction
        val normalized = normalizeTags(labels)
        features.deleteTagsForEntry(entry.id)
        if (normalized.isNotEmpty()) {
            features.insertTags(normalized.map { EntryTagEntity(entry.id, it) })
        }
        entries.update(current.copy(updatedAt = clock.nowMillis()))
    }

    suspend fun updateTaskMeta(entry: EntryEntity, priority: Int, dueDate: String?) {
        require(priority in MIN_TASK_PRIORITY..MAX_TASK_PRIORITY) { "task priority must be between 0 and 2" }
        dueDate?.let(LocalDate::parse)
        database.withTransaction {
            val current = entries.getById(entry.id) ?: return@withTransaction
            entries.update(current.copy(taskPriority = priority, dueDate = dueDate, updatedAt = clock.nowMillis()))
        }
    }

    suspend fun restoreArchived(entryId: String): Boolean = database.withTransaction {
        if (isLockedByActiveCleanup(entryId)) return@withTransaction false
        val current = entries.getById(entryId) ?: return@withTransaction false
        if (current.archivedAt == null) return@withTransaction false
        entries.update(current.copy(archivedAt = null, updatedAt = clock.nowMillis()))
        true
    }

    suspend fun archiveEntries(entryIds: Collection<String>): Int = database.withTransaction {
        val now = clock.nowMillis()
        entryIds.distinct().count { id ->
            val current = entries.getById(id)
            if (current == null || current.archivedAt != null || isLockedByActiveCleanup(id)) false else {
                entries.update(current.copy(archivedAt = now, updatedAt = now))
                true
            }
        }
    }

    private suspend fun isLockedByActiveCleanup(entryId: String): Boolean =
        features.allCleanupActions()
            .asSequence()
            .filter { it.status == "ACTIVE" }
            .any { action -> features.cleanupSnapshots(action.id).any { it.entryId == entryId } }

    private companion object {
        const val MIN_TASK_PRIORITY = 0
        const val MAX_TASK_PRIORITY = 2
    }
}

internal fun normalizeTags(labels: Collection<String>): List<String> =
    labels.map { it.trim().lowercase(Locale.ROOT) }
        .filter { it.isNotBlank() }
        .map { it.take(MAX_TAG_LENGTH) }
        .distinct()

private const val MAX_TAG_LENGTH = 64
