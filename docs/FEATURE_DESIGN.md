# Noice Feature Design

**Status:** 18 von 18 Features vollständig umgesetzt  
**Stand:** 29. Juli 2026  
**Geltungsbereich:** Android-App und Linux-Desktop-App  
**Grundsätze:** local-first, text-only, Deutsch und Englisch, keine
Erinnerungsbenachrichtigungen; Cloud nur nach explizitem Opt-in

### Umsetzungsstatus vom 28. Juli 2026

| Feature | Status |
|---|---|
| F0, F1, F2, F3, F4, F5 | Umgesetzt und getestet |
| F6 | Umgesetzt: EmbeddingGemma 300M Q4, 256-dimensionale MRL-Vektoren, inkrementeller Index, hybrides Ranking und lexikalischer Fallback |
| F7, F8, F9, F10, F11 | Umgesetzt und getestet; F8 erzeugt nur getrennte, quellengebundene Zusammenfassungen und Kontextvorschläge; Gemma bleibt nach einem Lauf mindestens 120 Sekunden warm |
| F12 | Umgesetzt: validiertes Graphmodell, beide Kartenansichten, Editor, Annahme/Verwerfen/Bearbeiten, additive Verfeinerung, Export und direkt sichtbare mobile Workspace-Karten |
| F13 | Umgesetzt: validierter Baum, editierbare Knoten, eigene Optionen, Gewichte ohne Auto-Ranking und Export |
| F14 | Umgesetzt: semantische Kandidaten, separate Essenz, Provenienz, Quellansicht, bestätigtes Behalten/Merge/Archiv und vollständiges Undo |
| F15 | Sicherer Kalender-Systemdialog ohne Reminder umgesetzt |
| F16 | Umgesetzt: persistentes Notizgespräch mit lokaler Gemma als Standard sowie optionaler Cloud-AI, vier Anbietern, Modellwahl und Keystore-geschützten Schlüsseln |
| F17 | Umgesetzt: zentraler Einstellungen-Screen und optionale lokale TitaNet-Sprecherzuordnung ohne Audio- oder Stimmprofilpersistenz |

### F16 – Mit einer Notiz diskutieren

**Funktion:** Im Eintragseditor öffnet „Frage zur Notiz stellen“ einen
persistenten Gesprächsverlauf. Jede erfolgreiche Frage und Antwort bleibt an
die Notiz gebunden. Standardmäßig antwortet Gemma 4 E2B vollständig lokal.
„Cloud-AI“ gilt ausschließlich für die aktuell gesendete Frage und zeigt vorab
den Übertragungsumfang.

**Cloud-Konfiguration:** OpenAI API, Anthropic API, NVIDIA Build und OpenRouter
sind getrennt konfigurierbar. Pro Anbieter gibt es Modellvorschläge und ein
editierbares Modellfeld. API-Schlüssel sind AES-GCM-verschlüsselt und
Keystore-gebunden; sie werden nicht synchronisiert oder gesichert.

**Persistenz und Datenschutz:** Room v5 speichert Rollen, Text, Backend,
Anbieter, Modell und Zeitstempel. Backup v3 enthält Gesprächsnachrichten, aber
keine Zugangsdaten. Desktop zeigt den Verlauf schreibgeschützt. Cloud-Aufrufe
nutzen ausschließlich feste HTTPS-Endpunkte und erfolgen nie automatisch.

### F17 – Einstellungen und optionale Sprecherzuordnung

**Funktion:** Der zentrale Android-Einstellungen-Screen verwaltet lokale
Zusatzmodelle, Cloud-Anbieter, Modellnamen, API-Keys und Offline-Backups.
Cloud-Zugangsdaten sind aus dem Notizdialog entfernt. Dort bleibt lediglich das
Opt-in für die jeweils nächste Nachricht.

**TitaNet:** TitaNet Small ist standardmäßig deaktiviert und wird nur nach
Bestätigung geladen. Größe und SHA-256 werden vor der Installation geprüft. Bei
aktiver Sprecherzuordnung erzeugt ein rollierendes Zwei-Sekunden-Fenster lokale
Embeddings und vergibt anonyme Sprecher-Nummern. Parakeet bleibt die einzige
STT-Engine; sein unverändertes Ergebnis bleibt als Rohtranskript erhalten.

**Datenschutz und Ressourcen:** Audiofenster und Embeddings existieren nur
während der Aufnahme im RAM. Audio und Stimmprofile werden nicht gespeichert.
Das 40,3-MB-Modell liegt separat im privaten App-Verzeichnis und beansprucht
Rechenzeit und zusätzlichen RAM nur bei aktivierter Option.

Vor der Room-v3-Migration wurde der Datenbestand einschließlich APK gesichert.
Die Sicherung liegt unter `backups/2026-07-28-pre-features/`; ihre Prüfsummen
sind validiert. Room v3 und die anschließende v4-Migration erhielten alle
bestehenden Einträge.

Letzte Verifikation:

- 106 Android-Unit-Tests und 15 Desktop-Tests ohne Fehler; zusätzliche
  Room-Integrationstests für die Gemma-Persistenz kompilieren im
  AndroidTest-APK;
