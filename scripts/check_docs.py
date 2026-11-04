#!/usr/bin/env python3
"""Check relative Markdown file links without dependencies or network access."""

from pathlib import Path
import re
import sys
from urllib.parse import unquote, urlsplit


ROOT = Path(__file__).resolve().parents[1]
LINK = re.compile(r"!?\[[^\]\n]*\]\(([^)\n]+)\)")
FENCE = re.compile(r"^\s*(`{3,}|~{3,})")


def main() -> int:
    documents = set(ROOT.glob("*.md"))
    for directory in (ROOT / "docs", ROOT / ".github"):
        if directory.is_dir():
            documents.update(directory.rglob("*.md"))

    errors = []
    checked = 0
    for document in sorted(documents):
        fence = None
        for number, line in enumerate(document.read_text(encoding="utf-8").splitlines(), 1):
            marker = FENCE.match(line)
            if marker:
                token = marker.group(1)
                if fence is None:
                    fence = token
                elif token[0] == fence[0] and len(token) >= len(fence):
                    fence = None
                continue
            if fence is not None:
                continue

            for match in LINK.finditer(line):
                raw = match.group(1).strip()
                target = raw[1:raw.index(">")] if raw.startswith("<") else raw.split()[0]
                parsed = urlsplit(target)
                if parsed.scheme or parsed.netloc or not parsed.path:
                    continue
                path = (document.parent / unquote(parsed.path)).resolve()
                checked += 1
                if not path.is_relative_to(ROOT) or not path.exists():
                    errors.append(f"{document.relative_to(ROOT)}:{number}: missing or external file: {target}")

    if errors:
        print("\n".join(errors), file=sys.stderr)
        return 1
    print(f"Checked {checked} local file links in {len(documents)} Markdown documents.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
