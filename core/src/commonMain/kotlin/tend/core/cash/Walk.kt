package tend.core.cash

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/**
 * Footpaths of one cell of a fixed grid, cut from OpenStreetMap by the server. Streets
 * between two crossings are one edge; crossings keep their OpenStreetMap id, so
 * neighbouring tiles join by it.
 */
@Serializable
class WalkTile(
    val x: Int,
    val y: Int,
    /** id, latitude, longitude for each crossing (degrees x 100 000), each as the difference to the one before. */
    val nodes: LongArray,
    /** from, to, decimetres, 1 for steps, count of bends, then the bends as differences. */
    val edges: IntArray,
) {
    companion object {
        const val WIDTH = 0.06
        const val HEIGHT = 0.04
        fun x(lon: Double) = floor(lon / WIDTH).toInt()
        fun y(lat: Double) = floor(lat / HEIGHT).toInt()

        /** Tiles that cover the way from a point to its candidates, with room for a detour to a bridge; nearest first. */
        fun covering(lat: Double, lon: Double, others: List<Pair<Double, Double>>, room: Double = 0.006): List<Pair<Int, Int>> {
            val lats = others.map { it.first } + lat
            val lons = others.map { it.second } + lon
            return (x(lons.min() - room * 1.5)..x(lons.max() + room * 1.5)).flatMap { tx ->
                (y(lats.min() - room)..y(lats.max() + room)).map { ty -> tx to ty }
            }.sortedBy { (tx, ty) -> metres(lat, lon, (ty + 0.5) * HEIGHT, (tx + 0.5) * WIDTH) }
        }
    }
}

/** A walk along streets; [line] is latitude and longitude in turn. */
class Walk(val seconds: Int, val metres: Int, val line: DoubleArray)

/** Streets joined from tiles. Building it and searching it belong on a background thread. */
class WalkGraph(tiles: List<WalkTile>) {
    private val lat: DoubleArray
    private val lon: DoubleArray

    // Edges side by side: ends, seconds, metres, and where the bends start in [shape].
    private val a = Ints(); private val b = Ints()
    private val time = Floats(); private val length = Floats()
    private val shapeAt = Ints(); private val shape = Floats64()

    /** Edges of a node: firstEdge[n] until firstEdge[n + 1] in [edgesOf]. */
    private val firstEdge: IntArray
    private val edgesOf: IntArray
    private val island: IntArray
    private val islandSize: IntArray
    private val cells = HashMap<Long, Ints>()

    init {
        val index = HashMap<Long, Int>()
        val lats = Floats64(); val lons = Floats64()
        for (t in tiles) {
            val local = IntArray(t.nodes.size / 3)
            var id = 0L; var y = 0L; var x = 0L
            for (i in local.indices) {
                id += t.nodes[i * 3]; y += t.nodes[i * 3 + 1]; x += t.nodes[i * 3 + 2]
                local[i] = index.getOrPut(id) { lats.add(y / 1e5); lons.add(x / 1e5); lats.size - 1 }
            }
            var i = 0
            while (i < t.edges.size) {
                val from = local[t.edges[i]]; val to = local[t.edges[i + 1]]
                val m = t.edges[i + 2] / 10f
                val bends = t.edges[i + 4]
                a.add(from); b.add(to); length.add(m); time.add(m / (if (t.edges[i + 3] == 1) STEPS else SPEED).toFloat())
                shapeAt.add(shape.size)
                var by = (lats[from] * 1e5).roundToInt(); var bx = (lons[from] * 1e5).roundToInt()
                for (k in 0 until bends) {
                    by += t.edges[i + 5 + k * 2]; bx += t.edges[i + 6 + k * 2]
                    shape.add(by / 1e5); shape.add(bx / 1e5)
                }
                i += 5 + bends * 2
            }
        }
        shapeAt.add(shape.size)
        lat = lats.toArray(); lon = lons.toArray()

        firstEdge = IntArray(lat.size + 1)
        for (e in 0 until a.size) { firstEdge[a[e] + 1]++; firstEdge[b[e] + 1]++ }
        for (n in lat.indices) firstEdge[n + 1] += firstEdge[n]
        val fill = firstEdge.copyOf()
        edgesOf = IntArray(a.size * 2)
        for (e in 0 until a.size) { edgesOf[fill[a[e]]++] = e; edgesOf[fill[b[e]]++] = e }

        // Yards mapped without a link to the street are islands; nobody starts a walk there.
        island = IntArray(lat.size) { -1 }
        val sizes = Ints()
        val stack = Ints()
        for (n in lat.indices) if (island[n] < 0) {
            var count = 0
            island[n] = sizes.size; stack.add(n)
            while (stack.size > 0) {
                val v = stack.pop(); count++
                for (k in firstEdge[v] until firstEdge[v + 1]) {
                    val w = other(edgesOf[k], v)
                    if (island[w] < 0) { island[w] = sizes.size; stack.add(w) }
                }
            }
            sizes.add(count)
        }
        islandSize = sizes.toArray()

        for (e in 0 until a.size) eachSegment(e) { y1, x1, y2, x2, _ ->
            for (cy in cellY(min(y1, y2))..cellY(max(y1, y2))) for (cx in cellX(min(x1, x2))..cellX(max(x1, x2))) {
                val list = cells.getOrPut(cell(cy, cx)) { Ints() }
                if (list.size == 0 || list[list.size - 1] != e) list.add(e)
            }
        }
    }

