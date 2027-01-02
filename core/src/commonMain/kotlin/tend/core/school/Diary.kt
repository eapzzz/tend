@file:OptIn(ExperimentalSerializationApi::class)

package tend.core.school

import kotlinx.datetime.LocalDate
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy

/** Reads what librus-synergia returns: its field names are snake_case, every id is a string here. */
val DiaryJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    explicitNulls = false
    coerceInputValues = true
    namingStrategy = JsonNamingStrategy.SnakeCase
}

@Serializable
data class Me(val displayName: String = "")

@Serializable
data class Mark(
    val id: String,
    val value: String,
    val categoryId: String? = null,
    val subjectId: String? = null,
    val semester: Int? = null,
    val addDate: String? = null,
    val isSemesterProposition: Boolean = false,
    val isFinalProposition: Boolean = false,
    val isSemester: Boolean = false,
    val isFinal: Boolean = false,
    val comments: List<String> = emptyList(),
    val teacherId: String? = null,
    /** The earlier mark this one corrects. */
    val improvesId: String? = null,
) {
    /** A day-to-day mark, not a proposed or given one for the report card. */
    val ordinary get() = !(isSemesterProposition || isFinalProposition || isSemester || isFinal)
}

@Serializable
data class MarkKind(val id: String, val name: String, val countToAverage: Boolean = true, val weight: Double = 1.0)

@Serializable
data class PointMark(
    val id: String, val value: String, val subjectId: String? = null, val points: Double? = null, val maxPoints: Double? = null,
    val category: String? = null, val weight: Double? = null, val countsToAverage: Boolean = true, val semester: Int? = null,
    val addDate: String? = null, val teacherId: String? = null, val comments: List<String> = emptyList(),
)

@Serializable
data class TextMark(
    val id: String, val value: String, val subjectId: String? = null, val category: String? = null,
    val teacherId: String? = null, val date: String? = null, val addDate: String? = null, val semester: Int? = null,
)

@Serializable
data class DescriptiveMark(
    val id: String, val value: String, val subjectId: String? = null, val skill: String? = null, val addDate: String? = null,
    val teacherId: String? = null, val semester: Int? = null, val comments: List<String> = emptyList(),
)

@Serializable
data class Remark(val id: String, val text: String = "", val categoryId: String? = null, val teacherId: String? = null, val date: String? = null, val sentiment: String? = null)

@Serializable
data class BehaviourMark(
    val id: String, val display: String = "", val name: String? = null, val semester: Int? = null,
    val addDate: String? = null, val teacherId: String? = null, val text: String = "",
)

@Serializable
data class Presence(val id: String, val lessonId: String? = null, val lessonNo: Int? = null, val date: String? = null, val semester: Int? = null, val typeId: String? = null)

@Serializable
data class PresenceKind(val id: String, val name: String, val isPresenceKind: Boolean = true, val isExcusedAbsence: Boolean = false)

@Serializable
data class OriginalLesson(
    val date: String? = null, val lessonNo: Int? = null, val hourFrom: String? = null, val hourTo: String? = null,
    val subjectId: String? = null, val teacherId: String? = null, val classroomId: String? = null,
)

@Serializable
data class DiaryLesson(
    val lessonNo: Int? = null,
    val hourFrom: String? = null,
    val hourTo: String? = null,
    val subjectId: String? = null,
    val teacherId: String? = null,
    val classroomId: String? = null,
    val isCanceled: Boolean = false,
    val isSubstitution: Boolean = false,
    val original: OriginalLesson? = null,
    val substitutionNote: String? = null,
    val roomChanged: Boolean = false,
)

/** An entry of "terminarz": tests, trips, meetings. */
@Serializable
data class AgendaItem(val id: String, val date: String? = null, val content: String = "", val categoryId: String? = null, val subjectId: String? = null, val timeFrom: String? = null)

@Serializable
data class DiaryFile(val id: String, val filename: String? = null)

@Serializable
data class HomeworkItem(
    val id: String, val topic: String = "", val text: String = "", val teacherId: String? = null, val date: String? = null,
    val dueDate: String? = null, val categoryId: String? = null, val lessonId: String? = null, val attachments: List<DiaryFile> = emptyList(),
)

@Serializable
data class Notice(
    val id: String, val subject: String = "", val content: String = "", val startDate: String? = null, val endDate: String? = null,
    val creationDate: String? = null, val wasRead: Boolean = false,
)

@Serializable
data class LuckyNumber(val number: Int, val day: String? = null)

@Serializable
data class Letter(
    val id: String, val senderName: String = "", val topic: String = "", val content: String = "", val sendDate: String? = null,
    val readDate: String? = null, val hasAttachment: Boolean = false, val mailbox: String = "inbox", val receiverName: String? = null,
)

/** A whole message; asking Librus for it marks it read there. */
@Serializable
data class FullLetter(
    val id: String, val mailbox: String = "inbox", val senderName: String = "", val topic: String = "", val content: String = "",
    val sendDate: String? = null, val readDate: String? = null, val attachments: List<DiaryFile> = emptyList(), val noReply: Boolean = false,
)

