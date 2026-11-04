# Working on Rytli

## Current phase

This repository starts as documentation and repository tooling only. The latest
bootstrap request authorizes publishing that foundation, not implementing or
deploying the application. A subsequent user request can advance the phase;
update the status documents when it does. Do not treat this note as a requirement
to ask again when implementation has already been authorized in the current chat.

## Read before work

1. [README](README.md) and [decision register](docs/product/decisions.md).
2. [Requirements](docs/product/requirements.md) and [roadmap](ROADMAP.md).
3. [Handoff](docs/handoff.md) and the design or engineering document relevant to the task.

The current user instruction takes precedence. Among repository documents,
confirmed decisions constrain requirements; proposals and defaults are not
additional confirmed user demands. Preserve this distinction when updating docs.

## Product guardrails

- The product replaces Todoist. The owner will manually recreate existing tasks;
  do not add Todoist synchronization or migration to the initial scope.
- Native Android APK plus browser companion, initially for one person.
- Capture saves locally first and must remain useful when the server is unavailable.
- Planned work date, hard deadline, and reminder time are separate concepts.
- Rhythms record individual events. Reminders are optional and off by default.
- Wishlist progress compares each item's price independently with one account's
  reported Sure balance. Do not add allocation, budgeting, or reserved savings.
- Steam achievement completion is not universal story completion.
- HowLongToBeat automation is conditional research, not a verified API contract.
- Material 3, a dark non-black default, motion, and interaction quality are core requirements.

## Implementation and collaboration

- Use the next authorized work package; avoid implementing the entire wishlist
  merely because it appears in the idea bank.
- Resolve technical choices with evidence and update the decision register;
  do not present a recommended stack as an already deployed system.
- Check the current official platform docs before selecting dependency versions.
- Use synthetic fixtures. Keep live service access and private configuration local.
- Keep tasks, rhythm completion events, and retry operations idempotent across clients.
- Run checks appropriate to the change. UI work needs visual and interaction review;
  platform reminders need real-device validation.
- Do not delegate or start parallel agents unless the user or applicable instructions
  authorize it. Coordinate file ownership and shared contracts before parallel edits.

## Git and evidence

Follow [CONTRIBUTING.md](CONTRIBUTING.md): English Conventional Commits, focused
changes, and no rewritten public history. Use the user's requested branch workflow.
Never claim a prototype is production-ready or claim a live integration passed
because a mock test passed. Record unresolved acceptance work honestly.

Never commit credentials, personal data, APK signing keys, live exports, or private
infrastructure details. Do not expose unauthenticated personal endpoints for convenience.
