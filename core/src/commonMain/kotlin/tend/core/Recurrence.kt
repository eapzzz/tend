package tend.core

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.plus
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Id of the record an occurrence becomes once it is completed, edited or deleted. */
fun occurrenceId(seriesId: String, date: LocalDate): String = "$seriesId@$date"

fun parseOccurrenceId(id: String): Pair<String, LocalDate>? {
    val at = id.lastIndexOf('@').takeIf { it > 0 } ?: return null
    val date = runCatching { LocalDate.parse(id.substring(at + 1)) }.getOrNull() ?: return null
    return id.substring(0, at) to date
}

enum class Scope { THIS, FUTURE, ALL }

/** A record write; [Delete] writes a tombstone, even for an id that was never stored. */
sealed interface Change {
    data class Put(val id: String, val task: Task) : Change
    data class Delete(val id: String) : Change
}

/** A stored occurrence record of one series; [task] null is a tombstone. */
data class Stored(val id: String, val task: Task?)

/**
 * Recurring tasks (rebuild design §6). A series is its template task: `repeat` set and
 * `plannedDate` = start. The template is never shown itself; its dates are computed
 * occurrences, stored only once completed, edited or deleted, under [occurrenceId], so
 * two devices touching the same occurrence write the same record.
 */
object Recurrence {
    private const val MAX = 1000

