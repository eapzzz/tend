# Domain data and synchronization

Status: selected design (2026-12-08), implemented in `core`, `server` and `android`.

## Planned entities

| Entity | Important fields / relationships |
| --- | --- |
| Project / section / tag | Stable ID, name, order, optional hierarchy, lifecycle state. |
| Task | Title, notes, optional project/section/parent, priority, order, tags, dates, completion state, sync fields. |
| Recurrence rule / task occurrence | Calendar or completion-relative rule; stable occurrence identity and completion history. |
| Reminder | Target occurrence/tracker, scheduling rule, enabled state; device scheduling state is separate. |
| Rhythm | Name, optional group, optional reminder rule, archived state. |
| Rhythm event | Actual event time, record time, optional note, tombstone, optional unique source task occurrence. |
| Purchase goal | Title, price/currency, optional link/image/note, order, purchased/archived state. |
| Account balance snapshot | Selected external account reference, signed amount/currency, fetch time, source timestamp when available, status. |
| Game | User-facing title, user status, optional matched source IDs and notes. |
| Game source snapshot | Provider, playtime, achievement data, estimated lengths, fetched time, availability/error state. |

Use stable client-generated IDs so offline records and their references survive
retries. Synced records carry `updatedAt`, `deleted`, and `seq` (see below).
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

## Synchronization (simple by design)

One person, a phone and a browser. Conflicts are rare, so the protocol is small:

1. Every synced record has a client-generated UUID, `updatedAt` (epoch ms of the
   last local edit), a `deleted` flag (tombstone), and a server-assigned `seq`.
2. The phone saves an edit and marks the record dirty in one Room transaction. The
   UI never waits for the network.
3. **Push:** `POST /api/sync/push` with whole dirty records. The server keeps the
   incoming record only if its `updatedAt` is newer than the stored one (last write
   wins per record) and assigns it the next `seq`. Re-sending the same record is a
   no-op, so retries are idempotent.
4. **Pull:** `GET /api/sync/pull?since=<seq>` returns records with a larger `seq`
   in pages. The phone applies them unless it holds a newer dirty local edit. If the
   returned `maxSeq` is below the phone's cursor, the server was restored from a
   backup: the phone resets its cursor to 0 and pulls everything again.
5. Deletions are tombstones, so a stale device cannot resurrect a record.
6. A copy in a file (`core` `Backup`, `data/Copies.kt`, C62) holds the records as they are, and from the phone its settings,
   school goals, marks on machines, the arrangement of Dom and the alarm of Pobudka, without any address or key. Restoring writes
   those that differ with a new `updatedAt`, so they win everywhere; undoing does the same with the old ones.

Rhythm events are immutable records with their own IDs; logging the same event twice
is the same record. A task linked to a rhythm logs its event with an ID derived from
the task occurrence, so completing it on two devices still produces one event.

Shortcut: last-write-wins trusts device clocks (NTP-synced phones and PCs). If lost
edits ever show up in practice, add per-field merge or a revision check then.

## Integration data

Provider snapshots (Sure balance, Steam playtime/achievements, game lengths) live
in separate server-side records and never overwrite the owner's own fields such as
game status or notes.
