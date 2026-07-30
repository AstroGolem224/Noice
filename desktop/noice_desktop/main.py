from __future__ import annotations

import sys
import re
from datetime import datetime
from pathlib import Path

from PySide6.QtCore import QSize, QThread, QTimer, Qt, Signal
from PySide6.QtGui import QBrush, QColor, QIcon, QPainter, QPainterPath, QPen
from PySide6.QtWidgets import (
    QApplication,
    QCheckBox,
    QFrame,
    QFileDialog,
    QGraphicsScene,
    QGraphicsView,
    QHBoxLayout,
    QLabel,
    QLineEdit,
    QListWidget,
    QListWidgetItem,
    QMainWindow,
    QMessageBox,
    QPushButton,
    QSizePolicy,
    QSplitter,
    QStackedWidget,
    QTabBar,
    QTabWidget,
    QTextEdit,
    QTreeWidget,
    QTreeWidgetItem,
    QVBoxLayout,
    QWidget,
)

from .repository import (
    NoiceRepository,
    Note,
    OutlineNode,
    Workspace,
    group_notes_by_local_date,
    local_date_label,
    workspace_outline,
    workspace_graph_layout,
)


PROJECT_DIR = Path(__file__).resolve().parents[1]
ICON_PATH = PROJECT_DIR / "assets" / "noice-desktop.png"

MARKDOWN_STYLESHEET = """
    body {
        color: #fff8ec;
        font-family: "IBM Plex Sans", "Inter", "Noto Sans", sans-serif;
        font-size: 15px;
        line-height: 1.5;
    }
    h1 {
        color: #fff8ec;
        font-size: 26px;
        font-weight: 600;
        margin-top: 4px;
        margin-bottom: 14px;
    }
    h2 {
        color: #ffd447;
        font-size: 20px;
        font-weight: 600;
        margin-top: 18px;
        margin-bottom: 8px;
    }
    h3 {
        color: #f4b83f;
        font-size: 16px;
        font-weight: 600;
        margin-top: 14px;
        margin-bottom: 6px;
    }
    p { margin-top: 4px; margin-bottom: 10px; }
    li { margin-bottom: 5px; }
    hr { color: #5a4b38; margin-top: 14px; margin-bottom: 14px; }
    code {
        color: #ffe9a6;
        background-color: #342d24;
        font-family: monospace;
    }
    a { color: #ffd447; }
"""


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

    def wheelEvent(self, event) -> None:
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


class RefreshThread(QThread):
    loaded = Signal(object, str)
    failed = Signal(str)

    def __init__(self, repository: NoiceRepository) -> None:
        super().__init__()
        self.repository = repository

    def run(self) -> None:
        try:
            notes, status = self.repository.refresh()
            self.loaded.emit(notes, status)
        except Exception as error:
            self.failed.emit(str(error))


class NoteListItem(QWidget):
    def __init__(self, note: Note) -> None:
        super().__init__()
        self.setAttribute(Qt.WA_TransparentForMouseEvents)
        layout = QVBoxLayout(self)
        layout.setContentsMargins(14, 11, 14, 11)
        layout.setSpacing(5)

        chat_count = sum(message.role == "user" for message in note.chat_messages)
        chat_meta = f"  ·  {chat_count} Gespräch" if chat_count else ""
        created_time = datetime.fromtimestamp(note.created_at / 1000).strftime("%H:%M")
        meta = QLabel(
            f"{note.kind_label.upper()}  ·  {created_time}  ·  "
            f"{note.duration_label}{chat_meta}"
        )
        meta.setObjectName("noteMeta")
        layout.addWidget(meta)

        title = QLabel(note.title or "Ohne Titel")
        title.setObjectName("noteTitle")
        title.setWordWrap(True)
        title.setMaximumHeight(44)
        title.setToolTip(note.title)
        layout.addWidget(title)

        full_preview = " ".join(note.transcript.split())
        preview = full_preview
        if len(preview) > 96:
            preview = preview[:93].rsplit(" ", 1)[0] + " …"
        excerpt = QLabel(preview)
        excerpt.setObjectName("notePreview")
        excerpt.setWordWrap(True)
        excerpt.setMaximumHeight(36)
        excerpt.setToolTip(full_preview)
        layout.addWidget(excerpt)


class DateSectionHeader(QPushButton):
    def __init__(self, label: str, count: int, expanded: bool) -> None:
        marker = "▾" if expanded else "▸"
        noun = "Eintrag" if count == 1 else "Einträge"
        super().__init__(f"{marker}  {label}   ·   {count} {noun}")
        self.setObjectName("dateSection")
        self.setCursor(Qt.PointingHandCursor)


