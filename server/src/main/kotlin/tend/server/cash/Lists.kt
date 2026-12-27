package tend.server.cash

import java.text.Normalizer
import kotlinx.serialization.Serializable
import tend.core.TendJson
import tend.core.cash.CashPoint
import tend.core.cash.WeekHours

/** What one list says today. [asOf] is the date the list prints about itself. */
@Serializable
data class Listing(val points: List<CashPoint>, val asOf: String? = null)

/** Readers of the public locator pages. They throw when a page no longer looks as expected. */
object Lists {
    // --- mBank: a Next.js page with its data in one JSON script.

    @Serializable private class NextData(val props: Props)
    @Serializable private class Props(val pageProps: PageProps)
    @Serializable private class PageProps(val pageDataAttributes: PageData)
    @Serializable private class PageData(val mapInfo: String = "", val atms: Atms)
    @Serializable private class Atms(val data: List<Item>)
    @Serializable private class Item(val attributes: Atm)
    @Serializable
    private class Atm(
        val city: String? = null, val location: String? = null, val address: String? = null, val hours: String? = null,
        val supplier: String? = null, val deviceId: String? = null, val latitude: Double? = null, val longitude: Double? = null,
        val isAtm: Boolean = false, val isCdm: Boolean = false,
    )

    fun mbank(html: String): Listing {
        val data = TendJson.decodeFromString<NextData>(html.between("id=\"__NEXT_DATA__\" type=\"application/json\">", "</script>")).props.pageProps.pageDataAttributes
        val asOf = Regex("stanu na (\\d{2})\\.(\\d{2})\\.(\\d{4})").find(data.mapInfo)?.destructured?.let { (d, m, y) -> "$y-$m-$d" }
        return Listing(data.atms.data.map { it.attributes }.filter { (it.isAtm || it.isCdm) && !it.supplier.orEmpty().endsWith("_Euro") }.mapNotNull { a ->
            val device = a.deviceId?.trim().orEmpty().ifEmpty { return@mapNotNull null }
            val network = network(a.supplier.orEmpty().trim())
            val says = a.hours.orEmpty().split("<br>").map { it.trim() }
            val hours = if (says[0] == "Całodobowo") "24/7" else WeekHours.daily(says[0])?.encode()
            point(
                id = when (network) {
                    "cashline" -> "cashline:$device"
                    "euronet-mbank" -> euronetId(device)
                    else -> "itcard:$device"
                },
                network, a.location, a.address, a.city, a.latitude, a.longitude,
            )?.copy(
                hours = hours, hoursFrom = hours?.let { "bank" }, siteHours = says[0] == "W godzinach pracy obiektu",
                phone = says.any { "mobilna wpłata" in it }, sources = listOf("mbank"), deposit = a.isCdm, withdraw = a.isAtm,
            )
        }.distinctBy { it.id }, asOf)
    }

    private fun network(supplier: String) = when {
        supplier == "mBank" -> "mbank"
        supplier == "PlanetCash" -> "planetcash"
        supplier == "PlanetING" -> "planeting"
        supplier == "CashLine" -> "cashline"
        supplier == "Euronet Poland" -> "euronet-mbank"
        supplier == "PlanetBNPP" -> "bnpp"
        supplier == "CreditAgricole" -> "creditagricole"
        supplier == "Santander" || supplier.startsWith("Erste") -> "erste"
        supplier == "ING" -> "ing"
        supplier.startsWith("NCR") -> "ncr"
        supplier.startsWith("Velo") -> "velo"
        supplier.startsWith("BS ") || "Spółdzielcz" in supplier || supplier == "PlanetBPS" || supplier.startsWith("MBS ") || supplier.startsWith("SBR ") -> "cooperative"
        else -> "other"
    }

    // --- Euronet: a JavaScript array of objects inside the page.

    /** The fourth character of machines in mBank branches changes over time; the rest is the machine. */
    internal fun device(id: String) = if (id.startsWith("MB") && id.length == 8) id.take(3) + id.drop(4) else id
    private fun euronetId(device: String) = "euronet:" + device(device)

