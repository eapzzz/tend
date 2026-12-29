# Requirements and acceptance criteria

Acceptance criteria for the implementation. Track delivery status in the
[roadmap](../../ROADMAP.md). The
[decision register](decisions.md) distinguishes owner requirements from selected
design defaults. Future work must preserve those semantics.

## Tasks

| ID | Requirement | Acceptance |
| --- | --- | --- |
| T01 | Immediate capture. | One primary action opens a focused text field. A title alone can be saved to Inbox locally without a network request. Consecutive entry does not require reopening the composer. |
| T02 | Durable offline editing. | Created, edited, completed, and deleted tasks survive process death before sync and reconcile after reconnecting. |
| T03 | Organization. | Projects, optional sections, reusable tags, priorities, ordering, and saved filters support personal task organization. A task may have no project or date. |
| T04 | Subtasks. | Tasks can contain ordered child tasks. Completing a parent with unfinished children uses an explicit, consistent policy; child data is retained. |
| T05 | Independent dates. | Planned work date/time, hard deadline, and reminder time are distinct. Rescheduling work does not silently move the hard deadline. Date-only values do not shift across time zones. |
| T06 | Recurrence. | Calendar-based and completion-relative repetition are modeled distinctly. Retries and two-device completion do not create duplicate next occurrences. Detailed calendar edge rules are settled before implementation. |
| T07 | Native reminders. | An authorized device can show a reminder for a locally known task while offline, including useful completion/snooze actions. Permission loss and scheduling failures are visible. |
| T08 | Natural quick-entry syntax. | Polish dates and optional project/tag/priority syntax can be recognized with editable previews. Ambiguous input is not silently assigned a wrong date. Plain text capture always works. |
| T09 | Long-term plans. | A plan can hold notes and child steps with no mandatory deadline. A selected next step can be planned for Today without dating the whole plan. |
| T10 | Today and discovery. | Today shows planned work clearly; approaching hard deadlines remain discoverable separately. Search, project views, and filters expose tasks without requiring a manually maintained Today tag. |
| T11 | Recovery and history. | Accidental completion can be undone, completed work remains discoverable, and deferred synchronization does not lose the correction. |

## Rhythms

| ID | Requirement | Acceptance |
| --- | --- | --- |
| R01 | Single-event logging. | One action records an occurrence with an actual event timestamp and an undo action. Users can enter or correct an earlier event. |
| R02 | Elapsed time. | The tracker shows time since the most recent non-deleted event after reopening or rebooting, without needing a continuously running timer. Empty history has an explicit initial state. |
| R03 | Frequency statistics. | History and intervals are computed from event times, including backdated entries and corrections. Typical interval is labeled as an estimate; insufficient history is acknowledged. |
| R04 | Optional reminders. | A new tracker has no reminder. Users can opt into an interval-based reminder separately for each tracker and disable it without losing history. |
| R05 | Link to tasks. | A tracker can be planned as a task. Planning does not log an event. Completing the linked occurrence logs exactly once; undo reverses the linked event consistently. |
| R06 | Neutral presentation. | An observation-only tracker does not become overdue or receive punitive styling simply because time has passed. |

Initial examples: shaving, nail cutting, duvet washing, dusting, and computer
cleaning. Quantities, session durations, streak targets, and gamification are deferred.

## Larger purchases

| ID | Requirement | Acceptance |
| --- | --- | --- |
| W01 | Purchase goals. | Add a desired item with an editable price and optional link, image, and note; order the list and mark an item purchased or archived. |
| W02 | Sure account balance. | Read the selected account through the server-side integration, display its currency and freshness state, and keep credentials off clients. |
| W03 | Independent price coverage. | Each item compares its own price with the same balance. There is no reservation, allocation, total-goal savings claim, or deduction for other wishlist items. |
| W04 | Useful amounts. | For a positive price, show capped coverage and the shortfall or hypothetical balance after that one purchase. The label describes balance coverage, not a financial recommendation. |
| W05 | Missing or stale data. | No balance, unknown price, mismatched currency, integration errors, and stale snapshots have explicit states; none are treated as a fresh zero balance. |
| W06 | Purchase tracking. | Marking an item purchased does not write a bank transaction or locally subtract its price from Sure's balance. New balance data remains the source for future comparisons. |

There is no initial budgeting engine, savings bucket, spending reserve, automatic
transfer, future affordability forecast, or grocery-list module.

