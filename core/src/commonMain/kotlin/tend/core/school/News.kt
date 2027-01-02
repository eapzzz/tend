package tend.core.school

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable

@Serializable
enum class NewsKind { MARK, PROPOSAL, TEST, LESSON, LETTER, NOTICE, HOMEWORK, REMARK, ABSENCE, AGENDA }

/** Like in a list of changes of a program: added, different, taken away. */
@Serializable
enum class Sign { NEW, CHANGED, GONE }

/** Something that appeared in Librus; [about] is the id of the thing inside the diary. */
@Serializable
data class News(val id: String, val kind: NewsKind, val at: Long, val title: String, val body: String = "", val about: String? = null, val subjectId: String? = null, val seen: Boolean = false, val sign: Sign = Sign.NEW)

object DiaryNews {
    private const val KEEP = 120

    /**
     * What [new] has that [old] did not. The first diary ever is not news. A part that failed on
     * either side is skipped, so an outage never looks like a hundred new marks.
     */
    fun between(old: Diary?, new: Diary, at: Long, today: LocalDate): List<News> {
        if (old == null) return emptyList()
        val out = mutableListOf<News>()
        fun ok(section: String) = section !in new.failedSections
        fun add(kind: NewsKind, key: String, title: String, body: String = "", about: String? = null, subject: String? = null, sign: Sign = Sign.NEW) { out += News("$kind:$key", kind, at, title, body.trim().replace(Regex("\\s+"), " ").take(240), about, subject, sign = sign) }

        if (ok("grades")) {
            val was = old.grades.associateBy { it.id }
            for (m in new.grades) {
                val b = was[m.id]
                val subject = new.subject(m.subjectId)
                val category = new.gradeCategories[m.categoryId]
                val body = listOfNotNull(category?.name, category?.weight?.takeIf { it > 0 && m.ordinary && !new.ownAverages }?.let { "waga ${weight(it)}" }, m.comments.firstOrNull()).joinToString(" · ")
                when {
                    b == null && m.ordinary -> add(NewsKind.MARK, m.id, "$subject: ${m.value}", body, m.id, m.subjectId)
                    b == null -> official(m).let { (what, whole) -> add(NewsKind.PROPOSAL, m.id, "$subject: $what ${m.value}", whole, m.id, m.subjectId) }
                    b.value != m.value -> add(if (m.ordinary) NewsKind.MARK else NewsKind.PROPOSAL, "${m.id}:${m.value}", "$subject: ${m.value} zamiast ${b.value}", body, m.id, m.subjectId, Sign.CHANGED)
                }
            }
        }
        if (ok("homeworks")) {
            val was = old.homeworks.associateBy { it.id }
            val tests = Tests.all(new).associateBy { it.id }
            for (a in new.homeworks) {
                val b = was[a.id]
                val day = isoDay(a.date) ?: continue
                if (day < today || b != null && b.date == a.date) continue
                val t = tests[a.id]
                if (t != null) add(NewsKind.TEST, "${a.id}:${a.date}", (if (b != null) "Nowy termin" else t.kind) + ": " + new.subject(a.subjectId), listOf(if (b != null) "${t.kind}, ${whenIs(day, today)}" else whenIs(day, today), t.about).filter { it.isNotBlank() }.joinToString(" · "), a.id, a.subjectId, if (b != null) Sign.CHANGED else Sign.NEW)
                else add(NewsKind.AGENDA, "${a.id}:${a.date}", (new.homeworkCategories[a.categoryId] ?: "Terminarz") + if (b != null) ", nowy termin" else "", listOf(whenIs(day, today), a.content).filter { it.isNotBlank() }.joinToString(" · "), a.id, a.subjectId, if (b != null) Sign.CHANGED else Sign.NEW)
            }
        }
        if (ok("timetable")) for ((key, lessons) in new.timetable) {
            val day = isoDay(key) ?: continue
            // A week seen for the first time may already have changes: they are news too, unless nothing was known at all.
            if (day < today || old.timetable.isEmpty()) continue
            val was = old.timetable[key].orEmpty().filter { it.isCanceled || it.isSubstitution }.map(::change).toSet()
            // Two cancelled in a row are one thing to hear about.
            val rows = mutableListOf<List<DiaryLesson>>()
            for (l in lessons.filter { (it.isCanceled || it.isSubstitution) && change(it) !in was }.sortedBy { it.lessonNo ?: 99 }) {
                val p = rows.lastOrNull()?.last()
                if (p?.lessonNo != null && l.lessonNo == p.lessonNo + 1 && p.isCanceled == l.isCanceled && p.subjectId == l.subjectId && p.teacherId == l.teacherId && p.original?.subjectId == l.original?.subjectId) rows[rows.lastIndex] = rows.last() + l
                else rows += listOf(l)
            }
            for (row in rows) {
                val l = row.first()
                val no = l.lessonNo?.let { (if (row.size > 1) "$it–${row.last().lessonNo}" else "$it") + ". lekcja" } ?: hhmm(l.hourFrom).orEmpty()
                if (l.isCanceled) add(NewsKind.LESSON, "$key|${change(l)}", "Odwołane: ${new.subject(l.subjectId)}", "${whenIs(day, today)}, $no", key, l.subjectId, Sign.GONE)
                else add(NewsKind.LESSON, "$key|${change(l)}", "Zastępstwo: ${new.subject(l.subjectId)}", listOfNotNull("${whenIs(day, today)}, $no", l.original?.subjectId?.takeIf { it != l.subjectId }?.let { "zamiast: " + new.subject(it) }, new.teacher(l.teacherId)).joinToString(" · "), key, l.subjectId, Sign.CHANGED)
            }
        }
        if (ok("messages")) old.messages.map { it.id }.toSet().let { was -> new.messages.filter { it.id !in was && it.readDate == null }.forEach { add(NewsKind.LETTER, it.id, it.topic.ifBlank { "Wiadomość" }, new.person(it.senderName), it.id) } }
        if (ok("school_notices")) old.schoolNotices.map { it.id }.toSet().let { was -> new.schoolNotices.filter { it.id !in was && !it.wasRead }.forEach { add(NewsKind.NOTICE, it.id, it.subject.ifBlank { "Ogłoszenie" }, it.content, it.id) } }
        if (ok("homework_assignments")) old.homeworkAssignments.map { it.id }.toSet().let { was ->
            new.homeworkAssignments.filter { it.id !in was && (isoDay(it.dueDate) ?: today) >= today }.forEach { add(NewsKind.HOMEWORK, it.id, "Zadanie domowe: " + it.topic.ifBlank { "bez tematu" }, isoDay(it.dueDate)?.let { d -> "na " + whenIs(d, today) }.orEmpty(), it.id) }
        }
        if (ok("notes")) old.notes.map { it.id }.toSet().let { was -> new.notes.filter { it.id !in was }.forEach { add(NewsKind.REMARK, it.id, if (it.sentiment == "positive") "Pochwała" else "Uwaga", it.text, it.id) } }
        if (ok("attendances") && ok("attendance_types")) {
            val was = old.attendances.map { it.id }.toSet()
            new.attendances.filter { it.id !in was && new.attendanceTypes[it.typeId]?.isPresenceKind == false }.groupBy { it.date }.forEach { (date, these) ->
                val day = isoDay(date) ?: return@forEach
                val names = these.sortedBy { it.lessonNo ?: 0 }.map { a -> new.lessonSubjects[a.lessonId]?.let(new::subject) ?: a.lessonNo?.let { "$it. lekcja" } ?: "lekcja" }
                add(NewsKind.ABSENCE, these.joinToString(",") { it.id }, if (these.size == 1) "Nieobecność" else "Nieobecności: ${these.size}", whenIs(day, today) + " · " + names.joinToString(", "), date)
            }
        }
        return out
    }

