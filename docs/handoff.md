# Handoff

## Current state

Implementation started on 2026-12-08 (see [roadmap](../ROADMAP.md) for status).
Read the [decisions](product/decisions.md) first: several 2026-11-04 defaults were
superseded (stack, sync, capsule, name).

2026-12-19: the [Structured-style rebuild](superpowers/specs/2026-12-19-structured-rebuild-design.md)
is under way. Stage 1 (0.3) gave `core` (Kotlin Multiplatform), the extended model,
recurrence and the icon catalogue. The owner rejected 0.3's screens as recoloured
0.2 layouts, so 0.4 rebuilt the UI from measurements of the reference recording
(kept local, never committed): `ui/Plan.kt` (day sheet, week grid, month sheet),
`ui/Editor.kt` (editor, three creation steps and its sheets), `ui/Inbox.kt` (gone since 0.7),
`ui/Focus.kt`, `ui/Sheets.kt`, `ui/Type.kt`, and the tab bar in `ui/Shell.kt`.
Repo expands repeating tasks into occurrences. Checked on an emulator only.
0.5 (2026-12-19) added: task alerts and a Live Update for the running task
(`notify/Reminders.kt`, one exact alarm planned from `core` `Alerts`), series
rules on occurrences with this / following / all scope for edits and deletes,
long-press drag to reschedule with the + turning into a trash, the editor growing
out of the tapped pill, Replan (`core` `Replan`), search (`ui/Search.kt`),
notification switches in Settings, Structured headers and plain cards on Wishes,
Games and Stats, and a blue F-Droid listing icon. Checked on an Android 16 emulator
only: whether the Live Update is promoted to a status-bar chip and whether alarms
fire on time on the owner's phone is unverified. Games, Stats and Settings still
use the 0.2 card internals. Not started: widgets, Quick Settings tile, the web
companion rebuild (S4), the assistant (S5).

0.6 (2026-12-20) dropped the Structured copy for native Material 3 Expressive (C29):
`ui/Theme.kt` and `ui/Tokens.kt` build the scheme from the wallpaper or a seed
(material-color-utilities), `ui/Type.kt` uses Google Sans Flex, `ui/Glyph.kt` draws
Material Symbols centred on their em box, `ui/Motion.kt` holds the expressive springs,
and `ui/Shell.kt` has the Zenith-style dock and the morphing + button. Day bounds
(C30) live in `core` `Day` with `data/NextAlarm.kt` reading the phone's next alarm;
moments (C31) are tasks without length. `core` `Recurrence` now keeps one occurrence
per series per day (the duplicate bug). The Live Update in `notify/Reminders.kt` draws
task icons from `notify/Badges.kt`. Every screen was restyled; Settings moved under
Więcej. Checked on an Android 16 emulator only. Unverified: the Live Update chip and
alarm timing on the owner's phone, reading Daybreak's alarm there, the look under the
owner's own wallpaper colours. The owner's old daily "Pobudka"/"Koniec dnia" series
still exist in their data until they delete them.

0.7 (2026-12-21) made tasks the second half of the app ([design](superpowers/specs/2026-12-21-capture-and-tasks-design.md),
C32–C37). `ui/QuickAdd.kt` is the one way to add, also over other apps through
`CaptureActivity`; `ui/TasksHub.kt` holds Zadania, `ui/TaskLine.kt` the shared task row,
`ui/Choices.kt` the day/priority/length pickers, `ui/WhatNow.kt` "Co teraz?" and
`ui/School.kt` the school block and sheet. `ui/Plan.kt` got the day pager and the
"Bez godziny" stack with drag in both directions. `core` has the order (`TaskOrder`,
`NextUp`), `School`, `Wakes` and `DayNotes`; the server reads Home Assistant in
`HomeAssistant.kt` for `GET /api/day`. `widget/` has the Glance widgets, the tile and
the launcher shortcuts. The 0.2 card screens for tasks are gone; Games, Stats and Settings
still use the shared `Kit.kt`. Checked on an Android 16 emulator with synthetic data.
Unverified: live Librus and Daybreak data, widgets and tile on the owner's launcher,
the Live Update chip, alarm timing, and how the wake-up memory behaves with the real
Daybreak alarm. Not started: the web companion rebuild (S4), the assistant (S5).

