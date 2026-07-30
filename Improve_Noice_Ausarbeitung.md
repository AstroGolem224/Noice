# Ausarbeitung der priorisierten Noice-Ideen

Die Schätzungen beziehen sich auf den aktuellen Stand des App-Duos: native
Android-App mit Kotlin, Compose, Room und Parakeet sowie eine
PySide6-Desktop-App. Bereits vorhandene 640 MB für Parakeet sind in den
Speicherangaben nicht erneut enthalten.

Die Produktentscheidung vom 28. Juli 2026 ist text-only. Frühere Aussagen in
diesem Ideenkatalog zu gespeicherten Audiodateien sind damit überholt; maßgeblich
ist `docs/FEATURE_DESIGN.md`.

## Einfach zu implementieren

### 1. Intelligente Titelvorschläge

**Funktion:** Beim Öffnen des Entwurfs erzeugt Noice aus dem ersten vollständigen
Satz oder den wichtigsten Begriffen einen kurzen Titel. Der Vorschlag bleibt
editierbar und wird nur automatisch übernommen, wenn noch kein eigener Titel
existiert.

**Implementierungsaufwand:** Niedrig, etwa 0,5 bis 1,5 Entwicklungstage. Eine
regelbasierte Lösung kann Satzgrenzen, Stoppwörter und eine maximale Titellänge
nutzen. Dafür ist kein zusätzliches KI-Modell nötig.

**Speicherverbrauch:** Unter 100 KB zusätzlicher App-Code; pro Notiz keine
nennenswerte Mehrbelegung, da das Titelfeld bereits existiert.

**Benefit:** Die Inbox wird sofort übersichtlicher, ohne dass die schnelle
Spracherfassung durch manuelle Benennung ausgebremst wird.

### 2. Aufnahmequalität live anzeigen

**Funktion:** Während der Aufnahme zeigt ein dezenter Pegelindikator, ob die
Stimme zu leise, gut verständlich oder übersteuert ist. Optional erscheint ein
kurzer Hinweis wie „Näher ans Mikrofon“.

**Implementierungsaufwand:** Niedrig, etwa 0,5 bis 1 Entwicklungstag. Der
Livepfad berechnet bereits Energiepegel für die Pausenerkennung; diese Werte
können geglättet an die Compose-Oberfläche weitergereicht werden.

**Speicherverbrauch:** Unter 50 KB zusätzlicher App-Code und nur wenige Bytes
flüchtiger Arbeitsspeicher während der Aufnahme.

**Benefit:** Verhindert schlechte Aufnahmen bereits bei der Entstehung und
verbessert dadurch Transkriptqualität, ohne Parakeet selbst verändern zu müssen.

### 3. Notizen als Markdown exportieren

**Funktion:** Einzelne oder ausgewählte Notizen werden als übersichtliche
Markdown-Datei exportiert. Titel, Datum, Typ, Aufgabenstatus und Transkript
erscheinen in einer portablen, menschenlesbaren Struktur.

**Implementierungsaufwand:** Niedrig, etwa 1 bis 2 Entwicklungstage. Benötigt
einen Export-Formatter sowie Androids Dateiauswahl beziehungsweise Teilen-Dialog.
Die Desktop-App kann denselben Aufbau ebenfalls erzeugen.

**Speicherverbrauch:** Unter 100 KB zusätzlicher Code. Exportdateien benötigen
ungefähr die Größe der enthaltenen Texte, meistens 1 bis 20 KB je Notiz.

**Benefit:** Verhindert Datenbindung, erleichtert Archivierung und ermöglicht die
Weiterverarbeitung in Obsidian, Git, Editoren oder anderen Notizsystemen.

### 4. Füllwörter optional entfernen

**Funktion:** Im Entwurf kann eine klar gekennzeichnete Aktion häufige Füllwörter
wie „äh“, „ähm“ oder „sozusagen“ entfernen. Der Rohtext bleibt unverändert und
die Änderung kann rückgängig gemacht werden.

**Implementierungsaufwand:** Niedrig bis mittel, etwa 1 bis 2 Entwicklungstage.
Erforderlich sind sprachabhängige Wortlisten, sichere Wortgrenzen und eine
Vorschau, damit keine bedeutungstragenden Wörter versehentlich verschwinden.

**Speicherverbrauch:** Unter 100 KB für Regeln und Wortlisten. Es entsteht kein
relevanter dauerhafter Mehrverbrauch.

