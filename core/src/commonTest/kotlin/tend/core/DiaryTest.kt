package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import tend.core.school.*

class DiaryTest {
    private val today = LocalDate(2026, 11, 18) // Wednesday
    private val kinds = mapOf("1" to MarkKind("1", "Sprawdzian", true, 3.0), "2" to MarkKind("2", "Aktywność", true, 1.0), "3" to MarkKind("3", "Informacja", false, 5.0))
    private fun mark(id: String, v: String, kind: String? = "2", semester: Int = 1, date: String = "2026-10-01") = Mark(id, v, kind, "10", semester, date)
    private fun diary(vararg m: Mark) = Diary(grades = m.toList(), gradeCategories = kinds, subjects = mapOf("10" to "Fizyka", "11" to "Wychowanie fizyczne"), schoolClass = SchoolClass("1a", null, "2026-09-01", "2027-01-22", "2027-06-25"))

    @Test fun readsWhatTheLibraryReturns() {
        val d = DiaryJson.decodeFromString<Diary>("""{"me":{"account_id":"5","display_name":"Ala Kot"},"grades":[{"id":"1","value":"4+","category_id":"1","subject_id":"10","semester":1,"add_date":"2026-10-01 09:00:00","is_semester_proposition":false,"comments":["dobrze"],"improves_id":null}],
            "grade_categories":{"1":{"id":"1","name":"Sprawdzian","count_to_average":true,"weight":3}},"timetable":{"2026-11-18":[{"lesson_no":1,"hour_from":"08:00:00","hour_to":"08:45:00","subject_id":"10","is_canceled":true,"teacher_ids":["4"]}]},"failed_sections":["notes"],"new_field":1}""")
        assertEquals("Ala Kot", d.me.displayName)
        assertEquals("dobrze", d.grades.single().comments.single())
        assertEquals(3.0, d.gradeCategories["1"]!!.weight)
        assertTrue(d.lessons(today).single().isCanceled)
        assertEquals(setOf("notes"), d.failedSections)
    }

    @Test fun readsMarks() {
        assertEquals(4.5, Marks.number("4+")); assertEquals(3.75, Marks.number("4-")); assertEquals(6.0, Marks.number(" 6 "))
        for (odd in listOf("np", "bz", "+", "-", "0", "0+", "85", "")) assertNull(Marks.number(odd), odd)
        assertEquals(0.0, Marks.number("0", Grading(countZero = true)))
    }

    @Test fun averagesByWeightAndLeavesOutWhatDoesNotCount() {
        val d = diary(mark("1", "5", "1"), mark("2", "2"), mark("3", "1", "3"), mark("4", "np"), mark("5", "6").copy(isSemesterProposition = true))
        val s = Marks.subjects(d, today, 1).single()
        assertEquals(4.25, s.average!!, 1e-9) // (5*3 + 2) / 4
        assertEquals(4, s.predicted)
        assertEquals("6", s.proposed)
        assertEquals(4, s.marks.size)
    }

    @Test fun theSecondSemesterCountsTheWholeYear() {
        val d = diary(mark("1", "3"), mark("2", "5", semester = 2, date = "2027-03-01"))
        assertEquals(3.0, Marks.subjects(d, today, 1).single().average)
        assertEquals(5.0, Marks.subjects(d, today, 2).single().average)
        assertEquals(4.0, Marks.subjects(d, today, null).single().average)
        assertEquals(1, Marks.semester(d, LocalDate(2027, 1, 22))); assertEquals(2, Marks.semester(d, LocalDate(2027, 1, 23)))
    }

    @Test fun saysWhatLiftsAnAverage() {
        val s = Sums(3.0 * 4, 4.0) // four marks of weight 1, average 3
        assertEquals(Way(6, 2), Marks.wayTo(s, 3.75, 1.0))
        assertTrue(s.plus(6.0, 1.0).plus(6.0, 1.0).average!! >= 3.75)
        assertEquals(Way(5, 1), Marks.wayTo(s, 3.75, 3.0))
        assertNull(Marks.wayTo(s, 2.75, 1.0))
        assertEquals(1, Marks.onesTo(s, 2.75, 1.0))
        assertTrue(s.plus(1.0, 1.0).average!! < 2.75)
        assertEquals(Way(4, 1), Marks.wayTo(Sums(), 3.75, 2.0))
    }