0.8 (2026-12-26) added mini-apps: read the [guide](engineering/mini-apps.md) first. `ui/mini/` is the frame, `ui/cash/` and `cash/` the
first tool Wpłatomaty, `core` `tend.core.cash` its logic, `server` `tend.server.cash` its data (since 0.13 most of it in `core` too).
The phone needs the server update: without `/api/cash` it says so. `Task.link` is new and
older clients ignore it. Release builds need `--no-configuration-cache` (`publish.sh` has it):
the cache keeps the time-based `versionCode` of an earlier build. Checked on an
emulator with the live lists, in the shrunk release build too. Unverified: the Pixel (120 Hz,
compass, real GPS), whether the machines are really there and accept a deposit on the spot,
and how long the public pages keep their shape.

0.8.1 (2026-12-27): tiles morph into their screens (`ui/Growth.kt`, C44),
machines stand where OpenStreetMap has their branch (`server` `Branches.kt`, C43), the owner can
correct a place (`ui/cash/CashPlacing.kt`, `cash.db` version 2), rules version 2 say that Euronet
takes no BLIK deposit for mBank. The phone and the server can be updated in either order, but the
places and the BLIK rule need the server. Unverified: the morph on the Pixel at 120 Hz.

0.9 (2026-12-27): markers carry the sign of the bank or operator (C45,
`ui/cash/Brand.kt`, `MapArt.kt`), the pin of the chosen machine is one drop-shaped outline, ATMs
can be switched on (C46), different brands on one spot stand side by side (`core` `crowds`).
`cash.db` is version 3 and loads its list anew once; rules version 3 know withdrawals from mBank.
The phone and the server can be updated in either order, but ATMs need the server. Checked on an
emulator with the live lists, also as an update over an older version. Unverified: withdrawal fees
of banks other than mBank (shown as unknown) and how complete OpenStreetMap is in small towns.

0.10 (2026-12-27): the map tilts into a 3D city lit by the real sun (C47, `core` `Sun`),
and about 100 malls open as a model with floors and the way to a machine (C48, C49): `Mall*.kt` in
`ui/cash/`, `core` `Mall.kt`, `server` `Malls.kt`. `cash.db` on the phone is version 4 (the owner's
floor correction). The phone and the server can be updated in either order, but plans need the
server, which looks for the malls within minutes of its update. Checked on an emulator against a local server
with live data: malls with 1 to 5 floors, all gestures, no network, animations off, and the shrunk
release build as an update over 0.8.1. A pinch sent slower than MapLibre's minimum speed does nothing;
a test that spawns `sendevent` per event is that slow. Unverified: the Pixel (120 Hz, memory of its
GPU, compass and GPS near a mall), and whether the drawn way matches the real corridors.

Web (2026-12-29): the browser app of S4 is done and deployed (C50 to C53); read its
[guide](engineering/web.md) first. New in `core`: `jsMain` with `Bridge.kt`. New in `server`: static files with
a strict CSP, `/api/events`, `/api/preview`, `/api/steam`. The image now has a Node stage. The phone app needs no
update for it; its icon font got the few icons the browser uses, which goes out with the next APK. Checked with
made-up data in Chromium and Zen against a local server, and the image's build steps without Docker. The image
builds and runs on the homelab. Unverified: Cloudflare Access (sign-in, an expired session, the event stream through the tunnel) and the
owner's data. Next: S5, the assistant.

Films (2026-12-29): `docs/media/` holds the README's films, previews and screenshots, made with synthetic data in
the dev build on an emulator and a local server. GitHub does not play an mp4 from a repository, so the README links to
jsDelivr, which serves the same files from `main` (cached for up to a week). Filming found three bugs, shipped with 0.11.

0.11 (2026-12-30): a hunt for bugs through every screen of both apps; the commits of that day list them. What changed in
the rules: a series that counts from completion (`afterDone`) shows one open day at a time and moves on from the day it was ticked;
opening or ticking a series anywhere means its next open day (`Repo.occurrence`, web `Palette.svelte`); ticking an
occurrence in the editor never asks about the scope; "1.5 kg" and "1/2 szklanki" are amounts, not dates. The phone app stays upright (C54)
and keeps what is typed through a change of theme or window size, because `MainActivity` and `CaptureActivity` handle those changes themselves.
Everything drawn outside the app takes its project's colour (`coloured` in `ui/TaskLine.kt`), only to draw and never to save.
Checked in a shrunk build on an Android 16 emulator and in Chromium, with made-up data. Unverified: the Pixel.
Known and left: a late `afterDone` day is in Zadania but not in Plan's "czeka" card; a new project with the name of an archived one brings that one back.

