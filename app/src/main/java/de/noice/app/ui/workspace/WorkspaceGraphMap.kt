package de.noice.app.ui.workspace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.noice.app.R
import de.noice.app.ai.WorkspaceGraphLayout
import de.noice.app.data.IdeaEdgeEntity
import de.noice.app.data.IdeaNodeEntity

@Composable
internal fun WorkspaceGraphMap(
    nodes: List<IdeaNodeEntity>,
    edges: List<IdeaEdgeEntity>,
) {
    val positions = remember(nodes, edges) { WorkspaceGraphLayout.layout(nodes, edges) }
    val byId = remember(nodes) { nodes.associateBy { it.id } }
    val positionById = remember(positions) { positions.associateBy { it.nodeId } }
    var scale by remember { mutableStateOf(0.78f) }
    var translation by remember { mutableStateOf(Offset(12f, 16f)) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(0.45f, 2.2f)
        translation += panChange
    }
    val maxColumn = positions.maxOfOrNull { it.column } ?: 0
    val maxRow = positions.maxOfOrNull { it.row } ?: 0
    val canvasWidth = 245f + maxColumn * 260f
    val canvasHeight = 115f + maxRow * 140f
    val edgeColor = MaterialTheme.colorScheme.outline
    val aiColor = MaterialTheme.colorScheme.secondaryContainer
    val userColor = MaterialTheme.colorScheme.tertiaryContainer
    val rejectedColor = MaterialTheme.colorScheme.surfaceVariant
    val textColor = MaterialTheme.colorScheme.onSurface
    val nodeAiLabel = stringResource(R.string.chat_ai)
    val nodeUserLabel = stringResource(R.string.map_node_user)
    val nodeAcceptedLabel = stringResource(R.string.map_node_accepted)
    val nodeRejectedLabel = stringResource(R.string.map_node_rejected)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.map_hint),
            style = MaterialTheme.typography.bodySmall,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(350.dp)
                .clipToBounds()
                .transformable(transformState),
        ) {
            Canvas(
                modifier = Modifier
                    .size(canvasWidth.dp, canvasHeight.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = translation.x
                        translationY = translation.y
                        transformOrigin = TransformOrigin(0f, 0f)
                    },
            ) {
                val columnWidth = 260.dp.toPx()
                val rowHeight = 140.dp.toPx()
                val nodeWidth = 220.dp.toPx()
                val nodeHeight = 110.dp.toPx()
                fun center(nodeId: String): Offset? = positionById[nodeId]?.let {
                    Offset(
                        it.column * columnWidth + nodeWidth / 2f,
                        it.row * rowHeight + nodeHeight / 2f,
                    )
                }
                edges.sortedWith(compareBy({ it.fromNodeId }, { it.toNodeId }, { it.id }))
                    .forEach { edge ->
                        val from = center(edge.fromNodeId) ?: return@forEach
                        val to = center(edge.toNodeId) ?: return@forEach
                        drawLine(
                            color = edgeColor,
                            start = Offset(from.x + nodeWidth / 2f, from.y),
                            end = Offset(to.x - nodeWidth / 2f, to.y),
                            strokeWidth = 2.dp.toPx(),
                        )
                    }
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = textColor.toArgb()
                }
                positions.forEach { position ->
                    val node = byId.getValue(position.nodeId)
                    val left = position.column * columnWidth
                    val top = position.row * rowHeight
                    drawRoundRect(
                        color = when {
                            !node.accepted -> rejectedColor
                            node.generated -> aiColor
                            else -> userColor
                        },
                        topLeft = Offset(left, top),
                        size = androidx.compose.ui.geometry.Size(nodeWidth, nodeHeight),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                            16.dp.toPx(),
                            16.dp.toPx(),
                        ),
                    )
                    paint.textSize = 13.sp.toPx()
                    paint.isFakeBoldText = true
                    drawContext.canvas.nativeCanvas.drawText(
                        "${node.type} · ${if (node.generated) nodeAiLabel else nodeUserLabel} · " +
                            if (node.accepted) nodeAcceptedLabel else nodeRejectedLabel,
                        left + 12.dp.toPx(),
                        top + 23.dp.toPx(),
                        paint,
                    )
                    paint.textSize = 15.sp.toPx()
                    paint.isFakeBoldText = false
                    wrapGraphText(node.content, 27, 3).forEachIndexed { index, line ->
                        drawContext.canvas.nativeCanvas.drawText(
                            line,
                            left + 12.dp.toPx(),
                            top + 50.dp.toPx() + index * 19.dp.toPx(),
                            paint,
                        )
                    }
                }
            }
        }
        TextButton(onClick = {
            scale = 0.78f
            translation = Offset(12f, 16f)
        }) {
            Text(stringResource(R.string.map_reset_view))
        }
    }
}

internal fun wrapGraphText(value: String, width: Int, lines: Int): List<String> {
    val words = value.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    val result = mutableListOf<String>()
    var current = ""
    for (word in words) {
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (candidate.length <= width) {
            current = candidate
        } else {
            if (current.isNotEmpty()) result += current
            current = word.take(width)
            if (result.size == lines) break
        }
    }
    if (result.size < lines && current.isNotEmpty()) result += current
    if (result.size == lines && words.joinToString(" ").length > result.sumOf { it.length }) {
        result[result.lastIndex] = result.last().take((width - 1).coerceAtLeast(1)) + "…"
    }
    return result.take(lines)
}
