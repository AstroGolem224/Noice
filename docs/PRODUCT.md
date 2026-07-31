# Noice Produktbrief

## Versprechen

Einen Gedanken in Sekunden festhalten: Noice transkribiert Sprache nahezu live
auf dem Gerät und macht daraus einen privaten, editierbaren Inbox-Eintrag, eine
Notiz, einen Task oder einen Traum. Android und Desktop zeigen dieselben lokalen
Textdaten. Noice benötigt keinen Cloud-Dienst; einzelne Notizgespräche können
optional und ausdrücklich an einen selbst konfigurierten Anbieter gehen.

## Nicht verhandelbare Leitplanken

- lokale Verarbeitung als Standard ohne automatischen Cloud-Fallback;
- ausschließlich Parakeet für deutsche und englische STT;
- optionale, vollständig lokale Sprecherzuordnung mit TitaNet Small;
- keine dauerhafte Audiospeicherung oder Audiowiedergabe;
- keine automatische Veränderung des Parakeet-Transkripts;
- TitaNet ist standardmäßig aus, lädt sein Modell nur auf Nutzeraktion und
  speichert weder Audio noch Stimmprofile;
- Gemma 4 E2B Text-only nur für getrennte, abgeleitete KI-Inhalte;
- keine Erinnerungsbenachrichtigungen;
- bestehende Einträge und manuelle Titel bleiben bei Migrationen erhalten.

## Umgesetzter Produktumfang

### Erfassen und organisieren

- Live-/Near-Live-Aufnahme mit Parakeet, Qualitätsanzeige und Pause/Fortsetzen
- normale und dedizierte Traumaufnahme aus App und Widget
- Share-Target für Klartext: Geteilter Text landet als Inbox-Entwurf im
  bestehenden Entwurfsdialog
- Quick-Settings-Kachel startet die sichtbare normale Aufnahme (kein
  Hintergrund-Mikrofon)
- Inbox, Notizen, offene/erledigte Tasks und separates Traumtagebuch
- deterministische deutsche und englische Task-Präfixe
- editierbarer Titel und Text neben dem unveränderten Rohtranskript
- optionale Füllwortvorschau mit Bestätigung und Rückgängig
- kurze automatische Titel ohne Datum oder Uhrzeit

### Wiederfinden und darstellen

- einklappbare lokale Datumssektionen in Android und Desktop
- neueste Tage und Einträge zuerst; heute initial geöffnet
- stabiler Einklappzustand während Suche und Filterung
- gemeinsame Hot-Glass-Designsprache mit warmem Anthrazit, fest definierter
  Gelb–Orange–Coral-Palette, klarer KI-Aktionshierarchie, skalierbarer
  Typografie und mindestens 48 dp großen Interaktionszielen
- lokale Textsuche und Typfilter
- wichtige Textstellen in Android und Desktop
- lokale Vorlese-Funktion im Android-Editor (Titel und Text, installierte
  Offline-Stimmen, Abschnittsfortschritt; Desktop bewusst ohne TTS)
- Markdown- und Plaintext-Export
- Desktop-Hauptfenster und unabhängiges Always-on-top Mini-Overlay mit
  Doppelklick-Navigation zur gewählten Notiz

### Sichern und weitergeben

- vollständiges, versioniertes Offline-Backup mit Prüfsummen und Restore-Vorschau
- wahlweises Zusammenführen oder Ersetzen validierter Sicherungen
- explizite Übergabe eines Tasks an den Systemkalender ohne von Noice gesetzte
  Erinnerung oder Kalenderberechtigung

### Lokale KI

- Gemma-4-Zusammenfassung als getrenntes Artefakt mit Quellen- und
  Modellprovenienz
- kontextbezogene Rückfragen, Checklisten und nächste Schritte als getrennte,
  lokal gespeicherte Vorschlagsartefakte; allgemeines Modellwissen darf
  proaktiv einfließen und wird auf der Karte transparent ausgewiesen
- interne Notiz- und Quellen-UUIDs bleiben reine Metadaten und werden nicht in
  sichtbaren KI-Texten oder Exporten dargestellt
- persistierte Brainstorming- und Entscheidungsstrukturen mit validierter,
  quellengebundener Ausgabe
- quellengebundene Essenz aus manuell gestarteter Verdichtung; eine feste
  Ausgangsnotiz kann gezielt mit bis zu sieben gesuchten Notizen oder Ideen
  kombiniert werden
- Anzeige der abgeleiteten Texte und Strukturen auf Android und Desktop; im
  mobilen Eintragseditor sind sie als eigene, direkt öffnende Karten gruppiert
- nicht blockierender Gemma-Laufstatus mit Phase, verstrichener Zeit und Abbruch
- mindestens 120 Sekunden warme Gemma-Engine nach erfolgreicher Generierung
- persistentes Gespräch über eine Notiz; Gemma bleibt Standard
- optionale Cloud-AI pro Gesprächsbeitrag mit sichtbarem Opt-in, Anbieter- und
  Modellwahl für OpenAI, Anthropic, NVIDIA Build und OpenRouter
