# Iteration 5 – Plan

**Datum:** 2026-08-25
**Fokus:** Desktop-App (Python/PySide6): Datenverlust- und Robustheits-Bugs

## Analyse (Phase 1)

Erste vollständige Analyse der Desktop-App (`desktop/noice_desktop`).
Testausgangslage: `cd desktop && python3 -m pytest tests` → **20 Tests,
alle grün** (lokal). Die CI (`desktop`-Job in `.github/workflows/ci.yml`)
ist dagegen rot (Importpfad + fehlende `libEGL`) — eigener Kandidat für
eine spätere Iteration.

Ausgewählte, im Code verifizierte Befunde:

**F14 – Race um `pending-updates.json` zwischen UI-Thread und RefreshThread**
- `desktop/noice_desktop/repository.py:838-852` (`_read_pending`/`_write_pending`
  ohne Sperre), Aufrufer `detail_pane.py:271-283`, `refresh.py:18-23`
- Läuft ein Refresh, während der Nutzer speichert, überschreibt das finale
  `_write_pending` von `_push_pending` die gerade gespeicherte Änderung →
  Update geht ohne Fehlermeldung verloren.

**F15 – `_request_checkpoint` ignoriert das Ergebnis vollständig**
- `desktop/noice_desktop/repository.py:753-764`
- Die Android-Seite meldet Fehler als `status=error:...`
  (`NoiceSyncProvider.kt:48`); der Desktop prüft weder Returncode noch
  Ausgabe. Bei fehlgeschlagenem Checkpoint kann der Snapshot eine
  nicht-leere WAL ohne `-shm` enthalten; `read_database` öffnet `mode=ro`
  (`repository.py:455`) → WAL-Recovery schlägt fehl, der ganze Sync bricht
  ab.

**F16 – Snapshot-Tausch ist nicht atomar**
- `desktop/noice_desktop/repository.py:743-749`
- Zwischen `shutil.rmtree(self.snapshot_dir)` und `replacement.rename(...)`
  zerstört ein Absturz den letzten guten Snapshot — der Offline-Fallback
  ist dann weg.

**F17 – Export: Markdown landet bei Suffix-Mismatch in `.txt`**
- `desktop/noice_desktop/detail_pane.py:247-251`
- Das Format wird aus dem Dialog-Filter abgeleitet, aber nur bei fehlendem
  Suffix ergänzt. `notiz.txt` bei aktivem Markdown-Filter → Markdown-Inhalt
  in `.txt`-Datei (und umgekehrt).

## Ziel (Phase 2)

Kein stiller Datenverlust mehr bei parallelem Speichern/Refresh, erkannte
Checkpoint-Fehler, absturzsicherer Snapshot-Tausch und konsistente
Export-Dateiendungen.

## Vorgehen

1. **F14:** `threading.Lock` um den Read-Modify-Write-Zyklus der
   Pending-Datei (oder merge-basiertes Schreiben: frisch lesen, eigene
   Änderung einfügen, schreiben). UI- und Refresh-Pfad müssen denselben
   Schutz nutzen.
2. **F15:** Checkpoint-Antwort auswerten (Returncode und `status=error`);
   bei Fehlschlag einen sichtbaren Warnstatus setzen und den Sync kontrolliert
   abbrechen bzw. kennzeichnen — kein stilles Weitermachen.
3. **F16:** Atomarer Tausch: alten Ordner per `rename` beiseitelegen, neuen
   umbenennen, alten löschen; bei Fehlschlag alten Stand zurückholen.
4. **F17:** Suffix-Logik in eine testbare Funktion ziehen: bei Mismatch die
   Endung an den gewählten Filter angleichen.
5. Tests für alle vier Punkte (mockbasiert, `unittest.mock` — Muster aus
   `desktop/tests/test_repository.py`), inkl. Pfad-Traversal-Test für
   `_extract_database_archive`, falls mit vertretbarem Aufwand möglich.

## Betroffene Dateien

- `desktop/noice_desktop/repository.py`
- `desktop/noice_desktop/detail_pane.py`
- `desktop/noice_desktop/refresh.py` (nur falls nötig für F14)
- `desktop/tests/test_repository.py` (+ ggf. neue Testdatei)

## Abnahmekriterien

- `cd desktop && python3 -m pytest tests` grün inkl. neuer Tests.
- Schema-Toleranz und Snapshot-Prinzip (Desktop schreibt keine KI-Quellen)
  unverändert.
- Kein Eingriff in die Android-App.