    val isEmpty get() = a.size == 0

    private fun other(e: Int, n: Int) = if (a[e] == n) b[e] else a[e]
    private fun cellY(v: Double) = floor(v / 0.001).toInt()
    private fun cellX(v: Double) = floor(v / 0.0015).toInt()
    private fun cell(y: Int, x: Int) = y.toLong() * 1_000_000 + x

    /** Calls back with each straight piece and the metres of the edge before it. */
    private inline fun eachSegment(e: Int, f: (Double, Double, Double, Double, Double) -> Unit) {
        var y = lat[a[e]]; var x = lon[a[e]]; var done = 0.0
        val end = shapeAt[e + 1]
        var i = shapeAt[e]
        while (true) {
            val last = i >= end
            val ny = if (last) lat[b[e]] else shape[i]
            val nx = if (last) lon[b[e]] else shape[i + 1]
            f(y, x, ny, nx, done)
            if (last) break
            done += metres(y, x, ny, nx); y = ny; x = nx; i += 2
        }
    }

    /** The nearest street: which edge, how far along it, and how far away from it. */
    internal class Snap(val edge: Int, val along: Double, val off: Double, val lat: Double, val lon: Double)

    private fun snap(y: Double, x: Double): Snap? {
        var best: Snap? = null
        // The biggest connected piece may miss a bank of the river; any sizeable one will do.
        val enough = min(200, islandSize.maxOrNull() ?: 0)
        for (ring in 0..4) {
            for (cy in cellY(y) - ring..cellY(y) + ring) for (cx in cellX(x) - ring..cellX(x) + ring) {
                if (max(abs(cy - cellY(y)), abs(cx - cellX(x))) != ring) continue
                val list = cells[cell(cy, cx)] ?: continue
                for (k in 0 until list.size) {
                    val e = list[k]
                    if (islandSize[island[a[e]]] < enough) continue
                    eachSegment(e) { y1, x1, y2, x2, before ->
                        val w = metres(y1, x1, y2, x2)
                        // Projection in metres, on a plane small enough to be flat.
                        val sx = metres(y1, x1, y1, x2) * if (x2 < x1) -1 else 1
                        val sy = metres(y1, x1, y2, x1) * if (y2 < y1) -1 else 1
                        val px = metres(y1, x1, y1, x) * if (x < x1) -1 else 1
                        val py = metres(y1, x1, y, x1) * if (y < y1) -1 else 1
                        val t = if (w < 0.01) 0.0 else ((px * sx + py * sy) / (w * w)).coerceIn(0.0, 1.0)
                        val my = y1 + (y2 - y1) * t; val mx = x1 + (x2 - x1) * t
                        val off = metres(y, x, my, mx)
                        if (off < (best?.off ?: MAX_OFF)) best = Snap(e, before + w * t, off, my, mx)
                    }
                }
            }
            // A closer street may still lie one ring further out.
            if (ring > 0 && best != null) break
        }
        return best
    }

    /** Walking times from one point to everywhere within [limit] seconds; null when no street is near. */
    fun from(y: Double, x: Double, limit: Int = 5400): Reach? {
        val start = snap(y, x) ?: return null
        val cost = FloatArray(lat.size) { Float.MAX_VALUE }
        val via = IntArray(lat.size) { -1 }
        val heap = Heap()
        fun reach(n: Int, t: Float, e: Int) { if (t < cost[n] && t <= limit) { cost[n] = t; via[n] = e; heap.push(n, t) } }
        val share = (start.along / max(length[start.edge].toDouble(), 0.1)).coerceIn(0.0, 1.0).toFloat()
        val lead = (start.off * DETOUR / SPEED).toFloat()
        reach(a[start.edge], lead + time[start.edge] * share, START)
        reach(b[start.edge], lead + time[start.edge] * (1 - share), START)
        while (heap.size > 0) {
            val t = heap.topCost; val n = heap.pop()
            if (t > cost[n]) continue
            for (k in firstEdge[n] until firstEdge[n + 1]) { val e = edgesOf[k]; reach(other(e, n), t + time[e], e) }
        }
        return Reach(y, x, start, cost, via)
    }

