package tend.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import kotlinx.serialization.Serializable

@Serializable
data class Token(val start: Int, val end: Int, val kind: TokenKind, val label: String)

@Serializable
enum class TokenKind { DATE, TIME, DEADLINE, PRIORITY, PROJECT, TAG }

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
)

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
    private val dateCore = "dziś|dzis|dzisiaj|jutro|pojutrze|za\\s+tydzień|za\\s+tydzien|za\\s+miesiąc|za\\s+miesiac|" +
        "za\\s+\\d{1,3}\\s+(?:$UNIT)|\\d{1,2}[./]\\d{1,2}(?:[./]\\d{2,4})?|(?:(?:w|we|na)\\s+)?(?:$dayAlternation)"

    private val deadlineRe = Regex("$B(?:do|deadline)\\s+($dateCore)$E", flags)
    private val dateRe = Regex("$B($dateCore)$E", flags)
    private val timeRe = Regex("$B(?:(?:o|na)\\s+)?(\\d{1,2}):(\\d{2})$E", flags)

    // "o 17" only right after a recognised day ("jutro o 17"); alone it is too ambiguous ("o 3 sprawach").
    private val hourAfterDayRe = Regex("\\s+o\\s+(\\d{1,2})$E", flags)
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
        var time: LocalTime? = null
        timeRe.findAll(text).forEach { m ->
            if (time == null && free(m.range)) {
                val h = m.groupValues[1].toInt()
                val min = m.groupValues[2].toInt()
                if (h in 0..23 && min in 0..59) {
                    time = LocalTime.of(h, min)
                    take(m.range, TokenKind.TIME, "%02d:%02d".format(h, min))
                }
            }
        }
        val dayToken = tokens.firstOrNull { it.kind == TokenKind.DATE }
        if (time == null && dayToken != null) {
            hourAfterDayRe.matchAt(text, dayToken.end)?.let { m ->
                val h = m.groupValues[1].toInt()
                if (h in 0..23 && free(m.range)) {
                    time = LocalTime.of(h, 0)
                    take(m.range, TokenKind.TIME, "%02d:00".format(h))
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
            plannedTime = time?.let { "%02d:%02d".format(it.hour, it.minute) },
            deadline = deadline?.toString(),
            priority = priority,
            project = project,
            tags = tags,
            tokens = tokens.sortedBy { it.start },
        )
    }

    internal fun resolveDate(raw: String, today: LocalDate, allowBareAbbreviation: Boolean = false): LocalDate? {
        val s = raw.lowercase().replace(Regex("\\s+"), " ").trim()
        when (s) {
            "dziś", "dzis", "dzisiaj" -> return today
            "jutro" -> return today.plusDays(1)
            "pojutrze" -> return today.plusDays(2)
            "za tydzień", "za tydzien" -> return today.plusWeeks(1)
            "za miesiąc", "za miesiac" -> return today.plusMonths(1)
        }
        Regex("za (\\d{1,3}) (\\p{L}+)").matchEntire(s)?.let { m ->
            val n = m.groupValues[1].toLong()
            val unit = m.groupValues[2]
            return when {
                unit.startsWith("d") -> today.plusDays(n)
                unit.startsWith("t") -> today.plusWeeks(n)
                else -> today.plusMonths(n)
            }
        }
        Regex("(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?").matchEntire(s)?.let { m ->
            val d = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val yRaw = m.groupValues[3]
            return runCatching {
                if (yRaw.isNotEmpty()) {
                    val y = yRaw.toInt().let { if (it < 100) 2000 + it else it }
                    LocalDate.of(y, mo, d)
                } else {
                    val thisYear = LocalDate.of(today.year, mo, d)
                    if (thisYear.isBefore(today)) thisYear.plusYears(1) else thisYear
                }
            }.getOrNull()
        }
        val prefixed = Regex("^(w|we|na) ").containsMatchIn(s)
        val word = s.replace(Regex("^(w|we|na) "), "")
        // Bare abbreviations ("pt", "sob") are too easy to hit by accident unless after "do"/"w".
        if (word in abbreviations && !prefixed && !allowBareAbbreviation) return null
        val day = days.entries.firstOrNull { word in it.value }?.key ?: return null
        // Same weekday as today means next week: "w piątek" said on Friday is a plan ahead.
        return today.with(TemporalAdjusters.next(day))
    }
}
