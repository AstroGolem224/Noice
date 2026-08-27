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
    /** Local-only favourite timestamp; null means not pinned. */
    @ColumnInfo(defaultValue = "NULL")
    val pinnedAt: Long? = null,
    /** 0 = normal, 1 = high, 2 = urgent. Kept deliberately reminder-free. */
    @ColumnInfo(defaultValue = "0")
    val taskPriority: Int = 0,
    /** ISO-8601 local date (yyyy-MM-dd), never a notification timestamp. */
    @ColumnInfo(defaultValue = "NULL")
    val dueDate: String? = null,
)

/**
 * Flüchtiger Aufnahme-Entwurf gegen Prozess-Tod (P27): Der bereits
 * committete Transkript-Text wird während der Aufnahme segmentweise
 * persistiert und beim App-Start wieder angeboten. Nicht Teil des Backups.
 */
@Entity(tableName = "capture_drafts")
data class CaptureDraftEntity(
    @PrimaryKey val id: String = "current",
    val committedText: String,
    val language: String,
    val kind: String,
    val startedAt: Long,
    val updatedAt: Long,
)