class DateGroupedNoteList(QListWidget):
    noteSelected = Signal(object)
    noteActivated = Signal(str)

    ITEM_TYPE_ROLE = Qt.UserRole + 1
    NOTE_ID_ROLE = Qt.UserRole + 2
    DATE_ROLE = Qt.UserRole + 3

    def __init__(self, compact: bool = False) -> None:
        super().__init__()
        self.compact = compact
        self.notes_by_id: dict[str, Note] = {}
        self.expanded_dates: dict[str, bool] = {}
        self.filtered_notes: list[Note] = []
        self.setObjectName("noteList")
        self.setSpacing(6)
        self.setHorizontalScrollBarPolicy(Qt.ScrollBarAlwaysOff)
        self.currentItemChanged.connect(self._emit_selection)
        self.itemDoubleClicked.connect(self._emit_activation)

    def set_notes(self, notes: list[Note], preferred_id: str | None = None) -> None:
        previous = preferred_id or (self.selected_note().id if self.selected_note() else None)
        self.filtered_notes = notes
        self.notes_by_id = {note.id: note for note in notes}
        self.blockSignals(True)
        self.clear()
        today_key = datetime.now().date().isoformat()
        preferred_item: QListWidgetItem | None = None
        first_note_item: QListWidgetItem | None = None

        for local_date, grouped_notes in group_notes_by_local_date(notes):
            date_key = local_date.isoformat()
            expanded = self.expanded_dates.setdefault(date_key, date_key == today_key)
            header = QListWidgetItem()
            header.setData(self.ITEM_TYPE_ROLE, "date")
            header.setData(self.DATE_ROLE, date_key)
            header.setFlags(Qt.NoItemFlags)
            header_widget = DateSectionHeader(
                local_date_label(local_date),
                len(grouped_notes),
                expanded,
            )
            header_widget.clicked.connect(
                lambda _checked=False, key=date_key: self.toggle_date(key)
            )
            header.setSizeHint(QSize(max(260, self.viewport().width() - 10), 38))
            self.addItem(header)
            self.setItemWidget(header, header_widget)

            if not expanded:
                continue
            for note in grouped_notes:
                item = QListWidgetItem()
                item.setData(self.ITEM_TYPE_ROLE, "note")
                item.setData(self.NOTE_ID_ROLE, note.id)
                widget = NoteListItem(note)
                width = max(260, self.viewport().width() - 10)
                widget.setFixedWidth(width)
                widget.layout().activate()
                height = widget.sizeHint().height()
                if self.compact:
                    height = min(height, 112)
                item.setSizeHint(QSize(width, height))
                self.addItem(item)
                self.setItemWidget(item, widget)
                first_note_item = first_note_item or item
                if note.id == previous:
                    preferred_item = item

        target = preferred_item or first_note_item
        if target:
            self.setCurrentItem(target)
        self.blockSignals(False)
        self._emit_selection(self.currentItem(), None)

    def toggle_date(self, date_key: str) -> None:
        selected_id = self.selected_note().id if self.selected_note() else None
        self.expanded_dates[date_key] = not self.expanded_dates.get(date_key, False)
        self.set_notes(self.filtered_notes, selected_id)

    def selected_note(self) -> Note | None:
        item = self.currentItem()
        if not item or item.data(self.ITEM_TYPE_ROLE) != "note":
            return None
        return self.notes_by_id.get(item.data(self.NOTE_ID_ROLE))

    def select_note(self, note_id: str) -> bool:
        note = self.notes_by_id.get(note_id)
        if not note:
            return False
        date_key = note.local_date.isoformat()
        self.expanded_dates[date_key] = True
        self.set_notes(self.filtered_notes, note_id)
        return True

    def _emit_selection(
        self,
        current: QListWidgetItem | None,
        _previous: QListWidgetItem | None,
    ) -> None:
        note = None
        if current and current.data(self.ITEM_TYPE_ROLE) == "note":
            note = self.notes_by_id.get(current.data(self.NOTE_ID_ROLE))
        self.noteSelected.emit(note)

    def _emit_activation(self, item: QListWidgetItem) -> None:
        if item.data(self.ITEM_TYPE_ROLE) != "note":
            return
        note_id = item.data(self.NOTE_ID_ROLE)
        if note_id in self.notes_by_id:
            self.noteActivated.emit(note_id)


class OverlayWindow(QWidget):
    openInMain = Signal(str)

    def __init__(self) -> None:
        # A parented Qt.Tool is only guaranteed to stay above its transient
        # parent on several Linux window managers. Keep the overlay as its own
        # top-level window so WindowStaysOnTopHint applies globally.
        super().__init__(None, Qt.Tool | Qt.WindowStaysOnTopHint)
        self.all_notes: list[Note] = []
        self.setObjectName("overlay")
        self.setWindowTitle("Noice Mini")
        self.setWindowIcon(QIcon(str(ICON_PATH)))
        self.resize(390, 560)
        self.setMinimumSize(320, 360)

        layout = QVBoxLayout(self)
        layout.setContentsMargins(14, 14, 14, 14)
        heading = QHBoxLayout()
        title = QLabel("NOICE MINI")
        title.setObjectName("overlayTitle")
        heading.addWidget(title)
        self.pin = QCheckBox("Immer oben")
        self.pin.setChecked(True)
        self.pin.toggled.connect(self._set_always_on_top)
        heading.addStretch(1)
        heading.addWidget(self.pin)
        layout.addLayout(heading)

        self.search = QLineEdit()
        self.search.setPlaceholderText("Notizen durchsuchen …")
        self.search.setClearButtonEnabled(True)
        self.search.textChanged.connect(lambda _text: self._apply_filter())
        layout.addWidget(self.search)

        self.note_list = DateGroupedNoteList(compact=True)
        self.note_list.noteActivated.connect(self._open_id)
        layout.addWidget(self.note_list, 1)

        actions = QHBoxLayout()
        copy_button = QPushButton("Kopieren")
        copy_button.setObjectName("secondaryButton")
        copy_button.clicked.connect(self._copy)
        actions.addWidget(copy_button)
        open_button = QPushButton("Im Hauptfenster")
        open_button.setObjectName("primaryButton")
        open_button.clicked.connect(self._open)
        actions.addWidget(open_button)
        layout.addLayout(actions)

    def set_notes(self, notes: list[Note]) -> None:
        selected = self.note_list.selected_note()
        self.all_notes = notes
        self._apply_filter(selected.id if selected else None)

    def _apply_filter(self, preferred_id: str | None = None) -> None:
        query = self.search.text().strip().casefold()
        filtered = [
            note
            for note in self.all_notes
            if not query
            or query in note.title.casefold()
            or query in note.transcript.casefold()
        ]
        self.note_list.set_notes(filtered, preferred_id)

    def _copy(self) -> None:
        note = self.note_list.selected_note()
        if note:
            QApplication.clipboard().setText(note.transcript)

    def _open(self) -> None:
        note = self.note_list.selected_note()
        if note:
            self._open_id(note.id)

    def _open_id(self, note_id: str) -> None:
        self.openInMain.emit(note_id)

    def _set_always_on_top(self, enabled: bool) -> None:
        geometry = self.geometry()
        was_visible = self.isVisible()
        flags = self.windowFlags()
        if enabled:
            flags |= Qt.WindowStaysOnTopHint
        else:
            flags &= ~Qt.WindowStaysOnTopHint
        self.setWindowFlags(flags)
        self.setGeometry(geometry)
        if was_visible:
            self.show()
            self.raise_()
            if enabled:
                self.activateWindow()


