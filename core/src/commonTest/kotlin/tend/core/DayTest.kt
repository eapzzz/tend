package tend.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals

class DayTest {
    private val sat = LocalDate.parse("2026-12-19")
    private val sun = LocalDate.parse("2026-12-20")
    private val mon = LocalDate.parse("2026-12-21")

    @Test fun bedtimeLeavesSevenAndAHalfHoursBeforeTheNextAlarm() {
        // Daybreak's 05:55 on Monday closes Sunday at 22:25.
        val b = Day.bounds(DayBounds(), sun, LocalDateTime.parse("2026-12-21T05:55"))
        assertEquals(8 * 60 + 30, b.wakeMin)
        assertEquals(22 * 60 + 25, b.bedMin)
        assertEquals(Day.Source.ALARM, Day.bounds(DayBounds(), mon, LocalDateTime.parse("2026-12-21T05:55")).wakeFrom)
    }

    @Test fun weekdayPlanWithoutAnAlarm() {
        val b = Day.bounds(DayBounds(), mon, null)
        assertEquals(7 * 60, b.wakeMin)
        assertEquals(23 * 60 + 30, b.bedMin)
        assertEquals(Day.Source.PLAN, b.wakeFrom)
    }

    @Test fun movedDayWinsOverTheAlarm() {
        val d = DayBounds(wakeOn = mapOf("2026-12-21" to "09:00"), bedOn = mapOf("2026-12-19" to 25 * 60))
        assertEquals(9 * 60 to Day.Source.MOVED, Day.wake(d, mon, LocalDateTime.parse("2026-12-21T05:55")))
        val late = Day.bounds(d, sat, null)
        assertEquals(25 * 60, late.bedMin)
        assertEquals("01:00", Day.label(late.bedMin))
    }

    @Test fun alarmOnAnotherDayIsIgnored() = assertEquals(
        8 * 60 + 30 to Day.Source.PLAN,
        Day.wake(DayBounds(), sat, LocalDateTime.parse("2026-12-21T05:55")),
    )

    @Test fun lateWakeStillLeavesADay() {
        val b = Day.bounds(DayBounds(wake = List(7) { "23:30" }), mon, null)
        assertEquals(23 * 60 + 30, b.wakeMin)
        assertEquals(b.wakeMin + 24 * 60 - 450, b.bedMin)
    }
}
