package tend.core.wake

import kotlin.math.pow
import kotlinx.serialization.Serializable

@Serializable
enum class Why { MORNING, NAP, TEST }

/**
 * One alarm from its first second to its last. Only says what should happen; the phone does it.
 * Times are milliseconds since 1970. It is stored after every change, so an alarm survives the
 * end of its process.
 */
@Serializable
data class Ring(
    val start: Long,
    val off: Off,
    val why: Why = Why.MORNING,
    val guard: Long = 0,
    /** Ringing now; otherwise somebody got up and is being watched. */
    val loud: Boolean = true,
    /** Since when it has been ringing, or quiet. */
    val since: Long = start,
    /** How many times somebody went back to bed. */
    val backs: Int = 0,
    val inBed: Boolean? = null,
    /** When the bed last said something else. */
    val turned: Long = start,
    /** The bed has said something else during this ringing, so its sensor is alive. */
    val moved: Boolean = false,
    val over: Boolean = false,
) {
    /** A second later, or after the bed has changed its mind. */
    fun step(now: Long, bed: Boolean?): Ring {
        if (over) return this
        // The second half: somebody has turned the phone's clock back, and this morning is not today's any more.
        if (loud && now - since >= LIMIT || now < start - LIMIT) return copy(over = true)
        if (off != Off.BED) return this
        val r = if (bed == inBed) this else copy(inBed = bed, turned = now, moved = moved || bed != null && inBed != null)
        val steady = now - r.turned
        return when {
            r.loud && r.inBed == false && steady >= UP -> r.copy(loud = false, since = now)
            !r.loud && now >= start + guard -> r.copy(over = true)
            !r.loud && r.inBed == true && steady >= DOWN -> r.copy(loud = true, since = now, backs = backs + 1, moved = false)
            else -> r
        }
    }

    /** What was asked for has happened: the button, the right code, the right tag. */
    fun solved(): Ring = copy(over = true)

    /**
     * Whether a button ends it. Always for [Off.BUTTON]; otherwise only when the other way seems
     * broken: the bed says nothing, or five minutes have passed without a sign.
     */
    fun yields(now: Long): Boolean = when (off) {
        Off.BUTTON -> true
        Off.BED -> loud && (inBed == null && now - turned >= SILENT || !moved && now - since >= STUCK)
        else -> now - since >= STUCK
    }

    /** 0–1 of the chosen loudness. It rises by ear, not by number; whoever went back to bed gets all of it at once. */
    fun gain(now: Long, fadeSec: Int): Float {
        if (!loud) return 0f
        if (backs > 0 || fadeSec <= 0) return 1f
        val p = ((now - since) / (fadeSec * 1000.0)).coerceIn(0.0, 1.0)
        return QUIETEST.pow(1 - p).toFloat()
    }

    companion object {
        const val UP = 2_000L
        const val DOWN = 3_000L
        const val SILENT = 15_000L
        const val STUCK = 5 * 60_000L
        /** Nobody is there; the battery should last until they come. */
        const val LIMIT = 60 * 60_000L
        private const val QUIETEST = 0.03

        /**
         * The first second. An empty bed needs no alarm, only a watch over it. But [home] must be
         * sure: an empty bed while the owner sleeps elsewhere means a button, not silence.
         */
        fun begin(now: Long, plan: WakePlan, why: Why, easy: Boolean, bed: Boolean?, home: Boolean): Ring {
            val off = when {
                easy -> Off.BUTTON
                plan.off == Off.BED && bed == false && (!home || why == Why.NAP) -> Off.BUTTON
                plan.off != Off.BED && why == Why.NAP -> Off.BUTTON
                plan.off == Off.CODE && plan.code == null || plan.off == Off.TAG && plan.tag == null || plan.off == Off.BED && plan.bed == null -> Off.BUTTON
                else -> plan.off
            }
            val guard = when (why) { Why.MORNING -> plan.guardMin * 60_000L; Why.NAP -> 0; Why.TEST -> 2 * 60_000L }
            val r = Ring(now, off, why, guard, inBed = bed, turned = if (bed == null) now - SILENT else now - DOWN)
            return if (off == Off.BED && bed == false) r.copy(loud = false) else r
        }

        /** How bright the lamps are [now], 1–100; null before the sunrise and when there is none. */
        fun sunrise(now: Long, start: Long, minutes: Int): Int? {
            if (minutes <= 0) return null
            val long = minutes * 60_000.0
            val p = (now - (start - long)) / long
            return if (p < 0) null else (1 + p * 99).toInt().coerceAtMost(100)
        }
    }
}