    /** Newest first, each thing once, only the latest kept. */
    fun merge(known: List<News>, fresh: List<News>): List<News> = (fresh + known).distinctBy { it.id }.sortedByDescending { it.at }.take(KEEP)

    private fun change(l: DiaryLesson) = "${l.lessonNo ?: l.hourFrom}|${if (l.isCanceled) "off" else "sub"}|${l.subjectId}"

    private fun official(m: Mark) = when { m.isSemesterProposition -> "proponowana" to "na półrocze"; m.isFinalProposition -> "proponowana" to "na koniec roku"; m.isSemester -> "ocena" to "na półrocze"; else -> "ocena" to "na koniec roku" }

    private val days = listOf("poniedziałek", "wtorek", "środa", "czwartek", "piątek", "sobota", "niedziela")
    private val months = listOf("stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia", "września", "października", "listopada", "grudnia")
    fun whenIs(d: LocalDate, today: LocalDate): String = when (d) {
        today -> "dziś"
        today.plus(DatePeriod(days = 1)) -> "jutro"
        else -> (if (d < today.plus(DatePeriod(days = 7)) && d > today) days[d.dayOfWeek.ordinal] + " " else "") + "${d.day} ${months[d.month.ordinal]}"
    }

    /** The words of [n], found on [day], read on [today]: what was "jutro" then has a date by now. */
    fun told(n: News, day: LocalDate, today: LocalDate): String {
        if (day == today || n.kind !in setOf(NewsKind.TEST, NewsKind.AGENDA, NewsKind.LESSON, NewsKind.HOMEWORK, NewsKind.ABSENCE)) return n.body
        // Only Tend's own words: what follows the first dot is the teacher's.
        val own = n.body.substringBefore(" · ")
        return Regex("jutro|dziś").replace(own) { whenIs(if (it.value == "dziś") day else day.plus(DatePeriod(days = 1)), today) } + n.body.removePrefix(own)
    }

    fun weight(w: Double): String = if (w % 1.0 == 0.0) w.toInt().toString() else w.toString().replace('.', ',')
}

/**
 * How long to wait before asking Librus again. Denser than a fixed interval when news is likely and
 * far rarer when it is not, so a day costs Librus and the battery less than every 15 minutes would.
 */
object Polling {
    const val LESSONS = 10
    const val EVENING = 20
    const val FREE = 60
    const val NIGHT = 180

    fun minutes(d: Diary?, now: LocalDateTime): Int {
        val minute = now.hour * 60 + now.minute
        val morning = 6 * 60
        // At night rarely, but never past six: a lesson cancelled at dawn is worth knowing before leaving.
        if (minute >= 22 * 60) return minOf(NIGHT, 24 * 60 - minute + morning)
        if (minute < morning) return minOf(NIGHT, morning - minute).coerceAtLeast(5)
        val held = d?.held(now.date).orEmpty()
        if (held.isEmpty()) {
            // The evening before school is when plans and substitutions come.
            val tomorrow = now.date.plus(DatePeriod(days = 1))
            val before = if (d != null) d.held(tomorrow).isNotEmpty() else tomorrow.dayOfWeek !in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
            return if (before && minute >= 16 * 60) EVENING else FREE
        }
        val end = held.maxOf { tend.core.School.minutes(hhmm(it.hourTo)!!) }
        return if (minute <= end + 60) LESSONS else EVENING
    }
}
