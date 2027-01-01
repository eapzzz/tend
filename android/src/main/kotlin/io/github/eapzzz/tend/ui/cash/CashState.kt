package io.github.eapzzz.tend.ui.cash

import androidx.compose.runtime.Stable
import io.github.eapzzz.tend.cash.Cash
import io.github.eapzzz.tend.cash.CashChoice
import io.github.eapzzz.tend.cash.CashGlance
import io.github.eapzzz.tend.cash.Fix
import io.github.eapzzz.tend.cash.Mark
import io.github.eapzzz.tend.cash.bank
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.withContext
import kotlinx.datetime.toKotlinLocalDateTime
import tend.core.TendJson
import tend.core.cash.CashBank
import tend.core.cash.CashFilter
import tend.core.cash.CashMall
import tend.core.cash.CashPlace
import tend.core.cash.CashPoint
import tend.core.cash.CashRules
import tend.core.cash.MallSpot
import tend.core.cash.Offer
import tend.core.cash.Op
import tend.core.cash.Spot
import tend.core.cash.WalkGraph
import tend.core.cash.WalkTile
import tend.core.cash.Want
import tend.core.cash.Way
import tend.core.cash.door
import tend.core.cash.does
import tend.core.cash.fee
import tend.core.cash.guess
import tend.core.cash.localMinutes
import tend.core.cash.metres
import tend.core.cash.offer
import tend.core.cash.spots

/** Where walking times are counted from. */
data class Origin(val lat: Double, val lon: Double, /** Null: the owner's own position. */ val name: String? = null, val vague: Boolean = false)

enum class Order(val label: String) { BEST("Najlepsze"), NEAR("Najbliższe"), CHEAP("Najtańsze") }

/** Machines for one moment and one place, best first. */
data class Answer(
    val offers: List<Offer> = emptyList(),
    val best: Offer? = null,
    /** The truly nearest one, open or not, recommended or not. */
    val nearest: Offer? = null,
    /** The best one to take cash out of, when the owner wants to see those too. */
    val atm: Offer? = null,
    val origin: Origin? = null,
    /** Walking times follow streets; otherwise everything is an estimate. */
    val routed: Boolean = false,
    /** Along the way: minutes added to the walk to the destination, by spot. */
    val extra: Map<String, Int> = emptyMap(),
    /** Local minutes the answer was made for. */
    val now: Long = 0,
    val loading: Boolean = true,
)

fun nowMinutes(): Long = LocalDateTime.now().toKotlinLocalDateTime().localMinutes()

@Stable
@OptIn(ExperimentalCoroutinesApi::class)
class CashState(val cash: Cash, scope: CoroutineScope) {
    val filter = MutableStateFlow(CashFilter())
    val order = MutableStateFlow(Order.BEST)
    /** Grosze; lives only as long as the screen. */
    val amount = MutableStateFlow<Long?>(null)
    val fix = MutableStateFlow<Fix?>(null)
    /** Looking around a chosen place instead of here. */
    val around = MutableStateFlow<CashPlace?>(null)
    /** Along the way to this place. */
    val towards = MutableStateFlow<CashPlace?>(null)

    /** Id of the machine whose details are open. */
    val picked = MutableStateFlow<String?>(null)

    val marks: StateFlow<Map<String, Mark>> = cash.marks.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    /** Follows the phone only in steps, so times do not flicker while it lies still. */
    val origin: StateFlow<Origin?> = flow {
        var last: Origin? = null
        var accuracy = 0f
        combine(fix, around, ::Pair).collect { (f, a) ->
            val before = last?.takeIf { it.name == null }
            if (a != null) last = Origin(a.lat, a.lon, a.name)
            else if (f == null) last = null
            else if (before == null || metres(before.lat, before.lon, f.lat, f.lon) >= 20 || f.accuracy < accuracy * 0.5f) {
                last = Origin(f.lat, f.lon, vague = f.vague); accuracy = f.accuracy
            }
            emit(last)
        }
    }.stateIn(scope, SharingStarted.Eagerly, null)

    /** The filters over the map together with what is chosen for good. */
    private val rule: StateFlow<CashFilter> = combine(filter, cash.choice) { f, c -> f.copy(unsure = f.unsure || c.unsure, atms = c.atms) }.stateIn(scope, SharingStarted.Eagerly, CashFilter())

