package de.noice.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.noice.app.R
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.TaskState
import de.noice.app.text.MarkRange
import de.noice.app.text.MarkedText
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

internal fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1_000
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

internal fun formatDate(timestamp: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.getDefault())
        .format(Date(timestamp))

internal fun formatTime(timestamp: Long): String =
    DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault()).format(Date(timestamp))

@Composable
internal fun entryKindLabel(kind: EntryKind): String = stringResource(
    when (kind) {
        EntryKind.INBOX -> R.string.kind_inbox
        EntryKind.NOTE -> R.string.kind_note
        EntryKind.TASK -> R.string.kind_task
        EntryKind.DREAM -> R.string.kind_dream
    },
)

@Composable
internal fun formatDateSection(key: String): String {
    val date = LocalDate.parse(key)
    val today = LocalDate.now()
    return when (date) {
        today -> stringResource(R.string.date_today)
        today.minusDays(1) -> stringResource(R.string.date_yesterday)
        else -> DateFormat.getDateInstance(DateFormat.FULL, Locale.getDefault()).format(
            Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant()),
        )
    }
}

internal fun safeFilename(title: String): String =
    title.trim()
        .replace(Regex("[^\\p{L}\\p{N}._-]+"), "_")
        .trim('_')
        .ifBlank { "noice-export" }
        .take(80)

// Inhalt der exportierten Datei (Markdown/Text), kein UI-String: bleibt bewusst
// deutsch und hart kodiert, bis der Export selbst lokalisiert werden soll.
internal fun formatExport(
    entry: EntryEntity,
    marks: List<EntryMarkEntity>,
    markdown: Boolean,
): String {
    val kind = when (entry.kind) {
        EntryKind.INBOX -> "Inbox"
        EntryKind.NOTE -> "Notiz"
        EntryKind.TASK -> "Task"
        EntryKind.DREAM -> "Traum"
    }
    return if (markdown) {
        buildString {
            appendLine("# ${entry.title}")
            appendLine()
            appendLine("- Typ: $kind")
            appendLine("- Sprache: ${entry.language.label}")
            appendLine("- Erstellt: ${formatDate(entry.createdAt)}")
            if (entry.kind == EntryKind.TASK) {
                appendLine("- Status: ${if (entry.taskState == TaskState.DONE) "Erledigt" else "Offen"}")
            }
            appendLine()
            appendLine(
                MarkedText.markdown(
                    entry.transcript,
                    marks.map {
                        MarkRange(
                            it.startOffset,
                            it.endOffset,
                            it.selectedText,
                            it.status != "ORPHANED",
                        )
                    },
                ),
            )
        }
    } else {
        buildString {
            appendLine(entry.title)
            appendLine()
            appendLine("Typ: $kind")
            appendLine("Sprache: ${entry.language.label}")
            appendLine("Erstellt: ${formatDate(entry.createdAt)}")
            if (entry.kind == EntryKind.TASK) {
                appendLine("Status: ${if (entry.taskState == TaskState.DONE) "Erledigt" else "Offen"}")
            }
            appendLine()
            appendLine(entry.transcript)
        }
    }
}
