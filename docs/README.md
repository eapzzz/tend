# Documentation map

Baseline **2026-11-04**, revised **2026-12-08**. Delivery status is in the roadmap.

| Document | Purpose |
| --- | --- |
| [Product brief](product/brief.md) | Audience, motivation, experience, and scope boundaries. |
| [Requirements](product/requirements.md) | Stable requirement IDs and observable acceptance criteria. |
| [Decisions](product/decisions.md) | Confirmed user decisions, selected defaults, superseded ideas, and open questions. |
| [Idea bank](product/ideas.md) | Additional opportunities; not automatic implementation scope. |
| [Design direction](design/direction.md) | Navigation, visual hierarchy, Material 3, motion, and customization. |
| [User flows](design/flows.md) | Concrete interactions and important non-happy paths. |
| [Architecture](engineering/architecture.md) | Recommended platform structure and service boundaries. |
| [Data and sync](engineering/data-and-sync.md) | Domain semantics, offline behavior, conflicts, and idempotency. |
| [Integrations](engineering/integrations.md) | Sure, Steam, HLTB, notifications, and Android surfaces. |
| [Web app](engineering/web.md) | How the browser version is built, its look and motion, what was checked. |
| [Mini-apps](engineering/mini-apps.md) | How tools live inside Tend and how to add one. |
| [Quality](engineering/quality.md) | Acceptance matrix, performance targets, and evidence standards. |
| [Self-hosting](operations/self-hosting.md) | Deployment prerequisites, secrets, backup, and restore planning. |
| [Research sources](research/sources.md) | Upstream references and what was or was not verified. |
| [Handoff](handoff.md) | Work packages for the next agents and first actions. |
| [Polskie ustalenia](pl/ustalenia.md) | Owner-facing summary in Polish. |
| [Roadmap](../ROADMAP.md) | Ordered milestones and exit criteria. |

## Reading the status labels

- **Confirmed:** explicitly requested or clarified by the owner.
- **Selected default:** a design or engineering choice made for a coherent starting
  point under the owner's delegation; it may change with evidence.
- **Proposed:** an idea still needing evaluation before implementation.
- **Open:** a detail that must be settled before its dependent work package.
- **Deferred:** deliberately outside the initial delivery scope.

The latest user instruction is authoritative. The decision register records its
product consequences. Requirements make those consequences testable; architecture
documents propose how to achieve them. An idea-bank entry is not an accepted requirement.

No private conversation transcript, live financial data, or existing homelab
configuration is included. Polish examples describe intended UI behavior, not
actual personal records.
