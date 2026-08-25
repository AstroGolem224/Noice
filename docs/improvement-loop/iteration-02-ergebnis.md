# Iteration 2 – Ergebnis

**Datum:** 2026-08-25
**Plan:** [iteration-02-plan.md](iteration-02-plan.md)
**Status:** Abgeschlossen, alle Abnahmekriterien erfüllt.

## Umgesetzte Änderungen

### F4 – `AppContainer.close()` an den Lebenszyklus gebunden
- **Dateien:** `app/src/main/java/de/noice/app/NoiceApplication.kt`
  (keine Gradle-Änderung nötig)
- Der Container wird über ein benanntes `containerLazy = lazy { … }` erzeugt,
  damit der Initialisierungszustand prüfbar ist.
- Neu: `registerContainerShutdown()` in `onCreate()` — ein JVM-Shutdown-Hook
  ruft `container.close()` auf, aber nur wenn der Container tatsächlich
  aufgebaut wurde (sonst würde der Hook die Lazy-Services beim Beenden erst
  erzeugen).

**Design-Entscheidung (im Code dokumentiert):** bewusst **kein**
`ProcessLifecycleOwner`-`ON_STOP`/`ON_DESTROY`:
- `ON_STOP` feuert bei jedem Hintergrundwechsel. Die Container-Services sind
  Lazy-Singletons und nach `close()` endgültig tot: `NoiceSpeaker.shutdown()`
  setzt `tts = null` ohne Re-Init-Pfad, `LocalGemmaEngine.close()` setzt
  `closed = true` permanent. ViewModels überleben den Hintergrundwechsel und
  hielten danach dauerhaft defekte Service-Referenzen — Verhaltensbruch.
- `ON_DESTROY` dispatcht `ProcessLifecycleOwner` dokumentiert nie.
- Android kennt keinen garantierten Prozess-Ende-Callback; beim harten Kill
  räumt das OS die nativen Ressourcen ohnehin ab. Der Shutdown-Hook ist die
  sichere Best-Effort-Variante ohne Verhaltensänderung.

### F5 – `existingIds()` ohne Vollmaterialisierung
- **Dateien:** `app/src/main/java/de/noice/app/data/EntryDao.kt`,
  `app/src/main/java/de/noice/app/data/FeatureDao.kt`,
  `app/src/main/java/de/noice/app/backup/RoomBackupStore.kt`
- Neue schlanke ID-Queries: `EntryDao.allIds()` sowie zehn FeatureDao-Queries
  (`allNoteChatMessageIds`, `allDerivedTextIds`, `allMarkIds`,
  `allWorkspaceIds`, `allNodeIds`, `allEdgeIds`, `allCriterionWeightIds`,
  `allCleanupActionIds`, `allEmbeddingEntryIds`, `allCleanupSnapshotIds`) —
  je exakt dieselbe Tabelle wie die zugehörige `all*()`-Query aus
  `snapshot()`. Der Verbundschlüssel für Cleanup-Snapshots wird per
  `actionId || char(31) || entryId` gebaut, identisch zur bisherigen
  `\u001F`-Konstruktion in `BackupRestorePlanner`.
- `RoomBackupStore.existingIds()` baut das `BackupIdSet` direkt aus diesen
  Queries, weiterhin innerhalb `database.withTransaction { }` (gleicher
  konsistenter Lesestand). Schnittstelle und Rückgabetyp unverändert,
  `BackupRestorePlanner` unangetastet.
- Effekt: Kein Volltext-/Embedding-Materialisieren mehr vor dem Restore —
  bei bis zu 5.000 indexierten Einträgen entfällt das Laden sämtlicher
  Vektor-Blobs.

## Verifikation

- `./gradlew testDebugUnitTest` → **BUILD SUCCESSFUL** (inkl. bestehender
  Backup-Tests).
- `./gradlew :app:compileDebugAndroidTestKotlin` → **BUILD SUCCESSFUL**
  (Room/KSP-Query-Verifikation läuft mit; die `char(31)`-Query wird
  akzeptiert).

## Restpunkte / Übergabe an Iteration 3

- `\u001F`-Quell-ID-Separator: drei konkurrierende Konstanten
  (`DerivedTextStore.kt:8`, `AiFeatureService.kt:450`,
  `WorkspaceInteractions.kt:19`) plus sechs Rohliterale.
- `AiMarkdownExporter.brainstorm` exportiert rohe Knoten-IDs statt lesbarer
  Ziele (widerspricht eigenem Dateikommentar).
- Magic Number `12_000` in `NoiceBackupArchive.kt:275` dupliziert
  `Limits.MAX_CHAT_ANSWER_CHARS`.
- `SAMPLE_RATE = 16_000` doppelt definiert (`Recorder.kt:276`,
  `NearRealtimeSttEngine.kt:230`).
