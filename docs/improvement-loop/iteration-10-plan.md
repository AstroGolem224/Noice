# Iteration 10 – Plan

**Datum:** 2026-08-25
**Fokus:** Compose-UI-Layer & ViewModels: Lebenszyklus-Korrektheit
(Intent-Konsum, State-Maschine, Undo-Reihenfolge, Cancellation, toter State)

## Analyse (Phase 1)

Vertiefungs-Analyse von `ui/` (NoiceApp, alle ViewModels, Screens),
`MainActivity`, `NoiceApplication`, `AppContainer`. Verifizierte Befunde
F38–F48; die hier ausgewählten fünf sind klein, sicher und prüfbar.
Bestehende Tests: `EntryListViewModelTest` (Robolectric),
`CaptureLaunchRequestTest`, `SharedTextRequestTest`, `AiRunStatusTest`,
`FormatTest`, Paparazzi-Snapshots.

Ausgewählte Befunde:

**F38 – Aufnahme-/Share-Intent feuert nach Rotation erneut** (hoch)
- `app/src/main/java/de/noice/app/MainActivity.kt:14-19,44-49`
- Die Consumed-Callbacks setzen nur den Compose-State zurück; das Extra im
  Activity-Intent bleibt bestehen und wird nach Konfigurationswechsel von
  `handleIntent` erneut ausgewertet → verworfener Share-Entwurf taucht
  wieder auf, Widget-Start springt erneut in die Aufnahme.

**F39 – Letztes Recorder-`onUpdate` kippt `Finalizing` zurück auf
`Recording`** (hoch)
- `app/src/main/java/de/noice/app/ui/CaptureViewModel.kt:548-563`;
  `Recorder` publiziert `session.finish()` nach `stopRecording()`
- `onUpdate` setzt bedingungslos `CaptureState.Recording` und liest den
  aktuellen State nur für Default-Werte. Laut `CaptureTransitions` ist
  `Finalizing → Recording` ein unerwarteter Übergang (wird nur geloggt).
  UI blitzt nach „Stopp" kurz auf dem Recording-Screen mit `elapsedMs = 0`
  auf; ein verspätetes Update kann auch `Error` überschreiben.

**F42 – Undo-Snackbar stellt bei Mehrfach-Löschung den falschen Eintrag
wieder her** (mittel)
- `app/src/main/java/de/noice/app/ui/NoiceApp.kt:108-121`
- Auswahl per `maxByOrNull { it.updatedAt }` = Bearbeitungszeit, nicht
  Löschzeitpunkt. Beispiel: A (frisch editiert) löschen, dann B löschen →
  Snackbar bietet Undo für A, B wird ohne Undo-Angebot endgültig gelöscht.

**F43 – `BackupViewModel`/`SettingsViewModel` verschlucken
`CancellationException`** (mittel)
- `app/src/main/java/de/noice/app/ui/BackupViewModel.kt:45-66,71-92,98-112`,
  `app/src/main/java/de/noice/app/ui/SettingsViewModel.kt:41-65`
- `runCatching` ohne Re-Throw: Scope-Abbruch wird als fachlicher Fehler
  gemeldet und State wird nach `onCleared` geschrieben. `AiViewModel`,
  `NoteChatViewModel`, `WorkspaceViewModel` machen es bereits richtig.

**F46 – Toter `AiUiState.Working`-State und nie startende
`entries`-Flows** (niedrig)
- `app/src/main/java/de/noice/app/ui/AiViewModel.kt:27,68-73`,
  `ui/SearchViewModel.kt:37-42`, `ui/NoiceApp.kt:460`
- Kein ViewModel setzt je `Working`; die `stateIn(WhileSubscribed)`-Flows
  haben keinen Collector, bleiben `emptyList()`, sodass der P22-Cache in
  `condense()`/`search()` immer in den DAO-Fallback läuft.

## Ziel (Phase 2)

Intents wirken genau einmal; der Capture-State kann nicht mehr rückwärts
springen; die Undo-Snackbar betrifft den zuletzt gelöschten Eintrag;
Coroutine-Abbrüche verhalten sich in allen ViewModels gleich; toter State
ist entfernt und der Eintrags-Cache funktioniert tatsächlich.

## Vorgehen

1. **F38:** Nach dem Konsum die Extras aus dem Activity-Intent entfernen
   (`removeExtra` in den Consumed-Callbacks), damit `handleIntent` nach
   Rotation nichts mehr findet.
2. **F39:** `onUpdate` guardet auf `CaptureState.Recording` und kopiert
   (`current.copy(committedText, partialText)`); `onCommittedText` läuft
   weiterhin unbedingt (Text-Persistenz). `buildRecorderCallbacks` +
   `CaptureStateAccess` werden `internal` und per JVM-Test abgedeckt.
3. **F42:** `EntryListViewModel.delete` hält die Löschreihenfolge
   (Einfüge-geordnete Map, Re-Delete ans Ende); NoiceApp wählt
   `values.lastOrNull()`. Robolectric-Test für die Reihenfolge.
4. **F43:** In allen vier `onFailure`-Pfaden
   `if (error is CancellationException) throw error` ergänzen.
5. **F46:** `AiUiState.Working` samt `NoiceApp`-Zweig entfernen;
   `entries`-Flows in `AiViewModel`/`SearchViewModel` auf
   `SharingStarted.Eagerly` umstellen (Cache wird real).

## Betroffene Dateien

- `app/src/main/java/de/noice/app/MainActivity.kt`
- `app/src/main/java/de/noice/app/ui/CaptureViewModel.kt`
- `app/src/main/java/de/noice/app/ui/EntryListViewModel.kt`
- `app/src/main/java/de/noice/app/ui/NoiceApp.kt`
- `app/src/main/java/de/noice/app/ui/{AiViewModel,SearchViewModel,BackupViewModel,SettingsViewModel}.kt`
- Tests: neu `CaptureRecorderCallbacksTest`, erweitert
  `EntryListViewModelTest`

## Abnahmekriterien

- `./gradlew testDebugUnitTest` grün inkl. neuer Tests.
- Produktregeln unberührt; kein Verhalten außer den genannten Fixes.

## Nicht in dieser Iteration (verbleibende Befunde)

F40 (Workspace-Editor poppt nach Dismiss wieder auf), F41 (Dialog-/
Export-State nicht `rememberSaveable`), F44 (Hardcode-Strings in
ViewModels → `AppError`/Ressourcen), F45 (ungesicherte DAO-Schreibzugriffe
→ Crash statt Fehleranzeige), F47 (stringly-typed Feature-Key), F48
(`remember` um Listen-Filter).
