package de.noice.app.ai

import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkspaceGraphLayoutTest {
    private fun node(id: String, order: Int) = IdeaNodeEntity(
        id = id,
        workspaceId = "w",
        type = "IDEA",
        content = id,
        sourceEntryIds = "",
        generated = true,
        sortOrder = order,
        createdAt = order.toLong(),
    )

    @Test
    fun `layout is layered and independent of input order`() {
        val nodes = listOf(node("root", 0), node("left", 1), node("right", 2))
        val edges = listOf(
            IdeaEdgeEntity("e2", "w", "root", "right", "EXPANDS"),
            IdeaEdgeEntity("e1", "w", "root", "left", "EXPANDS"),
        )
        val expected = listOf(
            WorkspaceNodePosition("root", 0, 0),
            WorkspaceNodePosition("left", 1, 0),
            WorkspaceNodePosition("right", 1, 1),
        )

        assertEquals(expected, WorkspaceGraphLayout.layout(nodes, edges))
        assertEquals(expected, WorkspaceGraphLayout.layout(nodes.reversed(), edges.reversed()))
    }

    @Test
    fun `cycles and disconnected nodes are placed once`() {
        val nodes = listOf(node("a", 0), node("b", 1), node("orphan", 2))
        val edges = listOf(
            IdeaEdgeEntity("ab", "w", "a", "b", "EXPANDS"),
            IdeaEdgeEntity("ba", "w", "b", "a", "EXPANDS"),
        )

        assertEquals(
            listOf(
                WorkspaceNodePosition("a", 0, 0),
                WorkspaceNodePosition("b", 1, 0),
                WorkspaceNodePosition("orphan", 0, 1),
            ),
            WorkspaceGraphLayout.layout(nodes, edges),
        )
    }
}
