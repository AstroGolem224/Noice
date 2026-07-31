"""Background worker that reads notes from the Android device."""

from __future__ import annotations

from PySide6.QtCore import QThread, Signal

from .repository import NoiceRepository


class RefreshThread(QThread):
    loaded = Signal(object, str)
    failed = Signal(str)

    def __init__(self, repository: NoiceRepository) -> None:
        super().__init__()
        self.repository = repository

    def run(self) -> None:
        try:
            notes, status = self.repository.refresh()
            self.loaded.emit(notes, status)
        except Exception as error:
            self.failed.emit(str(error))
