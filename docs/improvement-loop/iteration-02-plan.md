# Iteration 2 – Plan

**Datum:** 2026-08-25
**Fokus:** Ressourcen-Lebenszyklus und Backup-Effizienz (Daten-/Ressourcen-Schicht)

## Analyse (Phase 1)

Aufbauend auf der Erst-Analyse wurden die Restpunkte aus Iteration 1 gegen
den aktuellen (bereits verbesserten) Stand verifiziert. Beide Befunde sind
weiterhin aktuell:

**F4 – `AppContainer.close()` ist tot — TTS-/Gemma-Aufräumen findet nie statt**
- `app/src/main/java/de/noice/app/AppContainer.kt:44-48`
- Grep-Befund: `container.close()` wird nirgends in `main` aufgerufen (nur
  `database.close()` in debug-Activities). Die `TextToSpeech`-Verbindung
  (`NoiceSpeaker`, dessen Doku in Zeile 41-42 ausdrücklich das Herunterfahren
  in `close()` beschreibt) und die Gemma-Engine werden nie sauber beendet.

**F5 – `RoomBackupStore.existingIds()` lädt den kompletten Datenbestand**
- `app/src/main/java/de/noice/app/backup/RoomBackupStore.kt:42-57`,
  Aufrufer: `BackupRestorePlanner.restore` (`BackupRestorePlanner.kt:43`)
- Für eine reine ID-Menge wird `snapshot()` ausgewertet — das materialisiert
  alle Einträge samt Volltexten und alle Embedding-Blobs (bis zu
  `MAX_INDEXED_ENTRIES = 5_000` Vektoren) im Speicher, nur um danach die IDs
  wegzuwerfen. Spürbarer Speicher-/Zeit-Overhead vor jedem Restore.

## Ziel (Phase 2)

Ressourcen werden zuverlässig freigegeben; der Restore-Pfad lädt nur noch
die tatsächlich benötigten IDs.

## Vorgehen

1. **F4:** `AppContainer.close()` an den Prozess-/App-Lebenszyklus binden.
   Prüfen, ob `lifecycle-process` bereits als Dependency vorliegt; falls ja,
   `ProcessLifecycleOwner` mit `ON_STOP`/`ON_DESTROY`-Observer in
   `NoiceApplication` verdrahten. Falls die Dependency fehlt und ein Hinzufügen
   unverhältnismäßig ist: dokumentierte Minimalvariante wählen und im
   Ergebnis begründen. Das Verhalten von `NoiceSpeaker`/`LocalGemmaEngine`
   selbst nicht ändern.
2. **F5:** Dedizierte DAO-Queries (`SELECT id FROM ...`) für die betroffenen
   Tabellen einführen und `RoomBackupStore.existingIds()` direkt daraus
   aufbauen, ohne `snapshot()` zu materialisieren. Rückgabetyp und
   Schnittstelle von `existingIds()` unverändert lassen.

## Betroffene Dateien

- `app/src/main/java/de/noice/app/AppContainer.kt`
- `app/src/main/java/de/noice/app/NoiceApplication.kt`
- `app/src/main/java/de/noice/app/backup/RoomBackupStore.kt`
- `app/src/main/java/de/noice/app/data/EntryDao.kt` (bzw. betroffene DAOs)
- ggf. `app/build.gradle.kts` (nur falls Lifecycle-Dependency nötig und
  im Projekt üblich)

## Abnahmekriterien

- `./gradlew testDebugUnitTest` grün.
- `NoiceBackupArchiveTest` und bestehende Backup-Tests bleiben grün.
- `existingIds()` liefert nachweislich dieselbe ID-Menge wie zuvor
  (bestehende Tests decken Restore-Merge-Verhalten ab).
- Kein Eingriff in Produktregeln.
