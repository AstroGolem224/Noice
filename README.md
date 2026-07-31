# Noice

Noice ist ein privates, local-first arbeitendes App-Duo für spontane Gedanken.
Die Android-App transkribiert Sprache nahezu live; Android und die native
Linux-Desktop-App verwalten den Text anschließend als Inbox-Eintrag, Notiz,
Task oder Traum.

## Verbindliche Produktentscheidungen

- Lokale Verarbeitung ist Standard; es gibt keinen automatischen Cloud-Fallback.
- Ausschließlich Parakeet TDT 0.6B v3 int8 übernimmt STT auf Deutsch und
  Englisch.
- Optional kann TitaNet Small lokale Sprachabschnitte anonymen
  Sprecher-Nummern zuordnen. Das Modell wird getrennt geladen und ist
  standardmäßig deaktiviert.
- PCM-Audio existiert nur während der Erkennung im Arbeitsspeicher. Noice
  speichert keine Audiodatei.
- Das Parakeet-Transkript wird nie automatisch korrigiert oder überschrieben.
- Einstellungen bündeln optionale lokale Modelle, verschlüsselte Cloud-AI-Keys
  und die Offline-Datensicherung. Cloud-Zugangsdaten erscheinen nicht in
  Notizen oder Notizdialogen.
- Gemma 4 E2B Text-only erzeugt getrennte, rückverfolgbare KI-Inhalte und ist
  der Standard für persistente Gespräche über eine Notiz.
- Optional können einzelne Gesprächsbeiträge nach einem ausdrücklichen
  „Cloud-AI“-Opt-in an OpenAI, Anthropic, NVIDIA Build oder OpenRouter gesendet
  werden. Anbieter, Modell und verschlüsselt gespeicherter API-Key sind
  konfigurierbar; Schlüssel gelangen nie in Noice-Backups.
- Noice erzeugt keine Erinnerungsbenachrichtigungen.
- Android bleibt die Datenquelle; die Desktop-App arbeitet mit lokalen
  Datenbank-Snapshots und expliziten Änderungen.

## Aktueller Funktionsumfang

- Gemeinsame, neueste-zuerst sortierte Datumssektionen in Android und Desktop,
  auch in gefilterten Ansichten. Heute ist zunächst geöffnet, ältere Tage sind
  eingeklappt; der Zustand bleibt während der Nutzung stabil.
- Kurze automatische Titel ohne Datum oder Uhrzeit und eine konservative
  Migration eindeutig alter Datumstitel.
- Nahezu-live Parakeet-Aufnahme mit Vorlaufpuffer, entkoppelter Dekodierung,
  Qualitätsanzeige, Pause/Fortsetzen und priorisiertem Abschluss beim Stoppen.
- Optionale, bestätigungspflichtige Füllwortbereinigung; Rohtext und
  Parakeet-Transkript bleiben unverändert.
- Inbox, Notizen, Tasks und Träume sowie offene/erledigte Tasks,
  gesprochene Task-Präfixe und eine eigene Traumaufnahme.
- Löschen mit Rückgängig-Fenster: Einträge werden erst nach zehn Sekunden
  endgültig entfernt, bis dahin holt sie eine Snackbar zurück.
- Anruf-robuste Aufnahme: Bei Verlust des Audio-Fokus pausiert die Aufnahme
  selbständig; das Display bleibt währenddessen aktiv.
- Android-Widget für normale oder Traum-Sofortaufnahme. Die Aufnahme beginnt
  erst in der sichtbaren App.
- Teilen-Einstieg für Klartext: Geteilter Text landet als vorbefüllter
  Inbox-Entwurf im bestehenden Entwurfsdialog.
- Quick-Settings-Kachel für die normale Aufnahme: Sie öffnet nur die
  sichtbare App, keine Hintergrundaufnahme.
- Lokale Vorlese-Funktion im Editor: Titel und Text werden mit installierten
  Offline-Stimmen vorgelesen, mit Abschnittsfortschritt und deutschen
  Fehlermeldungen bei fehlender Engine oder Stimme.
- Wichtige Textstellen mit robusten Textankern, Fettdarstellung in beiden Apps
  und Markdown-Export.
- Versionierte ZIP-Datensicherung mit Manifest, Prüfsummen, Validierung,
  Restore-Vorschau und Zusammenführen oder Ersetzen.
