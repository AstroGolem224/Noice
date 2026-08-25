# Iteration 6 – Plan

**Datum:** 2026-08-25
**Fokus:** Desktop-App Teil 2: CI-Reparatur, Suchkonsistenz, Doku- und
Code-Hygiene

## Analyse (Phase 1)

Restpunkte aus Iteration 5, gegen den aktuellen Stand verifiziert:

**F18 – Desktop-CI-Job ist rot**
- `.github/workflows/ci.yml:53-55`
- Der pytest-Aufruf vom Repo-Root findet das Paket `noice_desktop` nicht
  (`ModuleNotFoundError`, lokal reproduziert), und dem Runner fehlt
  `libegl1` für den PySide6-Import (`ImportError: libEGL.so.1`).

**F19 – Overlay-Suche inkonsistent zur Hauptfenster-Suche**
- `desktop/noice_desktop/overlay.py:77-86` sucht nur Titel + Transkript;
  `desktop/noice_desktop/main_window.py:325-346` zusätzlich
  `raw_transcript` und Chat-Inhalte. Derselbe Suchbegriff liefert je nach
  Fenster andere Treffer.

**F20 – `desktop/README.md` dokumentiert die Testausführung nicht**
- Genau daran ist die CI ursprünglich gescheitert.

**F21 – `mypy.ini`-Kommentar veraltet**
- `desktop/mypy.ini:3-6` beschreibt einen „geplanten CI-Aufruf", den es
  bis heute nicht gibt.

**F22 – Magic Numbers und 124/125-Inkonsistenz**
- `detail_pane.py:86,108` (`setFixedHeight(min(124/104, ...))`) vs.
  `main_window.py:226,245` (`setMaximumHeight(125/105)` — wird ohnehin
  überschrieben und weicht um 1 px ab); weitere Streuung in `graph.py`,
  `note_list.py`, ADB-Timeouts.

## Ziel (Phase 2)

Desktop-CI kann wieder grün werden; Suche verhält sich in beiden Fenstern
gleich; Doku und Kommentare stimmen mit der Realität überein.

## Vorgehen

1. **F18:** CI-Job so umbauen, dass pytest mit korrektem Importpfad läuft
   (`cd desktop && python -m pytest tests` oder `pythonpath`-Konfiguration)
   und die Systembibliotheken (`libegl1`, `libgl1`) auf dem Runner
   installiert werden. Hinweis: Der Workflow wird hier nicht gepusht; die
   lokale Verifikation nutzt exakt denselben Befehl wie die CI.
2. **F19:** Gemeinsame Filterfunktion in `repository.py` etablieren
   (z. B. `note_matches(note, query)`), die von Overlay und Hauptfenster
   genutzt wird. Test, der beide Pfade gegen dieselbe Notiz prüft.
3. **F20:** Abschnitt „Tests" in `desktop/README.md` ergänzen
   (`cd desktop && python3 -m pytest tests`).
4. **F21:** `mypy.ini`-Kommentar korrigieren (manueller Lauf) — kein neuer
   CI-Schritt, da mypy lokal nicht verfügbar ist und der Umfang klein
   bleiben soll.
5. **F22:** Die 124/125-Doppelung auflösen (eine Quelle für die Höhe);
   weitergehende Magic-Number-Kosmetik nur, wo sie ohne Risiko in derselben
   Datei liegt.

## Betroffene Dateien

- `.github/workflows/ci.yml`
- `desktop/noice_desktop/repository.py`, `overlay.py`, `main_window.py`
- `desktop/noice_desktop/detail_pane.py` (nur F22-Höhenlogik)
- `desktop/README.md`, `desktop/mypy.ini`
- `desktop/tests/` (neuer Suchkonsistenz-Test)

## Abnahmekriterien

- `cd desktop && python3 -m pytest tests -q` grün inkl. neuem Test.
- Der CI-Desktop-Job verwendet denselben Aufruf, der lokal grün ist.
- Kein Verhaltensänderung außer Suchkonsistenz (F19).
