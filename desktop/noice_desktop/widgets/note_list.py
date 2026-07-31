"""Date-grouped note list widgets used in the main window and the overlay."""

from __future__ import annotations

from datetime import datetime

from PySide6.QtCore import QSize, Qt, Signal
from PySide6.QtWidgets import (
    QLabel,
    QListWidget,
    QListWidgetItem,
    QPushButton,
    QVBoxLayout,
    QWidget,
)

from ..repository import Note, group_notes_by_local_date, local_date_label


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
        selected = self.selected_note()
        previous = preferred_id or (selected.id if selected else None)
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
        selected = self.selected_note()
        selected_id = selected.id if selected else None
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
