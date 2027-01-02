# Integrations

Research baseline: **2026-11-04**, updated **2026-12-08**. No owner account or
credential has been connected yet.
References are collected in [sources](../research/sources.md).

## Sure

**Goal:** read a selected account balance for independent purchase-price coverage.
The owner's Sure runs as a Compose stack on the same host; the Tend server reads it
over the shared internal Docker network, so no Sure endpoint needs to be public.
The current upstream OpenAPI describes account/balance resources and API-key
authentication. This does not establish what the owner's installed version supports.

Before implementing a live adapter:

1. Discover the installed version and supported read endpoints without exposing
   private configuration in issues or logs.
2. Confirm the actual account response, currency, balance meaning, and freshness
   fields. Select the owner's intended cash account.
3. Use a read-only credential/scope where supported; keep it on the Tend service.
4. Normalize exact money amounts and source/fetch timestamps into a balance snapshot.
5. Exercise success, stale data, unavailable service, revoked credentials, and
   mismatched currency using safe fixtures before live acceptance.

Fetch in the background or through a coalesced explicit refresh, with rate-aware
caching. Do not turn rendering a wishlist into a burst of Sure requests. Read only
what the comparison needs; bank transaction import is not required for the first version.

No budget inference, savings allocation, balance mutation, bank transfer, or
transaction creation is part of this adapter. The UI says the reported balance
covers an item's price; it does not guarantee that all ordinary expenses are covered.
Do not present a fetch timestamp as proof of a recent underlying bank import.

## Steam

**Goal:** enrich a curated queue with available library metadata, playtime, and
achievements. The Steam interfaces expose owned-game and achievement operations;
available data depends on the profile, game, and usable credentials.

- Keep provider app IDs separate from Tend game IDs. Match explicitly and provide
  a correction path for editions, remasters, and similarly named games.
- Use supported user-facing Web API access. Do not require publisher-only access
  or ship a service API key in the APK/browser bundle.
- Refresh in background batches and cache. A failed refresh leaves the user's
  queue, game status, and notes intact.
- Display unavailable/private/unsupported data distinctly from a real zero value.
- Treat playtime as provider-reported time and achievements as unlocked counts.
  Neither is a universal story-completion percentage.
- A "completed" game status is the owner's decision unless a future, explicitly
  supported game-specific integration establishes another reliable signal.

No game launching, Steam authentication manipulation, or writing achievements is
planned. Exact profile setup and API response behavior require live verification.

## HowLongToBeat

**Desired outcome:** show distinct main-story, extras, and completionist estimates.
Research found community wrappers. An official public API contract was not verified,
and the website could not be inspected through the research browser's access policy.
This is uncertainty, not proof that automation is forbidden or guaranteed to work.

Before selecting an automatic adapter, verify current access conditions, permitted
use, attribution, caching, and a maintainable data path. Do not bypass access controls
or build core task functionality around a changing website endpoint.

Alternative to evaluate first: IGDB (Twitch developer credentials) publishes
time-to-beat estimates and cover art through an official API; check its current
terms and data quality before choosing.

Preserve a source-link/manual-duration path if automation is unavailable. Keep the
source, estimate type, and freshness identifiable. Validate game and edition matching.
Never display `playtime / HLTB duration` as measured campaign completion or a reliable
remaining-time estimate. Automated HLTB delivery remains conditional until verified.

## Todoist

No integration in the initial scope. The application replaces Todoist and the owner
will manually recreate existing tasks. Do not implement OAuth, a two-way sync,
or an import subsystem as bootstrap work.

## Android notifications and reminders

Use native notification channels with appropriate actions and a clear permission
request at the point of need. Store reminder intent durably. Local reminders for
known records should work without network access when OS permissions allow them.

Exact alarm scheduling and notification delivery have distinct permission and
platform constraints. Choose APIs based on current Android requirements and app
eligibility; do not assume unrestricted exact-alarm access. Reconcile scheduling
after reboot, time/date changes, synchronization, edits, completion, and permission
changes. Check current force-stop and battery-management behavior on the real phone;
do not promise delivery under every OS suppression state.

WorkManager is for background synchronization, not a substitute for an exact
user-selected reminder time. Prompt desktop-to-phone updates use FCM data-only
"sync now" pings (no personal content) and need connectivity. A change made while the phone is unreachable cannot
be locally scheduled until received.

