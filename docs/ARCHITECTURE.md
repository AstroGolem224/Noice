# Architektur

## Systemgrenze

Noice besteht aus einer Android-App als Source of Truth und einer nativen
PySide6-Desktop-App. Beide Komponenten arbeiten lokal. Das Android-Manifest
fordert `RECORD_AUDIO` und `INTERNET` an. Netzwerkzugriffe erfolgen nur durch
eine explizite TitaNet-Installation oder ein einzelnes Cloud-AI-Opt-in; es gibt
keine Kalenderberechtigung und keinen Benachrichtigungsdienst.

Die Desktop-App übernimmt über ADB einen konsistenten Room-Snapshot in ihren
lokalen Cache. Lesen und Darstellung erfolgen aus diesem Snapshot; das
Parse-Ergebnis wird gekeyed auf Datei-MTime und -Größe zwischengespeichert.
Explizite Bearbeitungen werden über den mit der Debug-/DUMP-Berechtigung
geschützten `NoiceSyncProvider` an Android zurückgegeben. Schreibzugriffe
laufen über das `EntryRepository`, das Mark-Neuverankerung und Entry-Update
in einer Room-Transaktion bündelt; veraltete Änderungen werden als `stale`
abgewiesen. Zusätzlich fordert die Desktop-App vor dem Snapshot per
`checkpoint`-Methode einen WAL-Checkpoint an und vergleicht einen
`dbinfo`-Fingerabdruck; unveränderte Datenbestände werden nicht erneut
übertragen.

## Capture- und STT-Pipeline

`AudioRecord` ist der einzige Mikrofonbesitzer. 16-kHz-Mono-PCM wird:

1. durch den Pegelanalysator für RMS und Clipping bewertet;
2. an die Parakeet-Near-Real-Time-Sitzung weitergegeben;
3. nach der Verarbeitung aus dem Arbeitsspeicher verworfen.

Parakeet TDT 0.6B v3 int8 ist die einzige STT-Engine. Ein
sprachpausenbasierter Segmentierer, ein kleiner Vorlaufpuffer und ein eigener
Decoderpfad halten die Mikrofonaufnahme von der Inferenz getrennt. Zwischenstände
werden zusammengeführt; finale Segmente haben Vorrang. Stoppen schließt nur das
offene Segment und übernimmt das resultierende Live-Transkript unverändert in
den Entwurf. Es gibt keine Audiodatei, zweite Vollaufnahme-Transkription oder
LLM-Korrektur.

Pause und Fortsetzen werden als explizite Recorder-Zustände geführt. Beim
Pausieren wird das offene Segment abgeschlossen und pausiertes PCM verworfen.
Pausenzeit fließt nicht in die Sprechdauer ein; Stoppen funktioniert auch aus
dem Pausenzustand. Verliert die App den Audio-Fokus (etwa bei einem Anruf),
pausiert der Recorder selbständig und die UI zeigt den Pausenzustand; ein
Watchdog beendet die Aufnahme mit klarer Fehlermeldung, wenn das Mikrofon
dauerhaft keine Daten mehr liefert. Der Aufnahmebildschirm hält das Display
aktiv.

Das AppWidget startet eine explizite sichtbare Activity für eine normale oder
eine Traumaufnahme. Es nimmt niemals im Hintergrund auf und benötigt daher
weder Mikrofon-Foreground-Service noch dauerhafte Systembenachrichtigung.
Die Quick-Settings-Kachel folgt demselben Muster und öffnet nur die
Aufnahme-Activity. Geteilter Text (`ACTION_SEND`) landet als vorbefüllter
Inbox-Entwurf. Vorlesen erfolgt lokal über die System-TTS
(`NoiceSpeaker`, satzweise Utterances, Sprache aus dem Eintrag); Audio wird
weiterhin nicht gespeichert.

### Optionale Sprecherzuordnung mit TitaNet

TitaNet Small ist eine getrennte, standardmäßig deaktivierte
Speaker-Embedding-Pipeline und keine weitere STT-Engine. Das rund 40,3 MB große
ONNX-Modell wird erst nach einer expliziten Aktion in den Einstellungen geladen,
per Dateigröße und SHA-256 geprüft und im privaten App-Verzeichnis abgelegt.

