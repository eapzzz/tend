package tend.core

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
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
    /** Follow the real alarm of each day (the phone's, or Daybreak's plan) instead of the week plan. */
    val fromAlarm: Boolean = true,
)

object Day {
    enum class Source { PLAN, MOVED, ALARM }

    data class Bounds(val wakeMin: Int, val bedMin: Int, val wakeFrom: Source, val bedMoved: Boolean)

    /** Wake-up minute of [date]; [alarms] are the real wake-ups known per day (see [Wakes]). */
    fun wake(b: DayBounds, date: LocalDate, alarms: Map<LocalDate, LocalTime>): Pair<Int, Source> {
        b.wakeOn[date.toString()]?.let { return minutes(it) to Source.MOVED }
        if (b.fromAlarm) alarms[date]?.let { return (it.hour * 60 + it.minute) to Source.ALARM }
        return minutes(b.wake.getOrElse(date.dayOfWeek.isoDayNumber - 1) { "07:00" }) to Source.PLAN
    }

    fun bounds(b: DayBounds, date: LocalDate, alarms: Map<LocalDate, LocalTime>): Bounds {
        val (wake, from) = wake(b, date, alarms)
        val moved = b.bedOn[date.toString()]
        val next = wake(b, date.plus(1, DateTimeUnit.DAY), alarms).first
        // At least an hour of day, however odd the settings.
        val bed = (moved ?: (next + 24 * 60 - b.sleepMin)).coerceIn(wake + 60, wake + 24 * 60 - 60)
        return Bounds(wake, bed, from, moved != null)
    }

    /**
     * The first hour worth offering for a task, on a multiple of [step]: never before the wake-up
     * ([wakeMin], null when the plan has none) and, today, never in the past ([nowMin]).
     */
    fun firstStart(wakeMin: Int?, nowMin: Int?, step: Int = 15): Int {
        val from = maxOf(wakeMin ?: if (nowMin == null) 9 * 60 else 0, nowMin?.plus(1) ?: 0)
        return ((from + step - 1) / step * step).coerceAtMost(24 * 60 - step)
    }

    /** "05:55", and past midnight "00:25" (the timeline knows it belongs to the evening). */
    fun label(min: Int): String = ((min % (24 * 60) + 24 * 60) % (24 * 60)).let { "${pad(it / 60)}:${pad(it % 60)}" }

    private fun pad(n: Int) = n.toString().padStart(2, '0')
    private fun minutes(hhmm: String): Int = hhmm.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
}

/**
 * The real wake-up of each day. A phone only tells its *next* alarm, so once this morning's has
 * rung it already points at tomorrow; remembering each day's time keeps this morning where it was.
 */
object Wakes {
    private const val KEEP_DAYS = 14
    private val morning = LocalTime(3, 0)..LocalTime(13, 0)

    /**
     * [seen] after looking at the phone's [next] alarm. A day's time may change while it is still
     * ahead and is fixed once it has passed, so a snooze or a nap does not move the morning.
     */
    fun remember(seen: Map<LocalDate, LocalTime>, next: LocalDateTime?, now: LocalDateTime): Map<LocalDate, LocalTime> {
        val out = seen.filter { (d, t) ->
            // Nothing rings before the next alarm: a remembered time in between was switched off.
            (d.atTime(t) <= now || next != null && d.atTime(t) >= next) && d >= now.date.minus(KEEP_DAYS, DateTimeUnit.DAY)
        }.toMutableMap()
        if (next != null && next.time in morning && (out[next.date]?.let { next.date.atTime(it) > now } != false)) out[next.date] = next.time
        return out
    }

    /** What the phone saw, completed by Daybreak's [plan] where the phone's next alarm agrees with it. */
    fun merge(seen: Map<LocalDate, LocalTime>, plan: Map<LocalDate, LocalTime>, next: LocalDateTime?, now: LocalDateTime): Map<LocalDate, LocalTime> =
        plan.filter { (d, t) -> d.atTime(t).let { it <= now || next == null || it >= next } } + seen
}
