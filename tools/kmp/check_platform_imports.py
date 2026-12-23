#!/usr/bin/env python3
"""Platform-import check: KMP migration rail R5 (docs/kmp/PLAN.md).

Kotlin in a main source set may only use Android or JVM APIs if it's listed in
tools/kmp/platform-allowlist.txt. The list only ever shrinks: each migration PR
removes the files it made platform-free, and adding a line needs a person
(the `rails-change` label). Platform source sets (androidMain, iosMain, jvmMain,
debug, tests) are never checked.

Fails when:
  - a file uses platform APIs but isn't listed (new platform code outside a
    platform source set, or a regression in a migrated file);
  - a listed file no longer uses them, or no longer exists (remove its line:
    that's the progress being recorded);
  - a commonMain file is listed (common code can never be platform code);
  - with --base, the allowlist gained lines compared with that git ref, unless
    ALLOW_ALLOWLIST_GROWTH=1 (CI sets it for the `rails-change` label).

Usage: tools/kmp/check_platform_imports.py [--base origin/master] [--summary]
Standard library only, Python 3.9+.
"""

import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ALLOWLIST = ROOT / "tools/kmp/platform-allowlist.txt"

# Source sets that must end up platform-free, or are already common.
CHECKED_SOURCE_SETS = ("main", "commonMain")

PLATFORM_IMPORT = re.compile(
    r"^import\s+("
    r"android\."
    r"|java\.|javax\."
    r"|coil\."  # Coil 2 is Android-only; Coil 3 (coil3.) is multiplatform
    r"|androidx\.activity\."
    r"|androidx\.core\."
    r"|androidx\.exifinterface\."
    r"|androidx\.lifecycle\.AndroidViewModel\b"
    r"|androidx\.compose\.ui\.platform\.(LocalContext|LocalView|LocalConfiguration)\b"
    r"|androidx\.compose\.ui\.res\."
    r"|com\.ohmy\.zfsync\.R\b"
    r")",
    re.MULTILINE,
)

LINE = re.compile(r"^(?P<path>\S+)\s+#\s*(?P<fate>stays|migrates|splits)\b")


def kotlin_files():
    for path in sorted(ROOT.glob("**/src/*/**/*.kt")):
        rel = path.relative_to(ROOT)
        parts = rel.parts
        if "build" in parts or ".worktrees" in parts:
            continue
        source_set = parts[parts.index("src") + 1]
        if source_set in CHECKED_SOURCE_SETS:
            yield rel.as_posix(), source_set, path


def parse_allowlist(text):
    entries, errors = {}, []
    for number, raw in enumerate(text.splitlines(), 1):
        line = raw.strip()
        if not line or line.startswith("#"):
            continue
        match = LINE.match(line)
        if not match:
            errors.append(f"allowlist line {number}: expected '<path>  # stays|migrates|splits: why', got: {raw}")
            continue
        entries[match["path"]] = match["fate"]
    return entries, errors


def allowlist_at(ref):
    rel = ALLOWLIST.relative_to(ROOT).as_posix()
    result = subprocess.run(["git", "show", f"{ref}:{rel}"], cwd=ROOT, capture_output=True, text=True)
    return result.stdout if result.returncode == 0 else None


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--base", help="git ref to compare the allowlist with (it may only shrink)")
    parser.add_argument("--summary", action="store_true", help="print migration progress")
    args = parser.parse_args()

    allowed, errors = parse_allowlist(ALLOWLIST.read_text())
    found = {}
    for rel, source_set, path in kotlin_files():
        imports = sorted(set(m.group(0).split()[1] for m in PLATFORM_IMPORT.finditer(path.read_text())))
        if imports:
            found[rel] = (source_set, imports)

    for rel, (source_set, imports) in sorted(found.items()):
        if source_set == "commonMain":
            errors.append(f"{rel}: common code imports platform APIs ({', '.join(imports[:3])}); move them behind an interface")
        elif rel not in allowed:
            errors.append(f"{rel}: imports platform APIs ({', '.join(imports[:3])}) but isn't in the allowlist; "
                          f"put that code behind an interface or in a platform source set")
    for rel in sorted(allowed):
        if rel.split("/src/")[-1].startswith("commonMain/"):
            errors.append(f"{rel}: commonMain files can't be allowlisted")
        elif rel not in found:
            gone = not (ROOT / rel).exists()
            errors.append(f"{rel}: {'no longer exists' if gone else 'no longer imports platform APIs'}: remove its allowlist line")

    if args.base:
        before = allowlist_at(args.base)
        if before is None:
            print(f"note: no allowlist at {args.base}; skipping the shrink-only check")
        else:
            added = sorted(set(allowed) - set(parse_allowlist(before)[0]))
            if added and os.environ.get("ALLOW_ALLOWLIST_GROWTH") != "1":
                errors += [f"{rel}: added to the allowlist; only a person may (the 'rails-change' label)" for rel in added]

    if args.summary or not errors:
        fates = list(allowed.values())
        print(f"platform files: {len(found)} | allowlisted: {len(allowed)} "
              f"(migrates {fates.count('migrates')}, splits {fates.count('splits')}, stays {fates.count('stays')})")
    for error in errors:
        print(f"error: {error}")
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
