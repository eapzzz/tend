package tend.core

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable

/** Zero-padded "HH:mm". */
internal fun hhmm(h: Int, m: Int): String = "${h.toString().padStart(2, '0')}:${m.toString().padStart(2, '0')}"

@Serializable
data class Token(val start: Int, val end: Int, val kind: TokenKind, val label: String)

@Serializable
enum class TokenKind { DATE, TIME, DEADLINE, PRIORITY, PROJECT, TAG, DURATION }

@Serializable
data class ParsedTask(
    val title: String,
    val plannedDate: String? = null,
    val plannedTime: String? = null,
    val deadline: String? = null,
    val priority: Int = 4,
    val project: String? = null,
    val tags: List<String> = emptyList(),
    val tokens: List<Token> = emptyList(),
    val durationMin: Int? = null,
)

/**
 * The typed words over what the buttons chose in [base]; words win. An hour typed without a day
 * keeps the day already chosen (the parser alone would assume today).
 */
fun ParsedTask.over(base: Task, today: LocalDate): Task {
    val time = plannedTime ?: base.plannedTime
    val typedDay = plannedDate?.takeIf { tokens.any { t -> t.kind == TokenKind.DATE } }
    return base.copy(
        title = title,
        plannedDate = typedDay ?: base.plannedDate ?: if (time != null) today.toString() else null,
        plannedTime = time,
        durationMin = durationMin ?: base.durationMin,
        deadline = deadline ?: base.deadline,
        priority = if (priority < 4) priority else base.priority,
        tags = (base.tags + tags).distinct(),
    )
}

/**
 * Polish quick-add syntax: "odebrać paczkę jutro 17:00 #dom @poczta p2 do piątku".
 * Only explicit patterns are recognised; anything unclear stays in the title, so plain
 * capture always works and nothing is silently given a wrong date.
 */
object QuickAdd {
    private const val B = "(?<![\\p{L}\\d])"
    private const val E = "(?![\\p{L}\\d])"
    private val flags = setOf(RegexOption.IGNORE_CASE)

    private val days = mapOf(
        DayOfWeek.MONDAY to listOf("poniedziałek", "poniedzialek", "poniedziałku", "poniedzialku", "pon"),
        DayOfWeek.TUESDAY to listOf("wtorek", "wtorku", "wt"),
        DayOfWeek.WEDNESDAY to listOf("środa", "środę", "środy", "sroda", "srode", "srody", "śr", "sr"),
        DayOfWeek.THURSDAY to listOf("czwartek", "czwartku", "czw"),
        DayOfWeek.FRIDAY to listOf("piątek", "piątku", "piatek", "piatku", "pt"),
        DayOfWeek.SATURDAY to listOf("sobota", "sobotę", "soboty", "sobote", "sob"),
        DayOfWeek.SUNDAY to listOf("niedziela", "niedzielę", "niedzieli", "niedziele", "niedz", "nd"),
    )
    private val abbreviations = setOf("pon", "wt", "śr", "sr", "czw", "pt", "sob", "niedz", "nd")
    private val dayAlternation = days.values.flatten().sortedByDescending { it.length }.joinToString("|")

    private const val UNIT = "dzień|dzien|dni|dnia|tydzień|tydzien|tygodnie|tygodni|tyg|miesiąc|miesiac|miesiące|miesiace|miesięcy|miesiecy|mies"
    // "1.5 kg" and "1/2 szklanki" are amounts, not the 1st of May.
    private const val AMOUNT = "\\s*(?:(?:kg|dag|ml|l|mm|cm|km|m|zł|zl|cal|szt|szkl\\p{L}*|łyż\\p{L}*|lyz\\p{L}*|opak\\p{L}*)$E|%)"
    private val dateCore = "dziś|dzis|dzisiaj|jutro|pojutrze|za\\s+tydzień|za\\s+tydzien|za\\s+miesiąc|za\\s+miesiac|" +
        "za\\s+\\d{1,3}\\s+(?:$UNIT)|\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?(?!$AMOUNT)|(?:(?:w|we|na)\\s+)?(?:$dayAlternation)"

