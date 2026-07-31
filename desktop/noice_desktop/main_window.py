"""Main window of the Noice desktop companion.

The detail-pane rendering and editing logic lives in
``detail_pane.DetailPaneMixin``; this module keeps window setup, filtering and
the refresh/overlay plumbing.
"""

from __future__ import annotations

from PySide6.QtCore import QTimer, Qt
from PySide6.QtGui import QCloseEvent, QIcon
from PySide6.QtWidgets import (
    QCheckBox,
    QFrame,
    QHBoxLayout,
    QLabel,
    QLineEdit,
    QListWidget,
    QMessageBox,
    QPushButton,
    QSizePolicy,
    QSplitter,
    QStackedWidget,
    QTabBar,
    QTabWidget,
    QTextEdit,
    QTreeWidget,
    QVBoxLayout,
    QWidget,
)

from .detail_pane import DetailPaneMixin
from .paths import ICON_PATH
from .refresh import RefreshThread
from .repository import DerivedText, NoiceRepository, Note, Workspace
from .styles import APP_STYLESHEET
from .widgets import (
    MARKDOWN_STYLESHEET,
    DateGroupedNoteList,
    OverlayWindow,
    WorkspaceGraphicsView,
)


class MainWindow(DetailPaneMixin):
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

        self._derived_by_id: dict[str, DerivedText] = {}
        self._workspace_by_id: dict[str, Workspace] = {}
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

    def _refresh_succeeded(self, notes: list[Note], status: str) -> None:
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
        selected = self._selected_note()
        selected_id = selected.id if selected else None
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

    def closeEvent(self, event: QCloseEvent) -> None:
        self.overlay.close()
        super().closeEvent(event)

    def _apply_style(self) -> None:
        self.setStyleSheet(APP_STYLESHEET)
        # The overlay deliberately has no QWidget parent so the compositor can
        # keep it above unrelated windows. Apply the stylesheet explicitly
        # instead of relying on Qt stylesheet inheritance from MainWindow.
        self.overlay.setStyleSheet(self.styleSheet())
