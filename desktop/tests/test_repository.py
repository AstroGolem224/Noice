from __future__ import annotations

import io
import sqlite3
import subprocess
import tarfile
import tempfile
import unittest
from datetime import date, datetime
from pathlib import Path
from unittest import mock

from noice_desktop.repository import (
    IdeaEdge,
    IdeaNode,
    NoiceRepository,
    Note,
    NoteChatMessage,
    Workspace,
    group_notes_by_local_date,
    local_date_label,
    note_matches,
    parse_source_ids,
    workspace_graph_layout,
    workspace_outline,
)


class NoteMatchesTest(unittest.TestCase):
    """F19: Gemeinsame Suchfunktion fuer Hauptfenster und Mini-Overlay."""

    def _note(self, **overrides: object) -> Note:
        fields = dict(
            id="note",
            title="Einkaufsliste",
            transcript="Milch und Brot",
            raw_transcript="",
            processing_model="Parakeet live",
            kind="NOTE",
            task_state="OPEN",
            language="GERMAN",
            audio_path="",
            duration_ms=0,
            created_at=1_000,
            updated_at=1_000,
        )
        fields.update(overrides)
        return Note(**fields)

    def test_matches_title_transcript_raw_and_chat(self) -> None:
        chat = NoteChatMessage(
            id="chat",
            entry_id="note",
            role="assistant",
            content="Das Zugticket ist gebucht.",
            backend="LOCAL",
            provider="LOCAL",
            model="gemma-4-E2B-it",
            created_at=1_000,
        )
        note = self._note(raw_transcript="äh milch und brot äh", chat_messages=(chat,))

        self.assertTrue(note_matches(note, "einkauf"))  # Titel
        self.assertTrue(note_matches(note, "BROT"))  # Transkript
        self.assertTrue(note_matches(note, "äh"))  # nur im Rohtext
        self.assertTrue(note_matches(note, "zugticket"))  # nur im Gespräch
        self.assertFalse(note_matches(note, "gibts nicht"))

    def test_empty_and_whitespace_query_matches_everything(self) -> None:
        note = self._note()

        self.assertTrue(note_matches(note, ""))
        self.assertTrue(note_matches(note, "   "))


