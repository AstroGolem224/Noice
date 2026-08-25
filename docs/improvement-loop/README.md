# Noice-Verbesserungsloop (Noice_v2)

Dieses Verzeichnis dokumentiert den automatisierten Verbesserungsloop, der auf
den Stand von `github.com/AstroGolem224/Noice` angewendet wurde. Das Ergebnis
aller Iterationen liegt in diesem Repository (Noice_v2).

## Loop-Methodik

Jede Iteration durchläuft fest dieselben fünf Phasen:

1. **Analyse** – Ein Codebereich wird systematisch durchgesehen
   (Lesen, statische Prüfung, Testabdeckung, Konsistenz mit den
   Produktdokumenten). Funde werden mit Datei- und Zeilenangaben festgehalten.
2. **Plan** – Aus den Funden wird eine kleine, überprüfbare Auswahl getroffen
   und als Plan mit Ziel, betroffenen Dateien, Vorgehen und Abnahmekriterien
   schriftlich festgehalten (`iteration-NN-plan.md`).
3. **Implementierung** – Der Plan wird umgesetzt. Produktentscheidungen aus
   `README.md` und `docs/PRODUCT.md` sind dabei verbindlich und werden nicht
   angetastet (z. B. keine Audiospeicherung, kein automatischer Cloud-Fallback,
   Parakeet-Transkript wird nie überschrieben).
4. **Verifikation** – `./gradlew testDebugUnitTest` (und bei Bedarf
   `assembleDebug`, detekt, Python-Tests der Desktop-App) müssen grün sein.
5. **Dokumentation** – Ergebnis, geänderte Dateien, Verifikationsausgaben und
   offene Restpunkte werden in `iteration-NN-ergebnis.md` festgehalten.

Der Loop beginnt danach von vorn: Die nächste Analyse baut auf dem
verbesserten Stand auf.

## Iterationsübersicht

| # | Fokus | Plan | Ergebnis |
|---|-------|------|----------|
| 1 | Hochpriorisierte Bugfixes (Entwurfs-Duplikat, Recorder-Leak, Sync-Enum) | [Plan](iteration-01-plan.md) | [Ergebnis](iteration-01-ergebnis.md) |
| 2 | Ressourcen-Lebenszyklus & Backup-Effizienz | [Plan](iteration-02-plan.md) | [Ergebnis](iteration-02-ergebnis.md) |
| 3 | Konstanten-Konsolidierung & Export-Korrektheit | [Plan](iteration-03-plan.md) | [Ergebnis](iteration-03-ergebnis.md) |
| 4 | Testabdeckung & Testbarkeit | [Plan](iteration-04-plan.md) | [Ergebnis](iteration-04-ergebnis.md) |
| 5 | Desktop: Datenverlust- & Robustheits-Bugs | [Plan](iteration-05-plan.md) | [Ergebnis](iteration-05-ergebnis.md) |
| 6 | Desktop: CI-Reparatur, Suchkonsistenz, Hygiene | [Plan](iteration-06-plan.md) | [Ergebnis](iteration-06-ergebnis.md) |
| 7 | STT/Audio/Text: Abbruch, Textkorrektheit, Präfixe | [Plan](iteration-07-plan.md) | [Ergebnis](iteration-07-ergebnis.md) |
| 8 | Testbarkeit Audio/STT/TTS (Tracker, Endpointing, Dauer, PCM16) | [Plan](iteration-08-plan.md) | [Ergebnis](iteration-08-ergebnis.md) |
| 9 | Suche & KI: Korrektheits-Bugs (Vektoren, Engine-Lebenszyklus, Provenienz, JSON) | [Plan](iteration-09-plan.md) | [Ergebnis](iteration-09-ergebnis.md) |
| 10 | UI-Layer & ViewModels: Lebenszyklus-Korrektheit (Intent-Konsum, State-Maschine, Undo, Cancellation) | [Plan](iteration-10-plan.md) | [Ergebnis](iteration-10-ergebnis.md) |

Der kumulierte Gesamtbericht steht in [GESAMTBERICHT.md](GESAMTBERICHT.md).
Der nutzerorientierte Feature- und Änderungsreport (Umsetzungsplan + Loop)
liegt unter [../FEATURE-UND-AENDERUNGSREPORT.md](../FEATURE-UND-AENDERUNGSREPORT.md).