    inner class Reach internal constructor(private val y: Double, private val x: Double, private val start: Snap, private val cost: FloatArray, private val via: IntArray) {
        fun to(ty: Double, tx: Double): Walk? {
            val end = snap(ty, tx) ?: return null
            val e = end.edge
            val tail = end.off * DETOUR
            val points = Floats64()
            fun add(py: Double, px: Double) { points.add(py); points.add(px) }
            if (e == start.edge) {
                val m = abs(end.along - start.along)
                val seconds = m / length[e].coerceAtLeast(0.1f) * time[e] + (start.off + end.off) * DETOUR / SPEED
                add(y, x); add(start.lat, start.lon)
                val bends = bendsBetween(e, min(start.along, end.along), max(start.along, end.along))
                val order = if (start.along <= end.along) bends.indices else bends.indices.reversed()
                for (i in order) add(bends[i].first, bends[i].second)
                add(end.lat, end.lon); add(ty, tx)
                return Walk(seconds.roundToInt(), (m + (start.off + end.off) * DETOUR).roundToInt(), points.toArray())
            }
            val share = (end.along / max(length[e].toDouble(), 0.1)).coerceIn(0.0, 1.0).toFloat()
            val overA = cost[a[e]] + time[e] * share
            val overB = cost[b[e]] + time[e] * (1 - share)
            if (min(overA, overB) >= Float.MAX_VALUE / 2) return null
            val last = if (overA <= overB) a[e] else b[e]
            var walked = start.off * DETOUR + tail + if (last == a[e]) end.along else length[e] - end.along

            // Backwards from the target to the start, then turned round.
            add(ty, tx); add(end.lat, end.lon)
            bendsBetween(e, if (last == a[e]) 0.0 else end.along, if (last == a[e]) end.along else Double.MAX_VALUE)
                .let { if (last == a[e]) it.reversed() else it }.forEach { add(it.first, it.second) }
            var n = last
            while (true) {
                add(lat[n], lon[n])
                val s = via[n]
                if (s == START) {
                    val fromA = n == a[start.edge]
                    bendsBetween(start.edge, if (fromA) 0.0 else start.along, if (fromA) start.along else Double.MAX_VALUE)
                        .let { if (fromA) it else it.reversed() }.forEach { add(it.first, it.second) }
                    walked += if (fromA) start.along else length[start.edge] - start.along
                    break
                }
                walked += length[s]
                val back = if (n == a[s]) (shapeAt[s] until shapeAt[s + 1] step 2) else (shapeAt[s + 1] - 2 downTo shapeAt[s] step 2)
                for (i in back) add(shape[i], shape[i + 1])
                n = other(s, n)
            }
            add(start.lat, start.lon); add(y, x)
            val back = points.toArray()
            val line = DoubleArray(back.size) { i -> back[back.size - 2 - i / 2 * 2 + i % 2] }
            return Walk((min(overA, overB) + tail / SPEED).roundToInt(), walked.roundToInt(), line)
        }

        /** Bends of an edge that lie between two distances from its first end. */
        private fun bendsBetween(e: Int, from: Double, to: Double): List<Pair<Double, Double>> = buildList {
            eachSegment(e) { y1, x1, _, _, before -> if (before > from && before < to && before > 0) add(y1 to x1) }
        }
    }

    companion object {
        /** Metres a second; a little under 5 km/h, what navigation apps assume. */
        const val SPEED = 1.35
        private const val STEPS = 0.7
        /** The last metres to a door are not a straight line either. */
        private const val DETOUR = 1.3
        private const val MAX_OFF = 300.0
        /** Marks a crossing reached straight from the start. */
        private const val START = -2
    }
}

// Plain growing arrays: a city holds some hundred thousand numbers, too many to box.
internal class Ints { var data = IntArray(16); var size = 0
    fun add(v: Int) { if (size == data.size) data = data.copyOf(size * 2); data[size++] = v }
    fun pop() = data[--size]
    operator fun get(i: Int) = data[i]
    fun toArray() = data.copyOf(size) }
private class Floats { var data = FloatArray(16); var size = 0
    fun add(v: Float) { if (size == data.size) data = data.copyOf(size * 2); data[size++] = v }
    operator fun get(i: Int) = data[i] }
private class Floats64 { var data = DoubleArray(16); var size = 0
    fun add(v: Double) { if (size == data.size) data = data.copyOf(size * 2); data[size++] = v }
    operator fun get(i: Int) = data[i]
    fun toArray() = data.copyOf(size) }

/** Smallest cost first. */
internal class Heap {
    private var node = IntArray(256); private var cost = FloatArray(256)
    var size = 0; private set
    val topCost get() = cost[0]
    fun push(n: Int, c: Float) {
        if (size == node.size) { node = node.copyOf(size * 2); cost = cost.copyOf(size * 2) }
        var i = size++
        while (i > 0) { val p = (i - 1) / 2; if (cost[p] <= c) break; node[i] = node[p]; cost[i] = cost[p]; i = p }
        node[i] = n; cost[i] = c
    }
    fun pop(): Int {
        val top = node[0]; val n = node[--size]; val c = cost[size]
        var i = 0
        while (true) {
            var k = i * 2 + 1
            if (k >= size) break
            if (k + 1 < size && cost[k + 1] < cost[k]) k++
            if (cost[k] >= c) break
            node[i] = node[k]; cost[i] = cost[k]; i = k
        }
        node[i] = n; cost[i] = c
        return top
    }
}