    private data class Terms(val points: List<CashPoint>, val rules: CashRules, val choice: CashChoice, val filter: CashFilter)
    private val terms: Flow<Terms> = combine(cash.points.mapNotNull { it }, cash.rules, cash.choice, rule, ::Terms)

    /** Every place in Poland that fits, for the map. */
    val spots: StateFlow<List<Spot>?> = terms.distinctUntilChanged().transformLatest { t ->
        val bank = t.rules.bank(t.choice.now)
        val account = t.choice.now.account
        // The cheapest machine of a branch gives it its place on the map.
        emit(if (t.points.isEmpty()) null // Still on their way; "nothing fits" would be a lie.
        else if (bank == null) emptyList() else spots(t.points) { t.filter.op(it, bank, account) }.map { s -> if (s.points.size == 1) s else Spot(s.points.sortedWith(compareBy({ !it.does(s.op) }, { bank.fee(it, account, s.op)?.of(null) ?: Long.MAX_VALUE })), s.op) })
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, null)

    private data class Ask(val spots: List<Spot>, val origin: Origin?, val towards: CashPlace?, val want: Want?, val filter: CashFilter, val order: Order, val picked: String?)

    private val minute = flow { while (true) { emit(nowMinutes()); delay(60_000 - System.currentTimeMillis() % 60_000) } }
    private val want: Flow<Want?> = combine(cash.rules, cash.choice, amount, marks, minute) { rules, choice, amount, marks, now ->
        val clock = System.currentTimeMillis()
        rules.bank(choice.now)?.let { b ->
            Want(b, choice.now.account, now, amount, marks.values.filter { it.favourite }.mapTo(HashSet()) { it.id }, marks.values.filter { (it.brokenUntil ?: 0) > clock }.mapTo(HashSet()) { it.id })
        }
    }

