@file:Suppress("MaxLineLength", "MagicNumber")

package de.noice.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.Limits
import de.noice.app.NoiceApplication
import de.noice.app.data.EntryEntity
import de.noice.app.search.SearchFacets
import de.noice.app.search.SavedSearch
import de.noice.app.search.SavedSearchStore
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
    val facets: SearchFacets = SearchFacets(),
    val tagsByEntryId: Map<String, Set<String>> = emptyMap(),
    val savedSearches: List<SavedSearch> = emptyList(),
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as NoiceApplication).container
    private val dao = container.database.entryDao()
    private val semanticSearch = container.semanticSearch
    private val featureDao = container.database.featureDao()
    private val savedSearchStore = SavedSearchStore(application)

    private val _searchState = MutableStateFlow(
        SearchUiState(modelInstalled = semanticSearch.isInstalled, savedSearches = savedSearchStore.load()),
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
            val tags = featureDao.allEntryTags().groupBy({ it.entryId }, { it.normalizedName })
                .mapValues { it.value.toSet() }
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
                        facets = _searchState.value.facets,
                        tagsByEntryId = tags,
                    )
                }
                .onFailure { error ->
                    if (error is CancellationException) return@onFailure
                    _searchState.value = SearchUiState(
                        query = query,
                        modelInstalled = semanticSearch.isInstalled,
                        message = error.message ?: "Lokale Suche fehlgeschlagen.",
                        facets = _searchState.value.facets,
                        tagsByEntryId = tags,
                    )
                }
        }
    }

    /** Facets only filter already-local results; no network or model download is triggered. */
    fun setFacets(facets: SearchFacets) {
        _searchState.value = _searchState.value.copy(facets = facets)
        if (_searchState.value.query.isNotBlank()) search(_searchState.value.query)
    }

    fun saveCurrent(name: String) {
        val current = _searchState.value
        val next = (current.savedSearches.filterNot { it.name == name } + SavedSearch(name, current.query, current.facets))
            .takeLast(20)
        savedSearchStore.save(next)
        _searchState.value = current.copy(savedSearches = next)
    }

    fun removeSaved(name: String) {
        val next = _searchState.value.savedSearches.filterNot { it.name == name }
        savedSearchStore.save(next)
        _searchState.value = _searchState.value.copy(savedSearches = next)
    }

    fun applySaved(saved: SavedSearch) {
        _searchState.value = _searchState.value.copy(facets = saved.facets)
        search(saved.query)
    }
}
