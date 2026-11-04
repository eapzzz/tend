# Rytli

**Tasks, personal rhythms, things to buy, and games to play.**

Rytli is a planned personal organizer with a native Android app and a companion
web app, backed by a self-hosted service. Its priorities are instant capture,
thoughtful Material Design 3, purposeful motion, and ownership of personal data.
The name suggests the rhythm of everyday life.

> **Status: planning foundation, 2026-11-04.** There is no application build,
> deployed service, or working integration yet. This repository records the
> product decisions and handoff for subsequent implementation work.

## The product

| Area | Intended experience |
| --- | --- |
| Tasks | Replace Todoist with rapid capture, projects, tags, priorities, subtasks, separate planned dates and deadlines, recurrence, and native reminders. |
| Rhythms | Record when something last happened and see elapsed time and frequency, with optional reminders. |
| Wishlist | Compare larger purchase prices with the balance of a selected Sure account. |
| Games | Maintain a curated backlog with Steam playtime and achievements; investigate HowLongToBeat enrichment. |

The initial owner uses a Google Pixel and reports Android 17. The phone client
must be a native APK, and the computer client must work in a browser. Both use
the same private data through a homelab service reachable without a VPN.

The visual direction is dark graphite rather than pure black, restrained
Material 3 Expressive, carefully designed animations and haptics, and a floating
capsule at the bottom. Concrete visual choices are delegated to design work.

## Start here

- [Polskie podsumowanie ustaleń](docs/pl/ustalenia.md)
- [Product brief](docs/product/brief.md)
- [Requirements and acceptance criteria](docs/product/requirements.md)
- [Decision register: confirmed, selected defaults, and open](docs/product/decisions.md)
- [Design direction](docs/design/direction.md) and [user flows](docs/design/flows.md)
- [Architecture](docs/engineering/architecture.md) and [data and synchronization](docs/engineering/data-and-sync.md)
- [Integrations and their limits](docs/engineering/integrations.md)
- [Roadmap](ROADMAP.md) and [agent handoff](docs/handoff.md)
- [Full documentation index](docs/README.md)

## Contributing

Read [AGENTS.md](AGENTS.md) and [CONTRIBUTING.md](CONTRIBUTING.md) before working.
Use English Conventional Commits. Current checks need Python 3.10 or later:

```sh
python3 scripts/check_docs.py
git diff --check
```

There are no Android, web, or server setup commands yet. Do not mistake the
proposed architecture for implemented software.

## Privacy and license

The source is public; the owner's service, credentials, financial records,
tasks, and activity history remain private. Examples in these documents are
synthetic. This repository uses the [MIT License](LICENSE).
