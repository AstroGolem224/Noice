# Noice Hot Glass Design System

**Version:** 2.0  
**Stand:** 29. Juli 2026  
**Geltungsbereich:** Android und Linux-Desktop

## 1. Design-Prinzipien

Noice verbindet warmes Anthrazit mit gelb-orangen Signalen, damit die
Oberfläche technisch, konzentriert und nicht verspielt wirkt. Glasflächen
strukturieren Information, ersetzen aber nie Kontrast oder Hierarchie.
Senfgelb markiert Auswahl, Sonnengelb die primäre Handlung, Orange aktive
Prozesse und Coral besondere abgeleitete Inhalte. Signalrot bleibt
ausschließlich Fehlern und destruktiven Bestätigungen vorbehalten. Präzise
Abstände, geometrische Typografie, dünne Konturen und ruhige Bewegung geben dem
System seinen Logger-Charakter.

## 2. Farbtokens

### Surface und Content

| Token | Wert | Rolle | Erlaubte Verwendung |
|---|---|---|---|
| `surface.0` | `#171411` | Grundfläche | App-Hintergrund |
| `surface.1` | `#211D18` | Card Glass | Karten, Textflächen |
| `surface.2` | `#2B251E` | Raised Glass | ausgewählte Gruppen |
| `surface.3` | `#342D24` | Sheet Glass | Dialoge, Sheets |
| `surface.4` | `#41362A` | Overlay Glass | temporäre Overlays |
| `content.primary` | `#FFF8EC` | Haupttext | Titel, Body, Icons |
| `content.secondary` | `#D8CCBA` | Sekundärtext | Beschreibungen |
| `content.muted` | `#B9AB97` | Metadaten | Zeit, Typ, Status |
| `content.disabled` | `#8F8475` | deaktiviert | nur auf `surface.0–2` |
| `border.base` | `#5A4B38` | Kontur | Glass- und Eingabekanten |
| `border.strong` | `#9F8F78` | Fokus neutral | große UI-Konturen |

### Akzente und Semantik

| Token | Wert | Rolle | Erlaubte Verwendung |
|---|---|---|---|
| `accent.mustard` | `#D6A52F` | gedrückt | Pressed State, Datenserie 2 |
| `accent.sun` | `#FFD447` | primär | FAB, Auswahl, Fokus, Datenserie 1 |
| `accent.orange` | `#F59E3D` | Prozess | laufende Aufnahme/KI, Serie 3 |
| `accent.coral` | `#F27A52` | Ableitung | KI-Artefakte, Serie 4 |
| `accent.hotCoral` | `#FF8A5B` | Signal | Serie 5, nicht destruktiv |
| `semantic.error` | `#FF6B5F` | Fehler | Fehlertext, destruktive Aktion |
| `content.onAccent` | `#291D08` | Akzenttext | Text/Icon auf Gelb |

### Kontrastmatrix

Die Werte sind WCAG-Kontrastverhältnisse. Body benötigt 4,5:1, große Schrift
und relevante UI 3:1.

| Vordergrund | `surface.0` | `surface.1` | `surface.2` | `surface.3` |
|---|---:|---:|---:|---:|
| `content.primary` | 17,38 | 15,87 | 14,35 | 12,86 |
| `content.secondary` | 11,59 | 10,58 | 9,57 | 8,58 |
| `content.muted` | 8,16 | 7,45 | 6,73 | 6,03 |
| `border.strong` | 5,83 | 5,32 | 4,82 | 4,31 |
| `accent.sun` | 12,90 | 11,77 | 10,65 | 9,54 |
| `accent.orange` | 10,29 | 9,39 | 8,49 | 7,61 |
| `accent.coral` | 6,71 | 6,13 | 5,54 | 4,97 |
| `semantic.error` | 6,57 | 6,00 | 5,43 | 4,86 |

Auf `accent.sun` erreicht `content.onAccent` 11,59:1. Heller Text auf
`accent.sun` erreicht nur 1,35:1 und ist **nicht zu verwenden**.
`content.disabled` ist keine Bodyfarbe. Transparenz darf die effektiv
berechneten Mindestwerte nicht unterschreiten.

## 3. Elevation- und Glass-Rezepte

Der API-31+-Pfad nutzt Compose-Blur, der über Androids `RenderEffect` gerendert
wird. Hinter dem Glas liegen warme Farbfelder und 1,8 Prozent Noise. Der
Fallback unter API 31 verzichtet auf Blur, erhöht dafür die Flächendeckkraft und
behält Gradient-Border plus Noise. Text selbst wird niemals geblurt.

