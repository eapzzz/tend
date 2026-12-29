#!/usr/bin/env python3
"""Pack the app's committed fonts for the browser companion (run after build_icons.py).

Usage: python3 scripts/build_web_fonts.py   (needs fonttools and brotli)

Reads android/src/main/res/font/*.ttf, writes web/src/assets/*.woff2. The text font keeps only
the axis ranges the web uses, which makes it several times smaller.
"""
from pathlib import Path

from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "android/src/main/res/font"
OUT = ROOT / "web/src/assets"
AXES = {
    "sans_flex": {"slnt": 0, "opsz": (14, 48), "wdth": (100, 125), "wght": (400, 1000), "ROND": (0, 100)},
    "symbols": {},
}

OUT.mkdir(parents=True, exist_ok=True)
for name, limits in AXES.items():
    font = TTFont(SOURCE / f"{name}.ttf")
    if limits:
        font = instancer.instantiateVariableFont(font, limits)
    font.flavor = "woff2"
    font.save(OUT / f"{name}.woff2")
    print(f"{name}: {(OUT / f'{name}.woff2').stat().st_size // 1024} KB")
