package tend.core.school

import kotlinx.datetime.LocalDate
import tend.core.DayFeed
import tend.core.Exam
import tend.core.Lesson
import tend.core.LessonChange
import tend.core.SchoolDay

/** An announced test; a short one is a "kartkówka". */
data class TestAhead(val id: String, val date: LocalDate, val subjectId: String?, val kind: String, val short: Boolean, val about: String, val time: String?)

/** A topic to go through; [missed] when the student was not at (one of) its lessons. */
data class Revise(val topic: String, val dates: List<LocalDate>, val missed: Boolean)

/** [since] is the previous test of the subject, or null when this is the first one. */
data class Material(val since: LocalDate?, val topics: List<Revise>, val more: Int)

object Tests {
    private val named = Regex("sprawdzian|praca\\s+klasowa|kartków|egzamin|diagnoz|quiz", RegexOption.IGNORE_CASE)
    /** In free text "egzamin" is mostly somebody else's, so it counts only as a category. */
    private val told = Regex("sprawdzian|praca\\s+klasowa|kartków|quiz", RegexOption.IGNORE_CASE)
    private val quiz = Regex("kartków|quiz", RegexOption.IGNORE_CASE)
    private const val MOST = 25

    fun isTest(d: Diary, a: AgendaItem): Boolean = d.homeworkCategories[a.categoryId]?.let { named.containsMatchIn(it) } == true || told.containsMatchIn(a.content)

    private fun test(d: Diary, a: AgendaItem): TestAhead? {
        val day = isoDay(a.date) ?: return null
        if (!isTest(d, a)) return null
        val category = d.homeworkCategories[a.categoryId]?.takeIf { named.containsMatchIn(it) }
        val short = quiz.containsMatchIn(category ?: a.content)
        return TestAhead(a.id, day, a.subjectId, if (short) "Kartkówka" else if (category?.contains("klasow", true) == true) "Praca klasowa" else "Sprawdzian", short, a.content.trim().replace(Regex("\\s+"), " "), hhmm(a.timeFrom)?.takeIf { it != "00:00" })
    }

    fun all(d: Diary): List<TestAhead> = d.homeworks.mapNotNull { test(d, it) }.sortedBy { it.date }
    fun ahead(d: Diary, today: LocalDate): List<TestAhead> = all(d).filter { it.date >= today }
    fun on(d: Diary, day: LocalDate): List<TestAhead> = all(d).filter { it.date == day }

    /** What was taught in the subject since its previous test. */
    fun material(d: Diary, t: TestAhead): Material {
        val subject = t.subjectId ?: return Material(null, emptyList(), 0)
        val since = all(d).filter { it.subjectId == subject && it.date < t.date }.maxOfOrNull { it.date }
        val missed = Attendance.records(d).filter { it.came == Came.ABSENT || it.came == Came.EXCUSED }.map { it.date to it.lessonNo }.toSet()
        val topics = d.lessonTopics.mapNotNull { l -> isoDay(l.date)?.let { it to l } }
            .filter { (day, l) -> l.subjectId == subject && !l.isTrip && l.topic.isNotBlank() && day < t.date && (since == null || day > since) }
            .groupBy { it.second.topic.trim().lowercase() }
            .map { (_, same) -> Revise(same.first().second.topic.trim(), same.map { it.first }.distinct().sorted(), same.any { (day, l) -> day to l.lessonNo in missed }) }
            .sortedBy { it.dates.first() }
        return Material(since, topics.takeLast(MOST), (topics.size - MOST).coerceAtLeast(0))
    }
}

/** The plan reads school as [DayFeed], whoever brings it. */
object Feeds {
    private val pe = Regex("wychowanie fizyczne|^wf$|^w-f$", RegexOption.IGNORE_CASE)

    fun of(d: Diary, at: Long, withoutPe: Boolean): DayFeed {
        val tests = Tests.all(d)
        fun keeps(subjectId: String?) = !withoutPe || !pe.containsMatchIn(d.subject(subjectId).trim())
        val days = d.timetable.keys.sorted().mapNotNull { key ->
            val day = isoDay(key) ?: return@mapNotNull null
            if (d.freeDay(day) != null) return@mapNotNull null
            val lessons = d.lessons(day).filter { keeps(it.subjectId) }.mapNotNull { l ->
                val test = tests.firstOrNull { it.date == day && it.subjectId != null && it.subjectId == l.subjectId }
                Lesson(
                    hhmm(l.hourFrom) ?: return@mapNotNull null, hhmm(l.hourTo) ?: return@mapNotNull null, d.subject(l.subjectId), d.room(l.classroomId),
                    when { l.isCanceled -> LessonChange.CANCELLED; l.isSubstitution -> LessonChange.SUBSTITUTION; else -> null },
                    test?.let { if (it.about.isBlank()) it.kind else "${it.kind}: ${it.about}" },
                )
            }
            if (lessons.isEmpty()) null else SchoolDay(key, lessons)
        }
        return DayFeed("ok", at, days, tests.map { Exam(it.date.toString(), it.kind, d.subject(it.subjectId), it.about, it.time) })
    }
}
