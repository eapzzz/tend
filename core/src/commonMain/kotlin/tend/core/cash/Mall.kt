package tend.core.cash

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.serialization.Serializable

/** A building whose shops are mapped room by room, and the box it stands in. */
@Serializable
data class CashMall(val id: Long, val name: String, val south: Double, val west: Double, val north: Double, val east: Double, val floors: Int = 1, val shops: Int = 0) {
    val lat get() = (south + north) / 2
    val lon get() = (west + east) / 2

    /** With room for a door and for a machine drawn a little beside it. */
    fun holds(y: Double, x: Double) = y in south - 0.0002..north + 0.0002 && x in west - 0.0003..east + 0.0003
}

enum class RoomKind { SHOP, FOOD, BANK, CARE, TOILET, LIFT, OTHER }
enum class LinkKind { STAIRS, ESCALATOR, LIFT }

/** The inside of a mall, cut from OpenStreetMap by the server. */
@Serializable
class MallPlan(
    val id: Long, val name: String,
    /** The middle. Every shape counts decimetres east and north from here: x, y, x, y and so on. */
    val lat: Double, val lon: Double,
    /** From the lowest. */
    val floors: List<MallFloor>,
    val links: List<MallLink> = emptyList(),
    val doors: List<MallDoor> = emptyList(),
    val machines: List<MallMachine> = emptyList(),
) {
    fun x(lon: Double) = ((lon - this.lon) * cos(lat * PI / 180) * DM).roundToInt()
    fun y(lat: Double) = ((lat - this.lat) * DM).roundToInt()
    fun lat(y: Double) = lat + y / DM
    fun lon(x: Double) = lon + x / DM / cos(lat * PI / 180)
    fun floor(level: Int) = floors.firstOrNull { it.level == level }

    /** Reject empty drawings and outlying ways before either cache stores them or a grid is allocated. */
    fun usable(): Boolean {
        if (floors.size !in 1..16 || floors.map { it.level }.distinct().size != floors.size) return false
        var left = 0; var right = 0; var bottom = 0; var top = 0
        fun valid(p: IntArray, minSize: Int): Boolean {
            if (p.size < minSize || p.size % 2 != 0 || p.any { it !in -15_000..15_000 }) return false
            for (i in p.indices step 2) {
                left = min(left, p[i]); right = max(right, p[i])
                bottom = min(bottom, p[i + 1]); top = max(top, p[i + 1])
            }
            return true
        }
        for (f in floors) {
            if (f.rooms.isEmpty() || f.rooms.any { it.shape.size > 2_000 || !valid(it.shape, 6) }) return false
            if (f.rooms.none { abs(it.shape.turn()) > 8_000 }) return false
            if (f.halls.any { it.isEmpty() || it.any { r -> !valid(r, 6) } } || f.paths.any { !valid(it, 4) }) return false
        }
        // Each cell is a square metre, with several work arrays used during routing.
        return ((right - left) / 10 + 28) * ((top - bottom) / 10 + 28) * floors.size <= 1_600_000
    }

    /** Where to look for a machine. Null: it stands in this mall, but nobody says on which floor. */
    fun stand(p: CashPoint, level: Int? = null): MallSpot? {
        val x = x(p.lon); val y = y(p.lat)
        // The owner has pointed at it.
        if (level != null && floor(level) != null) return MallSpot(level, x, y)
        val ref = p.id.substringAfter(':')
        machines.firstOrNull { it.ref == ref && (it.sign == null || it.sign == p.sign) }?.let { m -> (m.level ?: floors.singleOrNull()?.level)?.let { return MallSpot(it, m.x, m.y) } }
        machines.firstOrNull { it.sign == p.sign && it.level != null && near(it, x, y) <= 15 }?.let { return MallSpot(it.level!!, it.x, it.y) }
        val told = p.inside?.let { note ->
            if (GROUND.containsMatchIn(note)) 0 else TOLD.find(note)?.groupValues?.drop(1)?.firstOrNull { it.isNotBlank() }?.toIntOrNull()
        }?.takeIf { floor(it) != null }
        val rooms = floors.filter { told == null || it.level == told }.flatMap { f -> f.rooms.filter { it.isPlaceOf(p) }.map { f.level to it } }
        rooms.minByOrNull { (_, r) -> r.away(x, y) }?.takeIf { (_, r) -> rooms.size == 1 || told != null || r.away(x, y) < 250 }?.let { (l, r) -> return MallSpot(l, r.middle[0], r.middle[1], r) }
        (told ?: floors.singleOrNull()?.level)?.let { return MallSpot(it, x, y) }
        // The operator draws it within steps of one somebody found there; good enough to say "probably".
        return machines.filter { it.sign == p.sign && it.level != null }.minByOrNull { near(it, x, y) }?.takeIf { near(it, x, y) <= 120 }?.let { MallSpot(it.level!!, x, y, sure = false) }
    }

    private fun near(m: MallMachine, x: Int, y: Int) = hypot((m.x - x).toDouble(), (m.y - y).toDouble())
    private fun MallRoom.isPlaceOf(p: CashPoint) = if (bank != null) bank == p.sign else name.length > 3 && kind != RoomKind.TOILET && name.words().let { it.isNotEmpty() && p.place.words().containsAll(it) && !this@MallPlan.name.words().containsAll(it) }

    /** Named rooms close to a point, nearest first. */
    fun beside(at: MallSpot, count: Int = 2, within: Int = 150): List<String> = floor(at.level)?.rooms.orEmpty()
        .filter { it.name.isNotEmpty() && it !== at.room && it.kind != RoomKind.LIFT }.map { it to it.away(at.x, at.y) }.filter { it.second <= within }.sortedBy { it.second }.map { it.first.name }.distinct().take(count)

    companion object {
        private const val DM = 1_111_950.0
        // A shop or entrance number in the operator's directions says nothing about the floor.
        private val GROUND = Regex("""\bparter(?:ze)?\b""", RegexOption.IGNORE_CASE)
        private val TOLD = Regex("""(?:\b(?:poziom(?:ie)?|piętr(?:o|ze))\s*([+-]?\d+)\b|(?<!\d)([+-]?\d+)\.?\s*(?:piętr(?:o|ze)|poziom)\b)""", RegexOption.IGNORE_CASE)
        private fun String.words() = lowercase().split(Regex("[^\\p{L}\\d]+")).filter { it.length > 1 }.toSet()
    }
}

