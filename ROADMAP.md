# Roadmap

Dependency-ordered milestones without invented dates. A milestone is done only
with the evidence named in its exit line. Update the status column after delivery.

| Milestone | Status |
| --- | --- |
| M0 Planning foundation | Done (2026-11-04), revised 2026-12-08 |
| M1 Skeleton and shared core | Done (2026-12-08): core 20 + server 9 tests pass |
| M2 Native tasks and rhythms, offline | In progress: redesigned UI (day timeline, task sheet, quick add, projects, rhythm history, insights, settings) on the Pixel, reviewed with synthetic data in a separate dev build; owner review, reminders and latency not done |
| M3 Server, sync, deployment | In progress: deployed on the homelab behind Cloudflare Access; the Pixel authenticates with a service token and syncs; restore not tested |
| M4 Full task workflow and native entry points | Not started |
| M5 Wishlist and games with live integrations | In progress: Sure balance live on the Pixel and cached between launches; shop-link autofill (Open Graph/JSON-LD parser, unit-tested, not tried on real shops); Steam search and covers (covers checked on the device); HowLongToBeat, Steam achievements and affordability notification not started |
| M6 Browser companion | Implemented and deployed on 2026-12-29 (see S4) |
| M7 Daily-use release | Not started |

## M1 — Skeleton and shared core

Gradle build with `core`, `server`, `android`; pure-Kotlin domain logic with unit
tests: quick-add parser (Polish dates, `#project`, `@tag`, `p1`–`p4`), rhythm
statistics, price coverage, sync DTOs. Exit: `./gradlew test` passes.

## M2 — Native tasks and rhythms, offline

Installable APK: graphite theme, translucent capsule navigation, quick capture with
consecutive entry, Today and Inbox, complete with undo, planned date vs deadline,
rhythms with "Zrobione", backdating, undo and typical interval. Room storage and a
dirty-record outbox. Exit: debug APK builds; flows checked in an emulator; real
Pixel check and capture latency measurement recorded before calling it done.

## M3 — Server, sync, deployment

Ktor + SQLite server with push/pull sync, Cloudflare Access JWT verification,
export, nightly backup, Docker image and Compose template. Phone settings for
server URL and service token; WorkManager sync. Exit: phone ↔ server round trip
against the deployed container through Cloudflare Access; restore tested.

## M4 — Full task workflow and native entry points

Projects and sections UI, tags, subtasks, search, recurrence (after O06), exact
reminders with complete/snooze actions and reboot rescheduling, FCM sync pings,
Quick Settings tile, home-screen widgets, share target, launcher shortcuts.
Exit: the owner has moved their Todoist tasks and uses Tend daily; reminders and
entry points checked on the real phone.

## M5 — Wishlist and games

Wishlist with independent price coverage and the "you can afford it" notification;
read-only Sure adapter verified on the real instance. Game queue with Steam
playtime and achievements; HLTB or IGDB lengths only once access is verified.

## M6 — Browser companion

Keyboard-first web app served by the server. Exit: the owner uses it at the computer behind
Cloudflare Access with their own data.

## M7 — Daily-use release

Accessibility, reduced motion, performance on the Pixel, signed release APK,
backup/restore evidence, documented remaining limits.

## Structured-style rebuild (approved 2026-12-19)

Since 2026-12-18 the app is being rebuilt in Structured's style (C25), following the
[rebuild design](docs/superpowers/specs/2026-12-19-structured-rebuild-design.md).
Its stages take over the open milestone work as listed; M3, M5 and M7 stay as they are.