- Explizite Übergabe eines Tasks an den Systemkalender. Noice setzt dabei keine
  Erinnerung und benötigt keine Kalenderberechtigung.
- Gemma-gestützte Zusammenfassungen und kontextbezogene nächste Schritte als
  getrennte, dauerhaft gespeicherte abgeleitete Inhalte.
- Der Android-Editor zeigt gespeicherte KI-Inhalte und Gedankenstrukturen als
  eigene Karten und öffnet sie direkt in der Detail- beziehungsweise
  Workspace-Ansicht.
- Desktop Mini-Overlay, Suche, Typfilter, lokale Datumseinteilung, Export,
  Bearbeitung sowie Anzeige gespeicherter KI-Inhalte und Strukturen.

Brainstorming und Entscheidungsstrukturen besitzen validierte Gemma-Schemas,
Persistenz, reproduzierbare Karten auf Android und Desktop sowie einen
Workspace-Editor. Vorschläge lassen sich annehmen, verwerfen, bearbeiten und
additiv raffinieren; eigene Entscheidungsoptionen, Kriteriengewichte ohne
automatisches Ranking und gekennzeichnete Markdown-Exporte sind möglich.
Verdichtungen bieten bestätigtes Behalten, Zusammenführen oder Archivieren;
vollständige Snapshots machen die Aktion rückgängig, ohne Quellen zu löschen.
Im Editor kann eine Ausgangsnotiz außerdem gezielt mit bis zu sieben weiteren
Notizen oder Ideen verdichtet werden; Suche, Auswahlzähler und vollständige
Quellenprovenienz halten den Vorgang kontrollierbar.

Android und Desktop folgen der gemeinsamen visuellen Sprache **Hot Glass**:
warme dunkle Glasflächen, gelb-orange Signale, klare Aktionshierarchien und
barrierearme, skalierbare Bedienelemente. Die verbindlichen Regeln stehen im
[UI/UX Design Guide](docs/UI_UX_DESIGN_GUIDE.md).

Die Suche verwendet EmbeddingGemma 300M Q4 vollständig lokal. Neue oder
geänderte Einträge werden bei der nächsten Suche anhand ihres Quellhashes
inkrementell indexiert; 256-dimensionale MRL-Vektoren ergänzen die lexikalische
Rangfolge. Ohne vollständiges Modell bleibt der ehrliche lexikalische Fallback.

## Entwicklung und Modelle

Voraussetzungen: JDK 17+, Android SDK 35 und ein Android-Gerät oder Emulator mit
Mikrofon.

```bash
./scripts/fetch-ai-models.sh
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
./scripts/install-ai-models.sh
```

Die Skripte laden Modelle nur auf dem Entwicklungsrechner und installieren sie
anschließend in das private App-Verzeichnis:

- Parakeet TDT 0.6B v3 int8 für deutsche und englische Spracherkennung;
- `gemma-4-E2B-it.litertlm` für explizit angeforderte abgeleitete Inhalte.
- EmbeddingGemma 300M Q4 ONNX für lokale semantische Suche.

Das Gemma-Artefakt ist exakt **2.588.147.712 Bytes** groß und liegt auf dem
Gerät unter `files/models/gemma4/`. Es wird weder in das APK noch in
Datensicherungen aufgenommen. Die App selbst bleibt vollständig offline.
EmbeddingGemma benötigt zusätzlich rund 193 MB unter `files/models/semantic/`;
seine Vektoren werden im versionierten Offline-Backup berücksichtigt.

## Desktop-App

Die native PySide6-App unter [`desktop/`](desktop/) liest die neueste
Room-Datenbank über USB-ADB oder lokales ADB-over-WLAN/Tailscale. Sie hält einen
lokalen Snapshot, verändert keine KI-Quellen implizit und bleibt mit älteren
Datenbankschemas kompatibel.

```bash
./desktop/install.sh
```

Danach ist sie als **Noice** im Desktop-Anwendungsmenü verfügbar.

Siehe [docs/PRODUCT.md](docs/PRODUCT.md) für Produktumfang und Status,
[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) für technische Details und den
[UI/UX Design Guide](docs/UI_UX_DESIGN_GUIDE.md) für das gemeinsame
Oberflächensystem.
