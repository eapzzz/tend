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
Still missing: long-press drag to reschedule (the + turning into a trash), the
shared pill-to-editor transition (the editor slides up instead), Replan, search,
notifications. Settings, Wishes, Games and Stats keep the 0.2 layouts on the new
tokens. The F-Droid listing icon (metadata icon.png on apps) is still the old green one.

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