Bei aktivierter Funktion hält `TitaNetSpeakerTracker` ausschließlich ein
rollierendes Zwei-Sekunden-PCM-Fenster im RAM. Ein Hintergrund-Worker erzeugt
höchstens einmal pro Sekunde ein Embedding; eine lokale
Cosinus-Ähnlichkeitsklassifikation vergibt anonyme Bezeichnungen wie
`Sprecher 1`. Das Parakeet-Ergebnis bleibt separat als `rawTranscript`
gespeichert. Nur die davon abgeleitete, beschriftete Darstellung wird als
bearbeitbares Transkript übernommen. Weder Roh-Audio noch Stimmprofile werden
persistiert.

## Textverarbeitung

`TitleSuggester` erzeugt aus dem ersten inhaltstragenden Satz einen kurzen
deutschen oder englischen Titel. Task-Präfixe, Füllwörter und Satzzeichen werden
regelbasiert behandelt; Datum und Uhrzeit sind kein Bestandteil neuer Titel.
Die Migration entfernt nur Präfixe, die eindeutig dem alten Format
`YYYY-MM-DD HH:mm` und dessen damaligem Generator entsprechen. Manuelle Titel
bleiben unangetastet.

Die optionale Füllwortbereinigung ist eine Entwurfsaktion mit Vorschau,
Bestätigung und Rückgängig. Sie entfernt nur konservativ definierte ganze
Wörter. `rawTranscript` bleibt dabei unverändert.

Wichtige Textstellen werden separat in `entry_marks` gespeichert. Start- und
Endoffset, ausgewählter Text und Kontextanker erlauben eine deterministische
Neuverankerung nach Bearbeitungen. Mehrdeutige oder verwaiste Markierungen
werden als solche geführt und nicht geraten. Plaintext bleibt unverändert;
Markdown-Export setzt ausschließlich gültige Bereiche fett.

## Chronologische Darstellung

Android und Desktop gruppieren alle Eintragsarten anhand des lokalen
`createdAt`-Datums. Datumsgruppen und Einträge sind jeweils neueste-zuerst
sortiert. Der aktuelle Tag ist initial offen, ältere Tage sind initial
eingeklappt. Der UI-Zustand wird pro laufender Nutzung gehalten und bleibt auch
bei Suche und Typfiltern wirksam.

## Oberflächensystem

Android und Desktop folgen dem Designsystem **Hot Glass**. Warme dunkle,
transluzente Flächen kennzeichnen App-Bar, Navigation und Funktionsgruppen;
Sonnengelb markiert primäre Aktionen, Orange Prozesse und Coral abgeleitete
Inhalte. Lange Textflächen werden nicht durch Unschärfe geschwächt. Die
Compose-Oberfläche verwendet ein festes Noice-Farbschema ohne Dynamic Color,
skalierbare Typografie, ein 4-dp-Abstandsraster und mindestens 48 × 48 dp große
semantische Interaktionsziele. Ab API 31 nutzt der dekorative Hintergrund den
nativen Blurpfad; ältere Geräte erhalten den deckenderen Gradient-/Noise-
Fallback. Lokale KI ist im Editor als eigene Funktionsgruppe hierarchisiert;
die mehrstufige Verdichtung besitzt einen getrennten Quellenauswahl-Dialog
statt eines gleichrangigen Schnellbuttons.

## Persistenz und Migrationen

Vor jeder anstehenden Migration legt die App automatisch einen internen Dump
der Datenbank (inklusive WAL/SHM) unter `files/pre-migration/` ab; nur die
neuesten Dumps bleiben erhalten. Ein Migrationsketten-Test zieht eine
v1-Datenbank probehalber bis v5 hoch.

Room-Schema 7 enthält zusätzlich `capture_drafts` für flüchtige
Aufnahme-Entwürfe gegen Prozess-Tod (segmentweise persistiert, beim Start
direkt als Entwurf restauriert) und `entry_revisions` für bis zu zehn
vorherige Stände manueller lokaler Edits mit Wort-Diff-Ansicht im Editor.
Beide Tabellen sind bewusst nicht Teil des Backups.

Room-Schema 4 enthält:

- `entries` für Originaleinträge, bearbeiteten Text, unveränderten Rohtext,
  Sprache, Typ, Status und Zeitstempel;
- `derived_texts` für Zusammenfassungen und Essenzen samt Quell-, Modell-,
  Runtime- und Prompt-Provenienz;
- `entry_marks` für wichtige Textstellen;
- `workspaces`, `idea_nodes` und `idea_edges` für Brainstorming- und
  Entscheidungsstrukturen;
