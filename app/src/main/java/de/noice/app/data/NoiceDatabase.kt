package de.noice.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.io.File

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
        CaptureDraftEntity::class,
        EntryRevisionEntity::class,
        EntryTagEntity::class,
    ],
    version = 9,
    exportSchema = true,
)
@TypeConverters(EntryConverters::class)
abstract class NoiceDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun featureDao(): FeatureDao
    abstract fun captureDraftDao(): CaptureDraftDao
    abstract fun entryRevisionDao(): EntryRevisionDao
    abstract fun maintenanceDao(): MaintenanceDao

    companion object {

        // Zentrale Tabellennamen für Migrationen – vermeidet Tippfehler in
        // den repetitiven CREATE-INDEX-Statements.
        private const val T_DERIVED_TEXTS = "derived_texts"
        private const val T_ENTRY_MARKS = "entry_marks"
        private const val T_IDEA_NODES = "idea_nodes"
        private const val T_IDEA_EDGES = "idea_edges"
        private const val T_CRITERION_WEIGHTS = "criterion_weights"
        private const val T_CLEANUP_ACTIONS = "cleanup_actions"
        private const val T_CLEANUP_SNAPSHOTS = "cleanup_source_snapshots"
        private const val T_NOTE_CHAT = "note_chat_messages"
        private const val T_ENTRY_REVISIONS = "entry_revisions"
        private const val DB_NAME = "noice.db"
        private const val SCHEMA_VERSION = 9
        private const val PRE_MIGRATION_DUMPS_KEPT = 2
        private const val MIGRATION_FROM_7 = 7
        private const val MIGRATION_TO_8 = 8
        private const val MIGRATION_FROM_8 = 8
        private const val MIGRATION_TO_9 = 9

        fun create(context: Context): NoiceDatabase {
            backupBeforeMigration(context)
            return Room.databaseBuilder(context, NoiceDatabase::class.java, DB_NAME)
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                )
                .build()
        }

        /**
         * Legt vor jeder anstehenden Migration einen internen Dump der
         * Datenbank (inkl. WAL/SHM) unter `files/pre-migration/` ab.
         * Es bleiben nur die neuesten Dumps erhalten.
         */
        private fun backupBeforeMigration(context: Context) {
            val dbFile = context.getDatabasePath(DB_NAME)
            val version = if (dbFile.isFile) {
                runCatching {
                    SQLiteDatabase.openDatabase(
                        dbFile.absolutePath,
                        null,
                        SQLiteDatabase.OPEN_READONLY,
                    ).use { it.version }
                }.getOrNull()
            } else {
                null
            }
            if (version == null || version <= 0 || version >= SCHEMA_VERSION) return
            val backupDir = File(context.filesDir, "pre-migration")
            backupDir.mkdirs()
            val target = File(
                backupDir,
                "noice-v$version-${System.currentTimeMillis()}.db",
            )
            runCatching {
                dbFile.copyTo(target, overwrite = true)
                listOf("-wal", "-shm").forEach { suffix ->
                    val sidecar = File(dbFile.absolutePath + suffix)
                    if (sidecar.isFile) {
                        sidecar.copyTo(File(target.absolutePath + suffix), overwrite = true)
                    }
                }
            }
            backupDir.listFiles()
                ?.filter { it.name.endsWith(".db") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(PRE_MIGRATION_DUMPS_KEPT)
                ?.forEach { stale ->
                    stale.delete()
                    File(stale.absolutePath + "-wal").delete()
                    File(stale.absolutePath + "-shm").delete()
                }
        }

        val MIGRATION_1_2 = object : Migration(1, 2) {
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

        val MIGRATION_2_3 = object : Migration(2, 3) {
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
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_derived_texts_entryId` ON `$T_DERIVED_TEXTS` (`entryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_derived_texts_kind` ON `$T_DERIVED_TEXTS` (`kind`)")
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
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_marks_entryId` ON `$T_ENTRY_MARKS` (`entryId`)")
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_idea_nodes_workspaceId` " +
                    "ON `$T_IDEA_NODES` (`workspaceId`)",
                )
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_idea_edges_workspaceId` " +
                    "ON `$T_IDEA_EDGES` (`workspaceId`)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_idea_edges_fromNodeId` ON `$T_IDEA_EDGES` (`fromNodeId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_idea_edges_toNodeId` ON `$T_IDEA_EDGES` (`toNodeId`)")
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_criterion_weights_workspaceId` " +
                    "ON `$T_CRITERION_WEIGHTS` (`workspaceId`)",
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_criterion_weights_criterionNodeId` " +
                    "ON `$T_CRITERION_WEIGHTS` (`criterionNodeId`)",
                )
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cleanup_actions_essenceId` " +
                    "ON `$T_CLEANUP_ACTIONS` (`essenceId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cleanup_actions_createdAt` " +
                    "ON `$T_CLEANUP_ACTIONS` (`createdAt`)",
                )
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cleanup_source_snapshots_actionId` " +
                    "ON `$T_CLEANUP_SNAPSHOTS` (`actionId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cleanup_source_snapshots_entryId` " +
                    "ON `$T_CLEANUP_SNAPSHOTS` (`entryId`)",
                )
            }
        }


        @Suppress("MagicNumber")
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `capture_drafts` (
                        `id` TEXT NOT NULL,
                        `committedText` TEXT NOT NULL,
                        `language` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `startedAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
            }
        }

        @Suppress("MagicNumber")
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `entry_revisions` (
                        `id` TEXT NOT NULL,
                        `entryId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `transcript` TEXT NOT NULL,
                        `editedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`entryId`) REFERENCES `entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_entry_revisions_entryId` " +
                        "ON `$T_ENTRY_REVISIONS` (`entryId`)",
                )
            }
        }

        /** Meta-data only. No raw transcript is touched by this migration. */
        val MIGRATION_7_8 = object : Migration(MIGRATION_FROM_7, MIGRATION_TO_8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE entries ADD COLUMN pinnedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE entries ADD COLUMN taskPriority INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE entries ADD COLUMN dueDate TEXT DEFAULT NULL")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `entry_tags` (
                        `entryId` TEXT NOT NULL,
                        `normalizedName` TEXT NOT NULL,
                        PRIMARY KEY(`entryId`, `normalizedName`),
                        FOREIGN KEY(`entryId`) REFERENCES `entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_entry_tags_normalizedName` " +
                        "ON `entry_tags` (`normalizedName`)",
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(MIGRATION_FROM_8, MIGRATION_TO_9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cleanup_source_snapshots ADD COLUMN pinnedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE cleanup_source_snapshots ADD COLUMN taskPriority INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE cleanup_source_snapshots ADD COLUMN dueDate TEXT DEFAULT NULL")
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
                        "ON `$T_NOTE_CHAT` (`entryId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_note_chat_messages_createdAt` " +
                        "ON `$T_NOTE_CHAT` (`createdAt`)",
                )
            }
        }
    }
}
