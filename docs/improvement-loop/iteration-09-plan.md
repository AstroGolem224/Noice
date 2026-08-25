# Iteration 9 – Plan

**Datum:** 2026-08-25
**Fokus:** Suche & KI: Korrektheits-Bugs (Vektoren, Engine-Lebenszyklus,
Provenienz, JSON)

## Analyse (Phase 1)

Vertiefungs-Analyse der Pakete `search/` und `ai/` (10 verifizierte Befunde).
Bestehende Tests: `HybridSearchEngineTest`, `EmbeddingVectorCodecTest`,
`SearchTextTest`, `AiFeatureCoreTest`, `StrictJsonTest` (+ Property-Test),
`WorkspaceGraphLayoutTest`, `WorkspaceInteractionsTest`, `NoteChatTest` u. a.
Produktregeln geprüft und eingehalten (lokale Suche, Opt-in-Cloud, keine
Keys in Backups).

Ausgewählte Befunde:

**F33 – Modellausgabe-Dimension wird nicht geprüft**
- `app/src/main/java/de/noice/app/search/LocalEmbeddingGemma.kt:59`
- `full.copyOf(DIMENSION)` füllt still mit Nullen auf, falls das ONNX-Modell
  < 256 Werte liefert; solche Vektoren bestehen
  `EmbeddingVectorCodec.encode` und vergiften den Index.

**F34 – Timeout/Cancellation zerstört die gesamte Gemma-Engine**
- `app/src/main/java/de/noice/app/ai/LocalGemmaEngine.kt:90-106`
- Nach `conversation.cancelProcess()` wird die
  `AppErrorException(GenerationTimeout)` vom äußeren `catch (Throwable)`
  erneut gefangen → `closeEngine()`. Jeder 60-s-Timeout erzwingt einen
  kompletten Modell-Neuaufbau; `catch (Throwable)` erfasst auch
  `CancellationException`-Pfade.

**F35 – Repair-Pass verliert seine Herkunft in `promptVersion`**
- `app/src/main/java/de/noice/app/ai/AiFeatureCore.kt:214-231`,
  `ai/AiFeatureService.kt:435`
- Der Repair-Prompt läuft mit Version `"...-repair1"`, aber persistiert wird
  die hart kodierte Basisversion — widerspricht der
  Rückverfolgbarkeitsregel für abgeleitete KI-Inhalte.

**F36 – `cleanup()` schließt archivierte Einträge nicht aus**
- `app/src/main/java/de/noice/app/ai/AiFeatureService.kt:346-348` vs.
  `383-398` (`cleanupSelected` lehnt `archivedAt != null` explizit ab)
- Über die semantische Vorauswahl können archivierte Notizen als
  Cleanup-Quellen einfließen.

**F37 – `StrictJson` akzeptiert ungepaarte Surrogate**
- `app/src/main/java/de/noice/app/ai/StrictJson.kt:175-181`
- `parseUnicodeEscape` übernimmt jeden 16-Bit-Wert; ein einsames `\uD800`
  erzeugt einen ungültigen String → kein valides Roundtrip-JSON. Kein Test
  deckt Surrogate ab.

## Ziel (Phase 2)

Index-Vergiftung durch Kurz-Vektoren wird verhindert; Timeouts zerstören
die Engine nicht mehr; die Provenienz von Repair-Ergebnissen bleibt korrekt;
archivierte Einträge fließen nicht in Cleanups; StrictJson erzeugt nur noch
valide Strings.

## Vorgehen

1. **F33:** `require(full.size >= DIMENSION)` (mit aussagekräftiger
   Meldung) vor dem Kürzen; die Truncate-Logik ggf. in eine JVM-testbare
   Funktion ziehen und testen.
2. **F34:** Timeout- und Cancellation-Ausnahmen vom generischen
   `catch (Throwable)` ausnehmen (Engine nur bei echten Runtime-Fehlern
   verwerfen); `CancellationException` weiterhin korrekt weiterreichen.
3. **F35:** `generateValidated` setzt die tatsächlich verwendete
   `promptVersion` ins Ergebnis. Unit-Test in `AiFeatureCoreTest` mit
   Fake-Generator, dessen erste Antwort ungültig ist.
4. **F36:** `archivedAt == null` in den automatischen `compatible`-Filter
   aufnehmen.
5. **F37:** High-Surrogates müssen von Low-Surrogates gefolgt sein; Lone
   Surrogates ablehnen. Neue Fälle in `StrictJsonTest` + Property-Test mit
   Emoji-Paar.

## Betroffene Dateien

- `app/src/main/java/de/noice/app/search/LocalEmbeddingGemma.kt`
- `app/src/main/java/de/noice/app/ai/{LocalGemmaEngine,AiFeatureCore,AiFeatureService,StrictJson}.kt`
- Tests: `AiFeatureCoreTest`, `StrictJsonTest`,
  `StrictJsonRoundtripPropertyTest`, ggf. neue

## Abnahmekriterien

- `./gradlew testDebugUnitTest` grün inkl. neuer Tests.
- Produktregeln unberührt (insbesondere Rückverfolgbarkeit, lokale Suche,
  Opt-in-Cloud).
