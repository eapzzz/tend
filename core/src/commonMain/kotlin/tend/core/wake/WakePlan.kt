package tend.core.wake

import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.serialization.Serializable
import tend.core.foldPl
import tend.core.home.Thing

/** What ends the ringing. */
@Serializable
enum class Off { BUTTON, CODE, TAG, BED }

/** One day of the week. The hour is kept also while the day is off. */
@Serializable
data class Morning(val at: Int = 7 * 60, val on: Boolean = false)

/** One date that goes differently. Null [at]: nothing rings. [easy]: a button is enough, for a night away from home. */
@Serializable
data class Once(val date: LocalDate, val at: Int? = null, val easy: Boolean = false)

/** A sensor of the house that knows whether somebody lies in bed. [over]: a number, and this much means a person. */
@Serializable
data class BedSensor(val id: String, val name: String, val over: Double? = null) {
    /** Null when it does not say. */
    fun says(t: Thing?): Boolean? = when {
        t == null || !t.here || t.state == "unknown" -> null
        over != null -> t.state.toDoubleOrNull()?.let { it >= over }
        else -> t.on
    }
}

/** The owner's alarm: when, how loud, and what ends it. Hours are minutes from midnight. */
@Serializable
data class WakePlan(
    /** Monday first. */
    val week: List<Morning> = List(7) { Morning(if (it < 5) 7 * 60 else 9 * 60) },
    val once: Once? = null,
    val off: Off = Off.BUTTON,
    /** A fingerprint of the code, never what it says: a code may hold the password to somebody's Wi-Fi. */
    val code: String? = null,
    val tag: String? = null,
    val bed: BedSensor? = null,
    /** With [Off.BED]: for how long after the alarm going back to bed rings again. */
    val guardMin: Int = 30,
    /** In the last two hours it can only ring earlier. */
    val firm: Boolean = false,
    /** Lamps that rise before the alarm, and for how long; 0 is none. */
    val lamps: List<String> = emptyList(),
    val sunriseMin: Int = 10,
    /** 1–100. */
    val loud: Int = 80,
    val fadeSec: Int = 30,
    val shake: Boolean = true,
    val night: Night = Night(),
) {
    private fun morning(d: LocalDate) = week.getOrNull(d.dayOfWeek.isoDayNumber - 1)

    fun on(d: LocalDate): Int? = if (once?.date == d) once.at else morning(d)?.takeIf { it.on }?.at

    fun next(now: LocalDateTime): LocalDateTime? = (0..14).firstNotNullOfOrNull { n ->
        val d = now.date.plus(n, DateTimeUnit.DAY)
        on(d)?.let { d.atTime(it / 60, it % 60) }?.takeIf { it > now }
    }

    /** The wake-ups of the coming days, for the planner. */
    fun days(from: LocalDate, count: Int = 8): Map<LocalDate, LocalTime> = (0 until count).mapNotNull { n ->
        val d = from.plus(n, DateTimeUnit.DAY)
        on(d)?.let { d to LocalTime(it / 60, it % 60) }
    }.toMap()

    /** Whether the owner may still change this plan into [to]: half asleep is a bad time to bargain. */
    fun allows(to: WakePlan, now: LocalDateTime): Boolean {
        if (!held(now)) return true
        val was = next(now)!!
        fun easy(p: WakePlan) = p.once?.let { it.date == was.date && it.easy } == true
        return to.firm && to.off == off && easy(to) == easy(this) && to.next(now)?.let { it <= was } == true
    }

    /** The last two hours of a [firm] alarm. */
    fun held(now: LocalDateTime): Boolean = firm && next(now)?.let { it.toInstant(TimeZone.UTC) - now.toInstant(TimeZone.UTC) <= 120.minutes } == true

    /** Without a day that has already gone its own way. */
    fun tidy(today: LocalDate): WakePlan = if (once != null && once.date < today) copy(once = null) else this
}

private val BED = Regex("lozk|materac|\\bbed\\b|mattress|\\bmata\\b|\\bmat\\b|\\bin_bed|sleep")
private val NOT_BED = Regex("bedroom|battery|bateri|linkquality|sypialni")

/**
 * Sensors that could tell whether somebody lies in bed, the likeliest first: on/off ones that
 * notice people or pressure, and numbers whose name speaks of a bed or of pressure.
 */
fun List<Thing>.beds(): List<Thing> = mapNotNull { t ->
    val kind = t.text("device_class")
    val words = (t.name + " " + t.id.substringAfter('.')).foldPl().replace('_', ' ')
    val bed = BED.containsMatchIn(words.replace(NOT_BED, ""))
    val press = "pressure" in words || "nacisk" in words
    val score = when (t.domain) {
        "binary_sensor" -> if (kind in setOf("occupancy", "presence")) if (bed) 4 else 1 else if (bed) 3 else 0
        // Air pressure is a pressure too, but nobody lies on it.
        "sensor" -> if (t.state.toDoubleOrNull() == null || kind in setOf("battery", "atmospheric_pressure", "temperature", "duration", "timestamp") || NOT_BED.containsMatchIn(words) && !bed) 0 else if (bed && press) 4 else if (bed || press && t.text("unit_of_measurement") !in setOf("hPa", "mbar", "psi", "bar")) 2 else 0
        else -> 0
    }
    if (score > 0) score to t else null
}.sortedByDescending { it.first }.map { it.second }
