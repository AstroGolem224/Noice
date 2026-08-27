package de.noice.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FeatureDao {
    @Query("SELECT * FROM entry_tags WHERE entryId = :entryId ORDER BY normalizedName")
    suspend fun tagsForEntry(entryId: String): List<EntryTagEntity>

    @Query("SELECT * FROM entry_tags")
    suspend fun allEntryTags(): List<EntryTagEntity>

    @Query("SELECT entryId || char(31) || normalizedName FROM entry_tags")
    suspend fun allEntryTagIds(): List<String>

    @Query("DELETE FROM entry_tags WHERE entryId = :entryId")
    suspend fun deleteTagsForEntry(entryId: String)

    @Query("DELETE FROM entry_tags")
    suspend fun deleteAllEntryTags()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertTags(values: List<EntryTagEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntryTags(values: List<EntryTagEntity>)

    @Query("SELECT * FROM note_chat_messages ORDER BY createdAt")
    fun observeAllNoteChatMessages(): Flow<List<NoteChatMessageEntity>>

    @Query("SELECT * FROM note_chat_messages ORDER BY createdAt")
    suspend fun allNoteChatMessages(): List<NoteChatMessageEntity>

    /*
     * Reine ID-Queries für RoomBackupStore.existingIds() (F5): Der
     * Restore-Abgleich darf nicht den kompletten Bestand inkl. Volltexte und
     * Embedding-Blobs materialisieren, nur um die IDs zu vergleichen. Jede
     * Query spiegelt exakt die Tabelle der zugehörigen all*()-Query aus
     * snapshot(), damit die ID-Menge identisch bleibt.
     */
    @Query("SELECT id FROM note_chat_messages")
    suspend fun allNoteChatMessageIds(): List<String>

    @Query("SELECT id FROM derived_texts")
    suspend fun allDerivedTextIds(): List<String>

    @Query("SELECT id FROM entry_marks")
    suspend fun allMarkIds(): List<String>

    @Query("SELECT id FROM workspaces")
    suspend fun allWorkspaceIds(): List<String>

    @Query("SELECT id FROM idea_nodes")
    suspend fun allNodeIds(): List<String>

    @Query("SELECT id FROM idea_edges")
    suspend fun allEdgeIds(): List<String>

    @Query("SELECT id FROM criterion_weights")
    suspend fun allCriterionWeightIds(): List<String>

    @Query("SELECT id FROM cleanup_actions")
    suspend fun allCleanupActionIds(): List<String>

    /**
     * Verbundschlüssel actionId + Unit-Separator + entryId, wie ihn BackupRestorePlanner aufbaut.
     * char(31) entspricht DerivedTextPersistencePolicy.SOURCE_SEPARATOR (U+001F); SQL kann die
     * Kotlin-Konstante nicht referenzieren.
     */
    @Query("SELECT actionId || char(31) || entryId FROM cleanup_source_snapshots")
    suspend fun allCleanupSnapshotIds(): List<String>

    @Query("SELECT entryId FROM entry_embeddings")
    suspend fun allEmbeddingEntryIds(): List<String>

    @Query("SELECT * FROM note_chat_messages WHERE entryId = :entryId ORDER BY createdAt")
    suspend fun noteChatMessages(entryId: String): List<NoteChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertNoteChatMessage(value: NoteChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNoteChatMessages(values: List<NoteChatMessageEntity>)

    @Query("DELETE FROM note_chat_messages WHERE entryId = :entryId")
    suspend fun deleteNoteChatMessages(entryId: String)

    @Query("SELECT * FROM derived_texts ORDER BY createdAt DESC")
    fun observeAllDerivedTexts(): Flow<List<DerivedTextEntity>>

    @Query("SELECT * FROM derived_texts")
    suspend fun allDerivedTexts(): List<DerivedTextEntity>

    @Query("SELECT * FROM entry_marks")
    suspend fun allMarks(): List<EntryMarkEntity>

    @Query("SELECT * FROM workspaces")
    suspend fun allWorkspaces(): List<WorkspaceEntity>

    @Query("SELECT * FROM idea_nodes")
    suspend fun allNodes(): List<IdeaNodeEntity>

    @Query("SELECT * FROM idea_edges")
    suspend fun allEdges(): List<IdeaEdgeEntity>

    @Query("SELECT * FROM criterion_weights")
    suspend fun allCriterionWeights(): List<CriterionWeightEntity>

    @Query("SELECT * FROM cleanup_actions")
    suspend fun allCleanupActions(): List<CleanupActionEntity>

    @Query("SELECT * FROM cleanup_source_snapshots")
    suspend fun allCleanupSnapshots(): List<CleanupSourceSnapshotEntity>

    @Query("SELECT * FROM entry_marks ORDER BY createdAt")
    fun observeAllMarks(): Flow<List<EntryMarkEntity>>

    @Query("SELECT * FROM derived_texts WHERE entryId = :entryId ORDER BY createdAt DESC")
    fun observeDerivedTexts(entryId: String): Flow<List<DerivedTextEntity>>

    @Query("SELECT * FROM derived_texts WHERE entryId = :entryId AND kind = :kind ORDER BY createdAt DESC LIMIT 1")
    suspend fun latestDerivedText(entryId: String, kind: String): DerivedTextEntity?

    @Query("SELECT * FROM derived_texts WHERE id = :id LIMIT 1")
    suspend fun derivedText(id: String): DerivedTextEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDerivedText(value: DerivedTextEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDerivedText(value: DerivedTextEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDerivedTexts(values: List<DerivedTextEntity>)

    @Query("DELETE FROM derived_texts WHERE id = :id")
    suspend fun deleteDerivedTextRecord(id: String)

    @Query("SELECT * FROM cleanup_actions WHERE essenceId = :essenceId")
    suspend fun cleanupActionsForEssence(essenceId: String): List<CleanupActionEntity>

    @Query("DELETE FROM cleanup_actions WHERE essenceId = :essenceId")
    suspend fun deleteCleanupActionsForEssence(essenceId: String)

    @Transaction
    suspend fun deleteDerivedText(id: String) {
        check(cleanupActionsForEssence(id).none { it.status == "ACTIVE" }) {
            "Undo the active cleanup action before deleting its ESSENCE."
        }
        deleteCleanupActionsForEssence(id)
        deleteDerivedTextRecord(id)
    }

    @Query("SELECT * FROM entry_marks WHERE entryId = :entryId ORDER BY startOffset")
    fun observeMarks(entryId: String): Flow<List<EntryMarkEntity>>

    @Query("SELECT * FROM entry_marks WHERE entryId = :entryId ORDER BY startOffset")
    suspend fun marks(entryId: String): List<EntryMarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMark(value: EntryMarkEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMarks(values: List<EntryMarkEntity>)

    @Query("DELETE FROM entry_marks WHERE id = :id")
    suspend fun deleteMark(id: String)

    @Query("SELECT * FROM workspaces ORDER BY updatedAt DESC")
    fun observeWorkspaces(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces WHERE id = :id LIMIT 1")
    suspend fun workspace(id: String): WorkspaceEntity?

    @Query("SELECT * FROM idea_nodes WHERE workspaceId = :workspaceId ORDER BY sortOrder")
    suspend fun nodes(workspaceId: String): List<IdeaNodeEntity>

    @Query("SELECT * FROM idea_edges WHERE workspaceId = :workspaceId")
    suspend fun edges(workspaceId: String): List<IdeaEdgeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspace(value: WorkspaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspaces(values: List<WorkspaceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNodes(values: List<IdeaNodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNode(value: IdeaNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEdges(values: List<IdeaEdgeEntity>)

    @Query("SELECT * FROM criterion_weights WHERE workspaceId = :workspaceId ORDER BY updatedAt")
    suspend fun criterionWeights(workspaceId: String): List<CriterionWeightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCriterionWeight(value: CriterionWeightEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCriterionWeights(values: List<CriterionWeightEntity>)

    @Query("DELETE FROM criterion_weights WHERE criterionNodeId = :criterionNodeId")
    suspend fun deleteCriterionWeight(criterionNodeId: String)

    @Query("SELECT * FROM cleanup_actions WHERE essenceId = :essenceId AND status = 'ACTIVE' ORDER BY createdAt DESC LIMIT 1")
    suspend fun activeCleanupAction(essenceId: String): CleanupActionEntity?

    @Query("SELECT * FROM cleanup_actions WHERE id = :id LIMIT 1")
    suspend fun cleanupAction(id: String): CleanupActionEntity?

    @Query("SELECT * FROM cleanup_source_snapshots WHERE actionId = :actionId")
    suspend fun cleanupSnapshots(actionId: String): List<CleanupSourceSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCleanupAction(value: CleanupActionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCleanupActions(values: List<CleanupActionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCleanupSnapshots(values: List<CleanupSourceSnapshotEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertNewNodes(values: List<IdeaNodeEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertNewEdges(values: List<IdeaEdgeEntity>)

    @Transaction
    suspend fun saveWorkspace(
        workspace: WorkspaceEntity,
        nodes: List<IdeaNodeEntity>,
        edges: List<IdeaEdgeEntity>,
    ) {
        upsertWorkspace(workspace)
        upsertNodes(nodes)
        upsertEdges(edges)
    }

    @Transaction
    suspend fun appendWorkspaceExpansion(
        workspace: WorkspaceEntity,
        nodes: List<IdeaNodeEntity>,
        edges: List<IdeaEdgeEntity>,
    ) {
        insertNewNodes(nodes)
        insertNewEdges(edges)
        upsertWorkspace(workspace)
    }

    @Query("DELETE FROM workspaces WHERE id = :id")
    suspend fun deleteWorkspace(id: String)

    @Query("SELECT * FROM entry_embeddings")
    suspend fun allEmbeddings(): List<EntryEmbeddingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmbedding(value: EntryEmbeddingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmbeddings(values: List<EntryEmbeddingEntity>)

    @Query("DELETE FROM entry_embeddings WHERE entryId = :entryId")
    suspend fun deleteEmbedding(entryId: String)

    @Query("DELETE FROM entry_embeddings")
    suspend fun deleteAllEmbeddings()

    @Query("DELETE FROM idea_edges")
    suspend fun deleteAllEdges()

    @Query("DELETE FROM idea_nodes")
    suspend fun deleteAllNodes()

    @Query("DELETE FROM entry_marks")
    suspend fun deleteAllMarks()

    @Query("DELETE FROM derived_texts")
    suspend fun deleteAllDerivedTexts()

    @Query("DELETE FROM workspaces")
    suspend fun deleteAllWorkspaces()

    @Query("DELETE FROM cleanup_source_snapshots")
    suspend fun deleteAllCleanupSnapshots()

    @Query("DELETE FROM cleanup_actions")
    suspend fun deleteAllCleanupActions()

    @Query("DELETE FROM criterion_weights")
    suspend fun deleteAllCriterionWeights()

    @Query("DELETE FROM note_chat_messages")
    suspend fun deleteAllNoteChatMessages()
}