@Serializable
data class Recipient(val accountId: String, val name: String, val group: String = "", val groupName: String = "", val subjects: List<String> = emptyList())

@Serializable
data class LessonTopic(
    val id: String, val topic: String = "", val date: String? = null, val lessonNo: Int? = null, val lessonId: String? = null,
    val isTrip: Boolean = false, val teacherId: String? = null, val subjectId: String? = null,
)

@Serializable
data class FreeDay(val id: String, val name: String = "", val dateFrom: String, val dateTo: String, val lessonNoFrom: Int? = null, val lessonNoTo: Int? = null) {
    val wholeDay get() = lessonNoFrom == null && lessonNoTo == null
    fun covers(day: LocalDate) = dateFrom.take(10) <= day.toString() && day.toString() <= dateTo.take(10)
}

/** One slot of the plan that repeats every week; [dayOfWeek] 1 is Monday. */
@Serializable
data class StandingLesson(
    val id: String, val dayOfWeek: Int, val lessonNo: Int? = null, val dateFrom: String? = null, val dateTo: String? = null,
    val classroom: String? = null, val subjectId: String? = null,
) {
    fun validOn(day: LocalDate): Boolean = day.toString().let { d -> (dateFrom == null || dateFrom.take(10) <= d) && (dateTo == null || d <= dateTo.take(10)) }
}

@Serializable
data class Justification(
    val id: String, val status: String = "", val message: String = "", val posted: String? = null, val dateFrom: String? = null,
    val dateTo: String? = null, val isAccepted: Boolean = false, val isRejected: Boolean = false,
)

@Serializable
data class SchoolClass(
    val displayName: String = "", val tutorId: String? = null, val beginSchoolYear: String? = null,
    val endFirstSemester: String? = null, val endSchoolYear: String? = null,
)

@Serializable
data class SchoolInfo(val name: String = "", val town: String? = null)

@Serializable
data class Grading(val plusValue: Double = 0.5, val minusValue: Double = 0.25, val countZero: Boolean = false)

