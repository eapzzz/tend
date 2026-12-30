package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

class DemoTest {
    private val zone = TimeZone.UTC

    /** Whatever day it is shown on, the week must look like someone planned it. */
    @Test fun everyWeekdayGivesAWholeWeekWithoutClashes() {
        for (n in 0 until 7) for (hour in listOf(6, 21)) {
            val today = LocalDate(2026, 12, 28).plus(n, DateTimeUnit.DAY)
            val now = LocalDateTime(today.year, today.month, today.day, hour, 0).toInstant(zone).toEpochMilliseconds()
            val d = Demo.data(now, zone)
            assertEquals(d.records.size, d.records.map { it.id }.toSet().size)

            val tasks = d.records.filter { it.kind == Kind.TASK }.map { it.id to decodeData<Task>(it.data) }
            val projects = d.records.filter { it.kind == Kind.PROJECT }.map { it.id }
            assertTrue(tasks.all { (_, t) -> t.projectId == null || t.projectId in projects })
            assertTrue(tasks.all { (_, t) -> (t.completedAt ?: 0) <= now }, "nothing is done before its time")

            val end = today.plus(10, DateTimeUnit.DAY)
            val series = tasks.filter { it.second.repeat != null }.flatMap { (id, t) -> Recurrence.virtual(id, t, tasks.filter { it.first.startsWith("$id@") }.map { Stored(it.first, it.second) }, today, end) }
            val plain = tasks.filter { it.second.repeat == null && it.second.plannedTime != null && it.second.plannedDate!! >= today.toString() }
            val school = d.feed.school.mapNotNull(School::block)
            assertEquals(2, school.size)
            assertTrue(d.feed.school.all { LocalDate.parse(it.date).dayOfWeek.isoDayNumber < 6 })
            for ((date, onDay) in (series + plain + school).map { it.second }.groupBy { it.plannedDate }) {
                val spans = onDay.map { School.minutes(it.plannedTime!!).let { from -> from to from + (it.durationMin ?: 0) } }.sortedBy { it.first }
                assertTrue(spans.zipWithNext().all { (a, b) -> a.second <= b.first }, "clash on $date")
            }
        }
    }
}
