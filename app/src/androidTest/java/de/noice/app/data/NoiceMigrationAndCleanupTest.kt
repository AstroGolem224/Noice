package de.noice.app.data

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import de.noice.app.time.AppClock
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NoiceMigrationAndCleanupTest {
    @get:Rule
    val migration = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        NoiceDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private var database: NoiceDatabase? = null

    @After
    fun close() {
        database?.close()
    }

    @Test
    fun migration3To4PreservesEntryAndAddsEmptyFeatureTables() {
        migration.createDatabase(DB_NAME, 3).apply {
            execSQL(
                """
                INSERT INTO entries(
                    id,title,transcript,rawTranscript,processingModel,kind,taskState,
                    language,audioPath,durationMs,createdAt,updatedAt
                ) VALUES('existing','Titel','Text','Roh','Parakeet','NOTE','OPEN',
                    'GERMAN','',10,100,200)
                """.trimIndent(),
            )
            close()
        }

        val migrated = migration.runMigrationsAndValidate(
            DB_NAME,
            4,
            true,
            NoiceDatabase.MIGRATION_3_4,
        )
        migrated.query("SELECT title, archivedAt FROM entries WHERE id='existing'").use {
            assertTrue(it.moveToFirst())
            assertEquals("Titel", it.getString(0))
            assertTrue(it.isNull(1))
        }
        for (table in listOf("criterion_weights", "cleanup_actions", "cleanup_source_snapshots")) {
            migrated.query("SELECT COUNT(*) FROM $table").use {
                assertTrue(it.moveToFirst())
                assertEquals(0, it.getInt(0))
            }
        }
        migrated.close()
    }

    @Test
    fun migration4To5PreservesEntriesAndAddsNoteChat() {
        migration.createDatabase(DB_NAME, 4).apply {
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
            5,
            true,
            NoiceDatabase.MIGRATION_4_5,
        )
        migrated.query("SELECT COUNT(*) FROM entries WHERE id='existing'").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
        }
        migrated.query("SELECT COUNT(*) FROM note_chat_messages").use {
            assertTrue(it.moveToFirst())
            assertEquals(0, it.getInt(0))
        }
        migrated.close()
    }

    @Test
    fun mergeArchivesOnlyAfterApplyAndUndoRestoresFullSourceState() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            NoiceDatabase::class.java,
        ).allowMainThreadQueries().build().also { database = it }
        val source = EntryEntity(
            id = "source",
            title = "Original",
            transcript = "Bereinigbarer Text",
            rawTranscript = "äh Bereinigbarer Text",
            processingModel = "Parakeet live",
            kind = EntryKind.TASK,
            taskState = TaskState.DONE,
            language = SpeechLanguage.GERMAN,
            audioPath = "",
            durationMs = 1234,
            createdAt = 10,
            updatedAt = 20,
        )
        db.entryDao().insert(source)
        val essence = DerivedTextEntity(
            id = "essence",
            entryId = source.id,
            kind = "ESSENCE",
            content = "Essenz",
            sourceEntryIds = source.id,
            sourceHash = "h",
            modelHash = "m",
            runtimeVersion = "r",
            promptVersion = "p",
        )
        db.featureDao().upsertDerivedText(essence)

        val action = CleanupActionStore(db).apply(essence, CleanupActionType.MERGE)
        assertEquals("MERGE", action.actionType)
        assertTrue(db.entryDao().getById(source.id)?.archivedAt != null)
        assertEquals("Bereinigbarer Text", db.entryDao().getById(source.id)?.transcript)
        assertEquals("Essenz", db.featureDao().latestDerivedText(source.id, "ESSENCE")?.content)

        // Simulate later edits: Undo must use the immutable pre-action snapshot.
        db.entryDao().update(
            requireNotNull(db.entryDao().getById(source.id)).copy(
                title = "Spätere Änderung",
                transcript = "Späterer Text",
                kind = EntryKind.NOTE,
                taskState = TaskState.OPEN,
            ),
        )
        assertTrue(CleanupActionStore(db).undo(essence.id))
        val restored = requireNotNull(db.entryDao().getById(source.id))
        assertEquals(source, restored)
        assertNull(restored.archivedAt)
        assertEquals("UNDONE", db.featureDao().cleanupAction(action.id)?.status)
        assertFalse(CleanupActionStore(db).undo(essence.id))
    }

    @Test
    fun applyAndUndoTakeTimestampsFromInjectedClock() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            NoiceDatabase::class.java,
        ).allowMainThreadQueries().build().also { database = it }
        var tick = 1_000L
        val clock = object : AppClock {
            override fun nowMillis(): Long = tick
            override fun elapsedRealtime(): Long = tick
        }
        val store = CleanupActionStore(db, clock)
        val source = EntryEntity(
            id = "source",
            title = "Original",
            transcript = "Text",
            rawTranscript = "Text",
            processingModel = "Parakeet live",
            kind = EntryKind.NOTE,
            taskState = TaskState.OPEN,
            language = SpeechLanguage.GERMAN,
            audioPath = "",
            durationMs = 100,
            createdAt = 10,
            updatedAt = 20,
        )
        db.entryDao().insert(source)
        val essence = DerivedTextEntity(
            id = "essence",
            entryId = source.id,
            kind = "ESSENCE",
            content = "Essenz",
            sourceEntryIds = source.id,
            sourceHash = "h",
            modelHash = "m",
            runtimeVersion = "r",
            promptVersion = "p",
        )
        db.featureDao().upsertDerivedText(essence)

        val action = store.apply(essence, CleanupActionType.ARCHIVE)
        // Archiv-Zeitstempel kommt aus der injizierten Uhr, nicht aus System.currentTimeMillis().
        val archived = requireNotNull(db.entryDao().getById(source.id))
        assertEquals(1_000L, archived.archivedAt)
        assertEquals(1_000L, archived.updatedAt)

        tick = 2_000L
        assertTrue(store.undo(essence.id))
        assertEquals(2_000L, db.featureDao().cleanupAction(action.id)?.undoneAt)
        assertNull(db.entryDao().getById(source.id)?.archivedAt)
    }

    companion object {
        private val DB_NAME = "migration-${UUID.randomUUID()}"
    }
}