class RepositoryTest(unittest.TestCase):
    def test_reads_entries_newest_first(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            database = Path(temporary) / "noice.db"
            connection = sqlite3.connect(database)
            connection.execute(
                """
                CREATE TABLE entries (
                    id TEXT PRIMARY KEY,
                    title TEXT NOT NULL,
                    transcript TEXT NOT NULL,
                    rawTranscript TEXT NOT NULL,
                    processingModel TEXT NOT NULL,
                    kind TEXT NOT NULL,
                    taskState TEXT NOT NULL,
                    language TEXT NOT NULL,
                    audioPath TEXT NOT NULL,
                    durationMs INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """
            )
            for identifier, created in (("older", 1_000), ("newer", 2_000)):
                connection.execute(
                    "INSERT INTO entries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    (
                        identifier,
                        identifier.title(),
                        f"Text {identifier}",
                        f"Raw {identifier}",
                        "Vosk live → Canary → Qwen",
                        "INBOX",
                        "OPEN",
                        "GERMAN",
                        f"/audio/{identifier}.wav",
                        12_000,
                        created,
                        created,
                    ),
                )
            connection.commit()
            connection.close()

            notes = NoiceRepository.read_database(database)

            self.assertEqual(["newer", "older"], [note.id for note in notes])
            self.assertEqual("00:12", notes[0].duration_label)
            self.assertEqual("Inbox", notes[0].kind_label)

    def test_save_note_queues_bidirectional_update(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            repository = NoiceRepository(Path(temporary))
            database = Path(temporary) / "note.db"
            connection = sqlite3.connect(database)
            connection.execute(
                """
                CREATE TABLE entries (
                    id TEXT PRIMARY KEY, title TEXT NOT NULL, transcript TEXT NOT NULL,
                    rawTranscript TEXT NOT NULL, processingModel TEXT NOT NULL,
                    kind TEXT NOT NULL, taskState TEXT NOT NULL, language TEXT NOT NULL,
                    audioPath TEXT NOT NULL, durationMs INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                )
                """
            )
            connection.execute(
                "INSERT INTO entries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                (
                    "entry",
                    "Alter Titel",
                    "Alter Text",
                    "",
                    "Canary",
                    "NOTE",
                    "OPEN",
                    "GERMAN",
                    "",
                    0,
                    1_000,
                    1_000,
                ),
            )
            connection.commit()
            connection.close()
            note = repository.read_database(database)[0]

            updated = repository.save_note(note, "Neuer Titel", "Bearbeiteter Text")
            pending = repository._read_pending()

            self.assertEqual("Neuer Titel", updated.title)
            self.assertEqual("Bearbeiteter Text", updated.transcript)
            self.assertEqual("Neuer Titel", pending[note.id]["title"])
            self.assertGreaterEqual(pending[note.id]["updatedAt"], note.updated_at)

    def test_formats_text_only_exports(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            database = Path(temporary) / "note.db"
            connection = sqlite3.connect(database)
            connection.execute(
                """
                CREATE TABLE entries (
                    id TEXT PRIMARY KEY, title TEXT NOT NULL, transcript TEXT NOT NULL,
                    rawTranscript TEXT NOT NULL, processingModel TEXT NOT NULL,
                    kind TEXT NOT NULL, taskState TEXT NOT NULL, language TEXT NOT NULL,
                    audioPath TEXT NOT NULL, durationMs INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                )
                """
            )
            connection.execute(
                "INSERT INTO entries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                (
                    "dream",
                    "Fliegender Zug",
                    "Der Zug flog über Berlin.",
                    "",
                    "Parakeet live",
                    "DREAM",
                    "OPEN",
                    "GERMAN",
                    "",
                    5_000,
                    1_000,
                    1_000,
                ),
            )
            connection.commit()
            connection.close()
            note = NoiceRepository.read_database(database)[0]

            markdown = NoiceRepository.format_export(note, markdown=True)
            plain = NoiceRepository.format_export(note, markdown=False)

            self.assertIn("# Fliegender Zug", markdown)
            self.assertIn("- Typ: Traum", markdown)
            self.assertIn("Typ: Traum", plain)
            self.assertNotIn("audio", markdown.casefold())

    def test_reads_marks_and_renders_bold_only_for_markdown_and_html(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            database = Path(temporary) / "note.db"
            connection = sqlite3.connect(database)
            connection.execute(
                """
                CREATE TABLE entries (
                    id TEXT PRIMARY KEY, title TEXT NOT NULL, transcript TEXT NOT NULL,
                    rawTranscript TEXT NOT NULL, processingModel TEXT NOT NULL,
                    kind TEXT NOT NULL, taskState TEXT NOT NULL, language TEXT NOT NULL,
                    audioPath TEXT NOT NULL, durationMs INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                )
                """
            )
            connection.execute(
                """
                CREATE TABLE entry_marks (
                    id TEXT PRIMARY KEY, entryId TEXT NOT NULL, startOffset INTEGER NOT NULL,
                    endOffset INTEGER NOT NULL, selectedText TEXT NOT NULL,
                    prefixAnchor TEXT NOT NULL, suffixAnchor TEXT NOT NULL,
                    sourceHash TEXT NOT NULL, status TEXT NOT NULL, createdAt INTEGER NOT NULL
                )
                """
            )
            connection.execute(
                "INSERT INTO entries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                (
                    "note", "Titel", "Eine wichtige Stelle.", "", "Parakeet live",
                    "NOTE", "OPEN", "GERMAN", "", 0, 1_000, 1_000,
                ),
            )
            connection.execute(
                "INSERT INTO entry_marks VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                ("mark", "note", 5, 13, "wichtige", "", "", "hash", "ACTIVE", 1_000),
            )
            connection.commit()
            connection.close()

            note = NoiceRepository.read_database(database)[0]

            self.assertIn("Eine **wichtige** Stelle", NoiceRepository.format_export(note, True))
            self.assertIn("<strong>wichtige</strong>", NoiceRepository.marked_html(note))
            self.assertIn("Eine wichtige Stelle", NoiceRepository.format_export(note, False))
            self.assertNotIn("**", NoiceRepository.format_export(note, False))

    def test_groups_entries_by_local_date_newest_first(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            database = Path(temporary) / "note.db"
            connection = sqlite3.connect(database)
            connection.execute(
                """
                CREATE TABLE entries (
                    id TEXT PRIMARY KEY, title TEXT NOT NULL, transcript TEXT NOT NULL,
                    rawTranscript TEXT NOT NULL, processingModel TEXT NOT NULL,
                    kind TEXT NOT NULL, taskState TEXT NOT NULL, language TEXT NOT NULL,
                    audioPath TEXT NOT NULL, durationMs INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                )
                """
            )
            timestamps = (
                ("first", datetime(2026, 7, 27, 9, 0).timestamp()),
                ("newest", datetime(2026, 7, 28, 17, 0).timestamp()),
                ("middle", datetime(2026, 7, 28, 8, 0).timestamp()),
            )
            for identifier, created in timestamps:
                millis = int(created * 1000)
                connection.execute(
                    "INSERT INTO entries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    (
                        identifier, identifier, identifier, "", "Parakeet live",
                        "NOTE", "OPEN", "GERMAN", "", 0, millis, millis,
                    ),
                )
            connection.commit()
            connection.close()

            groups = group_notes_by_local_date(NoiceRepository.read_database(database))

            self.assertEqual(
                [date(2026, 7, 28), date(2026, 7, 27)],
                [key for key, _notes in groups],
            )
            self.assertEqual(["newest", "middle"], [note.id for note in groups[0][1]])

    def test_labels_today_without_embedding_time(self) -> None:
        self.assertEqual("Heute", local_date_label(date(2026, 7, 28), date(2026, 7, 28)))
        label = local_date_label(date(2026, 7, 27), date(2026, 7, 28))
        self.assertIn("27.07.2026", label)

    def test_reads_v3_ai_artifacts_with_provenance(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            database = Path(temporary) / "note.db"
            connection = sqlite3.connect(database)
            connection.executescript(
                """
                CREATE TABLE entries (
                    id TEXT PRIMARY KEY, title TEXT NOT NULL, transcript TEXT NOT NULL,
                    rawTranscript TEXT NOT NULL, processingModel TEXT NOT NULL,
                    kind TEXT NOT NULL, taskState TEXT NOT NULL, language TEXT NOT NULL,
                    audioPath TEXT NOT NULL, durationMs INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                );
                CREATE TABLE derived_texts (
                    id TEXT PRIMARY KEY, entryId TEXT NOT NULL, kind TEXT NOT NULL,
                    content TEXT NOT NULL, sourceEntryIds TEXT NOT NULL,
                    sourceHash TEXT NOT NULL, modelHash TEXT NOT NULL,
                    runtimeVersion TEXT NOT NULL, promptVersion TEXT NOT NULL,
                    createdAt INTEGER NOT NULL
                );
                CREATE TABLE workspaces (
                    id TEXT PRIMARY KEY, title TEXT NOT NULL, kind TEXT NOT NULL,
                    sourceEntryIds TEXT NOT NULL, createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                );
                CREATE TABLE idea_nodes (
                    id TEXT PRIMARY KEY, workspaceId TEXT NOT NULL, type TEXT NOT NULL,
                    content TEXT NOT NULL, sourceEntryIds TEXT NOT NULL,
                    generated INTEGER NOT NULL, accepted INTEGER NOT NULL,
                    sortOrder INTEGER NOT NULL, createdAt INTEGER NOT NULL
                );
                CREATE TABLE idea_edges (
                    id TEXT PRIMARY KEY, workspaceId TEXT NOT NULL,
                    fromNodeId TEXT NOT NULL, toNodeId TEXT NOT NULL, type TEXT NOT NULL
                );
                CREATE TABLE note_chat_messages (
                    id TEXT PRIMARY KEY, entryId TEXT NOT NULL, role TEXT NOT NULL,
                    content TEXT NOT NULL, backend TEXT NOT NULL, provider TEXT NOT NULL,
                    model TEXT NOT NULL, createdAt INTEGER NOT NULL
                );
                """
            )
            for identifier in ("note", "source-two"):
                connection.execute(
                    "INSERT INTO entries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    (
                        identifier, identifier, f"Text {identifier}", "", "Parakeet live",
                        "NOTE", "OPEN", "GERMAN", "", 0, 1_000, 1_000,
                    ),
                )
            connection.execute(
                "INSERT INTO derived_texts VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                (
                    "summary", "note", "SUMMARY", "# Kurzfassung", "note\u001fsource-two",
                    "source-hash", "model-hash", "LiteRT-LM", "summary-v1", 2_000,
                ),
            )
            connection.execute(
                "INSERT INTO workspaces VALUES (?, ?, ?, ?, ?, ?)",
                ("map", "Reise planen", "BRAINSTORM", "note", 2_000, 2_000),
            )
            connection.execute(
                "INSERT INTO idea_nodes VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                ("root", "map", "QUESTION", "Wohin?", "note", 1, 1, 0, 2_000),
            )
            connection.execute(
                "INSERT INTO idea_nodes VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                (
                    "child", "map", "IDEA", "Mit dem Zug", "source-two",
                    1, 0, 1, 2_001,
                ),
            )
            connection.execute(
                "INSERT INTO idea_edges VALUES (?, ?, ?, ?, ?)",
                ("edge", "map", "root", "child", "EXPANDS"),
            )
            connection.execute(
                "INSERT INTO note_chat_messages VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                (
                    "chat", "note", "assistant", "Gespeicherte Antwort",
                    "CLOUD", "OPENAI", "gpt-test", 2_002,
                ),
            )
            connection.commit()
            connection.close()

            notes = {note.id: note for note in NoiceRepository.read_database(database)}

            self.assertEqual("Zusammenfassung", notes["note"].derived_texts[0].kind_label)
            self.assertEqual(
                ("note", "source-two"),
                notes["source-two"].derived_texts[0].source_entry_ids,
            )
            workspace = notes["note"].workspaces[0]
            self.assertEqual("Gedankenlandkarte", workspace.kind_label)
            self.assertEqual("Wohin?", workspace_outline(workspace)[0].node.content)
            self.assertEqual("Mit dem Zug", workspace_outline(workspace)[0].children[0].node.content)
            self.assertFalse(workspace.nodes[1].accepted)
            self.assertEqual("Gespeicherte Antwort", notes["note"].chat_messages[0].content)
            self.assertEqual("CLOUD", notes["note"].chat_messages[0].backend)

    def test_missing_v3_tables_remains_compatible(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            database = Path(temporary) / "note.db"
            connection = sqlite3.connect(database)
            connection.execute(
                """
                CREATE TABLE entries (
                    id TEXT PRIMARY KEY, title TEXT NOT NULL, transcript TEXT NOT NULL,
                    rawTranscript TEXT NOT NULL, processingModel TEXT NOT NULL,
                    kind TEXT NOT NULL, taskState TEXT NOT NULL, language TEXT NOT NULL,
                    audioPath TEXT NOT NULL, durationMs INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
                )
                """
            )
            connection.execute(
                "INSERT INTO entries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                (
                    "legacy", "Alt", "Text", "", "Parakeet live", "NOTE", "OPEN",
                    "GERMAN", "", 0, 1_000, 1_000,
                ),
            )
            connection.commit()
            connection.close()

            note = NoiceRepository.read_database(database)[0]

            self.assertEqual((), note.derived_texts)
            self.assertEqual((), note.workspaces)

    def test_reads_v4_archive_status_and_manual_criterion_weight(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            database = Path(temporary) / "note.db"
            connection = sqlite3.connect(database)
            connection.executescript(
                """
                CREATE TABLE entries (
                    id TEXT PRIMARY KEY, title TEXT NOT NULL, transcript TEXT NOT NULL,
                    rawTranscript TEXT NOT NULL, processingModel TEXT NOT NULL,
                    kind TEXT NOT NULL, taskState TEXT NOT NULL, language TEXT NOT NULL,
                    audioPath TEXT NOT NULL, durationMs INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL,
                    archivedAt INTEGER
                );
                CREATE TABLE workspaces (
                    id TEXT PRIMARY KEY, title TEXT NOT NULL, kind TEXT NOT NULL,
                    sourceEntryIds TEXT NOT NULL, createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                );
                CREATE TABLE idea_nodes (
                    id TEXT PRIMARY KEY, workspaceId TEXT NOT NULL, type TEXT NOT NULL,
                    content TEXT NOT NULL, sourceEntryIds TEXT NOT NULL,
                    generated INTEGER NOT NULL, accepted INTEGER NOT NULL,
                    sortOrder INTEGER NOT NULL, createdAt INTEGER NOT NULL
                );
                CREATE TABLE idea_edges (
                    id TEXT PRIMARY KEY, workspaceId TEXT NOT NULL,
                    fromNodeId TEXT NOT NULL, toNodeId TEXT NOT NULL, type TEXT NOT NULL
                );
                CREATE TABLE criterion_weights (
                    id TEXT PRIMARY KEY, workspaceId TEXT NOT NULL,
                    criterionNodeId TEXT NOT NULL, weight INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                );
                """
            )
            connection.execute(
                "INSERT INTO entries VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                ("archived", "Alt", "Text", "", "Parakeet live", "NOTE", "OPEN",
                 "GERMAN", "", 0, 1_000, 2_000, 3_000),
            )
            connection.execute(
                "INSERT INTO workspaces VALUES (?, ?, ?, ?, ?, ?)",
                ("decision", "Wahl", "DECISION", "archived", 1_000, 2_000),
            )
            connection.execute(
                "INSERT INTO idea_nodes VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                ("criterion", "decision", "CRITERION", "Kosten", "archived", 0, 1, 0, 1_000),
            )
            connection.execute(
                "INSERT INTO criterion_weights VALUES (?, ?, ?, ?, ?)",
                ("weight", "decision", "criterion", 80, 2_000),
            )
            connection.commit()
            connection.close()

            note = NoiceRepository.read_database(database)[0]

            self.assertEqual(3_000, note.archived_at)
            self.assertEqual(80, note.workspaces[0].nodes[0].criterion_weight)

    def test_source_parser_and_outline_survive_cycles_and_orphans(self) -> None:
        self.assertEqual(("one", "two"), parse_source_ids('["one", "two"]'))
        nodes = tuple(
            IdeaNode(
                id=identifier,
                workspace_id="workspace",
                type="IDEA",
                content=identifier,
                source_entry_ids=(),
                generated=True,
                accepted=True,
                sort_order=index,
                created_at=index,
            )
            for index, identifier in enumerate(("a", "b", "orphan"))
        )
        workspace = Workspace(
            id="workspace",
            title="Zyklus",
            kind="BRAINSTORM",
            source_entry_ids=(),
            created_at=0,
            updated_at=0,
            nodes=nodes,
            edges=(
                IdeaEdge("ab", "workspace", "a", "b", "EXPANDS"),
                IdeaEdge("ba", "workspace", "b", "a", "EXPANDS"),
                IdeaEdge("missing", "workspace", "a", "missing", "EXPANDS"),
            ),
        )

        outline = workspace_outline(workspace)

        self.assertTrue(any(item.node.id == "orphan" for item in outline))
        cyclic_root = next(item for item in outline if item.node.id == "a")
        self.assertTrue(cyclic_root.children[0].children[0].cycle)

    def test_graph_layout_is_stable_layered_and_cycle_safe(self) -> None:
        nodes = tuple(
            IdeaNode(
                id=identifier,
                workspace_id="workspace",
                type="IDEA",
                content=identifier,
                source_entry_ids=(),
                generated=True,
                accepted=True,
                sort_order=index,
                created_at=index,
            )
            for index, identifier in enumerate(("a", "b", "orphan"))
        )
        workspace = Workspace(
            id="workspace",
            title="Layout",
            kind="BRAINSTORM",
            source_entry_ids=(),
            created_at=0,
            updated_at=0,
            nodes=nodes,
            edges=(
                IdeaEdge("ab", "workspace", "a", "b", "EXPANDS"),
                IdeaEdge("ba", "workspace", "b", "a", "EXPANDS"),
            ),
        )

        self.assertEqual(
            (("a", 0, 0), ("b", 1, 0), ("orphan", 0, 1)),
            tuple(
                (position.node_id, position.column, position.row)
                for position in workspace_graph_layout(workspace)
            ),
        )

    def test_read_database_cached_reuses_and_invalidates(self) -> None:
        import os

        with tempfile.TemporaryDirectory() as temporary:
            database = Path(temporary) / "noice.db"
            connection = sqlite3.connect(database)
            connection.execute(
                """
                CREATE TABLE entries (
                    id TEXT PRIMARY KEY,
                    title TEXT NOT NULL,
                    transcript TEXT NOT NULL,
                    rawTranscript TEXT NOT NULL,
                    processingModel TEXT NOT NULL,
                    kind TEXT NOT NULL,
                    taskState TEXT NOT NULL,
                    language TEXT NOT NULL,
                    audioPath TEXT NOT NULL,
                    durationMs INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """
            )
            connection.execute(
                "INSERT INTO entries VALUES ('a','A','Text','Raw','Parakeet','NOTE','OPEN','GERMAN','',1,1,1)"
            )
            connection.commit()
            connection.close()

            first = NoiceRepository.read_database_cached(database)
            cache_file = database.parent / "noice.db.parsed.pickle"
            self.assertTrue(cache_file.is_file())
            second = NoiceRepository.read_database_cached(database)
            self.assertEqual(first, second)

            # Inhalt und mtime ändern -> Cache muss invalidiert werden.
            connection = sqlite3.connect(database)
            connection.execute("UPDATE entries SET title='B' WHERE id='a'")
            connection.commit()
            connection.close()
            stat = database.stat()
            os.utime(database, ns=(stat.st_atime_ns, stat.st_mtime_ns + 1_000_000_000))
            third = NoiceRepository.read_database_cached(database)
            self.assertEqual("B", third[0].title)

    def test_workspace_layout_matches_shared_golden_file(self) -> None:
        """P10: Android und Desktop teilen diese Golden-Datei (tests-shared/)."""
        import json

        golden_path = Path(__file__).resolve().parents[2] / "tests-shared" / "workspace_layout_golden.json"
        golden = json.loads(golden_path.read_text(encoding="utf-8"))
        nodes = tuple(
            IdeaNode(
                id=node["id"],
                workspace_id="ws",
                type="IDEA",
                content=node["id"],
                source_entry_ids=(),
                generated=True,
                accepted=True,
                sort_order=node["sortOrder"],
                created_at=node["createdAt"],
            )
            for node in golden["nodes"]
        )
        edges = tuple(
            IdeaEdge(
                id=f"{edge['from']}-{edge['to']}",
                workspace_id="ws",
                from_node_id=edge["from"],
                to_node_id=edge["to"],
                type="EXPANDS",
            )
            for edge in golden["edges"]
        )
        workspace = Workspace(
            id="ws",
            title="Golden",
            kind="BRAINSTORM",
            source_entry_ids=(),
            created_at=1,
            updated_at=2,
            nodes=nodes,
            edges=edges,
        )
        actual = [
            (position.node_id, position.column, position.row)
            for position in workspace_graph_layout(workspace)
        ]
        expected = [
            (entry["id"], entry["column"], entry["row"])
            for entry in golden["expectedLayout"]
        ]
        self.assertEqual(expected, actual)


