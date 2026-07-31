package de.noice.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Note
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.data.EntryEntity
import de.noice.app.ui.CondenseSelection
import de.noice.app.ui.GlassPane
import de.noice.app.ui.entryKindLabel
import de.noice.app.ui.formatDate

@Composable
internal fun CondenseSourceDialog(
    base: EntryEntity,
    entries: List<EntryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    val candidates = remember(base.id, entries) {
        CondenseSelection.candidates(base, entries)
    }
    var query by rememberSaveable(base.id) { mutableStateOf("") }
    var selectedIds by rememberSaveable(base.id) {
        mutableStateOf(arrayListOf<String>())
    }
    val selectedSet = selectedIds.toSet()
    val visibleEntries = remember(candidates, query, selectedIds) {
        CondenseSelection.filter(candidates, query)
            .sortedWith(
                compareByDescending<EntryEntity> { it.id in selectedSet }
                    .thenByDescending { it.updatedAt },
            )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(stringResource(R.string.condense_title))
                Text(
                    stringResource(
                        R.string.condense_sources_count,
                        selectedIds.size + 1,
                        CondenseSelection.MAX_ADDITIONAL_SOURCES + 1,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GlassPane(
                    modifier = Modifier.fillMaxWidth(),
                    radius = 18.dp,
                    padding = PaddingValues(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Icon(
                                Icons.Default.Note,
                                contentDescription = null,
                                modifier = Modifier.padding(9.dp),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                base.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                stringResource(R.string.condense_base_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            Icons.Default.Lock,
                            contentDescription = stringResource(R.string.condense_fixed),
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text(stringResource(R.string.condense_search_label)) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                )
                Text(
                    stringResource(R.string.condense_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (visibleEntries.isEmpty()) {
                    Text(
                        stringResource(
                            if (candidates.isEmpty()) {
                                R.string.condense_no_candidates
                            } else {
                                R.string.condense_no_match
                            },
                        ),
                        modifier = Modifier.padding(vertical = 28.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(330.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(visibleEntries, key = { it.id }) { entry ->
                            val checked = entry.id in selectedSet
                            val canSelect = checked ||
                                selectedIds.size < CondenseSelection.MAX_ADDITIONAL_SOURCES
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .toggleable(
                                        value = checked,
                                        enabled = canSelect,
                                        role = Role.Checkbox,
                                        onValueChange = {
                                            selectedIds = ArrayList(
                                                CondenseSelection.toggle(
                                                    selectedIds.toSet(),
                                                    entry.id,
                                                ),
                                            )
                                        },
                                    ),
                                shape = RoundedCornerShape(16.dp),
                                color = if (checked) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Checkbox(checked = checked, onCheckedChange = null)
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                entry.title,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Text(
                                                entryKindLabel(entry.kind),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                        Text(
                                            entry.transcript,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            formatDate(entry.updatedAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedIds.toList()) },
                enabled = selectedIds.isNotEmpty(),
            ) {
                Icon(Icons.Default.Compress, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (selectedIds.isEmpty()) {
                        stringResource(R.string.condense_add_source)
                    } else {
                        pluralStringResource(
                            R.plurals.condense_action,
                            selectedIds.size + 1,
                            selectedIds.size + 1,
                        )
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
