"""Application-wide Qt stylesheet for the Noice desktop companion."""

from __future__ import annotations

APP_STYLESHEET = """
            * {
                font-family: "IBM Plex Sans", "Inter", "Noto Sans", sans-serif;
                font-size: 14px;
            }
            QMainWindow, #detail, #overlay {
                background: #171411;
                color: #fff8ec;
            }
            #sidebar {
                background: #1c1814;
                color: #fff8ec;
                border-right: 1px solid #5a4b38;
            }
            #brand {
                color: #ffd447;
                font-size: 24px;
                font-weight: 800;
                letter-spacing: 3px;
            }
            #subtitle, #status {
                color: #c2b49f;
                font-size: 12px;
            }
            #sectionHeading {
                color: #f4b83f;
                font-size: 11px;
                font-weight: 800;
                letter-spacing: 2px;
                margin-top: 4px;
            }
            QSplitter::handle {
                background: #443a2f;
                width: 1px;
            }
            QLineEdit {
                background: rgba(52, 45, 36, 220);
                color: #fff8ec;
                border: 1px solid #6c5a42;
                border-radius: 14px;
                padding: 10px 12px;
            }
            QLineEdit:focus {
                border: 1px solid #ffd447;
            }
            #kindTabs {
                background: transparent;
            }
            #kindTabs::pane {
                border: none;
            }
            #kindTabs::tab {
                background: rgba(52, 45, 36, 210);
                color: #d8ccba;
                border: 1px solid #5a4b38;
                padding: 9px 8px;
                margin-right: 3px;
                border-radius: 12px;
                font-size: 12px;
                font-weight: 700;
            }
            #kindTabs::tab:selected {
                background: #ffd447;
                color: #291d08;
                border-color: #ffe07a;
            }
            QPushButton {
                background: rgba(52, 45, 36, 220);
                color: #e8dcc9;
                border: 1px solid #6c5a42;
                border-radius: 12px;
                padding: 9px 12px;
                font-weight: 600;
            }
            QPushButton:hover {
                background: #443a2f;
                border-color: #9f8f78;
            }
            QPushButton:pressed {
                background: #2b251e;
            }
            QPushButton:disabled {
                background: #4a4238;
                color: #8f8475;
            }
            #primaryButton {
                background: #ffd447;
                color: #291d08;
                border: 1px solid #ffe070;
                font-weight: 750;
            }
            #primaryButton:hover {
                background: #ffe070;
            }
            #primaryButton:pressed {
                background: #d6a52f;
            }
            #secondaryButton {
                background: rgba(52, 45, 36, 220);
                color: #e8dcc9;
                border: 1px solid #6c5a42;
            }
            #noteList {
                background: transparent;
                border: none;
                outline: none;
                color: #fff8ec;
            }
            #noteList::item {
                background: rgba(43, 37, 30, 224);
                border: 1px solid #5a4b38;
                border-radius: 16px;
            }
            #noteList::item:selected {
                background: #4b3a16;
                border: 1px solid #ffd447;
            }
            #dateSection {
                background: rgba(52, 45, 36, 220);
                color: #fff8ec;
                border: 1px solid #6c5a42;
                border-radius: 12px;
                padding: 8px 10px;
                text-align: left;
                font-size: 12px;
                font-weight: 800;
            }
            #noteTitle {
                color: #fff8ec;
                font-weight: 650;
                font-size: 15px;
            }
            #noteMeta {
                color: #f4b83f;
                font-size: 11px;
                font-weight: 700;
                letter-spacing: 1px;
            }
            #notePreview {
                color: #c2b49f;
                font-size: 12px;
            }
            #detailKind {
                color: #f4b83f;
                font-size: 12px;
                font-weight: 800;
                letter-spacing: 2px;
            }
            #detailTitle {
                color: #fff8ec;
                font-size: 28px;
                font-weight: 600;
                background: transparent;
                padding: 0;
            }
            #titleStack {
                background: transparent;
                border: none;
            }
            #detailTitleEdit {
                color: #fff8ec;
                font-size: 20px;
                font-weight: 600;
                background: #211d18;
                border: 1px solid #ffd447;
                border-radius: 12px;
                padding: 12px;
            }
            #detailMeta {
                color: #b9ab97;
                font-size: 13px;
            }
            QCheckBox {
                color: #d8ccba;
                spacing: 8px;
            }
            #noteText, #artifactView, #noteChatView {
                background: rgba(33, 29, 24, 235);
                color: #fff8ec;
                border: 1px solid #5a4b38;
                border-radius: 18px;
                padding: 20px;
                font-size: 16px;
                selection-background-color: #8b681d;
            }
            #detailTabs::pane {
                border: 1px solid #5a4b38;
                border-radius: 16px;
                background: rgba(33, 29, 24, 235);
            }
            #detailTabs QTabBar::tab {
                background: #342d24;
                color: #d8ccba;
                padding: 9px 16px;
                margin-right: 3px;
                border-top-left-radius: 8px;
                border-top-right-radius: 8px;
                font-weight: 700;
            }
            #detailTabs QTabBar::tab:selected {
                background: #4b3a16;
                color: #ffd447;
            }
            #artifactList, #workspaceTree {
                background: #211d18;
                color: #fff8ec;
                border: 1px solid #5a4b38;
                border-radius: 12px;
                alternate-background-color: #2b251e;
            }
            #artifactList::item {
                padding: 7px;
            }
            #artifactList::item:selected {
                background: #4b3a16;
                color: #fff8ec;
            }
            #artifactMeta {
                color: #b9ab97;
                font-size: 12px;
            }
            #artifactView {
                background: #211d18;
                color: #fff8ec;
                border: 1px solid #5a4b38;
                border-radius: 14px;
                padding: 16px;
                font-size: 16px;
            }
            #overlayTitle {
                color: #ffd447;
                font-size: 17px;
                font-weight: 900;
                letter-spacing: 2px;
            }
            QToolTip {
                background: #342d24;
                color: #fff8ec;
                border: 1px solid #9f8f78;
                padding: 6px;
            }
            QScrollBar:vertical {
                background: transparent;
                width: 12px;
                margin: 4px;
            }
            QScrollBar::handle:vertical {
                background: #9f8f78;
                border-radius: 4px;
                min-height: 28px;
            }
            QScrollBar::add-line:vertical, QScrollBar::sub-line:vertical {
                height: 0;
            }
            """
