package de.noice.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.NoiceApplication
import de.noice.app.ai.AiFeatureResult
import de.noice.app.data.CleanupActionType
import de.noice.app.data.CriterionWeightEntity
import de.noice.app.data.DerivedTextEntity
import de.noice.app.data.EntryEntity
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.WorkspaceEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiUiState {
    data object Idle : AiUiState
    data class Result(val value: AiFeatureResult) : AiUiState
    data class WorkspaceEditor(
        val workspace: WorkspaceEntity,
        val nodes: List<IdeaNodeEntity>,
        val edges: List<IdeaEdgeEntity>,
        val markdown: String,
        val criterionWeights: List<CriterionWeightEntity> = emptyList(),
        val refiningNodeId: String? = null,
        val errorMessage: String? = null,
    ) : AiUiState
    data class Error(val feature: String, val message: String) : AiUiState
}

/**
 * Geteilter KI-Dialogzustand (P2): `AiViewModel` (Feature-Ergebnisse),
 * `WorkspaceViewModel` (Editor) und `EntryListViewModel` (abgeleitete Texte)
 * schreiben über den `AppContainer` hierhin, statt voneinander abzuhängen.
 */
class AiStateHolder {
    private val mutableState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val state: StateFlow<AiUiState> = mutableState.asStateFlow()

    var value: AiUiState
        get() = mutableState.value
        set(next) {
            mutableState.value = next
        }
}

class AiViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as NoiceApplication).container
    private val dao = container.database.entryDao()
    private val aiFeatures = container.aiFeatureService
    private val semanticSearch = container.semanticSearch
    private val cleanupActions = container.cleanupActions
    private val aiRuns = container.aiRunController
    private val aiStateHolder = container.aiStateHolder

    val aiState: StateFlow<AiUiState> = aiStateHolder.state
    val aiRunStatus: StateFlow<AiRunStatus?> = aiRuns.status
    private val entries: StateFlow<List<EntryEntity>> = dao.observeAll()
        .stateIn(
            viewModelScope,
            // Eagerly: Der P22-Cache soll wirklich gefüllt sein; mit
            // WhileSubscribed und ohne Collector bliebe er leer und jede
            // Essenz liefe in den DAO-Fallback (F46).
            SharingStarted.Eagerly,
            emptyList(),
        )

    fun summarize(entry: EntryEntity) =
        launchAiFeature(viewModelScope, aiRuns, aiStateHolder, "Zusammenfassung") { phase ->
            phase("Gemma 4 erzeugt und prüft die Kurzfassung")
            aiFeatures.summarize(entry)
        }

    fun suggestions(entry: EntryEntity) =
        launchAiFeature(viewModelScope, aiRuns, aiStateHolder, "Vorschläge") { phase ->
            phase("Gemma 4 entwickelt passende nächste Schritte")
            aiFeatures.suggestions(entry)
        }

    fun brainstorm(entry: EntryEntity) =
        launchAiFeature(viewModelScope, aiRuns, aiStateHolder, "Gedankenlandkarte") { phase ->
            phase("Gemma 4 erzeugt und prüft die Ideenstruktur")
            aiFeatures.brainstorm(entry)
        }

    fun decisionTree(entry: EntryEntity) =
        launchAiFeature(viewModelScope, aiRuns, aiStateHolder, "Entscheidungsbaum") { phase ->
            phase("Gemma 4 erzeugt und prüft Entscheidungszweige")
            aiFeatures.decision(entry)
        }

    fun condense(entry: EntryEntity) =
        launchAiFeature(viewModelScope, aiRuns, aiStateHolder, "Essenz") { phase ->
            phase("Ähnliche lokale Notizen auswählen")
            val candidates = entries.value.ifEmpty { dao.getAll() }
            val ranked = semanticSearch.search(
                "${entry.title} ${entry.transcript}",
                candidates,
            )
            phase("Gemma 4 erzeugt und prüft die Essenz")
            aiFeatures.cleanup(entry, candidates, ranked.entryIds)
        }

    fun condenseSelected(entry: EntryEntity, sourceIds: List<String>) =
        launchAiFeature(viewModelScope, aiRuns, aiStateHolder, "Essenz") { phase ->
            phase("Gewählte Quellen lokal prüfen")
            require(sourceIds.size in 1..CondenseSelection.MAX_ADDITIONAL_SOURCES) {
                "Wähle mindestens eine und höchstens " +
                    "${CondenseSelection.MAX_ADDITIONAL_SOURCES} weitere Quelle."
            }
            require(sourceIds.distinct().size == sourceIds.size && entry.id !in sourceIds) {
                "Die Quellenauswahl ist nicht eindeutig."
            }
            val selectedSources = sourceIds.map { id ->
                dao.getById(id) ?: error("Eine gewählte Quelle ist nicht mehr vorhanden.")
            }
            phase("Gemma 4 verdichtet ${selectedSources.size + 1} Quellen")
            aiFeatures.cleanupSelected(entry, selectedSources)
        }

    fun applyCleanupAction(essence: DerivedTextEntity, type: CleanupActionType) {
        viewModelScope.launch {
            runCatching { cleanupActions.apply(essence, type) }
                .onSuccess {
                    aiStateHolder.value = AiUiState.Result(
                        AiFeatureResult(
                            title = "Aktion bestätigt",
                            content = when (type) {
                                CleanupActionType.KEEP ->
                                    "Die Quellen bleiben unverändert erhalten."
                                CleanupActionType.MERGE ->
                                    "Die separate Essenz bleibt erhalten; ihre Quellen wurden archiviert."
                                CleanupActionType.ARCHIVE ->
                                    "Die Quellen wurden archiviert."
                            },
                        ),
                    )
                }
                .onFailure {
                    aiStateHolder.value = AiUiState.Error(
                        "Notizen bereinigen",
                        it.message ?: "Die bestätigte Aktion konnte nicht gespeichert werden.",
                    )
                }
        }
    }

    fun undoCleanupAction(essence: DerivedTextEntity) {
        viewModelScope.launch {
            runCatching { cleanupActions.undo(essence.id) }
                .onSuccess { restored ->
                    aiStateHolder.value = AiUiState.Result(
                        AiFeatureResult(
                            title = "Rückgängig",
                            content = if (restored) {
                                "Typ, Text, Aufgabenstatus und Archivstatus aller Quellen wurden wiederhergestellt."
                            } else {
                                "Für diese Essenz ist keine aktive Aktion vorhanden."
                            },
                        ),
                    )
                }
                .onFailure {
                    aiStateHolder.value = AiUiState.Error(
                        "Rückgängig",
                        it.message ?: "Die Quellen konnten nicht wiederhergestellt werden.",
                    )
                }
        }
    }

    fun cancelAiGeneration() {
        aiRuns.cancel()
        val editor = aiStateHolder.value as? AiUiState.WorkspaceEditor
        if (editor?.refiningNodeId != null) {
            aiStateHolder.value = editor.copy(refiningNodeId = null)
        }
    }

    fun dismissAiState() {
        aiStateHolder.value = AiUiState.Idle
    }
}

/**
 * Gemeinsame Lauf-Mechanik der KI-Features: genau ein aktiver Lauf
 * (siehe [AiRunController]), Ergebnis landet im geteilten [AiStateHolder].
 */
private fun launchAiFeature(
    scope: CoroutineScope,
    aiRuns: AiRunController,
    aiState: AiStateHolder,
    label: String,
    action: suspend (setPhase: (String) -> Unit) -> AiFeatureResult,
) {
    val token = aiRuns.begin(scope, label) ?: return
    aiRuns.track(
        scope.launch {
            try {
                runCatching { action { phase -> aiRuns.updatePhase(token, phase) } }
                    .onSuccess { result ->
                        aiState.value = AiUiState.Result(
                            result.copy(
                                content = "✓ Dauerhaft lokal gespeichert.\n\n${result.content}",
                            ),
                        )
                    }
                    .onFailure { error ->
                        if (error is CancellationException) throw error
                        aiState.value = AiUiState.Error(
                            label,
                            error.message ?: "Die lokale KI konnte das Ergebnis nicht erzeugen.",
                        )
                    }
            } finally {
                aiRuns.finish(token)
            }
        },
    )
}