**Benefit:** Liefert auf Wunsch kompaktere, besser lesbare Notizen, ohne erneut
ein LLM einzuführen oder das gute Parakeet-Ergebnis automatisch zu überschreiben.

### 5. Aufnahmen vorübergehend pausieren

**Funktion:** Eine laufende Aufnahme kann pausiert und später in derselben Notiz
fortgesetzt werden. Während der Pause werden keine Mikrofonblöcke an Parakeet
übergeben; nach dem Fortsetzen läuft die gestaffelte Transkription weiter.

**Implementierungsaufwand:** Niedrig bis mittel, etwa 1 bis 2 Entwicklungstage.
Recorder, STT-Sitzung und UI benötigen einen zusätzlichen Pausenzustand. Die
Parakeet-Sitzung kann geöffnet bleiben oder kontrolliert segmentiert werden.

**Speicherverbrauch:** Unter 100 KB zusätzlicher Code und kein persistenter
Datenspeicher.

**Benefit:** Unterstützt reale Denkpausen und Unterbrechungen, ohne mehrere
Notizen erzeugen oder lange stille Passagen nachträglich entfernen zu müssen.

### 6. Aufgaben direkt einsprechen

**Funktion:** Formulierungen wie „Aufgabe: Steuerunterlagen suchen“ erzeugen
direkt einen Task statt eines Inbox-Eintrags. Eine sichtbare Bestätigung erlaubt
das sofortige Zurückstufen zur normalen Notiz.

**Implementierungsaufwand:** Niedrig bis mittel, etwa 1 bis 3 Entwicklungstage.
Eine deterministische Erkennung weniger deutscher und englischer Präfixe reicht
für eine erste Version; später können weitere lokale Befehle hinzukommen.

**Speicherverbrauch:** Unter 150 KB für Parser, Sprachregeln und Tests. Die
vorhandene Datenbankstruktur unterstützt Aufgaben bereits.

**Benefit:** Spart nach jeder Aufnahme einen Sortierschritt und macht Noice zu
einem schnelleren sprachgesteuerten Task-Eingang.

### 7. Desktop Mini-Overlay

**Funktion:** Ein kleines, immer verfügbares Desktop-Fenster zeigt die neuesten
Notizen und bietet Suche, Kopieren und Schnellbearbeitung. Es lässt sich per
Hotkey ein- und ausblenden und bleibt optional über anderen Fenstern.

**Implementierungsaufwand:** Niedrig bis mittel, etwa 2 bis 4 Entwicklungstage.
Die vorhandene PySide6-App kann ihre Repository- und Synchronisationslogik
wiederverwenden; neu sind hauptsächlich kompaktes Layout, Fensterverhalten und
Hotkey.

**Speicherverbrauch:** Rund 100 bis 300 KB zusätzlicher Python-Code und
UI-Ressourcen. Der bestehende lokale Cache wird wiederverwendet.

**Benefit:** Reduziert Kontextwechsel am PC und macht spontane Notizen beim
Arbeiten unmittelbar sichtbar und nutzbar.

### 8. Experimentelles Traumtagebuch-Profil

**Funktion:** Ein optionales Profil startet morgens direkt mit einer besonders
reduzierten Aufnahmeansicht und versieht Einträge automatisch mit dem Typ
„Traum“. Wiederkehrende Personen, Orte und Motive können als einfache Tags
markiert werden.

**Implementierungsaufwand:** Niedrig bis mittel, etwa 1 bis 3 Entwicklungstage.
Die Minimalversion benötigt ein Profil, einen neuen Notiztyp oder Tag und eine
passende Filteransicht.

**Speicherverbrauch:** Unter 150 KB zusätzlicher Code und wenige Bytes Metadaten
je Eintrag.

**Benefit:** Erschließt einen konkreten Anwendungsfall, bei dem Geschwindigkeit
direkt nach dem Aufwachen wichtiger ist als komplexe Organisation.

## Besonders wertvoll

### 1. Lokale semantische Suche

**Funktion:** Die Suche findet nicht nur identische Wörter, sondern auch inhaltlich
ähnliche Notizen. Eine Suche nach „Reisekosten“ kann beispielsweise Einträge über
„Hotelbelege“ und „Fahrtabrechnung“ anzeigen.

**Implementierungsaufwand:** Hoch, etwa 5 bis 10 Entwicklungstage. Benötigt ein
mehrsprachiges lokales Embedding-Modell, Indizierung bei Änderungen, eine
Vektorsuche und eine sinnvolle Kombination mit der bestehenden Textsuche.

