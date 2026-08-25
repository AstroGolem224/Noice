# Noice – Feature- und Änderungsreport

**Stand:** 2026-08-25
**Basis:** Release Noice v1 (`334f9fd`)
**Umfang:** Umsetzungsplan `improve_2026-07-30` (44 Punkte) +
Verbesserungsloop Noice_v2 (10 Iterationen, Befunde F1–F48)

Dieser Bericht fasst zusammen, was sich gegenüber Release v1 an der App
geändert hat – zuerst die für Nutzer sichtbaren Features, dann die
technischen Verbesserungen, Verifikationsstand und offene Punkte.
Detailbelege: `improve_2026-07-30_umsetzungsplan.md` (Punkte P1–P47) und
`docs/improvement-loop/` (Pläne + Ergebnisse der Iterationen 1–10,
kumuliert in `GESAMTBERICHT.md`).

---

## 1. Neue Features (nutzersichtbar)

### Aufnahme
- **Entwurf überlebt App-Absturz/Prozess-Tod (P27):** Die laufende
  Aufnahme wird segmentweise als Entwurf gesichert; beim nächsten Start
  bietet ein Dialog „Übernehmen/Verwerfen" an.
- **Automatische Pause bei Anruf/Audio-Fokus-Verlust (P28):** Die
  Aufnahme pausiert selbstständig mit Statusmeldung und lässt sich per
  Tippen fortsetzen; „Kopfhörer abgezogen" wird ebenfalls behandelt.
- **Display bleibt während der Aufnahme an (P26).**
- **Widget & Quick-Settings-Kachel für Sofortaufnahme (P46):** Start
  direkt vom Homescreen bzw. Schnelleinstellungen.

### Teilen & Export
- **Share-Target (P46):** Text aus anderen Apps kann direkt an Noice
  geteilt werden und wird als Inbox-Entwurf angelegt.

### Organisation
- **Papierkorb mit Undo (P32):** Löschen blendet den Eintrag sofort aus
  und bietet 5 s lang „Rückgängig" per Snackbar; erst danach wird
  endgültig gelöscht.
- **Bearbeitungs-Historie mit Wort-Diff (P33):** Jede manuelle
  Bearbeitung legt eine Revision an (Ringpuffer, 10 je Eintrag); im
  Editor zeigt ein „Verlauf"-Sheet Versionen samt Wort-Diff.

### KI & Sprache
- **Lokale Vorlesefunktion (P47):** Einträge können lokal per TTS
  vorgelesen werden – ohne Cloud.
- **Hintergrund-Indexierung (P21):** Embeddings werden nach dem
  Speichern/Ändern automatisch neu berechnet; die erste Suche nach
  App-Start wartet nicht mehr auf den Index.

### Desktop-App
- **Snapshot-Diffing (P24):** Vor dem Sync wird geprüft, ob sich die
  Datenbank geändert hat – unverändert heißt es „Bereits aktuell" statt
  vollem Pull.
- **Konsistenter Snapshot (P30):** Der Sync zieht eine transaktional
  gesicherte DB-Kopie statt der Live-Datei.
- **Geparste Notizen gecacht (P25):** Wiederholte Starts der Desktop-App
  überspringen das Neu-Parsen unveränderter Datenbanken.

---

## 2. Verbesserungen & Bugfixes (Verbesserungsloop, F1–F48)

10 Iterationen mit je Analyse → Plan → Implementierung → Verifikation →
Dokumentation. 48 verifizierte Befunde, 43 umgesetzt. Schwerpunkte:

### Aufnahme & STT (F1, F2, F23–F28, F39)
- Entwurfs-Duplikat nach App-Neustart behoben (F1).
- Ressourcen-Leak in `Recorder.start()` geschlossen (F2).
- `Recorder.cancel()` bricht jetzt wirklich ab (F23).
- Satzanfang nach Füllwort-Entfernung korrekt groß (F24); gemeinsame
  Task-Präfixliste (F25); Timeouts geloggt, späte Decoder-Rückgaben
  harmlos (F26); toter Code entfernt (F27); veraltete TTS-Callbacks
  ignoriert (F28).
- Capture-State kann nach „Stopp" nicht mehr sichtbar zurückspringen
  (F39).

### KI-Pipeline (F33–F37)
- Kurz-Vektoren des Embedding-Modells werden abgelehnt statt den Index
  zu vergiften (F33).
- Generierungs-Timeout zerstört die Gemma-Engine nicht mehr (F34).
- Repair-Pässe persistieren ihre echte Prompt-Version –
  Rückverfolgbarkeit lückenlos (F35).
