# Tend rebuilt in Structured's style: design (2026-12-19)

Status: approved by the owner on 2026-12-19. Stage 1 is planned in
[the stage 1 plan](../plans/2026-12-19-stage-1-foundation.md).

What Structured does is recorded in the [Structured study](../../design/structured-study.md);
this document decides what Tend builds from it, in which order, and how. Confirmed
owner decisions are marked **(owner)**; everything else is the designer's call and
can be overruled.

## 1. Intent

Tend works well but still looks generated, with weak colours. The owner wants:

- the planning experience of Structured's iPhone app, copied nearly 1:1 in look and
  behaviour **(owner)**;
- every Structured feature Tend lacks, without removing any Tend feature **(owner)**;
- very clean UI, motion in many places, reactive haptics and great UX **(owner)**;
- a full desktop web app with real two-way sync in the same design **(owner)**;
- an AI assistant later, specified by the owner then **(owner)**.

Tend is for one person with ADHD (C21). Structured's calm, visual day plan suits that:
time becomes something you can see. The rebuild must keep that calm: no streaks, no
red overdue walls, no chores.

## 2. Goals, non-goals, anti-goals

**Goals**
- Dark theme only, with Structured's blue app colour (night `#5E96CB`) **(owner)**.
- A day timeline, week view and month view the owner plans days and weeks in.
- Recurring tasks with "this / this and future / all" edits.
- Per-task alerts, a notification system, and an Android Live Update with a status
  bar chip while a task runs **(owner)**.
- Focus screen, Replan, Inbox triage, drag and drop, undo, all with motion and haptics.
- A desktop web app that is as good as the phone, keyboard-first, with bulk edit.
- Every Android build ships through the home F-Droid repo (`android/publish.sh`).

**Non-goals (this round)**
- AI assistant (stage 5, owner specifies).
- Sharing and participants, Cycle Seasons, Apple-only integrations (Watch, CarPlay,
  Siri, Reminders), Pro/subscription screens, alternative app icons (C04, Android).
- A light theme **(owner)**.
- Todoist import (C01).

**Anti-goals (a failure even if it works)**
- It looks like a Material template or "AI slop" again: generic M3 cards, sage green,
  default fonts, default motion.
- It nags: badges, streaks, red counters, overdue alarms on by default.
- It loses data: a sync or recurrence bug that duplicates, resurrects or drops tasks.
- It becomes a wall of settings on first launch (X11).

## 3. Constraints

- Android: Kotlin + Compose, minSdk 31, target 37, Pixel. Live Updates need Android 16
  (API 36); older versions get a normal ongoing notification.
- Generic synced record store (`records` table, JSON `data`, LWW per record) on phone
  and server (D04). New task fields need no server change.
- Server: Ktor + SQLite behind Cloudflare Access (C23); the web app is served by it.
- Public repo: no Structured logo, app icon or illustration artwork; no host details,
  keys or the owner's (or the recording's) personal data.
- Polish UI, English code and docs (D09).
- Real-device validation for notifications, Live Updates and widgets (quality doc).

## 4. Approaches

### How to rebuild the Android app

| | Approach | Trade-off |
| --- | --- | --- |
| A | Restyle the current screens in place (new colours and fonts on the existing layouts). | Fastest, but the layouts themselves are what reads as generic; the result would be "Tend in blue", not Structured. |
| **B (pick)** | New design system (tokens, components, motion, haptics) and screens rebuilt one by one on the existing data layer and sync. Old screens stay reachable until their replacement lands. | More work, but each screen is designed against the recording; data, sync and tests are reused. |
| C | Start a new app module from scratch. | Throws away working sync, capture and parser code for no gain. |

### How to build the web app with the same behaviour

