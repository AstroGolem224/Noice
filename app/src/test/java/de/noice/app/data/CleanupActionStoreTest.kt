package de.noice.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CleanupActionStoreTest {
    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        NoiceDatabase::class.java,
    ).build()

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `undo restores cleanup source v8 metadata exactly`() = runBlocking {
        val source = EntryEntity(
            id = "task-1",
            title = "Task",
            transcript = "Text",
            rawTranscript = "Raw",
            processingModel = "Parakeet",
            kind = EntryKind.TASK,
            taskState = TaskState.OPEN,
            language = SpeechLanguage.GERMAN,
            audioPath = "",
            durationMs = 10,
            createdAt = 100,
            updatedAt = 200,
            pinnedAt = 111,
            taskPriority = 2,
            dueDate = "2030-01-02",
        )
        val essence = DerivedTextEntity(
            id = "essence-1",
            entryId = source.id,
            kind = "ESSENCE",
            content = "Zusammenfassung",
            sourceEntryIds = source.id,
            sourceHash = "source-hash",
            modelHash = "model-hash",
            runtimeVersion = "runtime",
            promptVersion = "prompt",
        )
        database.entryDao().insert(source)

        val store = CleanupActionStore(database)
        store.apply(essence, CleanupActionType.ARCHIVE)

        assertTrue(store.undo(essence.id))
        assertEquals(source, database.entryDao().getById(source.id))
    }

    @Test
    fun `undo keeps current metadata for legacy snapshot`() = runBlocking {
        val source = EntryEntity(
            id = "task-legacy",
            title = "Task",
            transcript = "Text",
            rawTranscript = "Raw",
            processingModel = "Parakeet",
            kind = EntryKind.TASK,
            taskState = TaskState.OPEN,
            language = SpeechLanguage.GERMAN,
            audioPath = "",
            durationMs = 10,
            createdAt = 100,
            updatedAt = 200,
            archivedAt = 300,
            pinnedAt = 111,
            taskPriority = 2,
            dueDate = "2030-01-02",
        )
        val action = CleanupActionEntity(
            id = "action-legacy",
            essenceId = "essence-legacy",
            actionType = CleanupActionType.ARCHIVE.name,
        )
        val legacySnapshot = CleanupSourceSnapshotEntity(
            actionId = action.id,
            entryId = source.id,
            title = source.title,
            transcript = source.transcript,
            rawTranscript = source.rawTranscript,
            processingModel = source.processingModel,
            kind = source.kind,
            taskState = source.taskState,
            language = source.language,
            audioPath = source.audioPath,
            durationMs = source.durationMs,
            createdAt = source.createdAt,
            updatedAt = source.updatedAt,
            archivedAt = null,
            pinnedAt = null,
            taskPriority = null,
            dueDate = null,
        )
        database.entryDao().insert(source)
        database.featureDao().upsertCleanupAction(action)
        database.featureDao().upsertCleanupSnapshots(listOf(legacySnapshot))

        assertTrue(CleanupActionStore(database).undo(action.essenceId))

        assertEquals(
            source.copy(archivedAt = null),
            database.entryDao().getById(source.id),
        )
    }
}
