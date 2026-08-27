package de.noice.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.noice.app.data.EntryEntity
import de.noice.app.ui.GlassPane
import de.noice.app.ui.formatDate

/**
 * A dedicated home for archived entries. Cleanup-sourced archives deliberately
 * do not expose a per-entry restore: their immutable source snapshot must be
 * undone as one cleanup action.
 */
@Composable
internal fun ArchiveCenter(
    entries: List<EntryEntity>,
    cleanupLockedEntryIds: Set<String>,
    onRestore: (EntryEntity) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Archiv", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Archivierte Notizen bleiben lokal. Quellen einer aktiven Aufräumaktion " +
                        "werden nur gemeinsam zurückgenommen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (entries.isEmpty()) {
            item {
                Text(
                    "Das Archiv ist leer.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                GlassPane(modifier = Modifier.fillMaxWidth(), padding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(entry.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            entry.transcript,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Archiviert ${entry.archivedAt?.let(::formatDate).orEmpty()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        if (entry.id in cleanupLockedEntryIds) {
                            OutlinedButton(onClick = {}, enabled = false) {
                                Text("Über Aufräumaktion zurücknehmen")
                            }
                        } else {
                            Button(onClick = { onRestore(entry) }) {
                                Text("Wiederherstellen")
                            }
                        }
                    }
                }
            }
        }
    }
}
