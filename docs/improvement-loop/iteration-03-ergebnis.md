# Iteration 3 – Ergebnis

**Datum:** 2026-08-25
**Plan:** [iteration-03-plan.md](iteration-03-plan.md)
**Status:** Abgeschlossen, alle Abnahmekriterien erfüllt.

## Umgesetzte Änderungen

### F6 – Ein zentraler `\u001F`-Quell-ID-Separator
- Kanonische Konstante ist `DerivedTextPersistencePolicy.SOURCE_SEPARATOR`
  in `app/src/main/java/de/noice/app/data/DerivedTextStore.kt` (das Objekt
  heißt so — nicht `DerivedTextStore`), mit Kommentar als einzige Quelle.
- Private Dubletten entfernt aus `ai/AiFeatureService.kt` und
  `ai/WorkspaceInteractions.kt`; Usages qualifiziert.
- Rohliterale ersetzt in `ui/EntryListViewModel.kt`, `ui/AiRunStatus.kt`
  (2×), `backup/NoiceBackupArchive.kt`, `backup/BackupRestorePlanner.kt` und
  `data/CleanupActionStore.kt`.
- `backup/RoomBackupStore.kt` enthielt entgegen der Analyse-Auflistung kein
  Literal (grep-verifiziert) — Korrektur der Fundliste.
- SQL-Query in `data/FeatureDao.kt` (`char(31)`) bewusst unverändert — SQL
  kann keine Kotlin-Konstante referenzieren; Kommentar verweist jetzt
  explizit auf die Konstante.
- Verhalten identisch: überall dasselbe Zeichen U+001F aus einer `const val`.

### F7 – Lesbare Kanten-Ziele im Brainstorm-Export
- `app/src/main/java/de/noice/app/ai/AiMarkdownExporter.kt`: `brainstorm`
  löst `edge.toNodeId` über `graph.nodes.associateBy { it.id }` in den
  Knotentext auf; Fallback ist die rohe ID. Der Dateikommentar („keine
  internen IDs") stimmt jetzt mit dem Verhalten überein.
- Neu: `app/src/test/java/de/noice/app/ai/AiMarkdownExporterTest.kt` —
  2 Tests (JUnit4 + `org.junit.Assert`, Stil wie `WorkspaceInteractionsTest`):
  auflösbares Ziel (Text statt ID) und nicht auflösbares Ziel (ID-Fallback).

### F8 – Magic Number entfernt
- `app/src/main/java/de/noice/app/backup/NoiceBackupArchive.kt`: `12_000` →
  vollqualifiziert `de.noice.app.Limits.MAX_CHAT_ANSWER_CHARS`
  (vollqualifiziert, weil die Klasse eine eigene nested `data class Limits`
  hat und ein Import kollidieren würde).

### F9 – Doppelte `SAMPLE_RATE` konsolidiert
- `app/src/main/java/de/noice/app/stt/NearRealtimeSttEngine.kt`: lokale
  `const val SAMPLE_RATE = 16_000` ersetzt durch
  `const val SAMPLE_RATE = Recorder.SAMPLE_RATE` (war bereits public).
- Nebenbefund: `speaker/SpeakerDiarization.kt` hat ebenfalls ein eigenes
  `SAMPLE_RATE = 16_000` — außerhalb des Plan-Umfangs, als Kandidat für eine
  spätere Iteration notiert.

## Verifikation

- `./gradlew testDebugUnitTest` → **BUILD SUCCESSFUL**
- Testberichte: `AiMarkdownExporterTest` 2/2, `AiRunStatusTest` 5/5,
  `DerivedTextPersistencePolicyTest` 5/5, `NoiceBackupArchiveTest` 9/9 —
  alle ohne Failures/Errors.

## Restpunkte / Übergabe an Iteration 4

- `CleanupActionStore` nutzt `System.currentTimeMillis()` statt `AppClock`
  und ist ungetestet.
- `BackupRestorePlanner` hat keinen Unit-Test (reine Logik, mit
  Fake-`BackupRestoreStore` JVM-testbar).
- `ui/Format.kt` (`formatDuration`, `safeFilename`) ohne Unit-Tests.
- `speaker/SpeakerDiarization.kt`: dritte `SAMPLE_RATE`-Definition.
