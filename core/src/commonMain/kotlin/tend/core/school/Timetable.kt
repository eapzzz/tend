package tend.core.school

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import tend.core.School
import tend.core.foldPl

/** How a lesson differs from the plan that repeats every week. */
enum class Twist { OFF, SWAP, ROOM }

/** Neighbouring lessons of one subject with one teacher in one room: two in a row are one thing to be at. */
data class Block(val lessons: List<DiaryLesson>, val twist: Twist?, val test: TestAhead? = null) {
    val first get() = lessons.first()
    val subjectId get() = first.subjectId
    /** Minutes from midnight. */
    val from get() = School.minutes(hhmm(first.hourFrom)!!)
    val to get() = School.minutes(hhmm(lessons.last().hourTo)!!)
    /** What should have been here, when that is another subject. */
    val instead get() = first.original?.subjectId?.takeIf { it != first.subjectId }
    /** "7" or "5–6". */
    val numbers: String? get() = lessons.mapNotNull { it.lessonNo }.takeIf { it.isNotEmpty() }?.let { if (it.first() == it.last()) "${it.first()}" else "${it.first()}–${it.last()}" }
}

/** A day that goes differently. [start] and [end] are minutes, only when they moved. */
data class DayChange(val date: LocalDate, val blocks: List<Block>, val start: Int?, val end: Int?)

object Timetable {
    fun twist(l: DiaryLesson): Twist? = if (l.isCanceled) Twist.OFF else if (l.isSubstitution) Twist.SWAP else if (l.roomChanged) Twist.ROOM else null

    fun blocks(d: Diary, day: LocalDate): List<Block> {
        val out = mutableListOf<Block>()
        for (l in d.lessons(day)) {
            if (hhmm(l.hourFrom) == null || hhmm(l.hourTo) == null) continue
            val b = out.lastOrNull()
            if (b != null && b.twist == twist(l) && b.first.let { it.subjectId == l.subjectId && it.teacherId == l.teacherId && it.classroomId == l.classroomId && it.original?.subjectId == l.original?.subjectId } && l.subjectId != null)
                out[out.lastIndex] = b.copy(lessons = b.lessons + l)
            else out += Block(listOf(l), twist(l))
        }
        for (t in Tests.on(d, day)) {
            val at = t.time?.let(School::minutes)
            val fits = out.indices.filter { out[it].twist != Twist.OFF && out[it].test == null && t.subjectId != null && out[it].subjectId == t.subjectId }
            val i = fits.firstOrNull { at != null && at in out[it].from until out[it].to } ?: fits.firstOrNull() ?: continue
            out[i] = out[i].copy(test = t)
        }
        return out
    }

    /** Tests of [day] that no lesson of it can carry. */
    fun loose(d: Diary, day: LocalDate): List<TestAhead> = blocks(d, day).mapNotNull { it.test?.id }.toSet().let { on -> Tests.on(d, day).filter { it.id !in on } }

    /** The days that go differently, from [from] on for [days] days. */
    fun changes(d: Diary, from: LocalDate, days: Int = 7): List<DayChange> = (0 until days).mapNotNull { n ->
        val day = from.plus(DatePeriod(days = n))
        if (d.freeDay(day) != null) return@mapNotNull null
        val all = blocks(d, day)
        val odd = all.filter { it.twist != null }.ifEmpty { return@mapNotNull null }
        val held = all.filter { it.twist != Twist.OFF }
        DayChange(day, odd, held.firstOrNull()?.from?.takeIf { it > all.first().from }, held.maxOfOrNull { it.to }?.takeIf { it < all.maxOf { b -> b.to } })
    }

    private val whole = listOf("wychowanie fiz" to "WF", "zajecia z wychowawc" to "Wychow.", "godzina wychowawcz" to "Wychow.", "wiedza o spol" to "WOS")
    private val said = setOf("jezyk", "aplikacje", "edukacja", "podstawy", "zajecia", "elementy")

    /** A subject's name for a narrow column: the word that tells it apart, cut where a person would cut it. */
    fun short(name: String): String {
        val n = name.trim()
        whole.firstOrNull { n.foldPl().startsWith(it.first) }?.let { return it.second }
        val words = n.split(' ').filter { it.isNotBlank() }
        val w = (if (words.size > 1 && words[0].foldPl() in said) words[1] else words.firstOrNull() ?: n).replaceFirstChar { it.uppercase() }
        if (w.length <= 9) return w
        val cut = (6 downTo 4).firstOrNull { w[it - 1].toString().foldPl() !in "aeiouy" } ?: 6
        return w.take(cut) + "."
    }
}
