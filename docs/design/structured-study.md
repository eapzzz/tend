# Structured study (2026-12-18)

The owner decided on 2026-12-18 that Tend copies Structured's iPhone app nearly 1:1 in
look and features, keeps every Tend feature, and adds an AI assistant in a later stage.
This file records what Structured does, so each stage can be checked against it.

Sources: Apple App Store listing and screenshots (version 5.0.2, 2026-12-15), the
Structured help center (help.structured.app, articles read 2026-12-18), the colour
tokens in Structured Web's CSS, a November 2026 review (notchowl.com), and a
four-minute screen recording of the iPhone app (5.0.2, dark theme, blue app colour)
made on 2026-12-18. The recording stays on the owner's machine and is not committed;
colours below were sampled from it and corrected for its slight darkening (about
5–13 per channel, measured on the known palette colours).

Decided for Tend on 2026-12-18: **dark theme only, blue app colour** (Structured's
"night"). There is no light theme.

Not copied: their logo, app icon, illustrations and icon artwork.

## Look

**Task colours.** The iPhone colour picker offers eight swatches in this order. The
first four and the sixth match Structured Web's tokens; the others were sampled.

| Order | Name | Hex | Source |
| --- | --- | --- | --- |
| 1 | day (coral) | `#F88E87` | web token |
| 2 | dawn (orange) | `#F27C49` | web token |
| 3 | sunshine (yellow) | `#FFC630` | web token |
| 4 | leaf (green) | `#70B044` | sampled, approx. |
| 5 | night (blue) | `#5E96CB` | web token; **Tend's app colour** |
| 6 | forest (dark green) | `#007F5C` | web token |
| 7 | red | `#D4464A` | sampled, approx. |
| 8 | deep blue | `#1B5AA6` | sampled, approx. |

Web also has nature `#2F9E66`, midnight `#254E79` and twilight `#B85C7A`; the phone
picker scrolls sideways, so more swatches may follow. A custom palette is a Pro
feature. The app colour does not recolour existing tasks.

**Dark theme as recorded** (blue app colour):

| Role | Hex |
| --- | --- |
| page behind the header (status bar, date, week strip) | `#000000` |
| timeline sheet, editor body, sheets | `#19181B` |
| cards and grouped rows | `#252427` |
| row dividers | `#2A292C` |
| secondary buttons, chips, segmented track, dialog buttons | `#2C2B2E`–`#333235` |
| future task pill, running pill, timeline line | `#343434` |
| app colour: + button, filled pills, selected chips, Continue | `#5E96CB` |
| editor header (app or task colour, darkened about 15 %) | `#4F80AE` |
| check circle outline (task colour, about 60 %) | task colour |
| primary text | `#FFFFFF` |
| secondary text (time ranges, gap hints, trailing values) | white at about 55 % |
| tertiary text (hour labels, placeholders) | white at about 30 % |
| destructive text | coral-red `#F2706B` |

The past part of the timeline line and the dashes in a gap take the colour of the
task above. A "Focus" chip is a filled app-colour capsule with white text and a
target icon.

**Type.** SF Pro on iOS (Inter / Google Sans Flex on the web). Header date is large and
bold ("16. October"), the year in the accent colour with a chevron. Time ranges are
small grey ("3:30–3:45 PM (15 min)"), titles semibold black.

**Shapes.** Everything is round: capsule task pills, circular icon buttons, 20–28 px
card corners, full-width capsule primary buttons, floating sheets with side margins.

## Screens

**Day timeline (main screen).**
- Top, on black: the date ("18 December" bold white, "2026 ›" in the app colour), a
  round avatar/person button on the right, a week strip (Mon–Sun short names, day
  numbers, today in an app-colour circle) and under each day a cluster of tiny
  overlapping task icons in their colours.
- A `#19181B` sheet with rounded top corners and a grab handle sits under the strip.
  Pulling it down opens the week view. Swiping sideways changes the day.
- All-day tasks: a horizontal row of round icons with labels above the timeline. The
  Energy Monitor sits in the same row when enabled.
