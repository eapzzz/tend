# Roadmap

This roadmap describes future work. **Only M0, the documentation foundation, is
present.** Milestones are dependency-based and have no fabricated delivery dates.
The full personal-use target includes all four domains; an early task slice is
not the finished product.

## M0 — Planning foundation

Status: documented in this repository.

- Product brief, confirmed decisions, requirements, design direction, and flows.
- Architecture, synchronization semantics, integration limits, quality, and operations.
- Agent work packages, contribution conventions, public-repository hygiene, and docs CI.

Exit: documentation links and whitespace checks pass; public repository and local
checkout contain the committed foundation. Application implementation remains future work.

## M1 — Interaction design and shared contracts

Depends on M0 and a subsequent implementation/design request.

- Prototype two task-screen/capsule treatments using the graphite/sage direction.
- Cover quick capture, consecutive entry, independent dates, linked rhythm logging,
  price coverage, and realistic empty/offline/error states.
- Select density, navigation behavior, typography, motion, and accessibility rules.
- Finalize date types, entity IDs, money representation, mutation envelopes,
  idempotency, conflict presentation, and API errors with synthetic fixtures.
- Confirm the target Pixel baseline; select exact framework versions from current docs.

Exit: inspectable interaction designs and enough agreed contracts for independent
client/server work. No production-readiness claim based on static mockups.

## M2 — Native task vertical slice

Depends on the applicable M1 design and contracts.

- Installable native APK, selected visual system, Room, and durable local operations.
- Inbox, Today, basic editing/completion/undo, independent planned dates and deadlines.
- Consecutive quick capture with keyboard continuity and process-death recovery.
- Basic long-term plans/steps without forced dates.

Exit: owner can capture and use real tasks offline, with synthetic-data validation
and measured release-build behavior on the target Pixel. Not yet a complete replacement.

## M3 — Private synchronization and browser companion

Depends on M2 and the agreed shared contract.

- API, PostgreSQL, single-user authentication, versioned sync, durable idempotency.
- Desktop browser task creation/editing and appropriate keyboard/list-detail behavior.
- Conflict, retry, deletion, lost-acknowledgment, and full-resync handling.
- Discover the actual homelab environment and choose a remote-update transport.
- Establish authenticated HTTPS access without VPN and a backup/restore baseline.

Exit: verified browser-to-phone round trips and outage recovery with no silent
loss or duplication. Document remote scheduling latency and connectivity limits.

## M4 — Complete the personal task workflow and native entry points

Depends on the task model and synchronization foundation.

- Projects/sections, tags, priorities, subtasks, search, saved filters, and history.
- Polish quick-entry parsing with editable tokens and safe ambiguity handling.
- Calendar and completion-relative recurrence with explicit edge-case semantics.
- Native reminders, completion/snooze actions, reboot rescheduling, capability states.
- Home-screen task/capture widget, Quick Settings capture tile, launcher/share paths.
- Selected customization controls and recoverable defaults.

Exit: the owner can manually recreate their Todoist workflow, with real native
reminder and entry-point checks. Document any remaining feature gaps explicitly.

## M5 — Event-based rhythms

Depends on the common data/sync foundation and linked-task contracts.

- Direct and backdated event logs, elapsed time, correction/undo, interval history.
- Optional per-tracker reminders, off by default.
- Plan a rhythm as a task; complete and undo once across retrying clients.

Exit: common personal/household activities are tracked without mandatory streaks
or schedules, and corrections recompute history and reminder anchors correctly.

## M6 — Purchase and gaming collections

Depends on common client navigation, API patterns, and integration boundaries.

- Larger-purchase CRUD and exact-money price coverage.
- Read-only Sure adapter validated against the actual installed instance.
- Curated game queue, user statuses, Steam matching/playtime/achievements.
- Investigate HLTB access and matching; implement automation only when verified.
  Otherwise retain explicit manual/link support and record the missing automation.

Exit: real read integrations are verified without exposing private fixtures.
Wishlist compares each item independently; games do not invent story progress.

## M7 — Daily-use release

Depends on core acceptance across M2-M6; HLTB automation has its own explicit status.

- Validate interaction quality across all screens, accessibility, offline behavior,
  customization, real reminders, and browser editing.
- Prove backup/restore, owner export, session recovery/revocation, and APK update continuity.
- Address actual performance results and document known platform/integration limits.
- Record a feature matrix so "implemented", "live-verified", and "conditional" are clear.

Exit: a usable personal organizer with documented recovery and remaining limits.
Do not declare the entire original integration wish complete if HLTB is still unverified.

## Ordering and optional parallel work

Design, domain contracts, and Android/platform research can progress independently
within M1 when delegation is authorized. After contracts stabilize, Android, web/API,
and integration packages can have separate owners. Freeze shared contracts or name
one owner for changes; avoid concurrent edits to the same source files.

Ideas outside the core milestones stay in the [idea bank](docs/product/ideas.md).
Important uncertainties and their resolution gates are in the
[decision register](docs/product/decisions.md).
