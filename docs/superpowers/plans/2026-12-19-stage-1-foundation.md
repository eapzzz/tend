# Stage 1 Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Lay Tend's new foundation. `core` compiles to JVM and JS, the task model can
express colours, icons, checklists, alerts, energy and recurrence, and the Android app
wears Structured's dark-and-blue design system inside the new five-item navigation. The
existing screens stay plugged in until stage 2 replaces them.

**Architecture:** `core` becomes a Kotlin Multiplatform module (`commonMain` + `jvmMain`
+ `js`). Shared logic moves to `kotlinx-datetime`; JVM-only network helpers stay in
`jvmMain`. Recurrence is pure functions that return record changes; nothing in
stage 1's UI creates a series yet. On Android a token layer (`Tok`) replaces the old
plum palette. The old `Ink` names become a thin bridge onto the tokens, so every
existing screen takes the new look without being rewritten.

**Tech Stack:** Kotlin 2.5.0 Multiplatform, kotlinx-serialization 1.13.0,
kotlinx-datetime 0.8.0, Compose (BOM 2026.12.00), haze 2.2.0, Inter (OFL), Material
Symbols Rounded (Apache 2.0), Python fontTools for the icon subset.

**Spec:** [rebuild design](../specs/2026-12-19-structured-rebuild-design.md) (§5 stage 1,
§6 data model, §7 design system, §8 navigation). Visual reference:
[Structured study](../../design/structured-study.md).

## Global Constraints

- Android: minSdk 31, targetSdk 37, compileSdk 37.2; Pixel is the reference device.
- Dark theme only. The accent is the app colour, default night `#5E96CB` **(owner)**.
- Tokens: bgTop `#000000`, sheet `#19181B`, card `#252427`, divider `#2A292C`, control
  `#2F2E31`, pillIdle `#343434`, onAccent `#FFFFFF`, text white, text2 55 % white, text3
  30 % white, danger `#F2706B`.
- Palette in picker order: coral `#F88E87`, orange `#F27C49`, yellow `#FFC630`, leaf
  `#70B044`, night `#5E96CB`, forest `#007F5C`, red `#D4464A`, deep blue `#1B5AA6`.
- Navigation: Inbox, Plan, Rytmy, Więcej, Ustawienia, plus a separate round accent +
  button **(owner)**.
