package de.noice.app.ai

import de.noice.app.data.IdeaNodeEntity
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.WorkspaceEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceInteractionsTest {
    private val workspace = WorkspaceEntity(
        id = "workspace",
        title = "Welche Option?",
        kind = "DECISION",
        sourceEntryIds = "note-1",
    )
    private val question = IdeaNodeEntity(
        id = "question",
        workspaceId = workspace.id,
        type = "QUESTION",
        content = "Welche Option?",
        sourceEntryIds = "note-1",
        generated = true,
        sortOrder = 0,
    )

    @Test
    fun generatedNodeCanBeRejectedAndAcceptedWithoutLosingAuthorship() {
        val rejected = WorkspaceInteractions.setAccepted(question, false)
        assertFalse(rejected.accepted)
        assertTrue(rejected.generated)
        assertTrue(WorkspaceInteractions.setAccepted(rejected, true).accepted)
    }

    @Test
    fun editingTrimsContentAndPreservesNodeMetadata() {
        val edited = WorkspaceInteractions.editNode(question, "  Neue Frage  ")
        assertEquals("Neue Frage", edited.content)
        assertEquals(question.id, edited.id)
        assertTrue(edited.generated)
    }

    @Test(expected = IllegalArgumentException::class)
    fun editingRejectsBlankContent() {
        WorkspaceInteractions.editNode(question, "   ")
    }

    @Test
    fun userDecisionOptionIsMarkedAsUserContentAndConnectedToQuestion() {
        val addition = WorkspaceInteractions.addUserDecisionOption(
            workspace = workspace,
            nodes = listOf(question),
            content = "  Option aus Nutzereingabe  ",
            id = "user-option",
        )
        assertEquals("Option aus Nutzereingabe", addition.node.content)
        assertFalse(addition.node.generated)
        assertTrue(addition.node.accepted)
        assertEquals(1, addition.node.sortOrder)
        assertEquals(question.id, addition.edge.fromNodeId)
        assertEquals(addition.node.id, addition.edge.toNodeId)
    }

    @Test
    fun markdownClearlyLabelsAiAndUserContentAndAcceptance() {
        val userOption = WorkspaceInteractions.addUserDecisionOption(
            workspace,
            listOf(question),
            "Selbst ergänzt",
            "user-option",
        )
        val rejectedQuestion = question.copy(accepted = false)
        val markdown = WorkspaceMarkdownExporter.export(
            workspace,
            listOf(rejectedQuestion, userOption.node),
            listOf(userOption.edge),
        )
        assertTrue(markdown.contains("KI-Vorschlag · verworfen"))
        assertTrue(markdown.contains("Nutzerbeitrag · angenommen"))
        assertTrue(markdown.contains("die KI trifft keine Entscheidung"))
    }

    @Test
    fun brainstormExpansionMapsLocalIdsAndKeepsExistingGraphUntouched() {
        val brainstorm = workspace.copy(kind = "BRAINSTORM", title = "Ideen")
        val anchor = question.copy(
            workspaceId = brainstorm.id,
            type = "SUB_IDEA",
            content = "Bestehende Idee",
        )
        val existingEdge = IdeaEdgeEntity(
            id = "old-edge",
            workspaceId = brainstorm.id,
            fromNodeId = anchor.id,
            toNodeId = anchor.id,
            type = "EXISTING",
        )
        val expansion = BrainstormExpansion(
            anchorNodeId = anchor.id,
            newNodes = listOf(
                BrainstormNode(
                    id = "model-a",
                    type = BrainstormNodeType.QUESTION,
                    text = "Was wäre der kleinste Test?",
                    sourceIds = listOf("note-1"),
                ),
                BrainstormNode(
                    id = "model-b",
                    type = BrainstormNodeType.NEXT_STEP,
                    text = "Prototyp bauen",
                    sourceIds = listOf("note-1"),
                ),
            ),
            newEdges = listOf(
                BrainstormEdge(anchor.id, "model-a", "EXPANDS"),
                BrainstormEdge("model-a", "model-b", "ENABLES"),
            ),
        )

        val mapped = WorkspaceInteractions.mapBrainstormExpansion(
            workspace = brainstorm,
            selectedNode = anchor,
            existingNodes = listOf(anchor),
            existingEdges = listOf(existingEdge),
            expansion = expansion,
            nodeId = { "persisted-$it" },
            edgeId = { "new-edge-$it" },
        )
        val persistedNodes = listOf(anchor) + mapped.nodes
        val persistedEdges = listOf(existingEdge) + mapped.edges

        assertEquals(anchor, persistedNodes.first())
        assertEquals(existingEdge, persistedEdges.first())
        assertEquals(
            listOf("persisted-model-a", "persisted-model-b"),
            mapped.nodes.map { it.id },
        )
        assertEquals(anchor.id, mapped.edges[0].fromNodeId)
        assertEquals("persisted-model-a", mapped.edges[0].toNodeId)
        assertEquals("persisted-model-a", mapped.edges[1].fromNodeId)
        assertEquals("persisted-model-b", mapped.edges[1].toNodeId)
        assertEquals(listOf(1, 2), mapped.nodes.map { it.sortOrder })
        assertTrue(mapped.nodes.all { it.generated && it.accepted })
    }

    @Test(expected = IllegalArgumentException::class)
    fun brainstormExpansionRejectsPersistentIdCollisionInsteadOfOverwriting() {
        val brainstorm = workspace.copy(kind = "BRAINSTORM")
        val anchor = question.copy(workspaceId = brainstorm.id, type = "SUB_IDEA")
        WorkspaceInteractions.mapBrainstormExpansion(
            workspace = brainstorm,
            selectedNode = anchor,
            existingNodes = listOf(anchor),
            existingEdges = emptyList(),
            expansion = BrainstormExpansion(
                anchorNodeId = anchor.id,
                newNodes = listOf(
                    BrainstormNode(
                        "model-a",
                        BrainstormNodeType.SUB_IDEA,
                        "Neue Idee",
                        listOf("note-1"),
                    ),
                ),
                newEdges = listOf(BrainstormEdge(anchor.id, "model-a", "EXPANDS")),
            ),
            nodeId = { anchor.id },
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectedBrainstormNodeCannotBeRefined() {
        val brainstorm = workspace.copy(kind = "BRAINSTORM")
        val anchor = question.copy(
            workspaceId = brainstorm.id,
            type = "SUB_IDEA",
            accepted = false,
        )
        WorkspaceInteractions.mapBrainstormExpansion(
            workspace = brainstorm,
            selectedNode = anchor,
            existingNodes = listOf(anchor),
            existingEdges = emptyList(),
            expansion = BrainstormExpansion(anchor.id, emptyList(), emptyList()),
        )
    }
}
