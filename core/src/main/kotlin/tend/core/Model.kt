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
}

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
)

@Serializable
data class Project(val name: String, val order: Int = 0, val archived: Boolean = false)

@Serializable
data class Rhythm(
    val name: String,
    val createdAt: Long,
    val reminderDays: Int? = null,
    val archived: Boolean = false,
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
)

/** The event a linked task logs; deterministic so two devices completing it make one event. */
fun linkedEventId(taskId: String): String = "task-$taskId"

inline fun <reified T> encodeData(value: T): JsonObject = TendJson.encodeToJsonElement(value).jsonObject

inline fun <reified T> decodeData(data: JsonObject): T = TendJson.decodeFromJsonElement(data)
