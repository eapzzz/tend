package tend.core.cash

import kotlin.math.floor
import kotlin.math.roundToInt

/** Machines of one brand a few steps apart: one marker and one row, still separate machines inside. */
class Spot(val points: List<CashPoint>, /** What the owner can do here; a deposit goes first. */ val op: Op = Op.DEPOSIT) {
    val lat get() = points.first().lat
    val lon get() = points.first().lon
    val id get() = points.first().id
}

/** What a machine must be like at all, before anybody thinks about distance. */
data class CashFilter(
    val free: Boolean = false,
    val always: Boolean = false,
    /** Open when the owner gets there. */
    val open: Boolean = false,
    val phone: Boolean = false,
    /** Also machines nobody confirms for this bank. */
    val unsure: Boolean = false,
    val maxMinutes: Int? = null,
    /** Also machines that only give cash, or that the bank takes no deposit in. */
    val atms: Boolean = false,
) {
    /** What the owner can do at this machine; a deposit goes first. Null: it does not fit. */
    fun op(p: CashPoint, bank: CashBank, account: String): Op? = Op.entries.firstOrNull { (atms || it == Op.DEPOSIT) && fits(p, bank, account, it) }

    fun fits(p: CashPoint, bank: CashBank, account: String, op: Op = Op.DEPOSIT): Boolean {
        val accept = bank.accept(p, op) ?: return false
        return (accept.sure || unsure) &&
            (!free || bank.fee(p, account, op)?.free == true) &&
            (!always || p.hours == "24/7") &&
            (!phone || p.phone)
    }

    fun fits(o: Offer): Boolean =
        (!open || o.state.open == Open.YES || o.state.open == Open.MAYBE) && (maxMinutes == null || o.minutes <= maxMinutes)
}

private val door = Regex("(\\p{L}{3,}( [ivx]+)?)[^\\p{L}\\d]+(\\d+\\p{L}?)")

/** The last word of the street and the number of an address: lists disagree on "ul.", "gen." and first names. */
fun String.door(): String? = door.find(lowercase())?.value

/** Whose sign hangs over the machine: the bank of the branch, otherwise the network itself. */
val CashPoint.sign get() = BRANCHES[network] ?: network

/**
 * Joins machines of one brand within a few steps. Not by address or name: a mall is one address
 * with several machines in several places, and each is a walk of its own. Different brands stay
 * apart also when a list draws them on top of each other. [op] says what a machine is good for
 * here; null leaves it out.
 */
fun spots(points: List<CashPoint>, within: Double = 30.0, op: (CashPoint) -> Op? = { Op.DEPOSIT }): List<Spot> {
    val does = HashMap<String, Op>()
    for (p in points) op(p)?.let { does[p.id] = it }
    return together(points.filter { it.id in does }.sortedBy { it.id }, within, { it.lat }, { it.lon }) { a, b -> a.sign == b.sign }
        .map { here -> Spot(here, here.minOf { does.getValue(it.id) }) }
}

/** Places of different brands drawn on top of each other, which the map has to fan out. */
fun crowds(spots: List<Spot>, within: Double = 12.0): List<List<Spot>> = together(spots, within, { it.lat }, { it.lon }) { _, _ -> true }.filter { it.size > 1 }

/** Each goes to the first one within [within] metres that it may join. */
private fun <T> together(all: List<T>, within: Double, lat: (T) -> Double, lon: (T) -> Double, joins: (T, T) -> Boolean): List<List<T>> {
    // Cells a little larger than the radius, so only the neighbours need a look.
    val cells = HashMap<Long, MutableList<MutableList<T>>>()
    val out = ArrayList<MutableList<T>>()
    fun key(y: Int, x: Int) = y.toLong() * 1_000_000 + x
    for (p in all) {
        val y = floor(lat(p) / 0.0004).toInt()
        val x = floor(lon(p) / 0.0007).toInt()
        var home: MutableList<T>? = null
        for (dy in -1..1) for (dx in -1..1) if (home == null)
            home = cells[key(y + dy, x + dx)]?.firstOrNull { joins(it[0], p) && metres(lat(it[0]), lon(it[0]), lat(p), lon(p)) <= within }
        if (home != null) home += p
        else mutableListOf(p).let { out += it; cells.getOrPut(key(y, x)) { mutableListOf() } += it }
    }
    return out
}

