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
import java.util.Base64

internal object BackupJson {
    fun encodeManifest(value: BackupManifest): ByteArray = JsonCodec.stringify(
        linkedMapOf(
            "formatVersion" to value.formatVersion,
            "appVersion" to value.appVersion,
            "createdAt" to value.createdAt,
            "counts" to value.counts.toJson(),
            "files" to value.files.map {
                linkedMapOf("path" to it.path, "size" to it.size, "sha256" to it.sha256)
            },
        ),
    ).toByteArray(Charsets.UTF_8)

    fun decodeManifest(bytes: ByteArray): BackupManifest {
        val root = JsonCodec.parse(bytes.toString(Charsets.UTF_8)).objectValue("manifest")
        val files = root.array("files").map { raw ->
            val item = raw.objectValue("manifest.files[]")
            BackupFileRecord(
                path = item.string("path"),
                size = item.long("size"),
                sha256 = item.string("sha256"),
            )
        }
        val counts = root.objectField("counts")
        return BackupManifest(
            formatVersion = root.int("formatVersion"),
            appVersion = root.string("appVersion"),
            createdAt = root.long("createdAt"),
            files = files,
            counts = BackupCounts(
                entries = counts.int("entries"),
                derivedTexts = counts.int("derivedTexts"),
                marks = counts.int("marks"),
                workspaces = counts.int("workspaces"),
                nodes = counts.int("nodes"),
                edges = counts.int("edges"),
                embeddings = counts.int("embeddings"),
                criterionWeights = counts.intOrZero("criterionWeights"),
                cleanupActions = counts.intOrZero("cleanupActions"),
                cleanupSnapshots = counts.intOrZero("cleanupSnapshots"),
                noteChatMessages = counts.intOrZero("noteChatMessages"),
            ),
        )
    }

    fun encodeEntries(values: List<EntryEntity>) = encodeArray(values) {
        linkedMapOf(
            "id" to it.id,
            "title" to it.title,
            "transcript" to it.transcript,
            "rawTranscript" to it.rawTranscript,
            "processingModel" to it.processingModel,
            "kind" to it.kind.name,
            "taskState" to it.taskState.name,
            "language" to it.language.name,
            "durationMs" to it.durationMs,
            "createdAt" to it.createdAt,
            "updatedAt" to it.updatedAt,
            "archivedAt" to it.archivedAt,
        )
    }

    fun decodeEntries(bytes: ByteArray) = decodeArray(bytes, "entries") {
        EntryEntity(
            id = it.string("id"),
            title = it.string("title"),
            transcript = it.string("transcript"),
            rawTranscript = it.string("rawTranscript"),
            processingModel = it.string("processingModel"),
            kind = it.enum("kind"),
            taskState = it.enum("taskState"),
            language = it.enum("language"),
            audioPath = "",
            durationMs = it.long("durationMs"),
            createdAt = it.long("createdAt"),
            updatedAt = it.long("updatedAt"),
            archivedAt = it.nullableLong("archivedAt"),
        )
    }

    fun encodeDerivedTexts(values: List<DerivedTextEntity>) = encodeArray(values) {
        linkedMapOf(
            "id" to it.id,
            "entryId" to it.entryId,
            "kind" to it.kind,
            "content" to it.content,
            "sourceEntryIds" to it.sourceEntryIds,
            "sourceHash" to it.sourceHash,
            "modelHash" to it.modelHash,
            "runtimeVersion" to it.runtimeVersion,
            "promptVersion" to it.promptVersion,
            "createdAt" to it.createdAt,
        )
    }

    fun decodeDerivedTexts(bytes: ByteArray) = decodeArray(bytes, "derivedTexts") {
        DerivedTextEntity(
            id = it.string("id"),
            entryId = it.string("entryId"),
            kind = it.string("kind"),
            content = it.string("content"),
            sourceEntryIds = it.string("sourceEntryIds"),
            sourceHash = it.string("sourceHash"),
            modelHash = it.string("modelHash"),
            runtimeVersion = it.string("runtimeVersion"),
            promptVersion = it.string("promptVersion"),
            createdAt = it.long("createdAt"),
        )
    }

