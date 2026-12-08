# Design direction

Status: selected creative direction, being implemented; validate on the device.
The owner delegated detailed design and did not supply reference applications.

## Character

Tend should feel precise, calm, personal, and quick. Use Material Design 3 as a
real component and interaction system, with restrained Expressive shapes and
motion. Avoid generic dashboard grids, decorative statistics, arbitrary gradients,
oversized empty cards, and visual effects that interfere with reading or action.

Design through real journeys: writing several thoughts, moving a task to Today,
checking a hard deadline, logging a shave, comparing a monitor price, and returning
to a game after a break. Use synthetic content in every design artifact.

## Navigation and layout

Four primary destinations in a floating bottom capsule:

| Destination | Polish label | Main content |
| --- | --- | --- |
| Tasks | Zadania | Today, Inbox, upcoming work, projects, longer-term plans, filters. |
| Rhythms | Rytmy | Last-event information, quick logging, optional reminders, history. |
| Wishlist | Zakupy | Larger purchase goals and independent price coverage. |
| Games | Gry | A curated queue, current games, and available integration data. |

Today is the selected initial task view. Restore per-tab navigation and scroll
position. Keep search, settings, and local filters subordinate to the core actions.

The capsule is visibly separated from the screen edges and gesture area. The owner
asked for something that reads like Apple's Liquid Glass but in Material 3 language:
a translucent tonal surface that blurs the content scrolling behind it, a soft
highlight edge, subtle elevation, readable labels, and an animated active indicator
that slides and morphs between tabs. Keep text contrast safe over any content (tint
strength is a design token), and fall back to an opaque tonal surface when blur is
unavailable or the user enables reduced transparency. Material floating toolbars
are useful references; a toolbar is not automatically a navigation component.

Provide an always-reachable task capture action with stable meaning. Local
actions such as adding a rhythm or a purchase must be clearly labeled; do not
silently change a global capture button's behavior by tab. Validate whether a
separate attached action or another placement fits best on the actual phone.

Respect gesture insets and IME transitions. Keep focused inputs and the last list
row visible. Decide capsule behavior during composition through prototype testing;
do not let auto-hide behavior make core navigation unpredictable.

On desktop, use a navigation rail or sidebar, keyboard shortcuts, and optional
list/detail panes. Preserve semantic familiarity while using the wider space.
Browser shortcuts are in-app shortcuts, not promised system-wide hotkeys.

## Appearance

The first build used dark graphite with a sage accent; the owner rejected it on
2026-12-08 as generic "AI colours". The current direction, implemented in
`android/.../ui/Theme.kt`, is a plum-ink night with a warm marigold accent and a
set of named hues that items carry themselves (Tiimo/Structured-style colour and
symbol per task, project, rhythm and wish). Contrast still needs a formal check.

| Role | Token |
| --- | --- |
| Background (night) | `#1A1625` |
| Surfaces 1 / 2 / 3 | `#221D30` / `#2B2540` / `#352E4C` |
| Hairline | `#40385A` |
| Text / muted / faint | `#F4EFFB` / `#A9A0BF` / `#6F6787` |
| Accent (add, now, active tab) | `#FFC55C` on `#2A1B00` |
| Danger (overdue only) | `#FF8A7A` |

Item hues are stored by name on the record (coral, peach, marigold, lime, mint,
teal, sky, periwinkle, lilac, rose, sand, slate), so clients can render them in
their own palette. Items without a hue get a stable one derived from their id.

Typography: Bricolage Grotesque (variable width and optical size) for display
numbers and titles, Figtree for interface text; both SIL OFL 1.1, licences ship
in the app. The memorable elements are the day timeline of coloured capsules and
the inline-highlighted quick add; everything else stays quiet.

Use semantic color roles for task priority, hard deadlines, errors, and selection.
Check actual contrast before approving a component. Do not encode meaning through
color alone. A device-derived dynamic palette can be added as a customization
option without losing hierarchy or contrast.

Use platform-appropriate typography with a controlled scale. Compact task rows
need legibility and generous hit areas, rather than large display typography.
Rhythms can emphasize elapsed time; wishlist items can emphasize the object and
shortfall; games can use covers without making tasks equally image-heavy.

Use a consistent icon family. Label unfamiliar actions. Avoid emoji as the default
navigation system and do not place essential actions behind unexplained gestures.

## Domain layouts

- **Tasks:** dense enough to scan; title first, small meaningful metadata, quiet
  hierarchy for subtasks. Distinguish a planned day from a hard deadline visually.
- **Rhythms:** clear elapsed time, last event, and one obvious log action. Show a
  typical interval only when history supports it. Use neutral observation states.
- **Wishlist:** item, price, price coverage, shortfall or remaining balance, and
  account freshness. Use the same progress meaning across every card.
- **Games:** curated statuses and cover art, with playtime, achievements, and
  estimated total length treated as different information.

## Motion and feedback

| Interaction | Intended behavior |
| --- | --- |
| Quick capture | Immediate input response; composer expands without waiting for data. |
| Save / complete | Immediate local feedback; rows settle smoothly; undo remains reachable. |
| Open details | Spatial continuity between the selected item and its details. |
| Change tab | Active indicator moves; destination restores state without decorative delays. |
| Log a rhythm | Brief confirmation and appropriate haptic feedback; corrected elapsed time. |
| Balance refresh | Update values calmly; avoid replaying celebratory funding animations. |

As prototype starting points, explore roughly 120-180 ms for micro feedback and
220-320 ms for larger transitions. These are design defaults, not measured timing
claims. Favor interruptible movement, restrained springs, and clear cause and effect.
Do not gate input on animation completion or animate every element on screen entry.

Honor system reduced-motion and haptic settings. Reduced motion preserves feedback
and focus without requiring spatial transitions.

## Customization

Start with a coherent default. Introduce accent selection, list density, visible
metadata, pinned filters, start view, reminder/snooze preferences, and selected
gesture mappings progressively. A reset-to-defaults path must exist. Avoid a giant
settings wall before the first task can be saved.

## Required states and review

Design empty, populated, selected, editing, saving locally, pending sync, conflicting,
offline, stale integration, unavailable integration, and permission-denied states.
Use at least 48 dp Android touch targets and validate large text, TalkBack, keyboard
focus, one-handed use, gesture navigation, and reduced motion.

Before production UI, create two thoughtful variants of the task screen and
capsule, then select one through interaction review. No variant is approved merely
because its static screenshot looks attractive. See [flows](flows.md) and
[quality](../engineering/quality.md).