/** What the owner has and needs right now. */
data class Want(
    val bank: CashBank,
    val account: String,
    /** Local minutes. */
    val now: Long,
    /** Grosze; null when no amount was typed. */
    val amount: Long? = null,
    val favourites: Set<String> = emptySet(),
    /** Reported by the owner as not working. */
    val avoid: Set<String> = emptySet(),
)

/** A walk; not [exact] means guessed from the straight line. */
data class Way(val seconds: Int, val metres: Int, val exact: Boolean)

/** Streets are about a third longer than the straight line, at [WalkGraph.SPEED] that is a second a metre. */
fun guess(straight: Double) = Way(straight.roundToInt(), (straight * 1.35).roundToInt(), exact = false)

/** One place with its best machine for this owner at the moment of arrival. */
data class Offer(
    val spot: Spot,
    val point: CashPoint,
    val way: Way,
    /** Null: nobody published it. */
    val fee: Fee?,
    val charge: Long?,
    val state: OpenState,
    /** Everything in minutes of walking; the lowest wins. */
    val cost: Double,
    val favourite: Boolean,
    val avoided: Boolean,
    val op: Op = Op.DEPOSIT,
) {
    val minutes get() = ((way.seconds + 30) / 60).coerceAtLeast(1)

    /** Can be recommended at all. */
    val usable get() = !avoided && !point.out && state.open != Open.NO

    /** Minutes left after arrival. */
    fun margin(now: Long): Long? = state.until?.let { it - now - minutes }
}

/** A złoty saved is worth a minute of walking, up to half an hour: against a few hundred paid in, a fee is small. */
private const val MINUTES_PER_ZLOTY = 1.0

fun offer(spot: Spot, way: Way, want: Want): Offer = offer(spot, want) { way }

fun offer(spot: Spot, want: Want, op: Op = spot.op, walk: (CashPoint) -> Way): Offer = spot.points.filter { it.does(op) }.ifEmpty { spot.points }.map { p ->
    val way = walk(p)
    val fee = want.bank.fee(p, want.account, op)?.at(want.amount)
    val charge = fee?.of(want.amount)
    val arrival = want.now + (way.seconds + 59) / 60
    val state = p.hours?.let { WeekHours.parse(it) }?.at(arrival) ?: unlisted(arrival)
    val left = state.until?.let { it - arrival }
    val avoided = p.id in want.avoid
    val favourite = p.id in want.favourites
    val cost = way.seconds / 60.0 +
        (if (charge == null) 6.0 else (charge / 100.0 * MINUTES_PER_ZLOTY).coerceAtMost(30.0)) +
        (if (want.bank.accept(p, op)?.sure == true) 0.0 else 15.0) +
        when (state.open) { Open.YES, Open.MAYBE -> 0.0; Open.UNKNOWN -> 4.0; Open.NO -> 1_000.0 } +
        // A closed door costs the whole walk, so it has to be much closer to be worth the try.
        when (state.doubt) { null -> 0.0; Doubt.SUNDAY -> 8.0; Doubt.HOLIDAY, Doubt.NIGHT -> 20.0 } +
        (if (left != null && left < 10) 8.0 else 0.0) +
        (if (p.apart != null) 8.0 else 0.0) +
        (if (avoided || p.out) 10_000.0 else 0.0) -
        (if (favourite) 2.0 else 0.0)
    Offer(spot, p, way, fee, charge, state, cost, favourite, avoided, op)
}.minBy { it.cost }

enum class Why { FREE, CHEAPER, OPEN, SURER, WORKS, FAVOURITE }

/** Why the recommended place is not simply the nearest one. */
data class Reason(val extraMinutes: Int, val why: Why, val saved: Long = 0)

fun reason(best: Offer, nearest: Offer): Reason? {
    if (best.spot === nearest.spot) return null
    val saved = (nearest.charge ?: 0) - (best.charge ?: 0)
    val why = when {
        nearest.avoided || nearest.point.out -> Why.WORKS
        nearest.state.open == Open.NO -> Why.OPEN
        best.fee?.free == true && nearest.fee?.free != true -> Why.FREE
        saved > 0 -> Why.CHEAPER
        best.state.open == Open.YES && nearest.state.open != Open.YES -> Why.SURER
        (nearest.state.until ?: Long.MAX_VALUE) < (best.state.until ?: Long.MAX_VALUE) -> Why.OPEN
        best.favourite -> Why.FAVOURITE
        else -> return null
    }
    return Reason((best.minutes - nearest.minutes).coerceAtLeast(0), why, saved.coerceAtLeast(0))
}
