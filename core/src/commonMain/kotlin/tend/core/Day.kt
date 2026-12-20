package tend.core

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable

/**
 * When the day opens and closes: a wake-up and a bedtime on every day of the plan. They are not
 * tasks, so they never alert. Bedtime follows the next wake-up by default (7.5 h of sleep).
 */
@Serializable
data class DayBounds(
    val on: Boolean = true,
    /** Wake-up per ISO weekday, Monday first, "HH:mm". */
    val wake: List<String> = List(7) { if (it < 5) "07:00" else "08:30" },
    /** Sleep before each wake-up; bedtime = next wake-up − sleep. */
    val sleepMin: Int = 450,
    /** Wake-ups moved for one date: "yyyy-MM-dd" → "HH:mm". */
    val wakeOn: Map<String, String> = emptyMap(),
    /** Bedtimes moved for one date, in minutes from that date's midnight (may pass 24:00). */
    val bedOn: Map<String, Int> = emptyMap(),
    /** Use the phone's next alarm (Daybreak's silent alarm) when it falls on that date. */
    val fromAlarm: Boolean = true,
)

object Day {
    enum class Source { PLAN, MOVED, ALARM }

    data class Bounds(val wakeMin: Int, val bedMin: Int, val wakeFrom: Source, val bedMoved: Boolean)

    /** Wake-up minute of [date]; [alarm] is the phone's next alarm, if any. */
    fun wake(b: DayBounds, date: LocalDate, alarm: LocalDateTime?): Pair<Int, Source> {
        b.wakeOn[date.toString()]?.let { return minutes(it) to Source.MOVED }
        if (b.fromAlarm && alarm != null && alarm.date == date) return (alarm.hour * 60 + alarm.minute) to Source.ALARM
        return minutes(b.wake.getOrElse(date.dayOfWeek.isoDayNumber - 1) { "07:00" }) to Source.PLAN
    }

    fun bounds(b: DayBounds, date: LocalDate, alarm: LocalDateTime?): Bounds {
        val (wake, from) = wake(b, date, alarm)
        val moved = b.bedOn[date.toString()]
        val next = wake(b, date.plus(1, DateTimeUnit.DAY), alarm).first
        // At least an hour of day, however odd the settings.
        val bed = (moved ?: (next + 24 * 60 - b.sleepMin)).coerceIn(wake + 60, wake + 24 * 60 - 60)
        return Bounds(wake, bed, from, moved != null)
    }

    /** "05:55", and past midnight "00:25" (the timeline knows it belongs to the evening). */
    fun label(min: Int): String = ((min % (24 * 60) + 24 * 60) % (24 * 60)).let { "${pad(it / 60)}:${pad(it % 60)}" }

    private fun pad(n: Int) = n.toString().padStart(2, '0')
    private fun minutes(hhmm: String): Int = hhmm.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
}
