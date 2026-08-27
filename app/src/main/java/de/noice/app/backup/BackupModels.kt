package de.noice.app.backup

import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.EntryEmbeddingEntity
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.WorkspaceEntity
import de.noice.app.data.CriterionWeightEntity
import de.noice.app.data.CleanupActionEntity
import de.noice.app.data.CleanupSourceSnapshotEntity
import de.noice.app.data.NoteChatMessageEntity
import de.noice.app.data.EntryTagEntity

const val NOICE_BACKUP_FORMAT_VERSION = 4

data class BackupPayload(
    val entries: List<EntryEntity> = emptyList(),
    val derivedTexts: List<DerivedTextEntity> = emptyList(),
    val marks: List<EntryMarkEntity> = emptyList(),
    val workspaces: List<WorkspaceEntity> = emptyList(),
    val nodes: List<IdeaNodeEntity> = emptyList(),
    val edges: List<IdeaEdgeEntity> = emptyList(),
    val embeddings: List<EntryEmbeddingEntity> = emptyList(),
    val criterionWeights: List<CriterionWeightEntity> = emptyList(),
    val cleanupActions: List<CleanupActionEntity> = emptyList(),
    val cleanupSnapshots: List<CleanupSourceSnapshotEntity> = emptyList(),
    val noteChatMessages: List<NoteChatMessageEntity> = emptyList(),
    val entryTags: List<EntryTagEntity> = emptyList(),
)

data class BackupFileRecord(
    val path: String,
    val size: Long,
    val sha256: String,
)

data class BackupManifest(
    val formatVersion: Int,
    val appVersion: String,
    val createdAt: Long,
    val files: List<BackupFileRecord>,
    val counts: BackupCounts,
)

data class BackupCounts(
    val entries: Int,
    val derivedTexts: Int,
    val marks: Int,
    val workspaces: Int,
    val nodes: Int,
    val edges: Int,
    val embeddings: Int,
    val criterionWeights: Int,
    val cleanupActions: Int,
    val cleanupSnapshots: Int,
    val noteChatMessages: Int = 0,
    val entryTags: Int = 0,
) {
    val totalRecords: Int
        get() = entries + derivedTexts + marks + workspaces + nodes + edges + embeddings +
            criterionWeights + cleanupActions + cleanupSnapshots + noteChatMessages + entryTags
}

data class BackupIdSet(
    val entryIds: Set<String> = emptySet(),
    val derivedTextIds: Set<String> = emptySet(),
    val markIds: Set<String> = emptySet(),
    val workspaceIds: Set<String> = emptySet(),
    val nodeIds: Set<String> = emptySet(),
    val edgeIds: Set<String> = emptySet(),
    val embeddingEntryIds: Set<String> = emptySet(),
    val criterionWeightIds: Set<String> = emptySet(),
    val cleanupActionIds: Set<String> = emptySet(),
    val cleanupSnapshotIds: Set<String> = emptySet(),
    val noteChatMessageIds: Set<String> = emptySet(),
    val entryTagIds: Set<String> = emptySet(),
)

enum class RestoreMode {
    REPLACE,
    MERGE,
}

data class RestoreConflicts(
    val entries: Int,
    val derivedTexts: Int,
    val marks: Int,
    val workspaces: Int,
    val nodes: Int,
    val edges: Int,
    val embeddings: Int,
    val criterionWeights: Int,
    val cleanupActions: Int,
    val cleanupSnapshots: Int,
    val noteChatMessages: Int = 0,
    val entryTags: Int = 0,
) {
    val total: Int
        get() = entries + derivedTexts + marks + workspaces + nodes + edges + embeddings +
            criterionWeights + cleanupActions + cleanupSnapshots + noteChatMessages + entryTags
}

data class RestorePreview(
    val formatVersion: Int,
    val appVersion: String,
    val createdAt: Long,
    val archiveBytes: Long,
    val counts: BackupCounts,
    val entryKinds: Map<String, Int>,
    val conflicts: RestoreConflicts,
    val mode: RestoreMode,
)

class ValidatedBackup internal constructor(
    val manifest: BackupManifest,
    val payload: BackupPayload,
    val archiveBytes: Long,
)

data class RestoreResult(
    val mode: RestoreMode,
    val restored: BackupCounts,
    val replacedConflicts: Int,
)

class BackupValidationException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

interface BackupSnapshotSource {
    suspend fun snapshot(): BackupPayload
}

/**
 * The Room adapter implements this with RoomDatabase.withTransaction. The core
 * never mutates data until the complete archive has passed validation.
 */
interface BackupRestoreStore {
    suspend fun existingIds(): BackupIdSet

    suspend fun <T> inTransaction(block: suspend BackupMutationScope.() -> T): T
}

interface BackupMutationScope {
    /** Read in the same transaction as restore, so preview and write share one state. */
    suspend fun existingIds(): BackupIdSet = BackupIdSet()

    suspend fun clearAll()

    suspend fun upsertEntries(values: List<EntryEntity>)
    suspend fun mergeEntries(values: List<EntryEntity>, tags: List<EntryTagEntity>) {
        upsertEntries(values)
        upsertEntryTags(tags)
    }
    suspend fun upsertDerivedTexts(values: List<DerivedTextEntity>)
    suspend fun upsertMarks(values: List<EntryMarkEntity>)
    suspend fun upsertWorkspaces(values: List<WorkspaceEntity>)
    suspend fun upsertNodes(values: List<IdeaNodeEntity>)
    suspend fun upsertEdges(values: List<IdeaEdgeEntity>)
    suspend fun upsertEmbeddings(values: List<EntryEmbeddingEntity>)
    suspend fun upsertCriterionWeights(values: List<CriterionWeightEntity>)
    suspend fun upsertCleanupActions(values: List<CleanupActionEntity>)
    suspend fun upsertCleanupSnapshots(values: List<CleanupSourceSnapshotEntity>)
    suspend fun upsertNoteChatMessages(values: List<NoteChatMessageEntity>)
    suspend fun upsertEntryTags(values: List<EntryTagEntity>)
}

internal fun BackupPayload.counts() = BackupCounts(
    entries = entries.size,
    derivedTexts = derivedTexts.size,
    marks = marks.size,
    workspaces = workspaces.size,
    nodes = nodes.size,
    edges = edges.size,
    embeddings = embeddings.size,
    criterionWeights = criterionWeights.size,
    cleanupActions = cleanupActions.size,
    cleanupSnapshots = cleanupSnapshots.size,
    noteChatMessages = noteChatMessages.size,
    entryTags = entryTags.size,
)
