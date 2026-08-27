from __future__ import annotations

import io
import base64
import re
import json
import pickle
import shutil
import sqlite3
import subprocess
import tarfile
import tempfile
import threading
from dataclasses import dataclass, replace
from datetime import date, datetime
from pathlib import Path


PACKAGE_NAME = "de.noice.app"
SYNC_URI = "content://de.noice.app.sync"


@dataclass(frozen=True)
class TextMark:
    start_offset: int
    end_offset: int
    selected_text: str
    status: str


@dataclass(frozen=True)
class NoteChatMessage:
    id: str
    entry_id: str
    role: str
    content: str
    backend: str
    provider: str
    model: str
    created_at: int


@dataclass(frozen=True)
class DerivedText:
    id: str
    entry_id: str
    kind: str
    content: str
    source_entry_ids: tuple[str, ...]
    source_hash: str
    model_hash: str
    runtime_version: str
    prompt_version: str
    created_at: int

    @property
    def kind_label(self) -> str:
        return {
            "SUMMARY": "Zusammenfassung",
            "SUGGESTIONS": "Vorschläge",
            "ESSENCE": "Essenz",
        }.get(self.kind, self.kind.title())

    @property
    def created_label(self) -> str:
        return datetime.fromtimestamp(self.created_at / 1000).strftime("%d.%m.%Y · %H:%M")


@dataclass(frozen=True)
class IdeaNode:
    id: str
    workspace_id: str
    type: str
    content: str
    source_entry_ids: tuple[str, ...]
    generated: bool
    accepted: bool
    sort_order: int
    created_at: int
    criterion_weight: int | None = None

    @property
    def type_label(self) -> str:
        return {
            "QUESTION": "Frage",
            "OPTION": "Option",
            "CRITERION": "Kriterium",
            "CONSEQUENCE": "Folge",
            "ASSUMPTION": "Annahme",
            "IDEA": "Idee",
            "COUNTERPOINT": "Gegenargument",
            "NEXT_STEP": "Nächster Schritt",
        }.get(self.type, self.type.replace("_", " ").title())


@dataclass(frozen=True)
class IdeaEdge:
    id: str
    workspace_id: str
    from_node_id: str
    to_node_id: str
    type: str


@dataclass(frozen=True)
class Workspace:
    id: str
    title: str
    kind: str
    source_entry_ids: tuple[str, ...]
    created_at: int
    updated_at: int
    nodes: tuple[IdeaNode, ...] = ()
    edges: tuple[IdeaEdge, ...] = ()

    @property
    def kind_label(self) -> str:
        return {
            "BRAINSTORM": "Gedankenlandkarte",
            "DECISION": "Entscheidungsbaum",
        }.get(self.kind, self.kind.title())


@dataclass(frozen=True)
class OutlineNode:
    node: IdeaNode
    edge_type: str | None
    children: tuple["OutlineNode", ...] = ()
    reference: bool = False
    cycle: bool = False


@dataclass(frozen=True)
class GraphPosition:
    node_id: str
    column: int
    row: int