- Timeline: hour labels on the left, a vertical line connecting task pills. Each task
  is a capsule whose height grows with its duration (short tasks are circles).
  - Past and running tasks are filled with the task colour and a white glyph.
  - Future tasks are a light grey capsule with a coloured glyph.
  - A running task shows "9m remaining" and fills down to the current time, with a
    soft fade at the "now" line. The now time is printed bold on the left.
- To the right of each pill: time range plus duration, a ↻ mark for recurring tasks,
  the title, and a meta row (subtask count "0/4", energy ⚡2 or lotus 🪷1). On the far
  right a hollow check circle in the task colour.
- Gaps between tasks show a dashed line and a grey line of text with a small icon.
  After a gap that has passed: "Pause concluded. Onwards!", "Reflect on the respite.",
  "Downtime—recharge complete." Ahead: "Plan a snack in 55m?", "Major strides in
  1h 24m?", "3h to pursue passion." with the duration in the app colour, and in
  longer gaps an app-colour "+ Add Task" chip that creates a task there.
- Hour labels on the left show each task's start and end; the current time is printed
  bold white.
- Bottom: a floating translucent capsule tab bar (Inbox, Timeline, AI, Settings, with
  icons over labels; the active one is in the app colour on a darker inner capsule)
  and a separate app-colour circular + button. Timeline's icon switches to a grid in
  week view.
- Layout setting: Full (times, gap suggestions, dots under week days), Simplified (no
  gap suggestions, no dots), Minimal (no times either).

**Week view.** Opened by pulling the handle down, or by long-pressing the Timeline tab.
The header drops the day number ("December 2026 ›") and the icon clusters; the week
strip stays. Seven columns on black; each task becomes a capsule bar of its colour
spanning its time, with its glyph near the bottom, joined by thin lines in the task
colour. Short tasks are circles. Future days use the grey pill with a coloured glyph.
Hour labels sit on the far left with superscript minutes ("06⁰⁰"). The day sheet
shrinks into a floating translucent card above the tab bar showing the current or
next task. Swipe left/right changes the week; tapping a bar selects that task in the
card.

**Month view.** Tap the month title. A grid of days with task icons; tap a day to jump
to it; Today button; swipe between months; optional energy level overlay. Long-press
the month title jumps to today.

**Creating a task (three steps in one sheet).** The + button opens a sheet with an
app-colour header (✕, a round icon, the title field underlined) and the keyboard.
1. Title. While typing, the icon is guessed, and earlier tasks are listed as
   "Suggestions" (time, duration, icon). "Continue".
2. When. A date row ("Sun, 20 Dec 2026 · In 2 days ›", opens a month calendar sheet
   with a Today button), the Time wheel with the selected range in an app-colour
   capsule, and the Duration chips. Each section has a ··· button. "Continue".
3. Details: the editor below with "Create Task". The header pill grows into a capsule
   once the task has a duration. Closing with changes shows a small "Discard these
   changes?" popover anchored to ✕.

**Task editor.**
- Header in the task's colour: close ✕ and ··· (duplicate, etc.) in translucent circles,
  a large capsule with a white outline and the task glyph, a palette badge for colour
  and icon, the time range above an underlined title field, a meta row (↻, subtasks
  "0/2", notes) and the completion circle. The header continues the timeline: the
  neighbouring tasks' pills peek in above and below, joined by the line.
- Colour & Icon sheet: the colour row, "Suggestions" (guessed icons), "Recently Used",
  then icon categories (Clothes, Household, School, Office, Transport, …) with a
  search field and a category bar at the bottom.
- The icon is suggested while typing the title, and earlier tasks are offered as
  suggestions.
- Grey body with white cards:
  - date row ("Thu, Oct 16, 2025 · Today ›");
  - time row ("3:45–4:00 PM · 15 min ›") that opens a floating Time sheet: a wheel
    with the selected range in an app-colour pill, then duration chips (1, 15m, 30, 45, 1h,
    1.5h) with ··· for custom presets. A "detailed" mode picks start and end
    separately. Swiping the time row reveals "Make All Day".
  - Repeat row ("Every week · Friday ›") once the task repeats; until then a Repeat
    chip.
  - Alerts row ("3 Alerts · Nudge ›"); defaults are at start and at end, plus presets
    of 1, 5 or 15 min before or a custom time, and a per-task sound ("Nudge").
