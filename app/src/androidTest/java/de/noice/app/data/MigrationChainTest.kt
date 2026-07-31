package de.noice.app.data

import androidx.room.testing.MigrationTestHelper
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
 * Zieht eine Datenbank vom Ur-Schema v1 durch alle Migrationen bis v7.
 * Für v1 existiert keine exportierte Schema-JSON mehr, daher wird die
 * Tabelle hier manuell im damaligen Format angelegt; die Validierung
 * erfolgt gegen das exportierte v7-Schema.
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
    fun migration1To7PreservesAllEntries() {
        migration.createDatabase(DB_NAME, 1).apply {
            execSQL(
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
                execSQL(
                    """
                    INSERT INTO entries(
                        id,title,transcript,kind,taskState,language,
                        audioPath,durationMs,createdAt,updatedAt
                    ) VALUES('entry-$index','Titel $index','Text $index','NOTE','OPEN',
                        'GERMAN','',${index * 100},${index * 1000},${index * 2000})
                    """.trimIndent(),
                )
            }
            close()
        }

        val migrated = migration.runMigrationsAndValidate(
            DB_NAME,
            7,
            true,
            NoiceDatabase.MIGRATION_1_2,
            NoiceDatabase.MIGRATION_2_3,
            NoiceDatabase.MIGRATION_3_4,
            NoiceDatabase.MIGRATION_4_5,
            NoiceDatabase.MIGRATION_5_6,
            NoiceDatabase.MIGRATION_6_7,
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

    /** Migration 6→7 legt die Bearbeitungs-Historie-Tabelle samt Index an (P33). */
    @Test
    fun migration6To7CreatesEntryRevisions() {
        migration.createDatabase(DB_NAME, 6).apply {
            execSQL(
                """
                INSERT INTO entries(
                    id,title,transcript,rawTranscript,processingModel,kind,taskState,
                    language,audioPath,durationMs,createdAt,updatedAt
                ) VALUES('entry-a','Titel','Text','Text','Parakeet live','NOTE','OPEN',
                    'GERMAN','',100,1000,2000)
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
        migrated.query(
            "SELECT name FROM sqlite_master WHERE type='table' AND name='entry_revisions'",
        ).use {
            assertTrue("Tabelle entry_revisions fehlt", it.moveToFirst())
        }
        // Revision einfügen und über den Index wieder auslesen.
        migrated.execSQL(
            """
            INSERT INTO entry_revisions(id,entryId,title,transcript,editedAt)
            VALUES('rev-1','entry-a','Alter Titel','Alter Text',1500)
            """.trimIndent(),
        )
        migrated.query(
            "SELECT title FROM entry_revisions WHERE entryId='entry-a'",
        ).use {
            assertTrue(it.moveToFirst())
            assertEquals("Alter Titel", it.getString(0))
        }
        migrated.close()
    }

    companion object {
        private val DB_NAME = "migration-chain-${UUID.randomUUID()}"
    }
}