| Layer | API 31+ | Fallback | Gemeinsame Werte |
|---|---|---|---|
| `glass.card` | blur 20 dp, Fläche 78 % | Fläche 90 % | Border `#FFD98070→#F27A5238`, 1 dp; Radius 24 dp; Shadow 2 dp |
| `glass.sheet` | blur 28 dp, Fläche 90 % | Fläche 96 % | Border 1 dp; Radius 28 dp; Shadow 8 dp; Inset `#FFFFFF14` |
| `glass.nav` | blur 24 dp, Fläche 86 % | Fläche 94 % | obere Kontur `#FFD98055`; Radius 0 dp; Shadow 4 dp |
| `glass.overlay` | blur 32 dp, Fläche 92 % | Fläche 98 % | Border 1 dp; Radius 20 dp; Shadow 12 dp |

Der Gradient verläuft oben links nach unten rechts. Noise bleibt zwischen 1,5
und 2 Prozent Alpha. Mehr als drei übereinander sichtbare Glasebenen sind
unzulässig. Der Konflikt zwischen echtem Backdrop-Blur und Lesbarkeit wird
zugunsten einer weitgehend deckenden Textfläche entschieden.

## 4. Typografie

Android nutzt die System-Sans als robuste, offline verfügbare Grotesk; Desktop
bevorzugt IBM Plex Sans, danach Inter und Noto Sans. Alternativen sind Space
Grotesk und Roboto Flex. Messwerte und Laufzeiten verwenden die
System-Monospace mit tabellarischen Ziffern.

| Token | Größe | Weight | Zeilenhöhe | Tracking |
|---|---:|---:|---:|---:|
| `display.large` | 36 sp | 600 | 44 sp | −1,5 % |
| `headline.medium` | 28 sp | 600 | 36 sp | −1,5 % |
| `title.large` | 22 sp | 600 | 28 sp | −1 % |
| `title.medium` | 16 sp | 600 | 24 sp | 0 |
| `body.large` | 16 sp | 400 | 24 sp | 0 |
| `body.medium` | 14 sp | 400 | 21 sp | 0 |
| `label.large` | 14 sp | 600 | 20 sp | +2 % |
| `label.medium` | 12 sp | 500 | 16 sp | +4 % |
| `numeric.mono` | 14 sp | 500 | 20 sp | +2 % |

Schriftvergrößerung darf Controls erhöhen und Text umbrechen. Titel werden
höchstens nach zwei Zeilen ellipsiert; Bodytext im Editor nie.

## 5. Spacing, Radius und Motion

Spacing folgt dem 4-dp-Raster: `space.1=4`, `space.2=8`, `space.3=12`,
`space.4=16`, `space.5=20`, `space.6=24`, `space.8=32`, `space.10=40`.
Telefonränder sind 20 dp, Kartenabstände 12 dp. Radien:
`radius.s=12`, `radius.m=16`, `radius.l=24`, `radius.xl=28`,
`radius.pill=50%`.

| Motion | Dauer | Easing |
|---|---:|---|
| `motion.press` | 90 ms | FastOutLinearIn |
| `motion.enter` | 180 ms | FastOutSlowIn |
| `motion.exit` | 140 ms | LinearOutSlowIn |
| `motion.section` | 220 ms | FastOutSlowIn |
| `motion.sheet` | 280 ms | Cubic `0.2,0,0,1` |

Animationen dienen nur Zustandswechseln. „Animationen reduzieren“ entfernt
Skalierung und Pulsieren; Aufnahme- und KI-Status bleiben textuell erkennbar.

## 6. Komponenten

| Komponente | Maße und Tokens | Zustände |
|---|---|---|
| Top App Bar | min. 72 dp, horizontal 20 dp, `glass.nav` | Default; Icon pressed mit 12 % Sun; Fokus 2-dp-Sun |
| Bottom Nav | min. 80 dp, Ziel 64×56 dp, `glass.nav` | Auswahl Sun-Container/onAccent; disabled nur wenn funktional nötig |
| Entry Card | min. 128 dp, Padding 20 dp, `glass.card` | Pressed Fläche `surface.3`; ausgewählt Sun-Border; Fehler Error-Border |
| FAB | Höhe 64 dp, min. 48 dp Ziel, Radius 20 dp | Sun/onAccent; pressed Mustard; disabled `surface.4` |
| Chip/Filter | Höhe 48 dp, Radius 16 dp, Padding 12 dp | Default Outline; gewählt Sun/onAccent; Fokus 2 dp |
| Input | min. 56 dp, Radius 16 dp, `surface.2` | Fokus Sun-Border; Fehler Error plus Text; disabled lesbar |
| Bottom Sheet | max. 92 % Höhe, `glass.sheet`, Padding 20 dp | Drag, expanded, dismissed; Handle 32×4 dp |
| Status Tile | min. 96 dp, Padding 16 dp, `glass.card` | Status über Text, Icon und Hot-Akzent |
| Chart Container | min. 220 dp, `glass.card`, Padding 20 dp | Auswahl 2-dp-Sun; Empty State textuell |
| Snackbar | min. 52 dp, `glass.overlay`, Rand 16 dp | Info Orange, Fehler Signalrot; Aktion mindestens 48 dp |
| Dialog | Breite 88 % oder Fullscreen, `glass.sheet` | Fokusfalle, Abbrechen sekundär, Bestätigen Sun |

