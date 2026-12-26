package tend.core.cash

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus

private const val DAY = 1440

/** Minutes on the local clock since 1970, the unit of every time in this package. */
fun LocalDateTime.localMinutes(): Long = date.toEpochDays() * DAY + hour * 60 + minute

enum class Open { YES, MAYBE, NO, UNKNOWN }

/** Why a listed hour, or a place without one, may not be open. */
enum class Doubt { HOLIDAY, SUNDAY, NIGHT }

/** [until] and [opens] are local minutes; an open place without [until] never closes. [opens] is the first opening nothing speaks against. */
data class OpenState(val open: Open, val until: Long? = null, val opens: Long? = null, val doubt: Doubt? = null)

/**
 * Opening hours of one week. As text: "24/7", or seven parts from Monday divided by ";",
 * each empty (closed) or "06:00-23:00", several divided by ",". An eighth part is for
 * public holidays; without it nobody said what happens then.
 */
class WeekHours(val days: List<List<IntRange>>, val holiday: List<IntRange>? = null) {
    val always = days.all { it == listOf(0..DAY) }

    fun encode(): String = if (always && holiday == null) "24/7" else
        (days + listOfNotNull(holiday)).joinToString(";") { d -> d.joinToString(",") { "${clock(it.first)}-${clock(it.last)}" } }

    fun at(t: Long): OpenState {
        if (always) return OpenState(Open.YES)
        val today = t.floorDiv(DAY.toLong())
        // From yesterday, whose last span may run past midnight; spans that touch become one.
        val spans = mutableListOf<Pair<Long, Long>>()
        for (d in today - 1..today + 7) for (r in spansOf(d)) {
            val from = d * DAY + r.first
            val to = d * DAY + r.last
            val last = spans.lastOrNull()
            if (last != null && last.second >= from) spans[spans.lastIndex] = last.first to maxOf(last.second, to) else spans += from to to
        }
        val now = spans.firstOrNull { t >= it.first && t < it.second }
        val doubt = doubt(today)
        return if (now != null) {
            val whole = spansOf(today) == listOf(0..DAY)
            OpenState(if (doubt == null || whole) Open.YES else Open.MAYBE, until = now.second, doubt = doubt.takeUnless { whole })
        } else OpenState(Open.NO, opens = spans.filter { it.first > t }.let { next -> next.firstOrNull { doubt(it.first.floorDiv(DAY.toLong())) == null } ?: next.firstOrNull() }?.first, doubt = doubt.takeIf { it == Doubt.SUNDAY })
    }

    private fun spansOf(epochDay: Long): List<IntRange> {
        val date = LocalDate.fromEpochDays(epochDay.toInt())
        return if (holiday != null && isHoliday(date)) holiday else days[date.dayOfWeek.isoDayNumber - 1]
    }

    /** Shops keep other hours on public holidays, and on Sundays the law decides, not the door sign. */
    private fun doubt(epochDay: Long): Doubt? {
        val date = LocalDate.fromEpochDays(epochDay.toInt())
        return when {
            isHoliday(date) -> Doubt.HOLIDAY.takeIf { holiday == null }
            date.dayOfWeek != DayOfWeek.SUNDAY -> null
            // Listed as open on a Sunday without trade, or as closed on one with it.
            days[6].isEmpty() == isTradingSunday(date) -> Doubt.SUNDAY
            else -> null
        }
    }

