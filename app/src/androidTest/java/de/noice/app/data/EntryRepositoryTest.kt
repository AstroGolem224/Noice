package de.noice.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import de.noice.app.Limits
import de.noice.app.text.TextMarkAnchors
import de.noice.app.time.AppClock
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EntryRepositoryTest {
    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        NoiceDatabase::class.java,
    ).allowMainThreadQueries().build()
    private val repository = EntryRepository(database)
    private val editingRepository = EntryEditingRepository(database)

    @After
    fun close() {
        database.close()
    }

    @Test
    fun updateEntryReanchorsMarksAndUpdatesAtomically() = runBlocking {
        val entry = sampleEntry()
        database.entryDao().insert(entry)
        val anchor = TextMarkAnchors.create(entry.transcript, 6, 10)
        database.featureDao().upsertMark(
            EntryMarkEntity(
                entryId = entry.id,
                startOffset = anchor.startOffset,
                endOffset = anchor.endOffset,
                selectedText = anchor.selectedText,
                prefixAnchor = anchor.prefix,
                suffixAnchor = anchor.suffix,
                sourceHash = anchor.sourceHash,
            ),
        )

        editingRepository.updateEntry(entry, "Neuer Titel", "Hallo weite Welt da draussen")

        val updated = database.entryDao().getById(entry.id)!!
        assertEquals("Neuer Titel", updated.title)
        assertEquals("Hallo weite Welt da draussen", updated.transcript)
        val mark = database.featureDao().marks(entry.id).single()
        assertEquals("Welt", updated.transcript.substring(mark.startOffset, mark.endOffset))
    }

    @Test
    fun applySyncUpdateRejectsStaleAndMissing() = runBlocking {
        val entry = sampleEntry()
        database.entryDao().insert(entry)

        assertEquals(
            "stale",
            repository.applySyncUpdate(
                SyncUpdate(
                    id = entry.id,
                    title = "Alt",
                    transcript = null,
                    kind = null,
                    taskState = null,
                    updatedAt = entry.updatedAt - 1,
                ),
            ),
        )
        assertEquals(
            "missing",
            repository.applySyncUpdate(
                SyncUpdate("gibts-nicht", null, null, null, null, Long.MAX_VALUE),
            ),
        )
        assertEquals(
            "updated",
            repository.applySyncUpdate(
                SyncUpdate(
                    id = entry.id,
                    title = "Vom Desktop",
                    transcript = null,
                    kind = "TASK",
                    taskState = "DONE",
                    updatedAt = entry.updatedAt + 1,
                ),
            ),
        )
        val updated = database.entryDao().getById(entry.id)!!
        assertEquals("Vom Desktop", updated.title)
        assertEquals(EntryKind.TASK, updated.kind)
        assertEquals(TaskState.DONE, updated.taskState)
        assertEquals(entry.transcript, updated.transcript)
    }

    @Test
    fun applySyncUpdateKeepsEnumsOnUnknownValues() = runBlocking {
        val entry = sampleEntry()
        database.entryDao().insert(entry)

        // Unbekannte Enum-Werte (z. B. von einer neueren Desktop-Version)
        // dürfen nicht das komplette Update verwerfen.
        assertEquals(
            "updated",
            repository.applySyncUpdate(
                SyncUpdate(
                    id = entry.id,
                    title = "Vom Desktop",
                    transcript = "Neuer Sync-Text",
                    kind = "NEUER_KIND",
                    taskState = "NEUER_ZUSTAND",
                    updatedAt = entry.updatedAt + 1,
                ),
            ),
        )
        val updated = database.entryDao().getById(entry.id)!!
        // Rest des Updates wird übernommen …
        assertEquals("Vom Desktop", updated.title)
        assertEquals("Neuer Sync-Text", updated.transcript)
        // … nur die unbekannten Enum-Werte fallen auf den bisherigen Stand zurück.
        assertEquals(EntryKind.INBOX, updated.kind)
        assertEquals(TaskState.OPEN, updated.taskState)
    }

    @Test
    fun applySyncUpdateTruncatesOversizedText() = runBlocking {        val entry = sampleEntry()
        database.entryDao().insert(entry)
        val huge = "x".repeat(de.noice.app.Limits.SYNC_MAX_TEXT_LENGTH + 500)
        assertEquals(
            "updated",
            repository.applySyncUpdate(
                SyncUpdate(
                    id = entry.id,
                    title = null,
                    transcript = huge,
                    kind = null,
                    taskState = null,
                    updatedAt = entry.updatedAt + 1,
                ),
            ),
        )
        assertEquals(
            de.noice.app.Limits.SYNC_MAX_TEXT_LENGTH,
            database.entryDao().getById(entry.id)!!.transcript.length,
        )
    }

    @Test
    fun setKindAndToggleTaskStateTouchUpdatedAt() = runBlocking {
        val entry = sampleEntry()
        database.entryDao().insert(entry)
        repository.setKind(entry, EntryKind.NOTE)
        repository.toggleTaskState(database.entryDao().getById(entry.id)!!)
        val updated = database.entryDao().getById(entry.id)!!
        assertEquals(EntryKind.NOTE, updated.kind)
        assertEquals(TaskState.DONE, updated.taskState)
        assertNull(updated.archivedAt)
    }

    @Test
    fun updateEntryWritesRevisionOfPreviousState() = runBlocking {
        val entry = sampleEntry()
        database.entryDao().insert(entry)

        editingRepository.updateEntry(entry, "Neuer Titel", "Ganz anderer Text")

        val revisions = editingRepository.revisionsFor(entry.id)
        assertEquals(1, revisions.size)
        // Gesichert wird der Stand VOR der Bearbeitung.
        assertEquals(entry.title, revisions.single().title)
        assertEquals(entry.transcript, revisions.single().transcript)

        // Unverändertes Speichern erzeugt keine Revision.
        val updated = database.entryDao().getById(entry.id)!!
        editingRepository.updateEntry(updated, updated.title, updated.transcript)
        assertEquals(1, editingRepository.revisionsFor(entry.id).size)

        // Sync-Schreibzugriffe erzeugen bewusst keine Revision.
        repository.applySyncUpdate(
            SyncUpdate(
                id = entry.id,
                title = "Vom Desktop",
                transcript = "Sync-Text",
                kind = null,
                taskState = null,
                updatedAt = updated.updatedAt + 1,
            ),
        )
        assertEquals(1, editingRepository.revisionsFor(entry.id).size)
    }

    @Test
    fun taskSaveCombinesTextAndMetadataFromFreshRow() = runBlocking {
        val entry = sampleEntry().copy(kind = EntryKind.TASK, pinnedAt = 11L)
        database.entryDao().insert(entry)
        // Simulate a metadata write that happened after the editor opened.
        database.entryDao().update(entry.copy(taskState = TaskState.DONE, updatedAt = 3_000))

        editingRepository.updateTaskEntry(entry.id, "Neu", "Neuer Text", 2, "2030-01-02")

        val saved = database.entryDao().getById(entry.id)!!
        assertEquals("Neu", saved.title)
        assertEquals("Neuer Text", saved.transcript)
        assertEquals(TaskState.DONE, saved.taskState)
        assertEquals(11L, saved.pinnedAt)
        assertEquals(2, saved.taskPriority)
        assertEquals("2030-01-02", saved.dueDate)
        assertEquals(entry.rawTranscript, saved.rawTranscript)
    }

    @Test
    fun revisionRingBufferKeepsTenNewest() = runBlocking {
        var tick = 0L
        val tickingClock = object : AppClock {
            override fun nowMillis(): Long = ++tick
            override fun elapsedRealtime(): Long = tick
        }
        val tickingRepository = EntryEditingRepository(database, tickingClock)
        val entry = sampleEntry()
        database.entryDao().insert(entry)

        var current = entry
        for (version in 1..12) {
            tickingRepository.updateEntry(current, current.title, "Version $version")
            current = database.entryDao().getById(entry.id)!!
        }

        val revisions = tickingRepository.revisionsFor(entry.id)
        assertEquals(Limits.MAX_REVISIONS_PER_ENTRY, revisions.size)
        // Neueste zuerst: Stand vor Edit 12 … älteste behaltene: Stand vor Edit 3.
        assertEquals("Version 11", revisions.first().transcript)
        assertEquals("Version 2", revisions.last().transcript)
        assertTrue(revisions.none { it.transcript == entry.transcript })
    }

    private fun sampleEntry() = EntryEntity(
        id = "entry-1",
        title = "Titel",
        transcript = "Hallo Welt",
        rawTranscript = "Hallo Welt",
        processingModel = "Parakeet live",
        kind = EntryKind.INBOX,
        taskState = TaskState.OPEN,
        language = SpeechLanguage.GERMAN,
        audioPath = "",
        durationMs = 100,
        createdAt = 1_000,
        updatedAt = 2_000,
    )
}
