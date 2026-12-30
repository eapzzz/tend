package tend.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

class DayTest {
    private val sat = LocalDate.parse("2026-12-19")
    private val sun = LocalDate.parse("2026-12-20")
    private val mon = LocalDate.parse("2026-12-21")
    private val at0555 = mapOf(mon to LocalTime(5, 55))

    @Test fun bedtimeLeavesSevenAndAHalfHoursBeforeTheNextAlarm() {
        // Daybreak's 05:55 on Monday closes Sunday at 22:25.
        val b = Day.bounds(DayBounds(), sun, at0555)
        assertEquals(8 * 60 + 30, b.wakeMin)
        assertEquals(22 * 60 + 25, b.bedMin)
        assertEquals(Day.Source.ALARM, Day.bounds(DayBounds(), mon, at0555).wakeFrom)
    }

    @Test fun weekdayPlanWithoutAnAlarm() {
        val b = Day.bounds(DayBounds(), mon, emptyMap())
        assertEquals(7 * 60, b.wakeMin)
        assertEquals(23 * 60 + 30, b.bedMin)
        assertEquals(Day.Source.PLAN, b.wakeFrom)
    }

    @Test fun movedDayWinsOverTheAlarm() {
        val d = DayBounds(wakeOn = mapOf("2026-12-21" to "09:00"), bedOn = mapOf("2026-12-19" to 25 * 60))
        assertEquals(9 * 60 to Day.Source.MOVED, Day.wake(d, mon, at0555))
        val late = Day.bounds(d, sat, emptyMap())
        assertEquals(25 * 60, late.bedMin)
        assertEquals("01:00", Day.label(late.bedMin))
    }

    @Test fun alarmOnAnotherDayIsIgnored() = assertEquals(
        8 * 60 + 30 to Day.Source.PLAN,
        Day.wake(DayBounds(), sat, at0555),
    )

    @Test fun lateWakeStillLeavesADay() {
        val b = Day.bounds(DayBounds(wake = List(7) { "23:30" }), mon, emptyMap())
        assertEquals(23 * 60 + 30, b.wakeMin)
        assertEquals(b.wakeMin + 24 * 60 - 450, b.bedMin)
    }

    @Test fun tasksStartAfterTheWakeUpAndNotInThePast() {
        assertEquals(6 * 60, Day.firstStart(wakeMin = 5 * 60 + 55, nowMin = null))
        assertEquals(7 * 60, Day.firstStart(wakeMin = 7 * 60, nowMin = 30)) // past midnight, still asleep
        assertEquals(14 * 60 + 15, Day.firstStart(wakeMin = 7 * 60, nowMin = 14 * 60))
        assertEquals(23 * 60 + 30, Day.firstStart(wakeMin = 7 * 60, nowMin = 23 * 60 + 50, step = 30))
        assertEquals(9 * 60, Day.firstStart(wakeMin = null, nowMin = null))
    }

    private fun dt(s: String) = LocalDateTime.parse(s)

    @Test fun thisMorningStaysAfterTheAlarmMovesOnToTomorrow() {
        val evening = Wakes.remember(emptyMap(), dt("2026-12-21T09:00"), dt("2026-12-20T22:00"))
        // It rang; the phone now points at Tuesday 05:55.
        val after = Wakes.remember(evening, dt("2026-12-22T05:55"), dt("2026-12-21T09:01"))
        assertEquals(LocalTime(9, 0), after[mon])
        assertEquals(9 * 60 to Day.Source.ALARM, Day.wake(DayBounds(), mon, after))
        assertEquals(LocalTime(5, 55), after[LocalDate.parse("2026-12-22")])
    }

    @Test fun snoozesAndNapsDoNotMoveTheMorning() {
        val seen = mapOf(mon to LocalTime(9, 0))
        assertEquals(seen, Wakes.remember(seen, dt("2026-12-21T09:10"), dt("2026-12-21T09:01")))
        assertEquals(seen, Wakes.remember(seen, dt("2026-12-21T12:30"), dt("2026-12-21T12:00")))
        assertEquals(emptyMap(), Wakes.remember(emptyMap(), dt("2026-12-21T16:30"), dt("2026-12-21T15:00")))
    }

    @Test fun aChangedOrCancelledAlarmIsForgottenWhileStillAhead() {
        val seen = mapOf(mon to LocalTime(5, 55))
        assertEquals(LocalTime(9, 0), Wakes.remember(seen, dt("2026-12-21T09:00"), dt("2026-12-20T23:00"))[mon])
        assertEquals(null, Wakes.remember(seen, dt("2026-12-22T07:00"), dt("2026-12-20T23:00"))[mon])
        assertEquals(emptyMap(), Wakes.remember(seen, null, dt("2026-12-20T23:00")))
    }

    @Test fun daybreaksPlanFillsDaysThePhoneCannotSee() {
        val tue = LocalDate.parse("2026-12-22")
        val wed = LocalDate.parse("2026-12-23")
        val plan = mapOf(mon to LocalTime(5, 55), tue to LocalTime(5, 55), wed to LocalTime(6, 30))
        // Monday was seen at 09:00 and the phone's next alarm is Wednesday: Tuesday is off.
        val merged = Wakes.merge(mapOf(mon to LocalTime(9, 0)), plan, dt("2026-12-23T06:30"), dt("2026-12-21T10:00"))
        assertEquals(mapOf(mon to LocalTime(9, 0), wed to LocalTime(6, 30)), merged)
    }
}
