package de.noice.app.backup

import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.EntryEmbeddingEntity
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.TaskState
import de.noice.app.data.WorkspaceEntity
import de.noice.app.data.CriterionWeightEntity
import de.noice.app.data.CleanupActionEntity
import de.noice.app.data.CleanupSourceSnapshotEntity
import de.noice.app.data.NoteChatMessageEntity
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NoiceBackupArchiveTest {
    private val archive = NoiceBackupArchive()

    @Test
    fun `round trip preserves all portable domain fields and special characters`() {
        val original = samplePayload()

        val bytes = archive.writeToBytes(
            payload = original,
            appVersion = "0.1.0-test",
            createdAt = 1_721_234_567_890,
        )
        val validated = archive.validate(bytes)

        assertEquals(NOICE_BACKUP_FORMAT_VERSION, validated.manifest.formatVersion)
        assertEquals("0.1.0-test", validated.manifest.appVersion)
        assertEquals(original.entries.map { it.copy(audioPath = "") }, validated.payload.entries)
        assertEquals(original.derivedTexts, validated.payload.derivedTexts)
        assertEquals(original.marks, validated.payload.marks)
        assertEquals(original.workspaces, validated.payload.workspaces)
        assertEquals(original.nodes, validated.payload.nodes)
        assertEquals(original.edges, validated.payload.edges)
        assertEquals(original.criterionWeights, validated.payload.criterionWeights)
        assertEquals(original.cleanupActions, validated.payload.cleanupActions)
        assertEquals(original.cleanupSnapshots, validated.payload.cleanupSnapshots)
        assertEquals(original.noteChatMessages, validated.payload.noteChatMessages)
        assertEquals(original.embeddings.size, validated.payload.embeddings.size)
        assertArrayEquals(original.embeddings.single().vector, validated.payload.embeddings.single().vector)
        assertFalse(bytes.toString(Charsets.ISO_8859_1).contains("/private/audio"))
    }

    @Test
    fun `checksum corruption is rejected before restore`() {
        val bytes = archive.writeToBytes(samplePayload(), "test", 42)
        val entries = unzip(bytes).toMutableMap()
        entries[NoiceBackupArchive.ENTRIES_PATH] =
            entries.getValue(NoiceBackupArchive.ENTRIES_PATH) + " ".toByteArray()

        val error = assertThrows(BackupValidationException::class.java) {
            archive.validate(zip(entries))
        }

        assertTrue(error.message.orEmpty().contains("mismatch", ignoreCase = true))
    }

    @Test
    fun `unsafe paths are rejected`() {
        val bytes = zip(mapOf("../entries.json" to "[]".toByteArray()))

        val error = assertThrows(BackupValidationException::class.java) {
            archive.validate(bytes)
        }

        assertTrue(error.message.orEmpty().contains("Unsafe"))
    }

    @Test
    fun `unknown format is rejected`() {
        val bytes = archive.writeToBytes(samplePayload(), "test", 42)
        val entries = unzip(bytes).toMutableMap()
        val manifest = entries.getValue(NoiceBackupArchive.MANIFEST_PATH)
            .toString(Charsets.UTF_8)
            .replace("\"formatVersion\":$NOICE_BACKUP_FORMAT_VERSION", "\"formatVersion\":99")
        entries[NoiceBackupArchive.MANIFEST_PATH] = manifest.toByteArray()

        val error = assertThrows(BackupValidationException::class.java) {
            archive.validate(zip(entries))
        }

        assertTrue(error.message.orEmpty().contains("Unsupported backup format"))
    }

    @Test
    fun `legacy v1 archive remains importable with empty v4 domains`() {
        val entries = unzip(archive.writeToBytes(samplePayload(), "test", 42)).toMutableMap()
        entries.remove(NoiceBackupArchive.CRITERION_WEIGHTS_PATH)
        entries.remove(NoiceBackupArchive.CLEANUP_ACTIONS_PATH)
        entries.remove(NoiceBackupArchive.CLEANUP_SNAPSHOTS_PATH)
        entries.remove(NoiceBackupArchive.NOTE_CHAT_MESSAGES_PATH)
        entries.remove(NoiceBackupArchive.ENTRY_TAGS_PATH)
        val data = entries.filterKeys { it != NoiceBackupArchive.MANIFEST_PATH }
        entries[NoiceBackupArchive.MANIFEST_PATH] = BackupJson.encodeManifest(
            BackupManifest(
                formatVersion = 1,
                appVersion = "legacy",
                createdAt = 42,
                files = data.map { (path, bytes) ->
                    BackupFileRecord(path, bytes.size.toLong(), NoiceBackupArchive.sha256(bytes))
                },
                counts = samplePayload().copy(
                    criterionWeights = emptyList(),
                    cleanupActions = emptyList(),
                    cleanupSnapshots = emptyList(),
                    noteChatMessages = emptyList(),
                    entryTags = emptyList(),
                ).counts(),
            ),
        )

        val validated = archive.validate(zip(entries))

        assertEquals(1, validated.manifest.formatVersion)
        assertTrue(validated.payload.criterionWeights.isEmpty())
        assertTrue(validated.payload.cleanupActions.isEmpty())
        assertTrue(validated.payload.cleanupSnapshots.isEmpty())
        assertTrue(validated.payload.noteChatMessages.isEmpty())
    }

    @Test
    fun `v4 archive without cleanup snapshot metadata remains importable`() {
        val entries = unzip(archive.writeToBytes(samplePayload(), "test", 42)).toMutableMap()
        entries[NoiceBackupArchive.CLEANUP_SNAPSHOTS_PATH] = entries
            .getValue(NoiceBackupArchive.CLEANUP_SNAPSHOTS_PATH)
            .toString(Charsets.UTF_8)
            .replace(",\"pinnedAt\":111", "")
            .replace(",\"taskPriority\":2", "")
            .replace(",\"dueDate\":\"2030-01-02\"", "")
            .toByteArray()
        val data = entries.filterKeys { it != NoiceBackupArchive.MANIFEST_PATH }
        entries[NoiceBackupArchive.MANIFEST_PATH] = BackupJson.encodeManifest(
            BackupManifest(
                formatVersion = 4,
                appVersion = "legacy-v4",
                createdAt = 42,
                files = data.map { (path, bytes) ->
                    BackupFileRecord(path, bytes.size.toLong(), NoiceBackupArchive.sha256(bytes))
                },
                counts = samplePayload().counts(),
            ),
        )

        val snapshot = archive.validate(zip(entries)).payload.cleanupSnapshots.single()

        assertEquals(null, snapshot.pinnedAt)
        assertEquals(null, snapshot.taskPriority)
        assertEquals(null, snapshot.dueDate)
    }

    @Test
    fun `cleanup snapshot with explicit null task priority is rejected`() {
        val entries = unzip(archive.writeToBytes(samplePayload(), "test", 42)).toMutableMap()
        val snapshotJson = entries.getValue(NoiceBackupArchive.CLEANUP_SNAPSHOTS_PATH)
            .toString(Charsets.UTF_8)
            .replace("\"taskPriority\":2", "\"taskPriority\":null")
        assertTrue(snapshotJson.contains("\"pinnedAt\":111"))
        assertTrue(snapshotJson.contains("\"dueDate\":\"2030-01-02\""))
        entries[NoiceBackupArchive.CLEANUP_SNAPSHOTS_PATH] = snapshotJson.toByteArray()
        val data = entries.filterKeys { it != NoiceBackupArchive.MANIFEST_PATH }
        entries[NoiceBackupArchive.MANIFEST_PATH] = BackupJson.encodeManifest(
            BackupManifest(
                formatVersion = NOICE_BACKUP_FORMAT_VERSION,
                appVersion = "test",
                createdAt = 42,
                files = data.map { (path, bytes) ->
                    BackupFileRecord(path, bytes.size.toLong(), NoiceBackupArchive.sha256(bytes))
                },
                counts = samplePayload().counts(),
            ),
        )

        assertThrows(BackupValidationException::class.java) {
            archive.validate(zip(entries))
        }
    }

    @Test
    fun `broken foreign key is rejected`() {
        val payload = samplePayload().copy(
            marks = samplePayload().marks.map { it.copy(entryId = "missing") },
        )

        val error = assertThrows(BackupValidationException::class.java) {
            archive.validate(archive.writeToBytes(payload, "test", 42))
        }

        assertTrue(error.message.orEmpty().contains("unknown entry"))
    }

    @Test
    fun `preview reports counts kinds and merge conflicts`() {
        val backup = archive.validate(archive.writeToBytes(samplePayload(), "test", 42))

        val preview = BackupRestorePlanner().preview(
            backup = backup,
            existing = BackupIdSet(
                entryIds = setOf("entry-1"),
                embeddingEntryIds = setOf("entry-1"),
            ),
            mode = RestoreMode.MERGE,
        )

        assertEquals(1, preview.counts.entries)
        assertEquals(mapOf("TASK" to 1), preview.entryKinds)
        assertEquals(2, preview.conflicts.total)
        assertEquals(RestoreMode.MERGE, preview.mode)
        assertTrue(preview.archiveBytes > 0)
    }

    @Test
    fun `replace restores inside one transaction in foreign key safe order`() = runBlocking {
        val backup = archive.validate(archive.writeToBytes(samplePayload(), "test", 42))
        val store = RecordingStore()

        val result = BackupRestorePlanner().restore(backup, store, RestoreMode.REPLACE)

        assertEquals(
            listOf(
                "transaction:start",
                "clear",
                "entries",
                "entryTags",
                "workspaces",
                "derivedTexts",
                "marks",
                "nodes",
                "edges",
                "embeddings",
                "criterionWeights",
                "cleanupActions",
                "cleanupSnapshots",
                "noteChatMessages",
                "transaction:commit",
            ),
            store.calls,
        )
        assertEquals(11, result.restored.totalRecords)
        assertEquals(0, result.replacedConflicts)
    }

    @Test
    fun `mutation exception rolls transaction back`() = runBlocking {
        val backup = archive.validate(archive.writeToBytes(samplePayload(), "test", 42))
        val store = RecordingStore(failAt = "nodes")

        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                BackupRestorePlanner().restore(backup, store, RestoreMode.REPLACE)
            }
        }

        assertTrue(store.rolledBack)
        assertFalse(store.committed)
    }

    private fun samplePayload(): BackupPayload {
        val entry = EntryEntity(
            id = "entry-1",
            title = "Traum über \"Bäume\" 🌳",
            transcript = "Zeile eins\nLine two: äöü & 日本語",
            rawTranscript = "äh Zeile eins\nLine two",
            processingModel = "Parakeet",
            kind = EntryKind.TASK,
            taskState = TaskState.OPEN,
            language = SpeechLanguage.GERMAN,
            audioPath = "/private/audio/never-export.wav",
            durationMs = 12_345,
            createdAt = 100,
            updatedAt = 200,
            pinnedAt = 111,
            taskPriority = 2,
            dueDate = "2030-01-02",
        )
        val workspace = WorkspaceEntity(
            id = "workspace-1",
            title = "Ideen",
            kind = "BRAINSTORM",
            sourceEntryIds = "[\"entry-1\"]",
            createdAt = 300,
            updatedAt = 400,
        )
        return BackupPayload(
            entries = listOf(entry),
            derivedTexts = listOf(
                DerivedTextEntity(
                    id = "derived-1",
                    entryId = entry.id,
                    kind = "ESSENCE",
                    content = "Kurze Zusammenfassung",
                    sourceEntryIds = "[\"entry-1\"]",
                    sourceHash = "source-hash",
                    modelHash = "model-hash",
                    runtimeVersion = "runtime",
                    promptVersion = "prompt-v1",
                    createdAt = 500,
                ),
            ),
            marks = listOf(
                EntryMarkEntity(
                    id = "mark-1",
                    entryId = entry.id,
                    startOffset = 0,
                    endOffset = 5,
                    selectedText = "Zeile",
                    prefixAnchor = "",
                    suffixAnchor = " eins",
                    sourceHash = "source-hash",
                    status = "ACTIVE",
                    createdAt = 600,
                ),
            ),
            workspaces = listOf(workspace),
            nodes = listOf(
                IdeaNodeEntity(
                    id = "node-1",
                    workspaceId = workspace.id,
                    type = "CRITERION",
                    content = "Ein Gedanke",
                    sourceEntryIds = "[\"entry-1\"]",
                    generated = false,
                    accepted = true,
                    sortOrder = 0,
                    createdAt = 700,
                ),
            ),
            edges = listOf(
                IdeaEdgeEntity(
                    id = "edge-1",
                    workspaceId = workspace.id,
                    fromNodeId = "node-1",
                    toNodeId = "node-1",
                    type = "RELATES_TO",
                ),
            ),
            embeddings = listOf(
                EntryEmbeddingEntity(
                    entryId = entry.id,
                    modelId = "embedding-test",
                    dimension = 2,
                    sourceHash = "source-hash",
                    sourceUpdatedAt = 200,
                    vector = byteArrayOf(0, 1, 2, 3, -1),
                ),
            ),
            criterionWeights = listOf(
                CriterionWeightEntity(
                    id = "weight-1",
                    workspaceId = workspace.id,
                    criterionNodeId = "node-1",
                    weight = 70,
                    updatedAt = 800,
                ),
            ),
            cleanupActions = listOf(
                CleanupActionEntity(
                    id = "action-1",
                    essenceId = "derived-1",
                    actionType = "MERGE",
                    createdAt = 900,
                ),
            ),
            cleanupSnapshots = listOf(
                CleanupSourceSnapshotEntity(
                    actionId = "action-1",
                    entryId = entry.id,
                    title = entry.title,
                    transcript = entry.transcript,
                    rawTranscript = entry.rawTranscript,
                    processingModel = entry.processingModel,
                    kind = entry.kind,
                    taskState = entry.taskState,
                    language = entry.language,
                    audioPath = "",
                    durationMs = entry.durationMs,
                    createdAt = entry.createdAt,
                    updatedAt = entry.updatedAt,
                    archivedAt = entry.archivedAt,
                    pinnedAt = entry.pinnedAt,
                    taskPriority = entry.taskPriority,
                    dueDate = entry.dueDate,
                ),
            ),
            noteChatMessages = listOf(
                NoteChatMessageEntity(
                    id = "chat-1",
                    entryId = entry.id,
                    role = "assistant",
                    content = "Gespeicherte Antwort",
                    backend = "LOCAL",
                    provider = "LOCAL",
                    model = "gemma-4-E2B-it",
                    createdAt = 1_000,
                ),
            ),
        )
    }

    private fun unzip(bytes: ByteArray): Map<String, ByteArray> {
        val result = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                result[entry.name] = zip.readBytes()
            }
        }
        return result
    }

    private fun zip(files: Map<String, ByteArray>): ByteArray =
        ByteArrayOutputStream().also { output ->
            ZipOutputStream(output).use { zip ->
                files.forEach { (path, content) ->
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(content)
                    zip.closeEntry()
                }
            }
        }.toByteArray()

    private class RecordingStore(
        private val failAt: String? = null,
    ) : BackupRestoreStore {
        val calls = mutableListOf<String>()
        var committed = false
        var rolledBack = false

        override suspend fun existingIds(): BackupIdSet = BackupIdSet()

        override suspend fun <T> inTransaction(block: suspend BackupMutationScope.() -> T): T {
            calls += "transaction:start"
            return try {
                val result = RecordingMutationScope(calls, failAt).block()
                calls += "transaction:commit"
                committed = true
                result
            } catch (error: Throwable) {
                calls += "transaction:rollback"
                rolledBack = true
                throw error
            }
        }
    }

    private class RecordingMutationScope(
        private val calls: MutableList<String>,
        private val failAt: String?,
    ) : BackupMutationScope {
        override suspend fun clearAll() = record("clear")
        override suspend fun upsertEntries(values: List<EntryEntity>) = record("entries")
        override suspend fun upsertDerivedTexts(values: List<DerivedTextEntity>) = record("derivedTexts")
        override suspend fun upsertMarks(values: List<EntryMarkEntity>) = record("marks")
        override suspend fun upsertWorkspaces(values: List<WorkspaceEntity>) = record("workspaces")
        override suspend fun upsertNodes(values: List<IdeaNodeEntity>) = record("nodes")
        override suspend fun upsertEdges(values: List<IdeaEdgeEntity>) = record("edges")
        override suspend fun upsertEmbeddings(values: List<EntryEmbeddingEntity>) = record("embeddings")
        override suspend fun upsertCriterionWeights(
            values: List<de.noice.app.data.CriterionWeightEntity>,
        ) = record("criterionWeights")
        override suspend fun upsertCleanupActions(
            values: List<de.noice.app.data.CleanupActionEntity>,
        ) = record("cleanupActions")
        override suspend fun upsertCleanupSnapshots(
            values: List<de.noice.app.data.CleanupSourceSnapshotEntity>,
        ) = record("cleanupSnapshots")
        override suspend fun upsertNoteChatMessages(
            values: List<NoteChatMessageEntity>,
        ) = record("noteChatMessages")
        override suspend fun upsertEntryTags(
            values: List<de.noice.app.data.EntryTagEntity>,
        ) = record("entryTags")

        private fun record(name: String) {
            calls += name
            if (name == failAt) throw IllegalStateException("synthetic failure")
        }
    }
}
