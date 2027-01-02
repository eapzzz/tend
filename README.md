# Tend

**Tasks, life rhythms, things to buy, and games to play — calmly, in one place.**

![The day plan in the browser, next to the Today widget on the phone](docs/media/hero.webp)

Tend is a personal organizer: a fully native Android app and the same app for a
computer's browser. The phone works on its own; a small self-hosted server, if you want one, joins
the two. It replaces Todoist with
instant capture, tracks "when did I last…" moments without streak pressure, sets wishes
against a Sure account balance, and keeps a game queue picked from the Steam catalogue.

> **Status (2027-01-02):** both apps work and sync with each other. The interface is in Polish. Szkoła, Dom and
> Pobudka are new and were tried mostly on emulators; the [roadmap](ROADMAP.md) says what is verified.

## Install

Android 12 or newer. Nothing else is needed: no account, no server.

- **With updates:** open **[this link](https://fdroid.link/#https://eapzzz.github.io/fdroid/repo?fingerprint=8CE4B06496470CA566E968349B9F0DBC012CCCA65B3DBF231FB26C33D7E269D1)** on a phone with
  [F-Droid](https://f-droid.org), add the [repository](https://github.com/eapzzz/fdroid) and pick Tend. New versions come by themselves.
- **Only the file:** the newest APK is in [Releases](https://github.com/eapzzz/tend/releases).

Both are the same file with the same signature, so you can change your mind later. Versions follow
[Semantic Versioning](https://semver.org); what that promises is in [CONTRIBUTING](CONTRIBUTING.md#versions).

| Area | Experience |
| --- | --- |
| Tasks | Title + Enter capture, Today and Inbox, projects, tags, priorities, subtasks, separate planned date and deadline, native reminders. |
| Rhythms | One tap logs "done"; see time since last and the typical interval. Reminders optional. |
| Wishlist | Each item's price compared with one Sure account balance. |
| Games | Real games and covers from the Steam catalogue, with status, platform, stars and where you left off. A dice picks tonight's game. |
| Modules | A shelf of parts to add or put away; everything works on the phone alone, with a copy of it all in one file. |
| Mini-apps | Full-screen tools with their own tile. Szkoła: Librus without its app, with a timetable by day and week, a history of what changed, grades with averages and a simulator, attendance, tests and messages. Dom: lamps, scenes, blinds and the TV from your own Home Assistant, also as a panel over other apps and a widget. Pobudka: an alarm clock that rings by itself and is ended by a button, any code in the bathroom, an NFC tag, or getting out of bed, with lamps that go out as you lie down and rise before it, naps, and hours suggested by sleep cycles. Wpłatomaty: the nearest machine that takes a cash deposit to your bank, with the walk, fee and hours; ATMs on request, a 3D city, and mapped malls floor by floor with the way inside. None of them needs a server. |

Design: native Material 3 Expressive in dark, colours from the wallpaper, a
floating dock, and motion that never blocks the next action. Calm by default.

## On the phone

[![A short preview of the phone film](docs/media/phone-film.webp)](https://cdn.jsdelivr.net/gh/eapzzz/tend@main/docs/media/tend-phone.mp4)

**[Watch the whole film](https://cdn.jsdelivr.net/gh/eapzzz/tend@main/docs/media/tend-phone.mp4)** (2 min 33 s, no sound). Widgets, adding by
sentence, the day plan, replanning, focus, school, rhythms, wishes, games and the 3D map.

<p align="center">
  <img src="docs/media/phone-home.webp" width="19%" alt="Today and Add widgets on the home screen">
  <img src="docs/media/phone-add.webp" width="19%" alt="Adding a task by writing a sentence">
  <img src="docs/media/phone-plan.webp" width="19%" alt="The day as a timeline">
  <img src="docs/media/phone-focus.webp" width="19%" alt="Full-screen focus timer">
  <img src="docs/media/phone-rhythm.webp" width="19%" alt="History of a rhythm">
</p>
<p align="center">
  <img src="docs/media/phone-shop.webp" width="19%" alt="Wishes against the account balance">
  <img src="docs/media/phone-games.webp" width="19%" alt="The game queue with covers">
  <img src="docs/media/phone-map.webp" width="19%" alt="3D map with the walk to a cash machine">
  <img src="docs/media/phone-mall.webp" width="19%" alt="Floors of a mall with the way inside">
  <img src="docs/media/phone-colour.webp" width="19%" alt="The app in another colour">
</p>

## In the browser

[![A short preview of the browser film](docs/media/web-film.webp)](https://cdn.jsdelivr.net/gh/eapzzz/tend@main/docs/media/tend-web.mp4)

**[Watch the whole film](https://cdn.jsdelivr.net/gh/eapzzz/tend@main/docs/media/tend-web.mp4)** (2 min 21 s, no sound). Dragging and stretching
the day, moving many tasks at once, editing everything in place, adding Cyberpunk 2077 from
the Steam catalogue, and a task written on the phone showing up on the computer.

<p align="center">
  <img src="docs/media/web-plan.webp" width="49%" alt="The day plan with what is on now">
  <img src="docs/media/web-week.webp" width="49%" alt="The week, zoomed in">
  <img src="docs/media/web-panel.webp" width="49%" alt="Editing a task in the side panel">
  <img src="docs/media/web-games.webp" width="49%" alt="The game library">
  <img src="docs/media/web-shop.webp" width="49%" alt="Wishes on the line of the balance">
  <img src="docs/media/web-stats.webp" width="49%" alt="Insight into finished tasks">
</p>

## Repository

```text
core/      shared Kotlin domain logic (parser, stats, money, sync DTOs)
server/    Ktor + SQLite API and sync, Docker image
android/   native Compose app
web/       the same app for a computer's browser (Svelte), served by the server
docs/      product, design and engineering decisions
```

## Build

Requires JDK 21+, Python 3.13 and the Android SDK (`ANDROID_HOME` or `local.properties`).

```sh
./gradlew test                     # core + server tests
./gradlew :android:assembleDebug   # debug APK
./gradlew :server:run              # local server on :8080 (TEND_DEV_NO_AUTH=true)
```

The web app needs Node 26 as well; see [its guide](docs/engineering/web.md).

Release builds are signed with the key named in the gitignored `local.properties`
(`tend.storeFile`, `tend.storePassword`, `tend.keyAlias`); updates must keep that key.
`android/publish.sh` gives a release its number and puts one APK into GitHub Releases, the public
F-Droid repo and the owner's own at home; `--pre` makes a trial for the public places only. `versionCode` is the build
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
Examples, films and screenshots are synthetic. [MIT License](LICENSE); the bank and operator logos on the map,
game covers and shop photos belong to their owners and are not covered by it.
