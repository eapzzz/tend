package tend.core.wake

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import tend.core.TendJson
import tend.core.home.Acts
import tend.core.home.Thing

class NightTest {
    private fun at(day: Int, h: Int, m: Int = 0) = LocalDateTime(2027, 1, day, h, m)
    private val plan = WakePlan(
        week = List(7) { Morning(6 * 60 + 40, on = it < 5) }, off = Off.BED, bed = BedSensor("sensor.bed", "Łóżko", 450.0),
        night = Night(lamps = listOf("light.desk")), lamps = listOf("light.desk"), sunriseMin = 10,
    )

    @Test fun aNightLastsUntilTheSunrise() {
        // Sunday evening, an alarm on Monday.
        assertEquals(Dark(at(3, 22, 30), at(4, 6, 30)), plan.dark(at(3, 12)))
        assertEquals(Dark(at(3, 22, 30), at(4, 6, 30)), plan.dark(at(4, 3)))
        assertEquals(at(4, 22, 30), plan.dark(at(4, 6, 30))!!.from)
        // Nothing rings on Saturday: twelve hours.
        assertEquals(Dark(at(1, 22, 30), at(2, 10, 30)), plan.dark(at(2, 9)))
        // Somebody who goes to bed after midnight.
        assertEquals(Dark(at(4, 0, 30), at(4, 6, 30)), plan.copy(night = Night(30, listOf("light.desk"))).dark(at(3, 23)))
    }

    @Test fun withoutLampsItOnlyAsksAfterTheBed() {
        assertEquals(Dark(at(1, 21), at(2, 3)), plan.copy(night = Night()).dark(at(1, 23)))
        assertNull(plan.copy(night = Night(), off = Off.CODE).dark(at(1, 23)))
        assertNull(plan.copy(bed = null).dark(at(1, 23)))
    }

    /** A house with a lamp that does as it is told, [late] seconds later. */
    private class House(var desk: Int = 100, var back: Int = 100, val late: Int = 0) {
        val dusk = Dusk()
        var now = 0L
        val said = ArrayList<Pair<String, Int>>()
        private val coming = ArrayDeque<Int>()
        fun run(sec: Int, bed: Boolean?, active: Boolean = true, glow: Int = 1) = repeat(sec) {
            now += 1_000
            dusk.step(now, bed, active, listOf(Lamp("desk", desk, true), Lamp("back", back, false)), glow).forEach { (id, v) -> said += id to v; if (id == "back") back = v else coming += v }
            if (coming.size > late || coming.isNotEmpty() && !dusk.busy) desk = coming.removeFirst()
        }
        fun of(id: String) = said.filter { it.first == id }.map { it.second }
    }

    @Test fun lyingDownPutsTheLampsOut() {
        val h = House()
        h.run(20, false); assertEquals(emptyList(), h.said, "the first word changes nothing")
        h.run(9, true); assertEquals(emptyList(), h.said, "sitting down is not going to bed"); assertTrue(h.dusk.busy)
        h.run(52, true); assertEquals((99 downTo 49).toList(), h.of("desk")); assertEquals(listOf(0), h.of("back"), "the other lamp goes out once, halfway")
        h.run(60, true); assertEquals((99 downTo 0).toList(), h.of("desk")); assertFalse(h.dusk.busy)
        h.said.clear(); h.run(4, false); h.run(20, true); assertEquals(emptyList(), h.said, "turning over")
        h.run(30, false); assertEquals(listOf("desk" to 1), h.said)
        h.said.clear(); h.run(20, true); assertEquals(listOf("desk" to 0), h.said)
    }

    @Test fun gettingUpOnTheWayStopsAtTheGlimmer() {
        val h = House().apply { run(10, false); run(40, true) }
        assertTrue(h.desk in 51..90)
        h.run(120, false, glow = 10)
        assertEquals((99 downTo 10).toList(), h.of("desk"))
        val dark = House(desk = 0, back = 0).apply { run(10, true); run(30, false, glow = 0) }
        assertEquals(emptyList(), dark.said)
        assertEquals((1..25).toList(), House(desk = 0, back = 0).apply { run(10, true); run(40, false, glow = 25) }.said.map { it.second })
    }

