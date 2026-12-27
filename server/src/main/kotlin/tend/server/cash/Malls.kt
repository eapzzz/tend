package tend.server.cash

import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import tend.core.cash.CashMall
import tend.core.cash.CashPoint
import tend.core.cash.LinkKind
import tend.core.cash.MallDoor
import tend.core.cash.MallFloor
import tend.core.cash.MallLink
import tend.core.cash.MallMachine
import tend.core.cash.MallPlan
import tend.core.cash.MallRoom
import tend.core.cash.RoomKind
import tend.core.cash.holds

/** Malls whose inside people mapped for OpenStreetMap: which there are, and the plan of one. */
object Malls {
    /** Before a name of its own it only makes it too long for the map. */
    private val KIND = Regex("^(Centrum|Park|Galeria) Handlow([aey]|o[ -]\\S+)(?= )")

    /** A bank names its stand after the mall it stands in. */
    private val KIOSK = Regex("^m?kiosk w ", RegexOption.IGNORE_CASE)

    /** Every mapped room in Poland with its box, and the buildings that may give a group of them a name. */
    const val INDEX = """[out:json][timeout:180];area["ISO3166-1"="PL"][admin_level=2]->.a;(way["indoor"~"^(room|area)$"](area.a);nwr["shop"="mall"]["name"](area.a);nwr["building"~"^(train_station|retail|commercial)$"]["name"](area.a););out tags bb qt;"""

    /** Rooms closer than this belong together. */
    private const val GAP = 20.0
    private const val DEGREE = 111_195.0

    private fun Overpass.Element.isRoom() = tags["indoor"] == "room" || tags["indoor"] == "area"
    private fun Map<String, String>.isShop() = this["name"] != null && ("shop" in this || "amenity" in this)

    fun read(answer: Overpass.Answer): List<CashMall> {
        val rooms = answer.elements.filter { e ->
            val b = e.bounds
            e.isRoom() && b != null && b.maxlat - b.minlat in 0.0..0.015 && b.maxlon - b.minlon in 0.0..0.025
        }
        val houses = answer.elements.filter { !it.isRoom() && it.bounds != null }
        // Rooms joined by neighbours, found through a coarse grid.
        val group = IntArray(rooms.size) { it }
        fun root(i: Int): Int { var k = i; while (group[k] != k) { group[k] = group[group[k]]; k = group[k] }; return k }
        val cells = HashMap<Pair<Int, Int>, MutableList<Int>>()
        rooms.forEachIndexed { i, r ->
            val b = r.bounds!!; val dy = GAP / DEGREE; val dx = dy / cos(b.minlat * PI / 180)
            for (y in floor((b.minlat - dy) * 2_000).toInt()..floor((b.maxlat + dy) * 2_000).toInt()) for (x in floor((b.minlon - dx) * 2_000).toInt()..floor((b.maxlon + dx) * 2_000).toInt()) {
                val here = cells.getOrPut(y to x) { ArrayList() }
                for (k in here) rooms[k].bounds!!.let { o ->
                    if (o.minlat - dy <= b.maxlat && o.maxlat + dy >= b.minlat && o.minlon - dx <= b.maxlon && o.maxlon + dx >= b.minlon) group[root(i)] = root(k)
                }
                here += i
            }
        }
        return rooms.indices.groupBy(::root).values.mapNotNull { ids ->
            val here = ids.map { rooms[it] }
            val shops = here.count { it.tags.isShop() }
            // An office floor or a hotel has a kiosk or two.
            if (shops < 12 || shops < here.size * 0.08) return@mapNotNull null
            val boxes = here.map { it.bounds!! }
            fun inside(h: Overpass.Box) = boxes.count { (it.minlat + it.maxlat) / 2 in h.minlat..h.maxlat && (it.minlon + it.maxlon) / 2 in h.minlon..h.maxlon }
            val name = houses.map { it to inside(it.bounds!!) }.filter { it.second > here.size * 0.4 }
                .minWithOrNull(compareBy({ it.first.tags["shop"] != "mall" }, { -it.second }))?.first?.tags?.get("name")?.let { full -> full.replace(KIND, "").trim(' ', '"').ifEmpty { full } }
            val floors = here.flatMap { levels(it.tags["level"]) }.groupingBy { it }.eachCount().count { it.value >= FLOOR }
            CashMall(here.minOf { it.id }, name.orEmpty(), boxes.minOf { it.minlat }, boxes.minOf { it.minlon }, boxes.maxOf { it.maxlat }, boxes.maxOf { it.maxlon }, floors.coerceAtLeast(1), shops)
        }.sortedBy { it.id }
    }

