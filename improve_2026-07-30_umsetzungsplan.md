# Noice – Umsetzungsplan

**Zu:** `improve_2026-07-30.md`, Punkte 1–45 (Code-Struktur, Eleganz, Speed,
Robustheit, Tests/Tooling) sowie 46 (Share-Target & Kachel) und
47 (Lokale Vorlese-Funktion)
**Stand:** 30. Juli 2026

Aufwände: **S** < ½ Tag, **M** ≈ 1–2 Tage, **L** ≈ 3–5 Tage.

**Fortschritt (31. Juli 2026):** Umgesetzt und verifiziert (Unit-Tests,
androidTest-Compile, Detekt, Lint, Desktop-Tests grün): Phase 0 komplett
(39, 23, 45, 43), Phase 1 komplett (4, 5, 12, 8, 15/3/29, 6, 7, 14, 13),
Phase 2 komplett (11, 2, 1, 9, 16, 10), aus Phase 3: 22, 21, 24, 25, 26;
aus Phase 4: 27, 28, 29, 30, 31, 32 (als Undo-Snackbar), 34, 35, 36, 37,
38; aus Phase 5: 40 (Robolectric-Basis + EntryListViewModel-Tests), 41, 44.
Vertagt: 20 (FTS5 – nach 21/22 geringer Nutzen bei realem Schema-Risiko,
wieder aufgreifen, wenn Eintragszahlen es messbar machen).
Nachtrag (31. Juli, abends): 33 (Revisions-Historie + Wort-Diff, Room v7),
46 (Share-Target + Quick-Settings-Tile), 47 (lokale TTS-Vorlesefunktion),
42 (Paparazzi, 3 Snapshots), 18 (Audit: 32/32 restartable Composables sind
skippable, keine instabilen Hot Paths) umgesetzt; 19 vorbereitet
(:baselineprofile-Modul + Generator + R8 Full Mode), die Profil-Generierung
scheitert am geräteseitigen INSTALL_FAILED_USER_RESTRICTED und läuft über
den CI-Emulator, sobald er grün ist.
Nachtrag (2. August): 19 komplett – Baseline-Profil (15.684 Zeilen) aus
Gerätelauf generiert (Generator: manueller am-Start statt
startActivityAndWait wegen MIUI/HyperOS), Release-APK enthält
assets/dexopt/baseline.prof. Nebenbei kritischer Startabsturz behoben:
AppClock-Konstruktorparameter der ViewModels brach die Reflexions-Factory –
Uhr liegt jetzt im AppContainer. Offen bleibt nur die Kaltstart-Messung
vorher/nachher (`adb shell am start -W`) am Gerät.
Kaltstart-Messung (2. August, Gerät, je 5 Läufe, `am start -W`,
TotalTime): ohne Profil (Compiler-Filter `verify`) Ø ~213 ms, mit Profil
(`speed-profile`, aus dem APK kompiliert) Ø ~210 ms. Kein signifikanter
Unterschied – der Start ist mit ~210 ms bereits so schnell, dass der
Effekt im Messrauschen liegt (ohne Root kein Drop der Page-Caches, also
eher „warm-kalt"). Das Profil bleibt im APK: Es schadet nicht und zielt
ohnehin eher auf Jank-Reduktion beim Scrollen als auf diese ohnehin
kurze Startzeit.
Damit sind alle 44 Punkte des Plans erledigt bzw. bewusst vertagt (20).

---

## Phase 0 – Sicherungsnetz zuerst (Woche 1)

Ziel: Jede spätere Änderung wird von CI und Migrationstests abgefangen,
bevor Strukturarbeit beginnt.

### 39 – CI einrichten (S)
- `.github/workflows/ci.yml`: Job 1 `./gradlew testDebugUnitTest lint`
  (JDK 17, Android SDK 35, Gradle-Cache), Job 2 `pytest desktop/tests`
  (Python 3.12, PySide6 via pip).
- Modell-Downloads (`fetch-ai-models.sh`) **nicht** in CI; Tests, die
  Modelle brauchen, bleiben Geräte-Smokes.
- Abnahme: grüner Lauf auf `main`, Badge in `README.md`.

### 23 – Gradle-Baukasten (S)
- `gradle.properties`: `org.gradle.caching=true`,
  `org.gradle.configuration-cache=true`, `org.gradle.parallel=true`
  ergänzen; einmal `./gradlew testDebugUnitTest assembleDebug` lokal
  verifizieren (Configuration-Cache-Warnungen beheben, falls welche
  auftauchen).

### 45 – Detekt + ktlint (S)
- `plugins { id("io.gitlab.arturbosch.detekt") version "…" }` in
  Root-`build.gradle.kts`, Standard-Config mit Baseline-Datei
  (`detekt-baseline.xml`), in CI einhängen.
- ktlint nur als Format-Check (`--format` einmalig lokal laufen lassen,
  separater Commit „style: apply ktlint“).

### 43 – Migrationskette 1→5 als Test (M)
- `app/src/androidTest/.../MigrationChainTest.kt`: `MigrationTestHelper`
  (room-testing ist schon Dependency), v1-DB mit 3 Beispiel-Einträgen
  anlegen, durch `MIGRATION_1_2 … MIGRATION_4_5` ziehen, Datensätze zählen,
  `integrity_check`.
- Läuft lokal auf Emulator; in Phase 6 (Punkt 44) in CI.

---

## Phase 1 – Aufräumen ohne Verhaltensänderung (Woche 1–2)

Reine Streichungen und Verschiebungen; jeder Schritt einzeln commitbar,
App bleibt durchgehend grün.

### 5 – Vosk-Leichen entsorgen (S)
- `app/proguard-rules.pro`: Zeilen `-keep class org.vosk.**` und
  `-keep class com.sun.jna.**` entfernen.
- `NoiceDatabase.kt` MIGRATION_1_2: Default `'Vosk'` bleibt für alte DBs
  stehen (Migration nicht anfassen!), aber Kommentar ergänzen.
- Release-Build einmal bauen (`assembleRelease`) und Smoke auf Gerät.

### 4 – Tote DAO-Methode entfernen (S)
- `EntryDao.search(query)` löschen; Compile + Tests. (Vorher final
  gegenprüfen: `Grep "\.search\("` zeigte nur `LocalSemanticSearch`.)

### 12 – Konstanten bündeln (S)
- Neue Datei `app/src/main/java/de/noice/app/Limits.kt`: `SEARCH_DEBOUNCE_MS`,
  `GEMMA_KEEP_WARM_MS`, `GEMMA_MAX_GENERATION_MS`, `MAX_CLEANUP_SOURCES`,
  `MAX_INDEXED_ENTRIES`, `CLOUD_CONNECT_TIMEOUT_MS` usw. mit Kommentaren;
  Aufrufer umstellen. Kein Verhalten geändert.

### 8 – Zeit zentralisieren (S)
- `de.noice.app.time.AppClock`-Interface (`nowMillis()`, `elapsed()`),
  Default-Implementierung; in `MainViewModel`, `Recorder`,
  `AiRunCoordinator` injizieren. Tests bekommen `FakeClock`.

### 15 + 3 – Mark-Re-Anchoring konsolidieren & Repository-Schicht (L)
1. Neuer `de.noice.app.data.EntryRepository` mit Methoden:
   `updateEntryWithReanchor(entry, title, transcript)`,
   `observeAll()`, `getById()`, `insert()`, `toggleDone()`, `setKind()`.
2. Die identischen Re-Anchor-Blöcke aus `MainViewModel.updateEntry`
   (MainViewModel.kt:427-459) und `NoiceSyncProvider.updateEntry`
   (NoiceSyncProvider.kt:52-72) dorthin verlagern; beide Aufrufer nutzen
   das Repository.
3. `TextMarkAnchors.reanchorAll(featureDao, entryId, newText)` als interne
   Helferfunktion des Repository.
4. Unit-Test `EntryRepositoryReanchorTest` (Room in-memory via
   `room-testing` im Unit-Test mit Robolectric **oder** als androidTest).
- Abhängigkeit: nach Punkt 43 (Migrationstest) sinnvoll, kein Muss.

### 29 – Sync-Update transaktional (S)
- Fällt mit 15/3 ab: `EntryRepository.updateEntryWithReanchor` in
  `database.withTransaction { … }` wickeln. `NoiceSyncProvider` profitiert
  automatisch.
- Abnahme: Test, der mitten im Mark-Upsert eine Exception wirft und
  prüft, dass Entry unverändert bleibt.

### 6 – Strings externalisieren (L)
1. `app/src/main/res/values/strings.xml` systematisch füllen:
   ViewModel-/Service-Fehlertexte, Dialoge, Settings, Capture-Screens.
2. `values-en/strings.xml` direkt mitziehen (Produkt ist DE/EN).
3. Compose-Seite via `stringResource()`, Nicht-UI-Klassen über
   `context.getString()` bzw. Rückgabe von String-Res-IDs (siehe Punkt 7).
- Reihenfolge: erst Punkt 7, damit Fehlertexte nur einmal angefasst werden.

### 7 – Exceptions von UI-Text trennen (M)
- `de.noice.app.AppError` als sealed interface:
  `ModelMissing`, `GenerationTimeout`, `NetworkFailure(status)`,
  `ValidationFailed(reason)`, `IoFailure` …
- Services werfen `AppErrorException(AppError)` statt deutscher Strings;
  UI mappt `AppError` → `stringResource()`.
- Betroffen: `LocalGemmaEngine`, `AiFeatureService`, `NoteChat.kt`
  (CloudAiClient), `BackupRestorePlanner`, `MainViewModel`-Fehlerpfade.

### 14 – CaptureState-Übergänge explizit (S)
- `CaptureStateTransitions.kt`: `fun CaptureState.canTransitionTo(next)`
  mit Tabelle; `MainViewModel`-Methoden prüfen dagegen statt ad-hoc
  `is`-Checks. Verhalten bleibt gleich, ungültige Übergänge werden
  geloggt (Debug) statt still ignoriert.

---

## Phase 2 – Große Strukturblöcke (Woche 3–5)

### 11 – AppContainer statt Ad-hoc-Konstruktion (M)
- `NoiceApplication` hält `AppContainer` mit `database`,
  `entryRepository`, `aiFeatureService`, `semanticSearch`,
  `cloudAiSettings`, `speakerSettings` (lazy) und einer
  `close()`-Kette für die `Closeable`s.
- `MainViewModel` konsumiert nur noch den Container (per
  `ViewModelProvider.Factory` oder `AndroidViewModel`-Zugriff).
- Vorbereitung für Punkt 2.

### 2 – MainViewModel entzerren (L)
Reihenfolge (jeder Schritt ein Commit, UI unverändert):
1. `CaptureViewModel`: `captureState`, `startRecording/stop/pause/timer`,
   Draft-Verwaltung, Füllwort-Cleanup, `Recorder`-Besitz.
2. `BackupViewModel`: `backupState`, `exportBackup/prepareRestore/
   confirmRestore`.
3. `AiViewModel`: `aiState`, `aiRunStatus`, `runAiFeature`, Workspace-
   Editor-Aktionen, Cleanup/Undo, `noteChatState` + Cloud-Config.
4. `SearchViewModel`: `searchState`, Debounce, `semanticSearch`.
5. Rest-`MainViewModel`: Entry-Listen, `setKind/toggleDone/updateEntry`,
   Sprache, Speaker-Settings.
- `NoiceApp.kt` holt sich die ViewModels per `viewModel()` an den Screens;
  geteilte Events über die bestehenden StateFlows.
- Abhängigkeit: Punkt 11.

### 1 – NoiceApp.kt aufbrechen (L, parallel zu 2)
Zielstruktur unter `de.noice.app.ui/`:
- `capture/`: `RecordingScreen`, `FinalizingScreen`, `DraftScreen`,
  `LoadingCaptureScreen`
- `home/`: `HomeScreen`, `EntryList`, `EntryCard`, `CollectionScreen`
- `search/`: `SearchScreen`
- `editor/`: `EditEntryDialog`, `NoteChatDialog`, `SavedAiContentSection`,
  `CondenseSourceDialog`, `ExportEntryDialog`
- `workspace/`: `WorkspaceGraphMap`, `WorkspaceNodeEditor`,
  `CriterionWeightEditor`, `wrapGraphText`
- `settings/`: `SettingsScreen`, `CloudAiSettingsDialog`
- `NoiceApp.kt` behält nur Navigation/Scaffold + `AiRunStatusBanner`.
- Vorgehen: Datei für Datei per „move + import fix“, private Helfer
  (`formatDuration`, `safeFilename` …) in `ui/Format.kt`.
- Abnahme: `./gradlew testDebugUnitTest assembleDebug` grün,
  Screenshot-Vergleich manuell (Punkt 42 kommt später).

### 13 – Migrationen mit Konstanten (S)
- Tabellen-/Indexnamen in `NoiceDatabase.kt` als `private const val`;
  `CREATE INDEX`-Statements aus den Konstanten zusammensetzen.
- Kein Schema geändert → `exportSchema`-JSONs bleiben identisch
  (verifizieren: `git diff app/schemas/` muss leer sein).

### 9 – Desktop main.py modularisieren (M)
- `desktop/noice_desktop/widgets/graph.py` (`WorkspaceGraphicsView`),
  `widgets/note_list.py` (`DateGroupedNoteList`, `NoteListItem`,
  `DateSectionHeader`), `widgets/markdown.py` (Stylesheet + Viewer),
  `main_window.py`, `main.py` nur noch Einstieg.
- `desktop/tests/test_main.py` Imports anpassen; `pytest` grün.

### 16 – Desktop: Typhinweise + mypy (S)
- `main.py`-Module annotieren (nach Punkt 9), `mypy` für
  `repository.py` im Strict-Modus, Rest lenient; `mypy`-Aufruf in
  CI-Job 2.

### 10 – Parität Android/Desktop: Golden-Files (M)
- `tests-shared/` im Repo: `workspace_golden.json` (Workspace mit Knoten/
  Kanten inkl. Zyklus, geteilten Knoten, verwaisten Kanten) +
  erwartetes `outline.md` und `layout.json`.
- Kotlin-Test `WorkspaceGoldenTest` und Python-Test
  `test_workspace_golden.py` lesen dieselben Dateien.
- Zusätzlich: Golden-Test für Markdown-Export (`marked_markdown` vs.
  Android-Export) mit Marks, Sonderzeichen, ORPHANED-Mark.

---

## Phase 3 – Speed (Woche 5–6)

### 19 – Baseline Profiles + R8 Full Mode (M)
- `android.enableR8.fullMode=true`, fehlende Keep-Regeln aus dem
  Release-Build ableiten (Sherpa/LiteRT prüfen!).
- `androidx.baselineprofile` als Modul `:baselineprofile`; Start- und
  Listen-Scroll-Journeys aufnehmen; Release-APK mit Profil bauen und
  Kaltstart vorher/nachher messen (`adb shell am start -W`).

### 20 – FTS5 für die lexikalische Suche (L)
1. Room v5→v6: `@Fts4`-Entity `entry_fts` (title, transcript,
   content=entries) + Migration mit `INSERT INTO entry_fts … SELECT`.
2. `EntryDao.ftsSearch(query): List<String>` (IDs, gerankt via `matchinfo`
   oder `ORDER BY rank`).
3. `HybridSearchEngine` bekommt optional `lexicalCandidateIds` aus FTS;
   Fallback auf In-Memory-Scan bleibt für FTS-Lücken (Migration,
   Sonderfälle).
4. Tests: Umlaute, DE-Komposita (Tokenizer `unicode61`), Rückfallpfad.
- Abnahme: Suche bei 5.000 synthetischen Einträgen < 100 ms, identische
  Top-Treffer wie bisher für das Goldenset.

### 21 – Embeddings beim Speichern indexieren (M)
- `EmbeddingIndexer`-Worker (einfacher `WorkManager`- oder
  AppContainer-Job): nach `insert/update` einer Entry wird das Embedding
  im Hintergrund (neu) berechnet.
- `LocalSemanticSearch.search` indexiert nur noch Restbestände
  (bestehendes Verhalten als Fallback), der globale Companion-`Mutex`
  wandert in die Instanz (Punkt 21 schließt den Static-Mutex-Nebenbefund
  gleich mit ein).
- Abnahme: erste Suche nach App-Start ohne Wartezeit, wenn alle Einträge
  indexiert; Unit-Test für Fallback bei fehlendem Modell.

### 22 – Entry-Liste cachen (S)
- `MainViewModel.search` und `condense` nutzen `entries.value` (bereits
  vorhandener StateFlow) statt `dao.getAll()`; nur bei leerem Cache
  DAO-Fallback.

### 18 – Compose-Stabilität auditieren (M)
- Compose Compiler Metrics aktivieren (`composeCompiler { metricsDestination }`),
  Bericht erzeugen, Hot-Composables (`EntryList`, `EntryCard`,
  `RecordingScreen`) stabilisieren: `@Immutable` auf UI-State, `remember`
  für abgeleitete Listen, `key` in `LazyColumn.items`.
- Nach Punkt 1/2 ausführen (sonst doppelte Arbeit).

### 24 – Desktop: Snapshot-Diffing (M)
- Android-Seite: `NoiceSyncProvider`-Methode `dbinfo` liefert
  `MAX(updatedAt)` je Tabelle + Seitenzahl (`PRAGMA page_count`).
- Desktop: vor dem tar-Pull `dbinfo` abfragen; unverändert → gespeicherten
  Snapshot weiterverwenden und „Bereits aktuell“ melden.
- Fallback: kein `dbinfo` (alte App-Version) → voller Pull wie bisher.

### 25 – Desktop: geparste Notizen cachen (S)
- `repository.read_cached`: Pickle-Cache `notes.pickle` neben dem
  Snapshot, gekeyed auf (mtime, size) der `noice.db`; ungültig → neu
  parsen und Cache schreiben.
- Test: Cache-Hit liefert identische `Note`-Liste.

### 26 – Keep-Screen-on während Aufnahme (S)
- `RecordingScreen`: `DisposableEffect` setzt/räumt
  `FLAG_KEEP_SCREEN_ON` auf der Activity-Window.

---

## Phase 4 – Robustheit & Datensicherheit (Woche 6–9)

### 27 – Entwurf gegen Prozess-Tod sichern (L)
1. Neue Room-Tabelle `capture_drafts` (id=„current“, committedText,
   partialText, language, kind, startedAt) – Migration v6→v7
   (Reihenfolge mit Punkt 20 abstimmen, wer zuerst landet bekommt v6).
2. `Recorder`/`CaptureViewModel` persistiert nach jedem finalen Segment
   (billig: ein Upsert pro Segment).
3. App-Start: ungespeicherter Draft → Dialog „Aufnahme vom …
   wiederherstellen?“ (Übernehmen/Verwerfen).
4. `saveDraft`/`discardDraft` löschen die Scratch-Zeile.
- Tests: Draft-Recovery-Unit-Test; Geräte-Smoke „App killen, Draft da“.

### 28 – Audio-Fokus & Anrufe (M)
- `Recorder` registriert `AudioFocusRequest` (API 26+:
  `AUDIOFOCUS_GAIN_TRANSIENT`) + `ACTION_AUDIO_BECOMING_NOISY`-Receiver.
- Verlust → automatisch `pause()` mit Statusmeldung „Aufnahme pausiert
  (Anruf) – tippen zum Fortsetzen“.
- Test: StateMachine-Test erweitern; manueller Geräte-Test mit Anruf.

### 30 – Konsistenter Desktop-Snapshot (M)
- Android: `NoiceSyncProvider`-Methode `snapshot` schreibt per
  `SQLiteDatabase`-Backup-API/`wal_checkpoint(FULL)` eine konsistente
  Kopie nach `files/snapshot/noice.db` und liefert deren Pfad/Hash.
- Desktop `_pull_snapshot`: zieht `files/snapshot/` statt live
  `databases/`; alte App-Version → bisheriger Pfad mit Warnhinweis.
- Verzahnt mit Punkt 24 (gleiche Provider-Erweiterung).

### 31 – Cloud-Client härten (S)
- `CloudAiClient.answer`: `withContext(Dispatchers.IO)` +
  `coroutineContext.job.invokeOnCompletion { connection.disconnect() }`
  für echte Abbrüche; Antwort-Limit (z.B. 1 MB) mit `inputStream.readNBytes`
  statt unbegrenztem `readText()`.
- Tests: Fake-Server (MockWebServer? – oder einfacher lokaler
  `HttpServer` im Test) für Timeout, Abbruch, Oversize.

### 32 – Papierkorb (M)
- Archiv-Mechanik nutzen: Löschen = `archivedAt = now` +
  `deletedFromArchiveAt`-Feld **oder** separate `trash`-Sicht mit
  „Endgültig löschen nach 30 Tagen“-Sweep beim Start.
- UI: Snackbar „Eintrag in Papierkorb – Rückgängig“ (5 s) +
  Papierkorb-Sektion in den Einstellungen.
- Desktop: Papierkorb read-only anzeigen.
- Backup: `archivedAt` ist schon im Format; Sweep-Regel dokumentieren.

### 33 – Bearbeitungs-Historie mit Diff (L)
- Tabelle `entry_revisions` (entryId, title, transcript, editedAt),
  Schreiben nur bei manuellem `updateEntry`, Ringpuffer auf 10 je Eintrag.
- Editor: „Verlauf“-Sheet, Auswahl zweier Versionen → Wort-Diff
  (einfacher LCS-Diff auf Token-Ebene, `ui/editor/DiffView.kt`).
- Backup-Format v4 erweitern (Manifest + Counts; Import validiert).
- Migration einplanen (kann mit 27 oder 20 gebündelt werden, aber getrennt
  reviewbar halten).

### 34 – Pre-Migration-Sicherung (S)
- `NoiceDatabase.create`: vor `build()` prüfen, ob DB-Version < aktuelle;
  dann `noice.db` (+ WAL/SHM) nach `files/pre-migration/v<N>-<ts>.db`
  kopieren; nach erfolgreichem Open ältere Dumps bis auf den letzten
  löschen.
- Test: androidTest, der Migration mit fehlerhaftem Zwischenschritt
  simuliert.

### 35 – Keystore-Rotation (S)
- `CloudAiSettingsStore`: Alias-Versionierung (`…_v2`), beim Lesen
  Fallback auf alte Aliase + transparentes Re-Encrypt und Umspeichern;
  Kommentar + Unit-Test mit `AndroidKeyStore`-Fake (androidTest).

### 36 – Start-Cleanup einmalig (S)
- DataStore-Flag `visible_source_refs_cleaned=true` nach erstem Lauf in
  `NoiceApplication.onCreate`; danach überspringen.

### 37 – Gemma OOM-Fallback (S)
- `LocalGemmaEngine.createEngine`: `try/catch (OutOfMemoryError | RuntimeException)`
  → `AppError.ModelMissing`-Variante „Nicht genug Speicher“ +
  DataStore-Opt-out `gemma_disabled_low_memory`, das die KI-Buttons mit
  Erklärung deaktiviert statt jedes Mal scheitern zu lassen.

### 38 – Watchdog für Null-Reads (S)
- `Recorder`-Schleife: Zähler für aufeinanderfolgende `read == 0`;
  ab 50 (≈ 1 s Stille vom System) Session kontrolliert schließen und mit
  klarem Fehler beenden statt Endlosschleife.
- Test: `RecorderStateMachineTest` bzw. Fake-`AudioRecord` über kleine
  Abstraktion.

---

## Phase 5 – Tests ausbauen (Woche 9–10, teils parallel)

### 40 – ViewModel-Tests (M)
- Nach Punkt 2: Tests je ViewModel (`kotlinx-coroutines-test` + Turbine):
  Capture: Start→Pause→Stop→Draft; AI: Cancel-Pfad, Fehler-Mapping
  (Punkt 7); Search: Debounce, Fehlerzustand; Backup: Restore-Preview.

### 41 – Property-Tests (M)
- Kotest-Property (eine zusätzliche Test-Dependency) für:
  `TextMarkAnchors` (zufällige Edits → Mark bleibt valide oder ehrlich
  ORPHANED), `StrictJson`/`JsonCodec` (Roundtrip beliebiger Strings,
  Escaping), `BackupJson` (Roundtrip Manifest).
- Falls „keine neue Dependency“ gewünscht: selbstgebauter
  Seed-basierter Generator in 50 Zeilen.

### 42 – Screenshot-Tests (M)
- Paparazzi-Plugin, Snapshots für `RecordingScreen`, `EntryCard`
  (alle EntryKinds), `WorkspaceGraphMap`, `SettingsScreen`; in CI
  `verifyPaparazziDebug`.

### 44 – Emulator-Smokes in CI (M)
- `reactivecircus/android-emulator-runner` (API 29, ohne Play Services):
  `connectedDebugAndroidTest` für Migrations- und Room-Tests. AV-Problem
  des Entwicklungsgeräts spielt in CI keine Rolle.
- Modell-Smokes bleiben manuelle Gerätetests (zu groß für CI).

---

## Phase 6 – Features (Woche 10–11)

### 46 – Share-Target & Quick-Settings-Kachel (M)
1. Manifest: `intent-filter` `ACTION_SEND` (text/plain) auf
   `MainActivity` → Inbox-Entwurf mit geteiltem Text vorbefüllt
   (bestehender Draft-Screen, `kind = INBOX`).
2. `TileService` (`NoiceCaptureTileService`): öffnet Aufnahme-Activity
   (`startActivityAndCollapse`); kein Hintergrund-Mikro – konsistent mit
   der Widget-Entscheidung.
3. Tests: `CaptureLaunchRequestTest` um Intent-Fälle erweitern.
4. Doku: `README.md` Funktionsumfang + `docs/PRODUCT.md`.

### 47 – Lokale Vorlese-Funktion (M)
1. `de.noice.app.tts.NoiceSpeaker`: Wrapper um `android.speech.tts.TextToSpeech`
   (Sprache aus `entry.language`, Utterance-Progress → UI-Fortschritt,
   `shutdown()` im Container-Close).
2. UI: Play/Stop-Button im Editor und in der Derived-Text-Ansicht
   (Hot-Glass-Stil, 48-dp-Ziele gemäß Design Guide).
3. Kein Netzwerk: `Engine`-Check, Fehlermeldung wenn keine Offline-Stimme
   installiert.
4. Desktop bewusst **ohne** TTS (kein Qt-Speech-Zwang; optional espeak-
   Fallback später).
5. Tests: Unit-Test für Text-Splitting in Utterances; Doku-Eintrag.

---

## Abhängigkeiten im Überblick

```
39 CI ─┬─> 43 Migrationstest ─> 44 Emulator-CI
       └─> 45 Detekt
15/3 Repository ─> 29 Transaktion
7 AppError ─> 6 Strings
11 AppContainer ─> 2 ViewModel-Split ─┬─> 1 UI-Split ─> 18 Compose-Audit
                                      └─> 40 ViewModel-Tests
20 FTS5 ─┐
27 Drafts ┼─ Migrationen bündeln (v6, v7, …) ─> 33 Revisionen
21 Indexer (nutzt 22-Cache)
24/30 Provider-Erweiterung gemeinsam bauen
46/47 unabhängig, nach Phase 1 startklar
```

## Reihenfolge-Empfehlung (kurz)

1. Phase 0 komplett (Sicherungsnetz)
2. Phase 1 (Streichen + Fehler/Strings) — risikofrei, sofortiger Gewinn
3. Phase 4-Punkte 27 + 30 vorgezogen (größte Datenverlust-Risiken)
4. Phase 2 (Struktur)
5. Phase 3 (Speed, misst vorher/nachher)
6. Rest Phase 4, dann 5, dann 46/47
