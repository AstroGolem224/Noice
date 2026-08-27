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
import de.noice.app.data.EntryTagEntity
import de.noice.app.data.EntryRevisionEntity
import de.noice.app.Limits

class RoomBackupStore(
    private val database: NoiceDatabase,
) : BackupSnapshotSource, BackupRestoreStore, BackupMutationScope {
    private val entries = database.entryDao()
    private val features = database.featureDao()
    private val revisions = database.entryRevisionDao()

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
            entryTags = features.allEntryTags(),
        )
    }

    override suspend fun existingIds(): BackupIdSet = database.withTransaction {
        // Nur IDs lesen (F5): snapshot() würde hier alle Einträge inkl.
        // Volltexte und sämtliche Embedding-Blobs materialisieren, nur um
        // danach alles außer den IDs wegzuwerfen. Die Queries spiegeln exakt
        // die Tabellen aus snapshot(); die Transaktion garantiert denselben
        // konsistenten Lesestand wie dort.
        BackupIdSet(
            entryIds = entries.allIds().toMutableSet(),
            derivedTextIds = features.allDerivedTextIds().toMutableSet(),
            markIds = features.allMarkIds().toMutableSet(),
            workspaceIds = features.allWorkspaceIds().toMutableSet(),
            nodeIds = features.allNodeIds().toMutableSet(),
            edgeIds = features.allEdgeIds().toMutableSet(),
            embeddingEntryIds = features.allEmbeddingEntryIds().toMutableSet(),
            criterionWeightIds = features.allCriterionWeightIds().toMutableSet(),
            cleanupActionIds = features.allCleanupActionIds().toMutableSet(),
            cleanupSnapshotIds = features.allCleanupSnapshotIds().toMutableSet(),
            noteChatMessageIds = features.allNoteChatMessageIds().toMutableSet(),
            entryTagIds = features.allEntryTagIds().toMutableSet(),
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
        features.deleteAllEntryTags()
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

    /**
     * MERGE must never use REPLACE for a colliding entry: REPLACE deletes the
     * parent row and cascades local revisions. Existing rows are updated in
     * place after a bounded revision snapshot; only verified-new IDs insert.
     */
    override suspend fun mergeEntries(values: List<EntryEntity>, tags: List<EntryTagEntity>) {
        val tagsByEntry = tags.groupBy { it.entryId }
        val newEntries = mutableListOf<EntryEntity>()
        values.forEach { incoming ->
            val current = entries.getById(incoming.id)
            if (current == null) {
                newEntries += incoming.copy(audioPath = "")
            } else {
                if (current.title != incoming.title || current.transcript != incoming.transcript) {
                    revisions.insert(
                        EntryRevisionEntity(
                            entryId = current.id,
                            title = current.title,
                            transcript = current.transcript,
                            editedAt = System.currentTimeMillis(),
                        ),
                    )
                    revisions.pruneToNewest(current.id, Limits.MAX_REVISIONS_PER_ENTRY)
                }
                entries.update(incoming.copy(audioPath = ""))
            }
        }
        if (newEntries.isNotEmpty()) entries.insertAll(newEntries)
        // A backup is authoritative for the tag-set of every entry it carries.
        values.forEach { entry ->
            features.deleteTagsForEntry(entry.id)
            tagsByEntry[entry.id]?.let { entryTags ->
                if (entryTags.isNotEmpty()) features.insertTags(entryTags)
            }
        }
    }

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

    override suspend fun upsertEntryTags(values: List<de.noice.app.data.EntryTagEntity>) =
        features.upsertEntryTags(values)
}