/** Everything Librus knows about one student, as of one moment. */
@Serializable
data class Diary(
    val me: Me = Me(),
    val studentNumber: Int? = null,
    val grades: List<Mark> = emptyList(),
    val gradeCategories: Map<String, MarkKind> = emptyMap(),
    val notes: List<Remark> = emptyList(),
    val attendances: List<Presence> = emptyList(),
    val attendanceTypes: Map<String, PresenceKind> = emptyMap(),
    /** ISO date to its lessons. */
    val timetable: Map<String, List<DiaryLesson>> = emptyMap(),
    val homeworks: List<AgendaItem> = emptyList(),
    val schoolNotices: List<Notice> = emptyList(),
    val luckyNumber: LuckyNumber? = null,
    val subjects: Map<String, String> = emptyMap(),
    val teachers: Map<String, String> = emptyMap(),
    val classrooms: Map<String, String> = emptyMap(),
    val messagesAvailable: Boolean = false,
    val unreadMessageCount: Int = 0,
    val messages: List<Letter> = emptyList(),
    val sentMessages: List<Letter> = emptyList(),
    val school: SchoolInfo? = null,
    val schoolClass: SchoolClass? = null,
    val freeDays: List<FreeDay> = emptyList(),
    val homeworkCategories: Map<String, String> = emptyMap(),
    val noteCategories: Map<String, String> = emptyMap(),
    val homeworkAssignments: List<HomeworkItem> = emptyList(),
    val behaviourGrades: List<BehaviourMark> = emptyList(),
    val descriptiveGrades: List<DescriptiveMark> = emptyList(),
    val pointGrades: List<PointMark> = emptyList(),
    val textGrades: List<TextMark> = emptyList(),
    val gradingSystem: Grading = Grading(),
    val justifications: List<Justification> = emptyList(),
    val lessonTopics: List<LessonTopic> = emptyList(),
    val lessonSubjects: Map<String, String> = emptyMap(),
    val standingTimetable: List<StandingLesson> = emptyList(),
    /** Parts Librus did not give this time; their fields say nothing. */
    val failedSections: Set<String> = emptySet(),
) {
    /**
     * A school that keeps no averages marks every kind of mark as not counting. Then there is nothing
     * of Librus's to repeat and Tend counts on its own.
     */
    val ownAverages: Boolean by lazy { grades.any { it.ordinary } && grades.none { it.ordinary && gradeCategories[it.categoryId]?.countToAverage != false } }
    /** Marks that a later one has corrected. */
    val corrected: Set<String> by lazy { grades.mapNotNull { it.improvesId }.toSet() }

    fun subject(id: String?): String = id?.let { subjects[it] } ?: "Inne"
    /** A name from Wiadomości the way the rest of the diary writes it: there the surname may come first. */
    fun person(name: String): String {
        fun words(s: String) = s.lowercase().split(Regex("[\\s,]+")).filter { it.isNotBlank() }.toSet()
        return words(name).let { w -> teachers.values.firstOrNull { words(it) == w } } ?: name.trim()
    }

    fun teacher(id: String?): String? = id?.let { teachers[it] }
    fun room(id: String?): String? = id?.let { classrooms[it] }

    /** The lessons of [day], in order. */
    fun lessons(day: LocalDate): List<DiaryLesson> = timetable[day.toString()].orEmpty().sortedWith(compareBy({ hhmm(it.hourFrom) ?: "99" }, { it.lessonNo ?: 99 }))

    /** Lessons that take place on [day]. */
    fun held(day: LocalDate): List<DiaryLesson> = lessons(day).filter { !it.isCanceled && it.hourFrom != null && it.hourTo != null }

    fun freeDay(day: LocalDate): FreeDay? = freeDays.firstOrNull { it.wholeDay && it.covers(day) }

    /**
     * Takes over what a quick check brought. It asks for less than a full read, so everything it did
     * not ask for, and everything that failed, stays as it was; comments on marks stay too.
     */
    fun with(quick: Diary): Diary {
        val lost = quick.failedSections
        fun ok(section: String) = section !in lost
        val said = grades.associate { it.id to it.comments }
        return copy(
            grades = if (ok("grades")) quick.grades.map { g -> if (g.comments.isEmpty()) g.copy(comments = said[g.id].orEmpty()) else g } else grades,
            notes = if (ok("notes")) quick.notes else notes,
            attendances = if (ok("attendances")) quick.attendances else attendances,
            attendanceTypes = attendanceTypes + quick.attendanceTypes,
            timetable = timetable + quick.timetable,
            homeworks = if (ok("homeworks")) quick.homeworks else homeworks,
            schoolNotices = if (ok("school_notices")) quick.schoolNotices else schoolNotices,
            subjects = subjects + quick.subjects,
            messages = if (ok("messages")) quick.messages else messages,
            unreadMessageCount = if (ok("unread_messages_by_mailbox")) quick.unreadMessageCount else unreadMessageCount,
            messagesAvailable = if (ok("messages")) quick.messagesAvailable else messagesAvailable,
        )
    }

    /** A full read that failed in places keeps what was known there. */
    fun mendedBy(old: Diary?): Diary {
        if (old == null || failedSections.isEmpty()) return copy(timetable = old?.timetable.orEmpty() + timetable, sentMessages = sentMessages.ifEmpty { old?.sentMessages.orEmpty() })
        fun lost(section: String) = section in failedSections
        return copy(
            grades = if (lost("grades")) old.grades else grades,
            gradeCategories = gradeCategories.ifEmpty { old.gradeCategories },
            notes = if (lost("notes")) old.notes else notes,
            attendances = if (lost("attendances")) old.attendances else attendances,
            attendanceTypes = attendanceTypes.ifEmpty { old.attendanceTypes },
            timetable = old.timetable + timetable,
            homeworks = if (lost("homeworks")) old.homeworks else homeworks,
            schoolNotices = if (lost("school_notices")) old.schoolNotices else schoolNotices,
            luckyNumber = luckyNumber ?: old.luckyNumber,
            subjects = subjects.ifEmpty { old.subjects },
            teachers = teachers.ifEmpty { old.teachers },
            classrooms = classrooms.ifEmpty { old.classrooms },
            messages = if (lost("messages")) old.messages else messages,
            sentMessages = sentMessages.ifEmpty { old.sentMessages },
            unreadMessageCount = if (lost("unread_messages_by_mailbox")) old.unreadMessageCount else unreadMessageCount,
            school = school ?: old.school,
            schoolClass = schoolClass ?: old.schoolClass,
            freeDays = freeDays.ifEmpty { old.freeDays },
            homeworkCategories = homeworkCategories.ifEmpty { old.homeworkCategories },
            noteCategories = noteCategories.ifEmpty { old.noteCategories },
            homeworkAssignments = if (lost("homework_assignments")) old.homeworkAssignments else homeworkAssignments,
            behaviourGrades = if (lost("behaviour_grades")) old.behaviourGrades else behaviourGrades,
            descriptiveGrades = if (lost("descriptive_grades")) old.descriptiveGrades else descriptiveGrades,
            pointGrades = if (lost("point_grades")) old.pointGrades else pointGrades,
            textGrades = if (lost("text_grades")) old.textGrades else textGrades,
            justifications = if (lost("justifications")) old.justifications else justifications,
            lessonTopics = lessonTopics.ifEmpty { old.lessonTopics },
            lessonSubjects = lessonSubjects.ifEmpty { old.lessonSubjects },
            standingTimetable = standingTimetable.ifEmpty { old.standingTimetable },
        )
    }
}

internal fun isoDay(s: String?): LocalDate? = s?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/** "08:00:00" and "8:00" both become "08:00". */
fun hhmm(s: String?): String? = s?.split(":")?.takeIf { it.size >= 2 }?.let { it[0].padStart(2, '0') + ":" + it[1].take(2).padStart(2, '0') }