**Speicherverbrauch:** Etwa 50 bis 200 MB für ein quantisiertes Embedding-Modell
sowie ungefähr 1 bis 5 KB Vektordaten pro Notiz.

**Benefit:** Der Nutzen des Notizarchivs steigt stark mit dessen Größe, weil
Gedanken auch ohne Erinnerung an ihre genaue Formulierung wiedergefunden werden.

### 2. Parakeet live beschleunigen

**Funktion:** Modellstart, Segmentverarbeitung und Vorschauen werden so optimiert,
dass Text früher erscheint und der Stoppvorgang schneller abgeschlossen ist.
Messwerte für Modellladen, Queue-Wartezeit und Dekodierung machen Fortschritte
reproduzierbar.

**Implementierungsaufwand:** Mittel bis hoch, etwa 4 bis 10 Entwicklungstage.
Mögliche Maßnahmen sind dauerhaftes Warmhalten, angepasste Threadzahl, bessere
Segmentgrößen, weniger doppelte Vorschauen und gegebenenfalls eine passendere
Parakeet-Quantisierung.

**Speicherverbrauch:** Bei reinen Laufzeitoptimierungen praktisch kein zusätzlicher
dauerhafter Speicher. Alternative Modellvarianten können testweise weitere
200 bis 700 MB belegen; der Arbeitsspeicherbedarf kann um 100 bis 500 MB steigen.

**Benefit:** Verbessert die zentrale Interaktion jeder Aufnahme und lässt die
lokale Verarbeitung näher an eine echte Streaming-Erfahrung rücken.

### 3. Eigene Wörterbücher

**Funktion:** Nutzer können Namen, Fachbegriffe, Abkürzungen und bevorzugte
Schreibweisen hinterlegen. Noice verwendet sie als Erkennungshilfe oder bietet
nach der Transkription ausschließlich passende, bestätigbare Ersetzungen an.

**Implementierungsaufwand:** Mittel, etwa 3 bis 6 Entwicklungstage. Neben einer
Verwaltungsoberfläche muss geprüft werden, welche Biasing- oder Hotword-Funktionen
die eingesetzte Sherpa-/Parakeet-Konfiguration zuverlässig unterstützt. Ein
sicherer Fallback ist eine wortgrenzenbasierte Vorschlagsliste.

**Speicherverbrauch:** Unter 500 KB zusätzlicher Code; typische Wörterbücher
benötigen nur 10 bis 200 KB.

**Benefit:** Verbessert die Genauigkeit dort, wo allgemeine Modelle regelmäßig
scheitern: Eigennamen, Projekte, Produkte und persönlicher Fachwortschatz.

### 4. Audio und Text synchron abspielen

**Status:** Durch die spätere text-only-Produktentscheidung entfernt.

**Funktion:** Beim Abspielen wird der aktuell gesprochene Textabschnitt
hervorgehoben. Ein Klick auf einen Satz springt zur passenden Audioposition;
umgekehrt folgt der Text der Wiedergabe.

**Implementierungsaufwand:** Mittel bis hoch, etwa 5 bis 9 Entwicklungstage. Der
Livepfad muss Segment-Zeitstempel persistieren, Room benötigt eine Migration und
Android- sowie Desktop-Player müssen dieselbe Zuordnung darstellen.

**Speicherverbrauch:** Ungefähr 1 bis 10 KB Zeitstempel-Metadaten pro
Aufnahmeminute sowie unter 1 MB zusätzlicher Code und UI-Ressourcen.

**Benefit:** Macht Fehlerkontrolle und gezieltes Nachhören wesentlich schneller
und verwandelt das Transkript in eine navigierbare Aufnahme.

### 5. Offline Zusammenfassungen erzeugen

**Funktion:** Auf Wunsch erstellt Noice eine kurze Zusammenfassung mit
Kernaussagen und möglichen Aufgaben. Das Originaltranskript bleibt unangetastet;
die Zusammenfassung ist ein getrenntes, löschbares Feld.

**Implementierungsaufwand:** Hoch, etwa 7 bis 14 Entwicklungstage. Für gute freie
Zusammenfassungen ist ein lokales Sprachmodell samt Android-Runtime, Prompting,
Abbruchlogik und Qualitätsprüfung nötig. Eine einfachere extraktive Variante
wäre schneller, aber deutlich weniger flexibel.