    /** Only those with a machine; one without a name on the map takes it from the machines. */
    fun named(malls: List<CashMall>, points: List<CashPoint>): List<CashMall> = malls.mapNotNull { m ->
        val here = points.filter { m.holds(it.lat, it.lon) }.ifEmpty { return@mapNotNull null }
        if (m.name.isNotEmpty()) m else m.copy(name = here.map { it.place.replace(KIOSK, "") }.filter { it.isNotBlank() }.groupBy { it.lowercase() }.values.maxByOrNull { it.size }?.maxBy { n -> n.count(Char::isUpperCase) } ?: "Galeria")
    }

    fun query(m: CashMall): String {
        val box = listOf(m.south - 0.0003, m.west - 0.0005, m.north + 0.0003, m.east + 0.0005).joinToString(",") { "%.5f".format(Locale.ROOT, it) }
        return """[out:json][timeout:60][bbox:$box];(way["indoor"];relation["indoor"];way["highway"~"^(steps|elevator|corridor)$"];way["highway"~"^(footway|pedestrian)$"]["level"];node["highway"="elevator"];node["entrance"];node["amenity"="atm"];node["name"]["shop"];node["name"]["amenity"];);out geom;"""
    }

    /** A floor has at least this many rooms; fewer are a plant room or a mistake. */
    private const val FLOOR = 4

    private val range = Regex("(-?\\d+(?:\\.\\d+)?)-(-?\\d+(?:\\.\\d+)?)")

    /** "0;1", "-1-1" for everything between, "-0.5" for a landing, which counts to the floor above. */
    fun levels(text: String?): List<Int> = exact(text).map { floor(it + 0.5).toInt() }.distinct().ifEmpty { listOf(0) }

    private fun exact(text: String?): List<Double> = text.orEmpty().split(';').flatMap { part ->
        val t = part.trim()
        range.matchEntire(t)?.let { m -> val (a, b) = m.destructured; generateSequence(a.toDouble()) { it + 1 }.takeWhile { it <= b.toDouble() }.take(12).toList() } ?: listOfNotNull(t.toDoubleOrNull())
    }

    private val food = setOf("cafe", "restaurant", "fast_food", "bar", "pub", "ice_cream", "food_court")
    private val care = setOf("hairdresser", "beauty", "optician", "chemist", "cosmetics", "perfumery", "massage", "medical_supply", "hearing_aids", "laundry", "dry_cleaning")

    private fun kind(t: Map<String, String>): RoomKind = when {
        t["highway"] == "elevator" || t["room"] == "elevator" -> RoomKind.LIFT
        t["amenity"] == "toilets" || t["room"] == "toilets" -> RoomKind.TOILET
        t["amenity"] == "bank" || t["amenity"] == "bureau_de_change" -> RoomKind.BANK
        t["amenity"] in food || t["shop"] in setOf("pastry", "bakery", "coffee", "confectionery") -> RoomKind.FOOD
        t["amenity"] == "pharmacy" || t["shop"] in care -> RoomKind.CARE
        t["shop"] != null && t["shop"] != "vacant" -> RoomKind.SHOP
        else -> RoomKind.OTHER
    }

    private class At(val x: Double, val y: Double)

