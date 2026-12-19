package tend.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** When a task's alerts fire and when it is running, for notifications and the Live Update. */
object Alerts {
    /** [boundary] fires are not shown: they only tell the device to refresh the Live Update. */
    data class Fire(val at: Long, val taskId: String, val title: String, val text: String, val boundary: Boolean = false)

    data class Window(val taskId: String, val task: Task, val start: Long, val end: Long)

    /** Start and end of a timed, unfinished task in epoch milliseconds. */
    fun window(id: String, t: Task, zone: TimeZone): Window? {
        if (t.completedAt != null || t.repeat != null) return null
        val date = t.plannedDate?.let(LocalDate::parse) ?: return null
        val time = t.plannedTime?.let(LocalTime::parse) ?: return null
        val start = LocalDateTime(date, time).toInstant(zone).toEpochMilliseconds()
        return Window(id, t, start, start + (t.durationMin ?: 0) * 60_000L)
    }

    /** Fires after [after] and before [until], earliest first. Tasks are occurrences, not series templates. */
    fun upcoming(tasks: List<Pair<String, Task>>, defaults: List<Alert>, zone: TimeZone, after: Long, until: Long): List<Fire> =
        tasks.flatMap { (id, t) ->
            val w = window(id, t, zone) ?: return@flatMap emptyList()
            val alerts = (t.alerts ?: defaults).distinct()
            val shown = alerts.mapNotNull { a ->
                val anchor = if (a.anchor == Anchor.START) w.start else w.end
                // An end alert on a task without length would repeat the start alert.
                if (a.anchor == Anchor.END && w.end == w.start) return@mapNotNull null
                Fire(anchor + a.offsetMin * 60_000L, id, t.title, text(a, t))
            }
            val edges = if (w.end > w.start) listOf(Fire(w.start, id, t.title, "", true), Fire(w.end, id, t.title, "", true)) else emptyList()
            shown + edges
        }.filter { it.at > after && it.at <= until }.sortedBy { it.at }

    /** The task running at [now], if any; the one that started last wins. */
    fun running(tasks: List<Pair<String, Task>>, zone: TimeZone, now: Long): Window? =
        tasks.mapNotNull { (id, t) -> window(id, t, zone) }.filter { it.end > it.start && now >= it.start && now < it.end }.maxByOrNull { it.start }

    fun text(a: Alert, t: Task): String {
        val m = -a.offsetMin
        return when {
            a.anchor == Anchor.END && a.offsetMin == 0 -> "Koniec"
            a.anchor == Anchor.END -> if (m > 0) "Koniec za ${Pl.minutes(m)}" else "Skończyło się ${Pl.minutes(-m)} temu"
            a.offsetMin == 0 -> "Teraz" + (t.durationMin?.takeIf { it > 0 }?.let { ", ${Pl.minutes(it)}" } ?: "")
            m > 0 -> "Za ${Pl.minutes(m)}"
            else -> "Zaczęło się ${Pl.minutes(-m)} temu"
        }
    }
}
