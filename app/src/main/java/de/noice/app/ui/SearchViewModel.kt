package de.noice.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.Limits
import de.noice.app.NoiceApplication
import de.noice.app.data.EntryEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val entryIds: List<String> = emptyList(),
    val working: Boolean = false,
    val semanticRankingUsed: Boolean = false,
    val modelInstalled: Boolean = false,
    val message: String? = null,
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as NoiceApplication).container
    private val dao = container.database.entryDao()
    private val semanticSearch = container.semanticSearch

    private val _searchState = MutableStateFlow(
        SearchUiState(modelInstalled = semanticSearch.isInstalled),
    )
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()
    private val entries: StateFlow<List<EntryEntity>> = dao.observeAll()
        .stateIn(
            viewModelScope,
            // Eagerly: Der P22-Cache soll wirklich gefüllt sein; mit
            // WhileSubscribed und ohne Collector bliebe er leer und jede
            // Suche liefe in den DAO-Fallback (F46).
            SharingStarted.Eagerly,
            emptyList(),
        )
    private var searchJob: Job? = null

    fun search(query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchState.value = SearchUiState(modelInstalled = semanticSearch.isInstalled)
            return
        }
        _searchState.value = _searchState.value.copy(query = query, working = true, message = null)
        searchJob = viewModelScope.launch {
            delay(Limits.SEARCH_DEBOUNCE_MS)
            val snapshot = entries.value.ifEmpty { dao.getAll() }
            runCatching { semanticSearch.search(query, snapshot) }
                .onSuccess { result ->
                    _searchState.value = SearchUiState(
                        query = query,
                        entryIds = result.entryIds,
                        semanticRankingUsed = result.semanticRankingUsed,
                        modelInstalled = result.modelInstalled,
                        message = if (result.indexedEntries > 0) {
                            "${result.indexedEntries} Einträge lokal indexiert."
                        } else {
                            null
                        },
                    )
                }
                .onFailure { error ->
                    if (error is CancellationException) return@onFailure
                    _searchState.value = SearchUiState(
                        query = query,
                        modelInstalled = semanticSearch.isInstalled,
                        message = error.message ?: "Lokale Suche fehlgeschlagen.",
                    )
                }
        }
    }
}