@Serializable
class MallFloor(
    val level: Int, val rooms: List<MallRoom>,
    /** Halls people walk in; within one of them a ring inside another is a hole. */
    val halls: List<List<IntArray>> = emptyList(),
    /** Ways somebody mapped inside. */
    val paths: List<IntArray> = emptyList(),
)

@Serializable
class MallRoom(
    val shape: IntArray, val name: String = "", val kind: RoomKind = RoomKind.OTHER,
    /** Whose branch it is, see [CashPoint.sign]. */
    val bank: String? = null,
    /** A stand in the middle of a hall, lower than a wall. */
    val stand: Boolean = false,
) {
    /** The point furthest from every wall: the place for a name, also in a room bent like an L. */
    val middle: IntArray by lazy {
        val xs = shape.filterIndexed { i, _ -> i % 2 == 0 }; val ys = shape.filterIndexed { i, _ -> i % 2 == 1 }
        val x0 = xs.min(); val y0 = ys.min(); val w = xs.max() - x0; val h = ys.max() - y0
        var best = intArrayOf(x0 + w / 2, y0 + h / 2); var room = -1.0
        for (i in 1..15) for (j in 1..15) {
            val x = x0 + w * i / 16; val y = y0 + h * j / 16
            // A hair in favour of the centre, or a long room would put its name at one end.
            val far = if (shape.holds(x, y)) shape.wall(x, y) - hypot((i - 8) * w / 16.0, (j - 8) * h / 16.0) * 0.12 else -1.0
            if (far > room) { room = far; best = intArrayOf(x, y) }
        }
        best
    }

    /** Decimetres to the room; 0 inside. */
    fun away(x: Int, y: Int): Double = if (shape.holds(x, y)) 0.0 else shape.wall(x, y)
}

/** Stairs and escalators go from the first level at the start of [line] to the second at its end; a lift stops at all of them. */
@Serializable
class MallLink(val kind: LinkKind, val levels: IntArray, val line: IntArray, /** An escalator moves one way. */ val oneWay: Boolean = false)

@Serializable class MallDoor(val level: Int, val x: Int, val y: Int, val main: Boolean = false, val name: String? = null)

/** A cash machine as somebody mapped it. */
@Serializable class MallMachine(val x: Int, val y: Int, val level: Int? = null, val ref: String? = null, val sign: String? = null)

/** A place inside. [sure] false: worked out from another list. */
class MallSpot(val level: Int, val x: Int, val y: Int, val room: MallRoom? = null, val sure: Boolean = true)

