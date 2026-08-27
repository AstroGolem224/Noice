package de.noice.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.Limits
import de.noice.app.NoiceApplication
import de.noice.app.ai.AiFeatureResult
import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.DerivedTextPersistencePolicy
import de.noice.app.data.EntryDao
import de.noice.app.data.EntryEntity
import de.noice.app.data.EntryKind
import de.noice.app.data.EntryMarkEntity
import de.noice.app.data.EntryRevisionEntity
import de.noice.app.data.SpeechLanguage
import de.noice.app.text.TextMarkAnchors
import de.noice.app.text.TitleSuggester
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// TooManyFunctions: die Funktionszahl wächst featuregetrieben (P33-Verlauf);
// ein weiterer VM-Split wäre hier größerer Eingriff als Nutzen.
@Suppress("TooManyFunctions")
class EntryListViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NoiceApplication
    private val dao = app.database.entryDao()
    private val featureDao = app.database.featureDao()
    private val entryRepository = app.container.entryRepository
    private val entryFeatures = app.container.entryFeatures
    private val entryEditing = app.container.entryEditing
    private val semanticSearch = app.container.semanticSearch
    private val cleanupActions = app.container.cleanupActions
    private val aiState = app.container.aiStateHolder

    val entries: StateFlow<List<EntryEntity>> = dao.observeAll()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(Limits.STATE_FLOW_STOP_TIMEOUT_MS),
            emptyList(),
        )
    /** Sources of an active cleanup action can only be restored through Undo. */
    val cleanupLockedEntryIds: StateFlow<Set<String>> = dao.observeAll()
        .map {
            buildSet {
                featureDao.allCleanupActions()
                    .filter { action -> action.status == "ACTIVE" }
                    .forEach { action ->
                        featureDao.cleanupSnapshots(action.id).forEach { snapshot ->
                            add(snapshot.entryId)
                        }
                    }
            }
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(Limits.STATE_FLOW_STOP_TIMEOUT_MS),
            emptySet(),
        )
    val marks: StateFlow<List<EntryMarkEntity>> = featureDao.observeAllMarks()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(Limits.STATE_FLOW_STOP_TIMEOUT_MS),
            emptyList(),
        )
    val derivedTexts: StateFlow<List<DerivedTextEntity>> = featureDao.observeAllDerivedTexts()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(Limits.STATE_FLOW_STOP_TIMEOUT_MS),
            emptyList(),
        )
    private val pendingDeleteJobs = mutableMapOf<String, Job>()
    private val _pendingDeletes = MutableStateFlow<Map<String, EntryEntity>>(emptyMap())
    val pendingDeletes: StateFlow<Map<String, EntryEntity>> = _pendingDeletes.asStateFlow()

    /** Bearbeitungs-Historie des gerade im Editor geöffneten Eintrags (P33). */
    private val _revisions = MutableStateFlow<List<EntryRevisionEntity>>(emptyList())
    val revisions: StateFlow<List<EntryRevisionEntity>> = _revisions.asStateFlow()

    init {
        migrateLegacyAutoTitles(viewModelScope, dao)
    }

    fun setKind(entry: EntryEntity, kind: EntryKind) {
        viewModelScope.launch { entryRepository.setKind(entry, kind) }
    }

    fun toggleDone(entry: EntryEntity) {
        viewModelScope.launch { entryRepository.toggleTaskState(entry) }
    }

    fun togglePinned(entry: EntryEntity) {
        viewModelScope.launch { entryFeatures.togglePinned(entry) }
    }

    fun setTags(entry: EntryEntity, labels: Collection<String>) {
        viewModelScope.launch { entryFeatures.setTags(entry, labels) }
    }

    fun updateTaskMeta(entry: EntryEntity, priority: Int, dueDate: String?) {
        viewModelScope.launch { entryFeatures.updateTaskMeta(entry, priority, dueDate) }
    }

    fun updateTaskEntry(entry: EntryEntity, title: String, transcript: String, priority: Int, dueDate: String?) {
        viewModelScope.launch { entryEditing.updateTaskEntry(entry.id, title, transcript, priority, dueDate) }
    }

    fun updateEntry(entry: EntryEntity, title: String, transcript: String) {
        viewModelScope.launch {
            entryEditing.updateEntry(entry, title, transcript)
            dao.getById(entry.id)?.let { indexInBackground(listOf(it)) }
        }
    }

    fun createTextNote(title: String, text: String, language: SpeechLanguage) {
        viewModelScope.launch {
            entryRepository.createTextNote(title, text, language)
        }
    }

    fun restoreRevision(entryId: String, revisionId: String) {
        viewModelScope.launch {
            if (entryEditing.restoreRevision(entryId, revisionId)) {
                dao.getById(entryId)?.let { indexInBackground(listOf(it)) }
                loadRevisions(entryId)
            }
        }
    }

    fun restoreArchived(entryId: String) {
        viewModelScope.launch { entryFeatures.restoreArchived(entryId) }
    }

    fun archiveEntries(entryIds: Collection<String>) {
        viewModelScope.launch { entryFeatures.archiveEntries(entryIds) }
    }

    /**
     * Lädt die Bearbeitungs-Historie für das Verlauf-Sheet im Editor (P33).
     * Räumt zuvor synchron ab, damit nie fremde Revisionen aufblitzen.
     */
    fun loadRevisions(entryId: String) {
        _revisions.value = emptyList()
        viewModelScope.launch {
            _revisions.value = entryEditing.revisionsFor(entryId)
        }
    }

    /**
     * Hintergrund-Indexierung neuer/geänderter Einträge (P21). Liegt bewusst
     * hier und nicht im SearchViewModel: Die Indexierung ist ein Nebeneffekt
     * von Entry-Mutationen (derzeit `updateEntry`), das SearchViewModel bleibt
     * rein abfragend. Der Such-Service selbst gehört dem AppContainer.
     */
    private fun indexInBackground(changed: List<EntryEntity>) {
        if (!semanticSearch.isInstalled) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { semanticSearch.indexEntries(changed) }
        }
    }

    fun addMark(entry: EntryEntity, text: String, startOffset: Int, endOffset: Int) {
        viewModelScope.launch {
            runCatching { TextMarkAnchors.create(text, startOffset, endOffset) }
                .getOrNull()
                ?.let { anchor ->
                    featureDao.upsertMark(
                        EntryMarkEntity(
                            entryId = entry.id,
                            startOffset = anchor.startOffset,
                            endOffset = anchor.endOffset,
                            selectedText = anchor.selectedText,
                            prefixAnchor = anchor.prefix,
                            suffixAnchor = anchor.suffix,
                            sourceHash = anchor.sourceHash,
                        ),
                    )
                }
        }
    }

    fun deleteMark(mark: EntryMarkEntity) {
        viewModelScope.launch { featureDao.deleteMark(mark.id) }
    }

    /**
     * „Papierkorb light“: Der Eintrag verschwindet sofort aus der UI und
     * wird erst nach [Limits.UNDO_DELETE_WINDOW_MS] endgültig gelöscht;
     * `undoDelete` holt ihn innerhalb des Fensters zurück (P32).
     */
    fun delete(entry: EntryEntity) {
        pendingDeleteJobs[entry.id]?.cancel()
        // Einfüge-geordnete Map: Die zuletzt gelöschte Notiz steht am Ende,
        // damit die Undo-Snackbar sie (und nicht die zuletzt *bearbeitete*)
        // anbietet (F42).
        _pendingDeletes.value = _pendingDeletes.value + (entry.id to entry)
        pendingDeleteJobs[entry.id] = viewModelScope.launch {
            delay(Limits.UNDO_DELETE_WINDOW_MS)
            dao.delete(entry.id)
            pendingDeleteJobs.remove(entry.id)
            _pendingDeletes.value = _pendingDeletes.value - entry.id
        }
    }

    fun undoDelete(entryId: String) {
        pendingDeleteJobs.remove(entryId)?.cancel()
        _pendingDeletes.value = _pendingDeletes.value - entryId
    }

    /**
     * Öffnet einen abgeleiteten Text samt Quellen im KI-Ergebnisdialog. Der
     * Dialogzustand gehört dem geteilten [AiStateHolder] aus dem Container,
     * damit kein ViewModel vom AiViewModel abhängen muss.
     */
    fun openDerived(value: DerivedTextEntity) {
        viewModelScope.launch {
            val sourceIds = value.sourceEntryIds
                .split(DerivedTextPersistencePolicy.SOURCE_SEPARATOR)
                .filter { it.isNotBlank() }
            val sources = sourceIds.mapNotNull { dao.getById(it) }
            val content = buildString {
                append(value.content)
                if (sources.isNotEmpty()) {
                    appendLine()
                    appendLine()
                    appendLine("---")
                    appendLine()
                    appendLine("## Vollständige Quellen")
                    sources.forEach { source ->
                        appendLine()
                        appendLine("### ${source.title}")
                        appendLine(source.transcript)
                    }
                }
            }
            aiState.value = AiUiState.Result(
                AiFeatureResult(
                    title = when (value.kind) {
                        "SUMMARY" -> "Zusammenfassung"
                        "SUGGESTIONS" -> "Vorschläge"
                        else -> "Essenz"
                    },
                    content = content,
                ),
            )
        }
    }

    fun deleteDerived(value: DerivedTextEntity) {
        viewModelScope.launch { featureDao.deleteDerivedText(value.id) }
    }
}

/** Einmalige Migration automatisch vergebener Legacy-Titel beim Start. */
private fun migrateLegacyAutoTitles(scope: CoroutineScope, dao: EntryDao) {
    scope.launch {
        dao.getAll().forEach { entry ->
            val migrated = TitleSuggester.migrateLegacyAutoTitle(
                title = entry.title,
                transcript = entry.transcript,
                language = entry.language,
                createdAt = entry.createdAt,
            ) ?: return@forEach
            if (migrated != entry.title) {
                dao.update(entry.copy(title = migrated))
            }
        }
    }
}
