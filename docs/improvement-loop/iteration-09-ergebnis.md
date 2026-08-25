# Iteration 9 – Ergebnis

**Datum:** 2026-08-25
**Fokus:** Suche & KI: Korrektheits-Bugs (Vektoren, Engine-Lebenszyklus,
Provenienz, JSON)
**Plan:** [iteration-09-plan.md](iteration-09-plan.md)

Alle fünf geplanten Befunde (F33–F37) sind umgesetzt.

## Umsetzung

### F33 – Modellausgabe-Dimension wird geprüft
- `app/src/main/java/de/noice/app/search/LocalEmbeddingGemma.kt`
- Neue Companion-Funktion `fitDimension(full)`: liefert das ONNX-Modell
  weniger als `DIMENSION` (256) Werte, schlägt `require` mit
  aussagekräftiger Meldung fehl, statt wie bisher still mit Nullen
  aufzufüllen (`copyOf(DIMENSION)`). Exakt 256 Werte werden ohne Kopie
  durchgereicht, längere MRL-Vektoren wie vorgesehen gekürzt.
- Damit können Kurz-Vektoren den Embedding-Index nicht mehr vergiften;
  `EmbeddingVectorCodec.encode` sieht nur echte Modellausgaben.

### F34 – Timeout/Cancellation zerstört die Gemma-Engine nicht mehr
- `app/src/main/java/de/noice/app/ai/LocalGemmaEngine.kt`
- Der generische `catch (Throwable)` in `generate()` wird von zwei
  gezielten Catches entlastet: `AppErrorException` (u. a.
  `GenerationTimeout` aus dem Timeout-Pfad, `LowMemory` aus
  `createEngine`, „Engine geschlossen") und `CancellationException` werden
  weitergereicht, ohne `closeEngine()` aufzurufen. Nur echte
  Laufzeitfehler verwerfen weiterhin die Engine.
- Effekt: Ein 60-s-Generierungs-Timeout erzwingt keinen kompletten
  Modell-Neuaufbau mehr; Abbrüche der aufrufenden Coroutine lassen den
  Keep-Warm-Mechanismus unberührt.

### F35 – Repair-Pass behält seine Provenienz
- `app/src/main/java/de/noice/app/ai/AiFeatureCore.kt`
- `generateValidated` hat einen neuen Parameter
  `withPromptVersion: (T, String) -> T` und stempelt die tatsächlich
  verwendete Prompt-Version aufs Ergebnis: im Erfolgspfad die
  Basisversion, im Repair-Pfad `"...-repair1"`. Alle sechs Aufrufstellen
  (summary, brainstorm, suggestions, refine, decision, cleanup) nutzen
  `result.copy(promptVersion = version)`.
- `AiFeatureService.saveDerived` persistiert damit automatisch die
  korrekte Version – die Rückverfolgbarkeit abgeleiteter KI-Inhalte ist
  wieder lückenlos.

### F36 – `cleanup()` schließt archivierte Einträge aus
- `app/src/main/java/de/noice/app/ai/AiFeatureService.kt`
- Der automatische `compatible`-Filter verlangt jetzt
  `it.archivedAt == null` (zusätzlich zu Typ- und Transkript-Prüfung) –
  konsistent zu `cleanupSelected`, das archivierte Quellen schon bisher
  explizit ablehnte. Semantische Vorauswahl und `rankedCandidateIds`
  laufen beide über diesen Filter.

### F37 – `StrictJson` lehnt ungepaarte Surrogates ab
- `app/src/main/java/de/noice/app/ai/StrictJson.kt`
- `appendUnicodeEscape` ersetzt das blinde `parseUnicodeEscape`:
  High-Surrogates (`\uD800`–`\uDBFF`) müssen unmittelbar von einem
  `\u`-Escape mit Low-Surrogate (`\uDC00`–`\uDFFF`) gefolgt sein; beide
  Code Units werden dann gemeinsam an den Ergebnis-String angehängt.
  Einsame High-/Low-Surrogates werden mit klarer Meldung verworfen.
- Geparste Strings sind damit garantiert wohlgeformtes UTF-16.

## Tests

- `search/LocalEmbeddingGemmaTest.kt` (neu, 3 Tests): exakte Länge ohne
  Kopie, MRL-Kürzung, Kurz-Vektor wirft.
- `ai/AiFeatureCoreTest.kt` (+2): `repairRunRecordsActualPromptVersion`
  (SequenceGenerator: erste Antwort ungültig → Repair-Prompt mit
  `summary-json-v1-repair1`, Ergebnis trägt dieselbe Version) und
  `successfulRunKeepsBasePromptVersion`.
- `ai/StrictJsonTest.kt` (+2): Emoji-Paar `😀🎉` per Escape
  akzeptiert; einsame High-/Low-Surrogates, High + Nicht-Escape und
  High + Nicht-Low verworfen.
- `ai/StrictJsonRoundtripPropertyTest.kt` (+1): Roundtrip mit
  Supplementary-Codepoints (Emoji-Paare).

## Verifikation

- `./gradlew testDebugUnitTest` → **BUILD SUCCESSFUL** (1m 49s),
  **188 JVM-Tests, 0 Fehler** (Test-Report-XMLs ausgewertet; die vier
  betroffenen Suites einzeln geprüft: LocalEmbeddingGemmaTest 3/3,
  StrictJsonTest 6/6, AiFeatureCoreTest 22/22,
  StrictJsonRoundtripPropertyTest 3/3).
- Kompilation von Main- und Test-Quellen ebenfalls grün
  (`compileDebugKotlin`, `compileDebugUnitTestKotlin`).

## Einschränkungen / Restpunkte

- F34 ist eine reine Steuerfluss-Korrektur in `LocalGemmaEngine`; die
  Klasse benötigt Android-Context und LiteRT und ist daher nicht
  JVM-testbar. Verifikation per Code-Review; Geräte-Smoke
  (Timeout erzwingen, danach weitere Anfrage ohne Neuladen) empfohlen.
- F36 ist analog in `AiFeatureService` (Room-Abhängigkeit) nicht
  JVM-testbar; die Filterlogik ist eine Zeile und spiegelt den bereits
  getesteten `cleanupSelected`-Pfad.
- Produktregeln unberührt: lokale Suche, Opt-in-Cloud, keine Keys in
  Backups, Parakeet-Transkript wird nie überschrieben.

## Übergabe an Iteration 10

Noch nicht vertieft analysiert: der Compose-UI-Layer (`ui/`,
`MainActivity`, ViewModels). Die Vertiefungs-Analyse dazu liegt vor
(F38–F48: Intent-Re-Trigger bei Rotation, Recorder-Update-Race,
Dialog-State-Verlust, verschluckte `CancellationException`,
Undo-Snackbar-Auswahl u. a.) und geht in den Plan von Iteration 10 ein.