0.12 (2026-12-30), first half: the owner's list from Tend itself. PE is left out in `server` `HomeAssistant.kt` (C55), hours start
at the wake-up (C56, `core` `Day.firstStart`), both apps got the same hour picker with 12 lengths and steps of 5 minutes
(`TimeBlock` in `ui/Editor.kt`, web `ui/pick/PickTime.svelte`), and the editor's header scrolls with the page: it used to fold by itself, which on
some tasks pulled the page back before "Usuń zadanie" could be reached. On the web, rows moved twice when a neighbour
appeared (`animate:flip` together with `in:fold`): such lists now use `settle` with the class `folds`, and grids that gain or lose a row use `glide`
(`lib/motion.ts`). Checked in Chromium by measuring every frame and on an Android 16 emulator, with made-up data. The PE rule needs the
server, the rest needs both apps. Unverified: the Pixel, Zen, and live Librus data through the new server.

0.12, second half: demo mode on both (C57) and a sweep of the web's animations. On the phone the screens read
`ui.data` (`data/Shown.kt`: repo, feed, balance, wake-ups), which is the owner's or the demo's in-memory database; `app.repo` and
`app.settings.feed` are always the owner's, so use them only outside the screens. On the web `lib/demo.ts` has the switch. What was wrong with the
animations and the rules that came of it are under "Motion" in [web.md](engineering/web.md). Demo checked on the emulator: on, off, three quick taps,
a restart in demo, a task added in it, the real Live Update meanwhile. Unverified: the Pixel and Zen.

