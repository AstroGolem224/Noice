package de.noice.app.backup

import androidx.room.withTransaction
import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.VisibleSourceReferenceCleaner
import de.noice.app.data.EntryEmbeddingEntity
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.NoiceDatabase
import de.noice.app.data.WorkspaceEntity
import de.noice.app.data.NoteChatMessageEntity

class RoomBackupStore(
    private val database: NoiceDatabase,
) : BackupSnapshotSource, BackupRestoreStore, BackupMutationScope {
    private val entries = database.entryDao()
    private val features = database.featureDao()

    override suspend fun snapshot(): BackupPayload = database.withTransaction {
        // Bewusst NICHT enthalten: entry_revisions (Bearbeitungs-Historie,
        // P33). Die Historie ist ein flüchtiger lokaler Komfort-Verlauf –
        // sie würde das Backup mit bis zu Limits.MAX_REVISIONS_PER_ENTRY
        // Volltext-Kopien je Eintrag aufblähen und baut sich nach einem
        // Restore ohnehin wieder auf.
        BackupPayload(
            entries = entries.getAll().map { it.copy(audioPath = "") },
            derivedTexts = features.allDerivedTexts(),
            marks = features.allMarks(),
            workspaces = features.allWorkspaces(),
            nodes = features.allNodes(),
            edges = features.allEdges(),
            embeddings = features.allEmbeddings(),
            criterionWeights = features.allCriterionWeights(),
            cleanupActions = features.allCleanupActions(),
            cleanupSnapshots = features.allCleanupSnapshots().map { it.copy(audioPath = "") },
            noteChatMessages = features.allNoteChatMessages(),
        )
    }

    override suspend fun existingIds(): BackupIdSet {
        val value = snapshot()
        return BackupIdSet(
            entryIds = value.entries.mapTo(mutableSetOf()) { it.id },
            derivedTextIds = value.derivedTexts.mapTo(mutableSetOf()) { it.id },
            markIds = value.marks.mapTo(mutableSetOf()) { it.id },
            workspaceIds = value.workspaces.mapTo(mutableSetOf()) { it.id },
            nodeIds = value.nodes.mapTo(mutableSetOf()) { it.id },
            edgeIds = value.edges.mapTo(mutableSetOf()) { it.id },
            embeddingEntryIds = value.embeddings.mapTo(mutableSetOf()) { it.entryId },
            criterionWeightIds = value.criterionWeights.mapTo(mutableSetOf()) { it.id },
            cleanupActionIds = value.cleanupActions.mapTo(mutableSetOf()) { it.id },
            cleanupSnapshotIds = value.cleanupSnapshots.mapTo(mutableSetOf()) { "${it.actionId}\u001F${it.entryId}" },
            noteChatMessageIds = value.noteChatMessages.mapTo(mutableSetOf()) { it.id },
        )
    }

    override suspend fun <T> inTransaction(block: suspend BackupMutationScope.() -> T): T =
        database.withTransaction { block(this@RoomBackupStore) }

    override suspend fun clearAll() {
        features.deleteAllCleanupSnapshots()
        features.deleteAllCleanupActions()
        features.deleteAllCriterionWeights()
        features.deleteAllNoteChatMessages()
        features.deleteAllEmbeddings()
        features.deleteAllEdges()
        features.deleteAllNodes()
        features.deleteAllMarks()
        features.deleteAllDerivedTexts()
        features.deleteAllWorkspaces()
        entries.deleteAll()
    }

    override suspend fun upsertEntries(values: List<EntryEntity>) = entries.upsertAll(
        values.map { it.copy(audioPath = "") },
    )

    override suspend fun upsertDerivedTexts(values: List<DerivedTextEntity>) =
        features.upsertDerivedTexts(
            values.map {
                it.copy(content = VisibleSourceReferenceCleaner.clean(it.content))
            },
        )

    override suspend fun upsertMarks(values: List<EntryMarkEntity>) =
        features.upsertMarks(values)

    override suspend fun upsertWorkspaces(values: List<WorkspaceEntity>) =
        features.upsertWorkspaces(values)

    override suspend fun upsertNodes(values: List<IdeaNodeEntity>) =
        features.upsertNodes(values)

    override suspend fun upsertEdges(values: List<IdeaEdgeEntity>) =
        features.upsertEdges(values)

    override suspend fun upsertEmbeddings(values: List<EntryEmbeddingEntity>) =
        features.upsertEmbeddings(values)

    override suspend fun upsertCriterionWeights(values: List<de.noice.app.data.CriterionWeightEntity>) =
        features.upsertCriterionWeights(values)

    override suspend fun upsertCleanupActions(values: List<de.noice.app.data.CleanupActionEntity>) =
        features.upsertCleanupActions(values)

    override suspend fun upsertCleanupSnapshots(values: List<de.noice.app.data.CleanupSourceSnapshotEntity>) =
        features.upsertCleanupSnapshots(values.map { it.copy(audioPath = "") })

    override suspend fun upsertNoteChatMessages(values: List<NoteChatMessageEntity>) =
        features.upsertNoteChatMessages(values)
}
