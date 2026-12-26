# Mini-apps

A mini-app is a tool that lives inside Tend, owns the whole screen while open, and does
not touch the planner (C38). The first is Wpłatomaty (`id` `cash`). This page says how the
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
       screen = { TimerScreen(it) },
   )
   ```
3. Add it to `MiniApps.all` in `ui/mini/MiniApp.kt`.

Nothing else has to change. The entry alone gives it:

| Gets | How |
| --- | --- |
| A tile in Więcej | In list order after the built-in ones, two in a row. An odd last tile is lower and spans the row. |
| Search | "Szukaj w Tend" finds it by `title` and `words` (lowercase, without Polish marks). |
| A deep link | `mini/<id>` or `mini/<id>/<path>`, through `Ui.openLink`, the intent extra `show`, or `Task.link`. |
| A launcher shortcut | When `shortcut` is set. |
| A task that leads back | A draft with `link = "mini/<id>/<path>"` shows "Pokaż w: <title>" in the task editor. |
| Opening and closing | `MiniHost`: grows out of its tile, hides the dock and the +, shrinks back with predictive back. |

If the glyph is new, add it to `scripts/build_icons.py` and run the script.

## Rules inside

- **Draw edge to edge**, also behind the system bars; insets are the screen's own work.
- **Show `MiniHome(nav)` in the top left corner.** It is the one way back to Tend, the same
  everywhere. It also counts as the only place where a mini-app may name Tend.
- **Back closes your own levels first.** Add a `BackHandler` for each open level. With none
  enabled, the frame closes the mini-app. Więcej stays below, so its scroll survives.
- **Start heavy work when `nav.settled` is true**, after the opening animation.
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
- No task, reminder or notification without the owner tapping for it.

## Shared parts

- `MiniSheet` (`ui/mini/MiniSheet.kt`): a sheet that never blocks what is behind it, with a
  strip, a middle and a full position. It follows the finger, hands the scroll to its list
  only at the top, and has actions for screen readers.
- `MiniHome`, `MiniNav`, `MiniHost` (`ui/mini/MiniApp.kt`).

There is no plugin loading, no module per mini-app and no settings framework. Add one only
when a second mini-app really needs it.

## Wpłatomaty, as an example

| Part | Where |
| --- | --- |
| Hours, fees, choice, walking graph, with tests | `core` `tend.core.cash` |
| Sources, checks, merging, changes, footpath tiles, place search | `server` `tend.server.cash` |
| Rules of banks and fees | `server/src/main/resources/cash-rules.json` |
| Local list, favourites, notes, position, daily job | `android` `cash/` |
| Map, sheet, details, search, settings | `android` `ui/cash/` |

Sources and synchronization are described in [integrations](integrations.md#cash-deposit-machines);
the reasoning is in the [design](../superpowers/specs/2026-12-26-mini-apps-and-cash-machines-design.md).
