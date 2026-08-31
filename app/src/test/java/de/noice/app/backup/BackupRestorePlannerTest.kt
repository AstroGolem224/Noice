package de.noice.app.backup

import de.noice.app.data.CleanupSourceSnapshotEntity
import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.DerivedTextPersistencePolicy
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.TaskState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestorePlannerTest {
    private val planner = BackupRestorePlanner()

    @Test
    fun `preview zaehlt Konflikte je Domaene`() {
        val backup = backup(
            BackupPayload(
                entries = listOf(entry("entry-alt"), entry("entry-neu")),
                derivedTexts = listOf(essence("essence-alt", "entry-alt")),
                cleanupSnapshots = listOf(
                    snapshot(actionId = "action-alt", entryId = "entry-alt"),
                    snapshot(actionId = "action-neu", entryId = "entry-neu"),
                ),
            ),
        )
        val existing = BackupIdSet(
            entryIds = setOf("entry-alt", "entry-unbeteiligt"),
            derivedTextIds = setOf("essence-alt"),
            cleanupSnapshotIds = setOf(
                "action-alt${DerivedTextPersistencePolicy.SOURCE_SEPARATOR}entry-alt",
            ),
        )

        val preview = planner.preview(backup, existing, RestoreMode.MERGE)

        // Nur IDs, die in beiden Beständen liegen, zählen als Konflikt.
        assertEquals(1, preview.conflicts.entries)
        assertEquals(1, preview.conflicts.derivedTexts)
        assertEquals(1, preview.conflicts.cleanupSnapshots)
        assertEquals(0, preview.conflicts.marks)
        assertEquals(3, preview.conflicts.total)
        assertEquals(mapOf("INBOX" to 2), preview.entryKinds)
        assertEquals(backup.manifest.counts, preview.counts)
        assertEquals(RestoreMode.MERGE, preview.mode)
    }

    @Test
    fun `merge laesst unbeteiligten Bestand unberuehrt`() = runBlocking {
        val backup = backup(
            BackupPayload(
                entries = listOf(
                    entry("entry-konflikt", title = "Aus dem Archiv"),
                    entry("entry-neu"),
                ),
            ),
        )
        val store = FakeStore(
            existing = BackupIdSet(entryIds = setOf("entry-konflikt", "entry-unbeteiligt")),
            entries = listOf(
                entry("entry-konflikt", title = "Bestand"),
                entry("entry-unbeteiligt", title = "Unbeteiligt"),
            ),
        )

        val result = planner.restore(backup, store, RestoreMode.MERGE)

        // MERGE löscht nichts …
        assertFalse(store.cleared)
        // … der unbeteiligte Bestand bleibt erhalten …
        assertEquals("Unbeteiligt", store.entries.getValue("entry-unbeteiligt").title)
        // … neue IDs kommen hinzu …
        assertEquals(3, store.entries.size)
        // … und Konflikte werden per Upsert mit dem Archivstand überschrieben.
        assertEquals("Aus dem Archiv", store.entries.getValue("entry-konflikt").title)
        assertEquals(1, result.replacedConflicts)
        assertEquals(2, result.restored.entries)
    }

    @Test
    fun `replace ersetzt den Bestand vollstaendig`() = runBlocking {
        val backup = backup(BackupPayload(entries = listOf(entry("entry-neu"))))
        val store = FakeStore(
            existing = BackupIdSet(entryIds = setOf("entry-alt")),
            entries = listOf(entry("entry-alt")),
        )

        val result = planner.restore(backup, store, RestoreMode.REPLACE)

        assertTrue(store.cleared)
        assertEquals(listOf("entry-neu"), store.entries.keys.toList())
        assertEquals(0, result.replacedConflicts)
    }

    private fun backup(payload: BackupPayload) = ValidatedBackup(
        manifest = BackupManifest(
            formatVersion = NOICE_BACKUP_FORMAT_VERSION,
            appVersion = "0.1.0-test",
            createdAt = 42,
            files = emptyList(),
            counts = payload.counts(),
        ),
        payload = payload,
        archiveBytes = 1_024,
    )

    private fun entry(id: String, title: String = "Titel $id") = EntryEntity(
        id = id,
        title = title,
        transcript = "Transkript $id",
        rawTranscript = "Transkript $id",
        processingModel = "Parakeet",
        kind = EntryKind.INBOX,
        taskState = TaskState.OPEN,
        language = SpeechLanguage.GERMAN,
        audioPath = "",
        durationMs = 100,
        createdAt = 1_000,
        updatedAt = 2_000,
    )

    private fun essence(id: String, entryId: String) = DerivedTextEntity(
        id = id,
        entryId = entryId,
        kind = "ESSENCE",
        content = "Essenz",
        sourceEntryIds = entryId,
        sourceHash = "source-hash",
        modelHash = "model-hash",
        runtimeVersion = "runtime",
        promptVersion = "prompt-v1",
        createdAt = 500,
    )

    private fun snapshot(actionId: String, entryId: String) = CleanupSourceSnapshotEntity(
        actionId = actionId,
        entryId = entryId,
        title = "Titel",
        transcript = "Transkript",
        rawTranscript = "Transkript",
        processingModel = "Parakeet",
        kind = EntryKind.INBOX,
        taskState = TaskState.OPEN,
        language = SpeechLanguage.GERMAN,
        audioPath = "",
        durationMs = 100,
        createdAt = 1_000,
        updatedAt = 2_000,
        archivedAt = null,
        pinnedAt = null,
        taskPriority = 0,
        dueDate = null,
    )

    /**
     * Fake-Store mit echter Upsert-Semantik (REPLACE bei ID-Konflikt), wie sie
     * `RoomBackupStore` über Room-OnConflictStrategy.REPLACE abbildet.
     */
    private class FakeStore(
        private val existing: BackupIdSet,
        entries: List<EntryEntity> = emptyList(),
    ) : BackupRestoreStore, BackupMutationScope {
        val entries = entries.associateBy { it.id }.toMutableMap()
        var cleared = false

        override suspend fun existingIds(): BackupIdSet = existing

        override suspend fun <T> inTransaction(block: suspend BackupMutationScope.() -> T): T =
            block()

        override suspend fun clearAll() {
            cleared = true
            entries.clear()
        }

        override suspend fun upsertEntries(values: List<EntryEntity>) {
            values.forEach { entries[it.id] = it }
        }

        // Für diese Tests unbeteiligte Domänen: nur protokollieren, nichts speichern.
        override suspend fun upsertDerivedTexts(values: List<DerivedTextEntity>) = Unit
        override suspend fun upsertMarks(values: List<de.noice.app.data.EntryMarkEntity>) = Unit
        override suspend fun upsertWorkspaces(values: List<de.noice.app.data.WorkspaceEntity>) = Unit
        override suspend fun upsertNodes(values: List<de.noice.app.data.IdeaNodeEntity>) = Unit
        override suspend fun upsertEdges(values: List<de.noice.app.data.IdeaEdgeEntity>) = Unit
        override suspend fun upsertEmbeddings(values: List<de.noice.app.data.EntryEmbeddingEntity>) = Unit
        override suspend fun upsertCriterionWeights(values: List<de.noice.app.data.CriterionWeightEntity>) = Unit
        override suspend fun upsertCleanupActions(values: List<de.noice.app.data.CleanupActionEntity>) = Unit
        override suspend fun upsertCleanupSnapshots(values: List<CleanupSourceSnapshotEntity>) = Unit
        override suspend fun upsertNoteChatMessages(values: List<de.noice.app.data.NoteChatMessageEntity>) = Unit
        override suspend fun upsertEntryTags(values: List<de.noice.app.data.EntryTagEntity>) = Unit
    }
}
