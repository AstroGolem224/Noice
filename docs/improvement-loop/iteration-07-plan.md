# Iteration 7 – Plan

**Datum:** 2026-08-25
**Fokus:** STT-/Audio-/Text-Pipeline: Abbruchverhalten und Textkorrektheit

## Analyse (Phase 1)

Vertiefungs-Analyse der Pakete `stt/`, `audio/`, `text/`, `tts/` (10
verifizierte Befunde liegen vor). Testabdeckung-Ist: `PcmPreRollBuffer`,
`RecorderStateMachine`, `TaskCommandParser`, `TranscriptPostProcessor`,
`FillerWordCleaner`, `MarkedText`, `TextDiff`, `TextMarkAnchors`,
`TitleSuggester`, `UtteranceSplitter`, `AudioLevelAnalyzer`,
`SpeakerDiarization` sind getestet; Endpointing, Pausen-Buchhaltung und
`NoiceSpeaker` sind es nicht.

Ausgewählte Befunde:

**F23 – `Recorder.cancel()` führt trotzdem das volle Schluss-Decode aus**
- `app/src/main/java/de/noice/app/audio/Recorder.kt:115, 272-275`
- `cancel()` setzt State und cancellt den Job, aber die blockierende
  `AudioRecord.read`-Schleife läuft bis zum nächsten Read weiter, und danach
  wird in jedem Fall `session.finish()` aufgerufen — inkl. Decoding des
  Restsegments und `awaitTermination` bis 120 s. Mikrofon und Mic-Indikator
  bleiben beim Abbrechen unnötig lange aktiv. Zudem: `withContext(Main)`
  im gecancelten Job wirft `CancellationException`, `onFinished` wird nie
  gerufen (undokumentiert).

**F24 – Füllwort-Entfernung am Satzanfang lässt Kleinschreibung zurück**
- `app/src/main/java/de/noice/app/text/FillerWordCleaner.kt:13-21`
- `clean("Ähm, das ist gut.", GERMAN)` → `"das ist gut."` — kleiner
  Satzanfang. Bestehende Tests decken nur Fälle mit bereits großem
  Folgebuchstaben ab.

**F25 – Doppelte, auseinanderlaufende Task-Präfixlisten**
- `app/src/main/java/de/noice/app/stt/TaskCommandParser.kt:6-29` vs.
  `app/src/main/java/de/noice/app/text/TitleSuggester.kt:85-103`
- Der Parser erkennt u. a. „todo", „ich muss", „nicht vergessen" als Task;
  `TitleSuggester.removeTaskPrefix` nutzt eine eigene, disjunkte Liste.
  Folge: „Todo Milch kaufen" wird Task, aber der Titel bleibt ungestutzt.

**F26 – Timeout-Ergebnisse und späte `acceptPcm`-Aufrufe**
- `app/src/main/java/de/noice/app/stt/NearRealtimeSttEngine.kt:114-116, 130,
  137, 151`
- Läuft ein Final-Decode in den 120-s-Timeout, wird das Segment still
  verworfen (kein Log, keine Info). Und: `acceptPcm` nach `close()` wirft
  `RejectedExecutionException`, weil `close()` das `finished`-Flag nicht
  setzt.

**F27 – `TranscriptPostProcessor` ist Produktions-tot**
- `app/src/main/java/de/noice/app/stt/TranscriptPostProcessor.kt:5-11`
- Der Klassenkommentar behauptet eine Verwendung für Alt-Transkripte, aber
  Repo-weites Grep zeigt keine Produktionsverwendung — nur der eigene Test
  referenziert die Klasse.

## Ziel (Phase 2)

Abbrechen bricht wirklich ab (kein stilles Weiterdekodieren); bereinigte
Texte beginnen korrekt groß; Task-Präfix-Erkennung und Titelstutzung nutzen
dieselbe Liste; Timeouts/späte PCM-Aufrufe werden sauber behandelt; toter
Code wird entfernt.

## Vorgehen

1. **F23:** Abbruchpfad einführen: bei gecancelltem Job `session.finish()`
   nicht mehr aufrufen (bzw. einen Abort-Pfad der Session nutzen); Cleanup
   in `NonCancellable` kapseln; `onFinished`-Verhalten dokumentieren.
   Mikrofon muss beim Abbrechen zeitnah freigegeben werden.
2. **F24:** Nach dem Zusammenräumen in `FillerWordCleaner.clean` den ersten
   Buchstaben jeder Zeile großschreiben (ohne die
   Satzinterpunktions-Logik des PostProcessors). Testfall
   `"Ähm, das ist gut." → "Das ist gut."` ergänzen.
3. **F25:** Gemeinsame Präfixliste etablieren (z. B. im `stt`-Paket), die
   `TaskCommandParser` und `TitleSuggester.removeTaskPrefix` beide nutzen.
   Cross-Tests: „todo milch" → Task + Titel „Milch". Vorsicht: keine
   Präfixe entfernen, die der Titel-Suggester zusätzlich stutzt — Vereinigung
   bilden.
4. **F26:** Rückgabewerte der Timeout-Warteaufrufe prüfen und zumindest
   loggen; `close()` setzt unter Lock `finished = true`, damit späte
   `acceptPcm`-Aufrufe sauber zum No-op werden.
5. **F27:** Vor dem Löschen eigenständig per Grep verifizieren, dass
   `TranscriptPostProcessor` (Klasse und alle Referenzen) wirklich nur im
   eigenen Test benutzt wird; dann Klasse + Test entfernen. Falls doch eine
   Verwendung gefunden wird: stattdessen den Kommentar korrigieren und die
   Abweichung im Ergebnisbericht festhalten.

## Betroffene Dateien

- `app/src/main/java/de/noice/app/audio/Recorder.kt`
- `app/src/main/java/de/noice/app/stt/{NearRealtimeSttEngine,TaskCommandParser,TranscriptPostProcessor}.kt`
- `app/src/main/java/de/noice/app/text/{FillerWordCleaner,TitleSuggester}.kt`
- Tests: `FillerWordCleanerTest`, `TaskCommandParserTest`,
  `TitleSuggesterTest`, ggf. neuer Recorder-Abbruchtest

## Abnahmekriterien

- `./gradlew testDebugUnitTest` grün inkl. neuer/angepasster Tests.
- Produktregeln unberührt: Füllwortbereinigung bleibt opt-in und ändert nie
  das Rohtranskript; keine Audiospeicherung.
