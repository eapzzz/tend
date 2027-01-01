#!/usr/bin/env python3
"""Write one made-up answer of the Librus bridge, in the exact shape the installed library gives.

Usage, after changing librus-synergia's version in android/requirements.txt:

    uv run --python 3.13 --with-requirements android/requirements.txt python scripts/librus_sample.py

It fills every dataclass of the library with plain values, sends it through the same code as on the
phone and stores the JSON for core's LibrusShapeTest. If a field was renamed upstream, that test fails.
"""
import dataclasses
import json
import sys
import types
import typing
from datetime import date
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "android/src/main/python"))

import tend_librus  # noqa: E402
from librus_synergia import models  # noqa: E402


def fill(kind, name=""):
    origin, args = typing.get_origin(kind), typing.get_args(kind)
    if origin in (typing.Union, types.UnionType):
        return fill(next(a for a in args if a is not type(None)), name)
    if origin is list:
        return [fill(args[0], name)]
    if origin is set:
        return set()
    if origin is tuple:
        return tuple(fill(a, name) for a in args if a is not Ellipsis)
    if origin is dict:
        return {fill(args[0], "key"): fill(args[1], name)}
    if dataclasses.is_dataclass(kind):
        hints = typing.get_type_hints(kind)
        return kind(**{f.name: fill(hints[f.name], f.name) for f in dataclasses.fields(kind)})
    if kind is date:
        return date(2026, 11, 18)
    if kind is bool:
        return True
    if kind is int:
        return 7
    if kind is float:
        return 2.5
    if "date" in name or name in ("day", "posted", "add_date"):
        return "2026-11-18"
    if name.startswith("hour") or name.startswith("time"):
        return "08:00:00"
    return f"{name} text"


def main():
    shapes = {
        "everything": models.LibrusData, "letter": models.FullMessageData, "recipient": models.MessageRecipientData,
        "week": dict[date, list[models.LessonData]],
    }
    out = {key: tend_librus._plain(fill(kind)) for key, kind in shapes.items()}
    out["everything"] |= {"student_number": 7}
    path = ROOT / "core/src/jvmTest/resources/librus-sample.json"
    path.write_text(json.dumps(out, ensure_ascii=False, indent=1, sort_keys=True) + "\n")
    print(f"{path.relative_to(ROOT)}: {len(out['everything'])} fields")

    # Without an account or a network every call still answers, and never with a traceback.
    tend_librus.open_account("none", "none", "")
    assert json.loads(tend_librus._answer(lambda: nothing(), 5))["error"] == "unexpected"
    assert json.loads(tend_librus.close_account()) == {"ok": None}


async def nothing():
    raise RuntimeError("a secret")


if __name__ == "__main__":
    main()
