# Product brief

## Purpose

Tend brings everyday tasks, long-term intentions, occasional personal routines,
larger purchases, and a gaming backlog into one coherent personal application.
Its main job is to make capture and follow-through easy without forcing every
part of life into a deadline or a daily streak.

The initial owner wants to leave Todoist, finds free-tier deadline restrictions
limiting, and wants more customization. Existing Todoist tasks will be recreated
manually. Tend owns its task model and has no initial Todoist dependency.

## Audience and platforms

- One person initially; no household collaboration, sharing, or public profiles.
- Native Android APK on the owner's Google Pixel (Android 17).
- Browser companion on a computer with efficient keyboard interaction.
- A self-hosted homelab service reachable from outside the home without a VPN.
- Private data shared between clients and retained independently of a single phone.

The exact Pixel model, minimum supported Android version, domain, hosting topology,
and app distribution channel are not yet known.

## Core experiences

### Capture and tasks

Capture a thought without choosing a project or filling a form. Organize later
using projects, sections, tags, priorities, subtasks, filters, and dates. Support
quick household tasks such as vacuuming and the dishwasher, plus open-ended plans
such as learning Vim or Dvorak. Planned dates and hard deadlines remain independent.

### Rhythms

Log individual occurrences: shaving, cutting nails, washing a duvet, dusting, or
cleaning a computer. See when it last happened, elapsed time, and the frequency
supported by the recorded history. Reminders are optional. Quantity targets,
duration tracking, streak scores, and daily habit gamification are not initial needs.

### Larger purchases

Keep desired items such as a phone, monitor, computer, scale, or mouse. Compare
each entered price independently with the reported balance of a selected Sure
account. Show price coverage, the shortfall, or the balance remaining after that
single hypothetical purchase. This is a current-balance comparison, not savings
allocation or expenditure forecasting.

### Games

Curate a list of games to play, track own status, and enrich it with available
Steam playtime and achievements. Investigate HowLongToBeat play-length data with
honest uncertainty about automatic access and matching.

## Experience principles

0. **Calm by default (owner has ADHD):** nothing in Tend should become a chore.
   Capture needs only a title, advanced features stay out of sight until used,
   there are no streaks, guilt badges, or piles of red overdue items, and enjoyable
   touches reward rather than demand. Too strict minimalism is also wrong; tune it
   on real use.
1. **Immediate capture:** persist locally; network access never sits on the critical path.
2. **Purposeful design:** restrained Material 3 Expressive, a floating bottom capsule,
   dark graphite surfaces, strong hierarchy, and well-designed motion and haptics.
3. **Context over guilt:** long-term plans may have no deadline; event trackers may
   have no target interval or reminder.
4. **Coherence:** shared behavior and navigation, with layouts suited to each domain.
5. **Honest state:** distinguish local saves, synchronization, stale balances, estimated
   game lengths, and unavailable integration data.
6. **Ownership:** self-hosted private records, recoverable backups, and eventual export.

## Initial boundaries

No mobile PWA as a substitute for the native client, separate desktop application,
multi-user collaboration, Todoist synchronization, budgeting, savings buckets,
bank writes, AI assistant, social feed, or mandatory subscription is in the initial scope.
Additional ideas are documented separately in the [idea bank](ideas.md).

There is no requirement to recreate every collaborative Todoist feature. The
personal task capabilities in the [requirements](requirements.md) define the target.
