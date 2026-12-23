# OhMy on Kotlin Multiplatform

The plan behind docs/kmp/tasks.json. People change both; agents read them.

## End state

- **Common code in KMP modules:** models, the PTP/IP protocol, sync, the ViewModel, the theme
  and the photo surfaces (home grid/list, scrubber, viewer, info cards) are shared by Android
  and iOS. tools/kmp/check_platform_imports.py keeps Android and JVM APIs out of them.
- **Android looks and behaves as before.** Pixel-identical screenshots of every preview,
  the same release manifest, preference files, keys and strings (app/contract), and the
  Android-only chrome (FAB, selection pill, settings, albums, connection card, service,
  activities) stays in `:app`. Only `behavior-change` tasks change what it does: three sync
  fixes iOS needs too (C4f, C5g, C5h).
- **iOS (26 and later) looks native, in OhMy's style.** A SwiftUI app: the chrome (bars,
  buttons, menus, the selection toolbar, viewer controls, sheets, settings) is SwiftUI in Liquid
  Glass, tinted from the active palette, with native motion. The shared Compose photo surface
  sits underneath with OhMy's fonts, palettes and overshoot motion.

```
:app             Android shell + Android-only chrome
:core:model      KMP   models
:core:ptpip      KMP   protocol, Transport interface
:core:sync       KMP   sync engine, platform interfaces
:core:testing    KMP   fakes, fake PTP/IP camera
:shared          KMP   Compose: theme, motion, PhotoSurface, resources; the iOS framework
iosApp/          SwiftUI app, glass chrome, iOS implementations
```

The home grid and the viewer share one Compose host (PhotoSurface), so the photo's
grow-into-the-viewer transition keeps working; iOS chrome is overlaid, not a separate screen.

## Decisions

| Decision | Choice |
|---|---|
| iOS UI | Hybrid: shared Compose content, SwiftUI glass chrome |
| Who merges | Automatic for `logic` and `mechanical` tasks; people merge `rails`, `behavior-change` and spikes, and pass every gate |
| Android | Pixel-identical; the three sync fixes are separate, labelled PRs |
| iOS versions | 26 and later, no fallback styling |
| iOS photo storage | App storage, with an optional "Also save to Photos" (P1) |
| Bundle ID | com.ohmy.zfsync on both |
| Chrome motion on iOS | Native springs; content keeps OhMy's overshoot |

## How work flows

```
 tasks.json ──tasks.py ready──▶ orchestrator (/kmp-orchestrate, run with /loop)
                                   │ ≤3 workers, ≤1 on iOS, non-overlapping `touches`
                                   ▼
                           kmp-worker (own worktree) ──▶ PR "[ID] ..."
                                   │                          │ CI: android, platform-imports, tasks (+ ios)
                                   ▼                          ▼
                           kmp-reviewer ──▶ ai-review status ──▶ kmp-lander ──▶ squash-merge
                                   │ ≤2 rounds                       │ one at a time, rebased first
                                   ▼                                 ▼ master red? revert PR
                            needs-human / blocked             next task unlocks
```

- **Status lives on GitHub.** A task is done when its `[ID]` PR is merged; a gate or human
  action when its `[ID]` issue is closed. Nothing writes status into the repo.
- **People:** merge `rails`, `behavior-change` and spike PRs; pass gates G0 to G6; record
  screenshot baselines (the `record-screenshots` label); review any `needs-human` PR.
- **Loop pacing:** wake when an agent finishes; while CI runs, after about its usual
  duration; otherwise every 30 minutes. When everything ready is waiting on a person, notify
  and pause.

## Milestones

| | Goal | Ends with |
|---|---|---|
| M0 | Rails: CI, screenshots, contract, import check, these rules | G0: rails live |
| M1 | Common core: models, protocol, sync, ViewModel in KMP; Android the same | G1: Android on a real Zf |
| M2 | Common content UI in :shared; Android pixel-identical | G2: Android feels the same |
| M3 | iOS MVP: glass chrome around the shared surface, fake data | G3 (after the glass spike), G4: visual sign-off |
| M4 | Beta: iOS connects to the Zf and syncs | G5: Zf + iPhone matrix |
| M5 | Final: feature parity | G6: release |

After G0, three lanes run side by side: core (C), UI preparation in place (U5–U9), and the iOS
glass spike (I1 → I2 → G3). The glass spike runs early because it is the biggest design risk.

## Known risks

- **iOS suspends apps.** No equivalent of Android's foreground service: iOS finishes what it
  can on backgrounding and catches up on return (N6, with C5g's ledger). Screen-off auto-sync
  is a documented platform difference.
- **Glass over Compose** (I2): whether system glass picks up a Compose Metal layer beneath it,
  and whether scroll-edge effects work without a UIScrollView, is unproven.
- **Screenshot determinism:** baselines are recorded only on CI's Linux runner.
- **Compose resource fonts** must load inside composables (U3): the hardest pixel-identical
  step.
- **Hotspot joining** needs the paid-program Hotspot entitlement, and real-device testing.

## Findings

Spikes and gates record what they learned here.
