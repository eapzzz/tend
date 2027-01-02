package tend.core.school

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus

enum class Came { PRESENT, LATE, EXCUSED, ABSENT, AWAY }

/** One lesson's record. */
data class CameTo(val date: LocalDate, val lessonNo: Int?, val subjectId: String?, val came: Came, val name: String)

data class Tally(val held: Int = 0, val absent: Int = 0, val excused: Int = 0, val late: Int = 0) {
    /** Share of lessons the student was at; being late is being there. */
    val share: Float? get() = if (held > 0) (held - absent) / held.toFloat() else null
    val unexcused get() = absent - excused
}

/**
 * How many lessons of a subject can still be missed in a semester before it is more than half of
 * them, when the school may leave the subject unclassified. An estimate: what is still to come is
 * counted from the known weeks and then from the repeating plan, without days off.
 */
data class Budget(val subjectId: String, val name: String, val held: Int, val absent: Int, val remaining: Int) {
    val allowed get() = (held + remaining) / 2
    val left get() = allowed - absent
}

object Attendance {
    fun came(k: PresenceKind): Came = when {
        k.isPresenceKind && "spóźn" in k.name.lowercase() -> Came.LATE
        // "Zwolnienie" and school trips: nobody counts them against the student.
        k.isPresenceKind && "zwoln" in k.name.lowercase() -> Came.AWAY
        k.isPresenceKind -> Came.PRESENT
        k.isExcusedAbsence -> Came.EXCUSED
        else -> Came.ABSENT
    }

    fun records(d: Diary, semester: Int? = null): List<CameTo> = d.attendances.mapNotNull { a ->
        val k = d.attendanceTypes[a.typeId] ?: return@mapNotNull null
        val day = isoDay(a.date) ?: return@mapNotNull null
        if (semester != null && a.semester != null && a.semester != semester) return@mapNotNull null
        CameTo(day, a.lessonNo, d.lessonSubjects[a.lessonId], came(k), k.name)
    }.sortedWith(compareByDescending<CameTo> { it.date }.thenBy { it.lessonNo ?: 0 })

    fun tally(records: List<CameTo>) = Tally(
        records.size, records.count { it.came == Came.ABSENT || it.came == Came.EXCUSED }, records.count { it.came == Came.EXCUSED }, records.count { it.came == Came.LATE },
    )

    /** First day (if known) and last day of [semester], null being the whole year. */
    fun term(d: Diary, semester: Int?): Pair<LocalDate?, LocalDate>? {
        val c = d.schoolClass ?: return null
        val start = isoDay(c.beginSchoolYear)
        val half = isoDay(c.endFirstSemester)
        val end = isoDay(c.endSchoolYear)
        return when (semester) {
            1 -> half?.let { start to it }
            2 -> if (half == null || end == null) null else half.plus(DatePeriod(days = 1)) to end
            else -> end?.let { start to it }
        }
    }

    /** The semester worth opening: the new one only once somebody has checked who is there. */
    fun latest(d: Diary, today: LocalDate): Int = Marks.semester(d, today).let { s -> if (s == 2 && records(d, 2).isEmpty()) 1 else s }

    /**
     * Every subject of [semester], null being the whole year, fewest left first. Null when its dates
     * are unknown, or the repeating plan is while some of it is still ahead.
     */
    fun budget(d: Diary, today: LocalDate, semester: Int?): List<Budget>? {
        val (start, end) = term(d, semester) ?: return null
        val over = today >= end
        if (d.standingTimetable.isEmpty() && !over) return null
        val held = HashMap<String, Int>(); val absent = HashMap<String, Int>(); val ahead = HashMap<String, Int>()
        for (r in records(d)) {
            val s = r.subjectId ?: continue
            if (r.date > today || r.date > end || start != null && r.date < start) continue
            held[s] = (held[s] ?: 0) + 1
            if (r.came == Came.ABSENT || r.came == Came.EXCUSED) absent[s] = (absent[s] ?: 0) + 1
        }
        // A subject that left the plan has nothing to estimate.
        val planned = if (over) held.keys else d.standingTimetable.filter { it.dateTo == null || it.dateTo.take(10) >= today.toString() }.mapNotNull { it.subjectId }.toSet() +
            d.timetable.values.flatten().mapNotNull { it.subjectId }
        var day = today.plus(DatePeriod(days = 1)).let { if (start != null && it < start) start else it }
        var guard = 0
        while (day <= end && guard++ < 400) {
            eachLesson(d, day) { s -> ahead[s] = (ahead[s] ?: 0) + 1 }
            day = day.plus(DatePeriod(days = 1))
        }
        return (held.keys + ahead.keys).filter { it in planned && it in d.subjects }
            .map { Budget(it, d.subject(it), held[it] ?: 0, absent[it] ?: 0, ahead[it] ?: 0) }
            .sortedWith(compareBy({ it.left }, { it.name }))
    }

    /** What the student misses, by day of the week (1 is Monday) and number of the lesson. */
    fun habits(records: List<CameTo>): Map<Pair<Int, Int>, Tally> =
        records.filter { it.lessonNo != null }.groupBy { it.date.dayOfWeek.isoDayNumber to it.lessonNo!! }.mapValues { tally(it.value) }

    /** School days in a row, up to the last one, without a lesson missed. */
    fun streak(records: List<CameTo>): Int =
        records.groupBy { it.date }.toList().sortedByDescending { it.first }.takeWhile { (_, day) -> day.none { it.came == Came.ABSENT || it.came == Came.EXCUSED } }.size

    /** Subjects of the lessons expected on [day]: the real timetable where it is known, else the repeating plan. */
    private fun eachLesson(d: Diary, day: LocalDate, each: (String) -> Unit) {
        val free = d.freeDays.filter { it.covers(day) }
        if (free.any { it.wholeDay }) return
        fun off(no: Int?) = no != null && free.any { f -> no in (f.lessonNoFrom ?: f.lessonNoTo!!)..(f.lessonNoTo ?: f.lessonNoFrom!!) }
        val known = d.timetable[day.toString()]
        if (known != null) known.forEach { l -> if (!l.isCanceled && !off(l.lessonNo)) l.subjectId?.let(each) }
        else d.standingTimetable.forEach { l -> if (l.dayOfWeek == day.dayOfWeek.isoDayNumber && l.validOn(day) && !off(l.lessonNo)) l.subjectId?.let(each) }
    }

    /** Lessons of a subject after [today] and before [day]. */
    fun lessonsBefore(d: Diary, subjectId: String, today: LocalDate, day: LocalDate): Int {
        var n = 0
        var at = today.plus(DatePeriod(days = 1))
        while (at < day) { eachLesson(d, at) { if (it == subjectId) n++ }; at = at.plus(DatePeriod(days = 1)) }
        return n
    }
}
