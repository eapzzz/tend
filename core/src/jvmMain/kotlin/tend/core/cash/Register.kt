package tend.core.cash

import java.net.URLEncoder
import java.text.Normalizer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import tend.core.TendJson

/**
 * The state register of addresses (GUGiK, public and free) as a second opinion: some machines
 * are drawn kilometres away from the address the same list gives them.
 */
object Register {
    /** A large mall is that far from its own address point. */
    private const val NEAR = 600.0

    /** Up to here either of the two may be wrong; further off it was the drawing wherever a third source could tell. */
    private const val FAR = 2_000.0

    fun key(p: CashPoint) = "${p.city}, ${p.address}"
    private const val SERVICE = "https://services.gugik.gov.pl/uug/?srid=4326&request="
    /** Squares are found only by the whole word. */
    fun url(p: CashPoint) = SERVICE + "GetAddress&address=" + "${p.city}, ${p.address.replace(Regex("^pl\\. "), "plac ").replace(Regex("^al\\. "), "aleja ").replace(Regex("^os\\. "), "osiedle ")}".forUrl()
    /** What address is there where the list draws it. */
    fun whatIsAt(p: CashPoint) = SERVICE + "GetAddressReverse&location=" + "POINT(${p.lon} ${p.lat})".forUrl()

    private class Hit(h: JsonObject) {
        private val all = h.mapValues { (it.value as? JsonPrimitive)?.contentOrNull.orEmpty() }
        val city = all["city"].orEmpty().plain()
        val street = all["street"].orEmpty().plain()
        val number = all["number"].orEmpty().plain()
        val at = listOf(all["y"]?.toDoubleOrNull() ?: 0.0, all["x"]?.toDoubleOrNull() ?: 0.0)
    }
    private fun hits(answer: String) = (TendJson.parseToJsonElement(answer).jsonObject["results"] as? JsonObject)?.values.orEmpty().map { Hit(it.jsonObject) }

    /** Square, avenue, estate or street, when the text says; a town may have all of them under one name. */
    private fun kind(street: String) = Regex("^(pl|al|os|ul)(\\.|ac |ej[ae] |iedle |ica )").find(street)?.groupValues?.get(1)

    /** Positions of exactly this street and number in this town; the service itself also offers similar ones. */
    fun read(answer: String, p: CashPoint): List<List<Double>> {
        val wanted = p.address.door()?.plain() ?: return emptyList()
        val same = hits(answer).filter { it.city == p.city.plain() && "${it.street} ${it.number}".door() == wanted }
        val kind = kind(p.address.plain()) ?: return same.map { it.at }
        return same.filter { kind(it.street) == kind }.ifEmpty { same.filter { kind(it.street) == null } }.map { it.at }
    }

    fun near(p: CashPoint, at: List<List<Double>>) = at.any { (lat, lon) -> metres(p.lat, p.lon, lat, lon) <= NEAR }

    /** Metres between where it is drawn and its address; endless when the register does not know it. */
    fun off(p: CashPoint, known: Map<String, List<List<Double>>>): Double = known[key(p)]?.minOfOrNull { (lat, lon) -> metres(p.lat, p.lon, lat, lon) } ?: Double.POSITIVE_INFINITY

    /** The list is right after all: the same number of a street called alike is there too, in another part of the town. */
    fun confirms(answer: String, p: CashPoint): Boolean {
        val number = p.address.door()?.plain()?.substringAfterLast(' ') ?: return false
        return hits(answer).any { it.city == p.city.plain() && it.number == number && Lists.words(it.street).any { w -> w.length > 2 && w !in KINDS && w in Lists.words(p.address) } }
    }
    private val KINDS = setOf("ulica", "aleja", "aleje", "plac", "osiedle")

    /** The machine where its address is, when the list drew it somewhere else; [seen] is a shop of that name standing where it is drawn. */
    fun place(p: CashPoint, known: Map<String, List<List<Double>>>, seen: Boolean = false): CashPoint {
        if (seen) return p
        val at = known[key(p)]?.minByOrNull { (lat, lon) -> metres(p.lat, p.lon, lat, lon) } ?: return p
        val apart = metres(p.lat, p.lon, at[0], at[1])
        return if (apart <= NEAR) p else if (apart <= FAR) p.copy(apart = apart.toInt()) else p.copy(lat = Math.round(at[0] * 1e6) / 1e6, lon = Math.round(at[1] * 1e6) / 1e6, byAddress = true)
    }

    private fun String.plain() = Normalizer.normalize(lowercase().replace('ł', 'l'), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "")
}

/** For one value in the question part of an address; a space is not a plus everywhere. */
fun String.forUrl(): String = URLEncoder.encode(this, "UTF-8").replace("+", "%20")
