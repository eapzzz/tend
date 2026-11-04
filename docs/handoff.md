# Handoff for subsequent agents

## Current state

The repository contains plans, conventions, and documentation tooling only. No APK,
web app, server, database migration, deployment, or live integration exists.
The owner authorized this foundation and intends to implement later with agents.
Do not start application code just because you are reading this handoff; follow the
current user request, which can authorize the next phase without a separate approval ritual.

Start with the [decisions](product/decisions.md), [requirements](product/requirements.md),
and [roadmap](../ROADMAP.md). The short [Polish brief](pl/ustalenia.md) preserves the
owner's priorities. Use the [documentation index](README.md) for topic-specific details.

## Facts to preserve

- One-person Todoist replacement, manual task migration, native Android and browser.
- Pixel with owner-reported Android 17; exact hardware/build not yet checked.
- Self-hosted private data, external access without a VPN.
- Very fast capture; plans and quick household tasks coexist.
- Planned date, deadline, and reminder are independent.
- Event-based rhythms with optional reminders, not a daily-streak program.
- Larger purchase price versus the balance of one selected account; each item is
  independent. No allocations, reserves, budgeting, or forecast engine.
- Steam playtime/achievements; HLTB automation is desired but unverified.
- Material 3, restrained Expressive styling, non-black dark default, floating capsule,
  excellent interaction and motion. The owner delegated concrete visual choices.
- Commits in English using Conventional Commits.

## Ready work packages

These packages define the next tasks once the user authorizes that kind of work.
They are not simultaneously assigned agents or promises of completion.

### WP01 — Product interaction design

Inputs: [direction](design/direction.md), [flows](design/flows.md), T01/T05,
R01/R05, W03/W05, X05/X09.

Deliver: two inspectable task/capsule variants, selected direction, capture and
date-edit flows, rhythm log and linked-task flow, wishlist data states, adaptive
desktop behavior, motion/IME/focus rules, and reusable token/component guidance.
Use synthetic examples. Do not ask for visual references again merely because
none were supplied; design decisions were delegated.

Exit: visual and interaction review covers more than static screenshots, and
unresolved states are named. Update design defaults if the chosen direction differs.

### WP02 — Contracts and domain rules

Inputs: [data and sync](engineering/data-and-sync.md), T04-T07, R03-R05, W03-W06, X04.

Deliver: initial API contract, date/money types, mutation/error/cursor shapes,
completion identities, recurrence semantics, material-conflict policy, and synthetic
cross-client fixtures. Write an architecture decision when changing a shared contract.

Exit: Android and web/server packages can implement without inventing incompatible
definitions. Do not resolve every unrelated future feature first.

### WP03 — Offline native task slice

Inputs: WP01 task design, WP02 applicable contracts, [quality](engineering/quality.md).

Deliver: M2's installable APK and critical journeys; add only the scaffolding
necessary for that slice. Confirm hardware/build and measure real capture latency.
Keep task entry independent of server availability and animation completion.

Exit: durable offline use and correction work on the target device; state exactly
which later task features and integrations are absent.

### WP04 — Service, sync, and browser

Inputs: agreed contracts, native local behavior, deployment discovery.

Deliver: M3, including authentication, persistent idempotency, change propagation,
browser editing, and recoverable conflicts. Decide push transport and session handling
before claiming timely remote reminder changes.

Exit: real cross-device/outage evidence and a documented restoration baseline.

### WP05 — Native reminders and entry points

Inputs: stable task occurrence model and current Android platform documentation.

Deliver: M4 reminder/tile/widget/share/launcher behavior and explicit permission states.
Use current APIs; do not assume a widget and Quick Settings tile are interchangeable.

Exit: installed-device checks under the relevant lifecycle and permission conditions.

### WP06 — Rhythms and collections

Inputs: common sync and domain contracts, [integrations](engineering/integrations.md).

Deliver: M5/M6 in bounded domain changes. Keep provider snapshots separate from
user edits and wishlist coverage separate from savings allocation. Investigate and
report HLTB honestly before implementation claims.

Exit: correction/undo semantics and live read integrations are proven for the
delivered domain. Optional idea-bank features remain optional.

## Coordination and reporting

Use subagents only when current instructions authorize delegation. Before parallel
implementation, assign file ownership and a shared-contract owner. Agree on
dependencies; do not have several agents edit the same API contract independently.

For each package, report the resulting behavior, relevant requirement IDs, checks
and real-device/live evidence, material limits, and affected documents. Update the
roadmap/status after actual delivery. Avoid creating releases or deployment claims
for documentation-only work.

Private configuration, actual account/profile data, signing material, and diagnostics
stay outside the public repository. Do not import unrelated history from other projects.
