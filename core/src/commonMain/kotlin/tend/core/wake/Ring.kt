package tend.core.wake

import kotlin.math.pow
import kotlinx.serialization.Serializable

@Serializable
enum class Why { MORNING, NAP, TEST, /** A nap of two. */ PAIR }

/** A nap and when it ends. [pair]: two are asleep, and its gentle part is shorter. */
@Serializable
data class Nap(val at: Long, val pair: Boolean = false) { val why get() = if (pair) Why.PAIR else Why.NAP }

/** An alarm that is over, to look back at. [up]: when somebody got up or ended it; null when nobody did. */
@Serializable
data class Past(val at: Long, val why: Why, val up: Long?, val backs: Int)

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
    /** The sensor's own last word, and when it last said a different one: a mat under a living person never says the same for long. */
    val word: String? = null,
    val heard: Long = start,
    val over: Boolean = false,
    /** For how long after [start] it only asks, before it insists. */
    val gentle: Long = 0,
    /** When somebody first got up. */
    val up: Long? = null,
) {
    val nap get() = why == Why.NAP || why == Why.PAIR
    /** The end of the watch. */
    val until get() = start + guard

    /** A second later, or after the bed has changed its mind. */
    fun step(now: Long, bed: Boolean?, word: String? = null): Ring {
        if (over) return this
        // The second half: somebody has turned the phone's clock back, and this morning is not today's any more.
        if (loud && now - since >= LIMIT || now < start - LIMIT) return copy(over = true)
        if (off != Off.BED) return this
        val said = if (word == null || word == this.word) this else copy(word = word, heard = if (this.word == null) heard else now)
        val r = if (bed == inBed) said else said.copy(inBed = bed, turned = now, heard = now)
        val steady = now - r.turned
        return when {
            r.loud && r.inBed == false && steady >= UP -> r.copy(loud = false, since = now, up = r.up ?: now)
            !r.loud && now >= until -> r.copy(over = true)
            !r.loud && r.inBed == true && steady >= DOWN -> r.copy(loud = true, since = now, backs = backs + 1)
            else -> r
        }
    }

    /** What was asked for has happened: the button, the right code, the right tag. */
    fun solved(): Ring = copy(over = true)

    /**
     * Whether a button ends it. Always for [Off.BUTTON]; otherwise only when the other way seems
     * broken: the bed says nothing, or has said the same for five minutes.
     */
    fun yields(now: Long): Boolean = when (off) {
        Off.BUTTON -> true
        Off.BED -> loud && (inBed == null && now - turned >= SILENT || now - maxOf(since, heard) >= STUCK)
        else -> now - since >= STUCK
    }

    /** Still the gentle sound of a nap. */
    fun soft(now: Long) = now < start + gentle

    /** 0–1 of the chosen loudness. It rises by ear, not by number; whoever went back to bed gets all of it at once. */
    fun gain(now: Long, fadeSec: Int): Float {
        val sec = if (soft(now)) SOFT_FADE else fadeSec
        if (!loud) return 0f
        if (backs > 0 || sec <= 0) return 1f
        val from = if (soft(now)) since else maxOf(since, start + gentle)
        val p = ((now - from) / (sec * 1000.0)).coerceIn(0.0, 1.0)
        return QUIETEST.pow(1 - p).toFloat()
    }

    /** What to remember of it once it is over. */
    fun past(now: Long): Past? = if (!over || why == Why.TEST) null else Past(start, why, up ?: now.takeIf { it >= start && it - since < LIMIT }, backs)

    companion object {
        private const val SOFT_FADE = 60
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
            val nap = why == Why.NAP || why == Why.PAIR
            val off = when {
                easy -> Off.BUTTON
                plan.off == Off.BED && bed == false && (!home || nap) -> Off.BUTTON
                plan.off != Off.BED && nap -> Off.BUTTON
                plan.off == Off.CODE && plan.code == null || plan.off == Off.TAG && plan.tag == null || plan.off == Off.BED && plan.bed == null -> Off.BUTTON
                else -> plan.off
            }
            val guard = when (why) { Why.MORNING -> plan.guardMin * 60_000L; Why.NAP, Why.PAIR -> minOf(plan.guardMin, 60) * 60_000L; Why.TEST -> 2 * 60_000L }
            val gentle = when (why) { Why.NAP -> 10 * 60_000L; Why.PAIR -> 5 * 60_000L; else -> 0 }
            val r = Ring(now, off, why, guard, inBed = bed, turned = if (bed == null) now - SILENT else now - DOWN, gentle = gentle)
            return if (off == Off.BED && bed == false) r.copy(loud = false, up = now) else r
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
