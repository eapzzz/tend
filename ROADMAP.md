# Roadmap

Dependency-ordered milestones without invented dates. A milestone is done only
with the evidence named in its exit line. Update the status column after delivery.

| Milestone | Status |
| --- | --- |
| M0 Planning foundation | Done (2026-11-04), revised 2026-12-08 |
| M1 Skeleton and shared core | Done (2026-12-08): core 20 + server 9 tests pass |
| M2 Native tasks and rhythms, offline | In progress: signed release APK installed on the Pixel; flows checked in an emulator; full Pixel check and latency not done |
| M3 Server, sync, deployment | In progress: image builds and runs on the homelab behind the reverse proxy (API rejects all requests until Cloudflare Access is set up); emulator ↔ local server round trip works; phone ↔ deployed server through Access and restore not verified |
| M4 Full task workflow and native entry points | Not started |
| M5 Wishlist and games with live integrations | Not started |
| M6 Browser companion | Not started |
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

Keyboard-first web app served by the server: capture, Today, Inbox, edit, rhythms.

## M7 — Daily-use release

Accessibility, reduced motion, performance on the Pixel, signed release APK,
backup/restore evidence, documented remaining limits.

Ideas outside the milestones live in the [idea bank](docs/product/ideas.md).
