# Iteration 5 – Ergebnis

**Datum:** 2026-08-25
**Plan:** [iteration-05-plan.md](iteration-05-plan.md)
**Status:** Abgeschlossen, alle Abnahmekriterien erfüllt.

## Umgesetzte Änderungen

### F14 – Race um `pending-updates.json` behoben
- **Datei:** `desktop/noice_desktop/repository.py`
- Strategie: **Lock + merge-basiertes Schreiben**. Neues Instanz-
  `threading.Lock` `self._pending_lock` (UI-Thread und `RefreshThread`
  teilen dieselbe Repository-Instanz). `save_note` führt Read-Modify-Write
  komplett unter dem Lock aus. `_push_pending` liest den Ausgangszustand
  kurz unter dem Lock, pusht **ohne** Lock (kein UI-Blocking während der
  Netzwerkaufrufe) und entfernt die übertragenen IDs am Ende merge-basiert
  (frisch lesen → übertragene IDs entfernen → schreiben, alles unter dem
  Lock). Ein paralleles Speichern während des Pushs geht nicht mehr
  verloren.

### F15 – Checkpoint-Fehler werden erkannt
- **Datei:** `desktop/noice_desktop/repository.py` (`_request_checkpoint`)
- Returncode und `status=error` in stdout/stderr werden ausgewertet; bei
  Fehlschlag `RuntimeError("WAL-Checkpoint auf dem Gerät fehlgeschlagen: …")`.
  Der Fehler läuft über `refresh()` → `_friendly_error` in den sichtbaren
  Status; der Sync bricht kontrolliert ab, statt mit potenziell defekter
  WAL weiterzulaufen — konsistent zum bestehenden Fehlermuster.

### F16 – Atomarer Snapshot-Tausch
- **Datei:** `desktop/noice_desktop/repository.py`, neue Methode
  `_replace_snapshot(replacement)`: alter Ordner per `rename` nach
  `snapshot-old` beiseitelegen → neuen an die Zielposition verschieben →
  alten löschen. Schlägt der zweite Rename fehl, wird `snapshot-old`
  zurückbenannt — der Offline-Fallback bleibt erhalten.

### F17 – Export-Endung folgt dem gewählten Filter
- **Datei:** `desktop/noice_desktop/detail_pane.py`, neue testbare
  Modulfunktion `export_target_path(path, markdown)`: fehlende Endung wird
  ergänzt, `.md`/`.txt`-Mismatch wird an den Dialog-Filter angeglichen,
  fremde Endungen bleiben unangetastet. `_export_note` nutzt sie statt der
  Inline-Logik.

## Neue Tests (8)

- `test_repository.py::PendingSyncTest`:
  - `test_push_pending_merges_concurrent_save` — gemocktes `subprocess.run`
    schreibt während des Pushs einen zweiten Eintrag; am Ende ist der
    gepushte Eintrag weg, der neue erhalten (deterministisch).
  - `test_checkpoint_error_aborts_sync` — `status=error:...` → RuntimeError;
    `status=ok` → kein Fehler.
- `test_repository.py::SnapshotSwapTest`:
  - `test_replace_snapshot_swaps_and_cleans_up`
  - `test_replace_snapshot_restores_old_state_on_failure` — alter Snapshot
    bleibt intakt, kein `snapshot-old`-Rest.
  - Bonus: `test_extract_rejects_path_traversal` — Tar mit `../evil.txt`
    → RuntimeError „Unsicherer Pfad".
- `test_detail_pane.py::ExportTargetPathTest` — Mismatch-Angleichung in
  beide Richtungen, passende Endung unverändert, fehlende Endung ergänzt.

## Verifikation

- `cd desktop && python3 -m pytest tests -q` → **28 passed**
  (20 alte + 8 neue).
- mypy nicht installiert → nicht blockierend übersprungen (nichts
  systemweit installiert).

## Übergabe an Iteration 6

- Desktop-CI-Job ist rot: fehlender `pythonpath`/Arbeitsverzeichnis-Fix und
  fehlende `libegl1` auf dem Runner (`.github/workflows/ci.yml:53-55`).
- Overlay-Suche inkonsistent zur Hauptfenster-Suche (`overlay.py:77-86`
  sucht ohne `raw_transcript`/Chat-Inhalte).
- `desktop/README.md` dokumentiert die Testausführung nicht.
- `mypy.ini`-Kommentar beschreibt einen „geplanten CI-Aufruf", den es nicht
  gibt.
- Magic Numbers in `detail_pane.py` (124/125-Inkonsistenz), `graph.py`,
  `note_list.py`, ADB-Timeouts.
