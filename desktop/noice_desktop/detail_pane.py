"""Detail-pane behavior of the main window.

Split out of ``main_window.py`` to keep each module small. The mixin expects
the widgets created in ``MainWindow._build_ui`` and operates on the same
attributes (``all_notes``, ``repository``, ``note_list`` …), so it can only be
used as a base class of ``MainWindow``.

Deliberately no text-to-speech here (P47): read-aloud lives only in the
Android app on top of the system TTS engine; the desktop app stays free of a
Qt-Speech/espeak dependency.
"""

from __future__ import annotations

import re
from pathlib import Path

from PySide6.QtCore import QTimer, Qt
from PySide6.QtWidgets import (
    QApplication,
    QFileDialog,
    QListWidgetItem,
    QMainWindow,
    QMessageBox,
    QTreeWidgetItem,
)

from .repository import DerivedText, Note, OutlineNode, Workspace, workspace_outline


def export_target_path(path: str, markdown: bool) -> Path:
    """Passt die Dateiendung an das gewaehlte Exportformat an (F17).

    Fehlende Endungen werden ergaenzt; eine zum anderen Exportformat
    gehoerende Endung (.md/.txt) wird an den Dialog-Filter angeglichen,
    damit Markdown-Inhalt nicht in einer .txt-Datei landet (und umgekehrt).
    """
    suffix = ".md" if markdown else ".txt"
    target = Path(path)
    if not target.suffix or target.suffix.lower() in (".md", ".txt"):
        return target.with_suffix(suffix)
    return target


class DetailPaneMixin(QMainWindow):
    """Rendering and editing logic for the note detail pane."""

    # Attributes provided by MainWindow (see MainWindow.__init__ / _build_ui);
    # declared here so mypy can type-check the mixin on its own.
    all_notes: list[Note]
    _derived_by_id: dict[str, DerivedText]
    _workspace_by_id: dict[str, Workspace]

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
        for workspace_value in note.workspaces:
            item = QListWidgetItem(f"{workspace_value.kind_label} · {workspace_value.title}")
            item.setData(Qt.UserRole, workspace_value.id)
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
        target = export_target_path(path, markdown)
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