- Android-Debug-Build, APK-Installation über Tailscale und Desktop-Installation
  erfolgreich; der separate AndroidTest-Runner bleibt wegen des Geräte-AV
  ungeeignet, deshalb laufen die Integrations-Smokes als Debug-Activities;
- Geräte-Smokes: F12 22,3 s, F13 22,2 s, F14 25,8 s;
- F6-Gerätesmoke in 5,2 s erfolgreich: deutscher und englischer
  Ähnlichkeitsvergleich, rein semantischer Treffer ohne gemeinsame Suchwörter,
  17 von 17 echten Einträgen indexiert und Parakeet mit derselben ONNX-Runtime
  geöffnet;
- F6-Goldenset: Recall@5 100 Prozent, Top-1 90 Prozent bei zehn ausgewogenen
  deutschen und englischen Abfragen;
- TitaNet-Gerätesmoke erfolgreich: natives Modell aus dem privaten Dateipfad
  initialisiert, Aufnahme gestartet und gestoppt, Ressourcen anschließend
  freigegeben, Datenbank konsistent und keine Audiodatei erzeugt;
- Backup-v2-Restore-Smoke erfolgreich; Room v4 `integrity_check` ist `ok`,
  17 bestehende Einträge, 17 persistierte Embeddings, keine ungewollt
  archivierten Einträge und keine Audiopfade;
- APK-Berechtigungen: `RECORD_AUDIO`, `INTERNET` für expliziten Modelldownload
  und Cloud-AI sowie interne dynamische Receiver-Berechtigung; keine Kalender-
  oder Benachrichtigungsberechtigung.

## 1. Ausgangslage und Task-Entscheidungen

Ausgewertet wurden alle seit dem 28. Juli 2026 um 16:30 Uhr Europe/Berlin neu
erstellten oder aktualisierten Tasks. Es waren genau fünf:

| Task | Erstellt | Entscheidung | Status |
|---|---:|---|---|
| `335831ae-d029-4a6a-82c3-cb7edea61187` | 16:35:36 | Fünf lokale KI-Modelle vergleichen; Text- und Markdown-Export; mehr Task-Präfixe | Export und Präfixe umgesetzt; Modellvergleich hier dokumentiert |
| `7b6a3b6e-2f8d-4fea-96be-cb05942400b5` | 16:37:56 | Traumaufnahme jederzeit gezielt wählen; Träume separat halten | Umgesetzt |
| `d9fe6da1-c3be-4da5-b600-adcf3b7dec49` | 16:39:33 | Eigene Wörterbücher nicht implementieren | Parkplatz |
| `fc21323c-a40c-4b07-83ca-ebf0f29034ec` | 16:40:35 | Keine dauerhafte Audiospeicherung; nur Text | Umgesetzt; Audio/Text-Wiedergabe entfällt |
| `ad8556bb-81dd-4b9a-903f-47b2e3bb8e14` | 16:42:06 | Unsichere Wörter nicht implementieren | Parkplatz |

Der frühere Recorder schrieb jeden Mikrofon-PCM-Block parallel zur
Parakeet-Erkennung in eine WAV-Datei. Das war ursprünglich als Verlustschutz und
Grundlage für Nachtranskription beziehungsweise Wiedergabe gedacht. Die aktuelle
Parakeet-Pipeline verarbeitet PCM jedoch direkt und benötigt keine Datei.
Deshalb persistiert Noice ab diesem Stand nur noch Text und Metadaten. Vorhandene
private WAV-Dateien werden beim Start des text-only Builds gelöscht.

## 2. Bereits umgesetzter Scope

### Text- und Markdown-Export

Android exportiert Einträge über den System-Dateidialog als UTF-8 `.txt` oder
`.md`. Die Desktop-App bietet dieselben beiden Formate über einen nativen
Dateidialog an. Enthalten sind Titel, Typ, Sprache, Erstellzeit,
gegebenenfalls Taskstatus und Text. Audiofelder, interne Pfade und Modellinternas
werden nicht exportiert.

### Direkt eingesprochene Tasks

Die Klassifikation ist deterministisch und greift nur am Textanfang. Dadurch
wird die normale Aussage „Die Aufgabe war einfach“ nicht versehentlich zum Task.
Der Typ bleibt im Entwurf manuell änderbar.

Deutsche Präfixe:

- `Aufgabe`, `Task`, `Todo`, `To-do`
- `Zu erledigen`
- `Ich muss`, `Ich sollte`
- `Nicht vergessen`
- `Nächster Schritt`
- `Aktionspunkt`, `Action item`

Englische Präfixe:

- `Task`, `Todo`, `To-do`, `Action item`
- `I need to`, `I must`, `I should`
- `Remember to`, `Next step`

### Separates Traumtagebuch

Eine Traumaufnahme kann jederzeit über das Mond-Symbol gestartet werden. Der
Entwurf erhält `EntryKind.DREAM`; ein eigener Bereich „Träume“ zeigt ausschließlich
diese Einträge. Normale Sammlung und Taskliste schließen Träume aus. Die
Desktop-App besitzt ebenfalls einen separaten Traum-Tab.

