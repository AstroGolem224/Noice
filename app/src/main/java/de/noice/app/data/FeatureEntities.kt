package de.noice.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.UUID

/** A normalized, local label. Its composite key prevents duplicate tags per entry. */
@Entity(
    tableName = "entry_tags",
    primaryKeys = ["entryId", "normalizedName"],
    foreignKeys = [
        ForeignKey(
            entity = EntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("normalizedName")],
)
data class EntryTagEntity(
    val entryId: String,
    val normalizedName: String,
)

@Entity(
    tableName = "derived_texts",
    foreignKeys = [
        ForeignKey(
            entity = EntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("entryId"), Index("kind")],
)
data class DerivedTextEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val entryId: String,
    val kind: String,
    val content: String,
    val sourceEntryIds: String,
    val sourceHash: String,
    val modelHash: String,
    val runtimeVersion: String,
    val promptVersion: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "note_chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = EntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("entryId"), Index("createdAt")],
)
data class NoteChatMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val entryId: String,
    val role: String,
    val content: String,
    val backend: String,
    val provider: String,
    val model: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "entry_marks",
    foreignKeys = [
        ForeignKey(
            entity = EntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("entryId")],
)
data class EntryMarkEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val entryId: String,
    val startOffset: Int,
    val endOffset: Int,
    val selectedText: String,
    val prefixAnchor: String,
    val suffixAnchor: String,
    val sourceHash: String,
    val status: String = "ACTIVE",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val kind: String,
    val sourceEntryIds: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "idea_nodes",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workspaceId")],
)
data class IdeaNodeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val workspaceId: String,
    val type: String,
    val content: String,
    val sourceEntryIds: String,
    val generated: Boolean,
    val accepted: Boolean = true,
    val sortOrder: Int,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "idea_edges",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workspaceId"), Index("fromNodeId"), Index("toNodeId")],
)
data class IdeaEdgeEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val workspaceId: String,
    val fromNodeId: String,
    val toNodeId: String,
    val type: String,
)

@Entity(
    tableName = "entry_embeddings",
    foreignKeys = [
        ForeignKey(
            entity = EntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class EntryEmbeddingEntity(
    @PrimaryKey val entryId: String,
    val modelId: String,
    val dimension: Int,
    val sourceHash: String,
    val sourceUpdatedAt: Long,
    val vector: ByteArray,
)

/**
 * A user-entered importance weight for a decision criterion. It is deliberately
 * stored as presentation data only: no query or service turns it into a ranking.
 */
@Entity(
    tableName = "criterion_weights",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = IdeaNodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["criterionNodeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("workspaceId"), Index(value = ["criterionNodeId"], unique = true)],
)
data class CriterionWeightEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val workspaceId: String,
    val criterionNodeId: String,
    val weight: Int,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "cleanup_actions",
    indices = [Index("essenceId"), Index("createdAt")],
)
data class CleanupActionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val essenceId: String,
    val actionType: String,
    val status: String = "ACTIVE",
    val createdAt: Long = System.currentTimeMillis(),
    val undoneAt: Long? = null,
)

/**
 * Immutable pre-action state. Undo restores every mutable/content-bearing entry
 * field from here, so later edits cannot make an archive action destructive.
 */
@Entity(
    tableName = "cleanup_source_snapshots",
    primaryKeys = ["actionId", "entryId"],
    foreignKeys = [
        ForeignKey(
            entity = CleanupActionEntity::class,
            parentColumns = ["id"],
            childColumns = ["actionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("actionId"), Index("entryId")],
)
data class CleanupSourceSnapshotEntity(
    val actionId: String,
    val entryId: String,
    val title: String,
    val transcript: String,
    val rawTranscript: String,
    val processingModel: String,
    val kind: EntryKind,
    val taskState: TaskState,
    val language: SpeechLanguage,
    val audioPath: String,
    val durationMs: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val archivedAt: Long?,
    @ColumnInfo(defaultValue = "NULL")
    val pinnedAt: Long? = null,
    @ColumnInfo(defaultValue = "NULL")
    val taskPriority: Int? = null,
    @ColumnInfo(defaultValue = "NULL")
    val dueDate: String? = null,
)
