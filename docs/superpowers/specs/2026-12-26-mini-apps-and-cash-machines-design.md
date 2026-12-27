# Mini-apps, and the first one: Wpłatomaty

Status: design by the assistant, delegated by the owner on 2026-12-26; built the same day
and updated here where the result differs. Nothing is published or deployed without a
separate go-ahead. How to add a mini-app: [guide](../../engineering/mini-apps.md).

## 1. Why

Tend is meant to become the owner's app for everything. That needs a predictable way to
add a tool without touching the planner. The first tool solves a real errand: the owner
banks with mBank, regularly has cash to pay in, and no longer has a usable map of the
machines that accept it. Standing on the street, the answer has to come in seconds:
where, how long on foot, is it free, will it still be open, how do I get there.

## 2. Goals and limits

- A new mini-app is one file with a screen and one entry in a list.
- Inside, a mini-app owns the whole screen; the way back to Tend is the same everywhere.
- Only machines that really take a deposit to the chosen bank. Unknown is shown as unknown.
- The list of machines updates itself; a broken source never empties it.
- Walking times follow streets and bridges. An estimate is marked as one.
- Useful without network, server, location permission or map.

Not goals: a plugin system, bank login, live machine status (no source publishes it),
background location, automatic tasks or notifications.

## 3. Approaches

### Mini-apps

| | Approach | Trade-off |
| --- | --- | --- |
| A | One more `Route` per tool, as Games and Wishes have. | No new idea, but tile, search, shortcut and dock rules are repeated in four files. |
| B | Separate Gradle modules or dynamic features. | Real isolation; far too much ceremony for one person's app. |
| **C (pick)** | One `Route.Mini` plus a registry entry that holds what the shell needs to know. | The shell never learns a tool's name; a tool is ordinary Compose code. |

### Map

| | Approach | Trade-off |
| --- | --- | --- |
| A | Google Maps SDK. | Best data; needs a key and billing account, and its dark style is only partly ours. |
| B | osmdroid or raster tiles. | Simple, but blurry labels, a light look and no smooth rotation or zoom. |
| **C (pick)** | MapLibre Native with OpenFreeMap vector tiles. | Free, no key, BSD licence, GPU rendering, and the style is built from Tend's own colours in code. |

### Walking times

| | Approach | Trade-off |
| --- | --- | --- |
| A | A public router (OSRM or Valhalla demo servers). | Least code; sends the exact position to a stranger on every search, and demo servers forbid real use. |
| B | Our own router in the homelab. | Private; another service with gigabytes of data to keep. |
| **C (pick)** | The server cuts OpenStreetMap footpaths into tiles of about 4 km; the phone computes the routes. | One Dijkstra run gives times to every machine at once, works offline, and the exact position never leaves the phone. |

## 4. The mini-app system

`ui/mini/MiniApp.kt`:

```kotlin
class MiniApp(
    val id: String, val title: String, val glyph: String, base: Color, val shape: RoundedPolygon,
    val words: List<String>,                    // global search
    val line: (Tend) -> String,                 // second line of the tile; cache only, never a sensor
    val shortcut: String? = null,               // launcher shortcut label
    val screen: @Composable (MiniNav) -> Unit,
)
```

- **Więcej** lists the built-in tiles and the registry together, two per row. With an odd
  count the last tile spans the row in a lower, wide form.
- **Opening**: the tile becomes the screen (2026-12-27, C44; before, a plain container
  transform). Its icon turns into the back button and its name leaves. The dock and the +
  leave. Inside, the mini-app draws edge to edge, also behind the system bars.
- **Back to Tend** is one component, `MiniHome`: a round button with an
  arrow in the top left corner, where the tile's icon lands. System back closes the mini-app's own levels first, then shrinks the
  screen back into its tile, following the finger with predictive back. Więcej is kept
  below, so its scroll position survives.
- **Search** finds a mini-app by its words. **Deep link**: `mini/<id>[/<path>]`, used by the
  launcher shortcut and by tasks.
- **Lazy**: nothing of a mini-app is created before it opens. Its database is a separate
  file, its map engine starts inside its screen.

## 5. Data

### Sources

Checked on 2026-12-26. Each page is public and is loaded once a day like a visitor would.