class PendingSyncTest(unittest.TestCase):
    """F14/F15: Schutz der Pending-Datei und Auswertung des Checkpoints."""

    def test_push_pending_merges_concurrent_save(self) -> None:
        """Ein waehrend des Pushs gespeicherter Eintrag darf nicht verloren gehen."""
        with tempfile.TemporaryDirectory() as temporary:
            repository = NoiceRepository(Path(temporary))
            repository._write_pending({"entry-a": {"id": "entry-a", "title": "A"}})

            def fake_run(args: list[str], **kwargs: object) -> subprocess.CompletedProcess:
                if "update" in args:
                    # Simuliert ein Nutzer-Speichern zur Laufzeit des Pushs
                    # (gleicher gesperrter Pfad wie save_note).
                    with repository._pending_lock:
                        pending = repository._read_pending()
                        pending["entry-b"] = {"id": "entry-b", "title": "B"}
                        repository._write_pending(pending)
                    return subprocess.CompletedProcess(args, 0, "status=updated", "")
                return subprocess.CompletedProcess(args, 0, "", "")

            with (
                mock.patch(
                    "noice_desktop.repository.shutil.which",
                    return_value="/usr/bin/adb",
                ),
                mock.patch(
                    "noice_desktop.repository.subprocess.run",
                    side_effect=fake_run,
                ),
            ):
                pushed = repository._push_pending("serial")

            self.assertEqual(1, pushed)
            remaining = repository._read_pending()
            self.assertNotIn("entry-a", remaining)
            self.assertIn("entry-b", remaining)

    def test_checkpoint_error_aborts_sync(self) -> None:
        error_result = subprocess.CompletedProcess(
            [], 0, "status=error:database is locked", ""
        )
        with mock.patch(
            "noice_desktop.repository.subprocess.run", return_value=error_result
        ):
            with self.assertRaisesRegex(RuntimeError, "Checkpoint"):
                NoiceRepository._request_checkpoint("/usr/bin/adb", "serial")

        ok_result = subprocess.CompletedProcess([], 0, "status=ok", "")
        with mock.patch(
            "noice_desktop.repository.subprocess.run", return_value=ok_result
        ):
            NoiceRepository._request_checkpoint("/usr/bin/adb", "serial")


