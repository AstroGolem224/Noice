package de.noice.app.backup

import de.noice.app.data.DerivedTextPersistencePolicy
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class NoiceBackupArchive(
    private val limits: Limits = Limits(),
) {
    data class Limits(
        val maxFileCount: Int = 32,
        val maxFileBytes: Long = 32L * 1024 * 1024,
        val maxArchiveBytes: Long = 128L * 1024 * 1024,
    )

    fun write(
        payload: BackupPayload,
        appVersion: String,
        createdAt: Long,
        output: OutputStream,
    ): BackupManifest {
        require(appVersion.isNotBlank()) { "appVersion must not be blank" }
        val files = linkedMapOf(
            ENTRIES_PATH to BackupJson.encodeEntries(payload.entries),
            DERIVED_TEXTS_PATH to BackupJson.encodeDerivedTexts(payload.derivedTexts),
            MARKS_PATH to BackupJson.encodeMarks(payload.marks),
            WORKSPACES_PATH to BackupJson.encodeWorkspaces(payload.workspaces),
            NODES_PATH to BackupJson.encodeNodes(payload.nodes),
            EDGES_PATH to BackupJson.encodeEdges(payload.edges),
            EMBEDDINGS_PATH to BackupJson.encodeEmbeddings(payload.embeddings),
            CRITERION_WEIGHTS_PATH to BackupJson.encodeCriterionWeights(payload.criterionWeights),
            CLEANUP_ACTIONS_PATH to BackupJson.encodeCleanupActions(payload.cleanupActions),
            CLEANUP_SNAPSHOTS_PATH to BackupJson.encodeCleanupSnapshots(payload.cleanupSnapshots),
            NOTE_CHAT_MESSAGES_PATH to BackupJson.encodeNoteChatMessages(payload.noteChatMessages),
        )
        files.forEach { (path, content) ->
            require(content.size <= limits.maxFileBytes) { "$path exceeds the backup file limit" }
        }
        val manifest = BackupManifest(
            formatVersion = NOICE_BACKUP_FORMAT_VERSION,
            appVersion = appVersion,
            createdAt = createdAt,
            files = files.map { (path, content) ->
                BackupFileRecord(path, content.size.toLong(), sha256(content))
            },
            counts = payload.counts(),
        )
        ZipOutputStream(output.buffered()).use { zip ->
            writeEntry(zip, MANIFEST_PATH, BackupJson.encodeManifest(manifest))
            files.forEach { (path, content) -> writeEntry(zip, path, content) }
        }
        return manifest
    }

    fun writeToBytes(
        payload: BackupPayload,
        appVersion: String,
        createdAt: Long,
    ): ByteArray = ByteArrayOutputStream().also {
        write(payload, appVersion, createdAt, it)
    }.toByteArray()

    fun validate(input: InputStream): ValidatedBackup {
        val files = readZip(input)
        val manifestBytes = files[MANIFEST_PATH]
            ?: throw BackupValidationException("Archive has no $MANIFEST_PATH")
        val manifest = BackupJson.decodeManifest(manifestBytes)
        if (manifest.formatVersion !in 1..NOICE_BACKUP_FORMAT_VERSION) {
            throw BackupValidationException(
                "Unsupported backup format ${manifest.formatVersion}; expected $NOICE_BACKUP_FORMAT_VERSION",
            )
        }
        if (manifest.appVersion.isBlank()) {
            throw BackupValidationException("Manifest appVersion is blank")
        }
        val records = manifest.files.associateByStrict { it.path }
        val archiveDataPaths = files.keys - MANIFEST_PATH
        if (records.keys != archiveDataPaths) {
            throw BackupValidationException("Manifest file list does not match archive contents")
        }
        val expectedPaths = when (manifest.formatVersion) {
            1 -> V1_DATA_PATHS
            2 -> V2_DATA_PATHS
            else -> DATA_PATHS
        }
        if (records.keys != expectedPaths) {
            throw BackupValidationException("Backup data file set is incomplete or unknown")
        }
        records.forEach { (path, record) ->
            validatePath(path)
            val content = files.getValue(path)
            if (record.size != content.size.toLong()) {
                throw BackupValidationException("Size mismatch for $path")
            }
            if (!record.sha256.matches(SHA256_PATTERN) ||
                !record.sha256.equals(sha256(content), ignoreCase = true)
            ) {
                throw BackupValidationException("Checksum mismatch for $path")
            }
        }
        val payload = BackupPayload(
            entries = BackupJson.decodeEntries(files.getValue(ENTRIES_PATH)),
            derivedTexts = BackupJson.decodeDerivedTexts(files.getValue(DERIVED_TEXTS_PATH)),
            marks = BackupJson.decodeMarks(files.getValue(MARKS_PATH)),
            workspaces = BackupJson.decodeWorkspaces(files.getValue(WORKSPACES_PATH)),
            nodes = BackupJson.decodeNodes(files.getValue(NODES_PATH)),
            edges = BackupJson.decodeEdges(files.getValue(EDGES_PATH)),
            embeddings = BackupJson.decodeEmbeddings(files.getValue(EMBEDDINGS_PATH)),
            criterionWeights = files[CRITERION_WEIGHTS_PATH]?.let(BackupJson::decodeCriterionWeights)
                .orEmpty(),
            cleanupActions = files[CLEANUP_ACTIONS_PATH]?.let(BackupJson::decodeCleanupActions)
                .orEmpty(),
            cleanupSnapshots = files[CLEANUP_SNAPSHOTS_PATH]?.let(BackupJson::decodeCleanupSnapshots)
                .orEmpty(),
            noteChatMessages = files[NOTE_CHAT_MESSAGES_PATH]
                ?.let(BackupJson::decodeNoteChatMessages)
                .orEmpty(),
        )
        if (payload.counts() != manifest.counts) {
            throw BackupValidationException("Manifest counts do not match backup contents")
        }
        validateDomain(payload)
        return ValidatedBackup(
            manifest = manifest,
            payload = payload,
            archiveBytes = files.values.sumOf { it.size.toLong() },
        )
    }

    fun validate(bytes: ByteArray): ValidatedBackup = validate(ByteArrayInputStream(bytes))

    private fun readZip(input: InputStream): Map<String, ByteArray> {
        val files = linkedMapOf<String, ByteArray>()
        var totalBytes = 0L
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = try {
                    zip.nextEntry
                } catch (error: Exception) {
                    throw BackupValidationException("Cannot read ZIP directory", error)
                } ?: break
                if (entry.isDirectory) {
                    throw BackupValidationException("Directories are not allowed in backup")
                }
                validatePath(entry.name)
                if (files.containsKey(entry.name)) {
                    throw BackupValidationException("Duplicate ZIP entry ${entry.name}")
                }
                if (files.size >= limits.maxFileCount) {
                    throw BackupValidationException("Backup contains too many files")
                }
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var fileBytes = 0L
                while (true) {
                    val count = try {
                        zip.read(buffer)
                    } catch (error: Exception) {
                        throw BackupValidationException("Cannot read ${entry.name}", error)
                    }
                    if (count < 0) break
                    fileBytes += count
                    totalBytes += count
                    if (fileBytes > limits.maxFileBytes || totalBytes > limits.maxArchiveBytes) {
                        throw BackupValidationException("Backup exceeds safety limits")
                    }
                    output.write(buffer, 0, count)
                }
                files[entry.name] = output.toByteArray()
                zip.closeEntry()
            }
        }
        return files
    }

    private fun validateDomain(payload: BackupPayload) {
        val entryIds = uniqueIds("entry", payload.entries.map { it.id })
        val derivedIds = uniqueIds("derived text", payload.derivedTexts.map { it.id })
        val markIds = uniqueIds("mark", payload.marks.map { it.id })
        val workspaceIds = uniqueIds("workspace", payload.workspaces.map { it.id })
        val nodesById = payload.nodes.associateByStrict { it.id }
        uniqueIds("edge", payload.edges.map { it.id })
        uniqueIds("embedding", payload.embeddings.map { it.entryId })
        uniqueIds("criterion weight", payload.criterionWeights.map { it.id })
        val actionIds = uniqueIds("cleanup action", payload.cleanupActions.map { it.id })
        uniqueIds(
            "cleanup snapshot",
            payload.cleanupSnapshots.map { "${it.actionId}${DerivedTextPersistencePolicy.SOURCE_SEPARATOR}${it.entryId}" },
        )
        val chatMessageIds = uniqueIds("note chat message", payload.noteChatMessages.map { it.id })
        if (derivedIds.any(String::isBlank) || markIds.any(String::isBlank)) {
            throw BackupValidationException("Backup contains a blank identifier")
        }
        payload.entries.forEach {
            requireValidId(it.id, "entry")
            if (it.audioPath.isNotEmpty()) {
                throw BackupValidationException("Audio paths must not be present in portable backups")
            }
            if (it.durationMs < 0 || it.createdAt < 0 || it.updatedAt < 0 ||
                it.archivedAt?.let { timestamp -> timestamp < 0 } == true
            ) {
                throw BackupValidationException("Entry ${it.id} has invalid timestamps or duration")
            }
        }
        payload.derivedTexts.forEach {
            requireReference(it.entryId, entryIds, "derived text ${it.id}", "entry")
        }
        payload.marks.forEach {
            requireReference(it.entryId, entryIds, "mark ${it.id}", "entry")
            val unresolved = it.status in setOf("ORPHANED", "AMBIGUOUS") &&
                it.startOffset == -1 && it.endOffset == -1
            if (!unresolved && (it.startOffset < 0 || it.endOffset < it.startOffset)) {
                throw BackupValidationException("Mark ${it.id} has invalid offsets")
            }
        }
        payload.nodes.forEach {
            requireReference(it.workspaceId, workspaceIds, "node ${it.id}", "workspace")
        }
        payload.edges.forEach { edge ->
            requireReference(edge.workspaceId, workspaceIds, "edge ${edge.id}", "workspace")
            val from = nodesById[edge.fromNodeId]
                ?: throw BackupValidationException("Edge ${edge.id} references an unknown source node")
            val to = nodesById[edge.toNodeId]
                ?: throw BackupValidationException("Edge ${edge.id} references an unknown target node")
            if (from.workspaceId != edge.workspaceId || to.workspaceId != edge.workspaceId) {
                throw BackupValidationException("Edge ${edge.id} crosses workspace boundaries")
            }
        }
        payload.embeddings.forEach {
            requireReference(it.entryId, entryIds, "embedding ${it.entryId}", "entry")
            if (it.dimension <= 0 || it.vector.isEmpty()) {
                throw BackupValidationException("Embedding ${it.entryId} is empty or invalid")
            }
        }
        payload.criterionWeights.forEach {
            requireReference(it.workspaceId, workspaceIds, "criterion weight ${it.id}", "workspace")
            val node = nodesById[it.criterionNodeId]
                ?: throw BackupValidationException("Criterion weight ${it.id} references an unknown node")
            if (node.workspaceId != it.workspaceId || node.type != "CRITERION") {
                throw BackupValidationException("Criterion weight ${it.id} does not reference a criterion in its workspace")
            }
            if (it.weight !in 0..100 || it.updatedAt < 0) {
                throw BackupValidationException("Criterion weight ${it.id} is out of range")
            }
        }
        payload.cleanupActions.forEach {
            requireReference(it.essenceId, derivedIds, "cleanup action ${it.id}", "derived text")
            if (payload.derivedTexts.first { derived -> derived.id == it.essenceId }.kind != "ESSENCE") {
                throw BackupValidationException("Cleanup action ${it.id} does not reference an ESSENCE")
            }
            if (it.actionType !in setOf("KEEP", "MERGE", "ARCHIVE") ||
                it.status !in setOf("ACTIVE", "UNDONE") || it.createdAt < 0
            ) {
                throw BackupValidationException("Cleanup action ${it.id} is invalid")
            }
        }
        payload.cleanupSnapshots.forEach {
            requireReference(it.actionId, actionIds, "cleanup snapshot", "cleanup action")
            requireReference(it.entryId, entryIds, "cleanup snapshot", "entry")
            if (it.audioPath.isNotEmpty() || it.durationMs < 0 || it.createdAt < 0 || it.updatedAt < 0) {
                throw BackupValidationException("Cleanup snapshot ${it.actionId}/${it.entryId} is invalid")
            }
        }
        payload.noteChatMessages.forEach {
            requireReference(it.entryId, entryIds, "note chat message ${it.id}", "entry")
            if (it.id !in chatMessageIds ||
                it.role !in setOf("user", "assistant") ||
                it.backend !in setOf("LOCAL", "CLOUD") ||
                it.content.isBlank() ||
                it.content.length > de.noice.app.Limits.MAX_CHAT_ANSWER_CHARS ||
                it.provider.isBlank() ||
                it.model.isBlank() ||
                it.createdAt < 0
            ) {
                throw BackupValidationException("Note chat message ${it.id} is invalid")
            }
        }
    }

    private fun uniqueIds(label: String, ids: List<String>): Set<String> {
        if (ids.any(String::isBlank)) throw BackupValidationException("Blank $label identifier")
        val unique = ids.toSet()
        if (unique.size != ids.size) throw BackupValidationException("Duplicate $label identifier")
        return unique
    }

    private fun requireValidId(id: String, label: String) {
        if (id.isBlank()) throw BackupValidationException("Blank $label identifier")
    }

    private fun requireReference(value: String, ids: Set<String>, owner: String, target: String) {
        if (value !in ids) throw BackupValidationException("$owner references an unknown $target")
    }

    private fun validatePath(path: String) {
        if (path.isBlank() || path.startsWith('/') || '\\' in path ||
            path.split('/').any { it.isEmpty() || it == "." || it == ".." }
        ) {
            throw BackupValidationException("Unsafe ZIP path")
        }
    }

    private fun <T, K> Iterable<T>.associateByStrict(key: (T) -> K): Map<K, T> {
        val result = linkedMapOf<K, T>()
        forEach { item ->
            val itemKey = key(item)
            if (result.put(itemKey, item) != null) {
                throw BackupValidationException("Duplicate manifest or domain identifier")
            }
        }
        return result
    }

    private fun writeEntry(zip: ZipOutputStream, path: String, content: ByteArray) {
        val entry = ZipEntry(path).apply { time = 0L }
        zip.putNextEntry(entry)
        zip.write(content)
        zip.closeEntry()
    }

    companion object {
        const val MANIFEST_PATH = "manifest.json"
        const val ENTRIES_PATH = "data/entries.json"
        const val DERIVED_TEXTS_PATH = "data/derived-texts.json"
        const val MARKS_PATH = "data/marks.json"
        const val WORKSPACES_PATH = "data/workspaces.json"
        const val NODES_PATH = "data/idea-nodes.json"
        const val EDGES_PATH = "data/idea-edges.json"
        const val EMBEDDINGS_PATH = "data/entry-embeddings.json"
        const val CRITERION_WEIGHTS_PATH = "data/criterion-weights.json"
        const val CLEANUP_ACTIONS_PATH = "data/cleanup-actions.json"
        const val CLEANUP_SNAPSHOTS_PATH = "data/cleanup-snapshots.json"
        const val NOTE_CHAT_MESSAGES_PATH = "data/note-chat-messages.json"

        private val DATA_PATHS = setOf(
            ENTRIES_PATH,
            DERIVED_TEXTS_PATH,
            MARKS_PATH,
            WORKSPACES_PATH,
            NODES_PATH,
            EDGES_PATH,
            EMBEDDINGS_PATH,
            CRITERION_WEIGHTS_PATH,
            CLEANUP_ACTIONS_PATH,
            CLEANUP_SNAPSHOTS_PATH,
            NOTE_CHAT_MESSAGES_PATH,
        )
        private val V2_DATA_PATHS = DATA_PATHS - NOTE_CHAT_MESSAGES_PATH
        private val V1_DATA_PATHS = DATA_PATHS - setOf(
            CRITERION_WEIGHTS_PATH,
            CLEANUP_ACTIONS_PATH,
            CLEANUP_SNAPSHOTS_PATH,
            NOTE_CHAT_MESSAGES_PATH,
        )
        private val SHA256_PATTERN = Regex("[0-9a-fA-F]{64}")

        internal fun sha256(content: ByteArray): String =
            MessageDigest.getInstance("SHA-256")
                .digest(content)
                .joinToString("") { "%02x".format(it) }
    }
}