### Text-only Capture

`AudioRecord` bleibt alleiniger Mikrofonbesitzer, aber PCM existiert nur im
Arbeitsspeicher, bis Parakeet es verarbeitet hat. Neue Einträge erhalten einen
leeren Legacy-Audiopfad. Der WAV-Writer und der WAV-basierte Diagnose-Endpunkt
sind entfernt.

## 3. Zielbild

Noice soll der schnellste private Weg vom gesprochenen Gedanken zu einem
brauchbaren Textobjekt sein. Die App darf den bewährten Parakeet-Text nicht
unbemerkt verändern. Automatische oder generative Funktionen erzeugen daher
Vorschläge oder getrennte abgeleitete Felder. Sie überschreiben niemals
`rawTranscript`.

Android bleibt Source of Truth. Die Desktop-App liest konsistente
Room-Snapshots über ADB/Tailscale, hält einen Offline-Cache und sendet explizite
Bearbeitungen über den geschützten Provider zurück.

## 4. Aktive verbleibende Features

### F1 – Verbesserte Titelvorschläge

**Nutzerfluss:** Nach dem Stoppen schlägt Noice einen kurzen Titel aus dem ersten
inhaltstragenden Satz vor. Ein manuell bearbeiteter Titel wird nie neu
überschrieben.

**Technik:** Die aktuelle Logik „Datum plus erste zwei Wörter“ wandert in einen
reinen `TitleSuggester`. Eine regelbasierte Version entfernt Task-Präfixe,
Füllwörter und Satzzeichen, begrenzt auf etwa 48 Zeichen und wird mit deutschen
und englischen Golden-Tests abgesichert. Ein LLM ist dafür nicht erforderlich.

**Aufwand/Speicher:** 1–2 Tage; unter 100 KB.  
**Akzeptanz:** Leere Texte behalten das Datum; Nutzertext bleibt stabil; Titel
funktionieren mit Umlauten und englischer Interpunktion.

### F2 – Aufnahmequalität live anzeigen

**Nutzerfluss:** Ein Pegel zeigt „zu leise“, „gut“ oder „übersteuert“, ohne den
Nutzer während normaler Sprache mit Dialogen zu unterbrechen.

**Technik:** `Recorder` berechnet RMS und Clipping-Anteil einmal pro PCM-Block und
liefert geglättete Werte in `CaptureState.Recording`. Die Anzeige nutzt
geräteunabhängige relative Schwellen und darf nicht an die interne
Pausenerkennung gekoppelt sein.

**Aufwand/Speicher:** 1–2 Tage; unter 50 KB; kein persistenter Speicher.  
**Risiken:** Geräteabhängige Mikrofonverstärkung und falsche Warnungen.  
**Akzeptanz:** UI-Updates höchstens zehnmal pro Sekunde; keine messbare
Beeinträchtigung der STT-Latenz; Übersteuerung wird in einem Testsignal erkannt.

### F3 – Füllwörter optional entfernen

**Nutzerfluss:** Im Entwurf öffnet „Füllwörter prüfen“ eine Vorschau. Erst die
Bestätigung übernimmt den bereinigten Text; Rückgängig stellt den vorherigen
Text wieder her.

**Technik:** Ein konservativer sprachabhängiger Cleaner bearbeitet ausschließlich
ganze Wortgrenzen. Deutsch startet mit `äh`, `ähm`; Englisch mit `uh`, `um`.
Mehrdeutige Wörter wie „also“, „so“, „like“ oder „halt“ werden nicht automatisch
entfernt.

**Aufwand/Speicher:** 2–3 Tage; unter 100 KB.  
**Akzeptanz:** Kein automatischer Aufruf beim Speichern; Rohtext bleibt identisch;
Interpunktion erzeugt keine doppelten Leerzeichen.

### F4 – Aufnahme pausieren

**Nutzerfluss:** Während einer Aufnahme wechseln Pause und Fortsetzen sichtbar
den Zustand. Pausenzeit zählt nicht zur angezeigten Sprechdauer und erzeugt
keinen Text.

**Technik:** `Recorder` erhält eine explizite Zustandsmaschine
`Idle/Recording/Paused/Stopping`. Beim Pausieren wird der aktuelle
Parakeet-Abschnitt abgeschlossen; beim Fortsetzen wird dieselbe Sitzung
weiterverwendet. Stop/Pause-Races werden seriell auf dem Capture-Thread
aufgelöst.

**Aufwand/Speicher:** 3–5 Tage; unter 100 KB; kein Audiospeicher.  
**Akzeptanz:** Zehn Pause-/Fortsetzen-Zyklen ohne Crash; Stop funktioniert aus
Pause; kein Wort wird doppelt übernommen.

### F5 – Desktop Mini-Overlay

**Nutzerfluss:** Ein kompaktes Always-on-top-Fenster zeigt die letzten Einträge,
Suche und Kopieren. Ein Doppelklick öffnet die gewählte Notiz direkt im
Hauptfenster. Eine redundante Textvorschau unter der Liste wird nicht gezeigt.
Das Overlay lässt sich aus dem Hauptfenster ein- und ausblenden.

