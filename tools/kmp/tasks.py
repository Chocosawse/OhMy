#!/usr/bin/env python3
"""The KMP migration task graph (docs/kmp/tasks.json): validate it, show a task, list what's ready.

  tasks.py validate          schema, unique IDs, known dependencies, no cycles, gates on the right kinds
  tasks.py show C2a          one task, with what it waits on and what waits on it
  tasks.py ready [--json]    what can start now, from GitHub (needs gh, signed in)
  tasks.py ready --done R1,R2 --active R3   the same, offline, with status given

Status isn't stored in the file. A PR task is done when a PR titled "[ID] ..." is merged, and
active while one is open. A gate or human action is done when the issue titled "[ID] ..." is
closed. A merged 'Revert "[ID] ..."' PR makes the task to do again. A task whose issue carries
the `blocked` label is blocked. Two tasks never run at once
when their `touches` overlap (compared by the fixed part of each glob, so it errs towards waiting).

Standard library only, Python 3.9+.
"""

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
TASKS = ROOT / "docs/kmp/tasks.json"

PR_KINDS = {"rails", "logic", "mechanical", "behavior-change", "spike"}
ISSUE_KINDS = {"gate", "human-action"}
HUMAN_KINDS = {"rails", "behavior-change", "spike", "gate", "human-action"}
FIELDS = {"id", "title", "milestone", "kind", "gate", "depends_on", "touches", "brief"}
TITLE_ID = re.compile(r"^\[([A-Z]\d+[a-z]?)\]")
REVERT_ID = re.compile(r'^Revert "\[([A-Z]\d+[a-z]?)\]')


def load():
    return json.loads(TASKS.read_text())


def validate(doc):
    errors = []
    tasks = doc.get("tasks", [])
    ids = [t.get("id") for t in tasks]
    by_id = {t["id"]: t for t in tasks if "id" in t}
    for dup in sorted({i for i in ids if ids.count(i) > 1}):
        errors.append(f"{dup}: duplicate ID")
    for t in tasks:
        tid = t.get("id", "?")
        if set(t) != FIELDS:
            errors.append(f"{tid}: fields must be exactly {sorted(FIELDS)}; got {sorted(t)}")
            continue
        if not re.fullmatch(r"[A-Z]\d+[a-z]?", tid):
            errors.append(f"{tid}: IDs look like C2a")
        if t["milestone"] not in doc.get("milestones", {}):
            errors.append(f"{tid}: unknown milestone {t['milestone']}")
        if t["kind"] not in doc.get("kinds", {}):
            errors.append(f"{tid}: unknown kind {t['kind']}")
        if t["gate"] not in ("auto", "human"):
            errors.append(f"{tid}: gate is auto or human")
        if t["kind"] in HUMAN_KINDS and t["gate"] != "human":
            errors.append(f"{tid}: a {t['kind']} task must have gate 'human'")
        if t["kind"] in PR_KINDS and not t["touches"]:
            errors.append(f"{tid}: a PR task must say what it touches (its lock set)")
        if not t["brief"].strip():
            errors.append(f"{tid}: empty brief")
        for dep in t["depends_on"]:
            if dep not in by_id:
                errors.append(f"{tid}: depends on unknown task {dep}")
    # Cycles, by depth-first search.
    state = {}

    def visit(tid, path):
        if state.get(tid) == "done":
            return
        if state.get(tid) == "visiting":
            errors.append("cycle: " + " -> ".join(path + [tid]))
            return
        state[tid] = "visiting"
        for dep in by_id.get(tid, {}).get("depends_on", []):
            if dep in by_id:
                visit(dep, path + [tid])
        state[tid] = "done"

    for tid in by_id:
        visit(tid, [])
    return errors


def fixed_prefix(glob):
    return re.split(r"[*?\[]", glob, maxsplit=1)[0]