Alle Touch-Ziele sind mindestens 48×48 dp. Reine Icons besitzen
Content-Descriptions; komplette Checkboxzeilen sind semantisch schaltbar.
Farbe ist nie der einzige Zustandsträger.

## 7. Screen-Blueprints

### Home-Timeline

```text
┌ Top App Bar / glass.nav ─────────────┐
│ NOICE · PRIVAT/OFFLINE   Aktionen    │
├ Suche / Filterchips ─────────────────┤
│ Heute                       Anzahl   │
│ ┌ Entry Card / glass.card ─────────┐ │
│ │ Typ · Uhrzeit    Titel           │ │
│ │ Vorschau · Schnellaktionen       │ │
│ └──────────────────────────────────┘ │
│ Ältere Tage / eingeklappt            │
│                       [FAB Aufnahme] │
└ Bottom Nav / glass.nav ──────────────┘
```

Sun markiert Auswahl und Aufnahme. Orange zeigt laufende Verarbeitung, Coral
kennzeichnet gespeicherte KI-Ableitungen.

### Eintrag erfassen

```text
Top App Bar: Abbrechen · Aufnahme
Status Tile: Qualität · Dauer · Sprache
Live-Transkript / glass.card
Pause (outlined)     Stoppen (Sun)
```

Der Live-Text bleibt auf einer deckenden Card. Signalrot erscheint nur bei
Clipping oder Abbruchfehlern.

### Detail

```text
Fullscreen Sheet / glass.sheet
Titel · Typ · Schließen
Originaltext / surface.1
Lokale Intelligenz / glass.card
  Kurzfassung | Ideen
  Entscheidung strukturieren
  Quellen auswählen → Dialog
Speichern (Sun) · Abbrechen
```

Der Verdichtungsdialog hält die Basis fest, erlaubt bis zu sieben weitere
Quellen und zeigt Suche, Typ, Vorschau, Datum sowie Zähler.

### Statistik / zukünftiger Tracker

```text
Top App Bar
Zeitraum-Chips
2× Stat Tiles
Chart Container
Timeline-Verteilung
Bottom Nav
```

## 8. Datenvisualisierung

Serienfolge: Sun, Mustard, Orange, Coral, Hot Coral. Achsentext nutzt
`content.muted`, Gridlines `#9F8F7838` mit 1 dp. Null- und Referenzlinien sind
`#D8CCBA66`. Flächenfüllungen bleiben unter 18 Prozent Alpha. Bei mehr als fünf
Serien werden keine neuen Farben erfunden: zusätzliche Reihen wechseln
Strichmuster, Marker und direkte Beschriftung. Signalrot bezeichnet nur Fehler
oder Grenzwertverletzungen, nie eine normale Datenserie.

## 9. Fallstricke und verbindliche Regeln

- Scrollender Inhalt liegt nicht unter mehreren Blur-Layern; Nav und Sheet
  werden bevorzugt geblurt.
- Auf API 31+ sind höchstens zwei große Blurflächen gleichzeitig aktiv.
- Unter API 31 steigt die Deckkraft; die Oberfläche behauptet keinen Blur.
- Lange Texte verwenden mindestens 90 Prozent effektive Deckkraft.
- Overdraw wird mit GPU-Profiler geprüft; dekorative Glows werden auf zwei
  begrenzt.
- Noice hat bewusst keinen Light Mode: Die feste warme Dunkelbasis ist Teil der
  Produktidentität und garantiert die heiße Signallogik. System-Dark-Mode wird
  daher nicht als Umschalter interpretiert.
- Material You/Dynamic Color ist deaktiviert, weil Blau-, Grün- oder
  Violetttöne die fest definierte Akzentfamilie verletzen würden.
- Glas ersetzt keine Gruppierung. Wenn eine Kontur und Abstand genügen, wird
  keine zusätzliche Fläche eingeführt.
- Blur, Noise und Schatten dürfen weder Aufnahme noch lokale Modellinferenz
  messbar beeinträchtigen; bei Frame-Drops wird zuerst Blur reduziert.
