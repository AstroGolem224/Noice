package de.noice.app.ai

import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity

data class WorkspaceNodePosition(
    val nodeId: String,
    val column: Int,
    val row: Int,
)

object WorkspaceGraphLayout {
    /**
     * Stable, cycle-safe layered layout. The result only depends on graph content
     * and persisted ordering; Android and Desktop use the same algorithm.
     */
    fun layout(
        nodes: List<IdeaNodeEntity>,
        edges: List<IdeaEdgeEntity>,
    ): List<WorkspaceNodePosition> {
        val byId = nodes.associateBy { it.id }
        val ordered = nodes.sortedWith(
            compareBy<IdeaNodeEntity>({ it.sortOrder }, { it.createdAt }, { it.id }),
        )
        val incoming = mutableMapOf<String, Int>().withDefault { 0 }
        val children = mutableMapOf<String, MutableList<String>>()
        edges.forEach { edge ->
            if (edge.fromNodeId in byId && edge.toNodeId in byId) {
                children.getOrPut(edge.fromNodeId) { mutableListOf() }.add(edge.toNodeId)
                incoming[edge.toNodeId] = incoming.getValue(edge.toNodeId) + 1
            }
        }
        val orderIndex = ordered.mapIndexed { index, node -> node.id to index }.toMap()
        children.values.forEach { values ->
            values.sortBy { orderIndex.getValue(it) }
        }

        val columnById = mutableMapOf<String, Int>()
        val queue = ArrayDeque<String>()
        ordered.filter { incoming.getValue(it.id) == 0 }.forEach {
            columnById[it.id] = 0
            queue.addLast(it.id)
        }
        fun drain() {
            while (queue.isNotEmpty()) {
                val parent = queue.removeFirst()
                val nextColumn = columnById.getValue(parent) + 1
                children[parent].orEmpty().forEach { child ->
                    if (child !in columnById) {
                        columnById[child] = nextColumn
                        queue.addLast(child)
                    }
                }
            }
        }
        drain()
        // Seed cyclic/disconnected components deterministically.
        ordered.forEach { node ->
            if (node.id !in columnById) {
                columnById[node.id] = 0
                queue.addLast(node.id)
                drain()
            }
        }

        val nextRow = mutableMapOf<Int, Int>().withDefault { 0 }
        return ordered.map { node ->
            val column = columnById.getValue(node.id)
            val row = nextRow.getValue(column)
            nextRow[column] = row + 1
            WorkspaceNodePosition(node.id, column, row)
        }
    }
}