    fun encodeNoteChatMessages(values: List<NoteChatMessageEntity>) = encodeArray(values) {
        linkedMapOf(
            "id" to it.id,
            "entryId" to it.entryId,
            "role" to it.role,
            "content" to it.content,
            "backend" to it.backend,
            "provider" to it.provider,
            "model" to it.model,
            "createdAt" to it.createdAt,
        )
    }

    fun decodeNoteChatMessages(bytes: ByteArray) = decodeArray(bytes, "noteChatMessages") {
        NoteChatMessageEntity(
            id = it.string("id"),
            entryId = it.string("entryId"),
            role = it.string("role"),
            content = it.string("content"),
            backend = it.string("backend"),
            provider = it.string("provider"),
            model = it.string("model"),
            createdAt = it.long("createdAt"),
        )
    }

    fun encodeMarks(values: List<EntryMarkEntity>) = encodeArray(values) {
        linkedMapOf(
            "id" to it.id,
            "entryId" to it.entryId,
            "startOffset" to it.startOffset,
            "endOffset" to it.endOffset,
            "selectedText" to it.selectedText,
            "prefixAnchor" to it.prefixAnchor,
            "suffixAnchor" to it.suffixAnchor,
            "sourceHash" to it.sourceHash,
            "status" to it.status,
            "createdAt" to it.createdAt,
        )
    }

    fun decodeMarks(bytes: ByteArray) = decodeArray(bytes, "marks") {
        EntryMarkEntity(
            id = it.string("id"),
            entryId = it.string("entryId"),
            startOffset = it.int("startOffset"),
            endOffset = it.int("endOffset"),
            selectedText = it.string("selectedText"),
            prefixAnchor = it.string("prefixAnchor"),
            suffixAnchor = it.string("suffixAnchor"),
            sourceHash = it.string("sourceHash"),
            status = it.string("status"),
            createdAt = it.long("createdAt"),
        )
    }

    fun encodeWorkspaces(values: List<WorkspaceEntity>) = encodeArray(values) {
        linkedMapOf(
            "id" to it.id,
            "title" to it.title,
            "kind" to it.kind,
            "sourceEntryIds" to it.sourceEntryIds,
            "createdAt" to it.createdAt,
            "updatedAt" to it.updatedAt,
        )
    }

    fun decodeWorkspaces(bytes: ByteArray) = decodeArray(bytes, "workspaces") {
        WorkspaceEntity(
            id = it.string("id"),
            title = it.string("title"),
            kind = it.string("kind"),
            sourceEntryIds = it.string("sourceEntryIds"),
            createdAt = it.long("createdAt"),
            updatedAt = it.long("updatedAt"),
        )
    }

    fun encodeNodes(values: List<IdeaNodeEntity>) = encodeArray(values) {
        linkedMapOf(
            "id" to it.id,
            "workspaceId" to it.workspaceId,
            "type" to it.type,
            "content" to it.content,
            "sourceEntryIds" to it.sourceEntryIds,
            "generated" to it.generated,
            "accepted" to it.accepted,
            "sortOrder" to it.sortOrder,
            "createdAt" to it.createdAt,
        )
    }

    fun decodeNodes(bytes: ByteArray) = decodeArray(bytes, "nodes") {
        IdeaNodeEntity(
            id = it.string("id"),
            workspaceId = it.string("workspaceId"),
            type = it.string("type"),
            content = it.string("content"),
            sourceEntryIds = it.string("sourceEntryIds"),
            generated = it.boolean("generated"),
            accepted = it.boolean("accepted"),
            sortOrder = it.int("sortOrder"),
            createdAt = it.long("createdAt"),
        )
    }

    fun encodeEdges(values: List<IdeaEdgeEntity>) = encodeArray(values) {
        linkedMapOf(
            "id" to it.id,
            "workspaceId" to it.workspaceId,
            "fromNodeId" to it.fromNodeId,
            "toNodeId" to it.toNodeId,
            "type" to it.type,
        )
    }