/** Each side of a closed shape, whether or not its last point repeats the first. */
inline fun IntArray.eachWall(f: (Int, Int, Int, Int) -> Unit) {
    var x = this[size - 2]; var y = this[size - 1]
    for (i in indices step 2) { if (this[i] != x || this[i + 1] != y) f(x, y, this[i], this[i + 1]); x = this[i]; y = this[i + 1] }
}

fun IntArray.holds(x: Int, y: Int): Boolean {
    var inside = false
    eachWall { x1, y1, x2, y2 -> if ((y1 > y) != (y2 > y) && x < (x2 - x1).toDouble() * (y - y1) / (y2 - y1) + x1) inside = !inside }
    return inside
}

/** Decimetres to the nearest side of a shape. */
private fun IntArray.wall(x: Int, y: Int): Double {
    var best = Double.MAX_VALUE
    eachWall { x1, y1, x2, y2 -> best = min(best, distance(x, y, x1, y1, x2, y2)) }
    return best
}

/** Twice the area, positive when the corners go round against the clock. */
private fun IntArray.turn(): Long { var a = 0L; eachWall { x1, y1, x2, y2 -> a += x1.toLong() * y2 - x2.toLong() * y1 }; return a }

/** The same shape with its corners against the clock and none of them twice. */
fun IntArray.tidy(): IntArray {
    val p = ArrayList<Int>()
    eachWall { _, _, x, y -> p += x; p += y }
    val clean = p.toIntArray()
    return if (clean.size < 6 || clean.turn() >= 0) clean else IntArray(clean.size) { clean[clean.size - 2 - it / 2 * 2 + it % 2] }
}

/** Cuts a [tidy] shape into triangles, as numbers of its corners. Rooms have a few dozen corners, so clipping ears is fast enough. */
fun IntArray.triangles(): IntArray {
    val left = (0 until size / 2).toMutableList(); val out = Ints()
    fun cross(a: Int, b: Int, c: Int) = (this[b * 2] - this[a * 2]).toLong() * (this[c * 2 + 1] - this[a * 2 + 1]) - (this[b * 2 + 1] - this[a * 2 + 1]).toLong() * (this[c * 2] - this[a * 2])
    while (left.size > 3) {
        val n = left.size
        // A shape that crosses itself has no ear left at some point; any corner will do then.
        val i = (0 until n).firstOrNull { i ->
            val a = left[(i + n - 1) % n]; val b = left[i]; val c = left[(i + 1) % n]
            cross(a, b, c) > 0 && left.none { p -> p != a && p != b && p != c && cross(a, b, p) >= 0 && cross(b, c, p) >= 0 && cross(c, a, p) >= 0 }
        } ?: 0
        out.add(left[(i + n - 1) % n]); out.add(left[i]); out.add(left[(i + 1) % n]); left.removeAt(i)
    }
    if (left.size == 3) left.forEach(out::add)
    return out.toArray()
}

