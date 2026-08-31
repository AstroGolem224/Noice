package de.noice.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Zieht eine Datenbank vom Ur-Schema v1 durch alle Migrationen bis v8.
 * Für v1 existiert keine exportierte Schema-JSON mehr, daher wird die
 * Datenbank hier manuell im damaligen Format angelegt; die Validierung
 * erfolgt gegen das exportierte v8-Schema.
 */
@RunWith(AndroidJUnit4::class)
class MigrationChainTest {
    @get:Rule
    val migration = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        NoiceDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun migration1To8PreservesAllEntries() {
        createVersion1Database()

        val migrated = migration.runMigrationsAndValidate(
            DB_NAME,
            8,
            true,
            NoiceDatabase.MIGRATION_1_2,
            NoiceDatabase.MIGRATION_2_3,
            NoiceDatabase.MIGRATION_3_4,
            NoiceDatabase.MIGRATION_4_5,
            NoiceDatabase.MIGRATION_5_6,
            NoiceDatabase.MIGRATION_6_7,
            NoiceDatabase.MIGRATION_7_8,
        )
        migrated.query("SELECT COUNT(*) FROM entries").use {
            assertTrue(it.moveToFirst())
            assertEquals(3, it.getInt(0))
        }
        // Migration 1→2 füllt rawTranscript aus dem damaligen transcript.
        migrated.query("SELECT rawTranscript FROM entries WHERE id='entry-2'").use {
            assertTrue(it.moveToFirst())
            assertEquals("Text 2", it.getString(0))
        }
        migrated.query("PRAGMA integrity_check").use {
            assertTrue(it.moveToFirst())
            assertEquals("ok", it.getString(0))
        }
        migrated.close()
    }

    @Test
    fun migration6To7CreatesEntryRevisions() {
        migration.createDatabase(DB_NAME, 6).apply {
            execSQL(
                """
                INSERT INTO entries(
                    id,title,transcript,rawTranscript,processingModel,kind,taskState,
                    language,audioPath,durationMs,createdAt,updatedAt,archivedAt
                ) VALUES('existing','Titel','Text','Roh','Parakeet','NOTE','OPEN',
                    'GERMAN','',10,100,200,NULL)
                """.trimIndent(),
            )
            close()
        }

        val migrated = migration.runMigrationsAndValidate(
            DB_NAME,
            7,
            true,
            NoiceDatabase.MIGRATION_6_7,
        )
        migrated.execSQL(
            "INSERT INTO entry_revisions(id,entryId,title,transcript,editedAt) " +
                "VALUES('rev-1','existing','Alt','Alter Text',300)",
        )
        migrated.query("SELECT title FROM entry_revisions WHERE entryId='existing'").use {
            assertTrue(it.moveToFirst())
            assertEquals("Alt", it.getString(0))
        }
        migrated.query("SELECT COUNT(*) FROM entries WHERE id='existing'").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
        }
        migrated.close()
    }

    @Test
    fun migration7To8PreservesEntryAndEnforcesTagForeignKey() {
        migration.createDatabase(DB_NAME, 7).apply {
            execSQL(
                """
                INSERT INTO entries(id,title,transcript,rawTranscript,processingModel,kind,taskState,
                    language,audioPath,durationMs,createdAt,updatedAt,archivedAt)
                VALUES('existing','Titel','Text','Roh','Parakeet','TASK','OPEN','GERMAN','',10,100,200,NULL)
                """.trimIndent(),
            )
            close()
        }
        val migrated = migration.runMigrationsAndValidate(
            DB_NAME, 8, true, NoiceDatabase.MIGRATION_7_8,
        )
        migrated.query("SELECT pinnedAt, taskPriority, dueDate, rawTranscript FROM entries WHERE id='existing'").use {
            assertTrue(it.moveToFirst())
            assertEquals(null, it.getString(0))
            assertEquals(0, it.getInt(1))
            assertEquals(null, it.getString(2))
            assertEquals("Roh", it.getString(3))
        }
        // MigrationTestHelper öffnet die rohe SQLite-Verbindung; Room aktiviert
        // Fremdschlüssel im regulären Betrieb selbst.
        migrated.execSQL("PRAGMA foreign_keys=ON")
        migrated.execSQL("INSERT INTO entry_tags(entryId, normalizedName) VALUES('existing','arbeit')")
        try {
            migrated.execSQL("INSERT INTO entry_tags(entryId, normalizedName) VALUES('missing','ungültig')")
            throw AssertionError("foreign key must reject unknown entry")
        } catch (_: android.database.sqlite.SQLiteConstraintException) {
            // expected
        }
        migrated.close()
    }

    @Test
    fun migration8To9AddsCleanupSnapshotMetadataColumns() {
        migration.createDatabase(DB_NAME, 8).apply {
            execSQL(
                """
                INSERT INTO cleanup_actions(id,essenceId,actionType,status,createdAt,undoneAt)
                VALUES('action-1','essence-1','ARCHIVE','ACTIVE',100,NULL)
                """.trimIndent(),
            )
            execSQL(
                """
                INSERT INTO cleanup_source_snapshots(
                    actionId,entryId,title,transcript,rawTranscript,processingModel,kind,taskState,
                    language,audioPath,durationMs,createdAt,updatedAt,archivedAt
                ) VALUES('action-1','entry-1','Titel','Text','Roh','Parakeet','TASK','OPEN',
                    'GERMAN','',10,100,200,NULL)
                """.trimIndent(),
            )
            close()
        }

        val migrated = migration.runMigrationsAndValidate(
            DB_NAME, 9, true, NoiceDatabase.MIGRATION_8_9,
        )
        migrated.query(
            "SELECT pinnedAt, taskPriority, dueDate FROM cleanup_source_snapshots WHERE entryId='entry-1'",
        ).use {
            assertTrue(it.moveToFirst())
            assertTrue(it.isNull(0))
            assertTrue(it.isNull(1))
            assertTrue(it.isNull(2))
        }
        migrated.query("PRAGMA integrity_check").use {
            assertTrue(it.moveToFirst())
            assertEquals("ok", it.getString(0))
        }
        migrated.close()
    }

    /**
     * v1 manuell anlegen: `MigrationTestHelper.createDatabase` bräuchte eine
     * exportierte 1.json, die es nicht mehr gibt.
     */
    private fun createVersion1Database() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(DB_NAME)
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(DB_NAME)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `entries` (
                            `id` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `transcript` TEXT NOT NULL,
                            `kind` TEXT NOT NULL,
                            `taskState` TEXT NOT NULL,
                            `language` TEXT NOT NULL,
                            `audioPath` TEXT NOT NULL,
                            `durationMs` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`id`)
                        )
                        """.trimIndent(),
                    )
                    for (index in 1..3) {
                        db.execSQL(
                            """
                            INSERT INTO entries(
                                id,title,transcript,kind,taskState,language,
                                audioPath,durationMs,createdAt,updatedAt
                            ) VALUES('entry-$index','Titel $index','Text $index','NOTE','OPEN',
                                'GERMAN','',${index * 100},${index * 1000},${index * 2000})
                            """.trimIndent(),
                        )
                    }
                }

                override fun onUpgrade(
                    db: SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int,
                ) = Unit
            })
            .build()
        FrameworkSQLiteOpenHelperFactory().create(configuration).writableDatabase.close()
    }

    companion object {
        private val DB_NAME = "migration-chain-${UUID.randomUUID()}"
    }
}