**Technik:** Repository und Refresh-Thread bleiben gemeinsam; die UI wird in
`MainWindow` und dem unabhängigen Top-Level-`OverlayWindow` getrennt. Das
Overlay besitzt `Qt.WindowStaysOnTopHint` ohne transienten Parent und stellt
Flag, Geometrie und Sichtbarkeit nach einem Pin-Wechsel wieder her. Die
Aktivierung übergibt die exakte Entry-ID an das Hauptfenster.

**Aufwand/Speicher:** 3–5 Tage; 100–300 KB.  
**Akzeptanz:** Kein zweiter Synchronisationsprozess; Auswahl bleibt nach Refresh
stabil; Pin setzt das Above-Flag; Doppelklick zeigt die richtige Notiz im
Hauptfenster; Overlay funktioniert unter X11 und Wayland.

### F6 – Lokale semantische Suche

**Nutzerfluss:** Die normale Textsuche bleibt sofort verfügbar. Ein zusätzlicher
semantischer Rang findet sinngleiche Einträge und kennzeichnet solche Treffer.

**Technik:** EmbeddingGemma 300M läuft als getrennt installiertes
Q4-ONNX-Modell. Ein lokaler ONNX-Tokenizer erzeugt Gemma-kompatible Eingaben;
die ersten 256 MRL-Dimensionen werden erneut normalisiert. Room speichert
Entry-ID, Modell-ID, Quellhash, Änderungszeit und Vektorblob. Dadurch werden nur
neue oder geänderte Texte neu berechnet. Das Ranking kombiniert lexikalische
Treffer und Kosinusähnlichkeit; F14 nutzt dieselben semantischen Kandidaten.

**Aufwand/Speicher:** umgesetzt; Modell und Tokenizer rund 193 MB, rund 1 KB
pro indexiertem Eintrag.  
**Abhängigkeit:** Zuerst Backup und Room-Migrationsstandard.  
**Akzeptanz:** Funktioniert vollständig offline; fehlendes Modell fällt sauber
auf Textsuche zurück; DE/EN-Goldenset erreicht Recall@5 100 Prozent und Top-1
90 Prozent.

### F7 – Parakeet live beschleunigen

**Nutzerfluss:** Aufnahme startet schneller, Vorschautext erscheint früher und
der Stop schließt den letzten Abschnitt zügiger ab.

**Technik:** Zuerst werden Modellladezeit, Queue-Wartezeit, Decode-Zeit,
Real-Time-Factor, Peak-RAM und Temperatur nur in Debug-Builds gemessen. Danach
werden Recognizer-Lebensdauer, Threadzahl, Vorschauintervall und doppelte
Dekodierungen einzeln verändert. Jede Änderung läuft gegen dieselben Golden-Audios.

**Aufwand/Speicher:** 4–10 Tage; kein zusätzlicher Speicher bei
Laufzeitoptimierung; experimentelle Modellvarianten temporär 200–700 MB.  
**Akzeptanz:** Mindestens 20 Prozent geringere mediane Stop-Latenz ohne
Textregression; kein OOM nach zehn Aufnahmen; unveränderte Offline-Grenze.

### F8 – Offline-Zusammenfassungen

**Nutzerfluss:** „Zusammenfassen“ ist eine explizite Aktion. Das Ergebnis
erscheint in einem getrennten Feld und kann verworfen oder neu erzeugt werden.
Das Transkript bleibt unverändert.

**Technik:** Ein optional installierbares Textmodell läuft niemals parallel zu
Parakeet. Prompt und Modellversion werden am Ergebnis gespeichert. Ausgabe wird
auf Länge, Leertext und Zahlenkonsistenz geprüft; mögliche Tasks sind Vorschläge,
keine automatisch angelegten Aufgaben. Inhalt, Hashes und sämtliche Quellen
werden vor dem Commit validiert; eine cancellation-geschützte Room-Transaktion
mit anschließendem Read-back trennt erfolgreiche Generierung eindeutig von
erfolgreicher Speicherung. Währenddessen zeigt ein nicht blockierendes Banner
Funktion, Verarbeitungsphase und verstrichene Zeit.

**Aufwand/Speicher:** 8–15 Tage; Google schätzt für Gemma 4 E2B Text-only etwa
0,84 GB mobilen Basis-Inferenzspeicher, zuzüglich Runtime und kontextabhängigem
KV-Cache; Ergebnis 1–5 KB pro Eintrag. Die konkrete Artefaktgröße wird im
Geräte-Spike gemessen.  
**Abhängigkeit:** Gemma-Runtime-Spike, Backup und getrenntes Summary-Feld.  
**Akzeptanz:** Nutzer kann abbrechen; App überlebt Prozessneustart; keine
Änderung des Transkripts; 30 deutsche und englische Testnotizen werden manuell
gegen eine Qualitätsrubrik bewertet.

### F9 – Vollständige Offline-Datensicherung

