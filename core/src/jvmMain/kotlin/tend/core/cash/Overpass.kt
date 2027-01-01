package tend.core.cash

import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.serialization.Serializable

/** Questions to OpenStreetMap's Overpass service and what becomes of the answers. */
object Overpass {
    const val URL = "https://overpass-api.de/api/interpreter"
    /** One of the two machines behind [URL], the one that packs its answers: a tile of a city centre is 2 MB from it and 14 MB from the other. */
    const val PACKED = "https://lz4.overpass-api.de/api/interpreter"

    @Serializable class Answer(val elements: List<Element> = emptyList(), val remark: String? = null)
    @Serializable class Centre(val lat: Double, val lon: Double)
    @Serializable
    class Element(
        val type: String, val id: Long, val lat: Double? = null, val lon: Double? = null, val center: Centre? = null,
        val nodes: LongArray? = null, val tags: Map<String, String> = emptyMap(),
        val bounds: Box? = null, val geometry: List<Centre?>? = null, val members: List<Member> = emptyList(),
    )
    @Serializable class Box(val minlat: Double, val minlon: Double, val maxlat: Double, val maxlon: Double)
    @Serializable class Member(val type: String, val role: String = "", val geometry: List<Centre?>? = null)

    const val SHOP_HOURS = """[out:json][timeout:180];area["ISO3166-1"="PL"][admin_level=2]->.a;(nwr["opening_hours"]["shop"~"^(supermarket|mall|department_store|wholesale|doityourself)$"](area.a);nwr["opening_hours"]["amenity"="fuel"](area.a););out tags center qt;"""

    const val BRANCHES = """[out:json][timeout:180];area["ISO3166-1"="PL"][admin_level=2]->.a;(nwr["amenity"="bank"](area.a);nwr["amenity"="atm"](area.a););out tags center qt;"""

    /** A question about the whole country asked about some fifty kilometres around a place instead: a second and a megabyte. */
    fun around(question: String, lat: Double, lon: Double) = question.replace(POLAND, "").replace("(area.a)", "")
        .replaceFirst(";", "[bbox:${box(lat - 0.25, lon - 0.4, lat + 0.25, lon + 0.4)}];")
    private const val POLAND = """area["ISO3166-1"="PL"][admin_level=2]->.a;"""
    private fun box(vararg edges: Double) = edges.joinToString(",") { "%.4f".format(java.util.Locale.ROOT, it) }

    fun paths(x: Int, y: Int): String {
        val box = box(y * WalkTile.HEIGHT, x * WalkTile.WIDTH, (y + 1) * WalkTile.HEIGHT, (x + 1) * WalkTile.WIDTH)
        return """[out:json][timeout:90];way["highway"]["highway"!~"^(motorway|motorway_link|trunk|trunk_link|construction|proposed|raceway|bus_guideway|busway|escape|via_ferrata)$"]($box);out body;>;out skel qt;"""
    }

    private val walkers = setOf("yes", "designated", "permissive", "destination")

    fun walkable(tags: Map<String, String>): Boolean {
        val foot = tags["foot"]
        return when {
            foot in walkers -> true
            foot != null && foot != "customers" -> false
            tags["access"] in setOf("no", "private", "permit", "agricultural", "forestry", "military") -> false
            // A cycleway without a word about walking is for bicycles in Poland.
            else -> tags["highway"] != "cycleway"
        }
    }

