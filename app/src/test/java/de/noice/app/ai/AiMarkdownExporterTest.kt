package de.noice.app.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiMarkdownExporterTest {
    private val question = BrainstormNode(
        id = "n1",
        type = BrainstormNodeType.QUESTION,
        text = "Womit beschäftigen?",
        sourceIds = listOf("entry-1"),
    )
    private val idea = BrainstormNode(
        id = "n2",
        type = BrainstormNodeType.SUB_IDEA,
        text = "Gartenprojekt",
        sourceIds = listOf("entry-1"),
    )

    @Test
    fun brainstormEdgesResolveTargetNodeText() {
        val graph = BrainstormGraph(
            title = "Ideen",
            nodes = listOf(question, idea),
            edges = listOf(BrainstormEdge(fromNodeId = "n1", toNodeId = "n2", type = "EXPANDS")),
        )

        val markdown = AiMarkdownExporter.brainstorm(graph)

        assertTrue(markdown.contains("- → Gartenprojekt [EXPANDS]"))
        assertFalse(markdown.contains("→ n2"))
    }

    @Test
    fun brainstormEdgesFallBackToRawIdForUnknownTargets() {
        val graph = BrainstormGraph(
            title = "Ideen",
            nodes = listOf(question),
            edges = listOf(BrainstormEdge(fromNodeId = "n1", toNodeId = "missing", type = "EXPANDS")),
        )

        val markdown = AiMarkdownExporter.brainstorm(graph)

        assertTrue(markdown.contains("- → missing [EXPANDS]"))
    }
}