| Source | Gives | Limits |
| --- | --- | --- |
| [mBank branch and machine map](https://www.mbank.pl/placowki-bankomaty/?tab=wplatomaty) | every machine mBank lists, with network, device number, coordinates | hours are often only "in the opening hours of the building"; the bank prints its own "as of" date |
| [Euronet locator](https://euronet.pl/wyszukiwarka/) | Euronet machines, deposit flag, hours for each weekday | no live status |
| [Cashline locator](https://www.cashline.pl/znajdz-wplatomat/) | Cashline machines, hours, a working or not flag, place inside | the only source with a status flag |
| State register of addresses (GUGiK) | the position of an address, as a second opinion | free public service; asked once for each address |
| OpenStreetMap through Overpass | opening hours of shops and malls, footpaths | ODbL, attribution required |

Planet Cash's own locator is not used: its terms forbid copying the data without written
consent. Its machines come from mBank's list and are as fresh as that list.

### Pipeline (server)

`fetch → parse → guard → keep as the source's last good set → merge → diff → numbered changes`

- **Guard.** A result is refused when it is under a fixed floor or under 70 % of the last
  good count. The last good set stays and the source is marked stale. A smaller count is
  believed after three days in a row agree.
- **Removal.** A machine leaves only when it is still missing from an accepted run at least
  12 hours after it was first missed.
- **Identity.** The operator's device number: `itcard:RNET2242`, `cashline:222502`,
  `euronet:RCWX0W8K`. Euronet machines in mBank branches change their fourth character over
  time, so theirs is left out. Several machines at one address stay several machines.
- **Merge.** The same machine on two lists becomes one, with both named as sources. The
  operator's hours and position win over the bank's.
- **Position.** Checked once against the state register of addresses; a machine drawn more
  than 2 km from its own address is put at the address, one 600 m to 2 km off is marked as
  doubtful. A shop of the same name at the drawn place, or the same address there in another
  part of the town, settles it for the list. Since 2026-12-27 a machine in a bank's branch
  stands where OpenStreetMap has that branch, with its floor, and the owner can correct a
  place on the map (C43, [details](../../engineering/integrations.md#cash-deposit-machines)).
- **Delta.** Each change gets a growing number; the phone asks for everything after the
  last number it has. Deleted machines are sent as ids.
- **Storage.** Its own SQLite file, outside the personal backups: it can be rebuilt.
- **When.** Daily, and only while someone uses it: a server nobody has asked in two weeks
  stops fetching.

### Rules (separate from the machines)

`server/src/main/resources/cash-rules.json`, or a newer `/data/cash-rules.json` that wins
without a new image. For each bank: accounts, and for each network whether it is accepted
(`yes`, `maybe`, absent) and the fee for each account. The server compares the date of the
newest tariff on mBank's page with the one the rules were written from, and marks the
rules as outdated instead of guessing.

mBank, from the tariff valid from 2026-10-22: own machines, Planet Cash and Cashline are
free for every account. Euronet costs 0.2 % (at least 2 zł) on eKonto możliwości and 0.5 %
(at least 5 zł) on eKonto do usług; it is free on Junior and Intensive.

Shown by default: mBank, Planet Cash, Planet Cash machines of ING, Cashline, Euronet.
Hidden behind a switch: machines of other banks that mBank lists without saying that a
deposit to mBank works or what it costs.

### Hours

A place has week hours, "open around the clock", or nothing. Shops are matched to
OpenStreetMap by name within 250 m; hours found that way are named as such. Public
holidays and Sundays without trade turn "open" into "sprawdź", because no source says
what a given shop does that day. The same doubt, and the night, count against machines
whose hours nobody gives.

## 6. Choosing

Every option costs minutes: the walk, plus a minute for each złoty of the fee (2 until 2026-12-27), plus a few
for things that may go wrong (unknown fee, unsure hours, closing soon after arrival). A
doubtful holiday costs 20, so a machine open for sure wins unless the other is much closer.
A favourite gets a small bonus. Closed on arrival and reported as broken never win. The
screen always offers the truly nearest machine too, and says in one sentence why it was not
picked: "2 min dalej niż najbliższy, ale oszczędzasz 2 zł prowizji". When the recommended
one takes a fee, the best free one within 20 more minutes gets its own row.

Machines of one operator or bank within 30 m are one place on the map and in the list, with
each machine in the details. Until 2026-12-27 the same address or name was enough, which hid a
bank's kiosk behind another operator's machine in the same mall.

Times appear in two steps: at once from the straight line, marked "ok." and an estimate,
then replaced by the route. The order changes once, when the routes are ready, and never
under a finger.

## 7. Screen

- Full-screen map, dark and built from Tend's surfaces. Machines are round markers; the
  free ones in mint, the paid ones in amber, unknown fees in grey, closed ones dimmed.
  Clusters show a count in the colour of their cheapest machine. The best few carry their
  time, and the picked one grows into a pin at the end of the drawn walk.
- A sheet that never blocks the map, with three resting positions: a strip with the
  recommended place, the recommendation (45 %), the whole list (up to the filters). It follows the finger, keeps its
  speed, and hands the scroll over to the list only at the top.
- The card, in order of size: minutes on foot, place, fee and closing time, **Prowadź**.
- Filters as chips over the map: the banks when there are several, Bez prowizji, Otwarte,
  Do 10 min, amount, Całą dobę, Telefonem.
- Details take the sheet's place: arrival time, week hours, fee for the chosen account,
  ways to pay in, source and date, note, share, copy, add to the plan.
- **Nie działa**: hides the machine for a day, on this phone only, and shows the next one.
- **Po drodze**: pick a destination; machines are ordered by the extra walk.
- Search for a place, or hold a spot on the map, to look around there.
- The map moves only when the owner does something, except once at the start: the first
  picture follows when the first position or the guessed walks turn out wrong.

## 8. Privacy

Location is read only while the screen is open, is never stored and is never sent. The
server learns which 4 km tile was needed, OpenStreetMap learns only that the server asked.
Place search sends the typed text and the area rounded to about 10 km to Photon through the
server. "Prowadź" hands the machine's position, not the owner's, to the navigation app. An
amount typed into the calculator is never stored.

## 9. Without...

| Missing | What happens |
| --- | --- |
| network or server | the saved list, saved footpaths, map tiles from the cache |
| location | search a place or hold the map; the list says it is ordered from there |
| precise location | times marked as estimates, a hint how to allow it |
| map tiles | the list works over an empty dark map |
| footpaths | straight-line estimate, marked |
| matching machines | it says so and offers to clear the filters |
| fresh data | a notice with the date of the saved list; dates of every source in settings |

## 10. Order of work

1. `core`: hours, fees, choice, walking graph, with tests.
2. Server: sources, guard, delta, tiles, places.
3. Android: registry and tiles, database and sync, map, sheet, details.
4. Tasks, search, shortcut, along the way, notes.
5. Emulator checks in a large city on both sides of its river, offline, without permission,
   and the rest of Tend.