0.13 (2027-01-01, in the F-Droid repo as versionCode 31614212), branch `szkola`, not pushed: Szkoła, the Librus app inside Tend (C58–C60; parts and rules in
[integrations](engineering/integrations.md#librus-from-the-phone)). `Tend.feed` is now the server's feed with Librus' school on top:
read that instead of `settings.feed`. Also fixed: turning the demo off from inside a mini-app left the rest of Tend blank, because its tile
stayed "away" (`ui/Growth.kt`). Checked on an Android 16 emulator: Python and its connection to Librus in the debug and the shrunk
release build, the whole path from signing in to the plan, background checks and notifications with a made-up diary in place of Librus'
answers, every screen, text at 150 %, the transitions frame by frame. Unverified: a real account, hence real answers, writing and sending
messages, attachments; the Pixel.
Then Moduły (C61, `ui/Modules.kt`, `Prefs.hidden`) and copies in a file (C62, `data/Copies.kt`, `ui/CopySheet.kt`). A screen that can be
opened from two places grows out of the one in front: cards in Moduły register in `Seeds.front`. Checked on the emulator: a cleared
phone restored from a file, undoing that, and the daily copy a day later after the app was killed. Unverified: a file on Google Drive.
Then Dom (C63–C66, parts in [integrations](engineering/integrations.md#home-assistant-from-the-phone)): `core` `tend.core.home`, `android`
`home/` and `ui/home/`, a panel over other apps (`PanelActivity`), a widget and a Quick Settings tile. Pieces of Szkoła that Dom needed too
moved to `ui/mini/MiniParts.kt`. A server with a plain `http://` address outside a private network is now refused (C65). Checked on the
Android 16 emulator against a throwaway Home Assistant 2026.12 with a stand-in for the owner's room controller: finding it, signing in with
and without a code, a removed key, the house going down and coming back, lamps, blinds, heating, TV, remote, scenes, an error from a
service, arranging, renaming, the copy, widget, tile, text at 150 %. Unverified: the owner's own house and TV, the Pixel, and the local network
permission of Android 17.
Then Pobudka (C67–C71, parts in [integrations](engineering/integrations.md#the-alarm)): `core` `tend.core.wake`, `android` `wake/`, `ui/wake/`
and `RingActivity`. `Tend.onCreate` opens the data only on an unlocked phone; anything a receiver needs earlier must come from `Wake`, or call
`Tend.open()` after the unlock. Checked on emulators with Android 16 and 17: an alarm from a dead process over a PIN, killed in the middle,
updated in the middle, before the first unlock after a restart, a nap, skipping, one day differently, the last two hours, the right and the wrong code,
volume keys, back, home and power, the five-minute way out, the volume given back, a bed in a throwaway Home Assistant (up, back, the house going down
and returning, an empty bed, the end of the watch), a lamp rising, the module put away, the copy, demo, text at 150 %. Android 17's local network
permission for Dom was checked there too. Unverified: NFC (no emulation), the Pixel, a real bar code on a real tube, a whole night.
Then Wpłatomaty without a server (C72, "Without a server" in [integrations](engineering/integrations.md#cash-deposit-machines)): the readers
of the lists moved from `server` to `core` `src/jvmMain` and the server's `Cash` keeps only what a server does. Both sides read the live pages of
2027-01-01 to the same 14 374 entries. Checked on the emulator with live lists: the first opening in two cities, no network with and without a list,
OpenStreetMap refusing, connecting a server and leaving it. Unverified: the Pixel, mobile data. The homelab's server needs no update for 0.13.
0.14 (2027-01-01, in the F-Droid repo as versionCode 31618137), same branch: Pobudka now does all that Daybreak does (C73–C76, parts in [integrations](engineering/integrations.md#the-alarm)):
`core` `tend.core.wake.Night`, `android` `wake/DuskService.kt`, `NapSheet` and `NightSheet`. `HomeHub.also(who, ids)` replaces the one shared set, because the
alarm, the night and a sheet may now follow a sensor at once. Checked on the emulator with a made-up mat, lamp and battery in a throwaway Home Assistant:
the night beginning with the app closed, lying down, up midway, turning over, up at night, a hand on the lamp, the process killed, the house going down
and returning, the deepest sleep on battery, the hand-over to the sunrise and the alarm, a low battery, a silent mat, an evening without lamps, a nap for
two from gentle to loud, text at 150 %. The release build was put over 0.13 on Android 17: the alarm, the mat, a running nap and the sign-in
stayed, a lamp that only switches went out halfway, and an alarm rang, stopped on getting up and came back in bed. Unverified: the owner's mat and his cloud lamp, a real phone that stops its processor, a whole night.
0.15 (2027-01-02, in the F-Droid repo as versionCode 31659162), same branch. First a crash of 0.13 and 0.14: after a thing of Dom was opened and closed, `Hass.forget()` closed its
connections on the main thread, which Android forbids for a TLS one; the throwaway house had only `http://`. It now runs off
that thread, and the throwaway house has an `https://` address as well. Then the lock of a ringing alarm (C77) and Szkoła anew (C78–C81):
`core` `Timetable.kt`, `android` `SchoolPlan.kt` (day and week), `SchoolNews.kt` (the history) and `SchoolPresence.kt` (the abacus).
Lessons were sorted by their hour as text, so "10:00" came before "8:00"; fixed in `Diary.lessons`. Two cancelled lessons in a row are one
piece of news, and "jutro" in an old one turns into its date (`DiaryNews.told`). Checked on Android 17: the crash
five times over with the release build, the lock on a live alarm with a made-up mat, and every screen of Szkoła with the demo and with a made-up
diary of 20 subjects and double lessons: a break, a lesson going on, a semester over, running and one week old, text at 150 %, no animations,
the transitions frame by frame. Unverified: the owner's own diary on these screens, the Pixel.
1.0.0-rc.1 (2027-01-02), the first numbered by [Semantic Versioning](../CONTRIBUTING.md#versions) and the first outside the owner's home:
`scripts/version.py`, `android/publish.sh` and the repository `eapzzz/fdroid` (its index key is on the owner's computer only, in
`~/.config/fdroid-public`, and needs a backup like the signing key). Branch `szkola` is merged into `main`. Two repairs (C84): `HomeHub.learn` asks `network/url`, which
needs no administrator, and `BedSensor.guess`. Checked on Android 17: signed in by one address, the app listed the
one at home as well; a made-up mat at 850, 418 and 180. Unverified: the same on the owner's phone.
Two alarm clocks on one bed both act, so Daybreak's own dobranoc and this one should not be on together.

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
