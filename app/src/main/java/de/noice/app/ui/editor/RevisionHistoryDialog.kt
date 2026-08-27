package de.noice.app.ui.editor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.data.EntryRevisionEntity
import de.noice.app.ui.formatDate

/**
 * Verlauf-Sheet zur Bearbeitungs-Historie (P33): Liste der gesicherten
 * Revisionen (Zeitpunkt + damaliger Titel), per Antippen wechselt die
 * Ansicht in den Wort-Diff zwischen der Revision und dem aktuellen Stand.
 */
@Composable
internal fun RevisionHistoryDialog(
    currentTitle: String,
    currentTranscript: String,
    revisions: List<EntryRevisionEntity>,
    onDismiss: () -> Unit,
    onRestore: (String) -> Unit,
) {
    var selected by remember { mutableStateOf<EntryRevisionEntity?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (selected == null) R.string.history_title else R.string.history_diff_title,
                ),
            )
        },
        text = {
            val revision = selected
            if (revision == null) {
                RevisionList(revisions = revisions, onSelect = { selected = it })
            } else {
                RevisionDiff(
                    revision = revision,
                    currentTitle = currentTitle,
                    currentTranscript = currentTranscript,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selected?.let { onRestore(it.id) } ?: onDismiss()
                },
            ) {
                Text(stringResource(if (selected == null) R.string.action_close else R.string.backup_restore))
            }
        },
        dismissButton = if (selected != null) {
            {
                TextButton(onClick = { selected = null }) {
                    Text(stringResource(R.string.history_back))
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun RevisionList(
    revisions: List<EntryRevisionEntity>,
    onSelect: (EntryRevisionEntity) -> Unit,
) {
    if (revisions.isEmpty()) {
        Text(
            stringResource(R.string.history_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
        items(revisions, key = { it.id }) { revision ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(revision) }
                    // 48-dp-Ziel laut UI/UX-Guide auch für Listenzeilen.
                    .heightIn(min = 48.dp)
                    .padding(vertical = 6.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    formatDate(revision.editedAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
                Text(
                    revision.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RevisionDiff(
    revision: EntryRevisionEntity,
    currentTitle: String,
    currentTranscript: String,
) {
    Column(
        modifier = Modifier
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            formatDate(revision.editedAt),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
        )
        DiffLegend()
        Text(
            stringResource(R.string.field_title),
            style = MaterialTheme.typography.labelLarge,
        )
        DiffView(oldText = revision.title, newText = currentTitle)
        Text(
            stringResource(R.string.field_text),
            style = MaterialTheme.typography.labelLarge,
        )
        DiffView(oldText = revision.transcript, newText = currentTranscript)
    }
}

@Composable
private fun DiffLegend() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DiffView(oldText = "", newText = stringResource(R.string.history_legend_added))
        DiffView(oldText = stringResource(R.string.history_legend_removed), newText = "")
    }
}