Completion and snooze actions must operate on a stable occurrence, tolerate repeated
delivery, and update the same local data used by the app and widgets.

## Librus, from the phone

Serves the mini-app Szkoła (C58, C59, C78–C81). The chain, from the outside in:

| Part | Where |
| --- | --- |
| [librus-synergia](https://github.com/MichalZaniewicz/librus-synergia) and its dependencies, pinned | `android/requirements.txt`, built in by Chaquopy (Python 3.13) |
| The door: one account, one event loop, JSON in and out, errors reduced to one word | `android/src/main/python/tend_librus.py` |
| Calls from Kotlin; Python starts with the first one | `android` `school/Librus.kt` |
| Account, stored diary, news, checks | `android` `school/SchoolBook.kt` |
| When to check, notifications | `android` `school/SchoolPoll.kt`, `core` `Polling` |
| Averages, forecasts, attendance, the timetable and its changes, test material, what is new, the made-up diary | `core` `tend.core.school`, with tests |
| Screens | `android` `ui/school/` |

- **Taking a new version of the library:** change it in `requirements.txt`, run
  `scripts/librus_sample.py` (its header says how), then `./gradlew :core:jvmTest`. The script fills
  every class of the library and `LibrusShapeTest` reads the result, so a renamed field fails there
  and not on somebody's phone.
- A quick check is about ten requests, a full read about 35. A full read happens when the quick one
  found something, when the owner asks, and every six hours.
- No text of an exception leaves the Python file: it could hold an address with a session.
- The rules for averages and forecasts follow the same author's
  [ha-librus-synergia](https://github.com/MichalZaniewicz/ha-librus-synergia) (MIT).
- The library has no field with a school's own average, only whether a kind of mark counts and its weight.
  When nothing counts, `Diary.ownAverages` is true and `Marks` follows C80.
- To look at the screens with a school of another shape, put a made-up `diary.json` (the serialized `Diary`) into
  `files/school/` of the debug build, set `login` and a far future `at` in its `school` preferences, and take
  the emulator off the network, so that nothing can ask Librus.
- The build needs a Python 3.13 on the computer. When it is not on the path, name it in
  `local.properties`: `tend.python=/path/to/python3.13`.
- Excusing absences is left out: the app only shows what waits for it.

## Home Assistant, from the phone

Serves the mini-app Dom (C63–C66). Tend's server has no part in it.

| Part | Where |
| --- | --- |
| What a thing is, what it can do and how to ask for it; addresses; the first choice; words | `core` `tend.core.home`, with tests |
| Sign-in, keys and the WebSocket | `android` `home/Hass.kt` |
| State for the screens, wishes not yet confirmed, when to connect | `android` `home/HomeHub.kt` |
| Looking around the home network (mDNS) | `android` `home/Finder.kt` |
| Screens and the panel | `android` `ui/home/`, `PanelActivity.kt` |
| Widget and Quick Settings tile | `android` `widget/HomeWidget.kt` |

- **Sign-in** is Home Assistant's own login flow, with the code from an authenticator when the account
  asks for one. The refresh token is stored encrypted; signing out gives it back. Somebody removing it
  in Home Assistant shows as "Home Assistant wylogował Tend", and the arrangement survives.
- **The client id is `https://eapzzz.github.io/tend`.** Home Assistant shows it in the list of keys.
  It is only a name: nothing is loaded from there.
- **One WebSocket** brings states and carries wishes. It opens when a screen, the panel or the widget
  needs it and closes six seconds after the last one is gone. The widget therefore shows the last
  known state, and a tap on it reads the real one before switching.
- **A tap shows at once** and waits for the house to agree: six seconds for a lamp, thirty for a
  blind. Without an answer it goes back and says "nie odpowiada".
- **Android 17** asks for the local network permission; Dom asks for it when it is first needed.
- To try it without a house, use "Tryb demo" (`home/DemoHome.kt`), or a throwaway Home Assistant with its
  `demo` integration. From the emulator the computer is `10.0.2.2`.

## The alarm

Serves the mini-app Pobudka (C67–C71, C73–C77). It needs nothing outside the phone; the bed and the lamps come through Dom.

| Part | Where |
| --- | --- |
| The week, one day differently, what may be changed when, which sensor can be a bed | `core` `tend.core.wake.WakePlan`, with tests |
| One alarm from its first second to its last: loud, quiet, watching, over | `core` `tend.core.wake.Ring`, with tests |
| The night: from when to when, what the lamps do, sleep cycles | `core` `tend.core.wake.Night`, with tests |
| Setting Android's alarms, what is kept | `android` `wake/Wake.kt`, `wake/WakeReceiver.kt` |
| The ringing itself: a foreground service asking `Ring` twice a second | `android` `wake/WakeService.kt`, `wake/Voice.kt` |
| The night itself: hears the bed, sets the lamps, asks after the battery | `android` `wake/DuskService.kt` |
| The screen over the lock screen, the camera and the tag | `android` `RingActivity.kt`, `ui/wake/` |

- **Two alarms in Android**: `setAlarmClock` for the hour itself, which also keeps the phone from sleeping too deeply
  before it, and an earlier exact one for the lamps and for reaching the bed. A third, moved forward while it
  rings, starts the service again should the process die.
- **The night** is a foreground service of the kind `connectedDevice`, from its hour until the sunrise. It keeps the phone
  awake only while something is about to happen (and on a charger, where it costs nothing); otherwise the processor sleeps
  and Home Assistant's next word on the open connection wakes it. An exact alarm every five minutes (nine in deep sleep)
  starts it again should Android have ended it or the phone have just come home. Without lamps it runs for a few seconds at
  21:00, to read the battery of the sensor's device.
- **The lock** (C77): while `Ring` rings or watches, `Wake.keep()` takes only a plan whose `sameAlarm()` holds. Putting the
  module away does not end the ring, and Dom refuses to sign out.
- **Lamps** get one command a second, a percent each, because not every lamp knows transitions. A cloud lamp reports up to
  ten steps late; further off than that is somebody's hand.
- **Before the first unlock** only device-protected storage is open. `Wake` and `RingActivity` may use nothing else;
  `Tend.open()` does the rest after the unlock. The chosen sound may be out of reach then, so `Voice` falls back to
  the system's alarm and at last to a beep.
- **Sound from the background on Android 17** is allowed to an alarm (`USAGE_ALARM`, exact alarm, foreground service of
  the kind `mediaPlayback`). To check: `adb shell cmd audio set-enable-hardening enable`, let it ring, and look for
  `mutedState:none` in `dumpsys audio`.
- **The code** is kept as a SHA-256 of its text, the tag as its number. Pictures from the camera are read in memory and
  never kept. The picture is cut to what is seen on screen, in 1080 lines and twice enlarged: a bar code on a tube is
  3 cm wide and a phone cannot focus closer than a hand.
- **At home** means Home Assistant answers at an address inside a private network. Anywhere else an empty bed says
  nothing about the owner.
- To try the camera in the emulator: `-camera-back virtualscene`, and a code placed in front of it in
  `emulator/resources/Toren1BD.posters`. NFC has no emulation.

## School and wake-up (Home Assistant)

Only for the web and for a phone not signed in to Librus (C58).


`GET /api/day` returns `DayFeed` (`core` `School.kt`): school days with lessons and
their changes, announced tests, wake-ups by date, a status and the fetch time. The
server reads two calendars and one sensor from Home Assistant with a long-lived token
of a non-administrator user, caches for five minutes and keeps the last good answer as
`stale`. The phone caches the feed and draws the school block from it; nothing is
stored as a task or synced. Setup: [self-hosting](../operations/self-hosting.md).

## Cash deposit machines

Serves the mini-app Wpłatomaty (C39–C49, C72). Checked against the live pages on 2026-12-27;
one load gave 16 639 machines: 10 097 that take cash in and give it out, 83 that only take it
in, 6 459 that only give it out.

| Source | Gives | Limits |
| --- | --- | --- |
| [mBank machine map](https://www.mbank.pl/placowki-bankomaty/?tab=wplatomaty) | every machine mBank lists: network, device number, position, whether it takes cash in, gives it out or both | the bank prints its own "as of" date; hours are often only "when the building is open" |
| [Euronet locator](https://euronet.pl/wyszukiwarka/) | the same flags, hours for each weekday | no live status |
| [Cashline locator](https://www.cashline.pl/znajdz-wplatomat/) | hours, place inside, a working or not flag | the only status any source publishes |
| OpenStreetMap through Overpass | bank branches and all mapped cash machines (weekly), hours of shops and malls (weekly), malls mapped room by room (weekly), footpaths and the plan of one mall (on demand) | ODbL; credit is shown on the map and in settings |
| [State register of addresses](https://www.geoportal.gov.pl) (GUGiK) | where an address really is, to check the positions above | knows about six in seven of the addresses as the lists write them |
| [Photon](https://photon.komoot.io) | streets and places by name | gets the typed text and the area rounded to about 10 km |
| [OpenFreeMap](https://openfreemap.org) | vector map tiles, straight to the phone | sees which areas are viewed, like any map |

The operators' pages are public but carry no open licence. Each is loaded at most once a
day for private use, the lists are never committed or passed on, and a source whose terms
forbid it is left out: Planet Cash's own locator is not used, so its machines are only as
fresh as mBank's list. No access control is worked around. Tests use invented machines.

**Loading** (`core` `Collector.refresh`, on the server): fetch, parse, check, keep as that source's last good
set, merge, compare, number the changes.

- Runs daily, only while the phone has asked within two weeks. "Odśwież teraz" may repeat
  it after half an hour.
- A result is refused when it is under a fixed floor or under 70 % of the last good count,
  unless the two previous days agreed on the smaller number. The last good set stays and
  the source shows as stale. A changed page fails to parse and counts the same way.
- One machine is one operator device number (`itcard:RNET2242`). Several at one address stay
  several; the phone shows them as one place only when they stand within 30 m of each other and
  belong to the same operator or bank. A bank's kiosk and another operator's machine in one
  mall are two entries, and the details name what stands next to it. The operator's hours win over the bank's.
- Nobody publishes an open list of the machines of PKO BP, Bank Pekao and Bank Millennium, so
  those come from OpenStreetMap, without an address and mostly without hours. It knows about
  half of them. One within 100 m of a listed machine of the same bank is taken for that machine
  and left out.
- A machine that disappears is removed only when it is still missing from a good load at
  least 12 hours after it was first missed.
- Positions are checked. Some machines are drawn kilometres away from their own address,
  among them two free mBank ones. The server asks the state register of addresses
  about each address once, eight at a time (some ten minutes for the first load). The list is
  right when a shop of the same name stands at the drawn place in OpenStreetMap, or when the
  register has the same number of a street called alike there (one town can have two of them).
  Otherwise a machine over 2 km off is put at its address, and one 600 m to 2 km off stays, is
  marked as doubtful and loses to a surer one: at that distance either of the two can be wrong.
  On 2026-12-26: 9693 machines, 8225 with an address the register knows, 97 % of those within
  250 m of it, 35 moved, 43 doubtful. OpenStreetMap has all 35 addresses where they were moved to.
- When two lists draw one machine more than 100 m apart, the one nearer to the registered
  address wins.
- An address is only a building, and a mall is a big one. So a machine that stands in a bank's
  branch takes the place where OpenStreetMap has that branch (`Branches.kt`): first by the
  machine's own number, else the branch of the same bank at the same address, else the nearest
  one within 60 m. The floor comes along when it is mapped. mBank's machines always stand in a
  branch; for other networks the name of the place has to say so.
  On 2026-12-27: 1 566 machines moved more than 5 m, 554 more than 20 m, 80 more than 100 m.
- Shops without hours are matched to OpenStreetMap by name within 250 m and marked so.

**Sync:** `GET /api/cash?since=<n>` answers with machines changed after change `n`, ids that
are gone, sources with dates, and the rules. The phone asks at most every six hours when the
mini-app opens and once a day in the background, for two weeks after its last use. It keeps
its list when the server is unreachable or lost a source.

Since 0.9 the phone asks with `&atms=1`. Without it the server leaves out machines that only
give cash, because an older phone would take them for deposit machines.

**Without a server** (C72) the phone runs the same `Collector` (`gather`, files and network in
`android` `cash/Alone.kt`) and hands the finished list to the same database:

- The banks' three lists come first, side by side, and are on the map within seconds. Each is loaded at
  most once a day: when the mini-app opens, or in the background on Wi-Fi. Together they are about
  0.9 MB; a list that failed is tried again at the next opening.
- OpenStreetMap is asked only about a box of some fifty kilometres around the owner (`Overpass.around`),
  again after a week or in another town. That takes a second and one to three megabytes; the same questions about
  the whole country took 30 MB. So the PKO BP, Pekao and Millennium machines, which only the map knows, show
  up around the owner, not in all of Poland.
- The register is asked about the 200 nearest addresses within 10 km, each once.
- Footpaths are 1–2.5 MB for a square in a city centre, kept for 60 days. One of Overpass' two machines packs its
  answers and the other does not (14 MB for the same square), so the phone asks the first one first.
- Overpass is a free service with fair-use limits. On 2027-01-01 some fifty large questions within an hour of testing ended in
  refused connections for the whole address, the home server's included. The phone therefore keeps quiet for
  five minutes after a refusal and shows walks as estimates. Test with saved answers, not with fresh installs in a loop.
- Connecting a server later starts with its whole list; disconnecting goes back to this. Favourites, notes and
  corrections stay through both.

**Corrections.** No open source has every branch right: some stand at the wrong entrance of
the right address in all of them. "Popraw miejsce na mapie" lets the owner put the pin where the
machine is. It stays on the phone and survives every refresh; it is ignored only when the lists
put the machine more than 3 km away. A branch added to OpenStreetMap comes in with the weekly
load. Google's places are not used: they need a billed key and may not be kept in such a list.

**Rules** live apart from the machines in `cash-rules.json`: which network each bank
accepts for a deposit, what a withdrawal costs (`withdraws`, where "*" is every other network), how
sure that is, and the fee for each account; `freeFrom` is the amount from which it costs nothing. A newer file at
`/data/cash-rules.json` wins without a new image. The server compares the newest tariff on
mBank's page with the one the rules came from and marks them as outdated; it never guesses
a fee. A fee nobody publishes is shown as unknown.

**Walking times** are computed on the phone. `GET /api/cash/paths/{x}/{y}` returns the
footpaths of one square of about 4 km, cut from OpenStreetMap, cached for 45 days on the
server and 60 on the phone. The position is read only while the screen is open and never
leaves the phone; the server learns the squares.

**Malls** (`Malls.kt`, `core` `Mall.kt`). Once a week the server asks OpenStreetMap for every
room drawn with `indoor=*` in Poland, joins neighbours into buildings and keeps those with at
least 12 shops. On 2026-12-27 that gave 106 malls, 100 of them with a machine. The list goes
along with `GET /api/cash` (`malls`). `GET /api/cash/malls/{id}` returns the plan of one: rooms,
halls, stairs, escalators, lifts, doors and mapped machines for each floor, in decimetres from
the middle. The server keeps a plan and draws it anew after 14 days; the phone keeps its own copy.
Only malls from the list are drawn, so the route cannot be used to query arbitrary areas.

- The floor of a machine comes from the owner's correction, else from the same machine on the
  plan, else from the note in the lists or the room of its bank or shop. A floor known only from
  another machine of that operator nearby is called probable. If nothing tells it, the app says
  so and draws no way to it.
- The way inside is searched on the phone, on a 1 m grid of the halls, with stairs, escalators
  in their direction and lifts between floors; "Tylko windą" leaves only lifts.
- Plans differ a lot. In a check of 12 malls some had a way to every machine and some to none,
  because halls or stairs are not drawn there. Mapping them in OpenStreetMap fixes it.
- An older phone ignores `malls`; a newer phone with an older server shows no plans.

## Android entry points

- **Quick Settings tile:** a compact frequent action, initially task capture.
  Respect lock-state and current activity/dialog launch restrictions. This is the
  top pull-down panel mentioned by the owner.
- **Home-screen widgets** (Glance): "Dziś" shows the current or next thing and the rest
  of the day with working checks; "Dodaj" opens quick add. They redraw when their
  content changes, at every start and end on the line, and at midnight. Consider rhythm
  widgets later.
- **Launcher shortcut and share target:** quick capture from the launcher or shared
  text/links. Preserve the source link without making remote fetching mandatory.

Tiles and widgets have different APIs and capabilities. Do not represent a tile as
an arbitrary full interactive widget in the system panel. Validate their real
behavior and appearance on the target Pixel rather than only in mockups.
