# Integrations

Research baseline: **2026-11-04**, updated **2026-12-08**. No owner account or
credential has been connected yet.
References are collected in [sources](../research/sources.md).

## Sure

**Goal:** read a selected account balance for independent purchase-price coverage.
The owner's Sure runs as a Compose stack on the same host; the Tend server reads it
over the shared internal Docker network, so no Sure endpoint needs to be public.
The current upstream OpenAPI describes account/balance resources and API-key
authentication. This does not establish what the owner's installed version supports.

Before implementing a live adapter:

1. Discover the installed version and supported read endpoints without exposing
   private configuration in issues or logs.
2. Confirm the actual account response, currency, balance meaning, and freshness
   fields. Select the owner's intended cash account.
3. Use a read-only credential/scope where supported; keep it on the Tend service.
4. Normalize exact money amounts and source/fetch timestamps into a balance snapshot.
5. Exercise success, stale data, unavailable service, revoked credentials, and
   mismatched currency using safe fixtures before live acceptance.

Fetch in the background or through a coalesced explicit refresh, with rate-aware
caching. Do not turn rendering a wishlist into a burst of Sure requests. Read only
what the comparison needs; bank transaction import is not required for the first version.

No budget inference, savings allocation, balance mutation, bank transfer, or
transaction creation is part of this adapter. The UI says the reported balance
covers an item's price; it does not guarantee that all ordinary expenses are covered.
Do not present a fetch timestamp as proof of a recent underlying bank import.

## Steam

**Goal:** enrich a curated queue with available library metadata, playtime, and
achievements. The Steam interfaces expose owned-game and achievement operations;
available data depends on the profile, game, and usable credentials.

- Keep provider app IDs separate from Tend game IDs. Match explicitly and provide
  a correction path for editions, remasters, and similarly named games.
- Use supported user-facing Web API access. Do not require publisher-only access
  or ship a service API key in the APK/browser bundle.
- Refresh in background batches and cache. A failed refresh leaves the user's
  queue, game status, and notes intact.
- Display unavailable/private/unsupported data distinctly from a real zero value.
- Treat playtime as provider-reported time and achievements as unlocked counts.
  Neither is a universal story-completion percentage.
- A "completed" game status is the owner's decision unless a future, explicitly
  supported game-specific integration establishes another reliable signal.

No game launching, Steam authentication manipulation, or writing achievements is
planned. Exact profile setup and API response behavior require live verification.

## HowLongToBeat

**Desired outcome:** show distinct main-story, extras, and completionist estimates.
Research found community wrappers. An official public API contract was not verified,
and the website could not be inspected through the research browser's access policy.
This is uncertainty, not proof that automation is forbidden or guaranteed to work.

Before selecting an automatic adapter, verify current access conditions, permitted
use, attribution, caching, and a maintainable data path. Do not bypass access controls
or build core task functionality around a changing website endpoint.

Alternative to evaluate first: IGDB (Twitch developer credentials) publishes
time-to-beat estimates and cover art through an official API; check its current
terms and data quality before choosing.

Preserve a source-link/manual-duration path if automation is unavailable. Keep the
source, estimate type, and freshness identifiable. Validate game and edition matching.
Never display `playtime / HLTB duration` as measured campaign completion or a reliable
remaining-time estimate. Automated HLTB delivery remains conditional until verified.

## Todoist

No integration in the initial scope. The application replaces Todoist and the owner
will manually recreate existing tasks. Do not implement OAuth, a two-way sync,
or an import subsystem as bootstrap work.

## Android notifications and reminders

Use native notification channels with appropriate actions and a clear permission
request at the point of need. Store reminder intent durably. Local reminders for
known records should work without network access when OS permissions allow them.

Exact alarm scheduling and notification delivery have distinct permission and
platform constraints. Choose APIs based on current Android requirements and app
eligibility; do not assume unrestricted exact-alarm access. Reconcile scheduling
after reboot, time/date changes, synchronization, edits, completion, and permission
changes. Check current force-stop and battery-management behavior on the real phone;
do not promise delivery under every OS suppression state.

WorkManager is for background synchronization, not a substitute for an exact
user-selected reminder time. Prompt desktop-to-phone updates use FCM data-only
"sync now" pings (no personal content) and need connectivity. A change made while the phone is unreachable cannot
be locally scheduled until received.

Completion and snooze actions must operate on a stable occurrence, tolerate repeated
delivery, and update the same local data used by the app and widgets.

## School and wake-up (Home Assistant)

`GET /api/day` returns `DayFeed` (`core` `School.kt`): school days with lessons and
their changes, announced tests, wake-ups by date, a status and the fetch time. The
server reads two calendars and one sensor from Home Assistant with a long-lived token
of a non-administrator user, caches for five minutes and keeps the last good answer as
`stale`. The phone caches the feed and draws the school block from it; nothing is
stored as a task or synced. Setup: [self-hosting](../operations/self-hosting.md).

## Android entry points

- **Quick Settings tile:** a compact frequent action, initially task capture.
  Respect lock-state and current activity/dialog launch restrictions. This is the
  top pull-down panel mentioned by the owner.
- **Home-screen widgets** (Glance): "Dziś" shows the current or next thing and the rest
  of the day with working checks; "Dodaj" opens quick add. They redraw when their
  content changes, at every start and end on the line, and at midnight. Consider rhythm
  widgets later.
- **Launcher shortcut and share target:** quick capture from the launcher or shared
  text/links. Preserve the source link without making remote fetching mandatory.

Tiles and widgets have different APIs and capabilities. Do not represent a tile as
an arbitrary full interactive widget in the system panel. Validate their real
behavior and appearance on the target Pixel rather than only in mockups.