**Nutzerfluss:** Export erzeugt ein versioniertes Backup aus Texten,
Einstellungen und optional installierten Wörterbüchern/Indizes. Restore zeigt
vorher Anzahl und Umfang und erfordert eine Bestätigung.

**Technik:** Ein Manifest enthält Formatversion, Appversion, Prüfsummen und
Dateiliste. Room wird per konsistentem Snapshot gesichert. Restore erfolgt in
Staging, prüft Pfade und Hashes und tauscht Daten erst nach vollständiger
Validierung. Modelle werden standardmäßig nicht dupliziert.

**Aufwand/Speicher:** 5–9 Tage; Archiv ungefähr so groß wie Textdaten und
Indizes; temporär bis zu zweimal diese Größe. Durch text-only sind Backups
typischerweise klein.  
**Akzeptanz:** Restore-Drill auf frischer Installation; beschädigte Archive
ändern keine Daten; Sonderzeichen und Traumtypen bleiben erhalten.

### F10 – Widget für Sofortaufnahme

**Nutzerfluss:** Ein Widget öffnet die reduzierte Capture-Ansicht für normale
oder Traumaufnahme. Die Aufnahme startet erst, wenn die Activity sichtbar ist.

**Technik:** Ein klassisches AppWidget oder Glance sendet eine explizite Intent
mit Zieltyp. Hintergrund-Mikrofonaufnahme wird bewusst vermieden, weil aktuelle
Android-Versionen dafür einen Foreground Service und eine dauerhafte
Systembenachrichtigung verlangen.

**Aufwand/Speicher:** 3–6 Tage; unter 1 MB.  
**Akzeptanz:** Funktioniert nach Prozesskill; erklärt fehlende
Mikrofonberechtigung; erzeugt keine Erinnerungs- oder Hintergrundbenachrichtigung.

### F11 – Wichtige Stellen antippen

**Nutzerfluss:** In der Detailansicht aktiviert „Markieren“ einen Modus, in dem
ein angetippter Satz oder eine Textauswahl als wichtig markiert wird. Android und
Desktop stellen diese Passage fett dar. Erneutes Antippen entfernt die
Markierung; Export nach Markdown verwendet `**Fettschrift**`.

**Technik:** Eine neue Tabelle `entry_mark` speichert Entry-ID, Start- und
Endoffset, Markentyp, ausgewählten Text und kurzen Kontextanker. Das Transkript
selbst erhält keine Markdown-Zeichen. Nach Bearbeitung versucht ein
deterministischer Reconciler, Marken über Text plus Kontext neu zu verankern;
mehrdeutige Marken werden als „Prüfen“ angezeigt statt geraten. Compose rendert
über `AnnotatedString`, PySide6 über `QTextCharFormat`.

**Aufwand/Speicher:** 5–8 Tage; unter 300 KB Code; 50–200 Bytes pro Markierung.  
**Risiken:** Offsets werden bei Bearbeitung ungültig; mehrfache identische Sätze
sind mehrdeutig.  
**Akzeptanz:** Original- und Rohtext bleiben bytegleich; Undo funktioniert;
Markdown- und Plaintext-Export behandeln Marken korrekt; Android und Desktop
zeigen dieselben Stellen.

### F12 – Gedankenlandkarte und Brainstorming-Modus

**Nutzerfluss:** „Brainstormen“ startet von einer oder mehreren ausgewählten
Notizen. Gemma 4 schlägt Fragen, Teilideen, Gegenargumente und nächste Schritte
als neue Knoten vor. Der Nutzer übernimmt oder verwirft jeden Vorschlag.
„Idee raffinieren“ erweitert nur einen ausgewählten Knoten und lässt den Rest
unberührt.

**Technik:** `workspace`, `idea_node` und `idea_edge` bilden einen versionierten
gerichteten Graphen mit Quellenverweisen. Gemma 4 E2B Text-only liefert streng
validiertes JSON; ungültige oder nicht zuordenbare Knoten werden verworfen.
Generierte Knoten sind visuell von Nutzertext getrennt. Android erhält ein
zoom- und verschiebbares Compose-Canvas, Desktop eine entsprechende
Graphics-View. Das Layout ist deterministisch speicherbar, damit beide Geräte
dieselbe Karte zeigen.

**Aufwand/Speicher:** 10–18 Tage; 1–3 MB Code/UI; 10–100 KB pro Workspace;
Gemma-Ressourcen gemäß Abschnitt 6.  
**Abhängigkeiten:** Backup, Gemma-Runtime, Sync-Payload-Versionierung.  
**Akzeptanz:** Kein Quelltext wird überschrieben; jede KI-Aussage ist als solche
markiert; Abbruch hinterlässt einen konsistenten Graphen; Export als Markdown-
Gliederung ist möglich.

### F13 – Notizen in Entscheidungsbäume verwandeln

**Nutzerfluss:** Aus ausgewählten Notizen erstellt Noice eine
Entscheidungsstruktur mit Frage, Optionen, Kriterien, möglichen Folgen, Risiken
und offenen Annahmen. Der Nutzer bestätigt jeden Ast und kann Kriterien
gewichten. Noice entscheidet nicht selbst.

