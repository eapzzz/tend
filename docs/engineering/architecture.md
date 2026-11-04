# Architecture direction

Status: recommended implementation defaults, not existing code or deployment.
Versions and package choices must be verified against official documentation at
implementation time. No application directories are scaffolded in this foundation.

## System shape

```mermaid
flowchart LR
    Android[Native Android UI] --> Local[Room database and durable outbox]
    Local <-->|Authenticated HTTPS sync| API[Private Rytli API]
    Web[Desktop browser UI] <-->|Authenticated HTTPS| API
    API --> DB[(PostgreSQL)]
    API --> Sure[Sure read adapter]
    API --> Steam[Steam read adapter]
    API -. conditional .-> HLTB[HLTB enrichment adapter]
    DB --> Backup[Encrypted off-host backup]
```

Android reads its local projection and applies mutations locally first. A durable
outbox sends operations to the server; the server maintains canonical shared state
and a change stream for clients. Task entry never waits for the network.

The browser uses the same domain contracts with optimistic feedback and explicit
save/sync status. Durable browser caching and an outbox are recommended for capture;
full parity with Android background behavior is not implied. Never claim a web edit
is safely saved until it is persisted locally or acknowledged by the server.

## Recommended stack

| Layer | Starting choice | Reason / constraint |
| --- | --- | --- |
| Android | Kotlin, Jetpack Compose, Material 3 | Native UI, motion, accessibility, and Android integration. |
| Android persistence | Room | Queryable local records and a persistent mutation queue. |
| Android background work | WorkManager for sync, platform alarms for reminders | Distinct scheduling responsibilities; exact timing has permission constraints. |
| Web | React and TypeScript | Adaptive desktop interaction using the same API model. |
| API | Fastify and TypeScript | Small typed service with explicit request validation. |
| Shared storage | PostgreSQL | Transactions, stable identifiers, constraints, and backup tooling. |
| Initial deployment | Docker Compose and an HTTPS reverse proxy | Fits a personal homelab without introducing a cluster. |
| API contract | Versioned HTTP JSON API documented with OpenAPI | Native and browser implementations share explicit semantics. |

These are selected defaults, not owner-imposed framework requirements. Change a
choice when a concrete implementation concern justifies it, and record the reason.
Do not add queues, Redis, Kubernetes, GraphQL, or microservices without demonstrated need.

## Boundaries

- Domain logic covers tasks, dates, task occurrences, rhythm events, price coverage,
  and game statuses. Keep it independent of third-party response formats.
- Integration adapters normalize upstream data and store source/freshness metadata.
  Their failure must not disable local task capture or rhythm logging.
- Background integration refresh is serialized/coalesced where needed and respects
  provider limits. Do not fetch per card during rendering.
- The service handles integration credentials. Android and web get only the derived
  private data they need, never Sure/Steam service keys.
- Local settings and cached projections are separate from canonical records so
  a stale integration snapshot cannot overwrite an owner's edit.

## Authentication and public access

The service is reachable without VPN but is private after authentication. Disable
public registration for the initial single-user installation. Choose built-in
authentication or an existing supported identity provider after homelab discovery;
do not invent an existing provider or domain.

Browser sessions need secure cookie handling and request-origin/CSRF protection as
applicable. The APK needs revocable sessions with refresh credentials protected by
platform storage. Authentication must also cover synchronization, attachments, and
integration endpoints. Keep PostgreSQL and administrative endpoints private.

## Push and reminders

Local reminders for already synchronized records do not depend on a live connection.
Desktop-origin changes require sync before the phone can schedule them. Select a
push transport before claiming prompt remote scheduling; compare a standard Android
push service with the maintenance cost of self-hosted alternatives. A permanent
background socket or periodic polling alone is not a guarantee of immediate delivery.

Prefer data-minimal update hints; fetch private record contents over the authenticated
API. Push delivery is a synchronization aid, not the only copy of a reminder.

## Suggested future repository layout

```text
apps/android/       native client
apps/web/           browser client
server/            API, synchronization, integration jobs
contracts/         API schema and cross-client fixtures
deploy/            sanitized deployment templates
docs/              product and technical decisions
```

Create these only when their work package is authorized. Keep live deployment
configuration, service data, and signing credentials outside tracked directories.
See [data and sync](data-and-sync.md), [integrations](integrations.md), and
[self-hosting](../operations/self-hosting.md).
