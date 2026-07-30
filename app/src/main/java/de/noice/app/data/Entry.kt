package de.noice.app.data

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey
import java.util.UUID

enum class EntryKind { INBOX, NOTE, TASK, DREAM }
enum class TaskState { OPEN, DONE }
enum class SttModel(val label: String) {
    PARAKEET("Parakeet"),
}

enum class SpeechLanguage(val tag: String, val label: String) {
    GERMAN("de", "Deutsch"),
    ENGLISH("en", "English"),
}

@Entity(tableName = "entries")
data class EntryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val transcript: String,
    @ColumnInfo(defaultValue = "''")
    val rawTranscript: String = "",
    @ColumnInfo(defaultValue = "'Vosk'")
    val processingModel: String = "Vosk",
    val kind: EntryKind = EntryKind.INBOX,
    val taskState: TaskState = TaskState.OPEN,
    val language: SpeechLanguage,
    val audioPath: String,
    val durationMs: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "NULL")
    val archivedAt: Long? = null,
)