    fun decodeEdges(bytes: ByteArray) = decodeArray(bytes, "edges") {
        IdeaEdgeEntity(
            id = it.string("id"),
            workspaceId = it.string("workspaceId"),
            fromNodeId = it.string("fromNodeId"),
            toNodeId = it.string("toNodeId"),
            type = it.string("type"),
        )
    }

    fun encodeEmbeddings(values: List<EntryEmbeddingEntity>) = encodeArray(values) {
        linkedMapOf(
            "entryId" to it.entryId,
            "modelId" to it.modelId,
            "dimension" to it.dimension,
            "sourceHash" to it.sourceHash,
            "sourceUpdatedAt" to it.sourceUpdatedAt,
            "vectorBase64" to Base64.getEncoder().encodeToString(it.vector),
        )
    }

    fun decodeEmbeddings(bytes: ByteArray) = decodeArray(bytes, "embeddings") {
        val vector = try {
            Base64.getDecoder().decode(it.string("vectorBase64"))
        } catch (error: IllegalArgumentException) {
            throw BackupValidationException("Invalid embedding vector encoding", error)
        }
        EntryEmbeddingEntity(
            entryId = it.string("entryId"),
            modelId = it.string("modelId"),
            dimension = it.int("dimension"),
            sourceHash = it.string("sourceHash"),
            sourceUpdatedAt = it.long("sourceUpdatedAt"),
            vector = vector,
        )
    }

    fun encodeCriterionWeights(values: List<CriterionWeightEntity>) = encodeArray(values) {
        linkedMapOf(
            "id" to it.id,
            "workspaceId" to it.workspaceId,
            "criterionNodeId" to it.criterionNodeId,
            "weight" to it.weight,
            "updatedAt" to it.updatedAt,
        )
    }

    fun decodeCriterionWeights(bytes: ByteArray) = decodeArray(bytes, "criterionWeights") {
        CriterionWeightEntity(
            id = it.string("id"),
            workspaceId = it.string("workspaceId"),
            criterionNodeId = it.string("criterionNodeId"),
            weight = it.int("weight"),
            updatedAt = it.long("updatedAt"),
        )
    }

    fun encodeCleanupActions(values: List<CleanupActionEntity>) = encodeArray(values) {
        linkedMapOf(
            "id" to it.id,
            "essenceId" to it.essenceId,
            "actionType" to it.actionType,
            "status" to it.status,
            "createdAt" to it.createdAt,
            "undoneAt" to it.undoneAt,
        )
    }

    fun decodeCleanupActions(bytes: ByteArray) = decodeArray(bytes, "cleanupActions") {
        CleanupActionEntity(
            id = it.string("id"),
            essenceId = it.string("essenceId"),
            actionType = it.string("actionType"),
            status = it.string("status"),
            createdAt = it.long("createdAt"),
            undoneAt = it.nullableLong("undoneAt"),
        )
    }

    fun encodeCleanupSnapshots(values: List<CleanupSourceSnapshotEntity>) = encodeArray(values) {
        linkedMapOf(
            "actionId" to it.actionId, "entryId" to it.entryId, "title" to it.title,
            "transcript" to it.transcript, "rawTranscript" to it.rawTranscript,
            "processingModel" to it.processingModel, "kind" to it.kind.name,
            "taskState" to it.taskState.name, "language" to it.language.name,
            "durationMs" to it.durationMs, "createdAt" to it.createdAt,
            "updatedAt" to it.updatedAt, "archivedAt" to it.archivedAt,
        )
    }

    fun decodeCleanupSnapshots(bytes: ByteArray) = decodeArray(bytes, "cleanupSnapshots") {
        CleanupSourceSnapshotEntity(
            actionId = it.string("actionId"), entryId = it.string("entryId"),
            title = it.string("title"), transcript = it.string("transcript"),
            rawTranscript = it.string("rawTranscript"), processingModel = it.string("processingModel"),
            kind = it.enum("kind"), taskState = it.enum("taskState"),
            language = it.enum("language"), audioPath = "", durationMs = it.long("durationMs"),
            createdAt = it.long("createdAt"), updatedAt = it.long("updatedAt"),
            archivedAt = it.nullableLong("archivedAt"),
        )
    }

