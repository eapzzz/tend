# Mini-apps

A mini-app is a tool that lives inside Tend, owns the whole screen while open, and does
not touch the planner (C38). There are four: Szkoła (`id` `school`, see
[Librus](integrations.md#librus-from-the-phone)), Dom (`id` `home`, see
[Home Assistant](integrations.md#home-assistant-from-the-phone)), Pobudka (`id` `wake`, see
[The alarm](integrations.md#the-alarm)) and Wpłatomaty (`id` `cash`). This page says how the
frame works and how to add the next one.

## Add one

1. Write its screen: any composable that takes a `MiniNav`. Put it in `ui/<id>/`.
2. Describe it, next to the screen:

   ```kotlin
   val TimerApp = MiniApp(
       id = "timer", title = "Minutnik", glyph = "timer", base = Color(0xFF17B8A0),
       shape = MaterialShapes.Pentagon,
       words = listOf("minutnik", "gotowanie"),
       line = { "Ile jeszcze" },
       shortcut = null,
       pitch = Pitch("Kilka minutników naraz", listOf("timer" to "Każdy z nazwą"), "Działa od razu."),
       screen = { TimerScreen(it) },
   )
   ```
3. Add it to `MiniApps.all` in `ui/mini/MiniApp.kt`.

Nothing else has to change. The entry alone gives it:

| Gets | How |
| --- | --- |
| A tile in Więcej | In list order after the built-in ones, two in a row. An odd last tile is lower and spans the row. |
| A card in Moduły | `pitch`: one line, what is inside, what it needs. Put away, it has no tile, shortcut or search result; its own background work asks `Prefs.shows(id)`. To be off on a new phone, add its `id` to `OPTIONAL` in `data/Settings.kt`. |
| Search | "Szukaj w Tend" finds it by `title` and `words` (lowercase, without Polish marks). |
| A deep link | `mini/<id>` or `mini/<id>/<path>`, through `Ui.openLink`, the intent extra `show`, or `Task.link`. |
| A launcher shortcut | When `shortcut` is set. |
| A task that leads back | A draft with `link = "mini/<id>/<path>"` shows "Pokaż w: <title>" in the task editor. |
| Opening and closing | `MiniHost`: the tile itself becomes the screen, hides the dock and the +, and turns back with predictive back. See [below](#opening-and-closing). |

If the glyph is new, add it to `scripts/build_icons.py` and run the script.

## Rules inside

- **Draw edge to edge**, also behind the system bars; insets are the screen's own work.
- **Show `MiniHome(nav)` in the top left corner.** It is the one way back to Tend, the same
  everywhere, and the tile's icon lands exactly there. A mini-app names Tend nowhere else.
- **Back closes your own levels first.** Add a `BackHandler` for each open level. With none
  enabled, the frame closes the mini-app. Więcej stays below, so its scroll survives.
- **Start heavy work when `nav.settled` is true**, after the opening animation. Content that
  is ready earlier may come in from `nav.arriving`, when the screen has all but arrived;
  composing it sooner costs frames in the middle of the movement.
- **Nothing before the first opening.** No work in `Tend.onCreate`. `line` may read only
  what is already stored in preferences: no sensors, network or database. Data that needs a
  home gets a lazy property on `Tend`, its own file (`cash.db`, not `tend.db`) and, if it
  has to keep fresh, its own `WorkManager` job that stops when nobody opens the app.
- **A live surface** (map, camera, video) cannot shrink with the frame. Set `nav.freeze` to
  swap in a still picture.
- **Links into it:** read `nav.path`, show the thing, set it back to null. Say so when it no
  longer exists.
- **Server help** goes through `SyncClient.ask(path)` and its own routes under `/api/<id>`.
- Colours, shapes, type, springs and haptics come from `Tok`, `Tones`, `Ty`, `Motion` and
  `rememberHaptics`. Respect `reducedMotion()`.
- No task, reminder or notification without the owner tapping for it. Signing in to Librus is such a tap:
  Szkoła then tells what is new, with a switch for each kind.

## Opening and closing

Every tile in Więcej and its screen are one object (`ui/Growth.kt`), built-in screens and
mini-apps alike:

- A tile registers its look and the place of its icon, name and line as a `Seed`
  (`Modifier.grows` in `ui/MoreScreen.kt`). Its place in the grid stays empty meanwhile.
- `Growth` holds one number from 0 to 1. The card grows into the screen, the icon's shape
  rounds off into the back button and its symbol turns into the arrow, the name travels to
  the title. The rest of the screen appears once the tile's own words are gone.
- The screen marks its two landing points with `Modifier.grownIcon()` and
  `Modifier.grownTitle(style)`. `TabHeader` and `MiniHome` already do. A screen without them
  still opens; its icon and name just fade.
- Closing runs the same film backwards, faster. Without a tile on screen, or with reduced
  motion, there is only a short fade or nothing.

Check a change here frame by frame on a recording: a dropped or empty frame is hard to
name but easy to feel.

## Shared parts

- `MiniSheet` (`ui/mini/MiniSheet.kt`): a sheet that never blocks what is behind it, with a
  strip, a middle and a full position. It follows the finger, hands the scroll to its list
  only at the top, and has actions for screen readers.
- `MiniHome`, `MiniNav`, `MiniHost` (`ui/mini/MiniApp.kt`).
- `Dock` (`ui/Dock.kt`): Tend's own dock, for a mini-app with more than one place. A place can also be held.
- `MiniHeader`, `card`, `StatusShade`, `Emblem`, `Fact` and `Oops` (`ui/mini/MiniParts.kt`): the title row, a surface,
  the shade under the clock, and the pieces of a sign-in screen.
- `LocalLook` (`ui/Kit.kt`): for a screen with no app around it, like the alarm over the lock screen. Haptics and
  sparks then take the settings from there instead of from `LocalUi`.
- Cards that grow into screens inside a mini-app: `seedCard`, `grownCard`, `samePart` and `onCard` in
  `ui/school/SchoolKit.kt`. The surface is drawn once, by the screen; the card only lends it its colour and
  corners. Keep scroll positions in a `SaveableStateHolder`, or there is no card to shrink back into.

There is no plugin loading and no module per mini-app.

## Wpłatomaty, as an example

| Part | Where |
| --- | --- |
| Hours, fees, choice, walking graph, plan of a mall and the way inside, with tests | `core` `tend.core.cash` |
| Sources, checks, merging, cutting footpaths and plans of malls, place search: `Collector` and the readers around it, for a server and a phone alike | `core` `src/jvmMain`, `tend.core.cash` |
| Rules of banks and fees | `core/src/jvmMain/resources/cash-rules.json` |
| Numbered changes, what is kept for the phone, routes | `server` `tend.server.cash` |
| Local list, favourites, notes, position, daily job; the files and the network of a phone without a server (`Alone.kt`) | `android` `cash/` |
| Map, sheet, details, search, settings | `android` `ui/cash/` |
| Mall: screen and card (`MallScreen`, `MallCard`), drawing (`MallModel`), camera and springs (`MallScene`), shop search (`MallShops`) | `android` `ui/cash/` |

The mall is drawn on a plain Compose canvas, without a 3D engine: `Eye` in `MallScene.kt`
projects like MapLibre's camera, which is why the model lies exactly on its building when the
map turns into it. Keep the two in step when either changes, and check it on a recording.

The signs on the markers (`ui/cash/Brand.kt`, `drawable-nodpi/brand_*.webp`) are trademarks of
their banks and operators. They are here only to say whose machine it is, are not covered by this
repository's license, and mean no connection with those companies. Take a new one from the
operator's own site, as a 192 px square that survives being cut to a circle.

Sources and synchronization are described in [integrations](integrations.md#cash-deposit-machines);
the reasoning is in the [design](../superpowers/specs/2026-12-26-mini-apps-and-cash-machines-design.md).
