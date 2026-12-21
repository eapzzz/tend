package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class DayNotesTest {
    private val day = LocalDate(2026, 9, 8)
    private fun task(title: String, date: String? = "2026-09-08", priority: Int = 4, deadline: String? = null) = Task(title = title, createdAt = 0, plannedDate = date, priority = priority, deadline = deadline)
    private val feed = DayFeed(
        "ok",
        school = listOf(
            SchoolDay("2026-09-08", listOf(Lesson("08:00", "08:45", "Chemia", change = LessonChange.CANCELLED), Lesson("08:55", "09:40", "Fizyka"), Lesson("09:50", "10:35", "Historia"))),
            SchoolDay("2026-09-10", listOf(Lesson("08:00", "08:45", "Chemia"))),
        ),
        exams = listOf(Exam("2026-09-08", "kartkówka", "Fizyka")),
    )

    @Test fun morning_names_school_changes_and_the_first_thing() = assertEquals(
        DayNotes.Note("Dziś szkoła 08:55–10:35", "Kartkówka: Fizyka\nOdpada Chemia\n2 rzeczy, najpierw: Oddać książki"),
        DayNotes.morning(day, listOf(task("Pranie"), task("Oddać książki", priority = 1), task("Pomysł", date = null)), feed),
    )

    @Test fun a_free_day_between_school_days_is_called_free() =
        assertEquals("Dziś bez szkoły", DayNotes.morning(LocalDate(2026, 9, 9), listOf(task("Pranie", "2026-09-09")), feed)?.title)

    @Test fun without_school_data_the_note_does_not_guess() =
        assertEquals(DayNotes.Note("Dzień dobry", "Jedna rzecz: Pranie"), DayNotes.morning(day, listOf(task("Pranie")), null))

    @Test fun evening_looks_at_tomorrow_first() = assertEquals(
        DayNotes.Note("Jutro szkoła 08:55–10:35, pobudka 07:00", "Kartkówka: Fizyka\nOdpada Chemia\nNa jutro: 1 rzecz\nZ dziś zostało: 1 rzecz. Może poczekać."),
        DayNotes.evening(LocalDate(2026, 9, 7), listOf(task("Pranie", "2026-09-07"), task("Oddać książki")), feed, "07:00"),
    )

    @Test fun nothing_to_say_means_no_note() {
        assertNull(DayNotes.morning(LocalDate(2026, 9, 9), emptyList(), feed))
        assertNull(DayNotes.evening(LocalDate(2026, 9, 10), listOf(task("Pomysł", date = null)), feed, "07:00"))
    }
}
