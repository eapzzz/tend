package tend.server.cash

import kotlinx.serialization.Serializable
import tend.core.cash.BRANCHES
import tend.core.cash.CashPoint
import tend.core.cash.WeekHours
import tend.core.cash.door
import tend.core.cash.metres
import tend.core.cash.sign

/**
 * Bank branches and numbered machines as people mapped them for OpenStreetMap. The lists draw a
 * machine in a mall anywhere on the mall, sometimes in another building; a mapped branch stands
 * within metres of its door.
 */
object Branches {
    /** [bank] for a branch, [ref] for a machine whose device number somebody read off it. */
    @Serializable data class Branch(val lat: Double, val lon: Double, val bank: String? = null, val ref: String? = null, val door: String? = null, val level: String? = null)

    /** The banks of [BRANCHES] by the name they have on the map. */
    private val names = mapOf(
        "mbank" to "\\bmbank", "ing" to "\\bing\\b", "erste" to "\\berste|santander(?! consumer)", "alior" to "\\balior", "millennium" to "\\bmillenn?ium",
        "velo" to "\\bvelo", "bnpp" to "\\bbnp\\b", "creditagricole" to "agricole",
    ).mapValues { Regex(it.value) }

    fun read(answer: Overpass.Answer): List<Branch> = answer.elements.mapNotNull { e ->
        val t = e.tags
        val lat = e.lat ?: e.center?.lat ?: return@mapNotNull null; val lon = e.lon ?: e.center?.lon ?: return@mapNotNull null
        if (t["amenity"] == "atm") return@mapNotNull t["ref"]?.let { Branch(lat, lon, ref = Lists.device(it.trim())) }
        val name = listOfNotNull(t["brand"], t["name"], t["operator"]).joinToString(" ").lowercase()
        val bank = names.entries.firstOrNull { it.value in name }?.key ?: return@mapNotNull null
        Branch(lat, lon, bank, door = "${t["addr:street"]} ${t["addr:housenumber"]}".door(), level = t["level"])
    }

    /** Banks whose own machines are on no list Tend reads; the map knows about half of them. */
    private val unlisted = mapOf("pekao" to Regex("pekao"), "pko" to Regex("\\bpko (bp|bank)|^(bankomat )?pko$"), "euronet-millennium" to names.getValue("millennium"))

    /** Whose branch or machine a mapped thing is, as [tend.core.cash.sign] names it. */
    fun sign(tags: Map<String, String>): String? {
        val named = listOfNotNull(tags["operator"], tags["brand"], tags["network"], tags["name"]).map { it.trim().lowercase() }
        val bank = (names.entries + unlisted.entries).firstOrNull { (_, name) -> named.any { name in it } }?.key ?: networks.firstOrNull { n -> named.any { n in it.replace(" ", "") } }
        return BRANCHES[bank] ?: bank
    }
    private val networks = listOf("euronet", "planetcash", "cashline")

    /** Machines of those banks as people mapped them. */
    fun machines(answer: Overpass.Answer): List<CashPoint> = answer.elements.mapNotNull { e ->
        val t = e.tags
        if (t["amenity"] != "atm" || t["access"] in setOf("no", "private")) return@mapNotNull null
        val named = listOfNotNull(t["operator"], t["brand"], t["network"], t["name"]).map { it.trim().lowercase() }
        val network = unlisted.entries.firstOrNull { (_, name) -> named.any { name in it } }?.key ?: return@mapNotNull null
        val hours = t["opening_hours"]?.let(WeekHours::osm)?.encode()
        CashPoint(
            "osm:${e.type}/${e.id}", network, "", listOfNotNull(t["addr:street"], t["addr:housenumber"]).joinToString(" "), t["addr:city"].orEmpty(),
            e.lat ?: e.center?.lat ?: return@mapNotNull null, e.lon ?: e.center?.lon ?: return@mapNotNull null,
            hours, hours?.let { "osm" }, inside = floor(t["level"]), sources = listOf("osm"), deposit = t["cash_in"] == "yes", withdraw = t["cash_out"] != "no",
        )
    }

    /** The mapped ones that no list has: a machine of the same bank next to it is the same machine. */
    fun missing(mapped: List<CashPoint>, listed: List<CashPoint>): List<CashPoint> {
        val here = listed.groupBy { it.sign }
        return mapped.filter { m -> here[m.sign].orEmpty().none { metres(it.lat, it.lon, m.lat, m.lon) <= MALL } }
    }

    /** Two branches of one bank are never this close, so the one there is the one meant. */
    private const val SAME = 60.0
    /** The same for a branch mapped without an address: a mall is large, and its map pin is anywhere on it. */
    private const val MALL = 100.0
    private const val NEAR = 400.0
    /** Under one address, or with one number, only the drawing can be wrong. */
    private const val TOWN = 3_000.0

    /** Where the machine really stands, when somebody mapped it; [known] are the positions of its address. */
    fun find(p: CashPoint, all: List<Branch>, known: List<List<Double>>): Branch? {
        fun off(b: Branch) = metres(p.lat, p.lon, b.lat, b.lon)
        val device = p.id.substringAfter(':')
        all.firstOrNull { it.ref == device && off(it) <= TOWN }?.let { return it }
        val bank = BRANCHES[p.network] ?: return null
        // The machines of some banks also stand in shops; mBank's never do.
        if (bank != "mbank" && names.getValue(bank) !in p.place.lowercase()) return null
        val mine = all.filter { it.bank == bank && off(it) <= TOWN }.sortedBy(::off)
        val door = p.address.door()
        mine.firstOrNull { door != null && it.door == door }?.let { return it }
        fun wrong(lat: Double, lon: Double) = known.minOfOrNull { (y, x) -> metres(lat, lon, y, x) }
        return mine.firstOrNull { b ->
            val off = off(b)
            off <= SAME || b.door == null && (off <= MALL || off <= NEAR && (wrong(b.lat, b.lon) ?: return@firstOrNull false) < wrong(p.lat, p.lon)!!)
        }
    }

    /** "Poziom +1"; the ground floor and odd notes say nothing worth reading. */
    fun floor(level: String?): String? = level?.toIntOrNull()?.takeIf { it != 0 }?.let { "Poziom " + if (it > 0) "+$it" else "$it" }
}