    @Test fun estimatesWhatCanStillBeMissed() {
        val week = listOf(StandingLesson("1", 1, 1, subjectId = "10"), StandingLesson("2", 4, 2, subjectId = "10"))
        val d = diary().copy(
            schoolClass = SchoolClass("1a", null, "2026-09-01", "2026-11-30", "2027-06-25"), standingTimetable = week,
            lessonSubjects = mapOf("L" to "10"), attendanceTypes = mapOf("1" to PresenceKind("1", "Nieobecność", false), "100" to PresenceKind("100", "Obecność")),
            attendances = (1..10).map { Presence("$it", "L", 1, "2026-11-${it.toString().padStart(2, '0')}", 1, if (it <= 3) "1" else "100") },
            freeDays = listOf(FreeDay("1", "Wolne", "2026-11-23", "2026-11-23")),
        )
        // Left: Thu 19, Thu 26, Mon 30; Monday 23 is free.
        assertEquals(Budget("10", "Fizyka", 10, 3, 3), Attendance.budget(d, today, 1)!!.single())
        assertEquals(3, Attendance.budget(d, today, 1)!!.single().left)
        assertNull(Attendance.budget(d.copy(standingTimetable = emptyList()), today, 1))
        assertEquals(1, Attendance.lessonsBefore(d, "10", today, LocalDate(2026, 11, 26)))
    }

    @Test fun aSemesterThatIsOverKeepsItsAbsences() {
        val january = LocalDate(2027, 1, 2)
        val d = diary().copy(
            schoolClass = SchoolClass("1a", null, "2026-09-01", "2026-12-31", "2027-06-25"), standingTimetable = listOf(StandingLesson("1", 1, 1, subjectId = "10")),
            lessonSubjects = mapOf("L" to "10"), attendanceTypes = mapOf("1" to PresenceKind("1", "Nieobecność", false), "100" to PresenceKind("100", "Obecność")),
            attendances = (1..10).map { Presence("$it", "L", 1, "2026-11-${it.toString().padStart(2, '0')}", 1, if (it <= 3) "1" else "100") },
        )
        assertEquals(Budget("10", "Fizyka", 10, 3, 0), Attendance.budget(d, january, 1)!!.single())
        assertEquals(Budget("10", "Fizyka", 0, 0, 25), Attendance.budget(d, january, 2)!!.single())
        assertEquals(Budget("10", "Fizyka", 10, 3, 25), Attendance.budget(d, january, null)!!.single())
        // The new semester is empty, so the old one is what there is to look at.
        assertEquals(1, Attendance.latest(d, january)); assertEquals(1, Marks.latest(d, january)); assertEquals(2, Marks.semester(d, january))
        assertEquals(7, Attendance.streak(Attendance.records(d)))
        assertEquals(Tally(2, 1), Attendance.habits(Attendance.records(d))[1 to 1]) // Monday the 2nd was missed, the 9th was not
    }

    @Test fun countsAveragesWhereTheSchoolKeepsNone() {
        val none = kinds.mapValues { it.value.copy(countToAverage = false, weight = 1.0) }
        val d = diary(mark("1", "3", "1"), mark("2", "5", "1").copy(improvesId = "1"), mark("3", "4"), mark("4", "np")).copy(gradeCategories = none)
        assertTrue(d.ownAverages)
        assertEquals(4.5, Marks.subjects(d, today, 1).single().average) // 5 and 4; the 3 was corrected
        assertFalse(diary(mark("1", "3", "1"), mark("2", "5", "3")).ownAverages)
        assertFalse(diary().ownAverages)
    }

    @Test fun twoLessonsInARowAreOneThing() {
        fun l(no: Int, h: Int, subject: String, room: String = "1") = DiaryLesson(no, "$h:00", "$h:45", subject, "t", room)
        val d = diary().copy(
            homeworkCategories = mapOf("1" to "Kartkówka"), homeworks = listOf(AgendaItem("a", "2026-11-19", "ruch", "1", "10"), AgendaItem("b", "2026-11-19", "inny", "1", "99")),
            timetable = mapOf("2026-11-19" to listOf(l(1, 8, "11").copy(isCanceled = true), l(2, 9, "10"), l(3, 10, "10"), l(4, 11, "10").copy(isSubstitution = true, original = OriginalLesson(subjectId = "11")), l(5, 12, "11"), l(6, 13, "11", "2").copy(roomChanged = true))),
        )
        val day = LocalDate(2026, 11, 19)
        val b = Timetable.blocks(d, day)
        assertEquals(listOf("1", "2–3", "4", "5", "6"), b.map { it.numbers })
        assertEquals(listOf(Twist.OFF, null, Twist.SWAP, null, Twist.ROOM), b.map { it.twist })
        assertEquals("a", b[1].test?.id); assertEquals(9 * 60, b[1].from); assertEquals(10 * 60 + 45, b[1].to)
        assertEquals("11", b[2].instead)
        assertEquals(listOf("b"), Timetable.loose(d, day).map { it.id })
        val c = Timetable.changes(d, today).single()
        assertEquals(day, c.date); assertEquals(9 * 60, c.start); assertNull(c.end); assertEquals(3, c.blocks.size)
    }

