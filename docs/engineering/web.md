# Web app

Tend in a computer's browser: the whole app, on the same data as the phone (S4, 2026-12-29).
It lives in `web/`, is written in TypeScript and Svelte 5, and is served by the server at `/`.
What it is for and how it should feel: decisions C50 to C53.

## Run it

```sh
./gradlew :core:jsNodeProductionLibraryDistribution   # the shared Kotlin code for the browser
cd web && npm ci
npm run dev          # http://localhost:5173/?demo
npm run check && npm test && npm run build
```

`?demo` fills a separate local database with made-up data and never talks to a server. It is also what the
switch "Tryb demo" in Ustawienia opens (C57); the data comes from `core` `Demo.kt`, the same as on the phone.
Against a real server: build, then start the server with `TEND_WEB_DIR=web/dist` and
`TEND_DEV_NO_AUTH=true`. The Docker image does all of this by itself.

## Shape

| Place | What is in it |
| --- | --- |
| `core/src/jsMain` | `Bridge.kt`: what the browser calls in `core` (quick add, recurrence, order, "Co teraz?", replan, statistics). Types in `web/src/lib/core-lib.d.ts`. |
| `web/src/lib/store.svelte.ts` | All records in memory, changes with undo, unsent ones marked. `db.ts` keeps them in IndexedDB. |
| `web/src/lib/sync.svelte.ts` | Push and pull like the phone; `GET /api/events` says when to pull. |
| `web/src/lib/ui.svelte.ts` | What is on screen, its address, what is picked. `keys.ts` has every shortcut. |
| `web/src/lib/look.svelte.ts` | Icon, colour, project and day bounds of a task, the same as on the phone. |
| `web/src/ui` | Parts without knowledge of the app. |
| `web/src/views` | The screens. |

Rules that are easy to break:

- A record leaves out fields that hold their default. Read preferences through `store.prefs`
  (`fullPrefs` in `core`), never from the raw record.
- Logic that the phone also has belongs in `core`, not in TypeScript.
- An icon name must exist in `core` `IconData.kt`; `scripts/build_web_fonts.py` cuts both fonts
  to what is used. Run it after adding one.
- The server sends a strict Content-Security-Policy. Nothing loads from other hosts but pictures.

## Look

Material 3 Expressive, dark only. `theme.ts` makes the scheme from one accent with Google's
material-color-utilities; the accent is a synced preference, so phone and browser agree unless
the phone takes its colours from the wallpaper. Shapes (`shapes.ts`) all have 120 points, so any
two can turn into each other with `clip-path`.

## Motion

Springs come from `motion.ts`: the same stiffness and damping as on the phone, turned into CSS
`linear()` curves and durations (`--fast`, `--spatial`, `--slow`, `--glide`, `--fx`).

- **From where it came.** A dialog grows out of the thing that opened it and goes back
  (`Dialog.svelte`, `from`). Quick add closes into the task it made. A dragged task flies.
- **The same thing stays the same thing.** Between day, week and month each task travels to its new
  place (`travel`). It moves the real elements: View Transitions made pictures of up to 80 tasks and
  took 40 ms a frame. They remain only for the change of colour, where the whole page changes.
- **What follows the cursor** has its own spring in code (`Follow`), which keeps its speed.
- **Never in the way.** The page is usable from the first frame; closing something frees the keys at once.
- **Lists that change.** Rows that `fold` in and out take `animate:settle` and the class `folds`, never `animate:flip`:
  with that one the neighbours moved twice and jumped. A grid or wrapping chips that can lose a whole row take `{@attach glide}`.
- **Turned around, not started over.** Use `transition:` for what a second click can undo: it reverses from where it is.
  An `in:` and `out:` pair starts from zero and stacks a second copy. A dialog on its way out opens again as the same one,
  so its opener must stay clickable (`filter`, not `visibility`), and `ui.quick`/`ui.form` hand back the same request until `ui.done()`.
- **One mark.** What shows the chosen item in a dock, a segmented button or a list is `mark(...)` from `mark.svelte.ts`:
  two springs, one per edge, that keep their speed through any number of clicks. No CSS transition on it.
- **Hover paints, never lays out.** Buttons that appear on hover lie over the row (`.acts` in `TaskRow.svelte`).
- **What leaves takes no room.** The right column is outside the grid and `.stage` has fixed tracks, so a screen or a
  column on its way out can neither push nor stretch the one arriving. A direction used in a keyframe (`--dir`) is read once, with `untrack`.
- **Less motion.** The system setting or the switch in Ustawienia turns movement off everywhere through
  `reduced()` and the `data-motion` attribute.

`transition:` in Svelte does not tell a function whether it opens or closes; use `leaving(node, direction)`.

## Checked and not checked

2026-12-30, made-up data, the production build in Chromium at 360, 390, 600, 950, 1300 and 1920: every frame measured while
the dock, "+", days, modes, lists, task panel and pickers were clicked every 90 to 260 ms. Nothing moved further in one
frame than its neighbours in time, and the end state was always the last click's. Building a heavy screen still costs one frame of 40 to
110 ms before anything moves. Not repeated in Zen.

2026-12-29, made-up data and a local server: Chromium and Zen (Firefox 162), widths 390, 820, 1100, 1440,
1600 and 1920; 60 frames a second in all transitions on a desktop graphics card, single frames of 33 ms on
heavier screens; names of all controls, reduced motion, offline start and edit, a change in a second window
15 ms to 1.2 s after its push (local server). Not checked: behind Cloudflare Access, the owner's real data, Safari, a screen
reader, and screens faster than 60 Hz.