    companion object {
        fun parse(text: String): WeekHours? {
            if (text == "24/7") return WeekHours(List(7) { listOf(0..DAY) })
            val parts = text.split(";").map { part -> if (part.isEmpty()) emptyList() else spans(part) ?: return null }
            return if (parts.size in 7..8) WeekHours(parts.take(7), parts.getOrNull(7)) else null
        }

        /** The same hours every day. */
        fun daily(text: String): WeekHours? = spans(text)?.let { d -> WeekHours(List(7) { d }) }

        private val span = Regex("(\\d{1,2}):(\\d{2})\\s*-\\s*(\\d{1,2}):(\\d{2})")

        /** Null when it is not a plain list of spans; an end at or before its start is after midnight. */
        fun spans(text: String): List<IntRange>? = text.split(",").map { one ->
            val (h1, m1, h2, m2) = span.matchEntire(one.trim())?.destructured ?: return null
            val from = h1.toInt() * 60 + m1.toInt()
            val to = h2.toInt() * 60 + m2.toInt()
            if (from > DAY || to > 2 * DAY) return null
            // 23:59 is how several lists write midnight.
            from..(if (to <= from) to + DAY else if (to == DAY - 1) DAY else to)
        }

        private val names = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
        private val rule = Regex("^((?:Mo|Tu|We|Th|Fr|Sa|Su|PH)(?:\\s*[-,]\\s*(?:Mo|Tu|We|Th|Fr|Sa|Su|PH))*)?\\s*:?\\s*(off|closed|\\d.*)$")
        private val dated = Regex("^(\\d{4}\\b|(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec) \\d{1,2}\\b|easter|SH\\b|week)")

        /**
         * The common part of OpenStreetMap's opening_hours: weekday ranges, spans, "off", "PH".
         * Rules for single dates are skipped, since the calendar here covers them. Anything
         * else (seasons, sunset, comments) gives null: unknown is better than wrong.
         */
        fun osm(text: String): WeekHours? {
            if (text.trim() == "24/7") return parse("24/7")
            val days = MutableList<List<IntRange>?>(7) { null }
            var holiday: List<IntRange>? = null
            for (raw in text.replace(Regex("(\\d),\\s*([A-Z])"), "$1;$2").split(";")) {
                val part = raw.trim()
                if (part.isEmpty() || dated.containsMatchIn(part)) continue
                val (who, what) = rule.find(part)?.destructured ?: return null
                val hours = if (what == "off" || what == "closed") emptyList() else spans(what) ?: return null
                if (who.isEmpty()) for (d in 0..6) days[d] = hours
                for (piece in who.split(",").map { it.trim() }.filter { it.isNotEmpty() }) {
                    if (piece == "PH") { holiday = hours; continue }
                    val ends = piece.split("-").map { names.indexOf(it.trim()) }
                    if (-1 in ends) return null
                    var d = ends.first()
                    while (true) { days[d] = hours; if (d == ends.last()) break; d = (d + 1) % 7 }
                }
            }
            if (days.all { it == null }) return null
            return WeekHours(days.map { it.orEmpty() }, holiday)
        }

        private fun clock(m: Int) = "${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}"
    }
}

private fun easter(year: Int): LocalDate {
    val a = year % 19; val b = year / 100; val c = year % 100
    val h = (19 * a + b - b / 4 - (b - (b + 8) / 25 + 1) / 3 + 15) % 30
    val l = (32 + 2 * (b % 4) + 2 * (c / 4) - h - c % 4) % 7
    val m = (a + 11 * h + 22 * l) / 451
    val n = h + l - 7 * m + 114
    return LocalDate(year, n / 31, n % 31 + 1)
}

/** A place nobody gives hours for, and what speaks against going there. */
fun unlisted(t: Long): OpenState {
    val date = LocalDate.fromEpochDays(t.floorDiv(DAY.toLong()).toInt())
    return OpenState(Open.UNKNOWN, doubt = when {
        t.mod(DAY) !in 7 * 60 until 21 * 60 -> Doubt.NIGHT
        isHoliday(date) -> Doubt.HOLIDAY
        date.dayOfWeek == DayOfWeek.SUNDAY && !isTradingSunday(date) -> Doubt.SUNDAY
        else -> null
    })
}

/** Polish public holidays; Christmas Eve is one since 2025. */
fun isHoliday(d: LocalDate): Boolean = when (d.month.ordinal + 1 to d.day) {
    1 to 1, 1 to 6, 5 to 1, 5 to 3, 8 to 15, 11 to 1, 11 to 11, 12 to 24, 12 to 25, 12 to 26 -> true
    else -> easter(d.year).let { e -> d in listOf(e, e.plus(1, DateTimeUnit.DAY), e.plus(49, DateTimeUnit.DAY), e.plus(60, DateTimeUnit.DAY)) }
}

/** The few Sundays on which Polish shops may trade (the rule in force since 2025). */
fun isTradingSunday(d: LocalDate): Boolean {
    if (d.dayOfWeek != DayOfWeek.SUNDAY || isHoliday(d)) return false
    val month = d.month.ordinal + 1
    val lastOfMonth = d.plus(7, DateTimeUnit.DAY).month != d.month
    return (month in listOf(1, 4, 6, 8) && lastOfMonth) || d == easter(d.year).minus(7, DateTimeUnit.DAY) ||
        (month == 12 && d.day < 24 && d.day >= 24 - 21)
}
