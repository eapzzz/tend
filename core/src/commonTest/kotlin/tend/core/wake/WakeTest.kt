package tend.core.wake

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import tend.core.TendJson
import tend.core.home.Thing

class WakeTest {
    private val friday = LocalDate(2027, 1, 1)
    private fun at(day: Int, h: Int, m: Int = 0) = LocalDateTime(2027, 1, day, h, m)
    private val school = WakePlan(week = List(7) { Morning(if (it < 5) 6 * 60 + 40 else 9 * 60, on = it < 5) })

    @Test fun nextOneSkipsDaysThatAreOff() {
        assertEquals(at(1, 6, 40), school.next(at(1, 6, 39)))
        assertEquals(at(4, 6, 40), school.next(at(1, 6, 40)))
        assertNull(WakePlan().next(at(1, 6)))
    }

    @Test fun oneDayDifferently() {
        val later = school.copy(once = Once(LocalDate(2027, 1, 4), 8 * 60))
        assertEquals(at(4, 8), later.next(at(3, 12)))
        assertEquals(at(5, 6, 40), school.copy(once = Once(LocalDate(2027, 1, 4))).next(at(3, 12)))
        // A Saturday of its own, then the week as it was.
        val saturday = school.copy(once = Once(LocalDate(2027, 1, 2), 10 * 60))
        assertEquals(at(2, 10), saturday.next(at(1, 12)))
        assertEquals(at(4, 6, 40), saturday.next(at(2, 10)))
        assertNull(saturday.tidy(LocalDate(2027, 1, 3)).once)
        assertEquals(saturday, saturday.tidy(LocalDate(2027, 1, 2)))
        // The only morning of the week, skipped once: the same day a week later.
        val rare = WakePlan(week = List(7) { Morning(420, on = it == 4) }, once = Once(friday))
        assertEquals(at(8, 7), rare.next(at(1, 0)))
    }

    @Test fun thePlannerSeesTheWeek() {
        assertEquals(mapOf(friday to LocalTime(6, 40), LocalDate(2027, 1, 4) to LocalTime(6, 40)), school.days(friday, 4))
    }

    @Test fun noBargainingAtDawn() {
        val firm = school.copy(firm = true)
        fun once(at: Int?) = firm.copy(once = Once(friday, at))
        assertTrue(firm.allows(once(null), at(1, 4)))
        assertFalse(firm.allows(once(null), at(1, 5)))
        assertFalse(firm.allows(once(7 * 60), at(1, 5)))
        assertTrue(firm.allows(once(6 * 60), at(1, 5)))
        assertFalse(firm.allows(firm.copy(firm = false), at(1, 5)))
        assertFalse(firm.allows(firm.copy(off = Off.TAG), at(1, 5)))
        assertFalse(firm.allows(firm.copy(once = Once(friday, 6 * 60 + 40, easy = true)), at(1, 5)))
        assertTrue(school.allows(once(null), at(1, 6, 39)))
    }

    private val bed = school.copy(off = Off.BED, bed = BedSensor("sensor.bed", "Łóżko", 450.0), guardMin = 30)
    private fun Ring.after(ms: Long, bed: Boolean?): Ring { var r = this; var t = 0L; while (t <= ms) { r = r.step(start + base + t, bed); t += 500 }; base += ms; return r }
    private var base = 0L

    @Test fun gettingUpSilencesItAndGoingBackDoesNotPay() {
        var r = Ring.begin(1_000_000, bed, Why.MORNING, easy = false, bed = true, home = true)
        assertTrue(r.loud); assertFalse(r.yields(r.start + 1000))
        assertTrue(r.gain(r.start, 30) < 0.05f); assertEquals(1f, r.gain(r.start + 30_000, 30))
        r = r.after(5_000, true); assertTrue(r.loud)
        r = r.after(1_500, false); assertTrue(r.loud, "a turn in bed is not getting up")
        r = r.after(1_000, false); assertFalse(r.loud)
        r = r.after(2_000, true); assertFalse(r.loud, "sitting down for a moment")
        r = r.after(2_000, true); assertTrue(r.loud); assertEquals(1, r.backs); assertEquals(1f, r.gain(r.since, 30))
        r = r.after(3_000, false); assertFalse(r.loud)
        assertFalse(r.over)
        r = r.after(30 * 60_000, false); assertTrue(r.over)
    }

