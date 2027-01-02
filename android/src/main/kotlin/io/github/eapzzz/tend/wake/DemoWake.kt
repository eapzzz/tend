package io.github.eapzzz.tend.wake

import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import tend.core.wake.BedSensor
import tend.core.wake.Morning
import tend.core.wake.Nap
import tend.core.wake.Night
import tend.core.wake.Off
import tend.core.wake.Past
import tend.core.wake.Ring
import tend.core.wake.WakePlan
import tend.core.wake.Why

/** A made-up morning. It never rings. */
class DemoWake : WakeSource {
    override val plan = MutableStateFlow(WakePlan(week = List(7) { Morning(if (it < 5) 6 * 60 + 40 else 9 * 60, on = it != 6) }, off = Off.CODE, code = "demo", bed = BedSensor("binary_sensor.bed", "Łóżko"), lamps = listOf("light.desk"), night = Night(lamps = listOf("light.desk"))))
    override val nap = MutableStateFlow<Nap?>(null)
    override val ring = MutableStateFlow<Ring?>(null)
    override val past = MutableStateFlow(
        LocalDate.now().let { d -> listOf(Past(at(d, 6, 40), Why.MORNING, at(d, 6, 42), 1), Past(at(d.minusDays(1), 16, 15), Why.NAP, at(d.minusDays(1), 16, 16), 0), Past(at(d.minusDays(1), 6, 40), Why.MORNING, at(d.minusDays(1), 6, 45), 0)) },
    )
    private fun at(d: LocalDate, h: Int, m: Int) = d.atTime(h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    override fun keep(next: WakePlan): Boolean { plan.value = next; return true }
    override fun nap(nap: Nap?) { this.nap.value = nap }
    override fun next(): Pair<Long, Why>? {
        val zone = TimeZone.currentSystemDefault()
        return listOfNotNull(plan.value.next(Clock.System.now().toLocalDateTime(zone))?.let { it.toInstant(zone).toEpochMilliseconds() to Why.MORNING }, nap.value?.let { it.at to it.why }).minByOrNull { it.first }
    }
}
