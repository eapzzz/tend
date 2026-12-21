package tend.core

import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class TaskOrderTest {
    private val today = LocalDate.parse("2026-12-21")
    private fun t(title: String, p: Int = 4, due: String? = null, day: String? = null, time: String? = null, len: Int? = null, at: Long = 0) =
        title to Task(title = title, priority = p, deadline = due, plannedDate = day, plannedTime = time, durationMin = len, createdAt = at)
    private fun List<Pair<String, Task>>.names() = map { it.first }

    @Test fun aCloseDeadlineRaisesATaskButNeverLowersIt() {
        assertEquals(1, TaskOrder.rank(t("a", 4, "2026-12-20").second, today))
        assertEquals(1, TaskOrder.rank(t("a", 4, "2026-12-21").second, today))
        assertEquals(2, TaskOrder.rank(t("a", 4, "2026-12-23").second, today))
        assertEquals(1, TaskOrder.rank(t("a", 1, "2026-12-23").second, today))
        assertEquals(3, TaskOrder.rank(t("a", 3, "2026-12-24").second, today))
    }

    @Test fun sortsByRankThenDeadlineThenNewest() {
        val list = listOf(t("old", at = 1), t("new", at = 2), t("p1", 1), t("due", 4, "2026-12-21"), t("p2", 2), t("later", 2, "2026-12-30"))
        assertEquals(listOf("due", "p1", "later", "p2", "new", "old"), list.sortedWith { a, b -> TaskOrder.by(today).compare(a.second, b.second) }.names())
    }

    @Test fun whatNowPrefersWhatFitsAndLeavesIdeasForLast() {
        val tasks = listOf(
            t("idea"), t("today", day = "2026-12-21"), t("big p1", 1, len = 120), t("small p2", 2, len = 15),
            t("has an hour", 1, day = "2026-12-21", time = "18:00"), t("tomorrow", 1, day = "2026-12-22"), t("far", due = "2027-02-01"),
        )
        assertEquals(listOf("small p2", "today", "big p1"), NextUp.candidates(tasks, today, 30).names())
        assertEquals(listOf("big p1", "small p2", "today"), NextUp.candidates(tasks, today, null).names())
        assertEquals(listOf("idea"), NextUp.candidates(listOf(t("idea")), today, 30).names())
    }

    @Test fun repeatingAndSchoolTasksAreNotOffered() {
        val series = Task(title = "s", createdAt = 0, repeat = Repeat(Freq.DAILY), plannedDate = "2026-12-01")
        assertEquals(emptyList(), NextUp.candidates(listOf("s" to series, "o" to series.copy(repeat = null, seriesId = "s")), today, null))
    }
}

class QuickAddOverTest {
    private val today = LocalDate.parse("2026-12-21")
    private fun parse(s: String, base: Task) = QuickAdd.parse(s, today).over(base, today)

    @Test fun typedWordsWinOverButtonsAndTheRestStays() {
        val base = Task(title = "", createdAt = 0, priority = 3, plannedDate = "2026-12-25", deadline = "2026-12-28", projectId = "x")
        val t = parse("raport jutro p1 45 min", base)
        assertEquals("raport", t.title)
        assertEquals("2026-12-22", t.plannedDate)
        assertEquals(1, t.priority)
        assertEquals(45, t.durationMin)
        assertEquals("2026-12-28", t.deadline)
        assertEquals("x", t.projectId)
    }

    @Test fun anHourAloneKeepsTheDayBeingLookedAt() {
        assertEquals("2026-12-25", parse("dentysta 17:00", Task(title = "", createdAt = 0, plannedDate = "2026-12-25")).plannedDate)
        assertEquals("2026-12-21", parse("dentysta 17:00", Task(title = "", createdAt = 0)).plannedDate)
        assertEquals("2026-12-21", parse("dentysta", Task(title = "", createdAt = 0, plannedTime = "17:00")).plannedDate)
    }

    @Test fun plainTextIsJustAnIdea() = assertEquals(Task(title = "pomysł na apkę", createdAt = 0), parse("pomysł na apkę", Task(title = "", createdAt = 0)))

    @Test
    fun a_widget_shows_what_runs_then_the_line_then_the_rest_by_rank() {
        val day = LocalDate(2026, 9, 8)
        fun t(title: String, time: String? = null, len: Int? = null, priority: Int = 4, date: String? = "2026-09-08", deadline: String? = null) =
            title to Task(title = title, createdAt = 0, plannedDate = date, plannedTime = time, durationMin = len, priority = priority, deadline = deadline)
        val school = School.id("2026-09-08") to Task(title = "Szkoła", createdAt = 0, plannedDate = "2026-09-08", plannedTime = "08:00", durationMin = 300)
        val all = listOf(t("late", "07:00", 30), school, t("call", "10:00", 10), t("dentist", "15:00", 60), t("tidy"), t("books", priority = 1), t("idea", date = null), t("form", date = null, deadline = "2026-09-08"))

        val during = NextUp.glance(all, day, 10 * 60 + 5)
        assertEquals("call" to true, during.lead?.first to during.running)
        assertEquals(listOf(school.first, "dentist"), during.rest.take(2).map { it.first })
        assertEquals(setOf("books", "form"), during.rest.drop(2).take(2).map { it.first }.toSet())
        assertEquals(setOf("late", "tidy"), during.rest.drop(4).map { it.first }.toSet())

        val after = NextUp.glance(all, day, 14 * 60)
        assertEquals("dentist" to false, after.lead?.first to after.running)
        assertEquals(false, after.rest.any { School.isBlock(it.first) })
    }
}
