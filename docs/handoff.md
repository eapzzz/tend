# Handoff

## Current state

Implementation started on 2026-12-08 (see [roadmap](../ROADMAP.md) for status).
Read the [decisions](product/decisions.md) first: several 2026-11-04 defaults were
superseded (stack, sync, capsule, name).

2026-12-19: the [Structured-style rebuild](superpowers/specs/2026-12-19-structured-rebuild-design.md)
is under way. Stage 1 (0.3) is shipped: `core` is Kotlin Multiplatform (JVM + JS),
the model has task colour, icon, checklist, alerts, energy and repeat fields, the
recurrence engine and icon catalogue live in `core`, and the app uses the dark
Structured tokens, Inter, Material Symbols and the five-place capsule. Stage 2
inherits: screens other than the shell are still the 0.2 layouts recoloured; no UI
creates repeating tasks yet, and Repo does not yet merge virtual occurrences; the
F-Droid listing icon (metadata icon.png on apps) is still the old green one.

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
