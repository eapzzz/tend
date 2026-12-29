# Tend

**Tasks, life rhythms, things to buy, and games to play — calmly, in one place.**

Tend is a personal organizer: a fully native Android app plus a browser companion,
backed by a small self-hosted server. It replaces Todoist with instant capture, tracks
"when did I last…" moments without streak pressure, compares wishlist prices with a
Sure account balance, and keeps a curated game queue with Steam progress.

> **Status: in development (2026-12-08).** Not ready for daily use yet; see the
> [roadmap](ROADMAP.md) for what exists and what is verified.

| Area | Experience |
| --- | --- |
| Tasks | Title + Enter capture, Today and Inbox, projects, tags, priorities, subtasks, separate planned date and deadline, native reminders. |
| Rhythms | One tap logs "done"; see time since last and the typical interval. Reminders optional. |
| Wishlist | Each item's price compared with one Sure account balance. |
| Games | Your queue with status, Steam playtime and achievements. |
| Mini-apps | Full-screen tools with their own tile. First: Wpłatomaty, the nearest machine that takes a cash deposit to your bank, with the walk, fee and hours; ATMs on request, a 3D city, and mapped malls floor by floor with the way inside. |

Design: native Material 3 Expressive in dark, colours from the wallpaper, a
floating dock, and motion that never blocks the next action. Calm by default.

## Repository

```text
core/      shared Kotlin domain logic (parser, stats, money, sync DTOs)
server/    Ktor + SQLite API and sync, Docker image
android/   native Compose app
web/       the same app for a computer's browser (Svelte), served by the server
docs/      product, design and engineering decisions
```

## Build

Requires JDK 21+ and the Android SDK (`ANDROID_HOME` or `local.properties`).

```sh
./gradlew test                     # core + server tests
./gradlew :android:assembleDebug   # debug APK
./gradlew :server:run              # local server on :8080 (TEND_DEV_NO_AUTH=true)
```

The web app needs Node 26 as well; see [its guide](docs/engineering/web.md).

Release builds are signed with the key named in the gitignored `local.properties`
(`tend.storeFile`, `tend.storePassword`, `tend.keyAlias`); updates must keep that key.
`android/publish.sh` builds a release and sends it over SSH to the owner's private
F-Droid repo, whose phone client then offers the update. `versionCode` is the build
time (seconds since 2026-01-01, Europe/Warsaw), so every build is newer than the last.

## Documentation

- [Polskie podsumowanie](docs/pl/ustalenia.md)
- [Decisions](docs/product/decisions.md), [brief](docs/product/brief.md),
  [requirements](docs/product/requirements.md), [ideas](docs/product/ideas.md)
- [Design direction](docs/design/direction.md) and [flows](docs/design/flows.md)
- [Architecture](docs/engineering/architecture.md), [data and sync](docs/engineering/data-and-sync.md),
  [web app](docs/engineering/web.md), [integrations](docs/engineering/integrations.md), [quality](docs/engineering/quality.md)
- [Self-hosting](docs/operations/self-hosting.md), [handoff](docs/handoff.md)

Read [AGENTS.md](AGENTS.md) and [CONTRIBUTING.md](CONTRIBUTING.md) before contributing.

## Privacy and license

Source is public; the owner's data, credentials and infrastructure details are not.
Examples are synthetic. [MIT License](LICENSE); the bank and operator logos on the map belong
to their owners and are not covered by it.