- Chips under the card: Repeat (until set), Energy (when enabled), Participants
  (sharing; skip).
- Subtasks show their own duration in brackets in the recording ("Warm-up (10 min)"),
  typed by hand.
- Delete Task is a red-text row at the bottom of the editor.
- A card with the subtask checklist (drag to reorder) and a notes field ("Add notes,
  meeting links or phone numbers…").
- Full-width app-colour "Create Task" / "Update Task" button.
- Editing a recurring task asks: this task only / all future tasks / all tasks.

**Repeat sheet.** A segmented control (Once / Daily / Weekly / Monthly), an "Every N
week(s)" stepper, weekday chips (app colour when selected), and start date and optional
end date. Monthly on the 31st falls back to the last day of shorter months; yearly
is monthly every 12 months. There are no hourly rules and no "last Thursday" rules.

**Inbox.** Big "Inbox" title over a list of cards, one per task without date or time:
the glyph in its colour on the left, the duration small above the title, and a + on
the right that schedules it.
- Swipe right completes, swipe left deletes.
- Completed tasks are listed in a section below.
- Drag a task onto the Timeline tab to schedule it.
- The inbox has its own + button.

**Replan.** Unfinished past tasks are shown one by one as cards:
- swipe up: reschedule (drop it on today/tomorrow or another day);
- swipe left: move to the inbox;
- swipe right: complete;
- swipe down: delete;
- plus skip and undo.

It can prompt at a chosen time, and an "overdue" reminder fires after more than 3
unfinished tasks in a row. Launched by long-pressing a date.

**Focus timer.** On a running task, "Focus Now" opens a full-screen countdown to the
task's end, with its subtasks and notes. You can hide the seconds. Optional Pomodoro
intervals (task of 45 min or more) or Deep Focus intervals (90 min or more) with
breaks. It ends when the task ends or is completed, and can be minimised. Mirrored in
the Live Activity (Lock Screen / Dynamic Island).

**Energy Monitor.** Optional. Each task gets a level: relaxing 🪷 (gives energy back),
neutral ⭕, or consuming 🔥 at several strengths. Points depend on level and length.
A daily limit is set, and a warning shows when the plan exceeds it. The meter shows
in the all-day row and as a level in the month view.

**Focus screen.** Tapping the running task's "Focus" chip opens a full-screen sheet in
the task's colour (soft gradient): a large countdown ("1:23:47", "REMAINING" under
it), the task's capsule drawn very large with a white outline, the task card with its
completion circle, and a bottom bar with Subtasks, Notes and Intervals. It can be
dragged down into a small floating card ("Focus Now"). Completing the task there
strikes the title through.

**Live Activity.** The first time, the Lock Screen card asks "Allow Live Activities
from Structured?". The card: black, the task glyph, "1:23:41 remaining", the title and
a completion circle.

**Settings.**
- Big "Settings" title over a profile avatar; grouped rows with coloured
  rounded-square icons and "Set Up ›" trailing text.
- Sections: Pro; Account (cloud, sharing waitlist); General (Notifications & Alerts,
  Customization, Advanced); Features (Replan, Energy Monitor, Cycle Seasons);
  Integrations (Awake, Calendars, Reminders, one sec, Widgets, Siri & Shortcuts,
  ChatGPT & AI Chats); Support; About.
- Notifications & Alerts: an explainer card with "Allow Notifications"; Sounds
  (Nudge); Default Alerts (At start of tasks, At end of tasks, 5 minutes before start,
  each removable, "Add New Alert"); All-Day Tasks; Planning Reminders (Morning
  Planning, Overdue Reminders toggles); Advanced ("Only use notification body");
  Troubleshooting (list of scheduled notifications).
- Customization: a live preview of the timeline at the top, App Color swatches with
  Edit Palette, Layout (Full / Simplified / Minimal segmented), Sound Effects (In-App
  Sound, In-App Haptics), Background Color (System / Light / Dark), Font (System /
  OpenDyslexic), App Icon.
- Advanced: First Day of the Week, Language, Automatic Backup, Smart Features
  (natural-language task creation, colour prediction, smart task icons, task
  suggestions, hide AI), Reset App.
