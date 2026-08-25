# Noice-Verbesserungsloop – Gesamtbericht

**Zeitraum:** 2026-08-25
**Gegenstand:** 10 Iterationen auf `Noice_v2` (Klon von
`github.com/AstroGolem224/Noice`, Stand nach Umsetzungsplan
`improve_2026-07-30`), jeweils mit Analyse → Plan → Implementierung →
Verifikation → Dokumentation (siehe [README.md](README.md)).
**Ergebnis:** 48 verifizierte Befunde (F1–F48) dokumentiert, davon 43
umgesetzt; **192 JVM-Tests grün**, 0 Fehler. Alle Änderungen liegen im
Working Tree von Noice_v2 (uncommitted, ein konsolidierter Stand).

## Übersicht der Iterationen

| # | Fokus | Befunde | Tests nach Iteration |
|---|-------|---------|----------------------|
| 1 | Hochpriorisierte Bugfixes | F1–F3 (Entwurfs-Duplikat, Recorder-Leak, Sync-Enum) | – |
| 2 | Ressourcen-Lebenszyklus & Backup-Effizienz | F4–F5 | – |
| 3 | Konstanten & Export-Korrektheit | F6–F9 | – |
| 4 | Testabdeckung & Testbarkeit | F10–F13 | 163 |
| 5 | Desktop: Datenverlust & Robustheit | F14–F17 | – |
| 6 | Desktop: CI, Suchkonsistenz, Hygiene | F18–F22 | – |
| 7 | STT/Audio/Text: Abbruch & Korrektheit | F23–F27 | – |
| 8 | Testbarkeit Audio/STT/TTS | F28–F32 (Tracker, Endpointing, Dauer, PCM16) | 180 |
| 9 | Suche & KI: Korrektheit | F33–F37 | 188 |
| 10 | UI-Layer & ViewModels: Lebenszyklus | F38–F48 (5 umgesetzt, 6 vertagt) | 192 |

## Wesentliche Ergebnisse

**Stabilität der Aufnahme (Android).** `Recorder.start()` leakt keine
Ressourcen mehr (F2), `cancel()` bricht wirklich ab (F23), Timeouts und
späte Decoder-Rückgaben sind harmlos (F26), und verspätete
Recorder-Updates können den Capture-State nicht mehr von `Finalizing`
zurück nach `Recording` kippen (F39). Entwurfs-Duplikate nach
App-Neustart sind behoben (F1).

**KI-Pipeline (lokal, Gemma).** Die Engine übersteht Generierungs-Timeouts
ohne Modell-Neuaufbau (F34); Kurz-Vektoren des Embedding-Modells werden
laut abgelehnt statt den Index zu vergiften (F33); Repair-Pässe tragen
ihre tatsächliche Prompt-Version (F35, Rückverfolgbarkeit); archivierte
Einträge fließen nicht mehr in Verdichtungen (F36); `StrictJson` lehnt
ungepaarte Surrogates ab (F37).

**Desktop-App.** Race um `pending-updates.json` behoben (F14),
Checkpoint-Fehler werden erkannt (F15), Snapshot-Tausch ist atomar
(F16), Export-Endung folgt dem Filter (F17), Desktop-CI-Job repariert
(F18), Overlay und Hauptfenster suchen einheitlich (F19).

**UI & ViewModels.** Widget-/Share-Intents wirken genau einmal (F38);
die Undo-Snackbar betrifft die zuletzt gelöschte Notiz (F42); alle
ViewModels reichen `CancellationException` korrekt weiter (F43); toter
`AiUiState.Working`-State entfernt und der P22-Eintrags-Cache durch
`Eagerly` aktiviert (F46).

**Codebasis-Hygiene.** Zentrale Konstanten (Separator, Sample-Rate,
Magic Numbers; F6/F8/F9/F13), lesbarer Brainstorm-Export (F7),
tolerantes Sync-Enum-Parsing (F3), `AppContainer.close()` am
Lebenszyklus (F4), Backup-ID-Abfrage ohne Vollmaterialisierung (F5).

**Tests.** Von 163 (Iteration 4) auf 192 JVM-Tests gewachsen; neue
Suites u. a. für Backup-Planung, Format-Helfer, Audio-Tracker,
Endpointing, PCM16, Embedding-Dimension, Repair-Provenienz,
StrictJson-Surrogates, Recorder-Callbacks und Lösch-Reihenfolge.

## Verifikation (finaler Stand)

- `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL, **192 Tests,
  0 Fehler** (Auswertung der Test-Report-XMLs).
- Produktregeln in allen Iterationen eingehalten: keine
  Audiospeicherung, kein automatischer Cloud-Fallback (Opt-in), das
  Parakeet-Transkript wird nie überschrieben, keine Keys in Backups.

## Offene Restpunkte (vertagt, dokumentiert in iteration-10-ergebnis.md)

- F40: Workspace-Editor öffnet nach Dismiss während des Refinements
  wieder
- F41: Dialog-/Export-State nicht rotationsfest (`rememberSaveable`)
- F44: Hardcode-Strings/rohe Exception-Texte in ViewModels →
  `AppError`/Ressourcen
- F45: ungesicherte DAO-Schreibzugriffe im `viewModelScope`
- F47: stringly-typed Feature-Key „Notizgespräch"
- F48: `remember`/`derivedStateOf` um Listen-Filter in `NoiceApp`/
  `EntryList`

Diese Punkte sind klein bis mittelgroß und können in einem künftigen
Lauf adressiert werden; keiner davon gefährdet Daten.
