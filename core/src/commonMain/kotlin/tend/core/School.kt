package tend.core

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class LessonChange { SUBSTITUTION, CANCELLED }

/** Times are "HH:mm"; [test] is the announced quiz or test, e.g. "Kartkówka: ułamki". */
@Serializable
data class Lesson(
    val start: String,
    val end: String,
    val subject: String,
    val room: String? = null,
    val change: LessonChange? = null,
    val test: String? = null,
)

@Serializable
data class SchoolDay(val date: String, val lessons: List<Lesson>)

/** An announced test; [kind] as the school names it ("sprawdzian", "kartkówka"). */
@Serializable
data class Exam(val date: String, val kind: String, val subject: String, val topic: String = "", val time: String? = null)

/**
 * What the outside world knows about the owner's days, read by the server and cached by clients:
 * school from the e-diary and wake-ups from Daybreak. Never stored as synced records.
 */
@Serializable
data class DayFeed(
    /** "ok", "stale", "error" or "unconfigured", as for the balance. */
    val status: String,
    val fetchedAt: Long? = null,
    val school: List<SchoolDay> = emptyList(),
    val exams: List<Exam> = emptyList(),
    /** Date to "HH:mm". */
    val wakes: Map<String, String> = emptyMap(),
) {
    fun day(date: LocalDate): SchoolDay? = date.toString().let { d -> school.firstOrNull { it.date == d } }
}

/** The school day as one block on the line. It is computed, so a free day simply has none. */
object School {
    private const val PREFIX = "school@"

    fun isBlock(taskId: String) = taskId.startsWith(PREFIX)
    fun id(date: String) = PREFIX + date

    /** Lessons that take place, in order; null when there is nothing to go to. */
    fun held(day: SchoolDay): List<Lesson> = day.lessons.filter { it.change != LessonChange.CANCELLED }.sortedBy { it.start }

    fun block(day: SchoolDay): Pair<String, Task>? {
        val held = held(day).ifEmpty { return null }
        val start = minutes(held.first().start)
        return id(day.date) to Task(
            title = "Szkoła", createdAt = 0, plannedDate = day.date, plannedTime = held.first().start,
            durationMin = held.maxOf { minutes(it.end) } - start, icon = "school", color = "deepblue",
            alerts = emptyList(), // the bell rings anyway
        )
    }

    /** The lesson at [minute] of the day, or during a break the one that comes next. */
    fun at(day: SchoolDay, minute: Int): Lesson? = held(day).firstOrNull { minutes(it.end) > minute }?.takeIf { minute >= minutes(held(day).first().start) }

    /** "Fizyka, sala 118"; a room that is not a number says enough by itself. */
    fun label(l: Lesson): String = l.subject + (l.room?.takeIf { it.isNotBlank() }?.let { ", " + room(it) } ?: "")

    fun room(name: String): String = if (name.first().isDigit()) "sala $name" else name

    /** First to last lesson that takes place, e.g. "08:55–13:30". */
    fun hours(day: SchoolDay): String? = held(day).takeIf { it.isNotEmpty() }?.let { h -> "${h.first().start}–${h.maxOf { it.end }}" }

    /** A "Szkoła" made by hand, a series or one day of it. Once it is over there is nothing left to move. */
    fun isManual(t: Task): Boolean = Regex("^(szkoła|szkola|w szkole|lekcje)$").matches(t.title.trim().lowercase())

    fun minutes(hhmm: String): Int = hhmm.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
}
