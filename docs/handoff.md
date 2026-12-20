# Handoff

## Current state

Implementation started on 2026-12-08 (see [roadmap](../ROADMAP.md) for status).
Read the [decisions](product/decisions.md) first: several 2026-11-04 defaults were
superseded (stack, sync, capsule, name).

2026-12-19: the [Structured-style rebuild](superpowers/specs/2026-12-19-structured-rebuild-design.md)
is under way. Stage 1 (0.3) gave `core` (Kotlin Multiplatform), the extended model,
recurrence and the icon catalogue. The owner rejected 0.3's screens as recoloured
0.2 layouts, so 0.4 rebuilt the UI from measurements of the reference recording
(kept local, never committed): `ui/Plan.kt` (day sheet, week grid, month sheet),
`ui/Editor.kt` (editor, three creation steps and its sheets), `ui/Inbox.kt`,
`ui/Focus.kt`, `ui/Sheets.kt`, `ui/Type.kt`, and the tab bar in `ui/Shell.kt`.
Repo expands repeating tasks into occurrences. Checked on an emulator only.
0.5 (2026-12-19) added: task alerts and a Live Update for the running task
(`notify/Reminders.kt`, one exact alarm planned from `core` `Alerts`), series
rules on occurrences with this / following / all scope for edits and deletes,
long-press drag to reschedule with the + turning into a trash, the editor growing
out of the tapped pill, Replan (`core` `Replan`), search (`ui/Search.kt`),
notification switches in Settings, Structured headers and plain cards on Wishes,
Games and Stats, and a blue F-Droid listing icon. Checked on an Android 16 emulator
only: whether the Live Update is promoted to a status-bar chip and whether alarms
fire on time on the owner's phone is unverified. Games, Stats and Settings still
use the 0.2 card internals. Not started: widgets, Quick Settings tile, the web
companion rebuild (S4), the assistant (S5).

0.6 (2026-12-20) dropped the Structured copy for native Material 3 Expressive (C29):
`ui/Theme.kt` and `ui/Tokens.kt` build the scheme from the wallpaper or a seed
(material-color-utilities), `ui/Type.kt` uses Google Sans Flex, `ui/Glyph.kt` draws
Material Symbols centred on their em box, `ui/Motion.kt` holds the expressive springs,
and `ui/Shell.kt` has the Zenith-style dock and the morphing + button. Day bounds
(C30) live in `core` `Day` with `data/NextAlarm.kt` reading the phone's next alarm;
moments (C31) are tasks without length. `core` `Recurrence` now keeps one occurrence
per series per day (the duplicate bug). The Live Update in `notify/Reminders.kt` draws
task icons from `notify/Badges.kt`. Every screen was restyled; Settings moved under
Więcej. Checked on an Android 16 emulator only. Unverified: the Live Update chip and
alarm timing on the owner's phone, reading Daybreak's alarm there, the look under the
owner's own wallpaper colours. The owner's old daily "Pobudka"/"Koniec dnia" series
still exist in their data until they delete them.

## Facts to preserve

- Tend replaces Todoist for one person; tasks are recreated manually.
- Fully native Android (Kotlin/Compose); browser companion on the computer.
- Calm by default: the owner has ADHD. No chores, streaks, or guilt UI, but keep
  enjoyable, optional touches. The owner finds over-strict minimalism wrong too.
- Planned date, deadline, and reminder are independent.
- Rhythms log single events; reminders optional and off by default.
- Wishlist compares each price with one Sure account balance independently.
- Steam achievements are not story completion; HLTB/IGDB lengths are conditional.
- Translucent, blurred floating capsule; dark graphite; motion and haptics matter.
- One Docker container (Ktor + SQLite) on the owner's Compose homelab, behind
  Cloudflare Access. No host details in this public repo.

## Working rules

- Run `./gradlew test` and `python3 scripts/check_docs.py` before committing.
- UI changes need visual and interaction review; reminders and widgets need the
  real phone. Say what was not verified.
- Keep `core` free of Android and server dependencies.
- Never commit `google-services.json`, keystores, `.env`, databases, or exports.
