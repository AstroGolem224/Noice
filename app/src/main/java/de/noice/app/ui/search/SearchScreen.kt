package de.noice.app.ui.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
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

@Composable
internal fun SearchScreen(
    entries: List<EntryEntity>,
    marks: List<EntryMarkEntity>,
    searchState: SearchUiState,
    onSearch: (String) -> Unit,
    onSetKind: (EntryEntity, EntryKind) -> Unit,
    onToggleDone: (EntryEntity) -> Unit,
    onDelete: (EntryEntity) -> Unit,
    onEdit: (EntryEntity) -> Unit,
    onExport: (EntryEntity) -> Unit,
    expandedDateSections: List<String>,
    onToggleDateSection: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(entries, searchState.entryIds, query) {
        val byId = entries.associateBy { it.id }
        if (query.isBlank()) emptyList() else searchState.entryIds.mapNotNull(byId::get)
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
            onDelete = onDelete,
            onEdit = onEdit,
            onExport = onExport,
            expandedDateSections = expandedDateSections,
            onToggleDateSection = onToggleDateSection,
        )
    }
}
