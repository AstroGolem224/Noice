package de.noice.app.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity
import de.noice.app.ui.EntryDateSections
import de.noice.app.ui.formatDateSection

@Composable
internal fun EntryList(
    title: String,
    subtitle: String,
    entries: List<EntryEntity>,
    marks: List<EntryMarkEntity>,
    emptyText: String,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onTogglePinned: (EntryEntity) -> Unit = {},
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    expandedDateSections: List<String>,
    onToggleDateSection: (String) -> Unit,
    cleanupLockedEntryIds: Set<String> = emptySet(),
    onBulkArchive: (Set<String>) -> Unit = {},
    highlightQuery: String = "",
) {
    val dateGroups = remember(entries) { EntryDateSections.group(entries) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            if (entries.isNotEmpty()) {
                OutlinedButton(onClick = {
                    selectionMode = !selectionMode
                    if (!selectionMode) selectedIds = emptySet()
                }) { Text(if (selectionMode) "Auswahl beenden" else "Mehrfach auswählen") }
            }
            if (selectionMode && selectedIds.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        onBulkArchive(selectedIds)
                        selectedIds = emptySet()
                        selectionMode = false
                    },
                    enabled = BulkSelection.eligibleForArchive(
                        entries.filter { it.id in selectedIds }, cleanupLockedEntryIds,
                    ).isNotEmpty(),
                ) {
                    Icon(Icons.Default.Archive, null)
                    Spacer(Modifier.size(6.dp))
                    Text("${selectedIds.size} archivieren")
                }
            }
        }
        if (entries.isEmpty()) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        emptyText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            dateGroups.forEach { section ->
                val dateKey = section.key
                val datedEntries = section.entries
                item(key = "date-$dateKey") {
                    OutlinedButton(
                        onClick = { onToggleDateSection(dateKey) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            if (dateKey in expandedDateSections) {
                                Icons.Default.ExpandLess
                            } else {
                                Icons.Default.ExpandMore
                            },
                            contentDescription = null,
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            formatDateSection(dateKey),
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text("${datedEntries.size}")
                    }
                }
                if (dateKey in expandedDateSections) {
                    items(datedEntries, key = { it.id }) { entry ->
                        EntryCard(
                            entry,
                            marks.filter { it.entryId == entry.id },
                            onSetKind,
                            onToggleDone,
                            onTogglePinned,
                            onDelete,
                            onEdit,
                            onExport,
                            selectionMode,
                            entry.id in selectedIds,
                            { selectedIds = BulkSelection.toggle(selectedIds, it.id) },
                            highlightQuery,
                        )
                    }
                }
            }
        }
    }
}