    @Test fun shortensSubjectsForTheWeek() {
        val short = listOf("Wychowanie fizyczne", "Zajęcia z wychowawcą", "język hiszpański", "aplikacje serwerowe", "edukacja obywatelska", "algorytmy i techniki programowania", "matematyka", "Język polski", "Fizyka", "Informatyka").map(Timetable::short)
        assertEquals(listOf("WF", "Wychow.", "Hiszp.", "Serwerowe", "Obywat.", "Algorytmy", "Matem.", "Polski", "Fizyka", "Inform."), short)
    }

    @Test fun findsTestsAndWhatToRevise() {
        val d = diary().copy(
            homeworkCategories = mapOf("1" to "Sprawdzian", "2" to "Inne"),
            homeworks = listOf(AgendaItem("a", "2026-11-25", "Energia", "1", "10"), AgendaItem("b", "2026-11-02", "kartkówka z pędu", "2", "10"), AgendaItem("c", "2026-11-20", "próbne egzaminy ósmoklasistów", "2")),
            lessonTopics = listOf(LessonTopic("1", "Pęd", "2026-10-28", 1, subjectId = "10"), LessonTopic("2", "Praca", "2026-11-04", 1, subjectId = "10"), LessonTopic("3", "praca ", "2026-11-06", 2, subjectId = "10"), LessonTopic("4", "Moc", "2026-11-12", 1, subjectId = "10")),
            attendanceTypes = mapOf("1" to PresenceKind("1", "Nieobecność", false)), attendances = listOf(Presence("1", "L", 2, "2026-11-06", 1, "1")),
        )
        val t = Tests.ahead(d, today).single()
        assertEquals("Sprawdzian", t.kind)
        val m = Tests.material(d, t)
        assertEquals(LocalDate(2026, 11, 2), m.since)
        assertEquals(listOf("Praca" to true, "Moc" to false), m.topics.map { it.topic to it.missed })
    }

    @Test fun tellsOnlyWhatIsNew() {
        val old = diary(mark("1", "4")).copy(messages = listOf(Letter("m1")), timetable = mapOf("2026-11-19" to listOf(DiaryLesson(1, "08:00", "08:45", "10"))))
        val new = old.copy(
            grades = listOf(mark("1", "4+"), mark("2", "5", "1")), messages = listOf(Letter("m2", "Jan Nowak", "Wycieczka"), Letter("m1")),
            timetable = mapOf("2026-11-19" to listOf(DiaryLesson(1, "08:00", "08:45", "10", isCanceled = true))),
        )
        assertTrue(DiaryNews.between(null, new, 0, today).isEmpty())
        val news = DiaryNews.between(old, new, 5, today)
        assertEquals(listOf("Fizyka: 4+ zamiast 4", "Fizyka: 5", "Odwołane: Fizyka", "Wycieczka"), news.map { it.title })
        assertEquals("Sprawdzian · waga 3", news[1].body)
        assertEquals(listOf(Sign.CHANGED, Sign.NEW, Sign.GONE, Sign.NEW), news.map { it.sign })
        assertTrue(DiaryNews.between(new, new, 6, today).isEmpty())
        // An outage is not news, and neither is its end.
        assertTrue(DiaryNews.between(old, new.copy(timetable = old.timetable, failedSections = setOf("grades", "messages")), 5, today).isEmpty())
    }

    @Test fun aQuickCheckKeepsWhatItDidNotAskFor() {
        val full = diary(mark("1", "4").copy(comments = listOf("ładnie"))).copy(teachers = mapOf("1" to "Ewa Lis"), notes = listOf(Remark("1", "x")), timetable = mapOf("2026-11-10" to emptyList()))
        val d = full.with(Diary(grades = listOf(mark("1", "4"), mark("2", "3")), timetable = mapOf("2026-11-18" to emptyList()), failedSections = setOf("notes")))
        assertEquals("ładnie", d.grades.first().comments.single())
        assertEquals(2, d.grades.size); assertEquals(1, d.notes.size); assertEquals(1, d.teachers.size); assertEquals(2, d.timetable.size); assertEquals(3, d.gradeCategories.size)
    }

