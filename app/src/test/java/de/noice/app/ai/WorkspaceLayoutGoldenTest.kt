package de.noice.app.ai

import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Paritäts-Golden-Test (P10): Android- und Desktop-Layout müssen für
 * denselben Graphen dieselben Positionen liefern. Die erwarteten Werte
 * teilen sich beide Seiten über `tests-shared/workspace_layout_golden.json`.
 */
class WorkspaceLayoutGoldenTest {
    @Test
    fun layoutMatchesSharedGoldenFile() {
        val file = File("../tests-shared/workspace_layout_golden.json")
        val root = StrictJson.parse(file.readText()) as JsonValue.Object
        val nodes = (root.values.getValue("nodes") as JsonValue.Array).values.map { raw ->
            val node = raw as JsonValue.Object
            IdeaNodeEntity(
                id = node.string("id"),
                workspaceId = "ws",
                type = "IDEA",
                content = node.string("id"),
                sourceEntryIds = "",
                generated = true,
                accepted = true,
                sortOrder = node.int("sortOrder"),
                createdAt = node.long("createdAt"),
            )
        }
        val edges = (root.values.getValue("edges") as JsonValue.Array).values.map { raw ->
            val edge = raw as JsonValue.Object
            IdeaEdgeEntity(
                workspaceId = "ws",
                fromNodeId = edge.string("from"),
                toNodeId = edge.string("to"),
                type = "EXPANDS",
            )
        }
        val expected = (root.values.getValue("expectedLayout") as JsonValue.Array).values.map { raw ->
            val position = raw as JsonValue.Object
            Triple(position.string("id"), position.int("column"), position.int("row"))
        }

        val actual = WorkspaceGraphLayout.layout(nodes, edges)
            .map { Triple(it.nodeId, it.column, it.row) }

        assertEquals(expected, actual)
    }

    private fun JsonValue.Object.string(key: String): String =
        (values.getValue(key) as JsonValue.StringValue).value

    private fun JsonValue.Object.int(key: String): Int =
        (values.getValue(key) as JsonValue.NumberValue).value.toInt()

    private fun JsonValue.Object.long(key: String): Long =
        (values.getValue(key) as JsonValue.NumberValue).value.toLong()
}
