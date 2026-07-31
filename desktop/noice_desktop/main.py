"""Entry point of the Noice desktop companion.

Start with ``python3 -m noice_desktop.main`` (see the ``noice-desktop``
launcher script, which sets PYTHONPATH accordingly).
"""

from __future__ import annotations

import sys

from PySide6.QtGui import QIcon
from PySide6.QtWidgets import QApplication

from .main_window import MainWindow
from .paths import ICON_PATH


def main() -> int:
    app = QApplication(sys.argv)
    app.setApplicationName("Noice Desktop")
    app.setDesktopFileName("noice-desktop")
    app.setWindowIcon(QIcon(str(ICON_PATH)))
    window = MainWindow()
    window.show()
    return app.exec()


if __name__ == "__main__":
    raise SystemExit(main())