- bestätigte lokale Speicherung; mehrquellige Essenzen erscheinen bei jeder
  beteiligten Quellnotiz

Gemma verändert weder den bearbeiteten Quelltext noch `rawTranscript`. Das
private Gemma-Modell ist **2.588.147.712 Bytes** groß und wird nicht mit dem APK
oder einem Datenbackup verteilt.

Cloud-AI wird nie automatisch aktiviert. Vor dem Senden zeigt die Oberfläche,
dass Notiztext, Frage und bisheriger Gesprächsverlauf an den gewählten Anbieter
übertragen werden. API-Schlüssel liegen AES-GCM-verschlüsselt im Android-
Keystore-gebundenen Speicher und werden weder in Room noch in Sicherungen
geschrieben.

API-Key, Anbieter und Modell werden ausschließlich im zentralen
Einstellungen-Screen verwaltet. Im Notizgespräch gibt es nur das
nachrichtenbezogene Cloud-Opt-in und einen Verweis zu den Einstellungen.

## Feature-Status

| Feature | Stand |
|---|---|
| F0 – Datumssektionen und Titelmigration | Umgesetzt auf Android und Desktop |
| F1 – Verbesserte Titelvorschläge | Umgesetzt |
| F2 – Aufnahmequalität anzeigen | Umgesetzt |
| F3 – Optionale Füllwortbereinigung | Umgesetzt |
| F4 – Aufnahme pausieren | Umgesetzt |
| F5 – Desktop Mini-Overlay | Umgesetzt |
| F6 – Lokale semantische Suche | Umgesetzt mit EmbeddingGemma Q4, inkrementellem Index und lexikalischem Fallback |
| F7 – Parakeet beschleunigen | Aufnahme-/Decode-Pipeline optimiert |
| F8 – Zusammenfassungen | Umgesetzt als getrennte Gemma-Artefakte |
| F9 – Offline-Datensicherung | Umgesetzt |
| F10 – Widget für Sofortaufnahme | Umgesetzt |
| F11 – Wichtige Stellen markieren | Umgesetzt auf Android und Desktop |
| F12 – Gedankenlandkarte | Umgesetzt auf Android und Desktop |
| F13 – Entscheidungsbäume | Umgesetzt mit editierbaren Ästen, eigenen Optionen und Gewichten ohne Auto-Ranking |
| F14 – Bereinigen und verdichten | Umgesetzt mit manueller Mehrfachauswahl, semantischer Kandidatenbildung, Provenienz, Quellansicht, Bestätigung, Archivierung und vollständigem Undo |
| F15 – Lokale Kalenderintegration | Sicherer MVP über Systemdialog umgesetzt |
| F16 – Notizgespräch und optionale Cloud-AI | Umgesetzt mit lokalem Standard, vier Cloud-Anbietern, Modellwahl, verschlüsselten Schlüsseln und gespeichertem Verlauf |
| F17 – Share-Target und Quick-Settings-Kachel | Umgesetzt: Geteilter Klartext wird Inbox-Entwurf; die Kachel öffnet die sichtbare Aufnahme |
| F18 – Lokale Vorlese-Funktion | Umgesetzt auf Android über die System-TTS mit Offline-Stimmen; Desktop bewusst ohne TTS |

F12 und F13 sind editierbare, räumlich darstellbare Workspaces. F14 löscht
Quellen nie und verändert ihren Archivstatus ausschließlich nach Bestätigung;
Undo stellt alle gespeicherten Quellfelder transaktional wieder her.
EmbeddingGemma liefert semantische Kandidaten; fehlt das Modell, greift ein
klar gekennzeichneter lexikalischer Fallback.

## Explizit ausgeschlossen oder geparkt

- Accounts, Cloud-Synchronisation sowie Netzwerk- oder Cloud-STT
- Erinnerungsbenachrichtigungen
- automatische Sprachwahl
- persistentes Audio, Audiowiedergabe und Vollaufnahme-Nachtranskription
- automatische LLM-Korrektur des STT-Texts
- eigene Aussprachewörterbücher
- heuristisch als unsicher markierte Wörter ohne kalibrierte Konfidenzen

## Erfolgskriterien

- Aufnahme startet nach einer sichtbaren, berechtigungsbewussten Nutzeraktion.
- Stoppen übernimmt den abgeschlossenen Parakeet-Text und hinterlässt kein Audio.
- Eine Pause erzeugt weder Text noch zusätzliche Sprechdauer.
- Alle Eintragsarten bleiben auffindbar, editierbar und typänderbar.
- Generative Ergebnisse sind optional, getrennt, löschbar und auf Quellen
  zurückführbar.
- Backup-Validierungsfehler verändern keine vorhandenen Daten.
- Noice nutzt das Netzwerk nur nach expliziter Aktion für TitaNet-Download oder
  Cloud-AI und setzt keine Erinnerung.
