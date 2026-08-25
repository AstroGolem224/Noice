# Iteration 4 – Plan

**Datum:** 2026-08-25
**Fokus:** Testabdeckung und Testbarkeit (Backup-Logik, Format-Helfer, Cleanup-Store)

## Analyse (Phase 1)

Restpunkte aus Iteration 3, gegen den aktuellen Stand verifiziert:

**F10 – `BackupRestorePlanner` ohne Unit-Test**
- `app/src/main/java/de/noice/app/backup/BackupRestorePlanner.kt`
- Reine Logik (Konfliktzählung, REPLACE/MERGE-Verzweigung, `preview()` /
  `restore()`), mit einem Fake-`BackupRestoreStore` auf JVM-Ebene testbar.
  Im Backup-Paket existiert bislang nur `NoiceBackupArchiveTest`.

**F11 – `ui/Format.kt` ohne Unit-Tests**
- `app/src/main/java/de/noice/app/ui/Format.kt`
- Pure Funktionen: `formatDuration` (Grenzfälle 0, >1h, negative Werte) und
  `safeFilename` (Regex-Ersetzung, `.take(80)`, Fallback `"noice-export"`).

**F12 – `CleanupActionStore` nutzt `System.currentTimeMillis()` und ist
ungetestet**
- `app/src/main/java/de/noice/app/data/CleanupActionStore.kt:32,53`
- Inkonsistent zum Projekt-Pattern (`EntryRepository` bekommt `AppClock`
  injiziert); Undo-/Apply-Zeitstempel sind nicht fakebar.

**F13 – `SpeakerDiarization.kt` hat eine dritte eigene `SAMPLE_RATE`**
- Nebenbefund aus Iteration 3.

## Ziel (Phase 2)

Die drei ungetesteten Logikbausteine erhalten Tests; Zeitstempel im
Cleanup-Store folgen dem injizierbaren `AppClock`-Pattern; die letzte
doppelte Sample-Rate-Konstante wird konsolidiert.

## Vorgehen

1. **F10:** Neuen JVM-Test `app/src/test/.../backup/BackupRestorePlannerTest.kt`
   mit Fake-`BackupRestoreStore`: Konfliktzählung in `preview()`, MERGE-Pfad
   (nur neue IDs werden eingefügt), REPLACE-Pfad (Bestand wird ersetzt).
2. **F11:** Neuen JVM-Test `app/src/test/.../ui/FormatTest.kt` für
   `formatDuration` (0 s, <60 s, ≥1 h, negativ) und `safeFilename`
   (Sonderzeichen, Längenbegrenzung, Leer-/Fallback-Fall).
3. **F12:** `CleanupActionStore` erhält `AppClock` per Konstruktor
   (Default `AppClock.SYSTEM`, exakt wie in `EntryRepository`); Aufrufer
   (`AppContainer`) anpassen. androidTest für apply/undo ergänzen, sofern das
   bestehende androidTest-Setup das hergibt (Muster: `EntryRepositoryTest`).
4. **F13:** `SpeakerDiarization.SAMPLE_RATE` auf `Recorder.SAMPLE_RATE`
   umbiegen (wie in Iteration 3 für die STT-Engine).

## Betroffene Dateien

- neu: `app/src/test/java/de/noice/app/backup/BackupRestorePlannerTest.kt`
- neu: `app/src/test/java/de/noice/app/ui/FormatTest.kt`
- `app/src/main/java/de/noice/app/data/CleanupActionStore.kt`
- `app/src/main/java/de/noice/app/AppContainer.kt`
- `app/src/main/java/de/noice/app/speaker/SpeakerDiarization.kt`
- ggf. `app/src/androidTest/java/de/noice/app/data/` (Cleanup-Test)

## Abnahmekriterien

- `./gradlew testDebugUnitTest` grün inkl. beider neuer JVM-Tests.
- androidTest-Quellen kompilieren (`:app:compileDebugAndroidTestKotlin`).
- Kein geändertes Laufzeitverhalten (Default-Clock bleibt `SYSTEM`).