    @Test fun asksOftenWhenSomethingIsLikely() {
        val d = diary().copy(timetable = mapOf("2026-11-18" to listOf(DiaryLesson(1, "08:00", "08:45", "10"), DiaryLesson(2, "13:00", "13:45", "10")), "2026-11-23" to listOf(DiaryLesson(1, "08:00", "08:45", "10"))))
        fun at(day: Int, h: Int, m: Int = 0) = Polling.minutes(d, LocalDateTime(2026, 11, day, h, m))
        assertEquals(10, at(18, 9)); assertEquals(10, at(18, 14, 40)); assertEquals(20, at(18, 18))
        assertEquals(180, at(18, 22)); assertEquals(180, at(19, 1)); assertEquals(60, at(19, 5)); assertEquals(5, at(19, 5, 58))
        assertEquals(60, at(21, 12)); assertEquals(60, at(22, 12)); assertEquals(20, at(22, 19)) // Sunday evening before school
    }

    @Test fun feedsThePlan() {
        val d = diary().copy(
            classrooms = mapOf("1" to "12"), homeworkCategories = mapOf("1" to "Kartkówka"), homeworks = listOf(AgendaItem("a", "2026-11-18", "ruch", "1", "10")),
            timetable = mapOf("2026-11-18" to listOf(DiaryLesson(1, "08:00:00", "08:45:00", "10", classroomId = "1"), DiaryLesson(2, "08:55:00", "09:40:00", "11"))),
        )
        val day = Feeds.of(d, 1, withoutPe = true).school.single()
        assertEquals(Lesson("08:00", "08:45", "Fizyka", "12", null, "Kartkówka: ruch"), day.lessons.single())
        assertEquals(2, Feeds.of(d, 1, withoutPe = false).school.single().lessons.size)
    }

    @Test fun tomorrowInOldNewsBecomesADate() {
        val monday = LocalDate(2027, 1, 4)
        fun n(body: String, kind: NewsKind = NewsKind.LESSON) = News("1", kind, 0, "", body)
        assertEquals("jutro, 5–6. lekcja", DiaryNews.told(n("jutro, 5–6. lekcja"), monday, monday))
        assertEquals("dziś, 5–6. lekcja", DiaryNews.told(n("jutro, 5–6. lekcja"), monday, LocalDate(2027, 1, 5)))
        assertEquals("5 stycznia · jutro przynieść", DiaryNews.told(n("jutro · jutro przynieść", NewsKind.AGENDA), monday, LocalDate(2027, 1, 20)))
        assertEquals("widzimy się jutro", DiaryNews.told(n("widzimy się jutro", NewsKind.NOTICE), monday, LocalDate(2027, 1, 20)))
    }

    @Test fun aCancelledDoubleLessonIsOnePieceOfNews() {
        fun plan(off: Boolean) = Diary(subjects = mapOf("1" to "Fizyka", "2" to "Chemia"), timetable = mapOf("2027-01-05" to listOf("1", "1", "2").mapIndexed { i, s -> DiaryLesson(i + 5, "${i + 11}:00", "${i + 11}:45", s, isCanceled = off) }))
        val news = DiaryNews.between(plan(false), plan(true), 0, LocalDate(2027, 1, 4))
        assertEquals(listOf("jutro, 5–6. lekcja", "jutro, 7. lekcja"), news.map { it.body })
    }

    @Test fun theDemoShowsEverything() {
        for (offset in 0..6) {
            val day = LocalDate(2027, 1, 4 + offset)
            val d = DemoDiary.make(day)
            assertTrue(Marks.subjects(d, day, 1).size >= 10)
            assertTrue(Tests.ahead(d, day).size >= 3)
            assertTrue(Tests.ahead(d, day).any { Tests.material(d, it).topics.isNotEmpty() })
            assertNotNull(Attendance.budget(d, day, 1)).let { assertTrue(it.isNotEmpty()) }
            assertTrue(DemoDiary.news(d, 1_800_000_000_000, day).size >= 6)
            assertFalse(d.messages.isEmpty())
            assertEquals(d, DiaryJson.decodeFromString(Diary.serializer(), DiaryJson.encodeToString(Diary.serializer(), d)))
        }
    }

    @Test fun aNameFromMessagesIsWrittenLikeInTheRestOfTheDiary() {
        val d = Diary(teachers = mapOf("1" to "Anna Nowak-Zielińska"))
        assertEquals("Anna Nowak-Zielińska", d.person("Nowak-Zielińska  Anna"))
        assertEquals("Sekretariat", d.person(" Sekretariat "))
    }
}
