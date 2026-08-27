package de.noice.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity

@Composable
internal fun CollectionScreen(
    entries: List<EntryEntity>,
    marks: List<EntryMarkEntity>,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onTogglePinned: (EntryEntity) -> Unit,
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    expandedDateSections: List<String>,
    onToggleDateSection: (String) -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(EntryKind.NOTE) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = kind == EntryKind.NOTE,
                onClick = { kind = EntryKind.NOTE },
                label = { Text(stringResource(R.string.notes_label)) },
                leadingIcon = { Icon(Icons.Default.EditNote, null) },
            )
            FilterChip(
                selected = kind == EntryKind.TASK,
                onClick = { kind = EntryKind.TASK },
                label = { Text(stringResource(R.string.tasks_label)) },
                leadingIcon = { Icon(Icons.Default.TaskAlt, null) },
            )
        }
        EntryList(
            title = stringResource(
                if (kind == EntryKind.NOTE) R.string.notes_label else R.string.tasks_label,
            ),
            subtitle = stringResource(
                if (kind == EntryKind.NOTE) {
                    R.string.notes_subtitle
                } else {
                    R.string.tasks_subtitle
                },
            ),
            entries = entries.filter { it.kind == kind },
            marks = marks,
            emptyText = stringResource(
                if (kind == EntryKind.NOTE) {
                    R.string.notes_empty
                } else {
                    R.string.tasks_empty
                },
            ),
            onSetKind = onSetKind,
            onToggleDone = onToggleDone,
            onTogglePinned = onTogglePinned,
            onDelete = onDelete,
            onEdit = onEdit,
            onExport = onExport,
            expandedDateSections = expandedDateSections,
            onToggleDateSection = onToggleDateSection,
        )
    }
}