def overlaps(a, b):
    for x in a:
        for y in b:
            px, py = fixed_prefix(x), fixed_prefix(y)
            if px.startswith(py) or py.startswith(px):
                return True
    return False


def gh_json(args):
    result = subprocess.run(["gh"] + args, cwd=ROOT, capture_output=True, text=True)
    if result.returncode != 0:
        sys.exit(f"gh {' '.join(args)} failed: {result.stderr.strip()}")
    return json.loads(result.stdout or "[]")


def github_status():
    """(done, active, blocked) task IDs, from PR and issue titles."""
    done, active, blocked, reverted = set(), set(), set(), set()
    for pr in gh_json(["pr", "list", "--state", "all", "--limit", "500", "--json", "title,state"]):
        match = TITLE_ID.match(pr["title"])
        if match and pr["state"] == "MERGED":
            done.add(match[1])
        elif match and pr["state"] == "OPEN":
            active.add(match[1])
        revert = REVERT_ID.match(pr["title"])
        if revert and pr["state"] == "MERGED":
            reverted.add(revert[1])
    # A reverted task is to do again (its next PR's title starts with its ID again).
    done -= reverted
    for issue in gh_json(["issue", "list", "--state", "all", "--limit", "500", "--json", "title,state,labels"]):
        match = TITLE_ID.match(issue["title"])
        if not match:
            continue
        if any(label["name"] == "blocked" for label in issue["labels"]) and issue["state"] == "OPEN":
            blocked.add(match[1])
        elif issue["state"] == "CLOSED":
            done.add(match[1])
    return done, active - done, blocked - done


def ready(doc, done, active, blocked):
    tasks = doc["tasks"]
    by_id = {t["id"]: t for t in tasks}
    locked = [by_id[i] for i in active if i in by_id]
    rows = []
    for t in tasks:
        tid = t["id"]
        if tid in done or tid in active:
            continue
        waiting = [d for d in t["depends_on"] if d not in done]
        if waiting:
            continue
        if tid in blocked:
            status = "blocked"
        elif t["kind"] in ISSUE_KINDS:
            status = "needs-person"
        elif any(overlaps(t["touches"], other["touches"]) for other in locked):
            status = "waiting-on-lock"
        else:
            status = "ready"
        rows.append({"id": tid, "status": status, "kind": t["kind"], "gate": t["gate"], "title": t["title"]})
    return rows


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("validate")
    show = sub.add_parser("show")
    show.add_argument("id")
    rd = sub.add_parser("ready")
    rd.add_argument("--json", action="store_true")
    rd.add_argument("--done", help="comma-separated IDs (offline: skips GitHub)")
    rd.add_argument("--active", default="", help="comma-separated IDs in progress (with --done)")
    args = parser.parse_args()

    doc = load()
    errors = validate(doc)
    if args.command == "validate" or errors:
        for error in errors:
            print(f"error: {error}")
        if not errors:
            print(f"ok: {len(doc['tasks'])} tasks")
        return 1 if errors else 0

    if args.command == "show":
        by_id = {t["id"]: t for t in doc["tasks"]}
        task = by_id.get(args.id)
        if task is None:
            sys.exit(f"no task {args.id}")
        unblocks = [t["id"] for t in doc["tasks"] if args.id in t["depends_on"]]
        print(json.dumps(dict(task, unblocks=unblocks), indent=2, ensure_ascii=False))
        return 0

    if args.done is not None:
        split = lambda s: {x for x in s.split(",") if x}
        done, active, blocked = split(args.done), split(args.active), set()
    else:
        done, active, blocked = github_status()
    rows = ready(doc, done, active, blocked)
    if args.json:
        print(json.dumps({"done": sorted(done), "active": sorted(active), "next": rows}, indent=2))
    else:
        print(f"done {len(done)} | active {', '.join(sorted(active)) or '-'}")
        for row in rows:
            print(f"{row['status']:<16} {row['id']:<5} {row['gate']:<6} {row['title']}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
