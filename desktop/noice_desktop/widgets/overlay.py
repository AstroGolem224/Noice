"""Always-on-top mini overlay window for quick note access."""

from __future__ import annotations

from PySide6.QtCore import Qt, Signal
from PySide6.QtGui import QIcon
from PySide6.QtWidgets import (
    QApplication,
    QCheckBox,
    QHBoxLayout,
    QLabel,
    QLineEdit,
    QPushButton,
    QVBoxLayout,
    QWidget,
)

from ..paths import ICON_PATH
from ..repository import Note
from .note_list import DateGroupedNoteList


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