**Technik:** Das Graphfundament von F12 wird mit typisierten Knoten und
Kantenregeln erweitert. Ein Schema-Validator fordert genau eine Wurzelfrage,
mindestens zwei Optionen und belegte Quellenverweise. Gemma darf fehlende
Annahmen als Fragen formulieren, aber keine Tatsachen ergänzen. Markdown-Export
erzeugt eine nachvollziehbare Entscheidungsakte.

**Aufwand/Speicher:** 6–11 Tage nach F12; unter 500 KB zusätzlicher Code;
5–50 KB pro Baum.  
**Risiken:** Scheinpräzision und verzerrte Optionen.  
**Akzeptanz:** Unbelegte Aussagen sind als Annahme markiert; Nutzer kann eine
Option ergänzen; kein automatisches Ranking ohne bestätigte Kriterien.

### F14 – Ähnliche Notizen bereinigen und verdichten

**Nutzerfluss:** Neben automatisch ermittelten ähnlichen Einträgen kann der
Nutzer im Editor gezielt verdichten. Der geöffnete Eintrag bleibt als
Ausgangsnotiz gesetzt; über eine durchsuchbare Liste kommen eine bis sieben
weitere Notizen oder Ideen hinzu. Typ, Vorschau, Datum, Auswahlzähler und
Obergrenze bleiben sichtbar, ausgewählte Quellen stehen zuerst. Erst danach
wird die Essenz erzeugt. Die Folgeaktionen „Zusammenführen“, „Archivieren“ und
„Behalten“ bleiben bestätigt; Standard ist immer „Behalten“. Vor jeder
Bestätigung ist die vollständige Quellansicht verfügbar.

**Technik:** F6 liefert Kandidatengruppen; alternativ übergibt die UI die exakt
gewählten, eindeutigen Quellen-IDs. ViewModel und Service validieren Anzahl,
Existenz, Archivstatus und nicht leeren Inhalt erneut. Gemma 4 erzeugt
ausschließlich eine separate Essenz samt Quellen-IDs. `derived_texts` hält
Provenienz und Modellversion; Cleanup-Snapshots bewahren die Ausgangsstände.
Zusammenführen ist eine Room-Transaktion, archiviert Quellen statt sie zu
löschen und erzeugt einen Undo-Datensatz. Die Essenz wird bei jeder beteiligten
Quellnotiz angezeigt.

**Aufwand/Speicher:** 8–14 Tage nach F6 und Gemma-Runtime; 0,5–2 KB
Provenienzdaten je Quelle; 1–10 KB je Essenz.  
**Risiken:** Verlorene Nuancen, falsche Ähnlichkeitsgruppen und zu aggressive
Verdichtung.  
**Akzeptanz:** Keine automatische Löschung; jede Aussage der Essenz ist zu
Quellen rückverfolgbar; ein Undo stellt Typ, Text und Status aller Quellen wieder
her.

### F15 – Lokale Kalenderintegration

**Nutzerfluss:** Ein Task bietet „Zum Kalender“. In Version 1 öffnet Noice den
Android-Systemdialog mit vorausgefülltem Titel und Text; der Nutzer wählt
Kalender und Zeit und bestätigt dort. Noice setzt keine Erinnerung. Eine spätere
Version kann nach gesonderter Berechtigung verbundene Termine in Noice anzeigen.

**Technik:** Der sichere MVP verwendet `Intent.ACTION_INSERT` mit
`CalendarContract.Events.CONTENT_URI` und benötigt keine breite
Kalenderberechtigung. Für bidirektionale Links verwendet Version 2
`CalendarContract`, `READ_CALENDAR` und optional `WRITE_CALENDAR`, speichert aber
nur Event-ID, Kalender-ID und letzten bekannten Änderungszeitpunkt. Direkte
Providerzugriffe laufen außerhalb des UI-Threads. Desktop zeigt den Linkstatus,
greift jedoch nicht selbst auf einen Cloud- oder PC-Kalender zu.

**Aufwand/Speicher:** MVP 2–4 Tage; bidirektional weitere 4–7 Tage; unter 1 MB
Code und unter 1 KB Linkdaten pro Task.  
**Datenschutz:** Noice besitzt weiterhin keine Internetberechtigung. Ein vom
Nutzer gewählter Systemkalender kann jedoch durch dessen Kalenderanbieter in die
Cloud synchronisiert werden; dies muss vor Bestätigung sichtbar erklärt werden.  
**Akzeptanz:** Ohne Kalender-App verständlicher Fehler; keine Erinnerung;
Abbrechen erzeugt keinen Link; Zeitzone und Sommerzeit bleiben korrekt.

