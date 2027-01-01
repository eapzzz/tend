package tend.core.wake

import kotlin.math.sign
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable

/** Dobranoc: what the lamps do once the owner goes to bed. Without lamps it is off. */
@Serializable
data class Night(
    /** Minutes from midnight. */
    val from: Int = 22 * 60 + 30,
    val lamps: List<String> = emptyList(),
    /** How bright they are, in percent, for whoever gets up at night; 0 leaves it dark. */
    val glow: Int = 1,
)

/** One evening and the night after it: when the phone listens to the bed. */
data class Dark(val from: LocalDateTime, val until: LocalDateTime)

/** Without lamps the phone only asks, once an evening from this hour, whether the bed still speaks. */
private const val ASKS = 21 * 60

/** The night going on [now], or else the coming one. Null when there is no bed to listen to. */
fun WakePlan.dark(now: LocalDateTime): Dark? {
    val lit = night.lamps.isNotEmpty()
    val at = if (bed == null) return null else if (lit) night.from else if (off == Off.BED) ASKS else return null
    fun LocalDateTime.later(min: Int) = (toInstant(TimeZone.UTC) + min.minutes).toLocalDateTime(TimeZone.UTC)
    return (-1..2).firstNotNullOfOrNull { n ->
        val from = now.date.plus(n, DateTimeUnit.DAY).atTime(at / 60, at % 60)
        // The morning belongs to the sunrise; with no alarm ahead twelve hours are a night.
        val morning = next(from)?.later(if (lamps.isEmpty()) 0 else -sunriseMin)
        val until = if (lit) listOfNotNull(from.later(12 * 60), morning).min() else from.later(6 * 60)
        Dark(from, until).takeIf { it.until > now }
    }
}

/** A lamp as Dobranoc sees it: 0–100, and whether there is anything between the two. */
data class Lamp(val id: String, val level: Int, val dims: Boolean)

/** One lamp on its way, a percent a second: then also a lamp that knows no fades seems to fade. */
internal data class Fade(val from: Int, val to: Int, val sent: Int? = null) {
    private val way = (to - from).sign
    val done get() = (sent ?: from) == to
    val half get() = way < 0 && sent != null && sent * 2 <= from

    /** A second later. Null when somebody has touched the lamp: it is theirs again. */
    fun next(level: Int): Fade? {
        if (sent != null) {
            // A lamp behind a cloud tells of its changes some seconds late.
            val behind = sent - way * LATE
            if (way < 0 && level == 0 || level !in minOf(sent, behind) - 5..maxOf(sent, behind) + 5) return null
        }
        return copy(sent = (sent ?: from) + way)
    }

    private companion object { const val LATE = 10 }
}

/**
 * The lamps on one night: out as somebody lies down, a glimmer when they get up, out again.
 * Asked once a second, it only says what to set.
 */
class Dusk {
    private var heard: Boolean? = null
    private var since = 0L
    private var bed: Boolean? = null
    private var fades = emptyMap<String, Fade>()
    /** Lamps that can only be switched, put out on this change already. */
    private var told = emptySet<String>()

    /** Something is to happen within seconds, so the phone should stay awake. */
    val busy: Boolean get() = fades.isNotEmpty() || heard != null && heard != bed

    /** What to set now, in percent. [active]: it is night and no alarm is going on. */
    fun step(now: Long, says: Boolean?, active: Boolean, lamps: List<Lamp>, glow: Int): Map<String, Int> {
        if (says != heard) { heard = says; since = now }
        if (!active) fades = emptyMap()
        val out = HashMap<String, Int>()
        fun plain() = lamps.filter { !it.dims && it.level > 0 && it.id !in told }.forEach { out[it.id] = 0; told = told + it.id }
        if (says != null && says != bed && (bed == null || now - since >= if (says) LIES else UP)) {
            // The first word only says where the owner is; nothing has changed yet.
            val first = bed == null
            bed = says
            if (active && !first) {
                told = emptySet()
                val to = if (says) 0 else glow
                fades = if (!says && glow <= 0) emptyMap() else lamps.filter { it.dims && it.level != to }.associate { it.id to Fade(it.level, to) }
                if (says && fades.isEmpty()) plain()
            }
        }
        fades = fades.mapNotNull { (id, f) -> lamps.firstOrNull { it.id == id }?.let { f.next(it.level) }?.let { id to it } }.toMap()
        fades.forEach { (id, f) -> out[id] = f.sent!! }
        if (fades.values.any { it.half }) plain()
        fades = fades.filterValues { !it.done }
        return out
    }

    companion object {
        /** Sitting on the edge is not going to bed, and turning over is not getting up. */
        const val LIES = 10_000L
        const val UP = 5_000L
    }
}

/** When three to six whole sleep cycles of an hour and a half end, for somebody asleep in five minutes. */
fun cycles(now: Instant): List<Pair<Int, Instant>> = (3..6).map { it to now + (5 + it * 90).minutes }
