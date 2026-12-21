# Capture, tasks and a day that fills itself in

Status: design by the assistant, delegated by the owner on 2026-12-21; being built as 0.7.

## 1. Why

The owner's verdict on 0.6: the look is right, the task side is not. Tend became a good
copy of Structured and a poor replacement for Todoist. Adding one thing takes three
screens, priority cannot be set in the editor at all, the Inbox shows neither priority
nor deadline, and nothing explains how an Inbox task relates to the day's line. Ideas
arrive at random moments and have to be saved before they are gone; most things to do
today have a priority and a deadline but no hour.

Two more reports: the plan showed the wake-up at 07:00 on a day when Daybreak rang at
09:00, and the school block has to be corrected by hand each time a lesson changes.

## 2. Goals and limits

- Saving a thought takes one tap, typing and Enter, from anywhere on the phone.
- A task needs only a title. Day, hour, priority, deadline and project are separate
  and each is one tap away.
- One list answers "what is there to do", the day's line answers "when".
- The school block and the wake-up follow reality without the owner touching them.
- Finish S3: widgets and the Quick Settings tile.

Not goals: streaks, scores, overdue counters, automatic rescheduling without asking,
writing anything back to Librus or Daybreak, the web app (S4), AI (S5).

## 3. Approaches

| | Approach | Trade-off |
| --- | --- | --- |
| A | Keep the Inbox and the three-step flow, add priority and deadline fields. | Smallest change; adding stays slow and the two worlds stay apart. |
| B | A second app mode: "Todoist" tab and "Structured" tab with their own tasks. | Clear screens, but the same task would have to be moved between two systems. |
| **C (pick)** | One task, with the hour as an optional property. A quick add that is the only way to add, a Zadania tab that replaces Inbox, and a "without an hour" stack on the day that trades tasks with the line by dragging. | Rewrites the Inbox, the add flow and the old project screen; removes more code than it adds in the editor. |

## 4. The system

### One task, one property at a time

| The task has | It lives in |
| --- | --- |
| only a title | Inbox |
| a project | its project |
| a day | "Bez godziny" on that day, and Zadania → Dziś when the day comes |
| a day and an hour | the day's line |
| a deadline | wherever it already is, plus the day it is due |

Nothing is ever copied between lists. Taking the hour away moves the task from the line
to the stack above it; giving one moves it back.

### Order

`TaskOrder.rank`: priority 1–4, raised to 1 when the deadline is today or past and to 2
when it is tomorrow or the day after. The deadline chip on the row shows why. Then the
nearer deadline, then the newer task. The order is the same in every list and widget.

### Quick add

The + opens a panel on the keyboard, over the current screen. One field, the Polish
parser highlights what it understood, chips underneath: day, hour, priority, deadline,
project. A chip opens its choices in place (no dialog, the keyboard stays). A label says
where the task will land. Enter saves, the panel stays open for the next thought and
keeps its day and project. Several pasted lines become several tasks. "Więcej" carries
the draft into the full editor. The editor's title and time steps are removed.

The day starts from where the owner is: the shown day on Plan, today in Dziś, nothing in
Inbox, the project in a project. A gap on the line passes its hour.

The same panel opens without the rest of the app from the Quick Settings tile, the
widgets, the launcher shortcut and Android's share menu (a shared link lands in notes).

### Zadania (replaces the Inbox tab)

A row of views: **Dziś**, **Inbox**, **Ważne** (grouped by priority), **Nadchodzące**
(by day, with tests from school), then projects. Rows show the priority as the colour of
the check ring plus a written P1–P3, the deadline, project, length, and subtasks.
Swipe right finishes. Swipe left, or a long press, opens one small sheet with day,
priority, deadline, project and "find a free slot".

### Plan

"Bez godziny" becomes a list with priorities above the line. Each row can be dragged onto
the line, or sent to the first free slot with one tap. A task dragged from the line onto
the stack loses its hour. A task due that day shows there too.