class SnapshotSwapTest(unittest.TestCase):
    """F16: Absturzsicherer Tausch des Snapshot-Ordners."""

    def _repository_with_snapshots(self, temporary: str) -> NoiceRepository:
        repository = NoiceRepository(Path(temporary))
        old_db = repository.snapshot_dir / "databases" / "noice.db"
        old_db.parent.mkdir(parents=True)
        old_db.write_text("alt", encoding="utf-8")
        replacement = repository.cache_dir / "snapshot-next"
        (replacement / "databases").mkdir(parents=True)
        (replacement / "databases" / "noice.db").write_text("neu", encoding="utf-8")
        return repository

    def test_replace_snapshot_swaps_and_cleans_up(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            repository = self._repository_with_snapshots(temporary)

            repository._replace_snapshot(repository.cache_dir / "snapshot-next")

            database = repository.snapshot_dir / "databases" / "noice.db"
            self.assertEqual("neu", database.read_text(encoding="utf-8"))
            self.assertFalse((repository.cache_dir / "snapshot-next").exists())
            self.assertFalse((repository.cache_dir / "snapshot-old").exists())

    def test_replace_snapshot_restores_old_state_on_failure(self) -> None:
        with tempfile.TemporaryDirectory() as temporary:
            repository = self._repository_with_snapshots(temporary)
            original_rename = Path.rename

            def failing_rename(self: Path, target: Path) -> Path:
                # Absturz genau nach dem Beiseitelegen des alten Snapshots.
                if self.name == "snapshot-next":
                    raise OSError("simulierter Absturz")
                return original_rename(self, target)

            with mock.patch.object(Path, "rename", failing_rename):
                with self.assertRaises(OSError):
                    repository._replace_snapshot(
                        repository.cache_dir / "snapshot-next"
                    )

            database = repository.snapshot_dir / "databases" / "noice.db"
            self.assertEqual("alt", database.read_text(encoding="utf-8"))
            self.assertFalse((repository.cache_dir / "snapshot-old").exists())

    def test_extract_rejects_path_traversal(self) -> None:
        buffer = io.BytesIO()
        with tarfile.open(fileobj=buffer, mode="w") as archive:
            payload = b"boese"
            info = tarfile.TarInfo("../evil.txt")
            info.size = len(payload)
            archive.addfile(info, io.BytesIO(payload))
        with tempfile.TemporaryDirectory() as temporary:
            with self.assertRaisesRegex(RuntimeError, "Unsicherer Pfad"):
                NoiceRepository._extract_database_archive(
                    buffer.getvalue(), Path(temporary)
                )


if __name__ == "__main__":
    unittest.main()
