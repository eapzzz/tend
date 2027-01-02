# Decision register

Started **2026-11-04** (initial brainstorm); revised **2026-12-08** when the owner
reviewed the plan, renamed the project, simplified hosting, and authorized
implementation. Entries are paraphrased; examples elsewhere are synthetic.

## Confirmed by the owner

| ID | Decision | Consequence |
| --- | --- | --- |
| C01 | Replace Todoist; manually recreate existing tasks. | No Todoist sync or import pipeline. |
| C02 | Fully native APK plus a browser companion on the computer. | Kotlin/Compose on the phone; no WebView or PWA as the phone client. |
| C03 | Access outside the home without VPN. | Service published through the owner's existing tunnel and reverse proxy. |
| C04 | One person initially. | No sharing or multi-user scope. |
| C05 | Material Design 3 is central; tasteful Expressive styling, not overdone. | UI and motion are core work, reviewed on the device. |
| C06 | Detached floating bottom capsule that looks like "Liquid Glass, but MD3". | Translucent, blurred capsule (see [design](../design/direction.md)). |
| C07 | Dark theme, not necessarily pure black. | Dark graphite default. |
| C08 | Detailed visual decisions are delegated to the designer. | Do not ask for references again. |
| C09 | Very fast capture, organization, priorities, subtasks, deadlines, real-time native notifications, widgets and a Quick Settings tile. | Task capture and native integrations are core. |
| C10 | Long-term plans and quick everyday tasks coexist. | No mandatory dates; Inbox, Today, plans. |
| C11 | Wishlist is for larger purchases (phone, monitor, mouse). | No grocery-list module. |
| C12 | Money stays in one account; its Sure balance fills each goal. | Compare each price independently with that balance. |
| C13 | No expenditure planning or money allocation for now. | No buckets, reserves, splits, or funding order. |
| C14 | Rhythms log single occurrences ("when did I last…"). | Event history drives elapsed time and frequency. |
| C15 | Rhythm reminders are optional. | Off by default, per tracker. |
| C16 | Games: Steam progress plus desired HowLongToBeat data. | Honest about what each source can tell. |
| C17 | Homelab stores the shared data; browser editing matters. | Sync and backups are first-class. |
| C18 | Public GitHub repository. | Code is public; data, secrets and host details are not. |
| C19 | Commit in English with Conventional Commits. | See [CONTRIBUTING](../../CONTRIBUTING.md). |
| C20 | Name: **Tend**; repository `eapzzz/tend`. | Replaces the working name "Rytli". |
| C21 | Owner has ADHD: the app must not become a chore or a wall of features, but should still have enjoyable touches. | Calm-by-default principle in the [brief](brief.md). The owner considers a too-strict minimalism also wrong; tune on real use. |
| C22 | Deploy with Docker on the existing homelab Compose setup (Dockge today, possibly Portainer later). | One Compose stack; no Coolify or Kubernetes. The "no Home Assistant" part is superseded by C35. |
| C23 | Web is protected by Cloudflare Access (Google login); the APK sends Access service-token headers configured in its settings. | No separate password system in the app; the server still verifies the Access JWT. |
| C24 | Implementation is authorized (2026-12-08). | Repository moves from planning to building. |
| C25 | Tend copies Structured's iPhone app nearly 1:1 in look and features, keeps every Tend feature, and gets a full web app with real sync (2026-12-18). Personal use only. | Rebuild in stages per the [design](../superpowers/specs/2026-12-19-structured-rebuild-design.md); their logo, icon and artwork are not copied. |
| C26 | Dark theme only, with Structured's blue app colour; no light theme (2026-12-18). | Supersedes C07's graphite and D08's sage accent; black header over a dark sheet. |
| C27 | Navigation: Inbox, Plan, Rytmy, Więcej (Zakupy, Gry, Wgląd), Ustawienia, plus a separate round + button (2026-12-18). | Supersedes D07. The Inbox tab became Zadania with C32. |
| C28 | An AI assistant comes in a later stage, specified by the owner then (2026-12-18). | Not built before that; "AI chat" leaves the deliberately-out list once specified. |
| C29 | Visual direction is native Google Material 3 Expressive, not a copy of Structured's iPhone look (2026-12-20). Dock, fonts and feel borrow from the open-source Zenith app (reimplemented, no code copied); everything else follows m3.material.io. As much motion as fits, native and clean. | Supersedes C25's "look" half and C26: Structured stays the feature reference. Colours come from the wallpaper (dynamic colour) with Structured blue as the fallback seed; dark only stays. The dock is a solid pill, not a blurred capsule. |
| C30 | The day opens at wake-up and closes at bedtime, set per weekday and movable per day, with fixed names "Pobudka" and "Dobranoc" (2026-12-20). Wake-up can follow the phone's next alarm (Daybreak sets one); bedtime is wake-up minus the sleep length (default 7 h 30 min). No alerts for either. Can be switched off. | Replaces the owner's hand-made daily "Pobudka"/"Koniec dnia" tasks, which they delete themselves. |
| C31 | Moments: a task with no length is a point in time (a small circle, "chwila"); 5 minutes is the shortest length. Moments and tasks under 10 minutes get no Live Update (2026-12-20). | Owner's request for quick timestamps; "jednorazowe" read as these short ones. |
| C32 | Tend is a task manager as much as a day planner (2026-12-21). The owner delegated the whole design: the Inbox tab becomes **Zadania** with four views (Dziś, Inbox, Ważne, Nadchodzące) and the projects beside them. | See the [design](../superpowers/specs/2026-12-21-capture-and-tasks-design.md). The Inbox holds only what has no day and no project. |
| C33 | One quick add everywhere: type, Enter, next thought. Words set day, hour, priority, deadline, length and project; chips above the keyboard do the same by tapping. The three creation steps are gone; the full editor is one tap away. | A new thing never needs an hour. The same panel opens over other apps from the tile, widgets, launcher and share menu. |
| C34 | A task can belong to a day without an hour ("Bez godziny"). Priority P1–P3 with a deadline that raises it is the one order used in every list and widget. | Stack above the timeline; drag onto the line, or let Tend fit it into the first gap. "Co teraz?" picks one thing for the time at hand. |
| C35 | (Since C58 only for the web and for a phone not signed in to Librus.) School comes from Librus through Home Assistant, read only (2026-12-21): one computed block from the first to the last lesson held, with substitutions, cancellations and tests; nothing on free days. Never stored as a task. | Supersedes the Home Assistant half of C22. Address, token and entity names live only in the server's `.env`. |
| C36 | The wake-up of a day is remembered and fixed once it has passed; days ahead come from Daybreak's plan. Only alarms between 03:00 and 13:00 count. | Fixes C30, which knew only the phone's next alarm and fell back to the weekly plan after it rang. |
| C37 | Optional morning and evening notes, off by default, silent when there is nothing to say. | Replaces the unused planning-reminder preferences. |
| C38 | Tend hosts [mini-apps](../engineering/mini-apps.md): tools with their own full screen, a tile in Więcej and one common way back (2026-12-26). S4 and S5 wait. | The owner wants one app for everything. The set is compiled in; no plugins. |
| C39 | The first mini-app is Wpłatomaty: where to pay cash into mBank, on a map of all Poland, answered in seconds (2026-12-26). | [Design](../superpowers/specs/2026-12-26-mini-apps-and-cash-machines-design.md), delegated by the owner. Other banks can be chosen; no bank login. |
| C40 | Only machines confirmed for the chosen bank are shown; unconfirmed ones sit behind a switch and an unpublished fee is called unknown. | No invented data, no old lists presented as fresh. |
| C41 | The location is read only while the mini-app is open, never stored, and never sent to anybody, the owner's server included. | Shapes D12. |
| C42 | A mini-app never adds tasks, reminders or notifications by itself. | "Wpłać gotówkę" goes through quick add with a link back to the machine. |
| C43 | A machine is shown where it stands, within a few metres, and different operators' machines are never one entry (2026-12-27). | The owner walks there. Places come from sources, never from the code; what no source has right the owner corrects on the map. |
| C44 | A tile and its screen are one object: opening is a morph, closing the same backwards (2026-12-27). | Replaces the first container transform, whose content jumped and blinked. See [mini-apps](../engineering/mini-apps.md#opening-and-closing). |
| C45 | A machine is marked with the sign of its bank or operator; the ring around it is the fee, a wavy edge means it takes cash in, a plain circle that it only gives it out (2026-12-27). | Replaces the "%" and cash symbols. A sign Tend does not have is a neutral bank symbol. |
| C46 | ATMs are optional and off by default: one switch over the map. A machine that takes cash in and gives it out is one entry (2026-12-27). | Wpłatomaty stays about deposits: the recommendation, the nearest and the tile never turn into ATMs; the best ATM gets a row of its own. |
| C47 | The map can stand up: a button tilts it and houses rise with their mapped height, lit from where the sun is now (2026-12-27). | Asked for by the owner. Flat stays the default, because it is quicker to read; the choice is remembered. |
| C48 | A mall opens as a model with floors, shops and the way to a machine, wherever people mapped its inside (2026-12-27). | Asked for by the owner. The plan is OpenStreetMap's and is called approximate on the screen. Tend says that a floor is unknown rather than guess it; the owner can point it out. |
| C49 | The model grows out of the building on the map and goes back into it (2026-12-27). | Same rule as C44. Zooming in over a mall enters it, zooming out leaves. The walk through the mall plays only when asked. |
| C50 | The [web app](../engineering/web.md) is the whole of Tend on a computer, not a smaller companion: every screen, every edit, offline too, with keys and drag and drop (2026-12-29). | Asked for by the owner, design delegated. The phone app stays native (C02, X01). |
| C51 | The web app keeps the phone's Material 3 Expressive look and adds a lot of small motion: things grow out of what opened them, tasks travel between day, week and month, shapes turn (2026-12-29). | Asked for by the owner. Motion never blocks the next action, and one switch turns it down. |
| C52 | Phone and browser share one accent colour as a synced preference; without a choice it is the deep blue. The scheme follows the 2021 Material tones (2026-12-29). | A computer has no wallpaper colours. A phone that uses its wallpaper keeps doing so. |
| C53 | Wpłatomaty stays on the phone (2026-12-29). | It answers "where do I walk now", which nobody asks a desk computer. |
| C54 | The phone app stays upright (2026-12-30, chosen while fixing bugs, open to the owner's veto). Large screens ignore this. | Sideways the keyboard covered the field being typed in, on every screen with text. |
| C55 | PE from Librus does not count as school (2026-12-30): the server leaves it out, so it neither lengthens the block nor shows up in notes. A "Szkoła" made by hand is never offered for replanning once it is over. | Asked for by the owner. Refines C35. |
| C56 | No hour is suggested before the wake-up of its day, nor in the past: defaults, "Wolna luka", replanning and dragging all start there, and a suggested hour follows when the day changes (2026-12-30). An earlier hour can still be set on the wheel or typed. | Asked for by the owner. One rule in `core` `Day.firstStart`. |
| C57 | "Tryb demo", a switch in Ustawienia on the phone and on the web, fills the screens with a made-up life for showing Tend to others (2026-12-30). The owner's data is neither shown nor changed meanwhile; sync, reminders, widgets and capture over other apps stay with it. Changes made in the demo vanish. | Asked for by the owner. One source, `core` `Demo.kt`. On the phone the switch survives a restart; on the web it lasts as long as the page. Wpłatomaty still shows the real map. |
| C58 | School is an app inside Tend that talks to Librus itself (2027-01-01), through the published Python library [librus-synergia](https://github.com/MichalZaniewicz/librus-synergia), unmodified, with the plain Synergia login. No Home Assistant and no server; the password and session stay on the phone, encrypted. Once signed in there, the phone's plan, widgets and reminders take school from it; the web and a phone that is not signed in keep the server's feed (C35). | The owner wants it to replace the Librus app, and others to be able to use it. A fix upstream is a new version number here instead of a reverse-engineering job. Costs about 21 MB of app size for Python. Unofficial: Librus may break it or forbid it, and the sign-in screen says so. |
| C59 | Librus is asked every 10 minutes during lessons and an hour after, every 20 in the evening of a school day and before one, hourly on free days and every 3 hours at night, and at once when Szkoła opens (2027-01-01). It stops on a refused password or a captcha. | The owner asked for a shorter delay with "smart polling". The library's author advises about 15 minutes; a whole day of this schedule asks less often than that on average. |
| C60 | Tend becomes one app of modules that each work alone on the phone; a server, Home Assistant or Daybreak only add to them (2027-01-01). | The owner wants it for everything he does and for friends who have none of his machines. |
| C61 | Moduły, a shelf in Więcej, says which parts of Tend show (2027-01-01). A new phone starts as a planner with Wgląd and Projekty; Zakupy, Gry, Szkoła and Wpłatomaty wait to be added. Put away means no tile, search result, shortcut or radar entry, and no work in the background; the data stays. The choice belongs to the phone, not to the account. | "Something like plugins and a plugin shop" (the owner). Everything is compiled in: loading code from outside would be unsafe, and a handful of modules does not need it. |
| C62 | A copy of everything is one JSON file (2027-01-01): records, settings, module choices, school goals and the marks on machines; never addresses, passwords or sessions. Once, or the same file every day, wherever Android can write (a drive too). Restoring puts back what the file has, leaves what was added since, and can be undone. | For people without a server the phone was the only copy. Android's own cloud backup stays off: it would take the encrypted secrets, which no other phone can read. |
| C63 | Dom is a remote for the owner's own Home Assistant (2027-01-01). The phone signs in the way Home Assistant's own app does and keeps the key it gets, never the password. It shows a handful of chosen scenes and things, not the whole house, and offers a first choice by itself. One connection, open only while something of Dom is on screen. | The owner wants lamps and the TV under the thumb; Home Assistant's own app is for looking after a house. Works for anyone with Home Assistant, without Tend's server. |
| C64 | Dom opens from four places: its tile, holding "Więcej", a Quick Settings tile and a home screen widget (2027-01-01). No fifth tab. | Quick to reach "without spoiling Tend" (the owner). The same panel in all of them, so there is one thing to learn. |
| C65 | Plain `http://` is allowed only to addresses inside a private network, for Home Assistant and for the server alike (2027-01-01). Checked in code before a key leaves the phone; redirects are not followed. | Most homes reach Home Assistant without a certificate at home. Android's own switch knows no address ranges. |
| C66 | Where the owner's own room controller runs in Home Assistant, lamps and the TV it looks after are switched through it and its routines stand next to scenes (2027-01-01). | Switched behind its back, a lamp would be switched back by a routine in progress. One file, `core` `Room.kt`; other homes never notice. |
| C67 | Pobudka is an alarm clock of the phone's own (2027-01-01): an hour for each weekday, one day differently, naps. It rings without a network, a server or Home Assistant, before the first unlock after a restart, and after the app has died in the middle of ringing. | The owner's alarm was a separate app that needed his server and his bed mat; a friend has neither. His old one stays on until this one has proven itself. |
| C68 | What ends it is a choice: a slider, any QR or bar code, an NFC tag, or getting out of bed as told by a sensor in Home Assistant (2027-01-01). An empty bed is quiet only when the phone is at home, and lying down again within the chosen time rings at once. | "Only the phone rings, optionally a tag or code to scan, and for me the mat" (the owner). |
| C69 | No way of ending it may become a trap (2027-01-01): a code, a tag or a stuck bed gives way to the slider after five minutes, a silent sensor after fifteen seconds, a missing camera at once, and nothing rings longer than an hour. Nor may an hour on the screen stay silent: setting one turns the module on, and the screen says what Android still forbids. | An alarm one cannot stop gets uninstalled; one that does not ring is worse. |
| C70 | Lamps may rise before the alarm (2027-01-01), only those chosen from Dom that can be dimmed. One that is already lit, or that somebody touches on the way, is left alone. "Bez wykręcania się" is off by default: in the last two hours the alarm can then only be moved earlier. | Light wakes more gently than sound. Firmness is for those who ask for it. |
| C71 | The planner takes the wake-ups ahead from Pobudka when it has any, and otherwise as before (C36) (2027-01-01). | One hour, set once. |
| C72 | Wpłatomaty works without a server (2027-01-01): the phone then loads the same lists with the same code and asks the map and the register of addresses only about its surroundings. C41 still holds: the position itself goes to nobody, only the square of the map it lies in. With a server nothing changes. | "Why do the cash machines need a server?" (the owner). A server stays the better version: less to load, positions checked in the whole country, one address asking instead of many. |
| C73 | Pobudka does all that the owner's own alarm did (2027-01-01): Dobranoc, sleep cycles, naps that begin gently, a word in the evening about a weak sensor, and the last alarms to look back at. Nothing of it is needed by whoever only wants an hour. | "I was to have the whole of Daybreak in Tend" (the owner). |
| C74 | Dobranoc (2027-01-01): from a chosen hour until the sunrise, lying down for ten seconds puts the chosen lamps out, a percent a second; getting up for five brings a glimmer, one percent unless chosen otherwise. Lamps that can only be switched go out halfway. A lamp somebody touches on the way is theirs again, and nothing happens during an alarm, or while the phone is not at home. Without lamps it is off. | As the owner's alarm did it, but decided by the phone, so it needs no server of its own. |
| C75 | A nap asks before it insists (2027-01-01): ten gentle minutes, five when two sleep, then the morning's sound. Any hour within twelve. | The owner's two kinds of naps, with nobody's name in the app. |
| C76 | A sensor in numbers counts as stuck only when it has said the very same for five minutes (2027-01-01); until then the slider of C69 does not appear. | A living person on a mat never weighs the same for long, and five minutes of lying there must not be a way out. |
| C77 | While an alarm rings or watches the bed, nothing that could weaken it can be changed: how it ends, its bed, its sound, how long it watches, its module and the sign-in of Dom (2027-01-02). The hours of the coming days still can. "Bez wykręcania się" is gone. | The owner would switch the watching off half asleep and lie down again. He saw no use in forbidding changes in the last two hours before it rings. |
| C78 | Szkoła opens on a timetable: hours down the side, lessons as long as they last, two in a row as one, and the same picture for a day and a week (2027-01-02). An ordinary lesson has no colour and no symbol, so a swap, a cancelled lesson, another room and a test stand out. A test is a paper note stuck on its lesson. A tap unfolds what is worth knowing about the lesson. | Too much asked for attention and the changes did not (the owner). |
| C79 | What is new in Szkoła is one line under its title that unrolls into a history by day: added, changed, gone (2027-01-02). "Przed tobą" lists only days unlike the others, with how far they are. | "A changelog, something unusual, not a whole new screen" (the owner). |
| C80 | Where a school lets no mark count, Tend averages them itself: every mark weighs the same unless the school gave weights, and a corrected one gives way to its correction (2027-01-02). The screen says so. Otherwise the school's own rules stay (C58). | The owner's school publishes no averages and marks every kind as not counting, so all averages were empty. |
| C81 | Attendance is an abacus: a rod for each subject, a bead for each lesson, missed ones pushed to the right past a mark at half (2027-01-02). It and the marks open on the semester that has something in it, so a finished one stays readable until the next begins. | The old screen followed somebody else's design, and on 1 January every count fell to zero. |
| C82 | Versions follow Semantic Versioning 2.0.0 (2027-01-02), in Tend and in every other app of the owner. A number belongs to a release and is counted from its commits; [CONTRIBUTING](../../CONTRIBUTING.md#versions) says what it promises. The first release under it is 1.0.0, tried before as 1.0.0-rc.1. | "We have to use this from today" (the owner), after three versions in two days. Tend is used every day and by others, which is what 1.0.0 means. |
| C83 | Tend is for everybody (2027-01-02): the same signed APK goes to GitHub Releases, to a public F-Droid repository for all the owner's apps (`eapzzz/fdroid` on GitHub Pages) and to his own at home. His phone still takes only the last one, and no trials. | Others should get updates without fetching files. A repository on his machines would open them to the world. |
| C84 | The phone asks Home Assistant for its address at home, and a mat in numbers means a person from 40 % of its heaviest reading (2027-01-02). | Signed in through the internet only, the phone never knew it was at home, so getting up did not end the alarm. Somebody on their side can press a mat with less than half of what they do at most. |

## Selected engineering defaults

Revisable with evidence; record the reason when changing one.

| ID | Default | Rationale |
| --- | --- | --- |
| D01 | Kotlin everywhere it pays: Android app, server, and a shared pure-Kotlin `core` module. | One implementation of the quick-add parser, rhythm statistics, money math and sync DTOs. |
| D02 | Android: Jetpack Compose, Material 3, Room, WorkManager for sync, AlarmManager for reminders, Glance for widgets. | Standard native stack. |
| D03 | Server: Ktor with SQLite (WAL) in a single container that also serves the web app. | One user does not need PostgreSQL; backup is one file; fits a 4–5 GB RAM host. |
| D04 | Sync: per-record last-write-wins with a server sequence cursor (see [data and sync](../engineering/data-and-sync.md)). | A few hundred lines instead of a sync engine; conflicts are rare for one person. |
| D05 | Web companion: TypeScript single-page app served by the server. `core` is Kotlin Multiplatform (JVM + JS), so the browser parses quick-add and expands recurrence with the same code as the phone (revised 2026-12-19, rebuild design §4). | Keyboard-first desktop UI, offline parsing, one implementation of the trickiest logic. |
| D06 | Real-time cross-device updates: Firebase Cloud Messaging data-only "sync now" pings; reminders are always scheduled locally. | Most reliable and battery-friendly push on a Pixel; payload has no personal content. |
| D07 | Four tabs: Tasks, Rhythms, Wishlist, Games. Today lives inside Tasks. | Comfortable capsule spacing. |
| D08 | Graphite surfaces with a restrained sage accent; optional dynamic color. | Matches the dark preference. |
| D09 | Polish-first UI; English code and technical docs. | Owner's language, readable public project. |
| D10 | MIT license. | Simple public licensing. |
| D11 | Maps: MapLibre Native (OpenGL build) with OpenFreeMap vector tiles and a style made from Tend's colours. | Native, no key, no billing, no WebView. Costs about 12 MB of APK, arm64 only in release. |
| D12 | Walking times: the server cuts OpenStreetMap footpaths into 4 km squares, the phone routes on them. | A public router would learn the owner's position and forbids real use; an own router means gigabytes in the homelab. One run gives times to every machine and works offline. |
| D13 | Machine lists: the server reads the public pages of mBank, Euronet and Cashline once a day, keeps the last good set of each and sends the phone numbered changes. | See [integrations](../engineering/integrations.md#cash-deposit-machines). No paid API. |
| D14 | The recommendation counts everything in minutes of walking: 1 zł of fee is 1 minute (2 until 2026-12-27; 5 zł is little for a few hundred); a doubtful holiday or night 20, a Sunday without trade 8, unknown hours 4. | Explainable in one sentence on the card. The weights live in `core` `Pick.kt`. |
| D15 | Web: Svelte 5 and Vite, no component library; `core` compiled to JavaScript for all shared logic. | Material's own web components are in maintenance and lack the expressive parts. Svelte compiles to little code and has transitions built in. |
| D16 | The browser learns about changes from server-sent events (`GET /api/events`), which carry no content, and then pulls. | One direction is enough, it passes Cloudflare, and the browser reconnects by itself. |
| D17 | Shop pages and the Steam search are read by the server for the browser, only from public addresses. | A web page may not read other sites. The check of the address keeps the server from being a way into the home network. |

## Superseded

- Working name "Rytli" (C20).
- PostgreSQL, Fastify/TypeScript API, and a revision/conflict-UI sync protocol
  (replaced by D01, D03, D04).
- An opaque capsule without blur (replaced by C06).
- Savings buckets, reserves, funding order, percentage allocations (C12–C13).
- Five tabs and a separate dashboard (D07).
- Streaks, quantities and duration habits for rhythms (C14).
- "Bez wykręcania się", the last two hours in which an alarm could only be moved earlier
  (half of C70, replaced by C77).
- Todoist synchronization (C01).
- Server-side quick-add parsing for the web (D05, revised 2026-12-19).
- Graphite surfaces, sage accent, Material look, four tabs (C25–C27 replace C05's
  Material emphasis, C07, D07 and D08; the translucent capsule of C06 stays).
- Structured's iPhone look and the blurred capsule (C29 replaces the look half of C25,
  C26 and C06's blur; Structured stays the feature reference).

## Open decisions

| ID | Question | Resolve before |
| --- | --- | --- |
| O01 | Exact Pixel model and OS build; minimum SDK. | First install on the phone. |
| O02 | Firebase project for FCM (owner creates it; config stays private). | Real-time desktop-to-phone updates. |
| O03 | Sure API key and the selected account. | Live balance integration. |
| O04 | Steam Web API key and profile visibility. | Live Steam integration. |
| O05 | HowLongToBeat access versus IGDB time-to-beat data. | Automatic game-length enrichment. |
| O07 | Off-host backup destination. | Relying on Tend as the only copy. |

Resolved: O06 (recurrence edge rules) by §6 of the
[rebuild design](../superpowers/specs/2026-12-19-structured-rebuild-design.md), approved
by the owner on 2026-12-19.
