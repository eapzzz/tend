package tend.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

// shortcut: unknown keys are dropped when an older client re-encodes a record; add a
// pass-through of unknown fields if clients ever run different model versions for long.
val TendJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    explicitNulls = false
}

object Kind {
    const val TASK = "task"
    const val PROJECT = "project"
    const val RHYTHM = "rhythm"
    const val RHYTHM_EVENT = "rhythm_event"
    const val WISH = "wish"
    const val GAME = "game"
    const val PREFS = "prefs"
}

/** The single synced preferences record. */
const val PREFS_ID = "prefs"

/** Dates are ISO local dates ("2026-12-08"), times are "HH:mm", instants are epoch ms. */
@Serializable
data class Task(
    val title: String,
    val notes: String = "",
    val projectId: String? = null,
    val parentId: String? = null,
    val priority: Int = 4,
    val plannedDate: String? = null,
    val plannedTime: String? = null,
    val deadline: String? = null,
    val reminderAt: Long? = null,
    val completedAt: Long? = null,
    val createdAt: Long,
    val tags: List<String> = emptyList(),
    val rhythmId: String? = null,
    /** Optional symbol; without one the row shows its project's. */
    val emoji: String? = null,
    /** Length. With a plannedTime null or 0 is a moment, drawn as a small circle; without one it is an estimate. */
    val durationMin: Int? = null,
    /** Palette key (see [Palette]); null uses the project's colour, else the app colour. */
    val color: String? = null,
    /** Material Symbols name, e.g. "fitness_center"; see [IconCatalog]. */
    val icon: String? = null,
    /** Subtasks synced inside the task; parentId children stay for long-term plans. */
    val checklist: List<Check> = emptyList(),
    /** Null means the default alerts from [AppPrefs]. */
    val alerts: List<Alert>? = null,
    val alertSound: String? = null,
    /** -1 relaxing, 0 neutral, 1..3 consuming. */
    val energy: Int? = null,
    /** Set only on a series' template task; plannedDate is the series start. */
    val repeat: Repeat? = null,
    /** Set on a stored occurrence: the template's id. */
    val seriesId: String? = null,
    /** The series date this occurrence stands for, even if it was moved. */
    val occurrenceDate: String? = null,
    /** A place inside Tend this task leads to, e.g. "mini/cash/itcard:RNET0001". */
    val link: String? = null,
)

@Serializable
data class Check(val id: String, val title: String, val done: Boolean = false)

@Serializable
enum class Anchor { START, END }

/** [offsetMin] is relative to the anchor; negative means before. */
@Serializable
data class Alert(val anchor: Anchor, val offsetMin: Int)

@Serializable
enum class Freq { DAILY, WEEKLY, MONTHLY }

@Serializable
data class Repeat(
    val freq: Freq,
    val every: Int = 1,
    /** ISO 1 (Monday) .. 7, WEEKLY only; empty means the start's weekday. */
    val weekdays: List<Int> = emptyList(),
    /** Last date, inclusive. */
    val until: String? = null,
    /** The next date counts from completion; only one occurrence is open at a time. */
    val afterDone: Boolean = false,
)

@Serializable
enum class Layout { FULL, SIMPLE, MINIMAL }

/** Preferences shared by every device (kind [Kind.PREFS], id [PREFS_ID]); haptics, sounds and the server stay per device. */
@Serializable
data class AppPrefs(
    /** Palette key of the app colour. */
    val accent: String = Palette.DEFAULT,
    val layout: Layout = Layout.FULL,
    val defaultAlerts: List<Alert> = listOf(Alert(Anchor.START, 0), Alert(Anchor.END, 0)),
    val firstDayOfWeek: Int = 1,
    val energyOn: Boolean = false,
    val energyLimit: Int = 10,
    /** A note at the wake-up: school hours, how many tasks, the most important one. */
    val morningNote: Boolean = false,
    /** A note an hour before bedtime: what is left and tomorrow's tests. */
    val eveningNote: Boolean = false,
    val gapHints: Boolean = true,
    /** Wake-up and bedtime that open and close each day of the plan. */
    val day: DayBounds = DayBounds(),
    /** Draw the school day from the e-diary as a block on the line (see [School]). */
    val school: Boolean = true,
)

@Serializable
data class Project(
    val name: String,
    val order: Int = 0,
    val archived: Boolean = false,
    /** Palette key, or a hue name from version 0.2 (e.g. "mint"); read through [Palette.key]. */
    val hue: String? = null,
    val emoji: String? = null,
)

@Serializable
data class Rhythm(
    val name: String,
    val createdAt: Long,
    val reminderDays: Int? = null,
    val archived: Boolean = false,
    val hue: String? = null,
    val emoji: String? = null,
    val note: String? = null,
)

@Serializable
data class RhythmEvent(
    val rhythmId: String,
    val at: Long,
    val note: String? = null,
    val sourceTaskId: String? = null,
)

@Serializable
data class Wish(
    val title: String,
    val createdAt: Long,
    val priceMinor: Long? = null,
    val currency: String = "PLN",
    val link: String? = null,
    val note: String? = null,
    val purchasedAt: Long? = null,
    val imageUrl: String? = null,
    val emoji: String? = null,
    val hue: String? = null,
)

@Serializable
enum class GameStatus { QUEUED, PLAYING, PAUSED, COMPLETED, DROPPED }

@Serializable
data class Game(
    val title: String,
    val createdAt: Long,
    val status: GameStatus = GameStatus.QUEUED,
    val steamAppId: Long? = null,
    val leftOff: String? = null,
    /** Cover for games outside Steam; Steam games derive theirs from the app id. */
    val coverUrl: String? = null,
    /** 1–5, set when finished. */
    val rating: Int? = null,
    val startedAt: Long? = null,
    val finishedAt: Long? = null,
    val platform: String? = null,
    val note: String? = null,
)

/** The event a linked task logs; deterministic so two devices completing it make one event. */
fun linkedEventId(taskId: String): String = "task-$taskId"

inline fun <reified T> encodeData(value: T): JsonObject = TendJson.encodeToJsonElement(value).jsonObject

inline fun <reified T> decodeData(data: JsonObject): T = TendJson.decodeFromJsonElement(data)
