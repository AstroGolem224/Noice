package de.noice.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DerivedTextStoreIntegrationTest {
    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        NoiceDatabase::class.java,
    ).allowMainThreadQueries().build()

    @After
    fun close() = database.close()

    @Test
    fun persistsAndReadsBackExactArtifactWithAllSources() = runBlocking {
        val first = entry("first")
        val second = entry("second")
        database.entryDao().insert(first)
        database.entryDao().insert(second)
        val value = derived("derived", "first\u001Fsecond")

        val persisted = RoomDerivedTextStore(database).persist(value)

        assertEquals(value, persisted)
        assertEquals(value, database.featureDao().derivedText("derived"))
        assertEquals(
            value,
            database.featureDao().latestDerivedText("first", "SUMMARY"),
        )
    }

    @Test
    fun missingSourceRollsBackWithoutPartialRow() = runBlocking {
        database.entryDao().insert(entry("first"))
        val value = derived("invalid", "first\u001Fmissing")

        val failure = runCatching { RoomDerivedTextStore(database).persist(value) }

        assertTrue(failure.isFailure)
        assertNull(database.featureDao().derivedText("invalid"))
    }

    @Test
    fun persistenceBoundaryFinishesWhenCallingJobIsCancelled() = runBlocking {
        database.entryDao().insert(entry("first"))
        val value = derived("cancel-safe", "first")
        val job = launch {
            cancel()
            RoomDerivedTextStore(database).persist(value)
        }
        job.join()

        assertEquals(value, database.featureDao().derivedText("cancel-safe"))
    }

    private fun entry(id: String) = EntryEntity(
        id = id,
        title = id,
        transcript = "Source $id",
        rawTranscript = "Source $id",
        processingModel = "Parakeet live",
        kind = EntryKind.NOTE,
        language = SpeechLanguage.GERMAN,
        audioPath = "",
        durationMs = 0,
    )

    private fun derived(id: String, sourceIds: String) = DerivedTextEntity(
        id = id,
        entryId = "first",
        kind = "SUMMARY",
        content = "Dauerhaft",
        sourceEntryIds = sourceIds,
        sourceHash = "a".repeat(64),
        modelHash = "b".repeat(64),
        runtimeVersion = "runtime",
        promptVersion = "prompt",
        createdAt = 42,
    )
}