@dataclass(frozen=True)
class Note:
    id: str
    title: str
    transcript: str
    raw_transcript: str
    processing_model: str
    kind: str
    task_state: str
    language: str
    audio_path: str
    duration_ms: int
    created_at: int
    updated_at: int
    archived_at: int | None = None
    pinned_at: int | None = None
    task_priority: int = 0
    due_date: str | None = None
    tags: tuple[str, ...] = ()
    marks: tuple[TextMark, ...] = ()
    derived_texts: tuple[DerivedText, ...] = ()
    workspaces: tuple[Workspace, ...] = ()
    chat_messages: tuple[NoteChatMessage, ...] = ()

    @property
    def created_label(self) -> str:
        return datetime.fromtimestamp(self.created_at / 1000).strftime("%d.%m.%Y · %H:%M")

    @property
    def local_date(self) -> date:
        return datetime.fromtimestamp(self.created_at / 1000).date()

    @property
    def duration_label(self) -> str:
        seconds = max(0, self.duration_ms // 1000)
        return f"{seconds // 60:02d}:{seconds % 60:02d}"

    @property
    def kind_label(self) -> str:
        return {
            "INBOX": "Inbox",
            "NOTE": "Notiz",
            "TASK": "Task",
            "DREAM": "Traum",
        }.get(self.kind, self.kind.title())


def group_notes_by_local_date(notes: list[Note]) -> list[tuple[date, list[Note]]]:
    """Return newest-first notes grouped by their local calendar day."""
    groups: dict[date, list[Note]] = {}
    for note in sorted(notes, key=lambda candidate: candidate.created_at, reverse=True):
        groups.setdefault(note.local_date, []).append(note)
    return sorted(groups.items(), key=lambda group: group[0], reverse=True)


def note_matches(note: Note, query: str) -> bool:
    """Shared search predicate for the main window and the mini overlay (F19).

    An empty or whitespace-only query matches every note. Otherwise the
    case-insensitive needle is searched in the title, the transcript, the
    raw transcript and the contents of the saved chat messages.
    """
    needle = query.strip().casefold()
    if not needle:
        return True
    return (
        needle in note.title.casefold()
        or needle in note.transcript.casefold()
        or needle in note.raw_transcript.casefold()
        or any(needle in message.content.casefold() for message in note.chat_messages)
    )


def local_date_label(value: date, today: date | None = None) -> str:
    reference = today or datetime.now().date()
    if value == reference:
        return "Heute"
    weekday = (
        "Montag",
        "Dienstag",
        "Mittwoch",
        "Donnerstag",
        "Freitag",
        "Samstag",
        "Sonntag",
    )[value.weekday()]
    return f"{weekday}, {value:%d.%m.%Y}"


def parse_source_ids(value: str | None) -> tuple[str, ...]:
    """Parse the Room source-id encoding while tolerating future JSON snapshots."""
    if not value:
        return ()
    stripped = value.strip()
    if stripped.startswith("["):
        try:
            decoded = json.loads(stripped)
            if isinstance(decoded, list):
                return tuple(
                    identifier.strip()
                    for identifier in decoded
                    if isinstance(identifier, str) and identifier.strip()
                )
        except json.JSONDecodeError:
            pass
    return tuple(
        identifier.strip()
        for identifier in stripped.split("\u001f")
        if identifier.strip()
    )


def workspace_outline(workspace: Workspace) -> tuple[OutlineNode, ...]:
    """Build a stable forest from a possibly incomplete, cyclic or shared graph."""
    nodes = {node.id: node for node in workspace.nodes}
    order = lambda identifier: (
        nodes[identifier].sort_order,
        nodes[identifier].created_at,
        identifier,
    )
    children: dict[str, list[tuple[str, str]]] = {}
    targeted: set[str] = set()
    for edge in workspace.edges:
        if edge.from_node_id not in nodes or edge.to_node_id not in nodes:
            continue
        children.setdefault(edge.from_node_id, []).append((edge.to_node_id, edge.type))
        targeted.add(edge.to_node_id)
    for values in children.values():
        values.sort(key=lambda value: order(value[0]))

    roots = sorted((identifier for identifier in nodes if identifier not in targeted), key=order)
    if not roots:
        roots = sorted(nodes, key=order)
    emitted: set[str] = set()

    def build(
        identifier: str,
        edge_type: str | None,
        ancestors: frozenset[str],
    ) -> OutlineNode:
        node = nodes[identifier]
        if identifier in ancestors:
            return OutlineNode(node, edge_type, cycle=True)
        if identifier in emitted:
            return OutlineNode(node, edge_type, reference=True)
        emitted.add(identifier)
        next_ancestors = ancestors | {identifier}
        return OutlineNode(
            node=node,
            edge_type=edge_type,
            children=tuple(
                build(child_id, child_edge, next_ancestors)
                for child_id, child_edge in children.get(identifier, ())
            ),
        )

    forest: list[OutlineNode] = []
    for identifier in roots:
        if identifier not in emitted:
            forest.append(build(identifier, None, frozenset()))
    for identifier in sorted(nodes, key=order):
        if identifier not in emitted:
            forest.append(build(identifier, None, frozenset()))
    return tuple(forest)


def workspace_graph_layout(workspace: Workspace) -> tuple[GraphPosition, ...]:
    """Mirror Android's stable, cycle-safe layered workspace layout."""
    ordered = sorted(
        workspace.nodes,
        key=lambda node: (node.sort_order, node.created_at, node.id),
    )
    node_ids = {node.id for node in ordered}
    order_index = {node.id: index for index, node in enumerate(ordered)}
    incoming = {node.id: 0 for node in ordered}
    children: dict[str, list[str]] = {}
    for edge in workspace.edges:
        if edge.from_node_id not in node_ids or edge.to_node_id not in node_ids:
            continue
        children.setdefault(edge.from_node_id, []).append(edge.to_node_id)
        incoming[edge.to_node_id] += 1
    for values in children.values():
        values.sort(key=order_index.__getitem__)

    columns: dict[str, int] = {}
    queue = [node.id for node in ordered if incoming[node.id] == 0]
    columns.update((identifier, 0) for identifier in queue)

    def drain() -> None:
        while queue:
            parent = queue.pop(0)
            next_column = columns[parent] + 1
            for child in children.get(parent, ()):
                if child not in columns:
                    columns[child] = next_column
                    queue.append(child)

    drain()
    for node in ordered:
        if node.id not in columns:
            columns[node.id] = 0
            queue.append(node.id)
            drain()

    next_rows: dict[int, int] = {}
    positions: list[GraphPosition] = []
    for node in ordered:
        column = columns[node.id]
        row = next_rows.get(column, 0)
        next_rows[column] = row + 1
        positions.append(GraphPosition(node.id, column, row))
    return tuple(positions)


class NoiceRepository:
    def __init__(self, cache_dir: Path | None = None) -> None:
        self.cache_dir = cache_dir or Path.home() / ".cache" / "noice-desktop"
        self.snapshot_dir = self.cache_dir / "snapshot"
        self.config_dir = Path.home() / ".config" / "noice-desktop"
        self.endpoints_file = self.config_dir / "adb-endpoints"
        self.pending_file = self.cache_dir / "pending-updates.json"
        # Schuetzt den Read-Modify-Write-Zyklus der Pending-Datei zwischen
        # UI-Thread (save_note) und RefreshThread (_push_pending) (F14).
        self._pending_lock = threading.Lock()

    def refresh(self) -> tuple[list[Note], str]:
        try:
            serial = self._connect_device()
            pushed = self._push_pending(serial)
            self._pull_snapshot(serial)
            transport = "WLAN" if ":" in serial else "USB"
            suffix = f" · {pushed} Änderung(en) übertragen" if pushed else ""
            return self.read_cached(), f"Mit Android über {transport} synchronisiert{suffix}"
        except Exception as error:
            cached = self.read_cached()
            if cached:
                return cached, f"Offline-Cache · {self._friendly_error(error)}"
            raise RuntimeError(self._friendly_error(error)) from error

    def save_note(self, note: Note, title: str, transcript: str) -> Note:
        updated = replace(
            note,
            title=title.strip() or note.title,
            transcript=transcript.strip(),
            updated_at=int(datetime.now().timestamp() * 1000),
        )
        with self._pending_lock:
            pending = self._read_pending()
            pending[note.id] = self._sync_payload(updated)
            self._write_pending(pending)
        return updated

    @staticmethod
    def format_export(note: Note, markdown: bool) -> str:
        metadata = [
            ("Typ", note.kind_label),
            ("Sprache", "Deutsch" if note.language == "GERMAN" else "English"),
            ("Erstellt", note.created_label),
        ]
        if note.kind == "TASK":
            metadata.append(
                ("Status", "Erledigt" if note.task_state == "DONE" else "Offen")
            )
        if markdown:
            lines = [f"# {note.title}", ""]
            lines.extend(f"- {label}: {value}" for label, value in metadata)
        else:
            lines = [note.title, ""]
            lines.extend(f"{label}: {value}" for label, value in metadata)
        body = NoiceRepository.marked_markdown(note) if markdown else note.transcript
        return "\n".join([*lines, "", body, ""])

    @staticmethod
    def marked_markdown(note: Note) -> str:
        text = note.transcript
        for mark in reversed(NoiceRepository._valid_marks(note)):
            text = (
                text[: mark.start_offset]
                + "**"
                + text[mark.start_offset : mark.end_offset]
                + "**"
                + text[mark.end_offset :]
            )
        return text

    @staticmethod
    def marked_html(note: Note) -> str:
        import html

        pieces: list[str] = []
        cursor = 0
        for mark in NoiceRepository._valid_marks(note):
            pieces.append(html.escape(note.transcript[cursor : mark.start_offset]))
            pieces.append("<strong>")
            pieces.append(html.escape(note.transcript[mark.start_offset : mark.end_offset]))
            pieces.append("</strong>")
            cursor = mark.end_offset
        pieces.append(html.escape(note.transcript[cursor:]))
        return "<div style='white-space: pre-wrap'>" + "".join(pieces) + "</div>"

    @staticmethod
    def _valid_marks(note: Note) -> list[TextMark]:
        return [
            mark
            for mark in sorted(note.marks, key=lambda value: value.start_offset)
            if mark.status != "ORPHANED"
            and 0 <= mark.start_offset < mark.end_offset <= len(note.transcript)
            and note.transcript[mark.start_offset : mark.end_offset] == mark.selected_text
        ]

    def read_cached(self) -> list[Note]:
        database = self.snapshot_dir / "databases" / "noice.db"
        if not database.is_file():
            return []
        return self.read_database_cached(database)

    @classmethod
    def read_database_cached(cls, database: Path) -> list[Note]:
        """Parse the snapshot, caching the result next to the database file.

        The cache is keyed on mtime+size, so a freshly pulled snapshot (or any
        modification) invalidates it automatically. The pickle lives in our
        own cache directory and is only ever written by this app.
        """
        cache_file = database.parent / f"{database.name}.parsed.pickle"
        stat = database.stat()
        key = (stat.st_mtime_ns, stat.st_size)
        try:
            cached_key, cached_notes = pickle.loads(cache_file.read_bytes())
            if cached_key == key:
                return cached_notes
        except (OSError, ValueError, TypeError, pickle.UnpicklingError, EOFError):
            pass
        notes = cls.read_database(database)
        try:
            cache_file.write_bytes(pickle.dumps((key, notes)))
        except OSError:
            pass
        return notes

    @staticmethod
    def read_database(database: Path) -> list[Note]:
        connection = sqlite3.connect(f"file:{database}?mode=ro", uri=True)
        connection.row_factory = sqlite3.Row
        try:
            entry_columns = {
                row[1] for row in connection.execute("PRAGMA table_info(entries)").fetchall()
            }
            archived_expression = "archivedAt" if "archivedAt" in entry_columns else "NULL AS archivedAt"
            pinned_expression = "pinnedAt" if "pinnedAt" in entry_columns else "NULL AS pinnedAt"
            priority_expression = "taskPriority" if "taskPriority" in entry_columns else "0 AS taskPriority"
            due_expression = "dueDate" if "dueDate" in entry_columns else "NULL AS dueDate"
            rows = connection.execute(
                f"""
                SELECT id, title, transcript, rawTranscript, processingModel,
                       kind, taskState, language, audioPath, durationMs,
                       createdAt, updatedAt, {archived_expression}, {pinned_expression},
                       {priority_expression}, {due_expression}
                FROM entries
                ORDER BY createdAt DESC
                """
            ).fetchall()
            table_names = {
                row[0]
                for row in connection.execute(
                    "SELECT name FROM sqlite_master WHERE type='table'"
                ).fetchall()
            }
            tags_by_entry: dict[str, list[str]] = {}
            if "entry_tags" in table_names:
                for tag in connection.execute(
                    "SELECT entryId, normalizedName FROM entry_tags ORDER BY normalizedName"
                ).fetchall():
                    tags_by_entry.setdefault(tag["entryId"], []).append(tag["normalizedName"])
            marks_by_entry: dict[str, list[TextMark]] = {}
            if "entry_marks" in table_names:
                for mark in connection.execute(
                    """
                    SELECT entryId, startOffset, endOffset, selectedText, status
                    FROM entry_marks
                    ORDER BY startOffset
                    """
                ).fetchall():
                    marks_by_entry.setdefault(mark["entryId"], []).append(
                        TextMark(
                            start_offset=mark["startOffset"],
                            end_offset=mark["endOffset"],
                            selected_text=mark["selectedText"],
                            status=mark["status"],
                        )
                    )
            derived_by_entry: dict[str, list[DerivedText]] = {}
            if "derived_texts" in table_names:
                for value in connection.execute(
                    """
                    SELECT id, entryId, kind, content, sourceEntryIds, sourceHash,
                           modelHash, runtimeVersion, promptVersion, createdAt
                    FROM derived_texts
                    ORDER BY createdAt DESC
                    """
                ).fetchall():
                    derived = DerivedText(
                        id=value["id"],
                        entry_id=value["entryId"],
                        kind=value["kind"],
                        content=value["content"],
                        source_entry_ids=parse_source_ids(value["sourceEntryIds"]),
                        source_hash=value["sourceHash"],
                        model_hash=value["modelHash"],
                        runtime_version=value["runtimeVersion"],
                        prompt_version=value["promptVersion"],
                        created_at=value["createdAt"],
                    )
                    related_ids = set(derived.source_entry_ids) | {derived.entry_id}
                    for entry_id in related_ids:
                        derived_by_entry.setdefault(entry_id, []).append(derived)

            chat_by_entry: dict[str, list[NoteChatMessage]] = {}
            if "note_chat_messages" in table_names:
                for value in connection.execute(
                    """
                    SELECT id, entryId, role, content, backend, provider, model, createdAt
                    FROM note_chat_messages
                    ORDER BY createdAt
                    """
                ).fetchall():
                    chat_by_entry.setdefault(value["entryId"], []).append(
                        NoteChatMessage(
                            id=value["id"],
                            entry_id=value["entryId"],
                            role=value["role"],
                            content=value["content"],
                            backend=value["backend"],
                            provider=value["provider"],
                            model=value["model"],
                            created_at=value["createdAt"],
                        )
                    )

            workspaces_by_entry: dict[str, list[Workspace]] = {}
            required_graph_tables = {"workspaces", "idea_nodes", "idea_edges"}
            if required_graph_tables.issubset(table_names):
                weights_by_node: dict[str, int] = {}
                if "criterion_weights" in table_names:
                    weights_by_node = {
                        row["criterionNodeId"]: row["weight"]
                        for row in connection.execute(
                            "SELECT criterionNodeId, weight FROM criterion_weights"
                        ).fetchall()
                    }
                nodes_by_workspace: dict[str, list[IdeaNode]] = {}
                for value in connection.execute(
                    """
                    SELECT id, workspaceId, type, content, sourceEntryIds, generated,
                           accepted, sortOrder, createdAt
                    FROM idea_nodes
                    ORDER BY sortOrder, createdAt, id
                    """
                ).fetchall():
                    nodes_by_workspace.setdefault(value["workspaceId"], []).append(
                        IdeaNode(
                            id=value["id"],
                            workspace_id=value["workspaceId"],
                            type=value["type"],
                            content=value["content"],
                            source_entry_ids=parse_source_ids(value["sourceEntryIds"]),
                            generated=bool(value["generated"]),
                            accepted=bool(value["accepted"]),
                            sort_order=value["sortOrder"],
                            created_at=value["createdAt"],
                            criterion_weight=weights_by_node.get(value["id"]),
                        )
                    )
                edges_by_workspace: dict[str, list[IdeaEdge]] = {}
                for value in connection.execute(
                    """
                    SELECT id, workspaceId, fromNodeId, toNodeId, type
                    FROM idea_edges
                    ORDER BY id
                    """
                ).fetchall():
                    edges_by_workspace.setdefault(value["workspaceId"], []).append(
                        IdeaEdge(
                            id=value["id"],
                            workspace_id=value["workspaceId"],
                            from_node_id=value["fromNodeId"],
                            to_node_id=value["toNodeId"],
                            type=value["type"],
                        )
                    )
                for value in connection.execute(
                    """
                    SELECT id, title, kind, sourceEntryIds, createdAt, updatedAt
                    FROM workspaces
                    ORDER BY updatedAt DESC
                    """
                ).fetchall():
                    workspace = Workspace(
                        id=value["id"],
                        title=value["title"],
                        kind=value["kind"],
                        source_entry_ids=parse_source_ids(value["sourceEntryIds"]),
                        created_at=value["createdAt"],
                        updated_at=value["updatedAt"],
                        nodes=tuple(nodes_by_workspace.get(value["id"], ())),
                        edges=tuple(edges_by_workspace.get(value["id"], ())),
                    )
                    related_ids = set(workspace.source_entry_ids)
                    for node in workspace.nodes:
                        related_ids.update(node.source_entry_ids)
                    for entry_id in related_ids:
                        workspaces_by_entry.setdefault(entry_id, []).append(workspace)
            return [
                Note(
                    id=row["id"],
                    title=row["title"],
                    transcript=row["transcript"],
                    raw_transcript=row["rawTranscript"],
                    processing_model=row["processingModel"],
                    kind=row["kind"],
                    task_state=row["taskState"],
                    language=row["language"],
                    audio_path=row["audioPath"],
                    duration_ms=row["durationMs"],
                    created_at=row["createdAt"],
                    updated_at=row["updatedAt"],
                    archived_at=row["archivedAt"],
                    pinned_at=row["pinnedAt"],
                    task_priority=row["taskPriority"],
                    due_date=row["dueDate"],
                    tags=tuple(tags_by_entry.get(row["id"], ())),
                    marks=tuple(marks_by_entry.get(row["id"], ())),
                    derived_texts=tuple(derived_by_entry.get(row["id"], ())),
                    workspaces=tuple(workspaces_by_entry.get(row["id"], ())),
                    chat_messages=tuple(chat_by_entry.get(row["id"], ())),
                )
                for row in rows
            ]
        finally:
            connection.close()

    def _connect_device(self) -> str:
        adb = shutil.which("adb")
        if not adb:
            raise RuntimeError("ADB ist auf diesem PC nicht installiert.")

        devices = self._connected_devices(adb)
        if devices:
            return devices[0]

        if self.endpoints_file.is_file():
            for endpoint in self.endpoints_file.read_text(encoding="utf-8").splitlines():
                endpoint = endpoint.strip()
                if not endpoint:
                    continue
                subprocess.run(
                    [adb, "connect", endpoint],
                    capture_output=True,
                    text=True,
                    timeout=8,
                    check=False,
                )
            devices = self._connected_devices(adb)
            if devices:
                return devices[0]

        raise RuntimeError(
            "Kein Android-Gerät gefunden. Einmal per USB verbinden und "
            "desktop/setup-wifi.sh ausführen."
        )

    @staticmethod
    def _connected_devices(adb: str) -> list[str]:
        result = subprocess.run(
            [adb, "devices"],
            capture_output=True,
            text=True,
            timeout=5,
            check=False,
        )
        if result.returncode != 0:
            return []
        serials = [
            line.split()[0]
            for line in result.stdout.splitlines()[1:]
            if len(line.split()) >= 2 and line.split()[1] == "device"
        ]
        return sorted(
            serials,
            key=lambda serial: (
                0 if serial.startswith("100.") else 1 if ":" in serial else 2,
                serial,
            ),
        )

    def _pull_snapshot(self, serial: str) -> None:
        adb = shutil.which("adb")
        if not adb:
            raise RuntimeError("ADB ist auf diesem PC nicht installiert.")

        # WAL-Checkpoint auf dem Geraet anfordern, damit der Snapshot
        # konsistent ist (P30); anschliessend Fingerprint vergleichen und
        # unveraenderte Datenbanken gar nicht erst kopieren (P24).
        self._request_checkpoint(adb, serial)
        fingerprint = self._device_fingerprint(adb, serial)
        fingerprint_file = self.cache_dir / "snapshot-fingerprint"
        snapshot_db = self.snapshot_dir / "databases" / "noice.db"
        if (
            fingerprint is not None
            and snapshot_db.is_file()
            and fingerprint_file.is_file()
            and fingerprint_file.read_text(encoding="utf-8") == fingerprint
        ):
            return

        archive = subprocess.run(
            [
                adb,
                "-s",
                serial,
                "exec-out",
                "run-as",
                PACKAGE_NAME,
                "tar",
                "-cf",
                "-",
                "databases",
            ],
            capture_output=True,
            timeout=15,
            check=False,
        )
        if archive.returncode != 0 or not archive.stdout:
            details = archive.stderr.decode(errors="replace").strip()
            raise RuntimeError(details or "Noice-Daten konnten nicht gelesen werden.")

        self.cache_dir.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix="snapshot-", dir=self.cache_dir) as temporary:
            temporary_path = Path(temporary)
            self._extract_database_archive(archive.stdout, temporary_path)
            database = temporary_path / "databases" / "noice.db"
            if not database.is_file():
                raise RuntimeError("Die Noice-Datenbank fehlt im Android-Snapshot.")

            replacement = self.cache_dir / "snapshot-next"
            if replacement.exists():
                shutil.rmtree(replacement)
            shutil.copytree(temporary_path, replacement)
            self._replace_snapshot(replacement)
        if fingerprint is not None:
            fingerprint_file.write_text(fingerprint, encoding="utf-8")

    def _replace_snapshot(self, replacement: Path) -> None:
        """Tauscht den Snapshot aus, ohne den alten Stand vorher zu zerstoeren.

        Der alte Ordner wird per rename beiseitegelegt und erst geloescht,
        wenn der neue an der Zielposition liegt; schlaegt der Tausch fehl,
        wird der alte Stand zurueckbenannt, damit der Offline-Fallback
        erhalten bleibt (F16).
        """
        previous = self.cache_dir / "snapshot-old"
        if previous.exists():
            shutil.rmtree(previous)
        moved_aside = False
        try:
            if self.snapshot_dir.exists():
                self.snapshot_dir.rename(previous)
                moved_aside = True
            replacement.rename(self.snapshot_dir)
        except OSError:
            if moved_aside and not self.snapshot_dir.exists():
                previous.rename(self.snapshot_dir)
            raise
        if moved_aside:
            shutil.rmtree(previous)

    @staticmethod
    def _request_checkpoint(adb: str, serial: str) -> None:
        result = subprocess.run(
            [
                adb, "-s", serial, "shell", "content", "call",
                "--uri", SYNC_URI, "--method", "checkpoint", "--arg", "x",
            ],
            capture_output=True,
            text=True,
            timeout=10,
            check=False,
        )
        # Android meldet Fehler als "status=error:..."; ohne ausgewertetes
        # Ergebnis kann der Snapshot eine nicht leere WAL ohne -shm-Datei
        # enthalten und waere im Read-only-Modus unlesbar (F15).
        output = f"{result.stdout}\n{result.stderr}"
        if result.returncode != 0 or "status=error" in output:
            detail = output.strip() or f"Exit-Code {result.returncode}"
            raise RuntimeError(
                f"WAL-Checkpoint auf dem Gerät fehlgeschlagen: {detail}"
            )

    @staticmethod
    def _device_fingerprint(adb: str, serial: str) -> str | None:
        result = subprocess.run(
            [
                adb, "-s", serial, "shell", "content", "call",
                "--uri", SYNC_URI, "--method", "dbinfo", "--arg", "x",
            ],
            capture_output=True,
            text=True,
            timeout=10,
            check=False,
        )
        if result.returncode != 0:
            return None
        match = re.search(r"data=([0-9-]+)", result.stdout)
        return match.group(1) if match else None

    def _push_pending(self, serial: str) -> int:
        adb = shutil.which("adb")
        if not adb:
            return 0
        with self._pending_lock:
            pending = self._read_pending()
        completed: list[str] = []
        pushed = 0
        for identifier, payload in pending.items():
            encoded = base64.urlsafe_b64encode(
                json.dumps(payload, ensure_ascii=False).encode("utf-8")
            ).decode("ascii")
            result = subprocess.run(
                [
                    adb,
                    "-s",
                    serial,
                    "shell",
                    "content",
                    "call",
                    "--uri",
                    SYNC_URI,
                    "--method",
                    "update",
                    "--arg",
                    encoded,
                ],
                capture_output=True,
                text=True,
                timeout=10,
                check=False,
            )
            output = f"{result.stdout}\n{result.stderr}"
            if "status=updated" in output:
                pushed += 1
                completed.append(identifier)
            elif "status=stale" in output or "status=missing" in output:
                completed.append(identifier)
            elif result.returncode != 0:
                break
        # Uebertragene Eintraege entfernen, aber dabei frisch lesen und unter
        # Sperre mergen: Ein paralleles save_note darf nicht ueberschrieben
        # werden (F14).
        with self._pending_lock:
            merged = self._read_pending()
            for identifier in completed:
                merged.pop(identifier, None)
            self._write_pending(merged)
        return pushed

    @staticmethod
    def _sync_payload(note: Note) -> dict[str, object]:
        return {
            "id": note.id,
            "title": note.title,
            "transcript": note.transcript,
            "kind": note.kind,
            "taskState": note.task_state,
            "updatedAt": note.updated_at,
        }

    def _read_pending(self) -> dict[str, dict[str, object]]:
        if not self.pending_file.is_file():
            return {}
        try:
            data = json.loads(self.pending_file.read_text(encoding="utf-8"))
            return data if isinstance(data, dict) else {}
        except (OSError, json.JSONDecodeError):
            return {}

    def _write_pending(self, pending: dict[str, dict[str, object]]) -> None:
        self.cache_dir.mkdir(parents=True, exist_ok=True)
        self.pending_file.write_text(
            json.dumps(pending, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )

    @staticmethod
    def _extract_database_archive(payload: bytes, destination: Path) -> None:
        destination_root = destination.resolve()
        with tarfile.open(fileobj=io.BytesIO(payload), mode="r:") as archive:
            for member in archive.getmembers():
                member_path = (destination / member.name).resolve()
                if destination_root not in member_path.parents and member_path != destination_root:
                    raise RuntimeError("Unsicherer Pfad im Android-Snapshot.")
                if member.isfile() or member.isdir():
                    archive.extract(member, destination)

    @staticmethod
    def _friendly_error(error: Exception) -> str:
        message = str(error).strip()
        if "unknown package" in message:
            return "Noice ist auf dem Gerät nicht als Debug-App erreichbar."
        if "unauthorized" in message:
            return "USB-Debugging muss auf dem Telefon bestätigt werden."
        return message or "Synchronisierung fehlgeschlagen."
