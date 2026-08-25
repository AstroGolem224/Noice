# Iteration 1 – Ergebnis

**Datum:** 2026-08-25
**Plan:** [iteration-01-plan.md](iteration-01-plan.md)
**Status:** Abgeschlossen, alle Abnahmekriterien erfüllt.

## Umgesetzte Änderungen

### F1 – Entwurfs-Duplikat nach App-Neustart behoben
- **Datei:** `app/src/main/java/de/noice/app/ui/CaptureViewModel.kt` (`saveDraft()`)
- Nach erfolgreichem `entryDao.insert(...)` wird jetzt
  `runCatching { draftStore.clear() }` im selben `viewModelScope.launch`
  aufgerufen — derselbe Löschmechanismus wie in `discardDraft()`. Ein
  gespeicherter Entwurf wird nach App-Neustart nicht mehr erneut restauriert.

### F2 – Ressourcen-Leak in `Recorder.start()` behoben
- **Datei:** `app/src/main/java/de/noice/app/audio/Recorder.kt`
- `createAudioRecord()`: bei `state != STATE_INITIALIZED` wird der
  `AudioRecord` vor dem `check(...)` per `recorder.release()` freigegeben.
- `start()`: Aufruf von `createAudioRecord` in try/catch gefasst; im
  Fehlerfall wird die bereits geöffnete STT-Session geschlossen
  (`runCatching { session.close() }`), der Zustand auf `IDLE` zurückgesetzt
  und die Exception weitergereicht. Erfolgspfad unverändert.

### F3 – Tolerantes Enum-Parsen bei Sync-Updates
- **Datei:** `app/src/main/java/de/noice/app/data/EntryRepository.kt`
  (`applySyncUpdate`)
- `EntryKind.valueOf` / `TaskState.valueOf` werden jetzt über
  `runCatching { ... }.getOrNull() ?: current.<feld>` geparst. Unbekannte
  Werte (z. B. von neueren Desktop-Clients) fallen auf den bisherigen Wert
  zurück; Titel, Transkript und `updatedAt` des Updates werden trotzdem
  übernommen.

## Tests

- Neuer Instrumentationstest
  `app/src/androidTest/.../data/EntryRepositoryTest.kt ::
  applySyncUpdateKeepsEnumsOnUnknownValues`: Sync-Update mit unbekannten
  `kind`/`taskState`-Strings liefert `"updated"`, Titel und Transkript werden
  übernommen, Enums bleiben auf den Vorgängerwerten.
- Begründung androidTest statt JVM-Test: `EntryRepository` hängt an Room
  (`NoiceDatabase`), es existieren keine JVM-Fakes im Projekt.

## Verifikation

- `./gradlew testDebugUnitTest` → **BUILD SUCCESSFUL in 1m 36s**
  (alle bisherigen JVM-Tests inkl. Paparazzi-Screenshots grün).
- `./gradlew :app:compileDebugAndroidTestKotlin` → **BUILD SUCCESSFUL in 7s**
  (neuer Test kompiliert; Ausführung erfordert Gerät/Emulator).

## Produktregeln

Unberührt: keine Audiospeicherung, kein Cloud-Fallback, Transkript wird nie
überschrieben, keine Erinnerungsbenachrichtigungen.

## Restpunkte / Übergabe an Iteration 2

- `AppContainer.close()` wird nirgends aufgerufen (TTS/Gemma-Aufräumen tot).
- `RoomBackupStore.existingIds()` materialisiert den kompletten Bestand
  inkl. Embedding-Vektoren.
- `\u001F`-Quell-ID-Separator dreifach als Konstante + sechs Rohliterale.
- `AiMarkdownExporter.brainstorm` exportiert rohe Knoten-IDs.