| | Approach | Trade-off |
| --- | --- | --- |
| A | TypeScript SPA with recurrence, gap hints and icon guessing re-implemented in TS. | Simple build, but two implementations of the trickiest logic drift apart; recurrence bugs would differ per client. |
| **B (pick)** | TypeScript SPA; `core` becomes Kotlin Multiplatform (JVM + JS) and is consumed by the SPA as a JS module. | One implementation of recurrence, quick-add parsing, gap hints and icon guessing; parsing works offline in the browser. Costs moving `core` from `java.time` to `kotlinx-datetime` (518 lines today). Revises D05 ("parsing on the server"). |
| C | Compose Multiplatform for web (same UI code). | Pixel-identical, but canvas rendering hurts text selection, accessibility, browser feel and load size; the desktop layout differs anyway. |

## 5. Stages

Each stage ends with an F-Droid build the owner uses, and an honest roadmap update.

1. **Foundation.** `core` to Kotlin Multiplatform; data model additions (§6) with tests;
   the design system (§7) in Compose; the new navigation shell (§8) with the existing
   screens plugged in (Plan and Inbox use today's task views until stage 2). Exit: tests pass; the shell, colours, type and motion reviewed
   on the Pixel against the recording.
2. **Planning.** Day timeline, week and month views, the new-task flow and editor,
   Repeat and Time sheets, Inbox, drag and drop, Replan, undo, copy day, Energy Monitor,
   and the Tend extras marked stage 2 (§12). Rhythms, Więcej and Settings restyled.
   Exit: the owner plans a real week in Tend on the phone.
3. **Live.** Alerts and notifications, Live Update with status chip, Focus screen with
   intervals, widgets and the Quick Settings tile, planning reminders. Exit: each
   surface validated on the real Pixel, including reboot and Doze.
4. **Web.** The desktop SPA with full sync, live updates, keyboard shortcuts and bulk
   edit. Exit: a week planned on the web appears correctly on the phone and back,
   including recurring edits and offline changes.
5. **AI.** Specified by the owner later.

## 6. Data model

All new fields live in the task's JSON; `encodeDefaults = false` keeps old records
unchanged. Older clients ignore unknown fields (already configured).

```kotlin
data class Task(
    // existing: title, notes, projectId, parentId, priority, plannedDate, plannedTime,
    // deadline, reminderAt, completedAt, createdAt, tags, rhythmId, emoji, durationMin
    val color: String? = null,          // palette key, see §7; null = project colour, else app colour
    val icon: String? = null,           // Material Symbols name, e.g. "fitness_center"
    val checklist: List<Check> = emptyList(),
    val alerts: List<Alert>? = null,    // null = the default alerts from prefs
    val alertSound: String? = null,
    val energy: Int? = null,            // -1 relaxing, 0 neutral, 1..3 consuming
    val repeat: Repeat? = null,         // set only on a series' template task
    val seriesId: String? = null,       // set on a materialised occurrence
    val occurrenceDate: String? = null, // the series date this occurrence stands for
)
data class Check(val id: String, val title: String, val done: Boolean = false)
data class Alert(val anchor: Anchor, val offsetMin: Int)  // START/END, negative = before
data class Repeat(
    val freq: Freq,                  // DAILY, WEEKLY, MONTHLY
    val every: Int = 1,
    val weekdays: List<Int> = emptyList(), // ISO 1..7, WEEKLY only; empty = start's weekday
    val until: String? = null,       // last date inclusive
    val afterDone: Boolean = false,  // Tend extra: next date counts from completion
)
```

**Kinds of task, derived (no new flags).**
- Inbox: no `plannedDate`.
- All-day: `plannedDate` without `plannedTime`.
- Timed: both; `durationMin` null means a 15-minute circle.

**Subtasks.** Structured-style subtasks are the embedded `checklist`, synced with the
task. The existing `parentId` child tasks stay for long-term plans (T04, T09) and are
shown in project views, not on the timeline.

**Colours and icons of old records.** Read-time mapping, no migration: the 12 old hue
names map to the nearest of the 8 colours; a task with `emoji` and no `icon` shows the
emoji in its pill. The picker writes `icon` and `color`.

**Recurrence (resolves O06).**
- A series is its template task (`repeat` set, `plannedDate` = start). Occurrences are
  computed, not stored.
- An occurrence becomes a record only when it is completed or edited. Its id is
  deterministic: `"<seriesId>@<yyyy-mm-dd>"`. Two devices completing the same
  occurrence write the same record, so LWW merges them; retries never duplicate (T06).
- Deleting one occurrence writes that record as a tombstone; the expansion skips dates
  that have a tombstone or a moved occurrence.
- Monthly on the 29th–31st falls back to the month's last day. "Yearly" is monthly
  every 12.
- Times are wall-clock: a 07:00 task stays at 07:00 across DST; a time inside the
  spring-forward gap moves to the first valid minute.
- Missed occurrences stay in the past as unfinished; Replan includes them only when
  "Include recurring tasks" is on (off by default, as Structured).
- `afterDone`: only one open occurrence exists; completing it sets the next date to
  completion date + interval. This is the completion-relative mode T06 asks for.
- Edits on an occurrence ask: **only this** (write the occurrence record), **this and
  future** (set `until` on the old series to the day before; create a new series from
  this date with the edits), **all** (edit the template and apply the same field
  changes to stored occurrences that are not completed; a manually moved occurrence
  takes the new time if time was among the changes).
- Deletes use the same three scopes. "All" tombstones the template and the
  unfinished occurrences; completed occurrences stay as done tasks (they keep
  `seriesId`), so history and linked rhythm events survive.
- Alerts anchored to END on a task without duration fire at its start.
- A rhythm-linked series logs one rhythm event per occurrence: event id
  `task-<occurrence id>` (extends `linkedEventId`).

**Preferences.** A synced record `kind = "prefs"`, id `"prefs"`: app colour, layout
mode, default alerts, first day of week, energy limit, Replan schedule, morning planning
time, gap hints on/off. Per-device settings (haptics, sounds, server URL, token) stay
local.

**Core functions (shared by phone and web, unit-tested):**
`expand(series, overrides, range)`, `applyEdit(scope, …)`, `dayLayout(tasks, day)` (pill
heights, gaps, gap hints), `guessIcon(title)`, `shiftRest(day, from, minutes)`,
`energyOf(day)`, plus the existing quick-add parser extended with durations ("45 min",
"1,5 h").

## 7. Design system

Values come from the recording (measured, corrected for its darkening) and the study.
They are starting values: each is checked by placing Tend and the recording side by
side on the Pixel, then tuned.

**Colour.**

| Token | Value |
| --- | --- |
| `bgTop` (behind header, status bar) | `#000000` |
| `sheet` (timeline sheet, editor body, sheets) | `#19181B` |
| `card` | `#252427` |
| `divider` | `#2A292C` |
| `control` (secondary buttons, chips, tracks) | `#2F2E31` |
| `pillIdle` (future pill, running pill, line) | `#343434` |
| `accent` (app colour, default night) | `#5E96CB` |
| `onAccent` | `#FFFFFF` |
| `text` / `text2` / `text3` | white / 55 % / 30 % |
| `danger` | `#F2706B` |

Task palette, in picker order: coral `#F88E87`, orange `#F27C49`, yellow `#FFC630`,
leaf `#70B044`, night `#5E96CB`, forest `#007F5C`, red `#D4464A`, deep blue `#1B5AA6`.
The editor header uses the task colour darkened about 15 %. The app colour is
selectable from the same 8 (default night); it never recolours existing tasks.

**Type.** Inter (OFL, bundled), tabular figures for all times. Starting sizes (pt from
the recording ≈ dp): header date 30 bold, year same size in accent; week day numbers
17 semibold; task title 17 semibold; time range 13 regular `text2`; gap hint 14
`text2`; hour labels 11 `text3`; section titles 22 bold; settings rows 16.

**Shapes and sizes.** Timeline pill 52 dp wide, fully rounded; check circle 22 dp,
2 dp stroke in the task colour at 60 %; cards 22 dp corners; sheets 28 dp top corners
and float with 8 dp side margins; round icon buttons 44 dp; primary button full width,
56 dp, capsule; tab capsule 62 dp high; plus button 62 dp.

**Icons.** Material Symbols Rounded (Apache 2.0), filled, as a font on Android and the
web, so an icon name means the same glyph everywhere. A curated set of about 300 icons
in categories (Dom, Jedzenie, Sport, Szkoła, Praca, Transport, Zdrowie, Ludzie,
Rozrywka, Natura, Zakupy, Inne), each with Polish keywords, lives in `core` and drives
both the picker search and `guessIcon`.

**Motion.** Spring-based, interruptible, never blocking input. Reduced-motion setting
(system "remove animations") swaps movement for fades.

| Moment | Motion |
| --- | --- |
| Open a task | Editor sheet rises ~300 ms with slight overshoot; the tapped pill morphs into the header capsule (shared element); background dims. |
| Complete | Check fills with a pop, a ring of 8 dots bursts out (~400 ms), strike-through draws left to right, meta row fades to `text3`. |
| Week view | Pulling the handle: sheet follows the finger, then shrinks into the floating "now" card while week bars rise column by column (~500 ms). |
| Change day | Timeline slides with the swipe; the week strip's circle glides to the new day. |
| Drag a task | Pill lifts (scale 1.05, shadow), neighbours make room, the + turns into a red bin. |
| Dialogs, popovers | Grow from their trigger point, fade out on cancel. |
| Sheets | Float up over the editor; detents snap with a spring. |

**Haptics** (Android `VibrationEffect` primitives where supported, else
`performHapticFeedback`).

| Event | Feel |
| --- | --- |
| Time wheel and duration chips, each step | light tick |
| Drag: every 5-minute snap / hour line / magnet to a neighbour | tick / stronger tick / click |
| Drop, sheet detent | low tick |
| Complete | quick rise + click |
| Delete, discard | thud |
| Long-press start | gesture start |
| Swipe past the action threshold (Inbox, Replan) | click, once |

**Sound.** A short completion sound, on by default, silent when the phone is on
silent or vibrate; own synthesized sounds, nothing copied.

## 8. Navigation

Floating translucent capsule (haze blur) with five items, icons over labels:
**Inbox, Plan, Rytmy, Więcej, Ustawienia** **(owner)**, and a separate round accent +
button. The active item sits on a darker inner capsule in the accent colour.

- Plan's icon becomes a grid in week view; long-press Plan opens week view.
- Dragging a task onto Inbox unschedules it; onto + (now a red bin) deletes it.
- Long-press + and drag up onto the timeline creates a task at that time.
- Więcej opens a list: Zakupy, Gry, Wgląd.

## 9. Screens

### Plan: day timeline

Layout top to bottom, matching the study:
- black header: "19 grudnia" bold, "2026 ›" in accent (opens month view); on the right
  a round button for today's Replan when unfinished tasks exist (quiet, no count);
- week strip: Pn–Nd, numbers, today in an accent circle, under each day a cluster of
  tiny overlapping task icons;
- the sheet with a grab handle: all-day row (round icons; deadlines due that day as a
  flag icon; energy meter when enabled), then the timeline.

**Timeline rules.**
- Hour labels on the left show each task's start and end; now is printed bold.
- Pill height grows sub-linearly with duration: 15 min = 52 dp circle; starting
  formula `52 + 30·log2(min/15)` dp, capped at 200 dp (tune against the recording).
- Past and running tasks: filled task colour, white glyph. Future: `pillIdle`, glyph in
  task colour. Running: `pillIdle` with the elapsed part filled down to now and a soft
  fade at the now line.
- Right of the pill: time range and duration, ↻ for repeats, title, meta row
  (checklist "0/2" chip, notes icon, energy, priority p1–p3, project chip if set). Far
  right: the check circle.
- The line between pills is solid; in gaps it is dashed in the colour of the task
  above. Gaps of 15 min or more get one hint row; 30 min or more ahead of now also get
  a "+ Dodaj zadanie" chip creating a task in that gap.
- Gap hints in Polish, chosen by a stable hash of the date so they don't flicker:
  past gaps "Przerwa zaliczona. Lecimy dalej!", "Chwila oddechu za tobą.", "Odpoczynek
  odhaczony."; ahead "Masz 55 min — może przekąska?", "1 h 24 min na coś dużego?",
  "3 h na pasję.", "20 min wolnego. Szklanka wody?". Duration in accent.
- Overlapping tasks are listed in start order; instead of the connecting line they get
  a small "nakłada się" hint, no warning colour.
- Swipe sideways changes day; tap a task opens the editor; long-press drags it.
- Long-press a date in the week strip: Replan, Kopiuj dzień, Wklej dzień, Wyczyść
  dzień, Zapisz jako szablon.
- An empty day offers once: "Dodać pobudkę i dobranoc?" which creates two editable
  daily series (Structured's Rise and Shine / Wind Down). Dismissed for good with one
  tap.
- Undo: every complete, delete, move, shift and replan shows a translucent "Cofnij"
  capsule above the tab bar for a few seconds (T11).
- Layout setting: Pełny / Uproszczony (no gap hints, no icon clusters) / Minimalny
  (also no times).

### Plan: week and month

Week: as in the study. Seven columns, linear hour scale, bars in task colours with the
glyph near the bottom, future days in `pillIdle`; floating card with the current or
next task above the capsule; swipe for other weeks; tap a bar to show it in the card;
tap the card to open the task. Drag a bar to another day or time (stage 2).

Month: grid of days with icon clusters, today in accent, a "Dziś" button, swipe
between months, tap a day to open it. Optional energy shading.

### New task and editor

The three-step flow from the study, in one sheet:
1. Title with suggestions from earlier tasks and the guessed icon. The Polish quick-add
   parser runs live: "trening jutro 18 45 min" shows chips (jutro, 18:00, 45 min) and
   "Dalej" jumps straight to step 3. Plain text always works (T08).
2. Date row (calendar sheet with "Dziś"), the Time wheel (5-minute steps, range in an
   accent capsule) and duration chips 1, 15, 30, 45, 1 h, 1,5 h with ··· for custom.
   "Bez godziny" makes it all-day; "Do Inboxa" leaves it undated.
3. The editor with "Utwórz zadanie".

Editor (create and edit):
- coloured header continuing the timeline (neighbours peek in), ✕ and ···, big capsule
  with the glyph and a palette badge (Colour & Icon sheet), title, completion circle;
- card: date, time, repeat ("Co tydzień · piątek"), alerts ("3 alerty · Dźwięk");
- chips: Powtarzaj (until set), Energia (when enabled);
- card: checklist (add, check, drag to reorder, remove) and notes;
- card "Więcej" (collapsed until used, X11): projekt, priorytet, termin (deadline),
  tagi, przypomnienie (absolute reminder, T05), rytm link;
- delete row in `danger`; primary "Zapisz" / "Utwórz zadanie";
- closing with changes: "Odrzucić zmiany?" popover at ✕;
- recurring edits and deletes ask "Tylko to / To i przyszłe / Wszystkie" as stacked
  capsules in a translucent card.

Sheets: Time, Repeat (Raz / Codziennie / Co tydzień / Co miesiąc, "Co N", weekday
chips, start and end date, "licz od ukończenia" switch for `afterDone`), Alerts
(defaults, presets 1/5/15 min before, at start, at end, custom, sound), Colour & Icon
(8 colours, Sugestie, Ostatnio używane, categories with search).

### Energy Monitor (stage 2, off by default)

Each task can carry an energy level: relaxing (−1, gives energy back), neutral (0), or
consuming 1–3. A task's points are its level times its length in half-hours. The day's
total shows as a meter in the all-day row against a daily limit (default 10, set in
settings); going over shows a calm note, never a block. The month view can shade
days by total.

### Inbox

Big "Inbox" title; a chip row to filter: Inbox (no project), then each project
(long-term plans, T09). Cards: glyph in colour, duration above the title, a + that
opens step 2 to schedule it. Swipe right completes, left deletes (with undo). Drag a
card onto Plan to schedule it. Completed items in a collapsed section.

### Replan

Cards of unfinished past tasks, one by one: swipe up = przełóż (pick today, tomorrow or
a date), left = do Inboxa, right = zrobione, down = usuń; plus pomiń and cofnij. Opens
from the header button, from a long-press on a date, or from the optional scheduled
prompt. Settings: schedule (off by default), include recurring, include all-day.

### Focus (stage 3)

From a running task's "Focus" chip: full-screen sheet in the task colour with a soft
gradient, a large countdown ("1:23:47", "POZOSTAŁO"), the enlarged capsule, the task
card, and a bar with Podzadania, Notatki, Interwały (Pomodoro for tasks ≥ 45 min, deep
focus for ≥ 90 min). Drag down to minimise into a floating card; completing it plays
the completion motion.

### Rytmy, Więcej, Settings

- **Rytmy**: same tokens; each rhythm is a row with its capsule glyph, "ostatnio 12 dni
  temu", typical interval, and a "Zrobione" circle with the completion motion. Detail
  shows history as dots on a mini timeline. No overdue styling (R06).
- **Więcej**: Zakupy, Gry and Wgląd restyled with the same cards, chips and motion;
  their behaviour is unchanged.
- **Ustawienia**: Structured's grouped layout with coloured rounded-square icons:
  Konto i synchronizacja (server, token, status); Ogólne (Powiadomienia i alerty,
  Wygląd, Zaawansowane); Funkcje (Replan, Monitor energii, Szablony dni); Integracje
  (Sure, Steam, Widżety); Dane (eksport, backup); O aplikacji. "Wygląd" has the live
  timeline preview, app colour, layout, sounds and haptics. No Pro, sharing, Cycle
  Seasons or alternative icons.

## 10. Notifications and Live Update (stage 3)

- Alerts scheduled locally with `AlarmManager.setExactAndAllowWhileIdle` (permission
  `USE_EXACT_ALARM`; the app is not on Play), rescheduled on boot, time change and
  after every sync. Actions: Zrobione, +10 min, Otwórz.
- Defaults: at start and at end; all-day tasks have no alert unless one is set
  (default time 09:00 when added); morning planning reminder off by default; overdue
  reminder off by default (calm).
- Live Update while a timed task runs: an ongoing `Notification.ProgressStyle`
  notification with `setRequestPromotedOngoing(true)` (permission
  `POST_PROMOTED_NOTIFICATIONS`), countdown via chronometer, status bar chip via
  `setShortCriticalText` ("12 min"). Actions: Zrobione, Focus. Refreshed by alarms at
  task boundaries, so no foreground service. Below Android 16: the same content as a
  normal ongoing notification.
- Widgets (Glance): "Dziś" (now plus the next tasks as capsules), "Teraz" (current task
  and time left), "Dodaj" (opens step 1). Quick Settings tile opens step 1 (C09).
- Known limit until FCM (O02): an alert added on the web reaches the phone at its next
  sync (app open, 15-minute periodic work).

## 11. Web (stage 4)

- Stack: TypeScript + Vite + a small reactive framework with built-in springs and
  transitions (Svelte is the current pick; versions checked against official docs when
  stage 4 starts). `core` imported as a Kotlin/JS module.
- Same tokens, Inter and Material Symbols. Black page header, `#19181B` panels.
- Desktop layout (≥ 1024 px): left panel Inbox and projects (drag source) with a mini
  month; centre the day timeline or the week grid (keys D / W); right a task panel that
  slides in for the editor. Narrow windows fall back to one column.
- Keyboard: N new task, ⌘/Ctrl+K command palette with quick-add, arrows and J/K to move,
  Enter to open, X to select, Space to complete, Backspace to delete with undo, ⌘Z undo.
- Bulk edit: select many, then shift time, change date, colour, complete, delete, make
  all-day, move to Inbox.
- Sync: same `/api/sync` push/pull; IndexedDB cache with an outbox so the web works
  offline and never loses an edit; live updates from a new server-sent events endpoint
  `/api/events` that announces new sequence numbers. The phone listens to it while the
  app is in the foreground.
- Auth stays Cloudflare Access; the server serves the built SPA at `/`.

## 12. Tend extras (ideas Structured does not have)

All optional or quiet until used; each passes the calm filter in the idea bank.

| # | Extra | Stage |
| --- | --- | --- |
| E1 | **"Spóźniam się"**: from the running task or the now line, push every unfinished timed task still ahead today by 15 / 30 / 60 min, or "od teraz" (so the next one starts now). One tap, with undo; move a single task back by hand if it really is fixed. | 2 |
| E2 | **Wypełnij lukę**: a gap's chip also lists Inbox tasks whose duration fits the gap; tap one to drop it in. | 2 |
| E3 | **Magnetic drag**: while dragging, a task snaps to the end of the task above or the start of the one below, with a click; 5-minute ticks elsewhere. Pinch to zoom the day, with a tick at each zoom step. | 2 |
| E4 | **Polish quick-add in step 1**: the parser fills date, time and duration as you type and lets you skip steps (§9). | 2 |
| E5 | **Zacznij teraz**: on a future task, one tap moves it to now (shifting it, not the day) and opens Focus. For "I can't start" moments. | 2 (Focus in 3) |
| E6 | **Domknij dzień**: an optional evening sheet: today's done tasks as a row of their icons, the unfinished ones as Replan cards. When every task of the day is done, the timeline line lights up top to bottom in each task's colour. No counts, no streaks. | 2 |
| E7 | **Deadlines and rhythms in the plan**: hard deadlines show as flags in the all-day row and as a small mark in the week strip; a rhythm can be dragged from Rytmy onto the timeline to plan it (R05). | 2 |
| E8 | **Szablony dni**: save a day ("Dzień szkolny", "Weekend") and apply it to another day; extends copy day. | 2 |
| E9 | **Live Update as a day bar**: the progress bar shows today's tasks as coloured segments with the current task's glyph as the moving tracker. | 3 |
| E10 | **Command palette on the web** with quick-add and fuzzy search over tasks, rhythms, wishes and games. | 4 |

## 13. Testing and evidence

- `core`: unit tests for recurrence (month overflow, DST gap, every N weeks, weekdays,
  until, afterDone, tombstones, moved occurrences, all three edit scopes, deterministic
  ids), day layout, gap hints, icon guessing, `shiftRest`, the extended parser. Run on
  JVM and JS.
- Android: build, then side-by-side screenshots with the recording for each screen;
  interaction review on the Pixel (motion, haptics, drag); reduced-motion check;
  TalkBack labels on pills, circles and sheets.
- Stage 3 surfaces only count as done after real-device checks, including reboot and
  Doze, recorded in the roadmap.
- Web: unit tests for the store and outbox; a browser run through the main flows;
  phone ↔ web round trip on the deployed server.

## 14. Decisions this changes

- C05/C06/C07/D08 (Material look, graphite, sage accent) → Structured's dark look with
  the blue accent, black header, translucent capsule kept **(owner, 2026-12-18)**.
- D07 (four tabs) → Inbox, Plan, Rytmy, Więcej, Ustawienia + plus **(owner)**.
- D05 → web parses and expands recurrence in the browser through `core` compiled to JS.
- O06 resolved by §6.
- X05 "dark non-black default" → black header over a dark sheet, as in Structured.

## 15. Open question for the owner

- Calendar import (read-only events from the phone's calendars onto the timeline, as
  Structured does). Useful for school or work timetables, but it adds a permission and
  a second source of truth. Not planned unless the owner wants it.

## 16. Left to the builder

Exact spring constants, haptic primitive choices per device, pill height formula
tuning, the curated icon list and keywords, the full set of Polish gap hints and
microcopy, empty states, widget layouts, and the web framework version, each within
the rules above and checked on the device.