    private val deadlineRe = Regex("$B(?:do|deadline)\\s+($dateCore)$E", flags)
    private val dateRe = Regex("$B($dateCore)$E", flags)
    private val timeRe = Regex("$B(?:(?:o|na)\\s+)?(\\d{1,2}):(\\d{2})$E", flags)

    // "o 17" only right after a recognised day ("jutro o 17"); alone it is too ambiguous ("o 3 sprawach").
    private val hourAfterDayRe = Regex("\\s+o\\s+(\\d{1,2})$E", flags)
    // A bare hour right after a day ("jutro 18") only at the end or before a duration ("jutro 18 45 min").
    private val bareHourAfterDayRe = Regex("\\s+(\\d{1,2})$E", flags)

    private const val HOURS = "godziny|godzina|godzin|godz|h"
    private const val MINUTES = "minuty|minuta|minut|min"
    private val durationRe = Regex(
        "$B(?:(\\d{1,2})\\s*h\\s*(\\d{1,2})(?:\\s*(?:$MINUTES))?|(\\d{1,2}(?:[.,]5)?)\\s*(?:$HOURS)|(\\d{1,3})\\s*(?:$MINUTES))$E",
        flags,
    )

    /** "45 min", "1 h", "1 h 30 min". */
    fun durationLabel(min: Int): String = when {
        min < 60 -> "$min min"
        min % 60 == 0 -> "${min / 60} h"
        else -> "${min / 60} h ${min % 60} min"
    }

    private val priorityRe = Regex("${B}p([1-4])$E", flags)
    private val projectRe = Regex("(?<!\\S)#([\\p{L}\\d_-]+)")
    private val tagRe = Regex("(?<!\\S)@([\\p{L}\\d_-]+)")

    fun parse(text: String, today: LocalDate): ParsedTask {
        val taken = mutableListOf<IntRange>()
        val tokens = mutableListOf<Token>()
        fun free(r: IntRange) = taken.none { it.first <= r.last && r.first <= it.last }
        fun take(r: IntRange, kind: TokenKind, label: String) {
            taken += r
            tokens += Token(r.first, r.last + 1, kind, label)
        }

        // Durations first, so "1 h" or "1.5h" can never be read as a time or a date.
        var duration: Int? = null
        durationRe.findAll(text).forEach { m ->
            if (duration != null || !free(m.range)) return@forEach
            val g = m.groupValues
            val min = when {
                g[1].isNotEmpty() -> g[1].toInt() * 60 + g[2].toInt()
                g[3].isNotEmpty() -> (g[3].replace(',', '.').toDouble() * 60).toInt()
                else -> g[4].toInt()
            }
            if (min in 1..720) { duration = min; take(m.range, TokenKind.DURATION, durationLabel(min)) }
        }

        var deadline: LocalDate? = null
        deadlineRe.findAll(text).forEach { m ->
            if (deadline == null && free(m.range)) {
                resolveDate(m.groupValues[1], today, allowBareAbbreviation = true)?.let { deadline = it; take(m.range, TokenKind.DEADLINE, "do $it") }
            }
        }
        var planned: LocalDate? = null
        dateRe.findAll(text).forEach { m ->
            if (planned == null && free(m.range)) {
                resolveDate(m.groupValues[1], today)?.let { planned = it; take(m.range, TokenKind.DATE, it.toString()) }
            }
        }
        var time: Pair<Int, Int>? = null
        timeRe.findAll(text).forEach { m ->
            if (time == null && free(m.range)) {
                val h = m.groupValues[1].toInt()
                val min = m.groupValues[2].toInt()
                if (h in 0..23 && min in 0..59) {
                    time = h to min
                    take(m.range, TokenKind.TIME, hhmm(h, min))
                }
            }
        }
        val dayToken = tokens.firstOrNull { it.kind == TokenKind.DATE }
        if (time == null && dayToken != null) {
            hourAfterDayRe.matchAt(text, dayToken.end)?.let { m ->
                val h = m.groupValues[1].toInt()
                if (h in 0..23 && free(m.range)) {
                    time = h to 0
                    take(m.range, TokenKind.TIME, hhmm(h, 0))
                }
            }
        }
        if (time == null && dayToken != null) {
            bareHourAfterDayRe.matchAt(text, dayToken.end)?.let { m ->
                val h = m.groupValues[1].toInt()
                val rest = text.substring(m.range.last + 1)
                val next = m.range.last + 1 + (rest.length - rest.trimStart().length)
                val ok = rest.isBlank() || tokens.any { it.kind == TokenKind.DURATION && it.start == next }
                if (ok && h in 0..23 && free(m.range)) {
                    time = h to 0
                    take(m.range, TokenKind.TIME, hhmm(h, 0))
                }
            }
        }
        var priority = 4
        priorityRe.findAll(text).firstOrNull { free(it.range) }?.let {
            priority = it.groupValues[1].toInt()
            take(it.range, TokenKind.PRIORITY, "p$priority")
        }
        var project: String? = null
        projectRe.findAll(text).firstOrNull { free(it.range) }?.let {
            project = it.groupValues[1]
            take(it.range, TokenKind.PROJECT, "#$project")
        }
        val tags = tagRe.findAll(text).filter { free(it.range) }.map {
            take(it.range, TokenKind.TAG, "@${it.groupValues[1]}")
            it.groupValues[1]
        }.toList()

        // A time without a day means today.
        if (time != null && planned == null) planned = today

        val title = buildString {
            text.forEachIndexed { i, c -> if (taken.none { i in it }) append(c) }
        }.replace(Regex("\\s+"), " ").trim().trim(',', ';').trim()

        return ParsedTask(
            title = title.ifEmpty { text.trim() },
            plannedDate = planned?.toString(),
            plannedTime = time?.let { hhmm(it.first, it.second) },
            deadline = deadline?.toString(),
            priority = priority,
            project = project,
            tags = tags,
            tokens = tokens.sortedBy { it.start },
            durationMin = duration,
        )
    }

