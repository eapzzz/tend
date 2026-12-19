package tend.core

import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

data class RhythmSummary(
    val last: Long?,
    val count: Int,
    /** Interquartile range of gaps in whole days; null until there are at least two gaps. */
    val typicalDays: IntRange?,
)

object Rhythms {
    fun summarize(eventTimes: List<Long>): RhythmSummary {
        val sorted = eventTimes.sorted()
        val gaps = sorted.zipWithNext { a, b -> (b - a) / 86_400_000.0 }.sorted()
        val typical = if (gaps.size < 2) null else {
            val lo = quantile(gaps, 0.25).roundToInt().coerceAtLeast(1)
            val hi = quantile(gaps, 0.75).roundToInt().coerceAtLeast(lo)
            lo..hi
        }
        return RhythmSummary(sorted.lastOrNull(), sorted.size, typical)
    }

    private fun quantile(sorted: List<Double>, q: Double): Double {
        val pos = (sorted.size - 1) * q
        val i = pos.toInt()
        val frac = pos - i
        return if (i + 1 < sorted.size) sorted[i] + (sorted[i + 1] - sorted[i]) * frac else sorted[i]
    }

    /** Calendar days between the event and now in the device zone. */
    fun daysSince(last: Long, now: Long, zone: TimeZone): Long =
        day(last, zone).daysUntil(day(now, zone)).toLong()

    private fun day(ms: Long, zone: TimeZone) = Instant.fromEpochMilliseconds(ms).toLocalDateTime(zone).date
}

object Pl {
    fun plural(n: Long, one: String, few: String, many: String): String = when {
        n == 1L -> one
        n % 10 in 2..4 && n % 100 !in 12..14 -> few
        else -> many
    }

    fun days(n: Long) = "$n ${plural(n, "dzień", "dni", "dni")}"
    fun minutes(n: Int): String = if (n >= 60 && n % 60 == 0) "${n / 60} godz." else if (n > 60) "${n / 60} godz. ${n % 60} min" else "$n min"
    fun weeks(n: Long) = "$n ${plural(n, "tydzień", "tygodnie", "tygodni")}"
    fun months(n: Long) = "$n ${plural(n, "miesiąc", "miesiące", "miesięcy")}"

    fun ago(days: Long): String = when {
        days <= 0 -> "dziś"
        days == 1L -> "wczoraj"
        days < 14 -> "${days(days)} temu"
        days < 60 -> "${weeks(days / 7)} temu"
        days < 365 -> "${months(days / 30)} temu"
        else -> "ponad rok temu"
    }

    fun typical(range: IntRange): String {
        val (lo, hi) = range.first to range.last
        fun span(a: Int, b: Int, unit: (Long) -> String) =
            if (a == b) "zwykle co ok. ${unit(a.toLong())}" else "zwykle co $a–${unit(b.toLong())}"
        return when {
            lo >= 60 -> span(lo / 30, hi / 30, ::months)
            lo >= 21 -> span(lo / 7, hi / 7, ::weeks)
            else -> span(lo, hi, ::days)
        }
    }

    /** "2 000 zł", "1 234,56 zł"; other currencies get their code. */
    fun money(minor: Long, currency: String = "PLN"): String {
        val negative = minor < 0
        val abs = kotlin.math.abs(minor)
        val whole = (abs / 100).toString().reversed().chunked(3).joinToString(" ").reversed()
        val cents = abs % 100
        val number = (if (negative) "−" else "") + whole + if (cents != 0L) "," + cents.toString().padStart(2, '0') else ""
        return if (currency == "PLN") "$number zł" else "$number $currency"
    }
}
