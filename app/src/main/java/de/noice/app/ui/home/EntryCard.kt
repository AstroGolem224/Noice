package de.noice.app.ui.home

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.calendar.CalendarDraft
import de.noice.app.calendar.CalendarIntentFactory
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.TaskState
import de.noice.app.text.MarkRange
import de.noice.app.text.MarkedText
import de.noice.app.ui.GlassPane
import de.noice.app.ui.formatTime
import de.noice.app.search.SearchHighlight

@Suppress("CyclomaticComplexMethod")
@Composable
internal fun EntryCard(
    entry: EntryEntity,
    marks: List<EntryMarkEntity>,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onTogglePinned: (EntryEntity) -> Unit = {},
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelected: (EntryEntity) -> Unit = {},
    highlightQuery: String = "",
) {
    val context = LocalContext.current
    var confirmCalendar by remember(entry.id) { mutableStateOf(false) }
    GlassPane(
        modifier = Modifier.fillMaxWidth(),
        radius = 24.dp,
        padding = PaddingValues(0.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectionMode) {
                    IconButton(onClick = { onToggleSelected(entry) }) {
                        Icon(
                            if (selected) Icons.Default.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            contentDescription = if (selected) "Auswahl entfernen" else "Auswählen",
                        )
                    }
                }
                Icon(
                    when (entry.kind) {
                        EntryKind.INBOX -> Icons.Default.Inbox
                        EntryKind.NOTE -> Icons.Default.Note
                        EntryKind.TASK -> Icons.Default.TaskAlt
                        EntryKind.DREAM -> Icons.Default.Bedtime
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        entry.title,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        buildString {
                            append(
                                stringResource(
                                    R.string.entry_meta,
                                    entry.language.label,
                                    formatTime(entry.createdAt),
                                ),
                            )
                            if (entry.archivedAt != null) {
                                append(" · " + stringResource(R.string.entry_archived_badge))
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (entry.kind == EntryKind.TASK) {
                    IconButton(onClick = { confirmCalendar = true }) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = stringResource(R.string.cd_to_calendar),
                        )
                    }
                    IconButton(onClick = { onToggleDone(entry) }) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = stringResource(R.string.cd_toggle_done),
                            tint = if (entry.taskState == TaskState.DONE) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outline
                            },
                        )
                    }
                }
                IconButton(onClick = { onTogglePinned(entry) }) {
                    Icon(
                        if (entry.pinnedAt == null) Icons.Outlined.StarBorder else Icons.Default.Star,
                        contentDescription = if (entry.pinnedAt == null) "Favorit setzen" else "Favorit entfernen",
                        tint = if (entry.pinnedAt == null) MaterialTheme.colorScheme.outline
                        else MaterialTheme.colorScheme.primary,
                    )
                }
                IconButton(onClick = { onEdit(entry) }) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = stringResource(R.string.cd_edit),
                    )
                }
                IconButton(onClick = { onExport(entry) }) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = stringResource(R.string.export_title),
                    )
                }
                IconButton(onClick = { onDelete(entry) }) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                    )
                }
            }
            if (entry.transcript.isNotBlank()) {
                val markedTranscript = buildAnnotatedString {
                    append(entry.transcript)
                    MarkedText.validRanges(
                        entry.transcript,
                        marks.map {
                            MarkRange(
                                it.startOffset,
                                it.endOffset,
                                it.selectedText,
                                it.status != "ORPHANED" && it.status != "AMBIGUOUS",
                            )
                        },
                    ).forEach {
                        addStyle(
                            SpanStyle(fontWeight = FontWeight.Bold),
                            it.start,
                            it.end,
                        )
                    }
                    SearchHighlight.ranges(entry.transcript, highlightQuery).forEach { range ->
                        addStyle(
                            SpanStyle(background = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.32f)),
                            range.first,
                            range.last + 1,
                        )
                    }
                }
                Text(
                    markedTranscript,
                    modifier = Modifier.padding(top = 10.dp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (entry.kind == EntryKind.TASK && (entry.taskPriority > 0 || entry.dueDate != null)) {
                Text(
                    buildString {
                        if (entry.taskPriority > 0) append(if (entry.taskPriority == 2) "Dringend" else "Hoch")
                        if (entry.taskPriority > 0 && entry.dueDate != null) append(" · ")
                        entry.dueDate?.let { append("Fällig: $it") }
                    },
                    modifier = Modifier.padding(top = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            if (entry.kind == EntryKind.INBOX) {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AssistChip(
                        onClick = { onSetKind(entry, EntryKind.NOTE) },
                        label = { Text(stringResource(R.string.save_as_note)) },
                        leadingIcon = { Icon(Icons.Default.Note, null) },
                    )
                    AssistChip(
                        onClick = { onSetKind(entry, EntryKind.TASK) },
                        label = { Text(stringResource(R.string.save_as_task)) },
                        leadingIcon = { Icon(Icons.Default.TaskAlt, null) },
                    )
                }
            }
        }
    }
    if (confirmCalendar) {
        AlertDialog(
            onDismissRequest = { confirmCalendar = false },
            title = { Text(stringResource(R.string.calendar_dialog_title)) },
            text = {
                Text(stringResource(R.string.calendar_dialog_text))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmCalendar = false
                        try {
                            context.startActivity(
                                CalendarIntentFactory.create(
                                    CalendarDraft(
                                        title = entry.title,
                                        description = entry.transcript,
                                    ),
                                ),
                            )
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.calendar_not_found),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    },
                ) {
                    Text(stringResource(R.string.calendar_open))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmCalendar = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
