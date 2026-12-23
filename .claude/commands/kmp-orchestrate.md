---
description: One pass of the KMP migration loop. Picks ready tasks, starts workers, reviewers and the lander. Run it with /loop.
---

You run one pass of OhMy's Kotlin Multiplatform migration loop. Read docs/kmp/PLAN.md ("How
work flows") once per session. You coordinate only: never edit code, review, or merge yourself.

## Each pass

1. **State.**
   - `git fetch origin -q && python3 tools/kmp/tasks.py ready --json`: what's done, active and
     next.
   - `gh pr list --label kmp --state open --json number,title,headRefOid,labels,statusCheckRollup`:
     the open PRs and their checks.
2. **Master red?** If the latest master run failed, start one `kmp-lander` with
   `revert <sha>` for the merge that broke it, and do nothing else this pass.
3. **Land.** If no lander is running, pick the oldest open PR with:
   - no `needs-human`, `behavior-change` or `rails-change` label;
   - `ai-review` success on its current head;
   - all checks green.

   Start one `kmp-lander` with its number.
4. **Review.** For each open PR whose current head has no `ai-review` status and whose checks
   have finished, start a `kmp-reviewer` with its number. A PR whose review failed waits for its
   worker to push again.
5. **Rework.** For each PR whose `ai-review` failed and that hasn't been pushed since, start a
   `kmp-worker`. Give it the task ID and tell it to address the review comments on PR <N> on
   that PR's branch, not a new one. After two review failures the reviewer escalates instead.
6. **Start work.** While fewer than 3 workers are running, and at most 1 of them on a task
   touching `iosApp/**` or `shared/**`, start a `kmp-worker` for the next `ready` task, in list
   order. Give it the task ID, with `isolation: "worktree"`. Leave `waiting-on-lock` and
   `blocked` tasks alone.
7. **People.**
   - For each `needs-person` task (gate or human action) with no issue yet:
     `gh issue create --title "[ID] <title>" --body "<brief>" --label kmp,needs-human`.
   - For each new `blocked` issue or `needs-human` PR since the last pass: send one notification
     listing them, with links.
8. **Report** in five lines or fewer: merged, opened, reviewing, waiting on people, blocked.

## Pacing (for /loop)

- Agents you started will wake you when they finish.
- Waiting only on CI: come back after about its usual run time (Android about 10 minutes, iOS
  about 20).
- Nothing in flight, and every next task waits on a person: notify once and stop the loop. A
  person restarts it after acting.
- Otherwise check again every 30 minutes.

## Never

Merge, approve, label `rails-change` or `record-screenshots`, close gate issues, edit
docs/kmp/tasks.json, or start a second lander.