    private fun BackupCounts.toJson() = linkedMapOf(
        "entries" to entries,
        "derivedTexts" to derivedTexts,
        "marks" to marks,
        "workspaces" to workspaces,
        "nodes" to nodes,
        "edges" to edges,
        "embeddings" to embeddings,
        "criterionWeights" to criterionWeights,
        "cleanupActions" to cleanupActions,
        "cleanupSnapshots" to cleanupSnapshots,
        "noteChatMessages" to noteChatMessages,
    )

    private fun <T> encodeArray(values: List<T>, map: (T) -> Map<String, Any?>): ByteArray =
        JsonCodec.stringify(values.map(map)).toByteArray(Charsets.UTF_8)

    private fun <T> decodeArray(
        bytes: ByteArray,
        label: String,
        map: (Map<String, Any?>) -> T,
    ): List<T> = JsonCodec.parse(bytes.toString(Charsets.UTF_8))
        .arrayValue(label)
        .mapIndexed { index, value -> map(value.objectValue("$label[$index]")) }

    private inline fun <reified T : Enum<T>> Map<String, Any?>.enum(name: String): T =
        try {
            enumValueOf(string(name))
        } catch (error: IllegalArgumentException) {
            throw BackupValidationException("Invalid $name value", error)
        }
}

private fun Any?.objectValue(label: String): Map<String, Any?> {
    @Suppress("UNCHECKED_CAST")
    return this as? Map<String, Any?> ?: throw BackupValidationException("$label must be an object")
}

private fun Any?.arrayValue(label: String): List<Any?> =
    this as? List<Any?> ?: throw BackupValidationException("$label must be an array")

private fun Map<String, Any?>.string(name: String): String =
    this[name] as? String ?: throw BackupValidationException("$name must be a string")

private fun Map<String, Any?>.long(name: String): Long =
    (this[name] as? Number)?.toLong() ?: throw BackupValidationException("$name must be a number")

private fun Map<String, Any?>.nullableLong(name: String): Long? =
    when (val value = this[name]) {
        null -> null
        is Number -> value.toLong()
        else -> throw BackupValidationException("$name must be a number or null")
    }

private fun Map<String, Any?>.int(name: String): Int {
    val value = long(name)
    if (value !in Int.MIN_VALUE..Int.MAX_VALUE) {
        throw BackupValidationException("$name is out of range")
    }
    return value.toInt()
}

private fun Map<String, Any?>.intOrZero(name: String): Int =
    if (containsKey(name)) int(name) else 0

private fun Map<String, Any?>.boolean(name: String): Boolean =
    this[name] as? Boolean ?: throw BackupValidationException("$name must be a boolean")

private fun Map<String, Any?>.array(name: String): List<Any?> = this[name].arrayValue(name)

private fun Map<String, Any?>.objectField(name: String): Map<String, Any?> =
    this[name].objectValue(name)

/**
 * Small strict JSON codec kept inside the backup boundary. It avoids Android
 * framework JSON classes, so the exact archive format is testable on the JVM.
 */
private object JsonCodec {
    fun parse(value: String): Any? = Parser(value).parse()

    fun stringify(value: Any?): String = buildString { appendValue(value) }

    private fun StringBuilder.appendValue(value: Any?) {
        when (value) {
            null -> append("null")
            is String -> appendString(value)
            is Boolean, is Int, is Long -> append(value)
            is Map<*, *> -> {
                append('{')
                value.entries.forEachIndexed { index, entry ->
                    if (index > 0) append(',')
                    appendString(entry.key as String)
                    append(':')
                    appendValue(entry.value)
                }
                append('}')
            }
            is Iterable<*> -> {
                append('[')
                value.forEachIndexed { index, item ->
                    if (index > 0) append(',')
                    appendValue(item)
                }
                append(']')
            }
            else -> throw IllegalArgumentException("Unsupported JSON value ${value::class}")
        }
    }