    val answer: StateFlow<Answer> = combine(combine(spots.mapNotNull { it }, origin, towards, ::Triple), want, combine(rule, order, picked, ::Triple)) { (s, o, t), w, (f, r, p) -> Ask(s, o, t, w, f, r, p) }
        .distinctUntilChanged()
        .transformLatest { ask ->
            val o = ask.origin
            if (o == null || ask.want == null) { emit(Answer(loading = false)); return@transformLatest }
            val near = candidates(ask)
            val known = paths?.takeIf { it.origin == o && it.towards == ask.towards }
            val need = tiles(o, ask.towards, near, ask.picked)
            // Known streets answer at once; otherwise what there is first, the streets when they come.
            emit(settle(ask, near, known))
            if (known == null || !known.streets.key.containsAll(need)) walk(o, ask.towards, need)?.let { emit(settle(ask, near, it)) }
        }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, Answer())

    /** The nearest places by air: enough for the list, few enough to route in one go. */
    private fun candidates(ask: Ask): List<Spot> {
        val o = ask.origin!!
        val to = ask.towards
        fun far(s: Spot) = metres(o.lat, o.lon, s.lat, s.lon) + if (to != null) metres(to.lat, to.lon, s.lat, s.lon) else 0.0
        // As many of each kind, or the ATMs of a city centre would leave no room for a deposit.
        val room = IntArray(Op.entries.size) { 60 }
        val near = ask.spots.map { it to far(it) }.sortedBy { it.second }.map { it.first }.filter { room[it.op.ordinal]-- > 0 }
        val picked = ask.picked?.let { id -> ask.spots.firstOrNull { s -> s.points.any { it.id == id } } }
        return if (picked == null || picked in near) near else near + picked
    }

    // --- walking

    private class Streets(val key: Set<Pair<Int, Int>>, val graph: WalkGraph)
    private class Paths(val origin: Origin, val towards: CashPlace?, val streets: Streets, val from: WalkGraph.Reach, val to: WalkGraph.Reach?)
    @Volatile private var streets: Streets? = null
    @Volatile private var paths: Paths? = null

    /** Footpath tiles around the dozen closest, who decide; those further out may stay estimates. */
    private fun tiles(o: Origin, to: CashPlace?, near: List<Spot>, picked: String?): List<Pair<Int, Int>> {
        fun close(s: Spot, km: Int) = metres(o.lat, o.lon, s.lat, s.lon) < km * 1_000
        val aims = near.filter { close(it, 5) }.groupBy { it.op }.values.flatMap { it.take(12) } + near.filter { s -> close(s, 8) && s.points.any { it.id == picked } }
        return WalkTile.covering(o.lat, o.lon, aims.map { it.lat to it.lon } + listOfNotNull(to?.takeIf { metres(o.lat, o.lon, it.lat, it.lon) < 10_000 }?.let { it.lat to it.lon })).take(9)
    }

    /** Joins the tiles and walks them once from the origin. Null when there are no streets to walk on. */
    private suspend fun walk(o: Origin, to: CashPlace?, need: List<Pair<Int, Int>>): Paths? {
        val have = streets
        val ground = if (have != null && have.key.containsAll(need)) have else {
            val got = coroutineScope { need.map { (x, y) -> async { cash.tile(x, y) } }.awaitAll() }.filterNotNull()
            // The tile under the owner's feet is the one that cannot be missing.
            if (got.none { it.x == WalkTile.x(o.lon) && it.y == WalkTile.y(o.lat) }) return null
            Streets(got.mapTo(HashSet()) { it.x to it.y }, WalkGraph(got)).also { streets = it }
        }
        val from = ground.graph.from(o.lat, o.lon) ?: return null
        return Paths(o, to, ground, from, to?.let { ground.graph.from(it.lat, it.lon) }).also { paths = it }
    }

    /** The walk to a place along the streets already loaded, for drawing; along the way also from there to the destination. */
    fun line(lat: Double, lon: Double, room: Room? = null): List<DoubleArray> {
        // Into a mall through its door and on through the halls.
        val door = room?.tour?.from?.spot; val plan = room?.model?.plan
        if (door == null || plan == null) return outside(lat, lon)
        val inside = room.tour.trail.let { t -> DoubleArray(t.size * 2) { i -> if (i % 2 == 0) plan.lat(t.y(i / 2) * 10.0) else plan.lon(t.x(i / 2) * 10.0) } }
        // Both street paths run towards the door, one from each end of the journey.
        return outside(plan.lat(door.y.toDouble()), plan.lon(door.x.toDouble())).map { if (it.isEmpty()) it else it + inside }
    }

    /** The part of it under the open sky: to the machine, or to the door of its mall. */
    fun approach(lat: Double, lon: Double, room: Room?): DoubleArray? = room?.tour?.from?.spot?.let { d -> outside(room.model.plan.lat(d.y.toDouble()), room.model.plan.lon(d.x.toDouble())).firstOrNull() } ?: outside(lat, lon).firstOrNull()

    private fun outside(lat: Double, lon: Double): List<DoubleArray> = paths?.takeIf { it.origin == origin.value }?.let { p ->
        val first = p.from.to(lat, lon)?.line
        val second = p.to?.takeIf { p.towards == towards.value }?.to(lat, lon)?.line
        if (second != null) listOf(first ?: doubleArrayOf(), second) else listOfNotNull(first)
    }.orEmpty()

    private fun settle(ask: Ask, near: List<Spot>, paths: Paths?): Answer {
        val o = ask.origin!!; val want = ask.want!!
        val extra = HashMap<String, Int>()
        val straightOn = ask.towards?.let { t -> paths?.from?.to(t.lat, t.lon)?.seconds ?: guess(metres(o.lat, o.lon, t.lat, t.lon)).seconds }
        fun price(s: Spot, op: Op): Offer {
            val made = offer(s, want, op) { p -> paths?.from?.to(p.lat, p.lon)?.let { Way(it.seconds, it.metres, exact = !o.vague) } ?: guess(metres(o.lat, o.lon, p.lat, p.lon)) }
            val way = made.way
            return if (ask.towards == null || straightOn == null) made else {
                val onwards = paths?.to?.to(s.lat, s.lon)?.seconds ?: guess(metres(ask.towards.lat, ask.towards.lon, s.lat, s.lon)).seconds
                val more = ((way.seconds + onwards - straightOn + 30) / 60).coerceAtLeast(0)
                extra[s.id] = more
                // Along the way only the detour costs time.
                made.copy(cost = made.cost - way.seconds / 60.0 + more)
            }
        }
        val fits = near.map { price(it, it.op) }.filter { ask.filter.fits(it) }
        val deposits = fits.filter { it.op == Op.DEPOSIT }
        // A machine that does both may be the nearest one to take cash out of, too.
        val atm = if (!ask.filter.atms) null else near.filter { s -> s.points.any { ask.filter.fits(it, want.bank, want.account, Op.WITHDRAW) } }
            .map { price(it, Op.WITHDRAW) }.filter { it.usable && ask.filter.fits(it) }.minByOrNull { it.cost }
        val sorted = when (ask.order) {
            Order.BEST -> fits.sortedBy { it.cost }
            Order.NEAR -> fits.sortedBy { extra[it.spot.id]?.times(60) ?: it.way.seconds }
            Order.CHEAP -> fits.sortedWith(compareBy({ it.charge ?: Long.MAX_VALUE }, { it.cost }))
        }
        val best = deposits.filter { it.usable }.minByOrNull { it.cost }
        if (best != null && o.name == null && ask.towards == null) cash.glance = CashGlance(best.minutes, best.way.exact, best.fee?.free == true, System.currentTimeMillis())
        return Answer(sorted, best, deposits.filter { !it.avoided }.minByOrNull { extra[it.spot.id]?.times(60) ?: it.way.seconds }, atm, o, paths != null, extra, want.now, loading = false)
    }

    /** A favourite that is not what it was when the owner last opened it. */
    data class Change(val was: CashPoint, val words: String, val gone: Boolean)
    val changes: Flow<List<Change>> = combine(cash.points.mapNotNull { it?.takeIf(List<CashPoint>::isNotEmpty) }, marks) { points, marks ->
        val known = marks.values.filter { it.favourite && it.known != null }
        if (known.isEmpty()) return@combine emptyList()
        val byId = points.associateBy { it.id }
        known.mapNotNull { m ->
            val was = runCatching { TendJson.decodeFromString<CashPoint>(m.known!!) }.getOrNull() ?: return@mapNotNull null
            changeWords(was, byId[m.id])?.let { Change(was, it, byId[m.id] == null) }
        }
    }.flowOn(Dispatchers.Default)

    fun noticed(c: Change) {
        val now = cash.points.value?.firstOrNull { it.id == c.was.id }
        if (now == null) cash.mark(c.was.id) { it.copy(favourite = false, known = null) } else cash.mark(c.was.id) { it.copy(known = TendJson.encodeToString(now)) }
    }

    // --- one machine

    fun bank(): CashBank? = cash.rules.value.bank(cash.choice.value.now)

    private fun want(bank: CashBank, avoid: String? = null): Want {
        val marks = marks.value; val clock = System.currentTimeMillis()
        return Want(
            bank, cash.choice.value.now.account, nowMinutes(), amount.value, marks.values.filter { it.favourite }.mapTo(HashSet()) { it.id },
            marks.values.filter { (it.brokenUntil ?: 0) > clock }.mapTo(HashSet()) { it.id }.apply { if (avoid != null) add(avoid) },
        )
    }

    private fun way(p: CashPoint): Way {
        val o = origin.value ?: return guess(0.0)
        return paths?.takeIf { it.origin == o }?.from?.to(p.lat, p.lon)?.let { Way(it.seconds, it.metres, !o.vague) } ?: guess(metres(o.lat, o.lon, p.lat, p.lon))
    }

    /** What the owner can do at this machine; one that no longer fits a filter still does what it does. */
    fun op(p: CashPoint): Op = bank()?.let { rule.value.op(p, it, cash.choice.value.now.account) } ?: if (p.deposit) Op.DEPOSIT else Op.WITHDRAW

    /** Exactly this machine, also one from a task or the map that is far outside the answer. */
    fun offerFor(id: String): Offer? {
        val bank = bank() ?: return null
        val spot = spots.value?.firstOrNull { s -> s.points.any { it.id == id } } ?: cash.points.value?.firstOrNull { it.id == id }?.let { Spot(listOf(it), op(it)) } ?: return null
        val point = spot.points.first { it.id == id }
        return offer(Spot(listOf(point), op(point)), want(bank), walk = ::way).copy(spot = spot)
    }

    /** The other machines a few steps away or in the same building, nearest first, with the metres between. */
    fun beside(p: CashPoint): List<Pair<CashPoint, Int>> {
        val door = p.address.door()
        return spots.value.orEmpty().flatMap { it.points }.filter { it.id != p.id }.map { it to metres(p.lat, p.lon, it.lat, it.lon).toInt() }
            .filter { (q, m) -> m <= 30 || m <= 250 && door != null && q.address.door() == door }.sortedBy { it.second }
    }

    // --- inside a mall

    /** What is known about a machine that stands in a mall: the plan, the place on it and the way from the best door. */
    class Room(val id: String, val mall: CashMall, val model: MallModel, val spot: MallSpot?, val beside: List<String>, val tour: Tour?)

    private var kept: MallModel? = null
    fun modelNow(mall: CashMall): MallModel? = kept?.takeIf { it.plan.id == mall.id }
    suspend fun model(mall: CashMall): MallModel? = modelNow(mall) ?: cash.inside(mall)?.let { walk -> withContext(Dispatchers.Default) { MallModel(walk) } }?.also { kept = it }

    /** Null: it stands in no mall with a plan, or the plan cannot be had now. */
    suspend fun room(p: CashPoint): Room? {
        for (mall in cash.malls.value.filter { it.holds(p.lat, p.lon) }) {
            val model = model(mall) ?: continue
            return withContext(Dispatchers.Default) {
                if (!model.walk.holds(p)) return@withContext null
                val spot = model.plan.stand(p, marks.value[p.id]?.level)
                Room(p.id, mall, model, spot, spot?.let { model.plan.beside(it) }.orEmpty(), spot?.let { tour(model, null, Stop(it, cash.rules.value.title(p), p.id)) })
            } ?: continue
        }
        return null
    }

    /** Machines that fit the filters and stand in this mall, and where; null when nobody says on which floor. */
    fun machines(model: MallModel): List<Pair<CashPoint, MallSpot?>> = spots.value.orEmpty().asSequence().flatMap { it.points }
        .filter { model.walk.holds(it) }.map { it to model.plan.stand(it, marks.value[it.id]?.level) }.sortedBy { it.second == null }.toList()

    /** The way to a place in a mall; without [from] through the door that makes the whole walk the shortest. Null: the plan knows no way. */
    suspend fun tour(model: MallModel, from: Stop?, to: Stop): Tour? = withContext(Dispatchers.Default) {
        val plan = model.plan
        val reach = model.walk.to(to.spot, stairs = !cash.choice.value.lifts) ?: return@withContext null
        // From another town every door is as good; the one closest to the goal wins.
        val o = origin.value?.takeIf { metres(it.lat, it.lon, plan.lat, plan.lon) < 5_000 }; val known = o?.let { paths?.takeIf { p -> p.origin == o }?.from }
        val start = from ?: model.doors.mapNotNull { d ->
            val spot = MallSpot(d.level, d.x, d.y)
            val inside = reach.seconds(spot) ?: return@mapNotNull null
            val lat = plan.lat(d.y.toDouble()); val lon = plan.lon(d.x.toDouble())
            val outside = if (o == null) 0 else known?.to(lat, lon)?.seconds ?: guess(metres(o.lat, o.lon, lat, lon)).seconds
            Stop(spot, d.name ?: if (d.main) "Wejście główne" else "Wejście", door = true) to inside + outside - if (d.main) 1 else 0
        }.minByOrNull { it.second }?.first ?: return@withContext null
        val route = reach.from(start.spot) ?: return@withContext null
        Tour(start, to, route, model.walk.steps(route), model.levels).takeIf { it.trail.size > 1 }
    }

    /** Hides a machine for a day and answers with the next best one, in the same building too. */
    fun broken(o: Offer): Offer? {
        val until = System.currentTimeMillis() + 24 * 3_600_000L
        cash.mark(o.point.id) { it.copy(brokenUntil = until) }
        val beside = bank()?.let { offer(o.spot, want(it, avoid = o.point.id), o.op, ::way) }
        return (answer.value.offers.filter { it.spot.id != o.spot.id && it.op == o.op } + listOfNotNull(beside)).filter { it.usable }.minByOrNull { it.cost }
    }
}
