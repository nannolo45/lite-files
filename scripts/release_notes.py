#!/usr/bin/env python3
"""Builds the text of a GitHub release from release-notes/ (see the README there).

  release_notes.py --check   only check that every note is well formed
  release_notes.py           print the notes added since the previous release

PFM reads the lists under "## English" and "## Italiano" (data/Updater.kt), so keep those headings.
"""
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
NOTES = ROOT / "release-notes"
HEADINGS = {"en": "## English", "it": "## Italiano"}


def parse(path):
    """The (en, it) pairs of one note."""
    texts = {lang: [] for lang in HEADINGS}
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line.strip():
            continue
        lang, sep, text = line.partition(":")
        if not sep or lang not in texts or not text.strip():
            sys.exit(f"{path.relative_to(ROOT)}: expected 'en: ...' or 'it: ...', got: {line}")
        texts[lang].append(text.strip())
    if not texts["en"] or len(texts["en"]) != len(texts["it"]):
        sys.exit(f"{path.relative_to(ROOT)}: every 'en:' line needs an 'it:' line")
    return list(zip(texts["en"], texts["it"]))


def git(*args):
    return subprocess.run(["git", *args], cwd=ROOT, check=True, capture_output=True, text=True).stdout


def main():
    notes = {p: parse(p) for p in sorted(NOTES.glob("*.md")) if p.name != "README.md"}
    if "--check" in sys.argv[1:]:
        return
    previous = git("describe", "--tags", "--abbrev=0", "--match", "v0.*").strip()
    added = git("diff", "--name-only", "--no-renames", "--diff-filter=A", "-z", previous, "HEAD", "--", "release-notes")
    pairs = [pair for name in added.split("\0") for pair in notes.get(ROOT / name, [])]
    if pairs:
        for i, heading in enumerate(HEADINGS.values()):
            print(heading, *(f"- {pair[i]}" for pair in pairs), "", sep="\n")


if __name__ == "__main__":
    main()
