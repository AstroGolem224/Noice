# Iteration 8 – Plan

**Datum:** 2026-08-25
**Fokus:** Testbarkeit der Audio-/STT-/TTS-Schicht (Restbefunde der
Vertiefungs-Analyse)

## Analyse (Phase 1)

Übernahme der verifizierten Restbefunde aus Iteration 7:

**F28 – `NoiceSpeaker.utteranceCount` racy; veraltete Callbacks setzen
fälschlich `Idle`**
- `app/src/main/java/de/noice/app/tts/NoiceSpeaker.kt:49, 59-65, 107-114`
- `utteranceCount` ist eine plain `var`, gelesen/geschrieben vom UI-Thread
  und TTS-Binder-Threads — keine Sichtbarkeitsgarantie. Ruft der Nutzer
  `speak()` erneut auf (`QUEUE_FLUSH`), können `onDone`-Callbacks der
  verworfenen Utterances gegen die *neue* Anzahl prüfen → State springt auf
  `Idle`, während die neue Ausgabe noch läuft.

**F29 – Endpointing-Logik von `NearRealtimeSession` ungetestet**
- `app/src/main/java/de/noice/app/stt/NearRealtimeSttEngine.kt:59-132`
- Zentrale Segmentierungslogik (Pre-Roll-Übernahme, 750-ms-Silence-Endpoint,
  `MIN_SEGMENT_BYTES`-Schwelle, Preview-Taktung, Generations-Invalidierung)
  ist eine reine Zustandsmaschine, aber an den konkreten
  `OfflineRecognizer` gekoppelt — der fehleranfälligste Teil ist ohne Gerät
  nicht testbar.

**F30 – Pausen-/Dauerbuchhaltung des Recorders ungetestet**
- `app/src/main/java/de/noice/app/audio/Recorder.kt:246-284`
- `pause()/resume()/stop()/activeDurationMs()` hängen nur an
  `RecorderStateMachine` + injizierbarer `AppClock` — trivial JVM-testbar.
  Verträge wie „`stop()` aus `PAUSED` addiert nichts" hält kein Test fest.

**F31 – PCM-16-LE-Decodierung vierfach dupliziert**
- `NearRealtimeSttEngine.kt:188-195 + 216-228`, `AudioLevelAnalyzer.kt:23-31`,
  `SpeakerDiarization.kt:146-150` — identisches `(b0 and 0xff) or (b1 shl 8)`-
  Muster mit drei leicht unterschiedlichen Zieltypen.

**F32 – Verbliebene Magic Numbers**
- `AudioLevelAnalyzer.kt:28, 35-36` (Clipping `32_440`, Quiet-RMS `0.018f`,
  Ratio `0.01f`), `Recorder.kt:221` (EMA `0.72f/0.28f`),
  `NearRealtimeSttEngine.kt:236` (`MIN_SEGMENT_BYTES = SAMPLE_RATE * 2 / 2`).

## Ziel (Phase 2)

Die drei ungetesteten Logikbausteine (Utterance-Tracking, Endpointing,
Pausen-Buchhaltung) werden extrahiert bzw. testbar gemacht und mit
JVM-Tests abgesichert; PCM-Dekodierung und Magic Numbers werden
konsolidiert.

## Vorgehen

1. **F28:** Utterance-Zählung/Generationslogik in eine kleine, JVM-testbare
   Einheit extrahieren (z. B. `UtteranceTracker` mit Generations-Token in
   der Utterance-ID `"$session:$index"`); `NoiceSpeaker` nutzt sie.
   Stale-Callbacks werden verworfen. Tests für den Tracker.
2. **F29:** Decoder hinter ein funktionales Interface ziehen
   (`(ByteArray) -> String` o. ä.), Session `internal` machen, JVM-Tests:
   Segment-Grenze exakt an `MIN_SEGMENT_BYTES`, Endpoint direkt nach
   Sprachbeginn, Preview-Discard bei Generationswechsel, `flushSegment`
   ohne Sprache.
3. **F30:** Neuer `RecorderDurationTest` mit Fake-Clock: Aufnahme 1 s →
   Pause 5 s → Resume 2 s → Stop ⇒ `activeDurationMs() == 3000`; Stop aus
   `PAUSED`; doppeltes `pause()` als No-op.
4. **F31:** Kleines `Pcm16`-Helperobjekt im `audio`-Paket; alle vier
   Stellen umstellen; Mini-Test (LE, negatives Sample, ungerade Länge).
5. **F32:** Benannte Konstanten mit kurzem Kommentar (lokal in den
   jeweiligen Klassen, nicht zwingend `Limits.kt`);
   `MIN_SEGMENT_BYTES` lesbar schreiben (z. B. `SAMPLE_RATE / 2 * 2` mit
   Sekunden-Kommentar).

## Betroffene Dateien

- `app/src/main/java/de/noice/app/tts/NoiceSpeaker.kt` (+ neu: Tracker)
- `app/src/main/java/de/noice/app/stt/NearRealtimeSttEngine.kt`
- `app/src/main/java/de/noice/app/audio/{Recorder,AudioLevelAnalyzer,Pcm16}.kt`
- `app/src/main/java/de/noice/app/speaker/SpeakerDiarization.kt`
- neue Tests unter `app/src/test/.../{tts,stt,audio}/`

## Abnahmekriterien

- `./gradlew testDebugUnitTest` grün inkl. aller neuen Tests.
- Keine Verhaltensänderung außer korrekter Stale-Callback-Behandlung (F28)
  und No-op statt Exception (aus Iteration 7 bereits gelöst).
