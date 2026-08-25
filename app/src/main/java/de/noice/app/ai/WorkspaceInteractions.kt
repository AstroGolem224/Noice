package de.noice.app.ai

import de.noice.app.data.DerivedTextPersistencePolicy
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.WorkspaceEntity
import java.util.UUID

data class BrainstormExpansionEntities(
    val nodes: List<IdeaNodeEntity>,
    val edges: List<IdeaEdgeEntity>,
)

data class UserDecisionOption(
    val node: IdeaNodeEntity,
    val edge: IdeaEdgeEntity,
)

object WorkspaceInteractions {
    fun setAccepted(node: IdeaNodeEntity, accepted: Boolean): IdeaNodeEntity =
        node.copy(accepted = accepted)

    fun editNode(node: IdeaNodeEntity, content: String): IdeaNodeEntity {
        val normalized = content.trim()
        require(normalized.isNotEmpty()) { "Knotentext darf nicht leer sein." }
        return node.copy(content = normalized)
    }

    fun addUserDecisionOption(
        workspace: WorkspaceEntity,
        nodes: List<IdeaNodeEntity>,
        content: String,
        id: String = UUID.randomUUID().toString(),
    ): UserDecisionOption {
        require(workspace.kind == "DECISION") {
            "Nutzeroptionen sind nur in Entscheidungsbäumen möglich."
        }
        val normalized = content.trim()
        require(normalized.isNotEmpty()) { "Option darf nicht leer sein." }
        val root = nodes.firstOrNull { it.type == "QUESTION" }
            ?: error("Entscheidungsbaum enthält keine Frage.")
        val node = IdeaNodeEntity(
            id = id,
            workspaceId = workspace.id,
            type = "OPTION",
            content = normalized,
            sourceEntryIds = "",
            generated = false,
            accepted = true,
            sortOrder = (nodes.maxOfOrNull { it.sortOrder } ?: -1) + 1,
        )
        return UserDecisionOption(
            node = node,
            edge = IdeaEdgeEntity(
                id = "$id:edge",
                workspaceId = workspace.id,
                fromNodeId = root.id,
                toNodeId = id,
                type = "OPTION",
            ),
        )
    }

    /**
     * Maps the model's local expansion IDs to fresh persistent IDs. Only the
     * returned entities may be inserted; the selected node is deliberately not
     * part of the result, so refinement is add-only by construction.
     */
    fun mapBrainstormExpansion(
        workspace: WorkspaceEntity,
        selectedNode: IdeaNodeEntity,
        existingNodes: List<IdeaNodeEntity>,
        existingEdges: List<IdeaEdgeEntity>,
        expansion: BrainstormExpansion,
        nodeId: (String) -> String = { UUID.randomUUID().toString() },
        edgeId: (Int) -> String = { UUID.randomUUID().toString() },
    ): BrainstormExpansionEntities {
        require(workspace.kind == "BRAINSTORM") {
            "Nur Gedankenlandkarten können raffiniert werden."
        }
        require(selectedNode.workspaceId == workspace.id && selectedNode in existingNodes) {
            "Der ausgewählte Knoten gehört nicht zu diesem Workspace."
        }
        require(selectedNode.accepted) {
            "Nur angenommene Knoten können raffiniert werden."
        }
        require(expansion.anchorNodeId == selectedNode.id) {
            "Die Erweiterung ist nicht am ausgewählten Knoten verankert."
        }

        val existingNodeIds = existingNodes.mapTo(mutableSetOf()) { it.id }
        val persistentIds = expansion.newNodes.associate { modelNode ->
            modelNode.id to nodeId(modelNode.id)
        }
        require(persistentIds.values.toSet().size == persistentIds.size) {
            "Neue Knoten-IDs müssen eindeutig sein."
        }
        require(persistentIds.values.none(existingNodeIds::contains)) {
            "Neue Knoten dürfen bestehende Knoten nicht überschreiben."
        }

        val nextSortOrder = (existingNodes.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val nodes = expansion.newNodes.mapIndexed { index, modelNode ->
            IdeaNodeEntity(
                id = persistentIds.getValue(modelNode.id),
                workspaceId = workspace.id,
                type = modelNode.type.name,
                content = modelNode.text,
                sourceEntryIds = modelNode.sourceIds.joinToString(DerivedTextPersistencePolicy.SOURCE_SEPARATOR),
                generated = true,
                accepted = true,
                sortOrder = nextSortOrder + index,
            )
        }
        val allowedModelIds = persistentIds.keys + selectedNode.id
        val existingEdgeIds = existingEdges.mapTo(mutableSetOf()) { it.id }
        val edges = expansion.newEdges.mapIndexed { index, modelEdge ->
            require(
                modelEdge.fromNodeId in allowedModelIds &&
                    modelEdge.toNodeId in allowedModelIds,
            ) {
                "Eine neue Kante verweist außerhalb der Erweiterung."
            }
            IdeaEdgeEntity(
                id = edgeId(index),
                workspaceId = workspace.id,
                fromNodeId = persistentIds[modelEdge.fromNodeId] ?: selectedNode.id,
                toNodeId = persistentIds[modelEdge.toNodeId] ?: selectedNode.id,
                type = modelEdge.type,
            )
        }
        require(edges.map { it.id }.toSet().size == edges.size) {
            "Neue Kanten-IDs müssen eindeutig sein."
        }
        require(edges.none { it.id in existingEdgeIds }) {
            "Neue Kanten dürfen bestehende Kanten nicht überschreiben."
        }
        return BrainstormExpansionEntities(nodes, edges)
    }
}

object WorkspaceMarkdownExporter {
    fun export(
        workspace: WorkspaceEntity,
        nodes: List<IdeaNodeEntity>,
        edges: List<IdeaEdgeEntity>,
    ): String = buildString {
        appendLine("# ${workspace.title}")
        appendLine()
        appendLine(
            if (workspace.kind == "DECISION") {
                "_Lokaler Entscheidungsbaum; die KI trifft keine Entscheidung._"
            } else {
                "_Lokale Gedankenlandkarte; KI-Vorschläge und Nutzerbeiträge sind gekennzeichnet._"
            },
        )
        appendLine()
        nodes.sortedBy { it.sortOrder }.forEach { node ->
            val author = if (node.generated) "KI-Vorschlag" else "Nutzerbeitrag"
            val status = if (node.accepted) "angenommen" else "verworfen"
            append("- ${if (node.accepted) "[x]" else "[ ]"} ")
            append("**${node.type} · $author · $status:** ${node.content}")
            val targets = edges
                .filter { it.fromNodeId == node.id }
                .mapNotNull { edge ->
                    nodes.firstOrNull { it.id == edge.toNodeId }
                        ?.let { target -> "${edge.type}: ${target.content}" }
                }
            if (targets.isNotEmpty()) append(" → ${targets.joinToString()}")
            appendLine()
        }
    }.trim()
}
