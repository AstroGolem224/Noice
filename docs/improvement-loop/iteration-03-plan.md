# Iteration 3 – Plan

**Datum:** 2026-08-25
**Fokus:** Konstanten-Konsolidierung und Export-Korrektheit

## Analyse (Phase 1)

Die Restpunkte aus Iteration 2 wurden gegen den aktuellen Stand verifiziert
(alle Zeilenangaben nach den Umbauten aus Iteration 2 erneut geprüft):

**F6 – `\u001F`-Quell-ID-Separator dreifach als Konstante + Rohliterale**
- Konstanten: `data/DerivedTextStore.kt:8`, `ai/AiFeatureService.kt:450`,
  `ai/WorkspaceInteractions.kt:19`
- Rohliterale u. a. in `ui/EntryListViewModel.kt:162`, `ui/AiRunStatus.kt:72,77`,
  `backup/NoiceBackupArchive.kt:193`, `backup/BackupRestorePlanner.kt:28`,
  `backup/RoomBackupStore.kt`, `data/CleanupActionStore.kt:19`

**F7 – `AiMarkdownExporter.brainstorm` exportiert rohe Knoten-IDs**
- `app/src/main/java/de/noice/app/ai/AiMarkdownExporter.kt:43-49`
- Kanten erscheinen als `- → n2 [EXPANDS]` mit interner ID — für Nutzer
  wertlos und im Widerspruch zum eigenen Dateikommentar („not exposed as
  internal database IDs"). Es existiert kein Exporter-Test.

**F8 – Magic Number `12_000` dupliziert `Limits.MAX_CHAT_ANSWER_CHARS`**
- `app/src/main/java/de/noice/app/backup/NoiceBackupArchive.kt:275` vs.
  `Limits.kt:33`

**F9 – `SAMPLE_RATE = 16_000` doppelt definiert**
- `app/src/main/java/de/noice/app/audio/Recorder.kt:276` und
  `app/src/main/java/de/noice/app/stt/NearRealtimeSttEngine.kt:230`

## Ziel (Phase 2)

Eine zentrale Definition je geteilter Konstante; der Brainstorm-Export zeigt
lesbare Zieltexte statt interner IDs und ist testgedeckt.

## Vorgehen

1. **F6:** Eine öffentliche Konstante etablieren (naheliegend
   `DerivedTextStore.SOURCE_SEPARATOR`), die zwei weiteren Definitionen und
   alle Rohliterale ersetzen. Verhalten identisch (gleiches Zeichen).
2. **F7:** In `AiMarkdownExporter.brainstorm` die Knoten per
   `graph.nodes.associateBy { it.id }` auflösen und Kanten-Ziele als
   Knotentext (Fallback: ID) ausgeben. Dateikommentar ggf. präzisieren.
   Neuen JVM-Unit-Test für den Exporter anlegen.
3. **F8:** Literal durch `Limits.MAX_CHAT_ANSWER_CHARS` ersetzen.
4. **F9:** `NearRealtimeSttEngine` nutzt `Recorder.SAMPLE_RATE` (oder eine
   gemeinsame `const val` im audio/stt-Paket — nach Projektstil entscheiden).

## Betroffene Dateien

- `app/src/main/java/de/noice/app/data/DerivedTextStore.kt`
- `app/src/main/java/de/noice/app/ai/AiFeatureService.kt`
- `app/src/main/java/de/noice/app/ai/WorkspaceInteractions.kt`
- `app/src/main/java/de/noice/app/ai/AiMarkdownExporter.kt`
- `app/src/main/java/de/noice/app/backup/{NoiceBackupArchive,BackupRestorePlanner,RoomBackupStore}.kt`
- `app/src/main/java/de/noice/app/ui/{EntryListViewModel,AiRunStatus}.kt`
- `app/src/main/java/de/noice/app/data/CleanupActionStore.kt`
- `app/src/main/java/de/noice/app/stt/NearRealtimeSttEngine.kt`
- neu: `app/src/test/java/de/noice/app/ai/AiMarkdownExporterTest.kt`

## Abnahmekriterien

- `./gradlew testDebugUnitTest` grün, inkl. neuem `AiMarkdownExporterTest`.
- `AiRunStatusTest`, `DerivedTextPersistencePolicyTest`,
  `NoiceBackupArchiveTest` bleiben grün.
- Kein geändertes Laufzeitverhalten außer F7 (lesbare Exporte).