    @Test fun aSilentOrStuckBedGivesTheButtonBack() {
        // Home Assistant is down before it even starts.
        assertTrue(Ring.begin(1_000_000, bed, Why.MORNING, false, bed = null, home = true).let { it.loud && it.yields(it.start) })
        // It falls silent during the alarm.
        var r = Ring.begin(1_000_000, bed, Why.MORNING, false, true, true).after(1_000, true).after(10_000, null)
        assertFalse(r.yields(r.start + base)); assertTrue(r.yields(r.start + base + 10_000))
        base = 0
        r = Ring.begin(1_000_000, bed, Why.MORNING, false, true, true).after(299_000, true)
        assertFalse(r.yields(r.start + 299_000)); assertTrue(r.yields(r.start + 300_000))
        // A mat that keeps changing its number is well: whoever lies on it has to get up.
        var alive = Ring.begin(1_000_000, bed, Why.MORNING, false, true, true)
        for (t in 1..1_200) alive = alive.step(alive.start + t * 1_000L, true, "${850 + t / 100 % 2}")
        assertFalse(alive.yields(alive.start + 1_200_000)); assertTrue(alive.yields(alive.start + 1_500_000))
        // Nobody reacts for an hour.
        assertTrue(r.step(r.start + Ring.LIMIT, true).over)
        assertFalse(r.step(r.start - 60_000, true).over); assertTrue(r.step(r.start - 86_400_000, true).over)
    }

    @Test fun anEmptyBedIsQuietOnlyAtHome() {
        assertFalse(Ring.begin(0, bed, Why.MORNING, false, false, home = true).loud)
        Ring.begin(0, bed, Why.MORNING, false, false, home = false).let { assertTrue(it.loud); assertEquals(Off.BUTTON, it.off) }
        Ring.begin(0, bed, Why.NAP, false, false, home = true).let { assertTrue(it.loud); assertEquals(Off.BUTTON, it.off) }
        assertEquals(Off.BED, Ring.begin(0, bed, Why.NAP, false, true, home = true).off)
        assertEquals(Off.BUTTON, Ring.begin(0, bed, Why.MORNING, easy = true, bed = true, home = true).off)
        // Chosen but never set up.
        assertEquals(Off.BUTTON, Ring.begin(0, school.copy(off = Off.CODE), Why.MORNING, false, null, true).off)
    }

    @Test fun aCodeThatCannotBeReadDoesNotRingForever() {
        val r = Ring.begin(0, school.copy(off = Off.CODE, code = "x"), Why.MORNING, false, null, true)
        assertEquals(Off.CODE, r.off); assertFalse(r.yields(299_999)); assertTrue(r.yields(300_000))
        assertEquals(r, r.step(1000, true)); assertTrue(r.solved().over)
    }

    @Test fun theBedSpeaksInNumbersOrInWords() {
        val mat = BedSensor("sensor.bed", "Łóżko", 450.0)
        assertEquals(true, mat.says(Thing("sensor.bed", "812.5"))); assertEquals(false, mat.says(Thing("sensor.bed", "180")))
        assertNull(mat.says(Thing("sensor.bed", "unavailable"))); assertNull(mat.says(Thing("sensor.bed", "unknown"))); assertNull(mat.says(null))
        val strip = BedSensor("binary_sensor.bed", "Łóżko")
        assertEquals(true, strip.says(Thing("binary_sensor.bed", "on"))); assertEquals(false, strip.says(Thing("binary_sensor.bed", "off")))
    }

    @Test fun findsTheBedAmongSensors() {
        fun t(id: String, state: String, name: String, vararg more: Pair<String, String>) = Thing(id, state, JsonObject((more.toList() + ("friendly_name" to name)).associate { it.first to JsonPrimitive(it.second) }))
        val all = listOf(
            t("sensor.outside_pressure", "1013", "Outside pressure", "device_class" to "atmospheric_pressure"), t("sensor.boiler_pressure", "1.4", "Boiler pressure", "unit_of_measurement" to "bar"),
            t("sensor.bedroom_temperature", "21", "Bedroom temperature", "device_class" to "temperature"), t("binary_sensor.hall", "off", "Korytarz", "device_class" to "occupancy"),
            t("sensor.lozko_current_pressure", "12", "Łóżko current pressure"), t("sensor.lozko_battery", "80", "Łóżko bateria", "device_class" to "battery"), t("light.bed", "on", "Bed light"), t("binary_sensor.bed_left", "off", "Bed left", "device_class" to "occupancy"),
        )
        assertEquals(listOf("sensor.lozko_current_pressure", "binary_sensor.bed_left", "binary_sensor.hall"), all.beds().map { it.id })
    }

    @Test fun lampsRiseBeforeTheAlarm() {
        val start = 10 * 60_000L
        assertNull(Ring.sunrise(-1, start, 10)); assertEquals(1, Ring.sunrise(0, start, 10)); assertEquals(50, Ring.sunrise(start / 2, start, 10))
        assertEquals(100, Ring.sunrise(start, start, 10)); assertEquals(100, Ring.sunrise(start * 2, start, 10)); assertNull(Ring.sunrise(start, start, 0))
    }

    @Test fun bothSurviveBeingWrittenDown() {
        val p = bed.copy(once = Once(friday, null, true), lamps = listOf("light.a"))
        assertEquals(p, TendJson.decodeFromString(WakePlan.serializer(), TendJson.encodeToString(WakePlan.serializer(), p)))
        val r = Ring.begin(5, bed, Why.TEST, false, true, true)
        assertEquals(r, TendJson.decodeFromString(Ring.serializer(), TendJson.encodeToString(Ring.serializer(), r)))
    }
}