    fun euronet(html: String): Listing {
        val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        return Listing(JsRows(html, "var markers1 = [").mapNotNull { row ->
            @Suppress("UNCHECKED_CAST") val m = row as Map<String, Any?>
            fun text(key: String) = m[key] as? String
            val deposit = text("wplata_pln") == "1"; val withdraw = text("wyplata_pln") == "1"
            if (!deposit && !withdraw) return@mapNotNull null
            val device = text("atm")?.trim().orEmpty().ifEmpty { return@mapNotNull null }
            val at = m["position"] as? Map<*, *>
            val hours = days.map { d ->
                when (val h = text("Acc_Cust$d").orEmpty()) {
                    "00:00-00:00" -> emptyList()
                    else -> WeekHours.spans(h)
                }
            }.takeIf { null !in it }?.let { WeekHours(it.filterNotNull()).encode() }
            val blik = text(if (deposit) "blik_wplata" else "blik_wyplata") == "1"
            val network = when (device.take(2)) {
                "MB" -> "euronet-mbank"; "AR", "AB", "RA" -> "euronet-alior"; "SR", "SD", "SA" -> "erste"; "RE" -> "euronet-millennium"
                "KR", "KS" -> "euronet-stefczyk"; "UR" -> "euronet-unicredit"; "BS", "RF" -> "bos"
                // Euronet's own machines are the ones that also take BLIK deposits, and its plain ATMs.
                else -> if (deposit && blik || device.startsWith("PL")) "euronet" else "other"
            }
            point(euronetId(device), network, text("Name"), text("Address"), text("City"), at?.get("lat") as? Double, at?.get("lng") as? Double)
                ?.copy(hours = hours, hoursFrom = hours?.let { "operator" }, blik = blik, sources = listOf("euronet"), deposit = deposit, withdraw = withdraw, phone = !deposit && text("wyplata_zblizeniowa") == "1")
        }.distinctBy { it.id }.toList())
    }

    // --- Cashline: a JavaScript array of arrays.

    fun cashline(html: String): Listing = Listing(JsRows(html, "var mark = [").mapNotNull { row ->
        val r = row as? List<*> ?: return@mapNotNull null
        fun text(i: Int) = r.getOrNull(i) as? String
        val hours = polishWeek(text(5).orEmpty())?.encode()
        point("cashline:${text(10)?.trim().orEmpty().ifEmpty { return@mapNotNull null }}", "cashline", text(2), text(3), text(4), r[0] as? Double, r[1] as? Double)
            ?.copy(hours = hours, hoursFrom = hours?.let { "operator" }, out = text(6) == "0", inside = text(7)?.trim()?.ifEmpty { null }, sources = listOf("cashline"))
    }.distinctBy { it.id }.toList())

    private val dayNames = listOf("pn", "wt", "śr", "czw", "pt", "sob", "ndz")

    /** "pn.-sob. 08:00-22:00 ndz. 09:00-21:00" */
    fun polishWeek(text: String): WeekHours? {
        if (text.trim() == "24 h") return WeekHours.parse("24/7")
        val days = MutableList<List<IntRange>>(7) { emptyList() }
        val rules = Regex("(\\p{L}+)\\.(?:-(\\p{L}+)\\.)?\\s*(\\d[\\d:]*-[\\d:]+)").findAll(text).toList()
        if (rules.isEmpty() || rules.sumOf { it.value.length } < text.count { !it.isWhitespace() }) return null
        for (r in rules) {
            val (from, to, span) = r.destructured
            val first = dayNames.indexOf(from); val last = if (to.isEmpty()) first else dayNames.indexOf(to)
            if (first < 0 || last < first) return null
            for (d in first..last) days[d] = WeekHours.spans(span) ?: return null
        }
        return WeekHours(days)
    }

    // --- Shop hours from OpenStreetMap.

    @Serializable data class Host(val words: Set<String>, val lat: Double, val lon: Double, val hours: String)

    fun hosts(answer: Overpass.Answer): List<Host> = answer.elements.mapNotNull { e ->
        val hours = WeekHours.osm(e.tags["opening_hours"] ?: return@mapNotNull null) ?: return@mapNotNull null
        val words = words(e.tags["name"].orEmpty() + " " + e.tags["brand"].orEmpty()).ifEmpty { return@mapNotNull null }
        Host(words, e.lat ?: e.center?.lat ?: return@mapNotNull null, e.lon ?: e.center?.lon ?: return@mapNotNull null, hours.encode())
    }