    fun cut(mall: CashMall, answer: Overpass.Answer): MallPlan {
        val lat = mall.lat; val lon = mall.lon
        val east = cos(lat * PI / 180) * 1_111_950
        fun at(p: Overpass.Centre) = At((p.lon - lon) * east, (p.lat - lat) * 1_111_950)
        fun flat(points: List<Overpass.Centre>, tolerance: Double): IntArray =
            Overpass.simplify(points.map { doubleArrayOf(it.lat, it.lon) }, tolerance).flatMap { at(Overpass.Centre(it[0], it[1])).let { p -> listOf(Math.round(p.x).toInt(), Math.round(p.y).toInt()) } }.toIntArray()

        /** Closed shapes of an area: its own, or the rings its members join into. */
        fun rings(e: Overpass.Element): List<IntArray> {
            val open = if (e.type == "way") listOf(e.geometry.orEmpty().filterNotNull()) else e.members.filter { it.type == "way" }.map { it.geometry.orEmpty().filterNotNull() }
            return join(open.filter { it.size > 1 }).filter { it.size > 3 }.map { flat(it, 0.35) }.filter { it.size >= 6 }
        }

        fun Overpass.Element.public() = tags["access"] !in setOf("no", "private", "employees") && tags["foot"] !in setOf("no", "private")
        val ways = answer.elements.filter { it.type != "node" }
        val nodes = answer.elements.filter { it.type == "node" && it.public() && it.lat != null && it.lon != null }
        // An area that sells nothing is a hall, even when named; the others are stands in a hall.
        val (areas, rooms) = ways.filter { e -> e.tags["indoor"] in setOf("room", "area", "corridor", "level") && e.tags["highway"] !in setOf("footway", "steps", "corridor") }
            .partition { it.tags["indoor"] == "corridor" || it.tags["indoor"] == "level" || it.tags["indoor"] == "area" && kind(it.tags) == RoomKind.OTHER && it.tags["shop"] == null }
        val signs = nodes.filter { it.tags.isShop() && it.tags["amenity"] != "atm" }
        val floors = rooms.flatMap { levels(it.tags["level"]) }.groupingBy { it }.eachCount().filter { it.value >= FLOOR }.keys.sorted().ifEmpty { listOf(0) }

        val plans = floors.map { level ->
            fun List<Overpass.Element>.here() = filter { level in levels(it.tags["level"]) }
            MallFloor(
                level,
                rooms.here().flatMap { e ->
                    rings(e).take(if (e.type == "way") 1 else 9).map { s ->
                        // A shop drawn as a dot inside a nameless room.
                        val t = if (e.tags["name"] != null || kind(e.tags) == RoomKind.LIFT) e.tags else signs.firstOrNull { n -> level in levels(n.tags["level"]) && at(Overpass.Centre(n.lat!!, n.lon!!)).let { p -> s.holds(p.x.toInt(), p.y.toInt()) } }?.tags ?: e.tags
                        MallRoom(s, t["name"].orEmpty().trim(), kind(t), if (t["amenity"] == "bank") Branches.sign(t) else null, stand = e.tags["indoor"] == "area")
                    }
                },
                areas.here().filter { it.public() }.map(::rings).filter { it.isNotEmpty() },
                ways.here().filter { it.public() && it.tags["highway"] in setOf("footway", "corridor", "pedestrian") && it.tags["area"] != "yes" }.mapNotNull { e -> e.geometry?.filterNotNull()?.takeIf { it.size > 1 }?.let { flat(it, 0.5) } },
            )
        }

        // Which floor an end of the stairs stands on: the walk that shares its point knows.
        val floorAt = HashMap<Pair<Double, Double>, MutableSet<Int>>()
        for (e in ways) if (e.tags["highway"] in setOf("footway", "corridor", "pedestrian")) { val l = levels(e.tags["level"]); if (l.size == 1 && e.tags["level"] != null) e.geometry.orEmpty().filterNotNull().forEach { floorAt.getOrPut(it.lat to it.lon) { HashSet() } += l } }
        val stairs = ways.filter { it.public() && it.tags["highway"] == "steps" }.mapNotNull { e ->
            val g = e.geometry.orEmpty().filterNotNull().ifEmpty { return@mapNotNull null }
            val l = levels(e.tags["level"]).takeIf { it.size == 2 && e.tags["level"] != null } ?: return@mapNotNull null
            if (l.any { it !in floors }) return@mapNotNull null
            val first = floorAt[g.first().lat to g.first().lon]?.singleOrNull { it in l }; val last = floorAt[g.last().lat to g.last().lon]?.singleOrNull { it in l }
            // Otherwise people write the levels in the order of the drawing.
            val from = first ?: last?.let { l[0] + l[1] - it } ?: l[0]
            val line = flat(g, 0.5)
            val back = e.tags["conveying"] == "backward"
            val ends = intArrayOf(from, l[0] + l[1] - from)
            MallLink(
                if (e.tags["conveying"].let { it != null && it != "no" }) LinkKind.ESCALATOR else LinkKind.STAIRS, if (back) ends.reversedArray() else ends,
                if (back) IntArray(line.size) { line[line.size - 2 - it / 2 * 2 + it % 2] } else line, oneWay = back || e.tags["conveying"] == "forward",
            )
        }
        val shafts = ways.filter { it.public() && (it.tags["highway"] == "elevator" || it.tags["room"] == "elevator") }.mapNotNull { e -> rings(e).firstOrNull()?.let { it to levels(e.tags["level"]) } }
        val lifts = nodes.filter { it.tags["highway"] == "elevator" }.mapNotNull { n ->
            val p = at(Overpass.Centre(n.lat!!, n.lon!!)); val x = p.x.toInt(); val y = p.y.toInt()
            val l = n.tags["level"]?.let(::levels) ?: shafts.firstOrNull { it.first.holds(x, y) }?.second ?: return@mapNotNull null
            l to intArrayOf(x, y)
        }
        val both = lifts + shafts.filter { (s, _) -> lifts.none { s.holds(it.second[0], it.second[1]) } }.map { (s, l) -> l to MallRoom(s).middle }
        val links = stairs + both.mapNotNull { (l, p) -> l.filter { it in floors }.sorted().takeIf { it.size > 1 }?.let { MallLink(LinkKind.LIFT, it.toIntArray(), p) } }

        val ground = floors.minBy { kotlin.math.abs(it) }
        val doors = nodes.filter { it.tags["entrance"] in setOf("yes", "main", "secondary", "shop") }.mapNotNull { n ->
            val p = at(Overpass.Centre(n.lat!!, n.lon!!)); val x = p.x.toInt(); val y = p.y.toInt()
            val level = n.tags["level"]?.let { levels(it).firstOrNull { l -> l in floors } ?: return@mapNotNull null } ?: floorAt[n.lat to n.lon]?.firstOrNull { it in floors } ?: ground
            // A shop's own door from the hall is not a way out.
            if (n.tags["entrance"] == "shop" || plans.first { it.level == level }.rooms.any { r -> !r.stand && r.away(x, y) < 5 && r.kind != RoomKind.OTHER }) return@mapNotNull null
            MallDoor(level, x, y, main = n.tags["entrance"] == "main", name = n.tags["name"] ?: n.tags["ref"])
        }
        val machines = nodes.filter { it.tags["amenity"] == "atm" }.map { n ->
            val p = at(Overpass.Centre(n.lat!!, n.lon!!))
            MallMachine(Math.round(p.x).toInt(), Math.round(p.y).toInt(), n.tags["level"]?.let(::levels)?.firstOrNull { it in floors }, n.tags["ref"]?.let { Lists.device(it.trim()) }, Branches.sign(n.tags))
        }
        return MallPlan(mall.id, mall.name, lat, lon, plans, links, doors, machines)
    }

    /** Pieces of outlines put end to end until they close. */
    private fun join(pieces: List<List<Overpass.Centre>>): List<List<Overpass.Centre>> {
        fun same(a: Overpass.Centre, b: Overpass.Centre) = a.lat == b.lat && a.lon == b.lon
        val left = pieces.toMutableList(); val out = ArrayList<List<Overpass.Centre>>()
        while (left.isNotEmpty()) {
            var ring = left.removeAt(0)
            while (!same(ring.first(), ring.last())) {
                val i = left.indexOfFirst { same(it.first(), ring.last()) || same(it.last(), ring.last()) }
                if (i < 0) break
                val next = left.removeAt(i)
                ring = ring + (if (same(next.first(), ring.last())) next else next.reversed()).drop(1)
            }
            if (same(ring.first(), ring.last())) out += ring
        }
        return out
    }
}
