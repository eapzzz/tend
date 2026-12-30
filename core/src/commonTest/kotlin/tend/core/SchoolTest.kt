package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SchoolTest {
    private fun l(start: String, end: String, change: LessonChange? = null) = Lesson(start, end, "przedmiot $start", change = change)
    private val x = LessonChange.CANCELLED

    @Test fun theBlockRunsFromTheFirstToTheLastHeldLesson() {
        val day = SchoolDay("2026-12-21", listOf(l("07:30", "08:15", x), l("08:20", "09:05"), l("09:15", "10:00", x), l("10:10", "10:55"), l("11:10", "11:55", x)))
        val (id, t) = School.block(day)!!
        assertTrue(School.isBlock(id))
        assertEquals("08:20", t.plannedTime)
        assertEquals(155, t.durationMin)
    }

    @Test fun noBlockWithoutLessons() {
        assertNull(School.block(SchoolDay("2026-12-21", emptyList())))
        assertNull(School.block(SchoolDay("2026-12-21", listOf(l("07:30", "08:15", x)))))
    }

    @Test fun currentLessonOrTheNextOneDuringABreak() {
        val day = SchoolDay("2026-12-21", listOf(l("07:30", "08:15"), l("08:20", "09:05")))
        assertNull(School.at(day, 7 * 60))
        assertEquals("07:30", School.at(day, 7 * 60 + 40)?.start)
        assertEquals("08:20", School.at(day, 8 * 60 + 17)?.start)
        assertNull(School.at(day, 9 * 60 + 5))
    }

    @Test fun recognisesOnlyTheHandMadeSchool() {
        fun task(title: String) = Task(title = title, createdAt = 0)
        assertTrue(School.isManual(task("Szkoła ").copy(repeat = Repeat(Freq.WEEKLY))))
        // One day of the series carries no rule of its own.
        assertTrue(School.isManual(task("szkoła").copy(seriesId = "s")))
        assertFalse(School.isManual(task("Szkolenie BHP")))
    }
}