    /** Streets between crossings become single edges, with bends kept to about two metres. */
    fun tile(x: Int, y: Int, answer: Answer): WalkTile {
        val south = y * WalkTile.HEIGHT; val west = x * WalkTile.WIDTH
        val at = HashMap<Long, DoubleArray>()
        for (e in answer.elements) if (e.type == "node" && e.lat != null && e.lon != null) at[e.id] = doubleArrayOf(e.lat, e.lon)
        val ways = answer.elements.filter { it.type == "way" && it.nodes != null && walkable(it.tags) }
        val uses = HashMap<Long, Int>()
        for (w in ways) for (n in w.nodes!!) uses.merge(n, 1, Int::plus)
        fun inside(p: DoubleArray) = p[0] >= south && p[0] < south + WalkTile.HEIGHT && p[1] >= west && p[1] < west + WalkTile.WIDTH
        // A piece belongs to the tile of its middle, so neighbours never both have it. A node
        // outside may be a crossing the answer does not know about, so it always stays one.
        fun crossing(n: Long) = uses.getValue(n) > 1 || !inside(at.getValue(n))

        val index = LinkedHashMap<Long, Int>()
        val edges = ArrayList<Int>()
        for (w in ways) {
            val steps = if (w.tags["highway"] == "steps") 1 else 0
            val nodes = w.nodes!!.filter { it in at }
            var run = ArrayList<Long>()
            fun close() {
                if (run.size > 1) {
                    val points = run.map { at.getValue(it) }
                    val long = points.zipWithNext { a, b -> metres(a[0], a[1], b[0], b[1]) }.sum()
                    val bends = simplify(points).drop(1).dropLast(1)
                    edges += listOf(index.getOrPut(run.first()) { index.size }, index.getOrPut(run.last()) { index.size }, (long * 10).roundToInt(), steps, bends.size)
                    var py = (points[0][0] * 1e5).roundToInt(); var px = (points[0][1] * 1e5).roundToInt()
                    for (b in bends) {
                        val by = (b[0] * 1e5).roundToInt(); val bx = (b[1] * 1e5).roundToInt()
                        edges += by - py; edges += bx - px; py = by; px = bx
                    }
                }
                run = ArrayList()
            }
            for (i in 1 until nodes.size) {
                val a = at.getValue(nodes[i - 1]); val b = at.getValue(nodes[i])
                if (!inside(doubleArrayOf((a[0] + b[0]) / 2, (a[1] + b[1]) / 2))) { close(); continue }
                if (run.isEmpty()) run += nodes[i - 1]
                run += nodes[i]
                if (crossing(nodes[i])) close()
            }
            close()
        }
        val flat = LongArray(index.size * 3)
        var id = 0L; var py = 0L; var px = 0L; var k = 0
        for (n in index.keys) {
            val p = at.getValue(n); val ny = (p[0] * 1e5).roundToLong(); val nx = (p[1] * 1e5).roundToLong()
            flat[k++] = n - id; flat[k++] = ny - py; flat[k++] = nx - px
            id = n; py = ny; px = nx
        }
        return WalkTile(x, y, flat, edges.toIntArray())
    }

    /** Douglas and Peucker: drops bends that stand out less than [tolerance] metres. */
    fun simplify(p: List<DoubleArray>, tolerance: Double = 2.0): List<DoubleArray> {
        if (p.size < 3) return p
        val a = p.first(); val b = p.last()
        val sx = metres(a[0], a[1], a[0], b[1]) * if (b[1] < a[1]) -1 else 1
        val sy = metres(a[0], a[1], b[0], a[1]) * if (b[0] < a[0]) -1 else 1
        val long = hypot(sx, sy)
        var worst = 0.0; var at = 0
        for (i in 1 until p.size - 1) {
            val px = metres(a[0], a[1], a[0], p[i][1]) * if (p[i][1] < a[1]) -1 else 1
            val py = metres(a[0], a[1], p[i][0], a[1]) * if (p[i][0] < a[0]) -1 else 1
            val t = if (long < 0.5) 0.0 else ((px * sx + py * sy) / (long * long)).coerceIn(0.0, 1.0)
            val off = hypot(px - t * sx, py - t * sy)
            if (off > worst) { worst = off; at = i }
        }
        return if (worst <= tolerance) listOf(a, b) else simplify(p.subList(0, at + 1)).dropLast(1) + simplify(p.subList(at, p.size))
    }
}
