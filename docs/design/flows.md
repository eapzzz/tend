# Interaction flows

These flows make the planned behavior reviewable before production code.
All names, prices, and balances here are synthetic.

## F01: Capture several thoughts

Open task capture from the app, a launcher entry point, or the supported Quick
Settings action. Focus the title and show the keyboard immediately. A title alone
can be saved. Persist locally, confirm the save, clear the input, and retain focus
for another entry. Queue synchronization separately.

Optional parsed dates, tags, projects, and priority appear as editable tokens.
Ambiguous parsing must not block plain capture. Dismissing an unfinished draft
must have a deliberate recovery policy. Verify process death directly after save.

## F02: Plan a small task and a long-term intention

"Odkurzyć" starts in Inbox and can move to Today without a hard deadline.
"Nauczyć się Vima" can live as an undated plan with child steps and a selected
next action. Planning one step for Today does not date or complete the whole plan.
Reordering and metadata editing should not require repeated full-screen forms.

## F03: Keep a real deadline while rescheduling work

A task is planned for Wednesday but must be delivered by Friday. Move the planned
work to Thursday; Friday's deadline remains unchanged. Show both in detail and
make the deadline distinguishable in the list. Resolve date-only versus timed
deadlines without changing a date when the device changes time zone.

## F04: Record an occasional activity

Open "Czyszczenie komputera" and tap "Zrobione". Record the event time locally,
show confirmation, and offer undo. Let the owner log "wczoraj" or choose another
past time. Recompute the last event and history using event time, not insertion time.
An empty tracker invites its first log and has no invented typical interval.

## F05: Turn a rhythm into today's task

From a rhythm, choose "Zaplanuj" and a day. This creates a linked task occurrence
without logging performance. Completion from the app, widget, or notification
creates one event tied to that occurrence. A retry or second client must not log
another event. Undo reverses the linked completion and its event together.

Direct logs remain independent from task-linked logs. Do not merge two genuine
events merely because they happened close together.

## F06: Decide whether a single purchase fits the balance

The selected account reports 1500 PLN. A 2000 PLN monitor shows 75% coverage and
500 PLN shortfall. A 400 PLN mouse shows full coverage and 1100 PLN hypothetical
remaining balance. Both use the same reported balance independently.

Changing item order has no financial effect. Do not reserve money or add up the
coverage of multiple goals. Show which account and snapshot are being used.
When the service fails, retain the last known snapshot with a visible stale/error
state. Unknown balance is not zero. Marking a purchase complete archives its goal
without manufacturing a bank transaction or manually subtracting from the snapshot.

## F07: Resume a game

Choose a queued game and mark it playing. Show available Steam playtime and
achievement counts separately from the owner's status. Optional HLTB data displays
an estimated full-game duration and source; it does not imply remaining story time.
Missing/private Steam data is explained without resetting a previous user status.

## F08: Edit on desktop and return to the phone

Create or change a task in the browser. Synchronization updates the phone when
connectivity and the selected push/sync transport permit it. Reconcile local edits
and reschedule a locally known reminder if its date changed. Show material conflicts
with recoverable values. A disconnected phone cannot schedule a new desktop-only
reminder until it receives the task.

## F09: Denied notification permission

Keep task capture and rhythm logging usable. Show reminder capability where it
matters and offer an appropriate settings path. Do not imply a reminder is active
when the OS prevented scheduling. Avoid repeatedly prompting on unrelated screens.

## F10: Desktop keyboard use

Support a documented in-app capture shortcut, Enter to save, Escape with a safe
draft policy, predictable focus, and list/detail navigation. A browser refresh
must not lose confirmed edits or quietly duplicate a submitted task.
