# Iteration 1 – Plan

**Datum:** 2026-08-25
**Fokus:** Hochpriorisierte Bugfixes aus der Erst-Analyse

## Analyse (Phase 1)

Vollständige Durchsicht des Kotlin-Hauptcodes (`app/src/main/java/de/noice/app`,
143 Dateien) mit Fokus auf wahrscheinliche Bugs: Ressourcen-Leaks,
Fehlerbehandlung, Zustandsverwaltung. Die Analyse wurde gegen den Code
verifiziert; alle Funde sind mit Datei:Zeile belegt. Vollständige
Kandidatenliste (12 Einträge) liegt der Loop-Sitzung vor; die drei
hochpriorisierten Bugfixes werden in dieser Iteration umgesetzt.

### Ausgewählte Funde

**F1 – `saveDraft()` löscht den persistierten Aufnahme-Entwurf nicht**
- `app/src/main/java/de/noice/app/ui/CaptureViewModel.kt:398-417`
- Während der Aufnahme wird der Entwurf in `capture_drafts` persistiert
  (feste ID `'current'`, `CaptureDraftDao.kt:14`). `saveDraft()` speichert den
  Eintrag, ruft aber nie `draftStore.clear()` auf — nur `discardDraft()` tut
  das. Beim nächsten App-Start restauriert `init { draftStore.restore() }`
  (Zeile 238-240) den bereits gespeicherten Entwurf → derselbe Inhalt kann
  ein zweites Mal gespeichert werden (Duplikat).

**F2 – Ressourcen-Leak in `Recorder.start()` bei fehlgeschlagener
AudioRecord-Initialisierung**
- `app/src/main/java/de/noice/app/audio/Recorder.kt:94-96, 139-149`
- `createAudioRecord` wirft per `check(...)` ohne `recorder.release()`.
  Zusätzlich wurde die STT-Session bereits vorher geöffnet (Zeile 82) und
  wird auf diesem Fehlerpfad nie geschlossen.

**F3 – Sync-Update verwirft den ganzen Datensatz bei einem unbekannten
Enum-Wert**
- `app/src/main/java/de/noice/app/data/EntryRepository.kt:111-116`
- `EntryKind.valueOf` / `TaskState.valueOf` werfen bei unbekannten Werten
  (z. B. neuere Desktop-Version). `NoiceSyncProvider.kt:92` fängt das ab,
  aber das komplette Update inkl. Transkript geht verloren, obwohl nur ein
  Feld ungültig ist.

## Ziel (Phase 2)

Alle drei Fehler werden minimalinvasiv behoben, ohne Produktregeln oder
öffentliche Verhalten sonst zu ändern.

## Vorgehen

1. **F1:** In `CaptureViewModel.saveDraft()` nach erfolgreichem
   `entryDao.insert` den persistierten Entwurf über denselben Mechanismus wie
   `discardDraft()` löschen (`draftStore.clear()` im gleichen
   `viewModelScope.launch`).
2. **F2:** In `Recorder.start()`/`createAudioRecord` sicherstellen, dass bei
   fehlgeschlagener Initialisierung `recorder.release()` aufgerufen und die
   bereits geöffnete STT-Session geschlossen wird (try/catch um den
   Startpfad; Session-Öffnung nach erfolgreicher Recorder-Erzeugung).
3. **F3:** In `EntryRepository` die Enum-Parses tolerant machen:
   unbekannte Werte fallen auf den bisherigen Wert des Eintrags zurück
   (`runCatching { ... }.getOrNull() ?: current.<feld>`), statt das gesamte
   Update fehlschlagen zu lassen.

## Betroffene Dateien

- `app/src/main/java/de/noice/app/ui/CaptureViewModel.kt`
- `app/src/main/java/de/noice/app/audio/Recorder.kt`
- `app/src/main/java/de/noice/app/data/EntryRepository.kt`
- ggf. neue/erweiterte Tests unter `app/src/test` / `app/src/androidTest`

## Abnahmekriterien

- `./gradlew testDebugUnitTest` grün (inkl. aller bisherigen Tests).
- Neuer/regressionsdeckender Test für F3 (unbekannter Enum-Wert → Rest des
  Updates wird übernommen), sofern auf JVM-Ebene testbar; sonst androidTest.
- Kein Verhaltensänderung außerhalb der drei Fehlerfälle.