    internal fun resolveDate(raw: String, today: LocalDate, allowBareAbbreviation: Boolean = false): LocalDate? {
        val s = raw.lowercase().replace(Regex("\\s+"), " ").trim()
        when (s) {
            "dziś", "dzis", "dzisiaj" -> return today
            "jutro" -> return today.plus(1, DateTimeUnit.DAY)
            "pojutrze" -> return today.plus(2, DateTimeUnit.DAY)
            "za tydzień", "za tydzien" -> return today.plus(1, DateTimeUnit.WEEK)
            "za miesiąc", "za miesiac" -> return today.plus(1, DateTimeUnit.MONTH)
        }
        Regex("za (\\d{1,3}) (\\p{L}+)").matchEntire(s)?.let { m ->
            val n = m.groupValues[1].toInt()
            val unit = m.groupValues[2]
            return when {
                unit.startsWith("d") -> today.plus(n, DateTimeUnit.DAY)
                unit.startsWith("t") -> today.plus(n, DateTimeUnit.WEEK)
                else -> today.plus(n, DateTimeUnit.MONTH)
            }
        }
        Regex("(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?").matchEntire(s)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val yRaw = m.groupValues[3]
            return runCatching {
                if (yRaw.isNotEmpty()) {
                    val y = yRaw.toInt().let { if (it < 100) 2000 + it else it }
                    LocalDate(y, mo, d)
                } else {
                    val thisYear = LocalDate(today.year, mo, d)
                    if (thisYear < today) LocalDate(today.year + 1, mo, d) else thisYear
                }
            }.getOrNull()
        }
        val prefixed = Regex("^(w|we|na) ").containsMatchIn(s)
        val word = s.replace(Regex("^(w|we|na) "), "")
        // Bare abbreviations ("pt", "sob") are too easy to hit by accident unless after "do"/"w".
        if (word in abbreviations && !prefixed && !allowBareAbbreviation) return null
        val day = days.entries.firstOrNull { word in it.value }?.key ?: return null
        // Same weekday as today means next week: "w piątek" said on Friday is a plan ahead.
        return (1..7).map { today.plus(it, DateTimeUnit.DAY) }.first { it.dayOfWeek == day }
    }
}
