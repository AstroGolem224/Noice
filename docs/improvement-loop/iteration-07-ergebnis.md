# Iteration 7 – Ergebnis

**Datum:** 2026-08-25
**Plan:** [iteration-07-plan.md](iteration-07-plan.md)
**Status:** Abgeschlossen, alle Abnahmekriterien erfüllt.

## Umgesetzte Änderungen

### F23 – `Recorder.cancel()` bricht jetzt wirklich ab
- **Datei:** `app/src/main/java/de/noice/app/audio/Recorder.kt`
- Design: Das `SttSession`-Interface hat keinen Abort-Pfad; ein
  Interface-Eingriff wäre nicht minimalinvasiv. Der Abbruch greift daher
  als State-Check direkt vor `session.finish()` im Aufnahme-Job: neues
  `aborted`-`AtomicBoolean`, das `cancel()` vor `state.force(STOPPING)`/
  `job?.cancel()` setzt. Die Read-Schleife endet spätestens beim nächsten
  `AudioRecord.read` (Buffer ≈ 0,25 s), danach wird `finish()` übersprungen —
  kein Rest-Decode, kein 120-s-`awaitTermination`; `session.close()`
  (`shutdownNow`) räumt den Decoder ab.
- Cleanup (`recorder.stop/release`, AudioFocus, `session.close`,
  `speakerTracker.close`, State) läuft garantiert in
  `withContext(NonCancellable)`, auch bei gecancelten Job.
- Dokumentiert (KDoc an `cancel()`): `onFinished` wird beim Abbrechen
  bewusst nicht gerufen — es gibt kein Ergebnis.

### F24 – Satzanfang nach Füllwort-Entfernung korrekt groß
- **Datei:** `app/src/main/java/de/noice/app/text/FillerWordCleaner.kt`
- Nach dem Zusammenräumen wird der erste Buchstabe jeder Zeile locale-sicher
  (`titlecase(Locale.GERMAN/ENGLISH)`, nur wenn Buchstabe) großgeschrieben.
- Neue Tests: `"Ähm, das ist gut." → "Das ist gut."` plus Mid-Sentence-Fall
  (bleibt korrekt klein). Das Rohtranskript bleibt unberührt; der Cleaner
  arbeitet weiterhin nur auf dem übergebenen String im Opt-in-Fluss.

### F25 – Gemeinsame Task-Präfixliste
- **Neu:** `app/src/main/java/de/noice/app/stt/TaskPrefixes.kt` — Objekt mit
  `forLanguage()`, Vereinigung beider bisherigen Listen (Mehrwort-Präfixe
  vor kürzeren sortiert, keine Präfixe gestrichen).
- `TaskCommandParser` und `TitleSuggester.removeTaskPrefix` nutzen beide
  `TaskPrefixes`. Cross-Tests: „todo milch kaufen" → Task + Titel
  „Milch kaufen"; „Remember to buy milk" → „Buy milk".

### F26 – Timeouts geloggt, späte `acceptPcm` harmlos
- **Datei:** `app/src/main/java/de/noice/app/stt/NearRealtimeSttEngine.kt`
- Rückgabewerte von `awaitTermination`/`CountDownLatch.await` werden
  geprüft und bei Timeout per `Log.w(LOG_TAG, …)` gewarnt (bewusst nicht
  hinter `BuildConfig.DEBUG` versteckt).
- `close()` setzt jetzt unter dem vorhandenen Lock `finished = true` **vor**
  `shutdownNow()` — späte `acceptPcm`/`flushSegment` sind No-ops statt
  `RejectedExecutionException`.

### F27 – Toten Code entfernt
- Repo-weites Grep (alle Quellsets inkl. `androidTest`, `desktop/`,
  `scripts/`) bestätigte: nur der eigene Test referenzierte die Klasse.
- Gelöscht: `stt/TranscriptPostProcessor.kt` und
  `stt/TranscriptPostProcessorTest.kt`.

## Verifikation

- `./gradlew testDebugUnitTest` → **BUILD SUCCESSFUL in 1m 46s**, alle
  bisherigen plus 5 neue Testfälle grün.

## Übergabe an Iteration 8

Offene Analyse-Befunde (Testbarkeit):
- `NoiceSpeaker.utteranceCount` racy; veraltete `onDone`-Callbacks können
  fälschlich `Idle` setzen — Logik extrahierbar (`UtteranceTracker`) und
  dann JVM-testbar.
- Endpointing-Logik von `NearRealtimeSession` ungetestet (Decoder hinter
  Interface ziehbar).
- Pausen-/Dauerbuchhaltung des Recorders ungetestet (trivial JVM-testbar
  mit Fake-Clock).
- PCM-16-LE-Decodierung vierfach dupliziert.
- Verbliebene Magic Numbers (Clipping-Schwellen, EMA-Gewichte,
  `MIN_SEGMENT_BYTES = SAMPLE_RATE * 2 / 2`).