- Archivierte Einträge fließen nicht mehr in Verdichtungen (F36).
- `StrictJson` lehnt ungepaarte Surrogates ab (F37).

### UI & Lebenszyklus (F38, F42, F43, F46)
- Widget-/Share-Intents wirken genau einmal, auch nach Rotation (F38).
- Undo-Snackbar betrifft die zuletzt gelöschte Notiz (F42).
- Alle ViewModels reichen `CancellationException` korrekt weiter (F43).
- toter `AiUiState.Working`-State entfernt; Eintrags-Cache der Suche
  greift jetzt tatsächlich (F46).

### Desktop (F14–F22)
- Race um `pending-updates.json` behoben; Checkpoint-Fehler werden
  erkannt; Snapshot-Tausch atomar; Export-Endung folgt dem Filter;
  Desktop-CI repariert; Overlay und Hauptfenster suchen einheitlich.

### Struktur & Hygiene (F3–F13 u. a.)
- `AppContainer.close()` am App-Lebenszyklus; Backup-ID-Abfrage ohne
  Vollmaterialisierung; zentrale Konstanten (Separatoren, Sample-Rate);
  tolerantes Sync-Enum-Parsing; lesbarer Brainstorm-Export; duplizierte
  PCM16-Dekodierung konsolidiert.

---

## 3. Technik & Infrastruktur (Umsetzungsplan)

- **CI** (P39): GitHub Actions mit Unit-Tests/Lint und Desktop-Pytest.
- **Detekt + ktlint** (P45), **Gradle-Baukasten** mit Caching (P23).
- **Migrationstests** 1→5 (P43), **Golden-File-Parität** Android/Desktop
  (P10), **Property-Tests** (P41), **Paparazzi-Screenshots** (P42),
  **Robolectric-ViewModel-Tests** (P40).
- **Baseline Profile + R8 Full Mode** (P19): Profil aus Gerätelauf im
  Release-APK; Kaltstart ~210 ms (Messung im Umsetzungsplan).
- **Robustheit:** Pre-Migration-Sicherung (P34), Keystore-Rotation (P35),
  Gemma-OOM-Fallback (P37), Null-Read-Watchdog (P38), Cloud-Client-
  Härtung mit Abbruch/Antwort-Limit (P31).
- **Struktur:** `AppContainer` (P11), MainViewModel entzerrt in fünf
  ViewModels (P2), `NoiceApp.kt` in Feature-Pakete aufgebrochen (P1),
  `AppError`/`AppClock`/`Limits` eingeführt (P7/P8/P12), EntryRepository
  mit transaktionalem Re-Anchoring (P15/3/29), Strings externalisiert
  DE/EN (P6).

---

## 4. Verifikationsstand

- **JVM-Unit-Tests:** 192, alle grün (`./gradlew testDebugUnitTest`).
- **androidTest:** 14/14 auf Gerät grün (Migrationskette, Repository,
  Cleanup).
- **Desktop:** `pytest` grün, in CI eingebunden.
- **Installierter Stand:** Debug-APK vom 25.08.2026 auf dem Testgerät
  (warhol/HyperOS) installiert; enthält Umsetzungsplan + alle 10
  Iterationen.
- **Produktregeln** in allen Arbeiten eingehalten: keine
  Audiospeicherung, kein automatischer Cloud-Fallback, Parakeet-
  Transkript unangetastet, keine API-Keys in Backups.

## 5. Offene Punkte

- **P20 (FTS5-Volltextsuche):** bewusst vertagt – Nutzen bei aktuellen
  Eintragszahlen gering, Schema-Risiko real; wieder aufgreifen, wenn die
  Suche messbar langsam wird.
- **Loop-Restbefunde** (Dokumentation: `iteration-10-ergebnis.md`):
  F40 (Workspace-Editor poppt nach Dismiss wieder auf), F41 (Dialog-/
  Export-State nicht rotationsfest), F44 (Hardcode-Strings in ViewModels
  → Ressourcen), F45 (ungesicherte DAO-Schreibzugriffe), F47 (stringly-
  typed Feature-Key), F48 (`remember` um Listen-Filter). Keiner davon
  gefährdet Daten.
- **Versionskontrolle:** Alle Loop-Änderungen liegen konsolidiert im
  Working Tree von Noice_v2 (uncommitted).
- **Empfohlene Geräte-Smokes:** Share→Entwurf verwerfen→drehen (F38);
  Aufnahme stoppen (F39); Backup abbrechen (F43); Gemma-Timeout und
  anschließende Anfrage ohne Neuladen (F34).
