"""Read-only workspace graph canvas with panning and wheel zoom."""

from __future__ import annotations

from PySide6.QtCore import Qt
from PySide6.QtGui import QBrush, QColor, QPainter, QPainterPath, QPen, QWheelEvent
from PySide6.QtWidgets import QGraphicsScene, QGraphicsView

from ..repository import Workspace, workspace_graph_layout


class WorkspaceGraphicsView(QGraphicsView):
    """Read-only workspace canvas with mouse panning and wheel zoom."""

    def __init__(self) -> None:
        super().__init__()
        self.setObjectName("workspaceGraph")
        self.setScene(QGraphicsScene(self))
        self.setRenderHint(QPainter.Antialiasing)
        self.setDragMode(QGraphicsView.ScrollHandDrag)
        self.setTransformationAnchor(QGraphicsView.AnchorUnderMouse)
        self.setResizeAnchor(QGraphicsView.AnchorViewCenter)

    def wheelEvent(self, event: QWheelEvent) -> None:
        factor = 1.15 if event.angleDelta().y() > 0 else 1 / 1.15
        current = self.transform().m11()
        if 0.35 <= current * factor <= 2.8:
            self.scale(factor, factor)

    def show_workspace(self, workspace: Workspace | None) -> None:
        scene = self.scene()
        scene.clear()
        self.resetTransform()
        if not workspace:
            return
        positions = {
            position.node_id: (position.column * 260.0, position.row * 145.0)
            for position in workspace_graph_layout(workspace)
        }
        nodes = {node.id: node for node in workspace.nodes}
        line_pen = QPen(QColor("#9f8f78"), 2.2)
        for edge in sorted(
            workspace.edges,
            key=lambda value: (value.from_node_id, value.to_node_id, value.id),
        ):
            start = positions.get(edge.from_node_id)
            end = positions.get(edge.to_node_id)
            if not start or not end:
                continue
            scene.addLine(
                start[0] + 220,
                start[1] + 55,
                end[0],
                end[1] + 55,
                line_pen,
            )
        for node_id, (left, top) in positions.items():
            node = nodes[node_id]
            fill = "#342d24" if not node.accepted else "#4b3a16" if node.generated else "#542819"
            card = QPainterPath()
            card.addRoundedRect(left, top, 220, 110, 14, 14)
            scene.addPath(
                card,
                QPen(QColor("#d6a52f"), 1.2),
                QBrush(QColor(fill)),
            )
            label = scene.addText(
                f"{node.type_label}"
                f"{f' · Gewicht {node.criterion_weight}' if node.criterion_weight is not None else ''}"
                f" · {'KI' if node.generated else 'Nutzer'} · "
                f"{'angenommen' if node.accepted else 'verworfen'}\n{node.content}"
            )
            label.setDefaultTextColor(QColor("#fff8ec"))
            label.setTextWidth(196)
            label.setPos(left + 10, top + 8)
        scene.setSceneRect(scene.itemsBoundingRect().adjusted(-30, -30, 30, 30))
        if scene.items():
            self.fitInView(scene.sceneRect(), Qt.KeepAspectRatio)
