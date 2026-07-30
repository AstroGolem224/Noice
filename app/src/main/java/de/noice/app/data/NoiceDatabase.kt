package de.noice.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class EntryConverters {
    @TypeConverter fun fromKind(value: EntryKind): String = value.name
    @TypeConverter fun toKind(value: String): EntryKind = EntryKind.valueOf(value)
    @TypeConverter fun fromState(value: TaskState): String = value.name
    @TypeConverter fun toState(value: String): TaskState = TaskState.valueOf(value)
    @TypeConverter fun fromLanguage(value: SpeechLanguage): String = value.name
    @TypeConverter fun toLanguage(value: String): SpeechLanguage = SpeechLanguage.valueOf(value)
}

@Database(
    entities = [
        EntryEntity::class,
        DerivedTextEntity::class,
        EntryMarkEntity::class,
        WorkspaceEntity::class,
        IdeaNodeEntity::class,
        IdeaEdgeEntity::class,
        EntryEmbeddingEntity::class,
        CriterionWeightEntity::class,
        CleanupActionEntity::class,
        CleanupSourceSnapshotEntity::class,
        NoteChatMessageEntity::class,
    ],
    version = 5,
    exportSchema = true,
)
@TypeConverters(EntryConverters::class)
abstract class NoiceDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun featureDao(): FeatureDao

    companion object {
        fun create(context: Context): NoiceDatabase =
            Room.databaseBuilder(context, NoiceDatabase::class.java, "noice.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE entries ADD COLUMN rawTranscript TEXT NOT NULL DEFAULT ''",
                )
                db.execSQL("UPDATE entries SET rawTranscript = transcript")
                db.execSQL(
                    "ALTER TABLE entries ADD COLUMN processingModel TEXT NOT NULL DEFAULT 'Vosk'",
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `derived_texts` (
                        `id` TEXT NOT NULL,
                        `entryId` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `sourceEntryIds` TEXT NOT NULL,
                        `sourceHash` TEXT NOT NULL,
                        `modelHash` TEXT NOT NULL,
                        `runtimeVersion` TEXT NOT NULL,
                        `promptVersion` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`entryId`) REFERENCES `entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_derived_texts_entryId` ON `derived_texts` (`entryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_derived_texts_kind` ON `derived_texts` (`kind`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `entry_marks` (
                        `id` TEXT NOT NULL,
                        `entryId` TEXT NOT NULL,
                        `startOffset` INTEGER NOT NULL,
                        `endOffset` INTEGER NOT NULL,
                        `selectedText` TEXT NOT NULL,
                        `prefixAnchor` TEXT NOT NULL,
                        `suffixAnchor` TEXT NOT NULL,
                        `sourceHash` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`entryId`) REFERENCES `entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_marks_entryId` ON `entry_marks` (`entryId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workspaces` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `sourceEntryIds` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `idea_nodes` (
                        `id` TEXT NOT NULL,
                        `workspaceId` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `sourceEntryIds` TEXT NOT NULL,
                        `generated` INTEGER NOT NULL,
                        `accepted` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`workspaceId`) REFERENCES `workspaces`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_idea_nodes_workspaceId` ON `idea_nodes` (`workspaceId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `idea_edges` (
                        `id` TEXT NOT NULL,
                        `workspaceId` TEXT NOT NULL,
                        `fromNodeId` TEXT NOT NULL,
                        `toNodeId` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`workspaceId`) REFERENCES `workspaces`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_idea_edges_workspaceId` ON `idea_edges` (`workspaceId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_idea_edges_fromNodeId` ON `idea_edges` (`fromNodeId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_idea_edges_toNodeId` ON `idea_edges` (`toNodeId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `entry_embeddings` (
                        `entryId` TEXT NOT NULL,
                        `modelId` TEXT NOT NULL,
                        `dimension` INTEGER NOT NULL,
                        `sourceHash` TEXT NOT NULL,
                        `sourceUpdatedAt` INTEGER NOT NULL,
                        `vector` BLOB NOT NULL,
                        PRIMARY KEY(`entryId`),
                        FOREIGN KEY(`entryId`) REFERENCES `entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN archivedAt INTEGER DEFAULT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `criterion_weights` (
                        `id` TEXT NOT NULL,
                        `workspaceId` TEXT NOT NULL,
                        `criterionNodeId` TEXT NOT NULL,
                        `weight` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`workspaceId`) REFERENCES `workspaces`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`criterionNodeId`) REFERENCES `idea_nodes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_criterion_weights_workspaceId` ON `criterion_weights` (`workspaceId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_criterion_weights_criterionNodeId` ON `criterion_weights` (`criterionNodeId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cleanup_actions` (
                        `id` TEXT NOT NULL,
                        `essenceId` TEXT NOT NULL,
                        `actionType` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `undoneAt` INTEGER,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cleanup_actions_essenceId` ON `cleanup_actions` (`essenceId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cleanup_actions_createdAt` ON `cleanup_actions` (`createdAt`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cleanup_source_snapshots` (
                        `actionId` TEXT NOT NULL,
                        `entryId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `transcript` TEXT NOT NULL,
                        `rawTranscript` TEXT NOT NULL,
                        `processingModel` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `taskState` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `audioPath` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `archivedAt` INTEGER,
                        PRIMARY KEY(`actionId`, `entryId`),
                        FOREIGN KEY(`actionId`) REFERENCES `cleanup_actions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cleanup_source_snapshots_actionId` ON `cleanup_source_snapshots` (`actionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_cleanup_source_snapshots_entryId` ON `cleanup_source_snapshots` (`entryId`)")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `note_chat_messages` (
                        `id` TEXT NOT NULL,
                        `entryId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `backend` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `model` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`entryId`) REFERENCES `entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_note_chat_messages_entryId` " +
                        "ON `note_chat_messages` (`entryId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_note_chat_messages_createdAt` " +
                        "ON `note_chat_messages` (`createdAt`)",
                )
            }
        }
    }
}
