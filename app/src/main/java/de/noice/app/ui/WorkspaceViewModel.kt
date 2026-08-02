package de.noice.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.noice.app.Limits
import de.noice.app.NoiceApplication
import de.noice.app.ai.WorkspaceInteractions
import de.noice.app.ai.WorkspaceMarkdownExporter
import de.noice.app.data.CriterionWeightEntity
import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.WorkspaceEntity
import de.noice.app.time.AppClock
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WorkspaceViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val clock: AppClock = (application as NoiceApplication).container.clock
    private val container = (application as NoiceApplication).container
    private val featureDao = container.database.featureDao()
    private val aiFeatures = container.aiFeatureService
    private val aiRuns = container.aiRunController
    private val aiState = container.aiStateHolder

    val workspaces: StateFlow<List<WorkspaceEntity>> = featureDao.observeWorkspaces()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(Limits.STATE_FLOW_STOP_TIMEOUT_MS),
            emptyList(),
        )

    fun openWorkspace(value: WorkspaceEntity) {
        viewModelScope.launch {
            showWorkspace(value)
        }
    }

    fun deleteWorkspace(value: WorkspaceEntity) {
        viewModelScope.launch { featureDao.deleteWorkspace(value.id) }
    }

    fun setWorkspaceNodeAccepted(node: IdeaNodeEntity, accepted: Boolean) {
        mutateWorkspace(node.workspaceId) { workspace ->
            featureDao.upsertNode(WorkspaceInteractions.setAccepted(node, accepted))
            featureDao.upsertWorkspace(workspace.copy(updatedAt = clock.nowMillis()))
        }
    }

    fun editWorkspaceNode(node: IdeaNodeEntity, content: String) {
        mutateWorkspace(node.workspaceId) { workspace ->
            featureDao.upsertNode(WorkspaceInteractions.editNode(node, content))
            featureDao.upsertWorkspace(workspace.copy(updatedAt = clock.nowMillis()))
        }
    }

    fun addDecisionOption(workspace: WorkspaceEntity, content: String) {
        mutateWorkspace(workspace.id) { current ->
            val addition = WorkspaceInteractions.addUserDecisionOption(
                workspace = current,
                nodes = featureDao.nodes(current.id),
                content = content,
            )
            featureDao.upsertNode(addition.node)
            featureDao.upsertEdges(listOf(addition.edge))
            featureDao.upsertWorkspace(current.copy(updatedAt = clock.nowMillis()))
        }
    }

    fun setCriterionWeight(node: IdeaNodeEntity, weight: Int?) {
        if (node.type != "CRITERION" || weight?.let { it !in 0..MAX_CRITERION_WEIGHT } == true) return
        mutateWorkspace(node.workspaceId) { workspace ->
            if (weight == null) {
                featureDao.deleteCriterionWeight(node.id)
            } else {
                val existing = featureDao.criterionWeights(workspace.id)
                    .firstOrNull { it.criterionNodeId == node.id }
                featureDao.upsertCriterionWeight(
                    CriterionWeightEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        workspaceId = workspace.id,
                        criterionNodeId = node.id,
                        weight = weight,
                    ),
                )
            }
            featureDao.upsertWorkspace(workspace.copy(updatedAt = clock.nowMillis()))
        }
    }

    fun refineBrainstormNode(workspace: WorkspaceEntity, node: IdeaNodeEntity) {
        val editor = aiState.value as? AiUiState.WorkspaceEditor
        if (editor == null || editor.workspace.id != workspace.id || !node.accepted) return
        val token = aiRuns.begin(viewModelScope, "Idee raffinieren") ?: return
        aiState.value = editor.copy(refiningNodeId = node.id, errorMessage = null)
        aiRuns.track(
            viewModelScope.launch {
                try {
                    runCatching {
                        aiRuns.updatePhase(token, "Gemma 4 erzeugt und prüft neue Unterideen")
                        aiFeatures.refineBrainstormNode(workspace, node)
                    }.onSuccess {
                        showWorkspace(featureDao.workspace(workspace.id) ?: workspace)
                    }.onFailure { error ->
                        if (error is CancellationException) throw error
                        val latest = aiState.value as? AiUiState.WorkspaceEditor ?: editor
                        aiState.value = latest.copy(
                            refiningNodeId = null,
                            errorMessage = error.message
                                ?: "Die Idee konnte nicht raffiniert werden.",
                        )
                    }
                } finally {
                    aiRuns.finish(token)
                }
            },
        )
    }

    private fun mutateWorkspace(
        workspaceId: String,
        action: suspend (WorkspaceEntity) -> Unit,
    ) {
        viewModelScope.launch {
            runCatching {
                val workspace = featureDao.workspace(workspaceId)
                    ?: error("Workspace wurde nicht gefunden.")
                action(workspace)
                showWorkspace(featureDao.workspace(workspaceId) ?: workspace)
            }.onFailure { error ->
                aiState.value = AiUiState.Error(
                    "Workspace bearbeiten",
                    error.message ?: "Änderung konnte nicht gespeichert werden.",
                )
            }
        }
    }

    private suspend fun showWorkspace(value: WorkspaceEntity) {
        val nodes = featureDao.nodes(value.id)
        val edges = featureDao.edges(value.id)
        aiState.value = AiUiState.WorkspaceEditor(
            workspace = value,
            nodes = nodes,
            edges = edges,
            markdown = WorkspaceMarkdownExporter.export(value, nodes, edges),
            criterionWeights = featureDao.criterionWeights(value.id),
        )
    }

    private companion object {
        const val MAX_CRITERION_WEIGHT = 100
    }
}
