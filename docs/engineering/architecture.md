# Architecture

Status: selected and being implemented (2026-12-08). See the
[decision register](../product/decisions.md) for why each choice was made.

## System shape

```mermaid
flowchart LR
    Android[Native Android app] --> Room[(Room: local data + outbox)]
    Room <-->|HTTPS sync| CF[Cloudflare Access + tunnel]
    Browser[Browser companion] <--> CF
    CF --> Proxy[Reverse proxy] --> Server[Tend server: Ktor + SQLite + web files]
    Server -->|internal Docker network| Sure[Sure]
    Server --> Steam[Steam Web API]
    Server -->|daily| Lists[Public lists of cash machines, OpenStreetMap]
    Android -.->|without a server| Lists
    Android -->|map tiles| OFM[OpenFreeMap]
    Server -. data-only ping .-> FCM[Firebase Cloud Messaging] -.-> Android
```

The phone writes to its local database first and is fully usable offline. A small
outbox pushes changes when the network is available. The browser works the same way with
IndexedDB; the server is the copy they share. Reminders are scheduled on the phone, so they fire on time even
when the server or network is down.

## Repository layout

```text
core/      pure Kotlin: models, quick-add parser, rhythm stats, money math, sync DTOs
server/    Ktor API, SQLite storage, sync, integrations, serves web/dist
android/   native app (Compose, Room, WorkManager, alarms, widgets, tile)
web/       browser app (TypeScript, Svelte), built into the server image
```

`core` has no Android or server dependencies and is unit-tested on the JVM. Both the
app and the server depend on it, so parsing and calculations behave identically.

Tools that are not part of the planner are [mini-apps](mini-apps.md): one entry in a list
and a screen of their own, with their own database file and server routes.

## Stack

| Layer | Choice |
| --- | --- |
| Android | Kotlin, Jetpack Compose, Material 3 (Expressive APIs where stable enough), Room, WorkManager, AlarmManager, Glance; MapLibre Native for the map of a mini-app |
| Server | Kotlin, Ktor, SQLite (WAL) via JDBC, kotlinx.serialization |
| Web | TypeScript and Svelte single-page app, keyboard-first, offline-first; `core` as JavaScript; the same JSON API. See [web app](web.md) |
| Deploy | One Docker image, one Compose service, attached to the host's reverse-proxy network |

Do not add PostgreSQL, Redis, queues, GraphQL, or microservices without a measured need.

## Authentication

Cloudflare Access sits in front of the public hostname:

- **Browser:** Access application with a Google identity policy for the owner.
- **APK:** an Access service token. The app stores the client ID and secret
  (encrypted) and sends them as `CF-Access-Client-Id` / `CF-Access-Client-Secret`.
- **Server:** verifies the `Cf-Access-Jwt-Assertion` header against the team's
  public keys and the application audience tag. Requests reaching the container by
  any other path (for example the LAN side of the reverse proxy) are rejected.
  A development flag disables the check for local runs only.

## Real-time updates

- Reminders: `AlarmManager` exact alarms scheduled locally from synced data.
- Phone UI: syncs on open, on pull-to-refresh, periodically via WorkManager, and on
  an FCM data-only ping that says "something changed" (no task content).
- Browser: listens on `GET /api/events` while open. The event only says that something changed.

FCM needs a Firebase project and `google-services.json`, which stay private. The app
builds and works without them; pings simply are not received.

See [data and sync](data-and-sync.md), [integrations](integrations.md), [mini-apps](mini-apps.md) and
[self-hosting](../operations/self-hosting.md).