private fun distance(x: Int, y: Int, x1: Int, y1: Int, x2: Int, y2: Int): Double {
    val dx = (x2 - x1).toDouble(); val dy = (y2 - y1).toDouble()
    val t = if (dx == 0.0 && dy == 0.0) 0.0 else (((x - x1) * dx + (y - y1) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
    return hypot(x1 + dx * t - x, y1 + dy * t - y)
}

/** One floor of a walk: [line] is x and y in turn; [link] leads on to the next one. */
class MallLeg(val level: Int, val line: FloatArray, val link: MallLink? = null, /** The link is walked from its end to its start. */ val back: Boolean = false)

class MallRoute(val legs: List<MallLeg>, val seconds: Int, val metres: Int)

enum class Turn { START, LEFT, RIGHT, STAIRS, ESCALATOR, LIFT, END }

/** What to do at one point of a walk; [metres] is the way to it from the one before. */
class MallStep(val turn: Turn, val level: Int, val x: Int, val y: Int, val metres: Int, /** The nearest name to look for. */ val by: String?, /** The floor a link leads to. */ val to: Int = level)

/**
 * Where one can walk inside, worked out from the plan on a grid of metres. Halls are mapped in
 * few malls; elsewhere they are what the rooms leave free between them. Building it and
 * searching it belong on a background thread.
 */
class MallWalk(val plan: MallPlan) {
    private val west: Int; private val south: Int
    private val w: Int; private val h: Int
    /** Metres to the nearest wall by floor; 0 where one cannot walk. */
    private val room: List<FloatArray>
    private val levels = plan.floors.map { it.level }
    /** Cells that hang together with this one; pieces of floor too small to be a hall are gaps in the drawing. */
    private val island: List<IntArray> by lazy { room.map(::islands) }

    /** What each floor stands on, for drawing: rooms and halls in one outline with a rim; a ring inside another is a hole. */
    val plates: List<List<IntArray>> get() = made
    private val made = ArrayList<List<IntArray>>()

    /** Is it in this building, and not only in the box around it? */
    fun holds(p: CashPoint) = holds(plan.x(p.lon), plan.y(p.lat))
    fun holds(x: Int, y: Int) = x in west..(west + w * CELL) && y in south..(south + h * CELL) && plates.any { rings -> rings.any { r -> r.holds(x, y) || r.wall(x, y) <= 120 } }

    /** Link ends as cells: node at the start, node at the end. */
    internal class Joint(val a: Int, val b: Int, val seconds: Float, val metres: Float, val oneWay: Boolean, val link: MallLink)
    private val joints = ArrayList<Joint>()
    private val jointsOf = HashMap<Int, MutableList<Joint>>()

    init {
        val shapes = plan.floors.flatMap { f -> f.rooms.map { it.shape } + f.halls.flatten() + f.paths }
        var x0 = Int.MAX_VALUE; var y0 = Int.MAX_VALUE; var x1 = Int.MIN_VALUE; var y1 = Int.MIN_VALUE
        for (s in shapes) for (i in s.indices step 2) { x0 = min(x0, s[i]); x1 = max(x1, s[i]); y0 = min(y0, s[i + 1]); y1 = max(y1, s[i + 1]) }
        west = x0 - EDGE * CELL; south = y0 - EDGE * CELL
        w = (x1 - x0) / CELL + 2 * EDGE; h = (y1 - y0) / CELL + 2 * EDGE
        room = plan.floors.map(::ground)
        for (l in plan.links) {
            fun end(level: Int, x: Int, y: Int): Int? = levels.indexOf(level).takeIf { it >= 0 }?.let { f -> cellNear(f, x, y, 80)?.let { f * w * h + it } }
            val n = l.line.size
            if (l.kind == LinkKind.LIFT) for (i in l.levels.indices) for (k in i + 1 until l.levels.size) {
                val a = end(l.levels[i], l.line[0], l.line[1]) ?: continue; val b = end(l.levels[k], l.line[0], l.line[1]) ?: continue
                joints += Joint(a, b, 30f + 6 * abs(l.levels[k] - l.levels[i]), 0f, false, l)
            } else {
                val a = end(l.levels[0], l.line[0], l.line[1]) ?: continue; val b = end(l.levels[1], l.line[n - 2], l.line[n - 1]) ?: continue
                var long = 0.0
                for (i in 2 until n step 2) long += hypot((l.line[i] - l.line[i - 2]) / 10.0, (l.line[i + 1] - l.line[i - 1]) / 10.0)
                joints += Joint(a, b, (long / if (l.kind == LinkKind.STAIRS) 0.6 else 0.8).toFloat() + 2, long.toFloat(), l.oneWay, l)
            }
        }
        for (j in joints) { jointsOf.getOrPut(j.a) { ArrayList() } += j; jointsOf.getOrPut(j.b) { ArrayList() } += j }
    }

    private fun cellX(x: Int) = ((x - west) / CELL).coerceIn(0, w - 1)
    private fun cellY(y: Int) = ((y - south) / CELL).coerceIn(0, h - 1)
    private fun midX(c: Int) = west + c % w * CELL + CELL / 2
    private fun midY(c: Int) = south + c / w * CELL + CELL / 2

    /** True for the cells whose middle lies inside the rings. */
    private fun fill(into: BooleanArray, rings: List<IntArray>, value: Boolean = true) {
        val y0 = rings.minOf { r -> (1 until r.size step 2).minOf { r[it] } }; val y1 = rings.maxOf { r -> (1 until r.size step 2).maxOf { r[it] } }
        val cuts = ArrayList<Double>()
        for (cy in cellY(y0)..cellY(y1)) {
            val y = south + cy * CELL + CELL / 2.0
            cuts.clear()
            for (r in rings) r.eachWall { ax, ay, bx, by -> if ((ay > y) != (by > y)) cuts += (bx - ax) * (y - ay) / (by - ay) + ax }
            cuts.sort()
            for (i in 0 until cuts.size - 1 step 2) for (cx in cellX(cuts[i].toInt())..cellX(cuts[i + 1].toInt())) {
                val x = west + cx * CELL + CELL / 2.0
                if (x >= cuts[i] && x < cuts[i + 1]) into[cy * w + cx] = value
            }
        }
    }

    /** Metres from each cell to the nearest one of [to], near enough for walls. */
    private fun far(to: (Int) -> Boolean): FloatArray {
        val d = FloatArray(w * h) { if (to(it)) 0f else FAR }
        fun pull(c: Int, from: Int, by: Float) { if (d[from] + by < d[c]) d[c] = d[from] + by }
        for (y in 0 until h) for (x in 0 until w) {
            val c = y * w + x
            if (x > 0) pull(c, c - 1, 1f)
            if (y > 0) { pull(c, c - w, 1f); if (x > 0) pull(c, c - w - 1, DIAGONAL); if (x < w - 1) pull(c, c - w + 1, DIAGONAL) }
        }
        for (y in h - 1 downTo 0) for (x in w - 1 downTo 0) {
            val c = y * w + x
            if (x < w - 1) pull(c, c + 1, 1f)
            if (y < h - 1) { pull(c, c + w, 1f); if (x < w - 1) pull(c, c + w + 1, DIAGONAL); if (x > 0) pull(c, c + w - 1, DIAGONAL) }
        }
        return d
    }

    private fun ground(f: MallFloor): FloatArray {
        val taken = BooleanArray(w * h)
        for (r in f.rooms) fill(taken, listOf(r.shape))
        val open = BooleanArray(w * h)
        for (rings in f.halls) fill(open, rings)
        val shops = f.rooms.filter { !it.stand }
        val hall = far { open[it] }
        val reached = shops.count { r -> r.shape.indices.step(2).any { hall[cellY(r.shape[it + 1]) * w + cellX(r.shape[it])] <= 2.5f } }
        if (reached < shops.size * 0.6) between(taken).forEachIndexed { i, on -> if (on) open[i] = true }
        made += outline(BooleanArray(w * h) { taken[it] || open[it] })
        for (i in open.indices) if (taken[i]) open[i] = false
        for (p in f.paths) for (i in 2 until p.size step 2) {
            val n = (hypot((p[i] - p[i - 2]).toDouble(), (p[i + 1] - p[i - 1]).toDouble()) / (CELL / 2)).toInt() + 1
            for (k in 0..n) {
                val c = cellY(p[i - 1] + (p[i + 1] - p[i - 1]) * k / n) * w + cellX(p[i - 2] + (p[i] - p[i - 2]) * k / n)
                for (dy in -1..1) for (dx in -1..1) (c + dy * w + dx).let { if (it in open.indices && !taken[it]) open[it] = true }
            }
        }
        return far { !open[it] }.also { d -> for (i in d.indices) if (!open[i]) d[i] = 0f }
    }

    /** Edges of a shape made of cells, walked with the inside on the left and freed of the steps cells leave. */
    private fun outline(on: BooleanArray): List<IntArray> {
        // Slits between rooms close up, and a rim of a metre and a half stays around the walls.
        val near = far { on[it] }
        val back = far { near[it] > 2.5f }
        fun full(x: Int, y: Int) = x in 0 until w && y in 0 until h && back[y * w + x] > 1f
        // Corners are numbered on a grid one larger than the cells.
        val row = w + 1
        val out = HashMap<Int, Ints>()
        fun edge(ax: Int, ay: Int, bx: Int, by: Int) { out.getOrPut(ay * row + ax) { Ints() }.add(by * row + bx) }
        for (y in 0 until h) for (x in 0 until w) if (full(x, y)) {
            if (!full(x, y - 1)) edge(x, y, x + 1, y)
            if (!full(x + 1, y)) edge(x + 1, y, x + 1, y + 1)
            if (!full(x, y + 1)) edge(x + 1, y + 1, x, y + 1)
            if (!full(x - 1, y)) edge(x, y + 1, x, y)
        }
        val rings = ArrayList<IntArray>()
        while (out.isNotEmpty()) {
            val start = out.keys.first(); var at = start
            val ring = Ints()
            do {
                ring.add(west + at % row * CELL); ring.add(south + at / row * CELL)
                val ends = out.getValue(at); val next = ends.pop()
                if (ends.size == 0) out.remove(at)
                at = next
            } while (at != start)
            val all = ring.toArray()
            // Cut in two halves: a closed line has no straight line to compare its corners with.
            val half = all.size / 4 * 2
            val flat = FloatArray(all.size + 2) { all[it % all.size].toFloat() }
            val ringed = bare(flat.copyOfRange(0, half + 2), 11f) + bare(flat.copyOfRange(half, flat.size), 11f).let { it.copyOfRange(2, it.size - 2) }
            if (ringed.size >= 6 && abs(area(ringed)) > 4_000) rings += IntArray(ringed.size) { ringed[it].roundToInt() }
        }
        return rings
    }

    private fun area(p: FloatArray): Float { var a = 0f; for (i in p.indices step 2) { val k = (i + 2) % p.size; a += p[i] * p[k + 1] - p[k] * p[i + 1] }; return a / 2 }

    /** The space rooms enclose: grow them until halls close up, fill what is inside, then take the growth back. */
    private fun between(taken: BooleanArray): BooleanArray {
        val near = far { taken[it] }
        val outside = BooleanArray(w * h)
        val stack = Ints()
        fun visit(c: Int) { if (!outside[c] && near[c] > REACH) { outside[c] = true; stack.add(c) } }
        for (x in 0 until w) { visit(x); visit((h - 1) * w + x) }
        for (y in 0 until h) { visit(y * w); visit(y * w + w - 1) }
        while (stack.size > 0) {
            val c = stack.pop(); val x = c % w
            if (x > 0) visit(c - 1); if (x < w - 1) visit(c + 1); if (c >= w) visit(c - w); if (c < w * (h - 1)) visit(c + w)
        }
        val back = far { outside[it] }
        return BooleanArray(w * h) { back[it] > REACH + 0.5f }
    }

    private fun islands(d: FloatArray): IntArray {
        val size = IntArray(w * h); val seen = BooleanArray(w * h)
        val stack = Ints()
        for (s in d.indices) if (d[s] > 0 && !seen[s]) {
            val all = Ints(); seen[s] = true; stack.add(s)
            while (stack.size > 0) { val c = stack.pop(); all.add(c); around(c) { n, _ -> if (d[n] > 0 && !seen[n]) { seen[n] = true; stack.add(n) } } }
            for (i in 0 until all.size) size[all[i]] = all.size
        }
        return size
    }

    private inline fun around(c: Int, f: (Int, Float) -> Unit) {
        val x = c % w; val y = c / w
        for (dy in -1..1) for (dx in -1..1) if ((dx != 0 || dy != 0) && x + dx in 0 until w && y + dy in 0 until h) f(c + dy * w + dx, if (dx != 0 && dy != 0) DIAGONAL else 1f)
    }

    /** The nearest cell to walk on, at most [within] decimetres away. */
    private fun cellNear(floor: Int, x: Int, y: Int, within: Int = 250): Int? {
        val d = room[floor]; val cx = cellX(x); val cy = cellY(y)
        val r = within / CELL
        var best: Int? = null; var off = within.toDouble()
        for (yy in max(0, cy - r)..min(h - 1, cy + r)) for (xx in max(0, cx - r)..min(w - 1, cx + r)) {
            val c = yy * w + xx
            if (d[c] <= 0 || island[floor][c] < 40) continue
            val m = hypot((midX(c) - x).toDouble(), (midY(c) - y).toDouble())
            if (m < off) { off = m; best = c }
        }
        return best
    }

    /** Cells in front of a room; for a spot in a hall the nearest one. */
    private fun ends(at: MallSpot): List<Int> {
        val f = levels.indexOf(at.level); if (f < 0) return emptyList()
        val inside = at.room ?: plan.floors[f].rooms.firstOrNull { it.shape.holds(at.x, at.y) }
        val front = if (inside == null) emptyList() else {
            val s = inside.shape; val out = ArrayList<Int>()
            s.eachWall { x1, y1, x2, y2 ->
                val n = (hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()) / CELL).toInt() + 1
                for (k in 0..n) {
                    val c = cellY(y1 + (y2 - y1) * k / n) * w + cellX(x1 + (x2 - x1) * k / n)
                    around(c) { e, _ -> if (room[f][e] > 0 && island[f][e] >= 40) out += e }
                }
            }
            out.distinct()
        }
        return front.ifEmpty { listOfNotNull(cellNear(f, at.x, at.y)) }.map { f * w * h + it }
    }

    /** Ways from everywhere to one place. [stairs] false: only lifts. Null when nobody can stand there. */
    fun to(place: MallSpot, stairs: Boolean = true): Reach? {
        val goal = ends(place).ifEmpty { return null }
        val size = w * h
        val cost = FloatArray(size * levels.size) { Float.POSITIVE_INFINITY }
        val next = IntArray(size * levels.size) { -1 }
        // Two links may share both landings. Keep the actual permitted one, including direction.
        val used = HashMap<Int, Joint>()
        val heap = Heap()
        for (g in goal) { cost[g] = 0f; heap.push(g, 0f) }
        fun reach(n: Int, t: Float, from: Int, via: Joint? = null) {
            if (t >= cost[n]) return
            cost[n] = t; next[n] = from; heap.push(n, t)
            if (via != null) used[n] = via else if (n in jointsOf) used.remove(n)
        }
        while (heap.size > 0) {
            val t = heap.topCost; val n = heap.pop()
            if (t > cost[n]) continue
            val f = n / size; val d = room[f]
            val here = n % size
            around(here) { c, m ->
                // Two touching corners do not make a doorway.
                if (m > 1f && (d[here / w * w + c % w] == 0f || d[c / w * w + here % w] == 0f)) return@around
                if (d[c] > 0) reach(f * size + c, t + m / PACE * squeeze(d[c]), n)
            }
            // Backwards: what counts is whether one can get from there to here.
            jointsOf[n]?.forEach { j ->
                if (!stairs && j.link.kind != LinkKind.LIFT) return@forEach
                if (j.b == n) reach(j.a, t + j.seconds, n, j) else if (!j.oneWay) reach(j.b, t + j.seconds, n, j)
            }
        }
        return Reach(place, cost, next, used)
    }

    /** Nobody walks along the wall, and a slit between two rooms is a slip of the pencil. */
    private fun squeeze(wall: Float) = if (wall < 1.5f) 8f else if (wall < 3.5f) 1f + (3.5f - wall) * 0.35f else 1f

    inner class Reach internal constructor(private val place: MallSpot, private val cost: FloatArray, private val next: IntArray, private val used: Map<Int, Joint>) {
        private fun best(from: MallSpot): Int? = ends(from).filter { cost[it] < Float.POSITIVE_INFINITY }.minByOrNull { cost[it] }

        fun seconds(from: MallSpot): Int? = from(from)?.seconds

        fun from(start: MallSpot): MallRoute? {
            val size = w * h
            var n = best(start) ?: return null
            val legs = ArrayList<MallLeg>()
            var cells = Ints().apply { add(n % size) }
            var metres = 0.0; var seconds = 0.0
            fun close(level: Int, link: MallLink?, back: Boolean) {
                val line = straight(level, cells.toArray(), if (legs.isEmpty()) start else null, if (link == null) place else null)
                for (i in 2 until line.size step 2) metres += hypot(line[i] - line[i - 2], line[i + 1] - line[i - 1]) / 10.0
                legs += MallLeg(levels[level], line, link, back)
            }
            while (next[n] >= 0) {
                val m = next[n]
                if (m / size != n / size) {
                    val j = used.getValue(n)
                    close(n / size, j.link, back = j.a != n)
                    metres += j.metres; seconds += j.seconds
                    cells = Ints()
                }
                cells.add(m % size); n = m
            }
            close(n / size, null, false)
            val stairs = seconds
            seconds = 0.0
            for (l in legs) for (i in 2 until l.line.size step 2) seconds += hypot(l.line[i] - l.line[i - 2], l.line[i + 1] - l.line[i - 1]) / 10.0 / PACE
            return MallRoute(legs, (seconds + stairs).roundToInt(), metres.roundToInt())
        }
    }

    /** Pulls a walk over cells tight, as far as walls allow. */
    private fun straight(floor: Int, cells: IntArray, from: MallSpot?, to: MallSpot?): FloatArray {
        val d = room[floor]
        val out = ArrayList<Float>()
        fun add(c: Int) { out += midX(c).toFloat(); out += midY(c).toFloat() }
        // From the very door and to the very machine, unless they are deep in a room.
        if (from != null && from.room == null && hypot(midX(cells[0]) - from.x.toDouble(), midY(cells[0]) - from.y.toDouble()) < 80) { out += from.x.toFloat(); out += from.y.toFloat() }
        var i = 0
        add(cells[0])
        while (i < cells.size - 1) {
            var k = i + 1; var tight = min(d[cells[i]], d[cells[k]])
            for (e in i + 2 until min(cells.size, i + 400)) {
                tight = min(tight, d[cells[e]])
                if (clear(d, cells[i], cells[e], min(tight, 2f))) k = e
            }
            add(cells[k]); i = k
        }
        if (to != null && to.room == null && plan.floors[floor].rooms.none { it.shape.holds(to.x, to.y) } && hypot(midX(cells.last()) - to.x.toDouble(), midY(cells.last()) - to.y.toDouble()) < 80) { out += to.x.toFloat(); out += to.y.toFloat() }
        return out.toFloatArray()
    }

    private fun clear(d: FloatArray, a: Int, b: Int, wall: Float): Boolean {
        val ax = a % w; val ay = a / w; val dx = b % w - ax; val dy = b / w - ay
        val n = max(abs(dx), abs(dy)) * 2
        for (i in 1 until n) if (d[(ay + (dy * i + n / 2.0) / n).toInt() * w + (ax + (dx * i + n / 2.0) / n).toInt()] < wall) return false
        return true
    }

    /** A walk in words: where to turn and what stands there. */
    fun steps(r: MallRoute): List<MallStep> {
        val out = ArrayList<MallStep>()
        var walked = 0.0
        fun say(turn: Turn, level: Int, x: Float, y: Float, to: Int = level) {
            out += MallStep(turn, level, x.roundToInt(), y.roundToInt(), walked.roundToInt(), plan.beside(MallSpot(level, x.roundToInt(), y.roundToInt()), 1).firstOrNull(), to)
            walked = 0.0
        }
        r.legs.forEachIndexed { n, leg ->
            val p = bare(leg.line)
            if (n == 0) say(Turn.START, leg.level, p[0], p[1])
            for (i in 2 until p.size step 2) {
                walked += hypot(p[i] - p[i - 2], p[i + 1] - p[i - 1]) / 10.0
                if (i + 3 >= p.size) break
                val ax = p[i] - p[i - 2]; val ay = p[i + 1] - p[i - 1]; val bx = p[i + 2] - p[i]; val by = p[i + 3] - p[i + 1]
                val cross = ax * by - ay * bx; val dot = ax * bx + ay * by
                // Sharper than about 40 degrees is a turn, anything less is the hall bending.
                if (dot < 0.77 * sqrt((ax * ax + ay * ay) * (bx * bx + by * by))) say(if (cross > 0) Turn.LEFT else Turn.RIGHT, leg.level, p[i], p[i + 1])
            }
            val x = p[p.size - 2]; val y = p[p.size - 1]
            val link = leg.link
            if (link == null) say(Turn.END, leg.level, x, y)
            else say(when (link.kind) { LinkKind.STAIRS -> Turn.STAIRS; LinkKind.ESCALATOR -> Turn.ESCALATOR; LinkKind.LIFT -> Turn.LIFT }, leg.level, x, y, r.legs[n + 1].level)
        }
        return out
    }

    /** Without the corners nobody would notice while walking. */
    private fun bare(p: FloatArray, tolerance: Float = 40f): FloatArray {
        if (p.size <= 4) return p
        val ax = p[0]; val ay = p[1]; val dx = p[p.size - 2] - ax; val dy = p[p.size - 1] - ay
        val long = hypot(dx, dy)
        var worst = 0f; var at = 0
        for (i in 2 until p.size - 2 step 2) {
            val off = if (long < 1f) hypot(p[i] - ax, p[i + 1] - ay) else abs((p[i] - ax) * dy - (p[i + 1] - ay) * dx) / long
            if (off > worst) { worst = off; at = i }
        }
        if (worst < tolerance) return floatArrayOf(ax, ay, p[p.size - 2], p[p.size - 1])
        return bare(p.copyOfRange(0, at + 2), tolerance) + bare(p.copyOfRange(at, p.size), tolerance).let { it.copyOfRange(2, it.size) }
    }

    /** Can somebody walk here? For tests and for drawing the floor. */
    fun open(level: Int, x: Int, y: Int): Boolean = levels.indexOf(level).let { it >= 0 && room[it][cellY(y) * w + cellX(x)] > 0 }

    companion object {
        /** Decimetres in a cell of the grid. */
        private const val CELL = 10
        /** Empty cells around the building. */
        private const val EDGE = 14
        /** Half the width of the widest hall the rooms can enclose, metres. */
        private const val REACH = 9f
        private const val FAR = 1e6f
        private const val DIAGONAL = 1.4142f
        /** Metres a second among people and shop windows. */
        private const val PACE = 1.2f
    }
}