- Polish UI, English code and docs (D09). English Conventional Commits ending with
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`. Push to `main`, never force.
- New task fields are optional with defaults; `TendJson` keeps `encodeDefaults = false`,
  so old records re-encode byte-identical.
- Synthetic fixtures only. No Structured artwork, no recording frames, no personal data
  in the repo.
- Every Android build for the phone goes through `android/publish.sh` to the LAN F-Droid
  repo, after reading HOMELAB_11_Conventions, section "Android apps".
- Check official docs for any version not listed above before adding it
  (`@js-joda/timezone`, fontTools).
- Downloading the Inter and Material Symbols font files needs the owner's OK in chat
  (name, source and size), asked when Task 5 starts.

## Review Focus

1. **The owner's real records after upgrade.** Tasks, projects, rhythms and wishes
   written by 0.2 carry the 12 old hue names and emoji. They must still decode, show a
   sensible colour, and re-encode byte-identical. Pinned in Task 2
   (`legacyRecordsRoundTrip`, `legacyHueMapsToPalette`).
2. **Quick-add regressions from the new duration and bare-hour rules.** "kupić 3 jabłka
   jutro", "jutro 3 jabłka" and "spotkanie o 3 sprawach" must keep their numbers in the
   title. Pinned in Task 4 (`bareNumbersStayInTitle`).
3. **Calendar edges in recurrence.** The 31st through February in a leap year, every
   2 weeks across a year with ISO week 53, `until` on a non-matching day. Pinned in
   Task 3 (`monthlyOn31stFallsBack`, `everyTwoWeeksAcrossYearEnd`, `untilIsInclusive`).
4. **JS behaves differently from the JVM** (Unicode `\p{L}`, lookbehind, time zones).
   All parser and rhythm tests live in `commonTest`, so they run on both. Pinned in
   Task 1 (`./gradlew :core:allTests`).
5. **Old navigation state.** A stored `startTab = "TASKS"`, "WISH" or "GAMES" from 0.2
   must open a valid tab, and Back from a Więcej sub-screen must return to Więcej. Pinned
   in Task 7 (`Tab.fromStored`, plus a device check).

---

### Task 1: `core` to Kotlin Multiplatform, no behaviour change

**Files:**
- Modify: `gradle/libs.versions.toml` (add `datetime = "0.8.0"`, library
  `kotlinx-datetime`, plugin `kotlin-multiplatform`, and `jsJoda` once checked on npm)
- Modify: `build.gradle.kts` (add `alias(libs.plugins.kotlin.multiplatform) apply false`)
- Modify: `core/build.gradle.kts`
- Move: `core/src/main/kotlin/tend/core/{Model,Money,QuickAdd,Rhythms,Sync}.kt` →
  `core/src/commonMain/kotlin/tend/core/`
- Move: `core/src/main/kotlin/tend/core/Links.kt` → `core/src/jvmMain/kotlin/tend/core/Links.kt`
- Move: `core/src/test/kotlin/tend/core/CoreTest.kt` → `core/src/commonTest/kotlin/tend/core/CoreTest.kt`
- Move: `core/src/test/kotlin/tend/core/LinksTest.kt` → `core/src/jvmTest/kotlin/tend/core/LinksTest.kt`
- Modify callers: `server/src/main/kotlin/tend/server/App.kt:116-118`,
  `android/.../ui/Capture.kt:124`, `android/.../ui/ProjectScreen.kt:104`,
  `android/.../ui/RhythmScreen.kt:65`, `android/.../ui/RhythmsScreen.kt:90,93`,
  `android/.../ui/TasksScreen.kt:402`
- Create (generated, committed): `kotlin-js-store/yarn.lock`

**Interfaces:**
- Produces: `QuickAdd.parse(text: String, today: kotlinx.datetime.LocalDate): ParsedTask`
- Produces: `Rhythms.daysSince(last: Long, now: Long, zone: kotlinx.datetime.TimeZone): Long`
- Produces: `internal fun hhmm(h: Int, m: Int): String` in `QuickAdd.kt` (zero-padded
  "HH:mm"; it replaces every `"%02d".format`, which common code lacks)
- Unchanged: `Links`, `Steam`, `LinkPreview`, `SteamApp` (JVM only), and every other
  public name and type.

- [ ] **Step 1: Configure the module.** `core/build.gradle.kts` uses the
  `kotlin-multiplatform` and `kotlin-serialization` plugins, with
  `jvm { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }` and
  `js { nodejs(); binaries.library() }` (browser and `@JsExport` come in stage 4).
  - `commonMain`: `api` serialization-json and kotlinx-datetime.
  - `commonTest`: `kotlin("test")`.
  - `jsTest`: `npm("@js-joda/timezone", <checked version>)`, which the JS tests need for
    `Europe/Warsaw`.
  - Drop the old `java {}` block and the `tasks.test` block.
- [ ] **Step 2: Move the files** as listed (`git mv`, to keep history).
- [ ] **Step 3: Port to common code.**
  - `java.time` becomes `kotlinx.datetime`: `plus(n, DateTimeUnit.DAY/WEEK/MONTH/YEAR)`,
    `LocalDate(y, m, d)`, `<` for `isBefore`.
  - "Next weekday" becomes the first of `today + 1..7` days whose `dayOfWeek` matches.
  - `daysSince` becomes `Instant.fromEpochMilliseconds(x).toLocalDateTime(zone).date`
    plus `daysUntil`.
  - Every `"%02d".format` becomes `hhmm` or `padStart(2, '0')`, including `Pl.money`.
  - If `Regex.matchAt` does not compile for JS, use `find(text, i)?.takeIf { it.range.first == i }`.
- [ ] **Step 4: Port the tests.** In `CoreTest`, replace `java.time.ZonedDateTime.of(...)` with
  `LocalDateTime(...).toInstant(TimeZone.of("Europe/Warsaw")).toEpochMilliseconds()`
  and `LocalDate.of` with `LocalDate(...)`. Assertions stay exactly as they are.
- [ ] **Step 5: Run the core tests on both platforms.**
  Run: `./gradlew :core:allTests`
  Expected: BUILD SUCCESSFUL. JVM and JS each report the same count of core tests as
  before (20), plus the JVM-only Links tests.
- [ ] **Step 6: Update the callers.**
  - Android: `today.toKotlinLocalDate()` and `zone.toKotlinTimeZone()`, from
    `kotlinx.datetime`'s JVM converters.
  - Server: `kotlinx.datetime.LocalDate.parse` for the query parameter, and
    `java.time.LocalDate.now().toKotlinLocalDate()` as the default.
- [ ] **Step 7: Build everything that consumes core.**
  - Run: `./gradlew test :android:assembleDebug`
    Expected: BUILD SUCCESSFUL; server tests 9/9 pass.
  - Run: `TEND_SKIP_ANDROID=1 ./gradlew --no-daemon :server:installDist`
    Expected: BUILD SUCCESSFUL, and no Node.js download in the output, so the Docker
    build is unaffected. If Docker is available, also run
    `docker build -f server/Dockerfile .`.
- [ ] **Step 8: Commit.** Message: `build(core): make core multiplatform for JVM and JS`.

### Task 2: Task model additions, palette and synced preferences

**Files:**
- Modify: `core/src/commonMain/kotlin/tend/core/Model.kt`
- Create: `core/src/commonMain/kotlin/tend/core/Palette.kt`
- Create: `core/src/commonTest/kotlin/tend/core/ModelTest.kt`
- Modify: `android/.../data/Repo.kt` (export loop: add `Kind.PREFS`)

**Interfaces:**
- Produces, in `Model.kt`:
  - the `Task` fields from spec §6, exactly as named and defaulted there: `color`,
    `icon`, `checklist`, `alerts`, `alertSound`, `energy`, `repeat`, `seriesId`,
    `occurrenceDate`;
  - `@Serializable data class Check(val id: String, val title: String, val done: Boolean = false)`
  - `@Serializable enum class Anchor { START, END }`
  - `@Serializable data class Alert(val anchor: Anchor, val offsetMin: Int)`
  - `@Serializable enum class Freq { DAILY, WEEKLY, MONTHLY }`
  - `@Serializable data class Repeat(val freq: Freq, val every: Int = 1, val weekdays: List<Int> = emptyList(), val until: String? = null, val afterDone: Boolean = false)`
  - `@Serializable enum class Layout { FULL, SIMPLE, MINIMAL }`
  - `@Serializable data class AppPrefs(...)`. Its fields, all defaulted:
    - `accent: String = "night"`
    - `layout: Layout = Layout.FULL`
    - `defaultAlerts: List<Alert> = listOf(Alert(Anchor.START, 0), Alert(Anchor.END, 0))`
    - `firstDayOfWeek: Int = 1`
    - `energyOn: Boolean = false`
    - `energyLimit: Int = 10`
    - `replanAt: String? = null`
    - `morningPlanningAt: String? = null`
    - `gapHints: Boolean = true`
  - `Kind.PREFS = "prefs"` and `const val PREFS_ID = "prefs"`. The class is named
    `AppPrefs` because Android already has a device-local `Prefs`.
- Produces, in `Palette.kt`:
  - `object Palette`, with:
    - `val keys: List<String>` = `coral, orange, yellow, leaf, night, forest, red, deepblue`
    - `val argb: Map<String, Long>`, the spec's hex values as `0xFF……`
    - `const val DEFAULT = "night"`
    - `val labels: Map<String, String>`, the Polish names: Koral, Pomarańcz, Żółty, Liść,
      Noc, Las, Czerwony, Głęboki niebieski
  - `fun Palette.key(name: String?): String?`. A palette key passes through, a legacy
    hue maps through the table below, and null or unknown gives null.
  - `fun colorKeyOf(task: Task, project: Project?, accent: String): String`. It returns
    `Palette.key(task.color) ?: Palette.key(project?.hue) ?: accent`.
- Legacy hue table (designer's call, nearest by eye):

  | Old hue | New colour |
  | --- | --- |
  | coral | coral |
  | peach | orange |
  | marigold | yellow |
  | lime | leaf |
  | mint | leaf |
  | teal | forest |
  | sky | night |
  | periwinkle | night |
  | lilac | deepblue |
  | rose | coral |
  | sand | yellow |
  | slate | night |

- [ ] **Step 1: Write the failing tests** in `ModelTest`:
  - `legacyRecordsRoundTrip`: a 0.2-style task JSON string with only the old fields
    decodes, then re-encodes equal to the input; the same holds for a project with
    `"hue":"mint"`.
  - `newFieldsRoundTrip`: a Task with
    `repeat = Repeat(Freq.WEEKLY, 2, listOf(1, 3))`, one `Check`, and
    `alerts = listOf(Alert(Anchor.START, -5))` survives an encode and decode.
  - `defaultsAreNotEncoded`: `encodeData(Task(title = "x", createdAt = 1))` has exactly
    the keys `title` and `createdAt`.
  - `legacyHueMapsToPalette`: every row of the table above, plus
    `Palette.key("night") == "night"`, `Palette.key("bogus") == null` and
    `Palette.key(null) == null`.
  - `colorFallsBackToProjectThenAccent`: the task colour wins; with none, the project's
    `"teal"` gives `"forest"`; with neither, the result is the accent argument.
  - `appPrefsDefaults`: `AppPrefs()` encodes to `{}`, and decoding `{}` gives
    `AppPrefs()`.
- [ ] **Step 2: Run them to see them fail.** Run: `./gradlew :core:jvmTest`.
  Expected: FAIL, because the new types are not defined.
- [ ] **Step 3: Implement** the types and `Palette` as listed under Interfaces.
- [ ] **Step 4: Run them to see them pass.** Run: `./gradlew :core:allTests`.
  Expected: PASS on JVM and JS.
- [ ] **Step 5: Add `Kind.PREFS` to the export loop** in `Repo.export`.
- [ ] **Step 6: Commit.** Message:
  `feat(core): add colours, icons, checklist, alerts, energy and repeat to tasks`.

### Task 3: Recurrence engine

**Files:**
- Create: `core/src/commonMain/kotlin/tend/core/Recurrence.kt`
- Create: `core/src/commonTest/kotlin/tend/core/RecurrenceTest.kt`

**Interfaces:**
- Consumes: `Task`, `Repeat`, `Freq` (Task 2).
- Produces:
  - `fun occurrenceId(seriesId: String, date: LocalDate): String` gives `"$seriesId@$date"`.
  - `fun parseOccurrenceId(id: String): Pair<String, LocalDate>?` returns null for ids
    without `@` or with a bad date.
  - `enum class Scope { THIS, FUTURE, ALL }`
  - `sealed interface Change { data class Put(val id: String, val task: Task) : Change; data class Delete(val id: String) : Change }`.
    `Delete` means "write a tombstone", even for an id never stored.
  - `data class Stored(val id: String, val task: Task?)` is a stored occurrence record of
    this series; `task == null` is a tombstone.
  - `object Recurrence`, with these functions:
    - `dates(repeat: Repeat, start: LocalDate, from: LocalDate, to: LocalDate): List<LocalDate>`
      gives the series dates in `[from, to]`, ascending.
    - `virtual(seriesId: String, series: Task, stored: List<Stored>, from: LocalDate, to: LocalDate): List<Pair<String, Task>>`
      gives the occurrences that have no stored record, as `(occurrenceId, task)`.
    - `complete(seriesId: String, series: Task, date: LocalDate, occurrence: Task, at: Long, completedOn: LocalDate): List<Change>`, where `occurrence` is the task as shown, virtual or stored
    - `edit(scope: Scope, seriesId: String, series: Task, date: LocalDate, before: Task, after: Task, stored: List<Stored>, newSeriesId: String): List<Change>`
    - `delete(scope: Scope, seriesId: String, series: Task, date: LocalDate, stored: List<Stored>): List<Change>`

**Rules the tests pin** (from spec §6, plus the builder's calls marked *call*):
- `dates`:
  - DAILY: start + k·every days.
  - WEEKLY: on `weekdays` (empty means start's weekday), in weeks whose distance from
    start's ISO week (Monday-based) is a multiple of `every`, never before start.
  - MONTHLY: start's day in months start + k·every; the 29th–31st fall back to the
    month's last day. Yearly is monthly every 12.
  - `until` is the last date, inclusive.
- Wall-clock times are copied unchanged. The DST-gap rule belongs to alert scheduling
  (stage 3), where a date and time become an instant.
- The template task (`repeat != null`) is never shown directly. Its start date is the
  first virtual occurrence.
- `virtual` copies are `series.copy(repeat = null, seriesId = seriesId, occurrenceDate = d, plannedDate = d, completedAt = null)`.
  Dates whose occurrence id appears in `stored` (tombstone, moved or done) are skipped.
  - With `afterDone`, `virtual` yields only `series.plannedDate` (when in range and not
    stored).
- `complete` puts the occurrence with `completedAt = at`.
  - With `afterDone` it also puts the template with
    `plannedDate = completedOn + every × freq unit`; weekdays are ignored.
- `edit` copies only the fields that changed between `before` and `after`. Compare the
  two tasks' JSON objects, ignoring the keys `plannedDate`, `repeat`, `seriesId`,
  `occurrenceDate`, `completedAt` and `createdAt`; a key missing in `after` is removed
  from the target (*call*: this keeps new fields working without a field list).
  - THIS: put `occurrenceId(seriesId, date)` with `after` as an occurrence.
  - FUTURE, when `date` > start:
    - put the template with `until = date − 1 day`;
    - put `newSeriesId` as a template starting at `after.plannedDate` (so moving Friday to
      Saturday "from now on" works), else at `date`, with
      `repeat = after.repeat ?: series.repeat`;
    - move each stored, not-deleted occurrence dated `>= date` (by `occurrenceDate`) to
      the new series: delete the old id, then put `occurrenceId(newSeriesId, d)`.
      Unfinished ones get the changed fields; completed ones keep theirs (*call*: this
      avoids a duplicate next to the new series). Tombstones from the split on are re-written under the new
      series' ids.
  - FUTURE, when `date` <= start: behaves as ALL.
  - ALL:
    - put the template with the changed fields;
    - if `plannedDate` changed, shift the template start by the same number of days
      (*call*);
    - apply the changed fields to each stored occurrence that is not completed and not a
      tombstone (a moved one takes a new time this way).
- `delete`:
  - THIS: `Delete(occurrenceId)`.
  - FUTURE (`date` > start): set `until = date − 1` and tombstone the stored unfinished
    occurrences dated `>= date`.
  - ALL (or FUTURE on start): tombstone the template and every stored unfinished
    occurrence; completed ones stay.

- [ ] **Step 1: Write the failing tests** in `RecurrenceTest`. Every date is a literal, and
  each test asserts the exact returned list or changes:
  - `dailyEveryTwo`: start 2026-12-01, every 2, range 12-01..12-09, gives 01, 03, 05, 07, 09.
  - `weeklyOnWeekdays`: start Tue 2026-12-01, weekdays [1, 3], range to 12-14, gives
    12-02, 12-07, 12-09, 12-14. Monday 11-30 is before start.
  - `weeklyEmptyWeekdaysUsesStartDay`
  - `everyTwoWeeksAcrossYearEnd`: start Mon 2026-12-21, every 2, gives 2026-12-21,
    2027-01-04, 2027-01-18. 2026 has 53 ISO weeks, and the count must not jump.
  - `monthlyOn31stFallsBack`: start 2028-01-31, gives 01-31, 02-29 (leap year), 03-31,
    04-30.
  - `yearlyIsMonthlyEvery12`: start 2028-02-29, every 12 months, gives 2029-02-28.
  - `untilIsInclusive`: daily until 12-05 gives …, 12-05 and nothing after; an `until`
    that falls between weekly dates also stops correctly.
  - `virtualSkipsStoredAndTombstones`: a tombstone at 12-03 and a moved occurrence at
    12-05 (its plannedDate is 12-06) are both absent from `virtual`.
  - `occurrenceIdsAreDeterministic`: completing the same date twice gives equal `Put`
    ids; `parseOccurrenceId` round-trips and rejects `"abc"` and `"a@2026-13-01"`.
  - `afterDoneMovesStart`: a weekly `afterDone` series, completed on 12-10 for date
    12-07, puts the template with plannedDate 12-17; `virtual` then yields only 12-17.
  - `editThisWritesOccurrence`
  - `editFutureSplitsSeries`: the old template gets until = date − 1; the new template
    starts at date; a stored unfinished occurrence after date is deleted and re-put
    under the new id with the new title; a completed one keeps its title under the new
    id.
  - `editFutureOnStartActsAsAll`
  - `editAllAppliesChangedFieldsOnly`: changing the title and plannedTime updates the
    unfinished stored occurrences' title and time but not their own changed notes, and
    leaves completed ones untouched.
  - `editAllRemovesClearedField`: an icon set before and cleared after is removed from
    the occurrences.
  - `deleteThisTombstones`
  - `deleteFutureSetsUntil`
  - `deleteAllKeepsCompleted`
- [ ] **Step 2: Run them to see them fail.**
  Run: `./gradlew :core:jvmTest --tests 'tend.core.RecurrenceTest'`.
  Expected: FAIL, because `Recurrence` is not defined.
- [ ] **Step 3: Implement `Recurrence.kt`** to the rules above. Cap each `dates` call at
  1 000 results, so a range of years cannot hang a client.
- [ ] **Step 4: Run them to see them pass.** Run: `./gradlew :core:allTests`.
  Expected: PASS on JVM and JS.
- [ ] **Step 5: Commit.** Message: `feat(core): add recurrence with this, future and all edits`.

### Task 4: Quick-add durations and the bare hour after a day

**Files:**
- Modify: `core/src/commonMain/kotlin/tend/core/QuickAdd.kt`
- Modify: `core/src/commonTest/kotlin/tend/core/CoreTest.kt` (or a new `QuickAddTest.kt`)
- Modify: `android/.../ui/Capture.kt:75-82` (the `tokenColor` `when` needs the new kind)

**Interfaces:**
- Produces: `TokenKind.DURATION`, plus `ParsedTask.durationMin: Int? = null`.
- Duration syntax:
  - `N min`, `N minut`, `N minuty`, `Nmin`;
  - `N h`, `N godz`, `N godzina`, `N godziny`, `N godzin`, `Nh`;
  - decimals with `,5` or `.5` on hours ("1,5 h" is 90);
  - `NhM` and `N h M min` ("1h30" and "1 h 30 min" are both 90).
- Durations are accepted between 1 and 720 minutes; anything else stays in the title.
- The duration label is the canonical text: "45 min", "1 h 30 min".
- Bare hour: an integer 0–23 directly after a recognised date token counts as
  `HH:00` only when the end of the text or a duration token follows it.

- [ ] **Step 1: Write the failing tests:**
  - `durations`: "trening 45 min" gives 45 and the title "trening"; "1,5 h" gives 90;
    "1h30" gives 90; "2 godziny" gives 120.
  - `structuredExample`: "trening jutro 18 45 min" with today 2026-12-19 gives
    plannedDate 2026-12-20, plannedTime "18:00", durationMin 45 and the title
    "trening".
  - `bareNumbersStayInTitle`: "kupić 3 jabłka jutro" keeps "kupić 3 jabłka" with no
    time. "jutro 3 jabłka" keeps "3 jabłka" with no time. "spotkanie o 3 sprawach" has
    no time and no date.
  - `durationOutOfRangeStaysInTitle`: "999 min".
  - `durationDoesNotEatClockTime`: "jutro 18:00 30 min" gives 18:00 and 30.
- [ ] **Step 2: Run them to see them fail.** Run: `./gradlew :core:jvmTest`.
  Expected: the new tests FAIL.
- [ ] **Step 3: Implement.** Parse durations before times, so "1 h" cannot be read as an
  hour. Then extend `hourAfterDayRe` to accept the bare form under the rule above.
- [ ] **Step 4: Run the core tests on both platforms.** Run: `./gradlew :core:allTests`.
  Expected: PASS, including every earlier parser test unchanged.
- [ ] **Step 5: Handle the new kind on Android.** Add `TokenKind.DURATION -> Tok.accent`
  in `Capture.kt`. Until Task 6 lands, use any existing colour, then switch to the
  accent.
- [ ] **Step 6: Commit.** Message: `feat(core): parse task durations in Polish quick add`.

### Task 5: Icon catalogue and `guessIcon`

**Files:**
- Create: `scripts/icons/icons.tsv`, the hand-curated list. Columns: `name`,
  `category`, `keywords` (Polish, comma-separated, without diacritics). About 300 rows
  in the categories Dom, Jedzenie, Sport, Szkoła, Praca, Transport, Zdrowie, Ludzie,
  Rozrywka, Natura, Zakupy, Inne.
- Create: `scripts/build_icons.py`
- Create (generated, committed): `core/src/commonMain/kotlin/tend/core/IconData.kt`
- Create: `core/src/commonMain/kotlin/tend/core/Icons.kt`
- Create (generated, committed): `android/src/main/res/font/symbols.ttf`
- Create: `android/licenses/Apache-2.0-MaterialSymbols.txt` and
  `android/src/main/res/raw/apache_symbols.txt`
- Test: `core/src/commonTest/kotlin/tend/core/IconsTest.kt`

**Interfaces:**
- Produces:
  - `enum class IconCategory(val label: String)`, with the 12 categories above.
  - `data class IconDef(val name: String, val codepoint: Int, val category: IconCategory, val keywords: List<String>)`
  - `object IconCatalog`, with:
    - `val all: List<IconDef>`
    - `fun byName(name: String): IconDef?`
    - `fun search(query: String): List<IconDef>`, a diacritic-insensitive prefix match
      on keywords and the name
    - `fun guess(title: String): String?`
  - `fun String.foldPl(): String` lowercases and strips Polish diacritics
    (ą→a, ć→c, ę→e, ł→l, ń→n, ó→o, ś→s, ź→z, ż→z).
- `guess` rule: fold the title and split it into words. A keyword matches a word when
  the word starts with it (this catches inflections: "treningu" matches "trening").
  Keywords shorter than 4 letters must equal the word. The longest matching keyword
  wins, ties go to catalogue order, and no match gives null.
- `build_icons.py ROUNDED_TTF CODEPOINTS` takes the downloaded font and its
  `codepoints` file as arguments. It:
  - checks that every name in `icons.tsv` exists in the codepoints file, failing loudly
    otherwise;
  - writes `IconData.kt`;
  - pins the variable font to FILL=1, GRAD=0, opsz=24, wght=500 with
    `fontTools.varLib.instancer`;
  - subsets the font to the catalogue's codepoints with `fontTools.subset`, keeping no
    layout features, and writes it to `android/src/main/res/font/symbols.ttf`.
- The fonts live in the scratchpad and are never committed raw. Ask the owner before
  downloading them: Material Symbols Rounded from `github.com/google/material-design-icons`
  (`variablefont/`), roughly 10 MB.

- [ ] **Step 1: Write the failing tests:**
  - `guessCommonTitles`:
    - "Trening siłowy" gives `fitness_center`;
    - "Zakupy w Biedronce" gives `shopping_cart`;
    - "Pranie" gives `local_laundry_service`;
    - "nauka do sprawdzianu" gives `school`;
    - "Obiad" gives `restaurant`;
    - "pograć w gry" gives `sports_esports`;
    - "Dentysta" gives `dentistry`;
    - "xyzzy" gives null.
  - `searchIgnoresDiacritics`: "silownia" and "siłownia" give the same first result.
  - `catalogueIsConsistent`: names are unique, every codepoint is greater than 0, and
    every category has at least 10 icons.
- [ ] **Step 2: Write `icons.tsv`** so that every test title has a keyword, then
  **write `build_icons.py`**. Run it in a scratchpad virtualenv with fontTools.
  Expected: it prints the icon count, and `symbols.ttf` is under 150 KB.
- [ ] **Step 3: Implement `Icons.kt`** on top of the generated `IconData.kt`.
- [ ] **Step 4: Run the tests.** Run: `./gradlew :core:allTests`.
  Expected: PASS on JVM and JS.
- [ ] **Step 5: Commit.** Message:
  `feat(core): add a curated Material Symbols catalogue with Polish keywords`.

### Task 6: Android design system

**Files:**
- Create: `android/.../ui/Tokens.kt`
- Create: `android/.../ui/Glyph.kt`
- Create: `android/.../ui/Motion.kt`
- Modify: `android/.../ui/Theme.kt`. `Ink` becomes a bridge; Typography switches to
  Inter; `Hue` switches to the palette.
- Modify: `android/.../ui/Kit.kt`. Change `Haptics`, `reducedMotion()`, `BigButton`,
  `RoundIcon`, `Group`, `TendSheet` and `HuePicker`.
- Modify: `android/.../ui/SettingsScreen.kt:150-160` (the licence rows)
- Add: `android/src/main/res/font/inter.ttf` (InterVariable),
  `android/licenses/OFL-Inter.txt`, `android/src/main/res/raw/ofl_inter.txt`
- Delete: `bricolage.ttf`, `figtree.ttf`, their two OFL texts in `android/licenses/`,
  and their two raw copies

**Interfaces:**
- Consumes: `Palette`, `IconCatalog` (Tasks 2 and 5).
- Produces:
  - `object Tok`, with:
    - `bgTop`, `sheet`, `card`, `divider`, `control`, `pillIdle`, `onAccent`, `text`,
      `text2`, `text3`, `danger` (Global Constraints values);
    - `var accent: Color`, backed by `mutableStateOf`, default night;
    - `fun palette(key: String): Color`;
    - `fun Color.headerShade(): Color`, which darkens by 15 % (lightness × 0.85).
  - `@Composable fun Glyph(name: String, modifier: Modifier = Modifier, size: Dp = 24.dp, tint: Color = LocalContentColor.current, contentDescription: String? = null)`.
    It draws the codepoint from `R.font.symbols`; an unknown name draws `circle`.
  - `object Motion`, with:
    - `fun <T> sheet(): SpringSpec<T>`: damping 0.82, stiffness 380, about 300 ms with a
      slight overshoot;
    - `fun <T> indicator(): SpringSpec<T>`: damping 0.72, stiffness MediumLow;
    - `fun <T> press(): SpringSpec<T>`: damping 0.6, stiffness 900;
    - `val fadeMs = 150`.
    These are starting values, tuned on the device.
  - `Haptics` gains:
    - `tick()`: PRIMITIVE_TICK at 0.5 scale;
    - `strongTick()`: TICK at 1.0;
    - `click()`: CLICK;
    - `lowTick()`: LOW_TICK;
    - `complete()`: QUICK_RISE, then CLICK;
    - `thud()`: THUD;
    - `gestureStart()`: `HapticFeedbackType.LongPress`;
    - `threshold()`: CLICK.

    Each uses `VibrationEffect.startComposition()` when
    `vibrator.areAllPrimitivesSupported(...)`, and falls back to `performHapticFeedback`.
    The existing names stay as aliases, so callers don't change: `confirm` → `complete`,
    `press` → `click`, `long` → `gestureStart`.
  - `reducedMotion()` is true when the app setting is on or the system animator
    duration scale is 0.
- How `Ink` maps onto the tokens:

  | `Ink` name | Token |
  | --- | --- |
  | night | sheet |
  | surface1 | card |
  | surface2 | control |
  | surface3 | pillIdle |
  | line | divider |
  | text | text |
  | muted | text2 |
  | faint | text3 |
  | marigold | accent |
  | onMarigold | onAccent |
  | danger | danger |

  Each is a getter, so the accent stays live. Add the comment `bridge for screens not
  rebuilt yet; removed in stage 2`. `Hue.all` becomes the 8 palette hues (name = key),
  `Hue.of` goes through `Palette.key`, and `Hue.auto` picks from the 8.
- Type, using Inter with `fontFeatureSettings = "tnum"` on every style:

  | M3 slot | Size and weight | Used for |
  | --- | --- | --- |
  | headlineLarge | 30 bold | header date |
  | titleLarge | 22 bold | section titles |
  | titleMedium | 17 semibold | task title |
  | bodyLarge | 16 | settings rows |
  | bodyMedium | 14 | gap hint |
  | bodySmall | 13 | time range |
  | labelSmall | 11 | hour labels |

  The other slots scale between these.
- Shapes: medium is 22 dp (cards), large is 28 dp (sheets). `BigButton` becomes 56 dp,
  a full-width accent capsule. `RoundIcon` becomes 44 dp on `control`. `TendSheet` uses
  `sheet` with 28 dp top corners and 8 dp side margins.

- [ ] **Step 1: Add the fonts.**
  - Download InterVariable.ttf from `github.com/rsms/inter` releases (about 0.9 MB),
    after the owner's OK.
  - Place it, and add its licence files; delete the Bricolage and Figtree files.
  - Update the licence rows in Settings: Inter (OFL) and Material Symbols (Apache 2.0).
- [ ] **Step 2: Implement** `Tokens.kt`, `Glyph.kt`, `Motion.kt`, and the `Theme.kt` and
  `Kit.kt` changes, all as listed above.
- [ ] **Step 3: Build.**
  Run: `./gradlew :android:assembleDebug`
  Expected: BUILD SUCCESSFUL, and no remaining reference to `R.font.bricolage` or
  `R.font.figtree`.
- [ ] **Step 4: Check on the device**, with the owner's OK and only while they are not
  using the phone.
  - Install the dev build (`.dev`, synthetic data).
  - Screenshot Plan, Inbox, Rytmy and Settings with `adb exec-out screencap`.
  - Compare them side by side with the matching recording frames (local only). Check
    the background, card, divider and accent colours. Haptics are felt by hand.
- [ ] **Step 5: Commit.** Message: `feat(android): add the dark Structured design system`.

### Task 7: Navigation shell

**Files:**
- Modify: `android/.../ui/Shell.kt`. Change the `Tab` enum, the `Capsule`, the
  `CaptureButton`, and the tab content.
- Create: `android/.../ui/MoreScreen.kt`
- Modify: `android/.../ui/Common.kt`. Add the routes `Route.Wishes`, `Route.Games` and
  `Route.Projects`; `Route.Settings` is removed, because Settings is now a tab.
- Modify: `android/.../ui/TasksScreen.kt`. `TasksScreen` gets a fixed
  `view: TaskView`; `Segments` and `HeaderActions` are removed.
- Modify: `android/.../ui/SettingsScreen.kt`. Show it as a tab; the start-tab sheet
  lists the new tabs.

**Interfaces:**
- Produces: `enum class Tab(val label: String, val glyph: String)`, with:

  | Tab | Label | Glyph |
  | --- | --- | --- |
  | INBOX | Inbox | `inbox` |
  | PLAN | Plan | `calendar_today` |
  | RHYTHMS | Rytmy | `autorenew` |
  | MORE | Więcej | `more_horiz` |
  | SETTINGS | Ustawienia | `settings` |

  - `companion fun fromStored(name: String?): Tab` maps `"TASKS"` to PLAN, `"WISH"` and
    `"GAMES"` to MORE, a current name to itself, and anything else to PLAN.
- Więcej rows, each a `Group` row with a coloured glyph tile:

  | Row | Opens |
  | --- | --- |
  | Zakupy | `WishScreen` |
  | Gry | `GamesScreen` |
  | Wgląd | `StatsScreen` |
  | Projekty | `TasksScreen(TaskView.PROJECTS)`, until stage 2 moves projects into Inbox chips |

- Capsule:
  - 62 dp high, with haze glass as today;
  - icons over labels;
  - the active item sits on a darker inner capsule, with its glyph and label in the
    accent;
  - the indicator moves with `Motion.indicator()`, and `haptics.tick()` fires on
    change.
- The plus button is a 62 dp accent circle with a white `add` glyph. It opens today's
  `CaptureOverlay`, which is replaced in stage 2.
- The status-bar strip uses `Tok.bgTop`.
- Tapping a tab clears the route stack. Back from a Więcej sub-route returns to Więcej.
- Not in stage 1:
  - long-press Plan for week view;
  - dragging onto Inbox or onto + (stage 2).

- [ ] **Step 1: Implement** `Tab` and `fromStored` (used where `startTab` is read in
  `Shell` and `SettingsScreen`), then the Capsule, the plus button, `MoreScreen` and the
  route changes.
- [ ] **Step 2: Build.**
  Run: `./gradlew :android:assembleDebug`
  Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Check on the device** with the dev build:
  - all 5 tabs and every Więcej row open;
  - Back behaves as described above;
  - a stored `startTab = "TASKS"` opens Plan. Set it with `adb shell` on the dev build's
    shared prefs, or by installing over a 0.2 dev build.
  - TalkBack reads each tab's label.
- [ ] **Step 4: Commit.** Message:
  `feat(android): switch to the Inbox, Plan, Rytmy, Więcej, Ustawienia navigation`.

### Task 8: Synced app colour

**Files:**
- Modify: `android/.../data/Repo.kt`. Add a `prefs` StateFlow and `savePrefs`.
- Modify: `android/.../MainActivity.kt` (or `Tend.kt`). Collect the prefs and set
  `Tok.accent`.
- Modify: `android/.../ui/SettingsScreen.kt`. Add a "Wygląd" group with a "Kolor
  aplikacji" row and the 8 swatches.

**Interfaces:**
- Consumes: `AppPrefs`, `Kind.PREFS`, `PREFS_ID` (Task 2), `Tok.accent`,
  `Tok.palette` (Task 6).
- Produces:
  - `val prefs: StateFlow<AppPrefs>`, the decoded `prefs` record, or `AppPrefs()` when
    there is none or it can't be decoded;
  - `suspend fun savePrefs(p: AppPrefs)`, which puts the record with
    `Kind.PREFS, PREFS_ID`.
- Choosing a swatch:
  - recolours the accent live, everywhere, with no restart;
  - fires `haptics.tick()`;
  - never changes any task's own colour.

- [ ] **Step 1: Implement** the Repo flow, the activity collector and the Settings row.
- [ ] **Step 2: Build.**
  Run: `./gradlew test :android:assembleDebug`
  Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Check on the device and the server.**
  - Choose leaf on the dev build: the capsule, the buttons and the plus button turn
    green at once.
  - Restart the app: it is still leaf.
  - With the dev build pointed at a local `./gradlew :server:run` server, sync. Then
    check that `/api/sync/pull` returns a `prefs` record whose data is
    `{"accent":"leaf"}`.
- [ ] **Step 4: Commit.** Message: `feat(android): let the app colour be chosen and synced`.

### Task 9: Stage 1 release and review

**Files:**
- Modify: `android/build.gradle.kts` (`versionName` "0.3")
- Modify: `ROADMAP.md` (the S1 row, with honest evidence), `docs/handoff.md`
- Homelab docs only if publishing changes anything there (HOMELAB_04, HOMELAB_09)

- [ ] **Step 1: Run the full check.**
  Run: `./gradlew test :android:assembleRelease && python3 scripts/check_docs.py`
  Expected: BUILD SUCCESSFUL and the docs check passes.
- [ ] **Step 2: Publish.**
  - Read HOMELAB_11_Conventions, section "Android apps", first.
  - Run `android/publish.sh` and confirm the new versionCode in the F-Droid index.
  - The owner taps the update on the phone.
- [ ] **Step 3: Review with the owner on the Pixel.**
  - Go through the shell, colours, type and motion against the recording (stage 1 exit,
    spec §5).
  - Write down each difference they point out, and fix what is in stage 1's scope.
- [ ] **Step 4: Update the roadmap.**
  - Mark S1 done only after Step 3, with what was checked and what was not.
  - List what stage 2 inherits: old screens still in use, the completion sound, and
    the emoji-to-icon fallback in pills.
- [ ] **Step 5: Commit and push.** Message: `docs(roadmap): record stage 1 evidence`.

## Left to stage 2 on purpose

These core functions are deferred because the timeline they serve is built in
stage 2, where they can be tuned on the device: `dayLayout`, gap hints, `shiftRest` and
`energyOf`. Stage 2 also owns:
- the recurrence UI, and Repo's merging of virtual and stored occurrences;
- the completion sound;
- showing an emoji in a pill when a task has no icon.
