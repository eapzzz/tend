#!/usr/bin/env python3
"""The number of the next release by Semantic Versioning 2.0.0 (https://semver.org).

Counted from the commits since the last full release, so nobody picks it by feeling:
a breaking change raises MAJOR, a feat MINOR, a fix or perf PATCH; anything else alone is no release.

    python3 scripts/version.py          1.4.0
    python3 scripts/version.py --pre    1.4.0-rc.1, a trial of it
    python3 scripts/version.py --notes  what has changed, in Markdown
    python3 scripts/version.py --test
"""
import re
import subprocess
import sys

COMMIT = re.compile(r"(\w+)(?:\([^)]*\))?(!)?: (.+)")
TAG = re.compile(r"v(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)(?:-rc\.([1-9]\d*))?")


def weight(message):
    """2 breaking, 1 new, 0 fixed, -1 nothing anybody would notice."""
    m = COMMIT.match(message)
    if re.search(r"^BREAKING[ -]CHANGE: ", message, re.M) or m and m[2]:
        return 2
    return {"feat": 1, "fix": 0, "perf": 0}.get(m and m[1], -1)


def last(tags):
    """The newest full release as numbers, or None."""
    return max((tuple(map(int, m.groups()[:3])) for m in map(TAG.fullmatch, tags) if m and not m[4]), default=None)


def following(tags, commits, pre=False):
    """The next version, or None when there is nothing to release."""
    old = last(tags)
    if old is None:
        new = (1, 0, 0)
    else:
        most = max(map(weight, commits), default=-1)
        if most < 0:
            return None
        new = [(old[0], old[1], old[2] + 1), (old[0], old[1] + 1, 0), (old[0] + 1, 0, 0)][most]
    name = "%d.%d.%d" % new
    if not pre:
        return name
    tried = [int(m[4]) for m in map(TAG.fullmatch, tags) if m and m[4] and tuple(map(int, m.groups()[:3])) == new]
    return f"{name}-rc.{max(tried, default=0) + 1}"


def notes(commits):
    """Breaking changes, news and fixes, each under its own heading."""
    out = []
    for w, title in (2, "Breaking"), (1, "New"), (0, "Fixed"):
        lines = ["- " + COMMIT.match(c)[3] for c in commits if weight(c) == w and COMMIT.match(c)]
        if lines:
            out += [f"### {title}", *lines, ""]
    return "\n".join(out)


def test():
    assert following([], ["docs: a"]) == "1.0.0"
    assert following([], [], pre=True) == "1.0.0-rc.1"
    assert following(["v1.0.0-rc.1", "v1.0.0-rc.9", "v1.0.0-rc.10"], [], pre=True) == "1.0.0-rc.11"
    assert following(["v1.0.0-rc.1"], []) == "1.0.0"
    assert following(["v1.0.0", "v1.0.0-rc.1", "before-x"], ["fix: a", "docs: b"]) == "1.0.1"
    assert following(["v1.9.3", "v1.10.1"], ["fix(ui): a", "feat(ui): b"]) == "1.11.0"
    assert following(["v1.4.2"], ["feat!: a"]) == "2.0.0"
    assert following(["v1.4.2"], ["fix: a\n\nBREAKING CHANGE: b"], pre=True) == "2.0.0-rc.1"
    assert following(["v1.4.2"], ["docs: a", "Merge branch"]) is None
    assert notes(["feat(x): a", "docs: b", "fix: c"]) == "### New\n- a\n\n### Fixed\n- c\n"


def git(*args):
    return subprocess.run(["git", *args], check=True, capture_output=True, text=True).stdout


if __name__ == "__main__":
    if "--test" in sys.argv:
        test()
        sys.exit()
    tags = git("tag", "--merged").split()
    old = last(tags)
    log = git("log", "--format=%B%x00", *(["v%d.%d.%d..HEAD" % old] if old else []))
    commits = [c.strip() for c in log.split("\0") if c.strip()]
    if "--notes" in sys.argv:
        print(notes(commits))
    else:
        print(following(tags, commits, "--pre" in sys.argv) or sys.exit("Nothing to release: no feat, fix or perf since the last version."))
