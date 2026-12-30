package tend.core

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * The two optional notes of the day: one after waking up, one before bed. Each says only what
 * changes something, and stays silent (null) when there is nothing to say.
 */
object DayNotes {
    data class Note(val title: String, val text: String)

    fun morning(date: LocalDate, tasks: List<Task>, feed: DayFeed?): Note? {
        val today = open(tasks).filter { it.plannedDate == date.toString() || it.deadline == date.toString() }
        val school = feed?.day(date)?.let(School::hours)
        val first = today.minWithOrNull(TaskOrder.by(date))
        if (school == null && first == null) return null
        val lines = listOfNotNull(
            feed?.exams.orEmpty().filter { it.date == date.toString() }.takeIf { it.isNotEmpty() }?.joinToString(", ") { "${it.kind}: ${it.subject}" }?.cap(),
            changes(feed?.day(date)),
            first?.let { if (today.size == 1) "Jedna rzecz: ${it.title}" else "${things(today.size)}, najpierw: ${it.title}" },
        )
        return Note(if (school != null) "Dziś szkoła $school" else "Dziś bez szkoły".takeIf { knows(feed, date) } ?: "Dzień dobry", lines.joinToString("\n"))
    }

    fun evening(date: LocalDate, tasks: List<Task>, feed: DayFeed?, wake: String): Note? {
        val next = date.plus(1, DateTimeUnit.DAY)
        val left = open(tasks).filter { it.plannedDate == date.toString() && !School.isManual(it) }
        val ahead = open(tasks).count { it.plannedDate == next.toString() || it.deadline == next.toString() }
        val school = feed?.day(next)?.let(School::hours)
        val exams = feed?.exams.orEmpty().filter { it.date == next.toString() }
        if (left.isEmpty() && ahead == 0 && school == null && exams.isEmpty()) return null
        val lines = listOfNotNull(
            exams.takeIf { it.isNotEmpty() }?.joinToString(", ") { "${it.kind}: ${it.subject}" }?.cap(),
            changes(feed?.day(next)),
            ahead.takeIf { it > 0 }?.let { "Na jutro: ${things(it)}" },
            left.size.takeIf { it > 0 }?.let { "Z dziś zostało: ${things(it)}. ${if (it == 1) "Może" else "Mogą"} poczekać." },
        )
        return Note(if (school != null) "Jutro szkoła $school, pobudka $wake" else "Jutro pobudka $wake", lines.joinToString("\n"))
    }

    private fun open(tasks: List<Task>) = tasks.filter { it.completedAt == null && it.parentId == null && it.repeat == null }

    private fun changes(day: SchoolDay?): String? = day?.lessons.orEmpty().filter { it.change != null }.sortedBy { it.start }.takeIf { it.isNotEmpty() }
        ?.joinToString(", ") { if (it.change == LessonChange.CANCELLED) "odpada ${it.subject}" else "zastępstwo: ${it.subject}" }?.cap()

    /** The feed reaches past [date], so no lessons means a free day and not missing data. */
    private fun knows(feed: DayFeed?, date: LocalDate) = feed?.school.orEmpty().let { s -> s.any { it.date < date.toString() } && s.any { it.date > date.toString() } }

    private fun things(n: Int) = "$n ${Pl.plural(n.toLong(), "rzecz", "rzeczy", "rzeczy")}"
    private fun String.cap() = replaceFirstChar { it.uppercase() }
}