| Stage | Takes over | Status |
| --- | --- | --- |
| S1 Foundation: `core` multiplatform, data model, design system, new navigation | M2 look and navigation | Implemented, published as 0.3 on 2026-12-19. The owner rejected its screens as recoloured 0.2 layouts; they were rebuilt in 0.4 (see S2). [Stage 1 plan](docs/superpowers/plans/2026-12-19-stage-1-foundation.md) |
| S2 Planning: day, week and month views, editor, Inbox, Replan, recurrence UI | rest of M2; M4 projects, subtasks, recurrence, search | Implemented, published as 0.5 on 2026-12-19: 0.4 rebuilt the screens after the owner rejected 0.3; 0.5 added drag to reschedule with the trash target, the pill-to-editor transition, series scope for edits and deletes, Replan and search. Checked on an emulator only; awaiting the owner's verdict. |
| S3 Live: alerts, Live Update, Focus, widgets, Quick Settings tile | M4 reminders and entry points | Implemented in 0.7 (2026-12-21). 0.5 and 0.6 brought alerts, the Live Update and Focus; 0.7 adds the Dziś and Dodaj widgets, the tile, launcher shortcuts, the share target, optional morning and evening notes and school lessons in the Live Update. Checked on an emulator only: the promoted status-bar chip, alarm timing and the widgets on the owner's launcher are unverified. |
| M3X Material 3 Expressive redesign (C29–C31) | look of S1–S3 | Implemented, published as 0.6 on 2026-12-20: wallpaper colours, Google Sans Flex, Zenith-style dock, expressive shapes and springs on every screen; day bounds from wake-up and bedtime with the phone alarm; moments and 5-minute tasks; clash marking; the duplicate-occurrence fix; Replan as a card and sheet. Checked on an emulator only; awaiting the owner's verdict. |
| T Tasks and capture (C32–C37) | rest of M1 and M4 | Implemented in 0.7 (2026-12-21): quick add everywhere, Zadania with its four views, tasks without an hour, "Co teraz?", school from Librus, the wake-up fix. [Design](docs/superpowers/specs/2026-12-21-capture-and-tasks-design.md). Checked on an emulator with synthetic data; live Home Assistant data needs the server configured. |
| MA Mini-apps and Wpłatomaty (C38–C49) | new | Implemented in 0.8 (2026-12-26): the mini-app frame, the server's list of cash deposit machines, the map, recommendation, details, search, along the way, favourites and the link to tasks. [Design](docs/superpowers/specs/2026-12-26-mini-apps-and-cash-machines-design.md), [guide](docs/engineering/mini-apps.md). Checked on an Android 16 emulator against a local server with the live lists; not yet on a real street. The owner tried it on the Pixel on 2026-12-27 and liked the design, but not the opening animations and the places of some machines: 0.8.1 (2026-12-27) brought the morph, places from bank branches and corrections on the map. He liked that; 0.9 (2026-12-27) added bank signs, a new pin and optional ATMs. 0.10 (2026-12-27) adds the 3D city and malls floor by floor; checked on an emulator only. |
| S4 Web app with full sync | M6 | Implemented on 2026-12-29 (C50–C53): plan by day, week and month, tasks, rhythms, wishes, games, statistics, settings, quick add, search and commands, Focus, "Co teraz?", offline, live changes. [Guide](docs/engineering/web.md). Checked in Chromium and Zen with made-up data against a local server, then deployed the same day; signing in through Cloudflare Access, the event stream behind it and the owner's verdict are still open. |
| Fixes across both apps (0.11) | quality | 2026-12-30: every screen walked through and corrected, the phone app and the web app shipped together. Details in the [handoff](docs/handoff.md). Checked on an emulator and in Chromium only. |
| The owner's lists, demo mode (0.12) | quality | 2026-12-30: hours from the wake-up on, one hour picker, PE out of school, a demo mode on both apps (C55–C57) and the web's animations measured and repaired. Details in the [handoff](docs/handoff.md). Checked on an emulator and in Chromium only. |
| One app of modules (0.13) | new | 2027-01-01: Szkoła, Librus without a server (C58–C60); Moduły and copies in a file (C61–C62); Dom, a remote for Home Assistant (C63–C66); Pobudka, an alarm clock (C67–C71); Wpłatomaty without a server (C72). Details in the [handoff](docs/handoff.md). Checked on emulators only, with a made-up diary and a throwaway house; a real Librus account, the owner's house and a few weeks of real mornings are the exit line. |
| Pobudka as complete as Daybreak (0.14) | new | 2027-01-01: Dobranoc, sleep cycles, gentle naps of any length, the evening word about the sensor, the last alarms (C73–C76). Checked on emulators with a throwaway house; the owner's mat and lamps and a few weeks of real nights are the exit line, and only then does Daybreak go. |
| Szkoła anew, an alarm that cannot be talked out of (0.15) | quality | 2027-01-02, published: a timetable by day and week, a history of changes, own averages, attendance as an abacus (C78–C81); the settings of a ringing alarm locked (C77); the crash after closing a thing in Dom. Details in the [handoff](docs/handoff.md). Checked on an emulator only. |
| Tend for everybody (1.0.0) | new | 2027-01-02: Semantic Versioning, GitHub Releases and a public F-Droid repository (C82–C83), the two traps of an alarm ended by a mat (C84). Out as the trial 1.0.0-rc.1. Exit line for 1.0.0: two real mornings on the owner's mat without Daybreak. |
| S5 AI assistant, specified by the owner | new | Postponed by the owner on 2026-12-26, not started |

Each stage ends with an F-Droid build the owner uses. Its exit line in the design
document (§5) is the evidence needed before it is marked done.

Ideas outside the milestones live in the [idea bank](docs/product/ideas.md).