**Speicherverbrauch:** Etwa 400 MB bis 1,5 GB für ein kleines quantisiertes
Sprachmodell, zusätzlich 200 MB bis 1 GB Arbeitsspeicher während der Ausführung
und ungefähr 1 bis 5 KB Ergebnistext pro Notiz.

**Benefit:** Lange Gedankengänge werden schneller erfassbar und lassen sich
leichter in Entscheidungen oder konkrete nächste Schritte überführen.

### 6. Unsicher erkannte Wörter hervorheben

**Funktion:** Wörter oder Segmente mit geringer Erkennungssicherheit werden im
Entwurf dezent markiert. Ein Tipp spielt die passende Audiostelle ab oder bietet
naheliegende Alternativen, ohne den Text automatisch umzuschreiben.

**Implementierungsaufwand:** Hoch, etwa 6 bis 12 Entwicklungstage. Zuerst muss
geklärt werden, ob der aktuelle Parakeet-Pfad brauchbare Token-Scores liefert.
Danach sind Token-Wort-Zuordnung, Kalibrierung, Zeitstempel, Speicherung und UI
umzusetzen.

**Speicherverbrauch:** Etwa 1 bis 5 KB Konfidenz- und Zeitdaten pro
Aufnahmeminute; zusätzlicher Code voraussichtlich unter 1 MB.

**Benefit:** Konzentriert die manuelle Kontrolle auf tatsächlich problematische
Stellen und erhöht Vertrauen, ohne eine potenziell verschlechternde
Nachkorrektur einzuführen.

### 7. Vollständige Offline Datensicherung

**Funktion:** Noice exportiert Datenbank, Einstellungen und optionale
Zusatzindizes als versioniertes, optional verschlüsseltes Backup. Vor dem
Wiederherstellen wird Inhalt und Kompatibilität angezeigt.

**Implementierungsaufwand:** Mittel bis hoch, etwa 4 bis 8 Entwicklungstage.
Benötigt konsistente Room-Snapshots, ein manifestiertes Archivformat,
Integritätsprüfungen, Androids Dateiauswahl und einen getesteten Restore-Pfad.

**Speicherverbrauch:** Ein Backup benötigt ungefähr die Größe aller vorhandenen
Text- und Metadaten; während der Erstellung können temporär bis zu 100 Prozent
zusätzlicher Speicher erforderlich sein.

**Benefit:** Schützt die vollständig lokalen und damit sonst nur auf dem Gerät
vorhandenen Erinnerungen vor Defekt, Verlust, Fehlbedienung und App-Neuinstallation.

### 8. Widget für Sofortaufnahme

**Funktion:** Ein Startbildschirm-Widget beginnt mit einem Tipp eine neue
Aufnahme oder öffnet direkt die reduzierte Aufnahmeansicht. Es kann Sprache und
Zieltyp anzeigen, ohne die vollständige App-Navigation zu durchlaufen.

**Implementierungsaufwand:** Mittel, etwa 3 bis 6 Entwicklungstage. Benötigt
Glance oder ein klassisches AppWidget, einen sicheren Aufnahme-Einstieg,
Berechtigungsbehandlung und Tests für gesperrten Bildschirm sowie
Prozessneustarts.

**Speicherverbrauch:** Unter 1 MB zusätzlicher App-Code und Ressourcen; kein
relevanter dauerhafter Datenspeicher.

**Benefit:** Verkürzt den Weg von einer spontanen Idee zur laufenden Aufnahme
und stärkt damit den wichtigsten Vorteil von Noice: Gedanken festhalten, bevor
sie verschwinden.

## Zusätzlich markierte Ideen

### Wichtige Stellen antippen

**Funktion:** Nutzer markieren einen Satz oder Textabschnitt als wichtig. Noice
stellt ihn in Android und Desktop fett dar und exportiert ihn in Markdown mit
Fettschrift. Das eigentliche Transkript bleibt unverändert.

**Implementierungsaufwand:** Mittel, etwa 5 bis 8 Entwicklungstage. Benötigt
persistente Textmarken mit Start- und Endposition, eine Auswahlinteraktion in
Compose und PySide6, Offset-Anpassung bei Textbearbeitung sowie Undo.

**Speicherverbrauch:** Unter 300 KB zusätzlicher Code und typischerweise 50 bis
200 Bytes pro Markierung.

**Benefit:** Kernaussagen lassen sich beim Lesen sofort erfassen, ohne den
Wortlaut zu verändern oder eine zusätzliche Zusammenfassung zu erzeugen.