    /** Series dates in [from]..[to], ascending, at most 1000. Times are wall-clock and copied unchanged. */
    fun dates(repeat: Repeat, start: LocalDate, from: LocalDate, to: LocalDate): List<LocalDate> {
        val last = repeat.until?.let(LocalDate::parse)?.let { minOf(it, to) } ?: to
        val every = repeat.every.coerceAtLeast(1)
        val out = ArrayList<LocalDate>()
        fun add(d: LocalDate) { if (d >= from) out += d }
        when (repeat.freq) {
            Freq.DAILY -> {
                var d = start
                while (d <= last && out.size < MAX) { add(d); d = d.plus(every, DateTimeUnit.DAY) }
            }
            Freq.WEEKLY -> {
                val on = repeat.weekdays.ifEmpty { listOf(start.dayOfWeek.isoDayNumber) }.toSet()
                // Weeks count from the start's Monday, so ISO week 53 cannot shift the rhythm.
                var monday = start.minus(start.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
                while (monday <= last && out.size < MAX) {
                    for (i in 0 until 7) {
                        val d = monday.plus(i, DateTimeUnit.DAY)
                        if (d >= start && d <= last && d.dayOfWeek.isoDayNumber in on && out.size < MAX) add(d)
                    }
                    monday = monday.plus(7 * every, DateTimeUnit.DAY)
                }
            }
            Freq.MONTHLY -> {
                var k = 0
                while (out.size < MAX) {
                    val d = monthly(start, k * every)
                    if (d > last) break
                    add(d); k++
                }
            }
        }
        return out
    }

    /** The occurrences in range that have no stored record, as (occurrence id, task). */
    fun virtual(seriesId: String, series: Task, stored: List<Stored>, from: LocalDate, to: LocalDate): List<Pair<String, Task>> {
        val repeat = series.repeat ?: return emptyList()
        val start = series.plannedDate?.let(LocalDate::parse) ?: return emptyList()
        val taken = stored.mapTo(HashSet()) { it.id }
        if (repeat.afterDone) {
            // Only one open occurrence: the template's current date. Nothing follows until it is done,
            // so it stays when its day has passed, like any late task.
            if (start > to || repeat.until?.let { start > LocalDate.parse(it) } == true) return emptyList()
            if (occurrenceId(seriesId, start) in taken || stored.any { s -> s.task != null && s.task.completedAt == null }) return emptyList()
            return listOf(occurrenceId(seriesId, start) to occurrence(seriesId, series, start))
        }
        // An occurrence moved to another day takes that day's place: one per series per day.
        val occupied = stored.mapNotNullTo(HashSet()) { it.task?.plannedDate }
        return dates(repeat, start, from, to).map { occurrenceId(seriesId, it) to it }
            .filter { it.first !in taken && it.second.toString() !in occupied }
            .map { (id, d) -> id to occurrence(seriesId, series, d) }
    }

    fun occurrence(seriesId: String, series: Task, date: LocalDate): Task =
        series.copy(repeat = null, seriesId = seriesId, occurrenceDate = date.toString(), plannedDate = date.toString(), completedAt = null)

    /** [occurrence] is the task as shown (virtual or stored); an afterDone series moves on from [completedOn]. */
    fun complete(seriesId: String, series: Task, date: LocalDate, occurrence: Task, at: Long, completedOn: LocalDate): List<Change> {
        val done = Change.Put(occurrenceId(seriesId, date), occurrence.copy(completedAt = at, seriesId = seriesId, occurrenceDate = date.toString()))
        val repeat = series.repeat
        if (repeat == null || !repeat.afterDone) return listOf(done)
        // Past [date] even when it was done early: that day's record is taken by the finished one.
        val then = maxOf(next(repeat, completedOn), date.plus(1, DateTimeUnit.DAY))
        return listOf(done, Change.Put(seriesId, series.copy(plannedDate = then.toString())))
    }

    fun edit(
        scope: Scope, seriesId: String, series: Task, date: LocalDate,
        before: Task, after: Task, stored: List<Stored>, newSeriesId: String,
    ): List<Change> {
        val repeat = series.repeat ?: return emptyList()
        val start = LocalDate.parse(series.plannedDate ?: date.toString())
        val diff = Diff.of(before, after)
        return when {
            scope == Scope.THIS -> listOf(
                Change.Put(occurrenceId(seriesId, date), after.copy(repeat = null, seriesId = seriesId, occurrenceDate = date.toString())),
            )
            scope == Scope.FUTURE && date > start -> buildList {
                add(Change.Put(seriesId, series.copy(repeat = repeat.copy(until = date.minus(1, DateTimeUnit.DAY).toString()))))
                add(Change.Put(newSeriesId, diff.applyTo(series).copy(
                    plannedDate = after.plannedDate ?: date.toString(), repeat = after.repeat ?: repeat,
                    seriesId = null, occurrenceDate = null, completedAt = null,
                )))
                // Occurrences from the split on move to the new series, or it would show them twice.
                stored.forEach { s ->
                    val d = parseOccurrenceId(s.id)?.second ?: return@forEach
                    if (d < date) return@forEach
                    val newId = occurrenceId(newSeriesId, d)
                    val task = s.task
                    if (task == null) { add(Change.Delete(newId)); return@forEach }
                    add(Change.Delete(s.id))
                    val moved = if (task.completedAt != null) task else diff.applyTo(task)
                    add(Change.Put(newId, moved.copy(seriesId = newSeriesId)))
                }
            }
            else -> buildList {
                var template = diff.applyTo(series)
                val was = before.plannedDate?.let(LocalDate::parse)
                val now = after.plannedDate?.let(LocalDate::parse)
                if (was != null && now != null && was != now) {
                    template = template.copy(plannedDate = start.plus(was.daysUntil(now), DateTimeUnit.DAY).toString())
                }
                if (after.repeat != null) template = template.copy(repeat = after.repeat)
                add(Change.Put(seriesId, template))
                stored.forEach { s ->
                    val task = s.task ?: return@forEach
                    if (task.completedAt == null) add(Change.Put(s.id, diff.applyTo(task)))
                }
            }
        }
    }

    fun delete(scope: Scope, seriesId: String, series: Task, date: LocalDate, stored: List<Stored>): List<Change> {
        val repeat = series.repeat ?: return emptyList()
        val start = LocalDate.parse(series.plannedDate ?: date.toString())
        fun unfinished(from: LocalDate?) = stored.filter { s ->
            val task = s.task ?: return@filter false
            val d = parseOccurrenceId(s.id)?.second ?: return@filter false
            task.completedAt == null && (from == null || d >= from)
        }.map { Change.Delete(it.id) }
        return when {
            // Without its open occurrence an afterDone series would never reach the next one.
            scope == Scope.THIS && repeat.afterDone && date >= start ->
                listOf(Change.Delete(occurrenceId(seriesId, date)), Change.Put(seriesId, series.copy(plannedDate = next(repeat, date).toString())))
            scope == Scope.THIS -> listOf(Change.Delete(occurrenceId(seriesId, date)))
            scope == Scope.FUTURE && date > start ->
                listOf(Change.Put(seriesId, series.copy(repeat = repeat.copy(until = date.minus(1, DateTimeUnit.DAY).toString())))) + unfinished(date)
            // Completed occurrences stay as done tasks, so history and rhythm events survive.
            else -> listOf(Change.Delete(seriesId)) + unfinished(null)
        }
    }

    private fun next(repeat: Repeat, from: LocalDate): LocalDate {
        val every = repeat.every.coerceAtLeast(1)
        return when (repeat.freq) {
            Freq.DAILY -> from.plus(every, DateTimeUnit.DAY)
            Freq.WEEKLY -> from.plus(every, DateTimeUnit.WEEK)
            Freq.MONTHLY -> monthly(from, every)
        }
    }

    /** [start] moved by [months]; the 29th–31st fall back to the month's last day. */
    private fun monthly(start: LocalDate, months: Int): LocalDate {
        val index = start.year * 12 + start.month.number - 1 + months
        val first = LocalDate(index / 12, index % 12 + 1, 1)
        val length = first.daysUntil(first.plus(1, DateTimeUnit.MONTH))
        return LocalDate(first.year, first.month.number, minOf(start.day, length))
    }
}

/** The fields an edit changed, compared as JSON so new task fields need no list here. */
private class Diff(val set: Map<String, JsonElement>, val removed: Set<String>) {
    fun applyTo(task: Task): Task {
        val json = encodeData(task).toMutableMap()
        removed.forEach(json::remove)
        json.putAll(set)
        return decodeData(JsonObject(json))
    }

    companion object {
        private val ignored = setOf("plannedDate", "repeat", "seriesId", "occurrenceDate", "completedAt", "createdAt")

        fun of(before: Task, after: Task): Diff {
            val b = encodeData(before)
            val a = encodeData(after)
            return Diff(
                set = a.filter { (k, v) -> k !in ignored && b[k] != v },
                removed = b.keys.filterTo(HashSet()) { it !in ignored && it !in a },
            )
        }
    }
}
