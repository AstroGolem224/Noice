package de.noice.app.backup

import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.SpeechLanguage
import de.noice.app.data.TaskState

internal object EntryBackupJson {
    fun encode(values: List<EntryEntity>): ByteArray = JsonCodec.stringify(values.map(::toJson))
        .toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): List<EntryEntity> = JsonCodec.parse(bytes.toString(Charsets.UTF_8))
        .arrayValue("entries")
        .map { fromJson(it.objectValue("entries[]")) }

    private fun toJson(entry: EntryEntity) = linkedMapOf(
        "id" to entry.id, "title" to entry.title, "transcript" to entry.transcript,
        "rawTranscript" to entry.rawTranscript, "processingModel" to entry.processingModel,
        "kind" to entry.kind.name, "taskState" to entry.taskState.name,
        "language" to entry.language.name, "durationMs" to entry.durationMs,
        "createdAt" to entry.createdAt, "updatedAt" to entry.updatedAt,
        "archivedAt" to entry.archivedAt, "pinnedAt" to entry.pinnedAt,
        "taskPriority" to entry.taskPriority, "dueDate" to entry.dueDate,
    )

    private fun fromJson(value: Map<String, Any?>) = EntryEntity(
        id = value.string("id"), title = value.string("title"), transcript = value.string("transcript"),
        rawTranscript = value.string("rawTranscript"), processingModel = value.string("processingModel"),
        kind = parseEnum<EntryKind>(value.string("kind"), "kind"),
        taskState = parseEnum<TaskState>(value.string("taskState"), "taskState"),
        language = parseEnum<SpeechLanguage>(value.string("language"), "language"),
        audioPath = "", durationMs = value.long("durationMs"), createdAt = value.long("createdAt"),
        updatedAt = value.long("updatedAt"), archivedAt = value.nullableLong("archivedAt"),
        pinnedAt = value.nullableLong("pinnedAt"), taskPriority = value.intOrZero("taskPriority"),
        dueDate = value.nullableString("dueDate"),
    )

    private inline fun <reified T : Enum<T>> parseEnum(value: String, label: String): T =
        try {
            enumValueOf(value)
        } catch (error: IllegalArgumentException) {
            throw BackupValidationException("Invalid $label value", error)
        }
}
