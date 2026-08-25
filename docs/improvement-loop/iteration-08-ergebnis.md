# Iteration 8 – Ergebnis

**Datum:** 2026-08-25
**Plan:** [iteration-08-plan.md](iteration-08-plan.md)
**Status:** Abgeschlossen, alle Abnahmekriterien erfüllt.

## Neue Produktivdateien

- `app/src/main/java/de/noice/app/tts/UtteranceTracker.kt` (F28): internal,
  thread-sicher (synchronized). IDs als `"$generation:$index"`; API:
  `start(count)`, `reset()`, `utteranceId(index)`, `count()`,
  `currentIndexOf(id)` (null bei veralteter/malformierter ID),
  `finishIfLast(id)`.
- `app/src/main/java/de/noice/app/audio/Pcm16.kt` (F31): internal object mit
  minimaler API `sampleAt`, `forEachSample` (inline), `toFloatArray`.
  Ungerades Restbyte wird dokumentiert ignoriert.
- `app/src/main/java/de/noice/app/audio/PauseAwareDurationTracker.kt` (F30):
  internal, Clock injiziert. `start/pause/resume/stop/activeDurationMs`;
  doppeltes `pause()` und `stop()` aus Pause sind No-ops per `running`-Flag.

## Geänderte Dateien

- `tts/NoiceSpeaker.kt` (F28): `utteranceCount`-Var durch `UtteranceTracker`
  ersetzt; `onStart`/`onDone` verwerfen Stale-Callbacks verworfener
  Generationen; `onError`/`stop`/`shutdown` rufen `tracker.reset()`.
- `stt/NearRealtimeSttEngine.kt` (F29/F31/F32): neues
  `internal fun interface PcmDecoder`; `NearRealtimeSession` ist `internal`
  und bekommt `PcmDecoder` + `onClose` injiziert (statt konkretem
  `OfflineRecognizer`); die Sherpa-Nutzung wanderte in die private Extension
  `OfflineRecognizer.decodePcm`. `rms()` nutzt `Pcm16.forEachSample`.
  `MIN_SEGMENT_BYTES = BYTES_PER_MILLISECOND * 500` mit 500-ms-Kommentar.
- `audio/Recorder.kt` (F30/F32): Dauerbuchhaltung an
  `PauseAwareDurationTracker` delegiert; EMA-Werte als benannte Konstanten
  `LEVEL_EMA_PREVIOUS_WEIGHT = 0.72f` / `LEVEL_EMA_CURRENT_WEIGHT = 0.28f`.
- `audio/AudioLevelAnalyzer.kt` (F31/F32): `Pcm16.forEachSample`;
  Konstanten `CLIPPING_SAMPLE_THRESHOLD = 32_440`,
  `CLIPPING_RATIO_THRESHOLD = 0.01f`, `QUIET_RMS_THRESHOLD = 0.018f`.
- `speaker/SpeakerDiarization.kt` (F31): `acceptPcm` nutzt
  `Pcm16.forEachSample`.

## Neue Tests (18)

- `tts/UtteranceTrackerTest.kt` (5): ID-Format, Stale-Callback alter
  Generation verworfen, letzter Callback aktueller Generation meldet
  „fertig", `reset()`, malformierte IDs.
- `stt/NearRealtimeSessionTest.kt` (5, Robolectric wegen `SystemClock`/`Log`):
  Segment exakt an `MIN_SEGMENT_BYTES` committed bei `finish()`, 2 000 Bytes
  darunter verworfen, Endpoint direkt nach Sprachbeginn, Preview-Discard bei
  Generationswechsel (deterministisch über blockierenden Fake-Decoder),
  `flushSegment()` ohne Sprache dekodiert nichts.
- `audio/RecorderDurationTest.kt` (4): 1 s + 5 s Pause + 2 s ⇒ 3 000 ms;
  `stop()` aus PAUSED addiert nichts; doppeltes `pause()` No-op; laufende
  Strecke zählt.
- `audio/Pcm16Test.kt` (4): Little-Endian, negative Samples, ungerade Länge,
  Float-Normalisierung.

## Verifikation

- `./gradlew testDebugUnitTest` → **BUILD SUCCESSFUL**, 180 JVM-Tests,
  0 Fehler.
- Bestehende Tests (`PcmPreRollBufferTest`, `RecorderStateMachineTest`,
  `AudioLevelAnalyzerTest`, `SpeakerDiarizationTest`) unverändert grün
  (per Test-Report-XML geprüft).
- Der Implementierungslauf fand und fixte selbst einen echten Bug im neuen
  Tracker (`indexOf(':') == -1` → `StringIndexOutOfBoundsException`),
  abgedeckt im Test „malformed ids".

Einzige bewusste Verhaltensänderung: Stale-TTS-Callbacks werden ignoriert
(F28) — genau der geplante Fix.

## Übergabe an Iteration 9

Noch nicht vertieft analysiert: `search/` (Hybrid-Suche, EmbeddingGemma),
`ai/` (Gemma-Integration, Workspace) sowie der Compose-UI-Layer (`ui/`).
