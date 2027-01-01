package io.github.eapzzz.tend.wake

import kotlin.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import tend.core.wake.BedSensor
import tend.core.wake.Morning
import tend.core.wake.Off
import tend.core.wake.WakePlan
import tend.core.wake.Why

/** A made-up morning. It never rings. */
class DemoWake : WakeSource {
    override val plan = MutableStateFlow(WakePlan(week = List(7) { Morning(if (it < 5) 6 * 60 + 40 else 9 * 60, on = it != 6) }, off = Off.CODE, code = "demo", bed = BedSensor("binary_sensor.bed", "Łóżko"), lamps = listOf("light.desk")))
    override val nap = MutableStateFlow<Long?>(null)
    override fun keep(next: WakePlan): Boolean { plan.value = next; return true }
    override fun nap(minutes: Int?) { nap.value = minutes?.let { System.currentTimeMillis() + it * 60_000L } }
    override fun next(): Pair<Long, Why>? {
        val zone = TimeZone.currentSystemDefault()
        return listOfNotNull(plan.value.next(Clock.System.now().toLocalDateTime(zone))?.let { it.toInstant(zone).toEpochMilliseconds() to Why.MORNING }, nap.value?.let { it to Why.NAP }).minByOrNull { it.first }
    }
}
