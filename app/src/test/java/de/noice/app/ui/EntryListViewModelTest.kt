package de.noice.app.ui

import androidx.test.core.app.ApplicationProvider
import de.noice.app.NoiceApplication
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.TaskState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * JVM-Tests (Robolectric) für das EntryListViewModel (P40): Lösch-Undo-
 * Fenster und Task-Umschalten gegen die echte Room-Datenbank im Robolectric-
 * Sandbox-Dateisystem. Assertions laufen über die DAO-Ebene, damit kein
 * Flow-/Executor-Timing die Ergebnisse verfälscht.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = NoiceApplication::class)
class EntryListViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun app() = ApplicationProvider.getApplicationContext<NoiceApplication>()

    /**
     * Room führt DAO-Aufrufe auf einem echten Hintergrund-Executor aus –
     * der Test-Scheduler weiß davon nichts. Also realzeitig pollen, bis
     * die Bedingung steht.
     */
    private fun awaitDatabase(timeoutMs: Long = 5_000, check: () -> Boolean) {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000
        while (System.nanoTime() < deadline) {
            if (check()) return
            Thread.sleep(25)
        }
        throw AssertionError("Datenbankzustand nicht innerhalb von ${timeoutMs} ms erreicht.")
    }

    private fun sample(id: String) = EntryEntity(
        id = id,
        title = "Titel $id",
        transcript = "Text $id",
        rawTranscript = "Text $id",
        processingModel = "Parakeet live",
        kind = EntryKind.TASK,
        taskState = TaskState.OPEN,
        language = SpeechLanguage.GERMAN,
        audioPath = "",
        durationMs = 100,
        createdAt = 1_000,
        updatedAt = 2_000,
    )

    @Test
    fun undoDeleteKeepsEntryInDatabase() = runTest(dispatcher) {
        val viewModel = EntryListViewModel(app())
        app().database.entryDao().insert(sample("keep-me"))

        viewModel.delete(sample("keep-me"))
        // Registrierung erfolgt synchron; NICHT advanceUntilIdle hier –
        // das würde die virtuelle Wartezeit durchlaufen und löschen.
        assertTrue("keep-me" in viewModel.pendingDeletes.value.keys)

        viewModel.undoDelete("keep-me")
        advanceUntilIdle()

        awaitDatabase { runCatching {
            kotlinx.coroutines.runBlocking { app().database.entryDao().getById("keep-me") } != null
        }.getOrDefault(false) }
        assertNotNull(kotlinx.coroutines.runBlocking { app().database.entryDao().getById("keep-me") })
    }

    @Test
    fun deleteWithoutUndoRemovesEntryAfterWindow() = runTest(dispatcher) {
        val viewModel = EntryListViewModel(app())
        app().database.entryDao().insert(sample("drop-me"))

        viewModel.delete(sample("drop-me"))
        advanceTimeBy(15_000)
        advanceUntilIdle()

        awaitDatabase { runCatching {
            kotlinx.coroutines.runBlocking { app().database.entryDao().getById("drop-me") } == null
        }.getOrDefault(false) }
        advanceUntilIdle()
        assertNull(kotlinx.coroutines.runBlocking { app().database.entryDao().getById("drop-me") })
        assertTrue(viewModel.pendingDeletes.value.isEmpty())
    }

    @Test
    fun pendingDeletesKeepDeletionOrder() = runTest(dispatcher) {
        val viewModel = EntryListViewModel(app())
        // A wurde zuletzt *bearbeitet* (höheres updatedAt), aber B zuletzt
        // *gelöscht* – die Undo-Snackbar muss B anbieten (F42).
        val a = sample("a").copy(updatedAt = 9_999)
        val b = sample("b").copy(updatedAt = 1)

        viewModel.delete(a)
        viewModel.delete(b)

        assertEquals(listOf("a", "b"), viewModel.pendingDeletes.value.keys.toList())
        assertEquals("b", viewModel.pendingDeletes.value.values.last().id)
    }

    @Test
    fun toggleDoneFlipsTaskState() = runTest(dispatcher) {
        val viewModel = EntryListViewModel(app())
        app().database.entryDao().insert(sample("toggle-me"))

        viewModel.toggleDone(sample("toggle-me"))
        advanceUntilIdle()

        awaitDatabase { runCatching {
            kotlinx.coroutines.runBlocking {
                app().database.entryDao().getById("toggle-me")
            }?.taskState == TaskState.DONE
        }.getOrDefault(false) }
    }
}
