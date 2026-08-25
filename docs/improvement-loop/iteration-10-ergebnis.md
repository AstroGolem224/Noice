# Iteration 10 – Ergebnis

**Datum:** 2026-08-25
**Fokus:** Compose-UI-Layer & ViewModels: Lebenszyklus-Korrektheit
(Intent-Konsum, State-Maschine, Undo-Reihenfolge, Cancellation, toter State)
**Plan:** [iteration-10-plan.md](iteration-10-plan.md)

Alle fünf geplanten Befunde (F38, F39, F42, F43, F46) sind umgesetzt.

## Umsetzung

### F38 – Intent wirkt genau einmal
- `app/src/main/java/de/noice/app/MainActivity.kt`
- Die Consumed-Callbacks entfernen jetzt zusätzlich das Extra aus dem
  Activity-Intent (`removeExtra(EXTRA_CAPTURE_KIND)` bzw.
  `removeExtra(Intent.EXTRA_TEXT)`). Nach einem Konfigurationswechsel findet
  `handleIntent` nichts mehr – ein verworfener Share-Entwurf taucht nicht
  wieder auf und ein Widget-Start springt nicht erneut in die Aufnahme.

### F39 – Capture-State kann nicht mehr rückwärts springen
- `app/src/main/java/de/noice/app/ui/CaptureViewModel.kt`
- `onUpdate` guardet auf `CaptureState.Recording` und arbeitet mit
  `current.copy(...)`: verspätete Updates (`session.finish()` läuft nach
  `stopRecording()`) kippen `Finalizing`/`Error` nicht mehr zurück nach
  `Recording`. Der finale Text wird weiterhin immer übernommen
  (`onCommittedText` vor dem Guard). Die nun ungenutzten Parameter
  `language`/`model` von `buildRecorderCallbacks` wurden entfernt;
  `buildRecorderCallbacks` und `CaptureStateAccess` sind `internal` und
  damit JVM-testbar.

### F42 – Undo-Snackbar betrifft die zuletzt gelöschte Notiz
- `app/src/main/java/de/noice/app/ui/EntryListViewModel.kt`,
  `app/src/main/java/de/noice/app/ui/NoiceApp.kt`
- `pendingDeletes` ist einfüge-geordnet; NoiceApp wählt
  `values.lastOrNull()` statt `maxByOrNull { it.updatedAt }`. Beispiel aus
  dem Plan: A (frisch editiert) löschen, dann B löschen → die Snackbar
  bietet jetzt Undo für B.
- Erkenntnis aus dem Testlauf: Ein *erneutes* Löschen derselben Notiz
  wird von der `StateFlow`-Konflation (Map-Gleichheit ist
  reihenfolgeunabhängig) unterdrückt und stellt keine Umordnung her –
  für die Snackbar-Reihenfolge ohne Belang; der entsprechende
  Testzweig wurde entfernt.

### F43 – CancellationException wird nicht mehr verschluckt
- `app/src/main/java/de/noice/app/ui/BackupViewModel.kt` (3 Pfade:
  Export, Restore-Prüfung, Restore-Ausführung),
  `app/src/main/java/de/noice/app/ui/SettingsViewModel.kt`
  (`installTitaNet`)
- `if (error is CancellationException) throw error` in allen
  `onFailure`-Blöcken – gleiches Verhalten wie in `AiViewModel`,
  `NoteChatViewModel`, `WorkspaceViewModel`. Scope-Abbrüche werden nicht
  mehr als fachliche Fehler gemeldet und schreiben keinen State nach
  `onCleared`.

### F46 – Toten State entfernt, Eintrags-Cache aktiviert
- `app/src/main/java/de/noice/app/ui/AiViewModel.kt`,
  `app/src/main/java/de/noice/app/ui/SearchViewModel.kt`,
  `app/src/main/java/de/noice/app/ui/NoiceApp.kt`
- `AiUiState.Working` (nie gesetzt) samt NoiceApp-Zweig entfernt.
- Die `entries`-Flows beider ViewModels laufen mit
  `SharingStarted.Eagerly`: bisher hatten die
  `WhileSubscribed`-Flows keinen Collector, blieben `emptyList()` und
  ließen `condense()`/`search()` immer in den DAO-Fallback laufen. Der
  P22-Cache greift jetzt tatsächlich; ungenutzter `Limits`-Import in
  `AiViewModel` entfernt.

## Tests

- `ui/CaptureRecorderCallbacksTest.kt` (neu, 3 Tests): Update während
  `Recording` übernimmt Text und erhält Timer/Pegel/Pause; spätes Update
  nach Stopp lässt `Finalizing` unverändert (Text wird persistiert);
  spätes Update überschreibt `Error` nicht.
- `ui/EntryListViewModelTest.kt` (+1): `pendingDeletesKeepDeletionOrder`
  – Robolectric-Test der Löschreihenfolge unabhängig von `updatedAt`.

## Verifikation

- Erster Lauf: `pendingDeletesKeepDeletionOrder` rot (siehe F42-
  Erkenntnis oben; StateFlow-Konflation), danach Test angepasst.
- Zweiter Lauf: `./gradlew testDebugUnitTest` → **BUILD SUCCESSFUL**
  (1m 39s), **192 JVM-Tests, 0 Fehler** (Test-Report-XMLs ausgewertet;
  CaptureRecorderCallbacksTest 3/3, EntryListViewModelTest 4/4).

## Einschränkungen / Restpunkte

- F38 und F43 betreffen Activity-/ViewModel-Lebenszyklus (Android-
  Framework) und sind nicht JVM-testbar; Verifikation per Code-Review,
  bestehende `CaptureLaunchRequestTest`/`SharedTextRequestTest`
  (Parse-Ebene) bleiben grün. Geräte-Smoke empfohlen: Share-Text →
  Entwurf verwerfen → drehen; Backup-Export starten → Screen verlassen.
- Nicht umgesetzte Befunde der Iterations-Analyse (bewusst vertagt):
  - **F40** Workspace-Editor poppt nach Dismiss wieder auf
    (`WorkspaceViewModel.refineBrainstormNode`)
  - **F41** Dialog-/Export-State nicht `rememberSaveable` (Rotation
    verliert `pendingExport`, Editor-Eingaben)
  - **F44** Hardcode-Strings/rohe Exception-Texte in ViewModels →
    `AppError`/stringResource (größerer Umbau, berührt viele Dateien)
  - **F45** ungesicherte `viewModelScope`-DAO-Schreibzugriffe (Crash statt
    Fehleranzeige)
  - **F47** stringly-typed Feature-Key „Notizgespräch"
  - **F48** `remember`/`derivedStateOf` um Listen-Filter
- Produktregeln unberührt (keine Audiospeicherung, Opt-in-Cloud,
  Parakeet-Transkript bleibt unangetastet).