- `entry_embeddings` für versionierte, textgebundene Embeddings;
- `criterion_weights` für reine Nutzergewichte ohne Rankinglogik;
- `cleanup_actions` und `cleanup_source_snapshots` für bestätigte,
  verlustfreie F14-Aktionen und vollständiges Undo.

Der Legacy-Wert `audioPath` bleibt aus Kompatibilitätsgründen vorhanden, ist
aber leer. Frühere private Audioartefakte werden beim Start des text-only Builds
entfernt. Migration 1→2 ergänzt Rohtranskript und Verarbeitungsmodell; Migration
2→3 ergänzt die Feature-Tabellen. Migration 3→4 ergänzt ausschließlich
Archivstatus, Kriteriengewichte und Cleanup-Snapshots. Die geprüfte
Gerätemigration behielt alle 17 Einträge.

## Lokale KI und Modell-Lifecycle

Gemma 4 E2B Text-only wird über LiteRT-LM ausschließlich nach einer expliziten
Nutzeraktion geladen. Gemma und Parakeet sollen nicht gleichzeitig inferieren.
Das Modell liegt privat unter
`files/models/gemma4/gemma-4-E2B-it.litertlm`, ist exakt
**2.588.147.712 Bytes** groß und wird nicht in APK oder Backups dupliziert.
Nach einer erfolgreichen Generierung bleibt die initialisierte Engine
mindestens 120 Sekunden auf einem eigenen seriellen Runtime-Thread warm.
Jede weitere Generierung innerhalb dieses Fensters verschiebt das Entladen;
beim Beenden des ViewModels oder nach einem Laufzeitfehler wird die Engine
explizit geschlossen.

Prompts verlangen streng strukturiertes JSON. Parser und Schema-Validatoren
prüfen Typen, Quellenbezüge und featurebezogene Invarianten; eine ungültige
Ausgabe darf einmal mit konkretem Validierungsfeedback repariert werden.
Generierte Ergebnisse werden ausschließlich als getrennte Artefakte
gespeichert. Das Parakeet-Transkript und `rawTranscript` werden nie ersetzt.
Nach erfolgreicher Generierung validiert `RoomDerivedTextStore` Inhalt, Hashes
und alle Quellen, schreibt das Artefakt in einer kurzen
cancellation-geschützten Room-Transaktion und bestätigt den Commit durch
Read-back. Erst danach meldet die UI „dauerhaft lokal gespeichert“. Der
nicht blockierende Laufstatus zeigt Funktion, Phase und monotone Laufzeit;
gleichzeitige Gemma-Läufe werden verhindert. Mehrquellige Artefakte werden
Android und Desktop bei allen referenzierten Quellen zugeordnet.

### Notizgespräch und optionale Cloud-AI

`note_chat_messages` speichert jede erfolgreiche Nutzer-/Assistentenrunde mit
Notiz-Fremdschlüssel, Backend, Anbieter, Modell und Zeitstempel. Eine
Room-v5-Migration legt die Tabelle an; Backup-Format v3 exportiert den
Gesprächsverlauf nach strikter Validierung. API-Schlüssel gehören ausdrücklich
nicht zu diesem Payload.

Lokale Runden bauen aus der unveränderten Notiz und einem begrenzten
Gesprächsfenster einen Gemma-Prompt. Cloud-Runden verwenden feste
HTTPS-Endpunkte: OpenAI Responses, Anthropic Messages sowie die
OpenAI-kompatiblen Chat-Completions von NVIDIA Build und OpenRouter. Der
Cloud-Pfad existiert nur nach einem pro Frage gesetzten UI-Haken. Das Modell ist
je Anbieter editierbar, sodass Modellwechsel keine App-Migration verlangen.

`CloudAiSettingsStore` verschlüsselt Schlüssel mit einem nicht exportierbaren
AES-GCM-Schlüssel aus Android Keystore. Klartext wird nur unmittelbar für den
gewählten HTTPS-Aufruf gehalten, nicht protokolliert und nicht in Room,
DataStore, Sync-Payload oder Backup geschrieben. Die App erlaubt weiterhin
keinen Klartextverkehr.

Aktueller Stand:

- F8 speichert Zusammenfassungen und kontextbezogene nächste Schritte mit
  vollständiger Provenienz. Vorschläge dürfen fehlende Details nur als
  Rückfragen formulieren und verändern die Quellnotiz nicht.
