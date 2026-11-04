# Domain data and synchronization

Status: semantic design, not a database migration or implemented wire protocol.
Settle detailed schemas before independent clients implement incompatible contracts.

## Planned entities

| Entity | Important fields / relationships |
| --- | --- |
| Project / section / tag | Stable ID, name, order, optional hierarchy, lifecycle state. |
| Task | Title, notes, optional project/section/parent, priority, order, tags, dates, completion state, revision. |
| Recurrence rule / task occurrence | Calendar or completion-relative rule; stable occurrence identity and completion history. |
| Reminder | Target occurrence/tracker, scheduling rule, enabled state; device scheduling state is separate. |
| Rhythm | Name, optional group, optional reminder rule, archived state. |
| Rhythm event | Actual event time, record time, optional note, revision/tombstone, optional unique source task occurrence. |
| Purchase goal | Title, price/currency, optional link/image/note, order, purchased/archived state. |
| Account balance snapshot | Selected external account reference, signed amount/currency, fetch time, source timestamp when available, status. |
| Game | User-facing title, user status, optional matched source IDs and notes. |
| Game source snapshot | Provider, playtime, achievement data, estimated lengths, fetched time, availability/error state. |
| Client mutation | Unique operation ID, client ID, target ID, base revision, payload, queue state. |

Use stable client-generated IDs so offline records and their references survive
retries. Include server revisions and deletion tombstones in synchronized records.
Do not put actual account identifiers or source snapshots into public fixtures.

## Date semantics

Represent planned work, hard deadline, and reminder independently. A date-only
value is a local calendar date, not midnight UTC. A timed value includes an instant
and enough zone information to preserve the user's intent. Keep event occurrence
time distinct from creation/edit time so backdated rhythm logs sort correctly.

Before recurrence implementation, decide monthly overflow, daylight-saving gaps,
time-zone travel, missed occurrences, and completion-relative intervals. A weekly
calendar rule and "seven days after completion" have different meanings.

For date-only deadlines, define the boundary and display behavior explicitly;
do not silently infer an arbitrary reminder time. Date changes must trigger
appropriate reminder rescheduling on each device after synchronization.

## Rhythm calculations and links

Compute the latest event from non-deleted event timestamps. With no events, show
an initial state; with one event, show elapsed time without an invented interval.
With enough data, prefer a robust typical interval such as the median, with sample
count or an explicit limited-history state. Correcting or deleting history
recomputes the derived statistics and reminder anchor.

Enforce at most one active rhythm event per linked task occurrence. A completion
operation must atomically record task completion and its linked event on the server.
Apply the same intent atomically in the local database. Undo identifies the event
created by that completion; it must not delete an independent direct log.

Use idempotent completion identities and explicit correction operations. Decide
how to present genuinely concurrent complete/undo actions before shipping sync.
Do not deduplicate unrelated rhythm events based only on similar timestamps.

## Wishlist arithmetic

For a positive item price `P` and comparable signed balance `B`, in the same currency:

```text
coverage = clamp(B / P, 0, 1)
shortfall = max(P - B, 0)
hypotheticalRemaining = B - P
```

Use integer minor units or exact decimal money handling, never binary floating-point
for stored money. Percentage formatting can round for display. Keep unknown price
and unknown balance distinct from zero. Handle a genuinely zero-price item explicitly
without division; a negative balance shows zero coverage and its signed value.

Every goal is evaluated independently. Reordering or completing a goal does not
reserve funds, reduce another goal, or alter Sure data. A fetched balance already
reflects whatever Sure knows; never subtract a marked purchase a second time.

For the first integration, require a selected supported cash account and matching
goal currency. A currency mismatch has an explicit unavailable-comparison state;
do not manufacture an exchange rate. Foreign-exchange conversion is a separate
future decision. Snapshot fetch time is not necessarily the bank's update time.

## Offline mutation lifecycle

1. Validate a user operation and persist its domain change plus outbox entry in
   one local transaction. Then acknowledge the save in the UI.
2. Retry persisted operations with stable operation IDs after connectivity returns.
3. Authenticate and validate on the server. Apply operations transactionally and
   return the canonical revision; replay returns the same logical result.
4. Pull changes with an opaque server cursor, merge, and acknowledge the local
   operation. Losing an acknowledgment must not duplicate the effect on retry.
5. Retain pending/rejected/conflicting state visibly and preserve recoverable values.

Cursor expiry requires a defined full-resync path that preserves unsent mutations.
Server rejection must not simply discard locally acknowledged input. Order dependent
operations and use explicit compensation when an undo races an in-flight mutation.

## Conflicts and deletion

- Use revisions to detect conflicting changes, not client wall-clock timestamps
  as a universal winner. Automatically merge demonstrably independent fields only.
- Preserve and expose incompatible task title/date edits rather than silently
  losing the earlier value. A material-conflict UX is a required design task.
- Treat completion, recurrence generation, and linked rhythm events as domain
  operations, not independent field patches.
- Use tombstones so a stale device cannot resurrect deleted data. Define retention
  and full-resync semantics before purging tombstones.
- Keep user-owned game status separate from provider statistics. Refreshing a
  snapshot cannot mark a game complete or overwrite a personal note.
- Keep device-only alarm identifiers separate from synchronized reminder intent.

## Shared contract gate

Before Android, web, and server work proceeds independently, agree on entity IDs,
date types, money representation, mutation envelopes, revision conflicts, cursors,
error shapes, and idempotency retention. Add synthetic cross-client fixtures for
these semantics. The documentation foundation does not pretend those API details
are already finalized.
