from __future__ import annotations

import os
import unittest
from datetime import datetime, timedelta
from unittest.mock import patch

os.environ.setdefault("QT_QPA_PLATFORM", "offscreen")

from PySide6.QtCore import Qt
from PySide6.QtWidgets import QApplication

from noice_desktop.main_window import MainWindow
from noice_desktop.repository import (
    DerivedText,
    IdeaEdge,
    IdeaNode,
    Note,
    NoteChatMessage,
    Workspace,
)
from noice_desktop.widgets import DateGroupedNoteList, OverlayWindow


def make_note(identifier: str, created: datetime) -> Note:
    timestamp = int(created.timestamp() * 1000)
    return Note(
        id=identifier,
        title=identifier.title(),
        transcript=f"Text {identifier}",
        raw_transcript="",
        processing_model="Parakeet live",
        kind="NOTE",
        task_state="OPEN",
        language="GERMAN",
        audio_path="",
        duration_ms=0,
        created_at=timestamp,
        updated_at=timestamp,
    )


class DateGroupedNoteListTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.app = QApplication.instance() or QApplication([])

    def test_today_is_open_and_older_date_is_closed(self) -> None:
        now = datetime.now()
        widget = DateGroupedNoteList()
        widget.resize(400, 600)
        widget.set_notes(
            [
                make_note("today", now),
                make_note("yesterday", now - timedelta(days=1)),
            ]
        )

        self.assertEqual(3, widget.count())
        self.assertEqual("today", widget.selected_note().id)

    def test_expansion_and_selection_survive_filtered_rebuild(self) -> None:
        now = datetime.now()
        yesterday = make_note("yesterday", now - timedelta(days=1))
        widget = DateGroupedNoteList()
        widget.resize(400, 600)
        widget.set_notes([make_note("today", now), yesterday])

        self.assertTrue(widget.select_note(yesterday.id))
        widget.set_notes([yesterday], yesterday.id)

        self.assertEqual(2, widget.count())
        self.assertEqual(yesterday.id, widget.selected_note().id)

    def test_overlay_reuses_notes_without_repository_refresh(self) -> None:
        note = make_note("quick", datetime.now())
        overlay = OverlayWindow()
        overlay.set_notes([note])

        self.assertEqual(note.id, overlay.note_list.selected_note().id)
        self.assertFalse(hasattr(overlay, "preview"))
        self.assertTrue(overlay.windowFlags() & Qt.WindowStaysOnTopHint)
        geometry = overlay.geometry()
        overlay._set_always_on_top(False)
        self.assertFalse(overlay.windowFlags() & Qt.WindowStaysOnTopHint)
        overlay._set_always_on_top(True)
        self.assertTrue(overlay.windowFlags() & Qt.WindowStaysOnTopHint)
        self.assertEqual(geometry, overlay.geometry())
        overlay.close()

    def test_overlay_double_click_opens_note_in_main_window(self) -> None:
        note = make_note("quick", datetime.now())
        overlay = OverlayWindow()
        opened: list[str] = []
        overlay.openInMain.connect(opened.append)
        overlay.set_notes([note])
        overlay.show()

        overlay.note_list._emit_activation(overlay.note_list.currentItem())
        self.app.processEvents()

        self.assertEqual([note.id], opened)
        self.assertTrue(overlay.isVisible())
        overlay.close()

    def test_overlay_search_matches_main_window_search(self) -> None:
        """F19: Overlay und Hauptfenster nutzen dieselbe Suchlogik."""
        now = datetime.now()
        base = make_note("shared", now)
        chat_note = Note(
            **{
                **base.__dict__,
                "raw_transcript": "äh nur im Rohtext",
                "chat_messages": (
                    NoteChatMessage(
                        id="chat",
                        entry_id=base.id,
                        role="user",
                        content="Nur im Gespräch: Zugticket",
                        backend="LOCAL",
                        provider="LOCAL",
                        model="gemma-4-E2B-it",
                        created_at=base.created_at,
                    ),
                ),
            }
        )
        other = make_note("other", now - timedelta(seconds=1))
        with patch.object(MainWindow, "refresh"):
            window = MainWindow()
        window._set_notes([chat_note, other], "Test")
        overlay = window.overlay

        for term in ("Rohtext", "Zugticket"):
            window.search.setText(term)
            overlay.search.setText(term)
            self.app.processEvents()

            self.assertEqual([chat_note.id], [note.id for note in window.visible_notes])
            self.assertEqual(
                [chat_note.id],
                [note.id for note in overlay.note_list.filtered_notes],
            )
        overlay.search.clear()
        window.search.clear()
        self.app.processEvents()
        self.assertEqual(2, len(overlay.note_list.filtered_notes))
        window.close()

    def test_main_search_finds_saved_chat_messages(self) -> None:
        now = datetime.now()
        base = make_note("chat-note", now)
        chat_note = Note(
            **{
                **base.__dict__,
                "chat_messages": (
                    NoteChatMessage(
                        id="question",
                        entry_id=base.id,
                        role="user",
                        content="Welche Unterlagen brauche ich für die HU?",
                        backend="LOCAL",
                        provider="LOCAL",
                        model="gemma-4-E2B-it",
                        created_at=base.created_at,
                    ),
                ),
            }
        )
        other = make_note("other", now - timedelta(seconds=1))
        with patch.object(MainWindow, "refresh"):
            window = MainWindow()
        window._set_notes([chat_note, other], "Test")

        window.search.setText("Unterlagen")
        self.app.processEvents()

        self.assertEqual([chat_note.id], [note.id for note in window.visible_notes])
        window.close()

    def test_long_title_wraps_and_markdown_uses_noice_heading_styles(self) -> None:
        base = make_note("long-title", datetime.now())
        title = "Sagen wir mal, ich möchte einen sehr ausführlichen Obstsalat machen"
        note = Note(**{**base.__dict__, "title": title})
        with patch.object(MainWindow, "refresh"):
            window = MainWindow()
        window._set_notes([note], "Test")

        self.assertEqual(title, window.title_label.text())
        self.assertTrue(window.title_label.wordWrap())
        self.assertEqual(window.title_label, window.title_stack.currentWidget())
        self.assertIn("h1", window.derived_view.document().defaultStyleSheet())
        self.assertEqual("primaryButton", window.edit_button.objectName())
        self.assertEqual("secondaryButton", window.copy_button.objectName())
        window.close()

    def test_main_window_renders_ai_provenance_and_workspace_outline(self) -> None:
        base = make_note("source", datetime.now())
        derived = DerivedText(
            id="summary",
            entry_id=base.id,
            kind="SUMMARY",
            content="# Ergebnis\n\n- Lokal erzeugt",
            source_entry_ids=(base.id,),
            source_hash="source",
            model_hash="model",
            runtime_version="LiteRT-LM 0.14",
            prompt_version="summary-v1",
            created_at=base.created_at,
        )
        workspace = Workspace(
            id="map",
            title="Ideen",
            kind="BRAINSTORM",
            source_entry_ids=(base.id,),
            created_at=base.created_at,
            updated_at=base.updated_at,
            nodes=(
                IdeaNode(
                    id="root",
                    workspace_id="map",
                    type="QUESTION",
                    content="Was wäre möglich?",
                    source_entry_ids=(base.id,),
                    generated=True,
                    accepted=True,
                    sort_order=0,
                    created_at=base.created_at,
                ),
                IdeaNode(
                    id="child",
                    workspace_id="map",
                    type="IDEA",
                    content="Lokale Idee",
                    source_entry_ids=(base.id,),
                    generated=False,
                    accepted=True,
                    sort_order=1,
                    created_at=base.created_at,
                ),
            ),
            edges=(IdeaEdge("edge", "map", "root", "child", "EXPANDS"),),
        )
        note = Note(
            **{
                **base.__dict__,
                "derived_texts": (derived,),
                "workspaces": (workspace,),
                "chat_messages": (
                    NoteChatMessage(
                        id="question",
                        entry_id=base.id,
                        role="user",
                        content="Was bedeutet das?",
                        backend="CLOUD",
                        provider="OPENAI",
                        model="gpt-test",
                        created_at=base.created_at - 1,
                    ),
                    NoteChatMessage(
                        id="chat",
                        entry_id=base.id,
                        role="assistant",
                        content="Antwort zur Notiz",
                        backend="CLOUD",
                        provider="OPENAI",
                        model="gpt-test",
                        created_at=base.created_at,
                    ),
                ),
            }
        )

        with patch.object(MainWindow, "refresh"):
            window = MainWindow()
        window._set_notes([note], "Test")

        self.assertEqual("overlay", window.overlay.objectName())
        self.assertEqual(window.styleSheet(), window.overlay.styleSheet())
        self.assertIn("#ffd447", window.overlay.styleSheet())
        self.assertEqual(1, window.derived_list.count())
        self.assertIn("LOKALER KI-INHALT", window.derived_meta.text())
        self.assertIn("Lokal erzeugt", window.derived_view.toPlainText())
        self.assertEqual(1, window.workspace_tree.topLevelItemCount())
        root = window.workspace_tree.topLevelItem(0)
        self.assertEqual("Was wäre möglich?", root.text(0))
        self.assertEqual("Lokale Idee", root.child(0).text(0))
        self.assertIn("Nutzer", root.child(0).text(2))
        self.assertEqual(2, window.workspace_views.count())
        self.assertGreater(len(window.workspace_graph.scene().items()), 2)
        self.assertIn("Antwort zur Notiz", window.chat_view.toPlainText())
        self.assertEqual("Gespräch · 1 Frage", window.detail_tabs.tabText(3))
        self.assertFalse(window.chat_button.isHidden())
        window.chat_button.click()
        self.assertEqual(window.chat_view, window.detail_tabs.currentWidget())
        window.close()


if __name__ == "__main__":
    unittest.main()
