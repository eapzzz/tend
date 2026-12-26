# Quality and acceptance

Automated checks: `./gradlew test` (core and server) and the documentation link
check. Device behavior still needs the evidence below.

## Verification matrix

| Area | Required evidence before calling it delivered |
| --- | --- |
| Capture | Real Pixel: consecutive entries, no network, process death after save, restored queue, and measured release-build latency. |
| Task dates | Distinct planned/deadline/reminder edits, date-only behavior, time-zone change, daylight-saving cases, recurrence and parent/child policies. |
| Sync | Retry after lost acknowledgment, two-client conflict, offline deletion, restart, cursor reset, server rejection, and no duplicate next occurrence. |
| Rhythms | Backdated/corrected/deleted events, empty/limited history, last-event recomputation, linked completion and undo across clients. |
| Wishlist | Synthetic exact-money cases, independent goals, unknown/stale data, negative balance, zero/unknown price, matching currency, and a live Sure read. |
| Games | Curated-list integrity, edition mismatch, private/unavailable Steam data, real playtime/achievement read, and honest completion labels. |
| HLTB | Current access path and matching verified, or explicitly state that only manual/link support is delivered. |
| Reminders | Real Pixel: app closed, reboot, offline known task, edits/completion, notification actions, permissions denied/revoked, Doze and force-stop limits. |
| Android entry points | Actual installed APK: tile, launcher/share capture, widget update and actions, lock state, and current platform restrictions. |
| UI / UX | Working interaction review, small-screen layout, keyboard/IME, navigation state, large text, TalkBack, contrast, reduced motion, and desktop keyboard use. |
| Mini-apps | Real Pixel: GPS and compass outdoors, a walk compared with the computed one, one real deposit, frame times at 120 Hz, offline, denied and coarse location, large text, and Tend's start without the mini-app's cost. |
| Operations | Authenticated external access, backup, restore to a clean instance, session revocation, export, and APK update preserving app data. |

## Initial performance targets

These are proposed budgets to measure, not claims or confirmed hardware results.
Record the exact Pixel model, Android build, refresh rate, app version, build type,
and sample count with the first benchmark.

- Acknowledge a normal quick-add save after durable local persistence within
  **100 ms at p95**, excluding typing, for the agreed reference dataset.
- Warm quick capture should reach an interactive focused composer within roughly
  **300 ms at p95**. Measure time-to-focus separately from keyboard animation.
- Initial content should use local state; background integration refresh must
  not block it. Measure cold launch once the first native slice exists.
- Inspect frame timing at the device's actual refresh rate during list updates,
  composer transitions, and synchronization bursts. Avoid claiming a fixed frame
  rate without measurement.

Use an initial synthetic reference dataset of 1000 active and 10000 completed tasks
to expose list and query problems; revise with evidence from realistic use. Benchmark
release/profile builds, not debugger overhead. A p95 target needs repeated samples.

## Test selection

Use domain tests for date, recurrence, money, event-linking, and conflict semantics;
contract fixtures across Android/web/server; integration tests for persistence and
transaction boundaries; and a small end-to-end set for critical journeys. Add tests
where they can catch meaningful regressions, rather than mirroring trivial rendering.

Visual snapshots alone do not verify focus, keyboard continuity, touch feedback,
native reminders, or animation quality. Mock integration tests do not establish
live acceptance. Keep private logs and real financial fixtures out of the repository.

## Release evidence

Each work package records completed checks, relevant screen recordings or synthetic
screenshots, remaining live checks, and known limits. A release claiming replacement
of Todoist must have reliable capture, recovery, notifications, and cross-device
editing, not just the four visible navigation tabs.