## Games

| ID | Requirement | Acceptance |
| --- | --- | --- |
| G01 | Curated backlog. | Add games to a personal list with status such as queued, playing, paused, completed, or dropped. Do not flood it with the entire Steam library by default. |
| G02 | Steam enrichment. | Display available playtime and unlocked achievements for matched games, with source and sync state. Missing/private data is not rendered as zero progress. |
| G03 | Honest completion. | Achievement percentage, playtime, and the user's completed status are separate. Do not derive story completion from playtime divided by HLTB duration. |
| G04 | HLTB investigation. | Validate access conditions and matching before automatic enrichment. Preserve a link/manual duration path if automation is unavailable; do not claim the automatic integration is delivered. |
| G05 | Estimated lengths. | When available, main-story, extras, and completionist lengths are distinct labeled estimates with source information. |

## Mini-apps

| ID | Requirement | Acceptance |
| --- | --- | --- |
| A01 | Room for more tools. | A new mini-app needs its own files and one entry in the list; the tile, search, deep link, shortcut and way back follow from it. |
| A02 | Out of the way. | A mini-app costs nothing at Tend's normal start: no map engine, database, location or network before it is opened. Returning leaves Więcej as it was. |
| A03 | Where to pay in cash. | For the chosen bank and account the screen names the best machine with the walk, fee and opening on arrival, says why it is not simply the nearest, always shows the nearest, and starts walking navigation to its exact position. ATMs can be added to the map and the list without changing that answer. |
| A04 | Honest data. | Every machine names its source and date. Unknown hours, fees and status are called unknown, estimates of the walk are marked, holidays and Sundays without trade are doubted. |
| A05 | Data that lasts. | The list refreshes itself; a broken, partial or missing source never removes machines from the phone. Bank rules update apart from machines. |
| A06 | Works without. | The list stays useful without network, server, map, exact or any location, and says what is missing. |
| A07 | Find it inside. | In a mall with a mapped inside the app shows the floors, the machines on them and the way from a door to the chosen one, step by step, also by lift only. A shop can be found by name. An unknown floor is called unknown and can be corrected; a mall without a plan works as any other place. |

## Cross-cutting requirements

| ID | Requirement | Acceptance |
| --- | --- | --- |
| X01 | Native Android. | Deliver an installable APK with native UI and platform integrations; a mobile website is not the phone deliverable. |
| X02 | Browser editing. | A computer browser can create and edit the same private records through the service, with keyboard navigation and an adaptive desktop layout. It opens and edits without a network and shows a change made elsewhere while it is open. |
| X03 | Publicly reachable private service. | Access works outside the home without VPN through Cloudflare Access (Google login in the browser, service token in the APK). The server verifies the Access JWT; application data and integration secrets are not public. |
| X04 | Coherent offline sync. | Pending operations survive restarts, retries are idempotent, deletions do not resurrect, and material conflicting edits are recoverable. |
| X05 | Material design and motion. | A Material 3 Expressive system (C29), dark non-black default, a floating dock, responsive motion, and haptics are reviewed as core product behavior. |
| X11 | Calm by default. | A new user can save a task with only a title; no streaks, badges, or punitive overdue styling; advanced controls appear only once used or requested. |
| X06 | Customization. | Provide a coherent default plus selected appearance, density, navigation/start-view, filtering, gesture, and reminder preferences. Exact controls are designed progressively, not all exposed on first launch. |
| X07 | Android entry points. | Support home-screen widgets for today and for capture, a Quick Settings capture action, launcher shortcuts and the share menu. These are distinct Android surfaces and must be validated separately. |
| X12 | School and wake-up feed. | With Home Assistant configured on the server, the school day and wake-ups appear without any entry by the owner and follow substitutions and free days. Without it, or while it is down, everything else works and the last known timetable stays with its age shown. |
| X08 | Recoverability. | Define data export, service backup/restore, and Android signing-key custody before relying on the app as the owner's primary organizer. |
| X09 | Accessibility. | Usable touch targets, screen-reader semantics, larger text, contrast, reduced-motion behavior, and keyboard focus are part of UI acceptance. |
| X10 | Measured speed. | Capture feedback and local persistence meet documented targets on the actual target phone; no unmeasured performance claims. |

See [quality](../engineering/quality.md) for the verification matrix and
[roadmap](../../ROADMAP.md) for delivery order.
