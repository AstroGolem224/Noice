from __future__ import annotations

import unittest
from pathlib import Path

from noice_desktop.detail_pane import export_target_path


class ExportTargetPathTest(unittest.TestCase):
    """F17: Die Dateiendung folgt dem gewaehlten Exportformat."""

    def test_mismatched_suffix_is_aligned_with_filter(self) -> None:
        self.assertEqual(
            Path("notiz.md"), export_target_path("notiz.txt", markdown=True)
        )
        self.assertEqual(
            Path("notiz.txt"), export_target_path("notiz.md", markdown=False)
        )

    def test_matching_suffix_stays_untouched(self) -> None:
        self.assertEqual(
            Path("notiz.md"), export_target_path("notiz.md", markdown=True)
        )
        self.assertEqual(
            Path("notiz.txt"), export_target_path("notiz.txt", markdown=False)
        )

    def test_missing_suffix_is_appended(self) -> None:
        self.assertEqual(Path("notiz.md"), export_target_path("notiz", markdown=True))
        self.assertEqual(
            Path("notiz.txt"), export_target_path("notiz", markdown=False)
        )


if __name__ == "__main__":
    unittest.main()
