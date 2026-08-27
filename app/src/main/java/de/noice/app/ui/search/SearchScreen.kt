@file:Suppress("MaxLineLength", "MagicNumber")

package de.noice.app.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.noice.app.R
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity
import de.noice.app.ui.SearchUiState
import de.noice.app.ui.home.EntryList
import de.noice.app.search.SearchFacets

@Composable
internal fun SearchScreen(
    entries: List<EntryEntity>,
    marks: List<EntryMarkEntity>,
    searchState: SearchUiState,
    onSearch: (String) -> Unit,
    onSetFacets: (SearchFacets) -> Unit,
    cleanupLockedEntryIds: Set<String>,
    onBulkArchive: (Set<String>) -> Unit,
    onSaveSearch: (String) -> Unit,
    onApplySaved: (de.noice.app.search.SavedSearch) -> Unit,
    onDeleteSaved: (String) -> Unit,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onTogglePinned: (EntryEntity) -> Unit,
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    expandedDateSections: List<String>,
    onToggleDateSection: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(entries, searchState.entryIds, query, searchState.facets) {
        val byId = entries.associateBy { it.id }
        if (query.isBlank()) emptyList() else searchState.entryIds.mapNotNull(byId::get)
            .filter { searchState.facets.matches(it, searchState.tagsByEntryId[it.id].orEmpty()) }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                onSearch(it)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
        )
        Row(Modifier.padding(horizontal = 20.dp)) {
            FilterChip(
                selected = searchState.facets.favoritesOnly,
                onClick = {
                    onSetFacets(searchState.facets.copy(favoritesOnly = !searchState.facets.favoritesOnly))
                },
                label = { Text("Favoriten") },
            )
            FilterChip(
                selected = searchState.facets.includeArchived,
                onClick = { onSetFacets(searchState.facets.copy(includeArchived = !searchState.facets.includeArchived)) },
                label = { Text("Archiv") },
                modifier = Modifier.padding(start = 8.dp),
            )
            FilterChip(
                selected = EntryKind.TASK in searchState.facets.kinds,
                onClick = {
                    val kinds = searchState.facets.kinds.toMutableSet()
                    if (!kinds.add(EntryKind.TASK)) kinds.remove(EntryKind.TASK)
                    onSetFacets(searchState.facets.copy(kinds = kinds))
                },
                label = { Text("Aufgaben") },
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (query.isNotBlank()) {
            TextButton(onClick = { onSaveSearch(query.take(40)) }, modifier = Modifier.padding(start = 20.dp)) {
                Text("Suche speichern")
            }
        }
        searchState.savedSearches.forEach { saved ->
            Row(Modifier.padding(horizontal = 20.dp)) {
                TextButton(onClick = {
                    query = saved.query
                    onApplySaved(saved)
                }) { Text(saved.name) }
                TextButton(onClick = { onDeleteSaved(saved.name) }) { Text("Löschen") }
            }
        }
        EntryList(
            title = if (query.isBlank()) {
                stringResource(R.string.search_title)
            } else {
                pluralStringResource(R.plurals.search_results, results.size, results.size)
            },
            subtitle = stringResource(
                when {
                    searchState.working -> R.string.search_working
                    searchState.semanticRankingUsed -> R.string.search_semantic
                    searchState.modelInstalled -> R.string.search_model_ready
                    else -> R.string.search_text_only
                },
            ),
            entries = results,
            marks = marks,
            emptyText = stringResource(
                if (query.isBlank()) {
                    R.string.search_empty_prompt
                } else {
                    R.string.search_no_results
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
            cleanupLockedEntryIds = cleanupLockedEntryIds,
            onBulkArchive = onBulkArchive,
            highlightQuery = query,
        )
    }
}