### Gedankenlandkarte und Brainstorming-Modus

**Funktion:** Aus einer ausgewählten Idee erzeugt Noice lokal offene Fragen,
Teilideen, Gegenargumente und nächste Schritte. Nutzer übernehmen, verwerfen und
bearbeiten Knoten in einer visuellen Gedankenlandkarte; „Idee raffinieren“
vertieft nur den gewählten Zweig.

**Implementierungsaufwand:** Hoch, etwa 10 bis 18 Entwicklungstage. Erforderlich
sind ein lokaler Gemma-4-E2B-Workflow, ein versioniertes Graph-Datenmodell,
strukturierte JSON-Ausgabe, ein interaktives Canvas und eine Desktop-Ansicht.

**Speicherverbrauch:** Gemma 4 E2B Text-only benötigt laut Google mobil ungefähr
0,84 GB Inferenzspeicher. Graphdaten belegen geschätzt 10 bis 100 KB pro
Brainstorming; Code und UI etwa 1 bis 3 MB.

**Benefit:** Noice wird vom passiven Notizspeicher zum aktiven Denkwerkzeug,
ohne Originalideen automatisch umzuschreiben.

### Notizen in Entscheidungsbäume verwandeln

**Funktion:** Aus ausgewählten Notizen entsteht ein prüfbarer Baum aus
Entscheidungsfrage, Optionen, Kriterien, Folgen, Risiken und offenen Annahmen.
Alle generierten Elemente bleiben Vorschläge und benötigen Bestätigung.

**Implementierungsaufwand:** Mittel bis hoch, etwa 6 bis 11 Entwicklungstage
nach Fertigstellung der Gedankenlandkarte. Graphmodell und Canvas werden
wiederverwendet; zusätzlich sind Entscheidungs-Schema, Validierung und
Exportdarstellung nötig.

**Speicherverbrauch:** Kein weiteres Modell neben Gemma 4 E2B; etwa 5 bis 50 KB
pro Entscheidungsbaum und unter 500 KB zusätzlicher Code.

**Benefit:** Verstreute Überlegungen werden vergleichbar, Annahmen sichtbar und
Entscheidungen später nachvollziehbar.

### Ähnliche Notizen bereinigen und verdichten

**Funktion:** Nutzer wählen einen Zeitraum oder Tag. Noice gruppiert lokal
ähnliche Notizen, bildet eine „Essenz“ und schlägt Zusammenführen, Archivieren
oder Beibehalten vor. Es wird niemals automatisch gelöscht; Quellen bleiben
verlinkt und der Vorgang ist rückgängig.

**Implementierungsaufwand:** Hoch, etwa 8 bis 14 Entwicklungstage. Benötigt
semantische Suche, Gemma 4 E2B für die Essenz, Merge-Vorschau, Provenienz,
Transaktionen und Undo. Tag-basierter Scope setzt ein noch einzuführendes
Tag-Datenmodell voraus.

**Speicherverbrauch:** Nutzt vorhandenes Embedding- und Gemma-Modell. Zusätzlich
ungefähr 0,5 bis 2 KB Provenienzdaten pro beteiligter Notiz und 1 bis 10 KB pro
Essenz.

**Benefit:** Hält große Notizbestände übersichtlich, ohne Historie oder
abweichende Details unbemerkt zu verlieren.

### Lokale Kalenderintegration

**Funktion:** Noice kann einen Task nach ausdrücklicher Bestätigung als
Kalendereintrag an Androids Kalenderanbieter übergeben und Einträge mit ihrem
Kalenderereignis verknüpfen. Noice legt keine Erinnerung an und liest Kalender
nur nach separater Freigabe.

**Implementierungsaufwand:** Mittel, etwa 4 bis 8 Entwicklungstage. Die sichere
MVP-Variante nutzt zunächst Androids Event-Intent ohne Kalenderberechtigung.
Bidirektionale Links und Agendaansicht benötigen später `CalendarContract`,
Laufzeitberechtigungen und Konfliktbehandlung.

**Speicherverbrauch:** Unter 1 MB zusätzlicher Code und weniger als 1 KB
Link-Metadaten pro verbundenem Eintrag. Kalenderdaten selbst liegen im
Systemanbieter.

**Benefit:** Aufgaben gelangen ohne Abtippen in den bestehenden Tagesablauf,
während Noice selbst offline und frei von Erinnerungsbenachrichtigungen bleibt.
