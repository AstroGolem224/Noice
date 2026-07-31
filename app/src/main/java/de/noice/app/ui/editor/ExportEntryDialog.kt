package de.noice.app.ui.editor

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import de.noice.app.R
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryMarkEntity
import de.noice.app.ui.formatExport

@Composable
internal fun ExportEntryDialog(
    entry: EntryEntity,
    marks: List<EntryMarkEntity>,
    onDismiss: () -> Unit,
    onExport: (String, String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_title)) },
        text = { Text(stringResource(R.string.export_text)) },
        confirmButton = {
            TextButton(onClick = { onExport("md", formatExport(entry, marks, markdown = true)) }) {
                Text(stringResource(R.string.export_format_markdown))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onExport("txt", formatExport(entry, marks, markdown = false)) }) {
                    Text(stringResource(R.string.field_text))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
    )
}
