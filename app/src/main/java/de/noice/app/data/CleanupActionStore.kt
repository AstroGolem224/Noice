package de.noice.app.data

import androidx.room.withTransaction
import de.noice.app.time.AppClock
import java.util.UUID

enum class CleanupActionType { KEEP, MERGE, ARCHIVE }

/**
 * Applies only explicit user confirmations. It never creates AI text and never
 * deletes a source. MERGE means "keep the separate ESSENCE and archive sources".
 */
class CleanupActionStore(
    private val database: NoiceDatabase,
    private val clock: AppClock = AppClock.SYSTEM,
) {
    suspend fun apply(essence: DerivedTextEntity, type: CleanupActionType): CleanupActionEntity =
        database.withTransaction {
            require(essence.kind == "ESSENCE") { "Cleanup actions require an ESSENCE." }
            require(database.featureDao().activeCleanupAction(essence.id) == null) {
                "Undo the active cleanup action first."
            }
            val sourceIds = essence.sourceEntryIds
                .split(DerivedTextPersistencePolicy.SOURCE_SEPARATOR)
                .filter(String::isNotBlank)
                .distinct()
            require(sourceIds.isNotEmpty()) { "The ESSENCE has no source entries." }
            val sources = sourceIds.map { id ->
                database.entryDao().getById(id) ?: error("Source $id no longer exists.")
            }
            val action = CleanupActionEntity(
                id = UUID.randomUUID().toString(),
                essenceId = essence.id,
                actionType = type.name,
            )
            database.featureDao().upsertCleanupAction(action)
            database.featureDao().upsertCleanupSnapshots(sources.map { it.snapshot(action.id) })
            if (type != CleanupActionType.KEEP) {
                val archivedAt = clock.nowMillis()
                sources.forEach { source ->
                    database.entryDao().update(
                        source.copy(archivedAt = archivedAt, updatedAt = archivedAt),
                    )
                }
            }
            action
        }

    suspend fun undo(essenceId: String): Boolean = database.withTransaction {
        val dao = database.featureDao()
        val action = dao.activeCleanupAction(essenceId) ?: return@withTransaction false
        val snapshots = dao.cleanupSnapshots(action.id)
        check(snapshots.isNotEmpty() || action.actionType == CleanupActionType.KEEP.name) {
            "Undo snapshot is missing."
        }
        snapshots.forEach { snapshot ->
            val current = database.entryDao().getById(snapshot.entryId)
            database.entryDao().update(snapshot.restore(current))
        }
        dao.upsertCleanupAction(
            action.copy(status = "UNDONE", undoneAt = clock.nowMillis()),
        )
        true
    }

    private fun EntryEntity.snapshot(actionId: String) = CleanupSourceSnapshotEntity(
        actionId = actionId,
        entryId = id,
        title = title,
        transcript = transcript,
        rawTranscript = rawTranscript,
        processingModel = processingModel,
        kind = kind,
        taskState = taskState,
        language = language,
        audioPath = audioPath,
        durationMs = durationMs,
        createdAt = createdAt,
        updatedAt = updatedAt,
        archivedAt = archivedAt,
        pinnedAt = pinnedAt,
        taskPriority = taskPriority,
        dueDate = dueDate,
    )

    private fun CleanupSourceSnapshotEntity.restore(current: EntryEntity?) = EntryEntity(
        id = entryId,
        title = title,
        transcript = transcript,
        rawTranscript = rawTranscript,
        processingModel = processingModel,
        kind = kind,
        taskState = taskState,
        language = language,
        audioPath = audioPath,
        durationMs = durationMs,
        createdAt = createdAt,
        updatedAt = updatedAt,
        archivedAt = archivedAt,
        pinnedAt = if (taskPriority == null) current?.pinnedAt else pinnedAt,
        taskPriority = if (taskPriority == null) current?.taskPriority ?: 0 else taskPriority,
        dueDate = if (taskPriority == null) current?.dueDate else dueDate,
    )
}