    private fun StringBuilder.appendString(value: String) {
        append('"')
        value.forEach { char ->
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000c' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char < ' ') {
                    append("\\u")
                    append(char.code.toString(16).padStart(4, '0'))
                } else {
                    append(char)
                }
            }
        }
        append('"')
    }

    private class Parser(private val source: String) {
        private var position = 0

        fun parse(): Any? {
            skipWhitespace()
            val value = readValue()
            skipWhitespace()
            if (position != source.length) fail("Trailing content")
            return value
        }

        private fun readValue(): Any? {
            if (position >= source.length) fail("Unexpected end")
            return when (source[position]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> readLiteral("true", true)
                'f' -> readLiteral("false", false)
                'n' -> readLiteral("null", null)
                '-', in '0'..'9' -> readNumber()
                else -> fail("Unexpected character")
            }
        }

        private fun readObject(): Map<String, Any?> {
            position++
            skipWhitespace()
            val result = linkedMapOf<String, Any?>()
            if (consume('}')) return result
            while (true) {
                if (position >= source.length || source[position] != '"') fail("Expected object key")
                val key = readString()
                if (result.containsKey(key)) fail("Duplicate object key")
                skipWhitespace()
                expect(':')
                skipWhitespace()
                result[key] = readValue()
                skipWhitespace()
                if (consume('}')) return result
                expect(',')
                skipWhitespace()
            }
        }

        private fun readArray(): List<Any?> {
            position++
            skipWhitespace()
            val result = mutableListOf<Any?>()
            if (consume(']')) return result
            while (true) {
                result += readValue()
                skipWhitespace()
                if (consume(']')) return result
                expect(',')
                skipWhitespace()
            }
        }

        private fun readString(): String {
            expect('"')
            val result = StringBuilder()
            while (position < source.length) {
                val char = source[position++]
                when (char) {
                    '"' -> return result.toString()
                    '\\' -> {
                        if (position >= source.length) fail("Incomplete escape")
                        when (val escaped = source[position++]) {
                            '"', '\\', '/' -> result.append(escaped)
                            'b' -> result.append('\b')
                            'f' -> result.append('\u000c')
                            'n' -> result.append('\n')
                            'r' -> result.append('\r')
                            't' -> result.append('\t')
                            'u' -> {
                                if (position + 4 > source.length) fail("Incomplete unicode escape")
                                val code = source.substring(position, position + 4).toIntOrNull(16)
                                    ?: fail("Invalid unicode escape")
                                result.append(code.toChar())
                                position += 4
                            }
                            else -> fail("Invalid escape")
                        }
                    }
                    else -> {
                        if (char < ' ') fail("Unescaped control character")
                        result.append(char)
                    }
                }
            }
            fail("Unterminated string")
        }

        private fun readNumber(): Long {
            val start = position
            if (consume('-') && position >= source.length) fail("Incomplete number")
            if (consume('0')) {
                if (position < source.length && source[position].isDigit()) fail("Leading zero")
            } else {
                if (position >= source.length || source[position] !in '1'..'9') fail("Invalid number")
                while (position < source.length && source[position].isDigit()) position++
            }
            return source.substring(start, position).toLongOrNull() ?: fail("Invalid number")
        }

        private fun <T> readLiteral(text: String, value: T): T {
            if (!source.startsWith(text, position)) fail("Invalid literal")
            position += text.length
            return value
        }

        private fun skipWhitespace() {
            while (position < source.length && source[position] in " \t\r\n") position++
        }

        private fun consume(char: Char): Boolean {
            if (position < source.length && source[position] == char) {
                position++
                return true
            }
            return false
        }

        private fun expect(char: Char) {
            if (!consume(char)) fail("Expected '$char'")
        }

        private fun fail(message: String): Nothing =
            throw BackupValidationException("$message at character $position")
    }
}