### Co teraz?

For the moment when everything is equally loud. One card at a time: the most pressing
task that fits before the next thing on the line, with the reason in words. "Zaczynam"
puts it on the line now and opens Focus, "Inne" shows the next one.

### School

The Tend server reads the school timetable calendar from Home Assistant (read only) and
the phone caches it. The plan draws one block from the first to the last lesson that is
not cancelled. Substitutions, tests and the current lesson show on the block; a tap opens
the lessons. No lessons, no block. The block is computed, never stored as a task, so
there is nothing to delete. If the plan still has a hand-made repeating "Szkoła", Tend
offers once to end it. A test can become a study task with its deadline set.

### Wake-up

Two sources, both read only: Daybreak's plan for the next seven days through Home
Assistant, and the phone's own next alarm. The phone remembers the wake-up of each day.
A remembered time may change until it has passed and is fixed afterwards, so a later
alarm, a snooze or a nap no longer moves this morning. Only alarms between 03:00 and
13:00 count. A time moved by hand still wins, the weekly plan is the last resort.

### Quiet helpers

Both are off by default: a morning note at the wake-up (school hours, how many tasks,
the most important one) and an evening note an hour before bedtime (what is left,
tomorrow's tests). Two switches in Settings; they replace the unused `morningPlanningAt`
and `replanAt` preferences.

### Widgets and tile

- **Dziś**: the current or next thing with its time, then tasks by rank with a check that
  works on the home screen. In its small size only the current thing.
- **Dodaj**: one expressive button that opens quick add.
- Quick Settings tile "Dodaj zadanie".

## 5. Motion

Springs from `ui/Motion.kt`; "Ogranicz animacje" replaces movement with fades.

| Moment | Motion |
| --- | --- |
| Quick add | The + grows into the panel; recognised words pop their chip; choices slide in place; a saved task flies up as a pill; the send button turns through a cookie shape. |
| Completing | The ring blooms, the title is struck through from left to right, then the row folds away and the rest closes up. |
| Views in Zadania | Shared axis in the direction of the chip; rows rise one after another; counts roll. |
| Day change | The timeline follows the finger and springs over. |
| Drag on the line | On release the task settles into its slot instead of jumping back first. |
| Stack ↔ line | The lifted row floats with a live hour label; the slot opens where it will land. |
| Co teraz? | Cards are dealt and thrown; the shape behind the icon turns and morphs. |
| School block | Lessons fill one by one; the current one breathes. |

## 6. Data and server

No change to stored records. `GET /api/day` returns `DayFeed`: status (`ok`, `stale`,
`error`, `unconfigured` as for the balance), fetch time, school days with lessons, tests,
and wake-ups by date. The server asks Home Assistant for the calendars and one state,
caches for five minutes and keeps the last good answer as stale.

Configuration: `TEND_HA_URL`, `TEND_HA_TOKEN`, `TEND_HA_TIMETABLE`, `TEND_HA_AGENDA`,
`TEND_HA_WAKE`. Entity names contain personal data, so they exist only in the server's
`.env`. Without them the endpoint says `unconfigured` and Tend works as before.

## 7. Failure cases

| Case | Behaviour |
| --- | --- |
| Home Assistant or the server is down | The last cached timetable stays, the school sheet says how old it is. |
| All lessons cancelled | No block. |
| Lessons cancelled in the middle | The block spans the gap; the cancelled lesson is hollow. |
| Timetable not published yet | No block for that day. |
| Two tests in one subject and topic on one day | Shown once. |
| Alarm switched off after it was remembered | The remembered time is dropped, because the phone's next alarm is later. |

## 8. Evidence

Unit tests for order, school parsing, wake-up memory and picking; a server test with
synthetic calendars; an emulator pass over every changed screen. The live Librus and
Daybreak data, widgets on the owner's launcher and the tile need the owner's phone and a
deployed server.
