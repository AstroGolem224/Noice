# Iteration 4 – Ergebnis

**Datum:** 2026-08-25
**Plan:** [iteration-04-plan.md](iteration-04-plan.md)
**Status:** Abgeschlossen, alle Abnahmekriterien erfüllt.

## Umgesetzte Änderungen

### F10 – `BackupRestorePlannerTest` (neu, JVM)
- **Neu:** `app/src/test/java/de/noice/app/backup/BackupRestorePlannerTest.kt`
  mit Fake-`BackupRestoreStore` (echte Upsert-Semantik).
- Abgedeckt:
  - `preview zaehlt Konflikte je Domaene` — Konflikte nur bei IDs, die in
    Archiv **und** Bestand liegen (Entries, DerivedTexts, CleanupSnapshots
    inkl. `SOURCE_SEPARATOR`-Verbundschlüssel), `entryKinds`-Gruppierung.
  - `merge laesst unbeteiligten Bestand unberuehrt` — kein `clearAll`,
    unbeteiligte Bestands-Rows unverändert, neue IDs kommen hinzu,
    `replacedConflicts = 1`. Der Test dokumentiert bewusst das tatsächliche
    Verhalten, dass Konflikt-Rows per Upsert (`OnConflictStrategy.REPLACE`)
    mit dem Archivstand überschrieben werden.
  - `replace ersetzt den Bestand vollstaendig` — `clearAll` läuft, danach
    nur Archivinhalt, `replacedConflicts = 0`.

### F11 – `FormatTest` (neu, JVM)
- **Neu:** `app/src/test/java/de/noice/app/ui/FormatTest.kt`
- `formatDuration`: 0 s → `00:00`, 59 s → `00:59`, 65 s → `01:05`,
  ≥1 h ohne Stundenfeld (`60:00`, `62:05`), negative Werte ungeklemmt
  (dokumentiertes Ist-Verhalten).
- `safeFilename`: Sonderzeichen-Läufe → `_` + `trim('_')`,
  Umlaute/`._-` bleiben erhalten, 80-Zeichen-Kappe, Fallback
  `"noice-export"` bei leer/nur Sonderzeichen.
- `formatDate`/`formatTime` bewusst weggelassen (locale-abhängig).

### F12 – `CleanupActionStore` auf injizierbare `AppClock`
- `app/src/main/java/de/noice/app/data/CleanupActionStore.kt`: beide
  `System.currentTimeMillis()`-Stellen auf `clock.nowMillis()` umgebogen;
  `AppClock` per Konstruktor mit Default `AppClock.SYSTEM` (exakt das
  `EntryRepository`-Muster).
- `app/src/main/java/de/noice/app/AppContainer.kt`: Übergabe angepasst.
- `app/src/androidTest/.../NoiceMigrationAndCleanupTest.kt`: Die
  apply/undo-Transaktionslogik war bereits durch
  `mergeArchivesOnlyAfterApplyAndUndoRestoresFullSourceState` abgedeckt —
  ergänzt wurde der fehlende Baustein
  `applyAndUndoTakeTimestampsFromInjectedClock` mit Fake-Clock (prüft
  `archivedAt`/`updatedAt` beim Apply und `undoneAt` beim Undo).

### F13 – Dritte `SAMPLE_RATE` konsolidiert
- `app/src/main/java/de/noice/app/speaker/SpeakerDiarization.kt`: eigene
  `const val SAMPLE_RATE = 16_000` durch `Recorder.SAMPLE_RATE` ersetzt.
  Damit existiert nur noch eine Sample-Rate-Definition im Projekt.

## Verifikation

- `./gradlew testDebugUnitTest` → **BUILD SUCCESSFUL**, 163 JVM-Tests grün
  inkl. beider neuer Testklassen.
- `./gradlew :app:compileDebugAndroidTestKotlin` → **BUILD SUCCESSFUL**.

## Hinweise

- Laufzeitverhalten unverändert: Default-Clock bleibt `AppClock.SYSTEM`;
  `SpeakerDiarization.SAMPLE_RATE` bleibt faktisch 16 000 (delegiert nur).

## Übergabe an Iteration 5

Die ersten vier Iterationen deckten den Kotlin-Hauptcode ab. Die
Desktop-App (`desktop/noice_desktop`, Python/PySide6) wurde noch nicht
analysiert — Fokus von Iteration 5.