**Technische Primärquellen:** Androids
[Calendar Provider](https://developer.android.com/identity/providers/calendar-provider)
und die API für
[CalendarContract.Events](https://developer.android.com/reference/android/provider/CalendarContract.Events).

## 5. Parkplatz und entfernte Features

### P1 – Eigene Wörterbücher

Nicht implementieren. Ein späterer Neustart braucht eine ausdrückliche
Produktentscheidung und einen Sherpa-/Parakeet-Spike für echtes Hotword-Biasing.

### P2 – Unsicher erkannte Wörter

Nicht implementieren. Der aktuelle Parakeet-Pfad liefert noch keine verlässlich
kalibrierten Wortkonfidenzen. Eine heuristische Warnung würde Vertrauen eher
verschlechtern.

### X1 – Audio und Text synchron abspielen

Entfernt. Das Feature widerspricht der verbindlichen text-only-Entscheidung und
wird nicht weiter geplant.

## 6. Eingelocktes lokales Textmodell

**Entscheidung D1:** Gemma 4 E2B Text-only ist der verbindliche erste Kandidat
für Noice-Funktionen mit generativer Textverarbeitung. Die Auswahl ist damit
eingelockt; ein Geräte-Spike validiert Integration und Ressourcen, nicht erneut
die Produktpräferenz. Modelle dürfen ausschließlich abgeleitete Inhalte wie
Zusammenfassungen, Brainstorming-Knoten, Entscheidungsbäume oder Essenzen
erzeugen. Sie dürfen nie automatisch das Parakeet-Transkript ersetzen.

| Modell | Stärke für Noice | Inferenzspeicher | Rolle |
|---|---|---:|---|
| **Gemma 4 E2B Text-only** | Offizielle Mobile-Variante, strukturierte Ausgabe, Reasoning und 128K Kontext | installiertes LiteRT-LM-Artefakt: 2.588.147.712 Bytes; Geräte-RSS bei Initialisierung beobachtet bis rund 2,3 GB | **Installierter Standard** |
| Qwen3 0.6B | Klein und schnell | grob 0,4–0,7 GB | Nur Notfall-Fallback; nie Transkriptkorrektur |
| Llama 3.2 1B Instruct | Großes Edge-Ökosystem | grob 0,7–1,0 GB | Vergleichsreferenz |
| SmolLM3 3B | Deutsch explizit unterstützt | grob 1,7–2,3 GB | Qualitätsreferenz |
| Phi-4-mini-instruct 3.8B | Starke Instruktionsbefolgung | grob 2,2–3,0 GB | Obere Qualitäts-/Ressourcenreferenz |

Primärquellen:

- Google führt Gemma 4 E2B für mobile Geräte:
  <https://ai.google.dev/gemma/docs/get_started>
- Google nennt für Gemma 4 E2B etwa 0,84 GB mobilen Text-only-Inferenzspeicher,
  2,9 GB für generisches Q4 und offizielle QAT-Mobile-Artefakte:
  <https://ai.google.dev/gemma/docs/core>
- Offizielle Qwen3-Modellkarte:
  <https://huggingface.co/Qwen/Qwen3-0.6B>
- Meta beschreibt Llama 3.2 1B und 3B ausdrücklich für lokale Edge-Aufgaben wie
  Zusammenfassung und Umschreiben:
  <https://ai.meta.com/blog/llama-3-2-connect-2024-vision-edge-mobile-devices/>
- Hugging Face beschreibt SmolLM3 als 3B-Modell mit Deutsch und
  `no_think`-Modus:
  <https://huggingface.co/blog/smollm3>
- Offizielle Microsoft-Modellkarte für Phi-4-mini-instruct:
  <https://huggingface.co/microsoft/Phi-4-mini-instruct>

### Geräte-Validierung

Das private LiteRT-LM-Artefakt ist installiert und per SHA-256 verifiziert.
F8-Zusammenfassung und F14-Schema liefen auf dem angeschlossenen Telefon
erfolgreich. F12/F13 werden weiterhin gegen strikte JSON-Schemas geprüft; die
Runtime darf eine ungültige Ausgabe genau einmal reparieren und speichert sie
andernfalls nicht. Abbruch und Fehler lassen Quelltext und Graphdaten
unverändert.

Der Spike nutzt 30 eingefrorene DE/EN-Notizen und misst:

1. Zusammenfassungstreue ohne erfundene Fakten;
2. Erhalt von Namen, Zahlen, Negationen und Wiederholungen;
3. JSON-/Formatbefolgung für Titel und Taskvorschläge;
4. Modellgröße, Ladezeit, Tokens pro Sekunde, Peak-RAM und Temperatur;
5. Abbruch, Prozessneustart und Koexistenz mit Parakeet.

Gemma 4 E2B wird freigegeben, wenn es mindestens 90 Prozent der
Fakten-/Zahlenschutzfälle besteht, die strukturierte Ausgabe stabil liefert und
auf dem Telefon ohne OOM oder kritische Thermik läuft. Schlägt der Runtime-Spike
technisch fehl, wird zuerst eine andere Gemma-4-E2B-Quantisierung geprüft.
Alternative Modellfamilien benötigen eine neue Entscheidung. Qwen3 bleibt wegen
der bereits beobachteten Textkürzung von jeder automatischen Korrektur
ausgeschlossen.

## 7. Datenmodell und Kompatibilität

Vor der nächsten persistenten Erweiterung wird eine Room-v3-Migration mit
Migrationstests eingeführt. Geplante getrennte Tabellen beziehungsweise Felder:

- `summary`, `summaryModel`, `summaryPromptVersion`;
- `embedding(entryId, modelVersion, vector, sourceUpdatedAt)`;
- `entry_mark(entryId, startOffset, endOffset, selectedText, context, kind)`;
- `workspace`, `idea_node` und `idea_edge` für Brainstorming und Entscheidungen;
- `derivation` für Essenzen, Quellenstände und rückgängig machbare Merges;
- `calendar_link(entryId, eventId, calendarId, lastKnownUpdatedAt)`;
- optionale lokale Feature-Flags und Modellinstallationsstatus.

`rawTranscript` bleibt unveränderlich. `transcript` ist nutzereditierbar.
`audioPath` bleibt vorerst als leeres Legacy-Feld erhalten, bis Android und
Desktop gemeinsam auf ein neues Austauschschema migriert sind.

Der Sync-Payload erhält vor neuen Feldern eine Versionsnummer. Unbekannte
Eintragstypen dürfen die Desktop-App nicht zum Absturz bringen.

## 8. Datenschutz und Ressourcenbudgets

- Keine `INTERNET`-Permission und kein Cloud-Fallback.
- Keine dauerhafte Speicherung von Mikrofon-PCM.
- Optionale KI-Modelle werden lokal installiert und getrennt löschbar.
- Parakeet und ein generatives Modell laufen nie gleichzeitig.
- Gemma-Ausgaben sind abgeleitete, löschbare Artefakte mit Quellenverweisen.
- Export und Backup schreiben nur an ein vom Nutzer ausgewähltes Ziel.
- Kalenderexport ist explizit; gewählte Systemkalender können unabhängig von
  Noice durch ihren Anbieter synchronisiert werden.
- Keine Transkripte, Träume oder Modellprompts in Logs.
- Zielwerte: Aufnahmebereit unter 1,5 Sekunden bei warmem Modell, partielle
  Vorschau unter 4 Sekunden, Stop-P95 unter 3 Sekunden, kein OOM.

## 9. Teststrategie

### Android

- Unit-Tests für Titel, Task-Präfixe, Cleaner, Exportformat und Mark-Reconciliation;
- Golden-Audios für Deutsch, Englisch, Namen, Murmeln, Stille und Hintergrundlärm;
- Zustandsmaschinentests für Pause/Stop/Prozesskill;
- Room-Migrationstests und Restore-Drill;
- Instrumentation für Traum-Capture, Dateiexport und Widget-Berechtigung;
- Schema-/Golden-Tests für Gemma-JSON, Graphen und reversible Essenz-Merges;
- Kalender-Intent-, Abbruch-, Zeitzonen- und Berechtigungstests;
- APK-Prüfung auf fehlende Internet-, Audio-FGS- und Reminder-Permissions.

### Desktop

- Repository-Tests für DREAM und beide Exportformate;
- Snapshot-Abwärtskompatibilität und unbekannte Typen;
- Overlay unter X11 und Wayland;
- identische Hervorhebungen, Graphen und Traumfilter wie auf Android;
- Offline-Queue und Tailscale-Synchronisation;
- Restore beziehungsweise Backup gegen eine frische App-Installation.

## 10. Umsetzungsreihenfolge

### Phase 0 – Text-only und Quick Wins

Enthält die in diesem Stand umgesetzten Punkte: Audio entfernen, Text/Markdown,
Task-Präfixe und separates Traumtagebuch. Exit: Builds und Tests grün, Gerät
installiert, keine WAV-Dateien nach neuer Aufnahme.

### Phase 1 – Aufnahmequalität

F1 Titel, F2 Pegel, F3 Füllwort-Vorschau. Exit: reine Unit-Tests plus
Geräteprüfung, keine automatische Textmutation.

### Phase 2 – Capture-Lifecycle

F7 Parakeet zuerst messen und optimieren, danach F4 Pause, anschließend F10
Widget. Diese drei Features berühren denselben Aufnahme-Lifecycle und werden
nicht parallel implementiert.

### Phase 3 – Zugriff und Sicherheit

F5 Desktop-Overlay, dann F9 Backup und F15 Kalender-MVP. Backup ist Voraussetzung
für spätere Room-Migrationen; der Kalender-MVP bleibt ein bestätigter
System-Intent ohne Reminder.

### Phase 4 – Lokale Intelligenz

F6 semantische Suche. Danach Gemma-4-E2B-Runtime-Spike und nur bei bestandener
Qualitäts-/Ressourcenprüfung F8 Zusammenfassungen.

### Phase 5 – Strukturierte Wissensarbeit

F11 Hervorhebungen als unabhängige Textgrundlage. Danach F12 Brainstorming und
Gedankenlandkarte. F13 Entscheidungsbäume baut auf demselben Graphmodell auf.
F14 Cleanup folgt zuletzt, weil es semantische Suche, Gemma, Provenienz und
sicheres Undo gemeinsam benötigt.

Parkplatzpunkte werden in keiner Phase eingeplant. Das entfernte Audiofeature
wird nicht wieder eingeführt, ohne die text-only-Produktentscheidung ausdrücklich
zu ändern.