- F12 persistiert Brainstorming-Workspaces, Knoten und Kanten und zeigt sie in
  Android und Desktop als Gliederung. Im Android-Editor sind zugehörige
  KI-Artefakte und Workspaces als getrennte, direkt öffnende Karten sichtbar.
  Android kann Vorschläge annehmen,
  verwerfen und bearbeiten sowie den gekennzeichneten Workspace als Markdown
  exportieren. Knotenverfeinerung fügt transaktional ausschließlich neue,
  kollisionsgeschützte Knoten und Kanten hinzu. Beide Apps besitzen eine
  deterministische, zoom- und verschiebbare Kartenansicht.
- F13 persistiert validierte Entscheidungsstrukturen und exportierbare
  Gliederungen. Knoten sind bearbeitbar, neue Nutzeroptionen und persistente
  Kriteriengewichte von 0 bis 100 sind möglich; Gewichte lösen kein Ranking aus.
- F14 kann aus hybrid semantisch gefundenen Kandidaten oder aus einer manuellen
  Auswahl eine separate, quellengebundene Essenz mit vollständiger Quellansicht
  erzeugen. Bei der manuellen Variante bleibt der geöffnete Eintrag die feste
  Basis; bis zu sieben weitere, nicht archivierte und nicht leere Einträge
  werden gesucht und explizit gewählt. Die exakt gewählten IDs werden validiert
  und in ihrer Auswahlreihenfolge an Gemma übergeben. Behalten,
  Zusammenführen und Archivieren sind bestätigte Transaktionen. Quellen werden
  nie gelöscht; Undo restauriert ihren vollständigen vorherigen Zustand. Die
  automatische Kandidatenbildung fällt bei fehlendem Embedding-Modell
  konservativ auf lexikalische Suche zurück.

## Suche

`LocalSemanticSearch` verwendet EmbeddingGemma 300M als Q4-ONNX-Modell. Ein
separater ONNX-Runtime-Extensions-Graph tokenisiert Gemma-kompatibel mit BOS/EOS.
Dokumente erhalten den offiziellen Retrieval-Präfix; Abfragen den
`task: search result | query:`-Präfix. Die ersten 256 Dimensionen werden gemäß
MRL gekürzt und erneut normalisiert.

Quellhash, Modell-ID, Dimension und `updatedAt` entscheiden über
Wiederverwendung oder inkrementelle Neuberechnung. Neue und geänderte
Einträge werden bereits beim Speichern im Hintergrund indexiert; die Suche
indexiert verbleibende Restbestände weiterhin inkrementell bei der nächsten
Anfrage. Der Index belegt rund 1 KB
pro Eintrag. Ein DE/EN-Goldenset erreichte Recall@5 von 100 Prozent und Top-1
von 90 Prozent; der echte Gerätesmoke indexierte alle 17 Einträge. Fehlen
Modellteile, bleibt die Suche lexikalisch und behauptet keine semantische
Rangfolge.

Parakeet und EmbeddingGemma teilen ONNX Runtime 1.27 über dessen stabile C-API.
Die Initialisierung beider Modelle wurde in einem gemeinsamen Gerätesmoke
getestet.

## Backup und Export

Ein vollständiges Backup ist ein versioniertes ZIP mit Manifest, Dateiliste,
Datensatzzahlen und SHA-256-Prüfsummen. Es umfasst Einträge, abgeleitete Texte,
Markierungen, Workspaces, Graphen, Gewichte, Cleanup-/Undo-Daten und vorhandene
Embeddings, aber keine Modelle, privaten Pfade oder Audiodaten. Format v2
importiert weiterhin v1-Sicherungen. Der Import validiert Größe, Pfade, Hashes,
Referenzen und Format vollständig, zeigt eine Vorschau und führt erst nach
Bestätigung Zusammenführen oder Ersetzen aus.

Einzelexporte verwenden auf Android das Storage Access Framework und auf dem
Desktop einen nativen Dateidialog. Markdown kann wichtige Stellen darstellen;
Plaintext enthält den unveränderten Text.

## Kalendergrenze

„Zum Kalender“ erstellt einen lokalen `ACTION_INSERT`-Intent für
`CalendarContract.Events`. Die gewählte Kalender-App übernimmt Zeit,
Kalenderwahl und Bestätigung. Noice liest oder schreibt keinen Kalenderprovider,
setzt keine Erinnerung und speichert keinen Cloud-Link. Der Dialog weist darauf
hin, dass der vom Nutzer gewählte Kalender unabhängig von Noice synchronisieren
kann.
