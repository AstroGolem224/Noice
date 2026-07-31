"""Stylesheet applied to Markdown documents rendered in QTextEdit."""

from __future__ import annotations

MARKDOWN_STYLESHEET = """
    body {
        color: #fff8ec;
        font-family: "IBM Plex Sans", "Inter", "Noto Sans", sans-serif;
        font-size: 15px;
        line-height: 1.5;
    }
    h1 {
        color: #fff8ec;
        font-size: 26px;
        font-weight: 600;
        margin-top: 4px;
        margin-bottom: 14px;
    }
    h2 {
        color: #ffd447;
        font-size: 20px;
        font-weight: 600;
        margin-top: 18px;
        margin-bottom: 8px;
    }
    h3 {
        color: #f4b83f;
        font-size: 16px;
        font-weight: 600;
        margin-top: 14px;
        margin-bottom: 6px;
    }
    p { margin-top: 4px; margin-bottom: 10px; }
    li { margin-bottom: 5px; }
    hr { color: #5a4b38; margin-top: 14px; margin-bottom: 14px; }
    code {
        color: #ffe9a6;
        background-color: #342d24;
        font-family: monospace;
    }
    a { color: #ffd447; }
"""