class MainWindow(QMainWindow):
    def __init__(self) -> None:
        super().__init__()
        self.repository = NoiceRepository()
        self.all_notes: list[Note] = []
        self.visible_notes: list[Note] = []
        self.refresh_thread: RefreshThread | None = None
        self.overlay = OverlayWindow()
        self.overlay.openInMain.connect(self._open_from_overlay)

        self.setWindowTitle("Noice · Letzte Notizen")
        self.setWindowIcon(QIcon(str(ICON_PATH)))
        self.resize(1180, 760)
        self.setMinimumSize(900, 540)
        self._build_ui()
        self._apply_style()

        cached = self.repository.read_cached()
        if cached:
            self._set_notes(cached, "PC-Cache wird aktualisiert …")
        self.refresh()

        self.timer = QTimer(self)
        self.timer.timeout.connect(self.refresh)
        self.timer.start(30_000)

    def _build_ui(self) -> None:
        root = QSplitter(Qt.Horizontal)
        root.setChildrenCollapsible(False)
        self.setCentralWidget(root)

        sidebar = QFrame()
        sidebar.setObjectName("sidebar")
        sidebar_layout = QVBoxLayout(sidebar)
        sidebar_layout.setContentsMargins(22, 22, 18, 20)
        sidebar_layout.setSpacing(12)

        brand_row = QHBoxLayout()
        icon = QLabel()
        icon.setPixmap(QIcon(str(ICON_PATH)).pixmap(46, 46))
        brand_row.addWidget(icon)
        brand = QVBoxLayout()
        app_name = QLabel("NOICE")
        app_name.setObjectName("brand")
        subtitle = QLabel("Deine letzten Gedanken")
        subtitle.setObjectName("subtitle")
        brand.addWidget(app_name)
        brand.addWidget(subtitle)
        brand_row.addLayout(brand, 1)
        sidebar_layout.addLayout(brand_row)

        self.kind_tabs = QTabBar()
        self.kind_tabs.setObjectName("kindTabs")
        self.kind_tabs.setExpanding(True)
        for label, kind in (
            ("Alle", "ALL"),
            ("Inbox", "INBOX"),
            ("Notizen", "NOTE"),
            ("Tasks", "TASK"),
            ("Träume", "DREAM"),
        ):
            index = self.kind_tabs.addTab(label)
            self.kind_tabs.setTabData(index, kind)
        self.kind_tabs.currentChanged.connect(lambda _index: self._apply_filters())
        sidebar_layout.addWidget(self.kind_tabs)

        controls = QHBoxLayout()
        self.overlay_button = QPushButton("Mini-Overlay")
        self.overlay_button.setObjectName("secondaryButton")
        self.overlay_button.clicked.connect(self._show_overlay)
        controls.addWidget(self.overlay_button)
        self.refresh_button = QPushButton("Aktualisieren")
        self.refresh_button.setObjectName("secondaryButton")
        self.refresh_button.clicked.connect(self.refresh)
        controls.addStretch(1)
        controls.addWidget(self.refresh_button)
        sidebar_layout.addLayout(controls)

        self.search = QLineEdit()
        self.search.setPlaceholderText("Titel und Text durchsuchen …")
        self.search.setClearButtonEnabled(True)
        self.search.textChanged.connect(lambda _text: self._apply_filters())
        sidebar_layout.addWidget(self.search)

        self.list_heading = QLabel("TIMELINE")
        self.list_heading.setObjectName("sectionHeading")
        sidebar_layout.addWidget(self.list_heading)

        self.note_list = DateGroupedNoteList()
        self.note_list.noteSelected.connect(self._show_selected)
        sidebar_layout.addWidget(self.note_list, 1)

        self.status = QLabel("Noch nicht synchronisiert")
        self.status.setObjectName("status")
        self.status.setWordWrap(True)
        sidebar_layout.addWidget(self.status)

        detail = QFrame()
        detail.setObjectName("detail")
        detail_layout = QVBoxLayout(detail)
        detail_layout.setContentsMargins(36, 30, 36, 30)
        detail_layout.setSpacing(12)

        self.kind_label = QLabel("LETZTE NOTIZ")
        self.kind_label.setObjectName("detailKind")
        detail_layout.addWidget(self.kind_label)

        self.title_stack = QStackedWidget()
        self.title_stack.setObjectName("titleStack")
        self.title_label = QLabel("Telefon verbinden und aktualisieren")
        self.title_label.setObjectName("detailTitle")
        self.title_label.setWordWrap(True)
        self.title_label.setTextInteractionFlags(Qt.TextSelectableByMouse)
        self.title_edit = QLineEdit("Telefon verbinden und aktualisieren")
        self.title_edit.setObjectName("detailTitleEdit")
        self.title_stack.addWidget(self.title_label)
        self.title_stack.addWidget(self.title_edit)
        self.title_stack.setCurrentWidget(self.title_label)
        self.title_stack.setMinimumHeight(76)
        self.title_stack.setMaximumHeight(108)
        detail_layout.addWidget(self.title_stack)

        self.meta_label = QLabel("Noice liest ausschließlich lokale Daten über USB.")
        self.meta_label.setObjectName("detailMeta")
        self.meta_label.setWordWrap(True)
        detail_layout.addWidget(self.meta_label)

        self.raw_toggle = QCheckBox("Live-Rohtext anzeigen")
        self.raw_toggle.setVisible(False)
        self.raw_toggle.toggled.connect(self._render_text)
        detail_layout.addWidget(self.raw_toggle)

        actions = QHBoxLayout()
        self.copy_button = QPushButton("Kopieren")
        self.copy_button.setObjectName("secondaryButton")
        self.copy_button.clicked.connect(self._copy_text)
        actions.addWidget(self.copy_button)
        self.export_button = QPushButton("Export")
        self.export_button.setObjectName("secondaryButton")
        self.export_button.clicked.connect(self._export_note)
        actions.addWidget(self.export_button)
        self.edit_button = QPushButton("Bearbeiten")
        self.edit_button.setObjectName("primaryButton")
        self.edit_button.clicked.connect(self._start_edit)
        actions.addWidget(self.edit_button)
        self.cancel_button = QPushButton("Abbrechen")
        self.cancel_button.setObjectName("secondaryButton")
        self.cancel_button.clicked.connect(self._cancel_edit)
        self.cancel_button.setVisible(False)
        actions.addWidget(self.cancel_button)
        self.save_button = QPushButton("Speichern")
        self.save_button.setObjectName("primaryButton")
        self.save_button.clicked.connect(self._save_edit)
        self.save_button.setVisible(False)
        actions.addWidget(self.save_button)
        self.chat_button = QPushButton("Gespräch anzeigen")
        self.chat_button.setObjectName("secondaryButton")
        self.chat_button.clicked.connect(self._show_chat)
        self.chat_button.setVisible(False)
        actions.addWidget(self.chat_button)
        actions.addStretch(1)
        detail_layout.addLayout(actions)

        self.detail_tabs = QTabWidget()
        self.detail_tabs.setObjectName("detailTabs")

        self.text_view = QTextEdit()
        self.text_view.setObjectName("noteText")
        self.text_view.setReadOnly(True)
        self.text_view.setSizePolicy(QSizePolicy.Expanding, QSizePolicy.Expanding)
        self.text_view.setText(
            "Die vollständige Notiz erscheint hier. Das Fenster ist frei skalierbar, "
            "und lange Texte lassen sich vollständig durchscrollen."
        )
        self.detail_tabs.addTab(self.text_view, "Notiz")

        derived_tab = QWidget()
        derived_layout = QVBoxLayout(derived_tab)
        derived_layout.setContentsMargins(10, 12, 10, 10)
        self.derived_list = QListWidget()
        self.derived_list.setObjectName("artifactList")
        self.derived_list.setMaximumHeight(125)
        self.derived_list.currentItemChanged.connect(self._show_derived_artifact)
        derived_layout.addWidget(self.derived_list)
        self.derived_meta = QLabel("Keine abgeleiteten KI-Inhalte für diese Notiz.")
        self.derived_meta.setObjectName("artifactMeta")
        self.derived_meta.setWordWrap(True)
        derived_layout.addWidget(self.derived_meta)
        self.derived_view = QTextEdit()
        self.derived_view.setObjectName("artifactView")
        self.derived_view.setReadOnly(True)
        self.derived_view.document().setDefaultStyleSheet(MARKDOWN_STYLESHEET)
        derived_layout.addWidget(self.derived_view, 1)
        self.detail_tabs.addTab(derived_tab, "KI-Inhalte")

        workspace_tab = QWidget()
        workspace_layout = QVBoxLayout(workspace_tab)
        workspace_layout.setContentsMargins(10, 12, 10, 10)
        self.workspace_list = QListWidget()
        self.workspace_list.setObjectName("artifactList")
        self.workspace_list.setMaximumHeight(105)
        self.workspace_list.currentItemChanged.connect(self._show_workspace)
        workspace_layout.addWidget(self.workspace_list)
        self.workspace_meta = QLabel("Keine Gedankenstruktur für diese Notiz.")
        self.workspace_meta.setObjectName("artifactMeta")
        self.workspace_meta.setWordWrap(True)
        workspace_layout.addWidget(self.workspace_meta)
        self.workspace_views = QTabWidget()
        self.workspace_views.setObjectName("workspaceViews")
        self.workspace_tree = QTreeWidget()
        self.workspace_tree.setObjectName("workspaceTree")
        self.workspace_tree.setHeaderLabels(("Inhalt", "Typ / Kante", "Herkunft · Quellen"))
        self.workspace_tree.setColumnWidth(0, 360)
        self.workspace_tree.setColumnWidth(1, 140)
        self.workspace_tree.setAlternatingRowColors(True)
        self.workspace_graph = WorkspaceGraphicsView()
        self.workspace_views.addTab(self.workspace_tree, "Gliederung")
        self.workspace_views.addTab(self.workspace_graph, "Karte · Zoom/Pan")
        workspace_layout.addWidget(self.workspace_views, 1)
        self.detail_tabs.addTab(workspace_tab, "Strukturen")

        self.chat_view = QTextEdit()
        self.chat_view.setObjectName("noteChatView")
        self.chat_view.setReadOnly(True)
        self.chat_view.document().setDefaultStyleSheet(MARKDOWN_STYLESHEET)
        self.detail_tabs.addTab(self.chat_view, "Gespräch")

        self._derived_by_id = {}
        self._workspace_by_id = {}
        detail_layout.addWidget(self.detail_tabs, 1)

        root.addWidget(sidebar)
        root.addWidget(detail)
        sidebar.setMinimumWidth(390)
        sidebar.setMaximumWidth(480)
        root.setSizes([420, 760])
        root.setStretchFactor(0, 0)
        root.setStretchFactor(1, 1)

    def refresh(self) -> None:
        if self.refresh_thread and self.refresh_thread.isRunning():
            return
        self.refresh_button.setEnabled(False)
        self.refresh_button.setText("Lädt …")
        self.status.setText("Android wird gelesen …")
        worker = RefreshThread(self.repository)
        worker.loaded.connect(self._refresh_succeeded)
        worker.failed.connect(self._refresh_failed)
        worker.finished.connect(self._refresh_finished)
        self.refresh_thread = worker
        worker.start()

    def _refresh_succeeded(self, notes: object, status: str) -> None:
        self._set_notes(list(notes), status)

    def _refresh_failed(self, message: str) -> None:
        self.status.setText(message)
        if not self.all_notes:
            QMessageBox.warning(self, "Noice konnte nicht aktualisieren", message)

    def _refresh_finished(self) -> None:
        self.refresh_button.setEnabled(True)
        self.refresh_button.setText("Aktualisieren")
        if self.refresh_thread:
            self.refresh_thread.deleteLater()
            self.refresh_thread = None

    def _set_notes(self, notes: list[Note], status: str) -> None:
        selected_id = self._selected_note().id if self._selected_note() else None
        self.all_notes = notes
        self.overlay.set_notes(notes)
        chat_messages = sum(len(note.chat_messages) for note in notes)
        chat_status = (
            f" · {chat_messages} Gesprächsnachrichten" if chat_messages else ""
        )
        self.status.setText(f"{status} · {len(notes)} Einträge{chat_status}")
        self.list_heading.setText(f"TIMELINE  ·  {len(notes)}")
        self._apply_filters(selected_id)

    def _apply_filters(self, preferred_id: str | None = None) -> None:
        query = self.search.text().strip().casefold()
        kind = self.kind_tabs.tabData(self.kind_tabs.currentIndex())
        self.visible_notes = sorted(
            (
                note
                for note in self.all_notes
                if (kind == "ALL" or note.kind == kind)
                and (
                    not query
                    or query in note.title.casefold()
                    or query in note.transcript.casefold()
                    or query in note.raw_transcript.casefold()
                    or any(
                        query in message.content.casefold()
                        for message in note.chat_messages
                    )
                )
            ),
            key=lambda note: note.created_at,
            reverse=True,
        )

        self.note_list.set_notes(self.visible_notes, preferred_id)
        if not self.visible_notes:
            self._show_empty()

    def _selected_note(self) -> Note | None:
        return self.note_list.selected_note()

    def _show_selected(self, selected: object) -> None:
        note = selected if isinstance(selected, Note) else None
        if not note:
            if self.visible_notes:
                self._show_collapsed()
            else:
                self._show_empty()
            return
        self._set_editing(False)
        self.kind_label.setText(note.kind_label.upper())
        self._set_title(note.title or "Ohne Titel")
        language = "Deutsch" if note.language == "GERMAN" else "English"
        state = " · Erledigt" if note.kind == "TASK" and note.task_state == "DONE" else ""
        archived = " · ARCHIVIERT" if note.archived_at is not None else ""
        self.meta_label.setText(
            f"{note.created_label} · {note.duration_label} · {language}{state}{archived}\n"
            f"{note.processing_model}"
        )
        has_raw = bool(note.raw_transcript and note.raw_transcript != note.transcript)
        self.raw_toggle.blockSignals(True)
        self.raw_toggle.setChecked(False)
        self.raw_toggle.setVisible(has_raw)
        self.raw_toggle.blockSignals(False)
        self._set_artifacts(note)
        self._render_text()

    def _render_text(self) -> None:
        note = self._selected_note()
        if not note:
            return
        text = note.raw_transcript if self.raw_toggle.isChecked() else note.transcript
        if self.raw_toggle.isChecked() or not note.marks:
            self.text_view.setPlainText(text or "Kein Text vorhanden.")
        else:
            self.text_view.setHtml(self.repository.marked_html(note))
        self.text_view.verticalScrollBar().setValue(0)

    def _set_artifacts(self, note: Note) -> None:
        self._derived_by_id = {value.id: value for value in note.derived_texts}
        self.derived_list.blockSignals(True)
        self.derived_list.clear()
        for value in note.derived_texts:
            item = QListWidgetItem(f"{value.kind_label} · {value.created_label}")
            item.setData(Qt.UserRole, value.id)
            self.derived_list.addItem(item)
        self.derived_list.setFixedHeight(
            min(124, max(44, self.derived_list.count() * 38 + 6))
        )
        self.derived_list.blockSignals(False)
        self.detail_tabs.setTabText(
            1,
            f"KI-Inhalte ({len(note.derived_texts)})" if note.derived_texts else "KI-Inhalte",
        )
        if self.derived_list.count():
            self.derived_list.setCurrentRow(0)
            self._show_derived_artifact(self.derived_list.currentItem(), None)
        else:
            self.derived_meta.setText("Keine abgeleiteten KI-Inhalte für diese Notiz.")
            self.derived_view.clear()

        self._workspace_by_id = {value.id: value for value in note.workspaces}
        self.workspace_list.blockSignals(True)
        self.workspace_list.clear()
        for value in note.workspaces:
            item = QListWidgetItem(f"{value.kind_label} · {value.title}")
            item.setData(Qt.UserRole, value.id)
            self.workspace_list.addItem(item)
        self.workspace_list.setFixedHeight(
            min(104, max(44, self.workspace_list.count() * 38 + 6))
        )
        self.workspace_list.blockSignals(False)
        self.detail_tabs.setTabText(
            2,
            f"Strukturen ({len(note.workspaces)})" if note.workspaces else "Strukturen",
        )
        if self.workspace_list.count():
            self.workspace_list.setCurrentRow(0)
            self._show_workspace(self.workspace_list.currentItem(), None)
        else:
            self.workspace_meta.setText("Keine Gedankenstruktur für diese Notiz.")
            self.workspace_tree.clear()

        if note.chat_messages:
            lines = []
            for message in note.chat_messages:
                speaker = "Du" if message.role == "user" else "KI"
                route = ""
                if message.role == "assistant":
                    route = (
                        f" · {message.provider}/{message.model}"
                        if message.backend == "CLOUD"
                        else " · Gemma 4 E2B lokal"
                    )
                route_line = f"\n\n_{route.lstrip(' · ')}_" if route else ""
                lines.append(f"**{speaker}**{route_line}\n\n{message.content}")
            self.chat_view.setMarkdown("\n\n---\n\n".join(lines))
        else:
            self.chat_view.setPlainText("Noch kein gespeichertes Gespräch zu dieser Notiz.")
        question_count = sum(message.role == "user" for message in note.chat_messages)
        question_label = "Frage" if question_count == 1 else "Fragen"
        self.detail_tabs.setTabText(
            3,
            f"Gespräch · {question_count} {question_label}"
            if question_count
            else "Gespräch",
        )
        self.chat_button.setText(
            f"Gespräch ({question_count})"
        )
        self.chat_button.setVisible(question_count > 0)

    def _show_chat(self) -> None:
        self.detail_tabs.setCurrentWidget(self.chat_view)

    def _show_derived_artifact(
        self,
        current: QListWidgetItem | None,
        _previous: QListWidgetItem | None,
    ) -> None:
        value = self._derived_by_id.get(current.data(Qt.UserRole)) if current else None
        if not value:
            self.derived_meta.setText("Keine abgeleiteten KI-Inhalte für diese Notiz.")
            self.derived_view.clear()
            return
        sources = self._source_labels(value.source_entry_ids)
        model = value.runtime_version or "Lokale Runtime"
        prompt = value.prompt_version or "unbekannte Prompt-Version"
        model_hash = value.model_hash[:12] if value.model_hash else "unbekannt"
        self.derived_meta.setText(
            f"LOKALER KI-INHALT  ·  {value.kind_label}  ·  Quellen: {sources}\n"
            f"{model}  ·  Originalnotiz bleibt unverändert"
        )
        self.derived_meta.setToolTip(
            f"Modell: {model_hash}… · Prompt: {prompt}"
        )
        self.derived_view.setMarkdown(value.content or "_Kein Inhalt vorhanden._")
        self.derived_view.verticalScrollBar().setValue(0)

    def _show_workspace(
        self,
        current: QListWidgetItem | None,
        _previous: QListWidgetItem | None,
    ) -> None:
        workspace = self._workspace_by_id.get(current.data(Qt.UserRole)) if current else None
        self.workspace_tree.clear()
        self.workspace_graph.show_workspace(workspace)
        if not workspace:
            self.workspace_meta.setText("Keine Gedankenstruktur für diese Notiz.")
            return
        self.workspace_meta.setText(
            f"{workspace.kind_label.upper()} · Quellen: "
            f"{self._source_labels(workspace.source_entry_ids)}\n"
            "KI-Knoten sind Vorschläge; Quellnotizen bleiben unverändert."
        )
        for outline in workspace_outline(workspace):
            self.workspace_tree.addTopLevelItem(self._outline_tree_item(outline))
        self.workspace_tree.expandAll()

    def _outline_tree_item(self, outline: OutlineNode) -> QTreeWidgetItem:
        node = outline.node
        prefix = "↻ " if outline.cycle else "↳ " if outline.reference else ""
        relation = node.type_label
        if node.criterion_weight is not None:
            relation = f"{relation} · Gewicht {node.criterion_weight}"
        if outline.edge_type:
            relation = f"{relation} · {outline.edge_type.replace('_', ' ').title()}"
        origin = "KI" if node.generated else "Nutzer"
        if node.generated and not node.accepted:
            origin = "KI-Vorschlag · nicht übernommen"
        sources = self._source_labels(node.source_entry_ids)
        item = QTreeWidgetItem((f"{prefix}{node.content}", relation, f"{origin} · {sources}"))
        if outline.reference or outline.cycle:
            font = item.font(0)
            font.setItalic(True)
            item.setFont(0, font)
        for child in outline.children:
            item.addChild(self._outline_tree_item(child))
        return item

    def _source_labels(self, identifiers: tuple[str, ...]) -> str:
        if not identifiers:
            return "keine Quellen-ID"
        notes = {note.id: note for note in self.all_notes}
        return ", ".join(
            notes[identifier].title if identifier in notes else identifier
            for identifier in identifiers
        )

    def _copy_text(self) -> None:
        QApplication.clipboard().setText(self.text_view.toPlainText())
        self.copy_button.setText("✓  Kopiert")
        QTimer.singleShot(1300, lambda: self.copy_button.setText("Kopieren"))

    def _export_note(self) -> None:
        note = self._selected_note()
        if not note:
            return
        stem = re.sub(r"[^\w.-]+", "_", note.title, flags=re.UNICODE).strip("_")
        default_name = f"{stem or 'noice-export'}.md"
        path, selected_filter = QFileDialog.getSaveFileName(
            self,
            "Text exportieren",
            str(Path.home() / default_name),
            "Markdown (*.md);;Text (*.txt)",
        )
        if not path:
            return
        markdown = selected_filter.startswith("Markdown")
        suffix = ".md" if markdown else ".txt"
        target = Path(path)
        if not target.suffix:
            target = target.with_suffix(suffix)
        try:
            target.write_text(
                self.repository.format_export(note, markdown),
                encoding="utf-8",
            )
            self.status.setText(f"Exportiert: {target}")
        except OSError as error:
            QMessageBox.warning(self, "Export fehlgeschlagen", str(error))

    def _start_edit(self) -> None:
        if not self._selected_note() or self.raw_toggle.isChecked():
            return
        self._set_editing(True)
        self.text_view.setFocus()

    def _save_edit(self) -> None:
        note = self._selected_note()
        if not note:
            return
        updated = self.repository.save_note(
            note,
            self.title_edit.text(),
            self.text_view.toPlainText(),
        )
        self.all_notes = [
            updated if candidate.id == updated.id else candidate
            for candidate in self.all_notes
        ]
        self._set_editing(False)
        self._apply_filters(updated.id)
        self.status.setText("Änderung gespeichert · wird mit Android synchronisiert …")
        self.refresh()

    def _cancel_edit(self) -> None:
        note = self._selected_note()
        self._set_editing(False)
        if note:
            self._set_title(note.title)
            self._render_text()

    def _set_editing(self, editing: bool) -> None:
        if editing:
            self.detail_tabs.setCurrentIndex(0)
            self.title_edit.setText(self.title_label.text())
            self.title_edit.selectAll()
            self.title_stack.setCurrentWidget(self.title_edit)
        else:
            self.title_stack.setCurrentWidget(self.title_label)
        self.text_view.setReadOnly(not editing)
        self.edit_button.setVisible(not editing)
        self.copy_button.setVisible(not editing)
        self.save_button.setVisible(editing)
        self.cancel_button.setVisible(editing)
        self.raw_toggle.setEnabled(not editing)
        self.detail_tabs.setTabEnabled(1, not editing)
        self.detail_tabs.setTabEnabled(2, not editing)

    def _set_title(self, title: str) -> None:
        self.title_label.setText(title)
        self.title_edit.setText(title)

    def _show_empty(self) -> None:
        self._set_editing(False)
        self.kind_label.setText("NOICE")
        self._set_title("Keine passenden Notizen")
        self.meta_label.setText("Filter oder Suchbegriff ändern und erneut aktualisieren.")
        self.raw_toggle.setVisible(False)
        self.text_view.setPlainText("")
        self._clear_artifacts()

    def _show_collapsed(self) -> None:
        self._set_editing(False)
        self.kind_label.setText("NOICE")
        self._set_title("Datumssektion öffnen")
        self.meta_label.setText("Wähle einen Tag aus, um seine Einträge anzuzeigen.")
        self.raw_toggle.setVisible(False)
        self.text_view.setPlainText("")
        self._clear_artifacts()

    def _clear_artifacts(self) -> None:
        self._derived_by_id = {}
        self._workspace_by_id = {}
        self.derived_list.clear()
        self.workspace_list.clear()
        self.derived_meta.setText("Keine abgeleiteten KI-Inhalte für diese Notiz.")
        self.workspace_meta.setText("Keine Gedankenstruktur für diese Notiz.")
        self.derived_view.clear()
        self.workspace_tree.clear()
        self.workspace_graph.show_workspace(None)
        self.detail_tabs.setTabText(1, "KI-Inhalte")
        self.chat_view.clear()
        self.detail_tabs.setTabText(3, "Gespräch")
        self.chat_button.setVisible(False)
        self.detail_tabs.setTabText(2, "Strukturen")

    def _show_overlay(self) -> None:
        if self.overlay.isVisible():
            self.overlay.hide()
            return
        self.overlay.set_notes(self.all_notes)
        self.overlay.show()
        self.overlay.raise_()
        self.overlay.activateWindow()

    def _open_from_overlay(self, note_id: str) -> None:
        self.show()
        self.raise_()
        self.activateWindow()
        note = next((candidate for candidate in self.all_notes if candidate.id == note_id), None)
        if note:
            tab_kind = note.kind
            for index in range(self.kind_tabs.count()):
                if self.kind_tabs.tabData(index) == tab_kind:
                    self.kind_tabs.setCurrentIndex(index)
                    break
            self.search.clear()
            self.note_list.select_note(note_id)

    def closeEvent(self, event) -> None:
        self.overlay.close()
        super().closeEvent(event)

    def _apply_style(self) -> None:
        self.setStyleSheet(
            """
            * {
                font-family: "IBM Plex Sans", "Inter", "Noto Sans", sans-serif;
                font-size: 14px;
            }
            QMainWindow, #detail, #overlay {
                background: #171411;
                color: #fff8ec;
            }
            #sidebar {
                background: #1c1814;
                color: #fff8ec;
                border-right: 1px solid #5a4b38;
            }
            #brand {
                color: #ffd447;
                font-size: 24px;
                font-weight: 800;
                letter-spacing: 3px;
            }
            #subtitle, #status {
                color: #c2b49f;
                font-size: 12px;
            }
            #sectionHeading {
                color: #f4b83f;
                font-size: 11px;
                font-weight: 800;
                letter-spacing: 2px;
                margin-top: 4px;
            }
            QSplitter::handle {
                background: #443a2f;
                width: 1px;
            }
            QLineEdit {
                background: rgba(52, 45, 36, 220);
                color: #fff8ec;
                border: 1px solid #6c5a42;
                border-radius: 14px;
                padding: 10px 12px;
            }
            QLineEdit:focus {
                border: 1px solid #ffd447;
            }
            #kindTabs {
                background: transparent;
            }
            #kindTabs::pane {
                border: none;
            }
            #kindTabs::tab {
                background: rgba(52, 45, 36, 210);
                color: #d8ccba;
                border: 1px solid #5a4b38;
                padding: 9px 8px;
                margin-right: 3px;
                border-radius: 12px;
                font-size: 12px;
                font-weight: 700;
            }
            #kindTabs::tab:selected {
                background: #ffd447;
                color: #291d08;
                border-color: #ffe07a;
            }
            QPushButton {
                background: rgba(52, 45, 36, 220);
                color: #e8dcc9;
                border: 1px solid #6c5a42;
                border-radius: 12px;
                padding: 9px 12px;
                font-weight: 600;
            }
            QPushButton:hover {
                background: #443a2f;
                border-color: #9f8f78;
            }
            QPushButton:pressed {
                background: #2b251e;
            }
            QPushButton:disabled {
                background: #4a4238;
                color: #8f8475;
            }
            #primaryButton {
                background: #ffd447;
                color: #291d08;
                border: 1px solid #ffe070;
                font-weight: 750;
            }
            #primaryButton:hover {
                background: #ffe070;
            }
            #primaryButton:pressed {
                background: #d6a52f;
            }
            #secondaryButton {
                background: rgba(52, 45, 36, 220);
                color: #e8dcc9;
                border: 1px solid #6c5a42;
            }
            #noteList {
                background: transparent;
                border: none;
                outline: none;
                color: #fff8ec;
            }
            #noteList::item {
                background: rgba(43, 37, 30, 224);
                border: 1px solid #5a4b38;
                border-radius: 16px;
            }
            #noteList::item:selected {
                background: #4b3a16;
                border: 1px solid #ffd447;
            }
            #dateSection {
                background: rgba(52, 45, 36, 220);
                color: #fff8ec;
                border: 1px solid #6c5a42;
                border-radius: 12px;
                padding: 8px 10px;
                text-align: left;
                font-size: 12px;
                font-weight: 800;
            }
            #noteTitle {
                color: #fff8ec;
                font-weight: 650;
                font-size: 15px;
            }
            #noteMeta {
                color: #f4b83f;
                font-size: 11px;
                font-weight: 700;
                letter-spacing: 1px;
            }
            #notePreview {
                color: #c2b49f;
                font-size: 12px;
            }
            #detailKind {
                color: #f4b83f;
                font-size: 12px;
                font-weight: 800;
                letter-spacing: 2px;
            }
            #detailTitle {
                color: #fff8ec;
                font-size: 28px;
                font-weight: 600;
                background: transparent;
                padding: 0;
            }
            #titleStack {
                background: transparent;
                border: none;
            }
            #detailTitleEdit {
                color: #fff8ec;
                font-size: 20px;
                font-weight: 600;
                background: #211d18;
                border: 1px solid #ffd447;
                border-radius: 12px;
                padding: 12px;
            }
            #detailMeta {
                color: #b9ab97;
                font-size: 13px;
            }
            QCheckBox {
                color: #d8ccba;
                spacing: 8px;
            }
            #noteText, #artifactView, #noteChatView {
                background: rgba(33, 29, 24, 235);
                color: #fff8ec;
                border: 1px solid #5a4b38;
                border-radius: 18px;
                padding: 20px;
                font-size: 16px;
                selection-background-color: #8b681d;
            }
            #detailTabs::pane {
                border: 1px solid #5a4b38;
                border-radius: 16px;
                background: rgba(33, 29, 24, 235);
            }
            #detailTabs QTabBar::tab {
                background: #342d24;
                color: #d8ccba;
                padding: 9px 16px;
                margin-right: 3px;
                border-top-left-radius: 8px;
                border-top-right-radius: 8px;
                font-weight: 700;
            }
            #detailTabs QTabBar::tab:selected {
                background: #4b3a16;
                color: #ffd447;
            }
            #artifactList, #workspaceTree {
                background: #211d18;
                color: #fff8ec;
                border: 1px solid #5a4b38;
                border-radius: 12px;
                alternate-background-color: #2b251e;
            }
            #artifactList::item {
                padding: 7px;
            }
            #artifactList::item:selected {
                background: #4b3a16;
                color: #fff8ec;
            }
            #artifactMeta {
                color: #b9ab97;
                font-size: 12px;
            }
            #artifactView {
                background: #211d18;
                color: #fff8ec;
                border: 1px solid #5a4b38;
                border-radius: 14px;
                padding: 16px;
                font-size: 16px;
            }
            #overlayTitle {
                color: #ffd447;
                font-size: 17px;
                font-weight: 900;
                letter-spacing: 2px;
            }
            QToolTip {
                background: #342d24;
                color: #fff8ec;
                border: 1px solid #9f8f78;
                padding: 6px;
            }
            QScrollBar:vertical {
                background: transparent;
                width: 12px;
                margin: 4px;
            }
            QScrollBar::handle:vertical {
                background: #9f8f78;
                border-radius: 4px;
                min-height: 28px;
            }
            QScrollBar::add-line:vertical, QScrollBar::sub-line:vertical {
                height: 0;
            }
            """
        )
        # The overlay deliberately has no QWidget parent so the compositor can
        # keep it above unrelated windows. Apply the CI explicitly instead of
        # relying on Qt stylesheet inheritance from MainWindow.
        self.overlay.setStyleSheet(self.styleSheet())


def main() -> int:
    app = QApplication(sys.argv)
    app.setApplicationName("Noice Desktop")
    app.setDesktopFileName("noice-desktop")
    app.setWindowIcon(QIcon(str(ICON_PATH)))
    window = MainWindow()
    window.show()
    return app.exec()


if __name__ == "__main__":
    raise SystemExit(main())