    @Test fun aHandOnTheLampWins() {
        val h = House().apply { run(10, false); run(40, true) }
        h.desk = 100; h.said.clear(); h.run(60, true)
        assertEquals(emptyList(), h.said)
        val off = House().apply { run(10, false); run(40, true) }
        off.desk = 0; off.said.clear(); off.run(60, true)
        assertEquals(emptyList(), off.said)
    }

    @Test fun aSlowLampIsNotAHand() {
        val h = House(late = 6).apply { run(10, false); run(130, true) }
        assertEquals(0, h.of("desk").last())
    }

    @Test fun anAlarmOrAHouseThatFallsSilentStopsIt() {
        val h = House().apply { run(10, false); run(40, true) }
        h.said.clear(); h.run(60, true, active = false); h.run(60, true)
        assertEquals(emptyList(), h.said)
        h.run(60, null); h.run(60, true); assertEquals(emptyList(), h.said, "silence is not getting up")
        // Only lamps without anything in between.
        val plain = House(desk = 0).apply { run(10, false); run(30, true) }
        assertEquals(listOf("back" to 0), plain.said)
    }

    @Test fun aNapAsksFirstAndThenInsists() {
        val nap = Ring.begin(0, plan, Why.NAP, false, bed = true, home = true)
        assertTrue(nap.soft(599_999)); assertFalse(nap.soft(600_000)); assertEquals(60 * 60_000L, Ring.begin(0, plan.copy(guardMin = 180), Why.NAP, false, true, true).guard)
        assertEquals(1f, nap.gain(60_000, 0)); assertTrue(nap.gain(1_000, 0) < 0.1f)
        assertTrue(nap.gain(600_000, 30) < 0.05f, "the loud one rises on its own"); assertEquals(1f, nap.gain(630_000, 30)); assertEquals(1f, nap.gain(600_000, 0))
        val pair = Ring.begin(0, plan, Why.PAIR, false, bed = true, home = true)
        assertTrue(pair.soft(299_999)); assertFalse(pair.soft(300_000)); assertEquals(Off.BED, pair.off)
        assertFalse(Ring.begin(0, plan, Why.MORNING, false, true, true).soft(0))
    }

    @Test fun looksBack() {
        var r = Ring.begin(0, plan, Why.MORNING, false, bed = true, home = true)
        for (t in 0..40) r = r.step(t * 1_000L, t < 20)
        assertEquals(22_000, r.up); assertNull(r.past(40_000))
        assertEquals(Past(0, Why.MORNING, 22_000, 0), r.solved().past(60_000))
        assertEquals(Past(0, Why.MORNING, 5_000, 0), Ring(0, Off.BUTTON).solved().past(5_000))
        assertEquals(null, Ring(0, Off.BUTTON).step(Ring.LIMIT, null).past(Ring.LIMIT)!!.up)
        assertNull(Ring(0, Off.BUTTON, Why.TEST).solved().past(5_000))
    }

    @Test fun sleepCycles() {
        val now = Instant.fromEpochSeconds(0)
        assertEquals(listOf(3 to now + 275.minutes, 4 to now + 365.minutes, 5 to now + 455.minutes, 6 to now + 545.minutes), cycles(now))
    }

    @Test fun theWarmestLight() {
        val lamp = Thing("light.a", "on", JsonObject(mapOf("supported_color_modes" to JsonArray(listOf(JsonPrimitive("color_temp"))), "min_color_temp_kelvin" to JsonPrimitive(2000))))
        assertEquals("""{"brightness_pct":1,"color_temp_kelvin":2000}""", Acts.glow(lamp, 1).data.toString())
        assertEquals("turn_off", Acts.glow(lamp, 0).service); assertEquals("{}", Acts.glow(lamp, 0).data.toString())
    }

    @Test fun anOlderPlanStillOpens() {
        val old = """{"week":[{"at":400,"on":true}],"off":"BED","bed":{"id":"sensor.bed","name":"Łóżko","over":450.0}}"""
        assertEquals(Night(), TendJson.decodeFromString(WakePlan.serializer(), old).night)
        assertEquals(plan, TendJson.decodeFromString(WakePlan.serializer(), TendJson.encodeToString(WakePlan.serializer(), plan)))
        assertEquals(LocalDate(2027, 1, 4), plan.dark(at(4, 12))!!.from.date)
    }
}
