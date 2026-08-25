# Noice Desktop

Native PySide6 companion for the Android Noice app.

## Features

- synchronizes the Noice Room database over USB or local ADB-over-WLAN;
- keeps the last successful snapshot in `~/.cache/noice-desktop`;
- groups newest-first entries in collapsible local-date sections across all
  type and search filters;
- offers an independent always-on-top mini overlay for search and copying
  without relying on a global Wayland hotkey;
- displays the complete corrected or raw transcript in a resizable, scrollable
  detail view;
- reads Room-v3 summaries and essences from the same local snapshot and shows
  their source, model and prompt provenance without changing the source note;
- renders brainstorming maps and decision trees as a deterministic outline,
  with local-AI, user, acceptance and source labels;
- shows saved note conversations with question counts in the note list, a
  direct detail action and search across questions and answers;
- remains compatible with older snapshots that do not contain AI tables;
- copies text with one click and edits titles or transcripts in both directions;
- refreshes automatically every 30 seconds and manually on demand.

## Run from the repository

```bash
./desktop/noice-desktop
```

The Android device must have USB debugging enabled and the installed Noice
build must support `run-as` (the current debug build does).

## WLAN setup

Connect the unlocked phone over USB once and run:

```bash
./desktop/setup-wifi.sh
```

Noice Desktop then reconnects to the saved Wi-Fi or Tailscale address
automatically. Offline PC changes stay queued until the phone is reachable.
When both sides changed the same entry, the most recently saved version wins.

## Tests

```bash
cd desktop && python3 -m pytest tests
```

The Qt tests run headless; they set `QT_QPA_PLATFORM=offscreen` themselves.
Run pytest from the `desktop/` directory so the `noice_desktop` package is
importable — the CI job uses this exact invocation.

## Install locally

```bash
./desktop/install.sh
```

This installs the launcher and generated app icon under
`~/.local/share/noice-desktop` and registers Noice in the desktop application
menu.

The **Mini-Overlay** button in the main window toggles a compact view with its
own search, date sections and copy action. A double-click on an entry opens that
exact note in the main window; the explicit **Im Hauptfenster** action does the
same. The lower duplicate text preview was removed. Its always-on-top setting
is optional and applies to the independent top-level window. No global hotkey
is registered, so the feature behaves consistently on X11 and Wayland.
