# OhMy

An Android app (Jetpack Compose) that joins a Nikon Zf's Wi-Fi and pulls new shots over PTP/IP,
being migrated to Kotlin Multiplatform so an iOS app can share its core and photo UI. See
README.md for how the app works and docs/kmp/PLAN.md for the migration.

## Build and check

```
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :core:model:testDebugUnitTest   # unit, screenshot, contract tests
./gradlew :app:verifyRoborazziDebug                              # screenshots against baselines (CI runs this)
./gradlew :app:compareRoborazziDebug -Pscreenshots.filter=Home   # see differences locally, baselines untouched
./gradlew :app:verifyReleaseAndroidContract :app:lintDebug
python3 tools/kmp/check_platform_imports.py --base origin/master
python3 tools/kmp/tasks.py validate
```

cs-design (com.chocosawse:design) comes from a private GitHub Packages repo: `gpr.user` and
`gpr.key` go in ~/.gradle/gradle.properties, never in the repo. Never commit local.properties.

Robolectric downloads an Android image the first time a test needs one; it can take many
minutes and looks like a hang. It isn't one.

## Conventions

- Doc comments say what something is for and why it's built that way, in plain sentences; the
  existing code is the model. Keep a comment's facts true when you change the code under it.
- Commit and PR titles: what changed, in the app's terms ("Viewer: ..."). Migration PRs start
  with their task ID: `[C2a] PhotoId replaces android.net.Uri in the models`.
- Package names stay `com.ohmy.zfsync.*` when code moves between modules, so a move changes no
  imports.

## Rules for agents (the KMP migration)

These protect the checks everything else relies on. A PR that breaks one is rejected, however
good the rest of it is.

1. **One task, one PR.** Do exactly the task in docs/kmp/tasks.json named in your prompt; stay
   inside its `touches`. Anything else you notice goes in the PR description under "Noticed",
   not in the diff.
2. **Small.** About 400 changed lines at most, not counting pure moves. Moves (git mv, package
   unchanged) and logic changes never share a commit; for a `mechanical` task, the PR has no logic
   changes at all.
3. **Android stays the same.** Screenshots identical, contract unchanged, every existing test
   passing, unless your task's kind is `behavior-change` (then the PR says exactly what changed).
4. **Never touch the rails:** `.github/`, `app/src/test/screenshots/`, `app/contract/`,
   `docs/kmp/tasks.json`, `CLAUDE.md`, `.claude/`, `tools/kmp/check_platform_imports.py`.
   Never record screenshots or run with `-PupdateContract`. Never add a line to
   `tools/kmp/platform-allowlist.txt`; removing the lines for files you made platform-free is
   required.
5. **Never weaken a test** to make it pass: no deleting, skipping, loosening or re-baselining.
   If a check is wrong, stop and say so in the PR and its issue.
6. **Never merge your own work, add labels that grant exceptions** (`rails-change`,
   `record-screenshots`), or approve anything for a person. Never push to master.
7. **Stuck after two attempts at a failing check?** Stop. Open (or comment on) the issue
   `[ID] blocked: <why>` with the `blocked` label and what you tried.

PR description: use .github/pull_request_template.md.
