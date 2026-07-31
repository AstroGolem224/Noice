"""Shared filesystem locations for the Noice desktop companion."""

from __future__ import annotations

from pathlib import Path

PROJECT_DIR = Path(__file__).resolve().parents[1]
ICON_PATH = PROJECT_DIR / "assets" / "noice-desktop.png"