- Replan setup: an explainer with the four swipes, a schedule (Off or a time),
  "Include Recurring Tasks", "Include All-Day Tasks", "Auto-Complete Events".

**Motion** (from 10 fps frames of the recording).
- Opening a task: the editor sheet rises from the bottom in about 0.3 s with a soft
  overshoot; the timeline behind it dims slightly.
- Completing: the circle fills with a check and throws a ring of small dots outwards
  (about 0.4 s), the strike-through draws left to right across the title, and the
  chips under it fade.
- Week view: as the handle is pulled, the day sheet slides down and shrinks into the
  floating card while the week bars appear behind it, about 0.5 s in total; the
  header text changes at the same time.
- Changing the day: the timeline slides sideways with the swipe; the week strip's
  circle moves to the new day.
- Dialogs and popovers grow from where they were triggered (the dropped task, the ✕
  button) and fade out on cancel.
- Sheets (Time, Repeat, Colour & Icon) float with side margins and rise over the
  editor; the ··· and ✕ buttons are 44 px grey circles.

**Other.**
- Undo / redo.
- Copy a task (Duplicate) or a whole day (long-press the date → copy, then paste on
  another day).
- Clear a day.
- Drag and drop everywhere: timeline ↔ all-day row ↔ inbox, onto another day, onto the
  + button to delete. While a task is dragged, the + button turns red with a bin;
  dropping a recurring task there asks "Delete this task?" with "Delete this task
  only / Delete all future tasks / Delete all tasks" (red text) and "Cancel" as
  stacked capsules in a translucent card. Long-press + and drag to create a task at a
  time.
- "Rise and Shine" and "Wind Down" recurring tasks frame each day; they are created at
  onboarding and can be edited.
- Completion gives a sound and haptic feedback.
- Planning reminder in the morning.
- Widgets: timeline, inbox, single task, subtasks; lock-screen icon widgets.
- App lock and backup/restore.
- Bulk edit on the web: select tasks, then shift time, change date or colour,
  complete, delete, make all-day or move to the inbox, with keyboard shortcuts.
- Calendar import (one way), Apple Reminders import, sharing timelines (5.0), Cycle
  Seasons, Apple Watch, CarPlay, MCP server and AI planning.
- No streaks or analytics on purpose.

## Mapping to Tend

| Area | Structured | Tend today | Plan |
| --- | --- | --- | --- |
| Day timeline with duration pills | yes | yes (own style) | rebuild 1:1 |
| Week strip with task dots | yes | partial | rebuild 1:1 |
| Week view (pull-down bars) | yes | no | add |
| Month view | yes | no | add |
| All-day tasks row | yes | no (date without time is a list) | add |
| Inbox | yes | yes | restyle, add swipe actions |
| Task editor sheet | yes | yes (own layout) | rebuild 1:1, keep project, priority, deadline, tags |
| Icon + colour per task | yes | emoji + 12 hues | switch to their 8 colours + an icon set |
| Recurring tasks with series edits | yes | no | add (resolves O06) |
| Subtasks checklist + notes | yes | parentId exists, no UI | add |
| Alerts per task, custom times | yes | no | add |
| Live Activity / Live Update | yes | no | Android 16 Live Update with progress |
| Focus timer with intervals | yes | no | add |
| Replan | yes | no | add |
| Energy Monitor | yes | no | add |
| Gap hints + "Add Task" in gaps | yes | no | add |
| Rise and Shine / Wind Down | yes | no | add as editable recurring tasks |
| Undo / redo, duplicate, copy day | yes | undo on complete/delete | extend |
| Drag and drop | yes | no | add |
| Layout modes, app colour, sounds, haptics | yes | partial | add |
| Widgets | yes | no | add |
| Desktop web with bulk edit | yes | no | build |
| Calendar import | yes | no | ask owner |
| Focus screen with intervals | yes | no | add |
| AI | yes | no | later stage, owner specifies |
| Sharing, Cycle Seasons, Watch, CarPlay, Reminders | yes | no | skip (one user, Android) |
| Projects, priorities, deadlines, tags, quick-add parser | no | yes | keep |
| Rhythms, wishlist, games, insights | no | yes | keep, restyle in the same look |