    private val common = setOf(
        "centrum", "handlowe", "galeria", "sklep", "market", "supermarket", "hipermarket", "delikatesy", "pasaz", "park", "stacja", "paliw",
        "przy", "pawilon", "handlowy", "dom", "oddzial", "mbank", "mkiosk", "bank", "inne", "obiekt", "spolem", "psh", "gs", "pss", "retail", "city", "shopping", "center",
    )

    /** The words that tell one shop from another. */
    fun words(name: String): Set<String> =
        Normalizer.normalize(name.lowercase().replace('ł', 'l'), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
            .split(Regex("[^a-z0-9]+")).filter { it.length >= 2 && it !in common }.toSet()

    // --- shared

    private fun point(id: String, network: String, place: String?, address: String?, city: String?, lat: Double?, lon: Double?): CashPoint? {
        // Outside Poland a coordinate is a mistake; without one the machine cannot be walked to.
        if (lat == null || lon == null || lat !in 48.9..55.0 || lon !in 14.0..24.3) return null
        // Credit Agricole's branches come with their internal number in front.
        return CashPoint(id, network, place.tidy().replace(Regex("^\\d+ (?=Credit Agricole)"), ""), street(address), city.tidy(), round(lat), round(lon))
    }

    /** "ul. Złota 59", "ul Złota 59", "al.Pokoju 67": the street alone, abbreviations apart from the name. */
    internal fun street(address: String?) = address.tidy().replace(Regex("(?iu)^ul[. ]\\s*"), "")
        .replace(Regex("(?iu)^(al|os|pl)[. ]\\s*")) { it.groupValues[1].lowercase() + ". " }
        .replace(Regex("(?iu)(?<!\\p{L})(al|os|pl|gen|ks|św|kard|lok)\\.(?=\\p{L})"), "$1. ")

    private fun String?.tidy() = orEmpty().replace("&amp;", "&").replace(Regex("\\s+"), " ").trim().trimEnd(',')
    private fun round(v: Double) = Math.round(v * 1e6) / 1e6
    private fun String.between(start: String, end: String): String {
        val from = indexOf(start).also { require(it >= 0) { "page changed: no $start" } } + start.length
        return substring(from, indexOf(end, from).also { require(it > 0) { "page changed: no $end" } })
    }
}

/**
 * Rows of a JavaScript array literal in a page, one at a time: objects become maps, arrays
 * lists, numbers doubles. Only literals are understood; nothing is executed.
 */
class JsRows(private val s: String, start: String) : Sequence<Any?> {
    private val from = s.indexOf(start).also { require(it >= 0) { "page changed: no $start" } } + start.length

    override fun iterator() = object : AbstractIterator<Any?>() {
        private var i = from
        override fun computeNext() {
            gap()
            if (s[i] == ']') return done()
            setNext(value())
            gap()
            if (s[i] == ',') i++
        }

        private fun gap() { while (s[i].isWhitespace()) i++ }

        private fun value(): Any? {
            gap()
            when (val c = s[i]) {
                '{' -> return buildMap {
                    i++; gap()
                    while (s[i] != '}') {
                        val key = if (s[i] == '\'' || s[i] == '"') text() else word()
                        gap(); require(s[i++] == ':'); put(key, value()); gap(); if (s[i] == ',') i++; gap()
                    }
                    i++
                }
                '[' -> return buildList { i++; gap(); while (s[i] != ']') { add(value()); gap(); if (s[i] == ',') i++; gap() }; i++ }
                '\'', '"' -> return text()
                else -> { require(c == '-' || c.isLetterOrDigit()) { "unexpected '$c' in a list" }; return word().toDoubleOrNull() }
            }
        }

        private fun word(): String { val a = i; while (s[i].isLetterOrDigit() || s[i] in "._-$") i++; require(i > a); return s.substring(a, i) }

        private fun text(): String {
            val quote = s[i++]
            return buildString {
                while (s[i] != quote) {
                    if (s[i] == '\\') i++
                    append(s[i++])
                }
                i++
            }
        }
    }
}
