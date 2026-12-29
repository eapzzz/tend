package tend.core

import java.net.URI
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** What a shop page says about itself (Open Graph, product meta, JSON-LD). Any field may be missing. */
data class LinkPreview(val title: String?, val imageUrl: String?, val priceMinor: Long?, val currency: String?)

object Links {
    private val metaRe = Regex("<meta\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val attrRe = Regex("([a-zA-Z_:][-a-zA-Z0-9_:.]*)\\s*=\\s*(\"([^\"]*)\"|'([^']*)')")
    private val titleRe = Regex("<title[^>]*>([^<]{1,300})</title>", RegexOption.IGNORE_CASE)
    private val ldPriceRe = Regex("\"price\"\\s*:\\s*\"?([0-9][0-9 .,]*)\"?")
    private val ldCurrencyRe = Regex("\"priceCurrency\"\\s*:\\s*\"([A-Za-z]{3})\"")

    fun preview(html: String, pageUrl: String): LinkPreview {
        val meta = HashMap<String, String>()
        metaRe.findAll(html).forEach { tag ->
            val attrs = attrRe.findAll(tag.value).associate { it.groupValues[1].lowercase() to decode(it.groupValues[3].ifEmpty { it.groupValues[4] }) }
            val key = attrs["property"] ?: attrs["name"] ?: attrs["itemprop"] ?: return@forEach
            val content = attrs["content"] ?: return@forEach
            meta.putIfAbsent(key.lowercase(), content.trim())
        }
        val title = meta["og:title"] ?: meta["twitter:title"] ?: titleRe.find(html)?.groupValues?.get(1)?.let(::decode)?.trim()
        val image = (meta["og:image"] ?: meta["og:image:url"] ?: meta["twitter:image"] ?: meta["image"])?.let { resolve(pageUrl, it) }
        val rawPrice = meta["product:price:amount"] ?: meta["og:price:amount"] ?: meta["price"] ?: ldPriceRe.find(html)?.groupValues?.get(1)
        val currency = (meta["product:price:currency"] ?: meta["og:price:currency"] ?: meta["pricecurrency"] ?: ldCurrencyRe.find(html)?.groupValues?.get(1))?.uppercase()
        return LinkPreview(title?.take(200), image, rawPrice?.let(::price), currency)
    }

    /** "1999.00", "1 999,00", "1999" → minor units. */
    internal fun price(raw: String): Long? {
        val s = raw.trim().replace(" ", "").replace("\u00A0", "")
        val normalized = when {
            s.contains(',') && s.contains('.') -> if (s.lastIndexOf(',') > s.lastIndexOf('.')) s.replace(".", "").replace(',', '.') else s.replace(",", "")
            else -> s.replace(',', '.')
        }
        return parsePriceMinor(normalized)
    }

    private fun resolve(base: String, url: String): String? =
        runCatching { URI(base).resolve(url.trim()).toString() }.getOrNull()?.takeIf { it.startsWith("http") }

    private fun decode(s: String): String = s
        .replace(Regex("&#x([0-9a-fA-F]+);")) { symbol(it.groupValues[1].toIntOrNull(16)) }
        .replace(Regex("&#(\\d+);")) { symbol(it.groupValues[1].toIntOrNull()) }
        .replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ").replace("&amp;", "&")

    /** An emoji takes two chars, so the code goes through a code point; a wrong one disappears. */
    private fun symbol(code: Int?): String = if (code != null && Character.isValidCodePoint(code)) String(Character.toChars(code)) else ""
}

/** One hit from Steam's public store search. */
data class SteamApp(val id: Long, val name: String)

object Steam {
    fun searchUrl(term: String) = "https://store.steampowered.com/api/storesearch/?term=${java.net.URLEncoder.encode(term, "UTF-8")}&cc=pl&l=polish"

    fun parseSearch(json: String): List<SteamApp> = runCatching {
        TendJson.parseToJsonElement(json).jsonObject["items"]!!.jsonArray.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            SteamApp(id, o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null)
        }
    }.getOrDefault(emptyList())

    /** Portrait capsule; older games may lack it, so callers fall back to [header]. */
    fun cover(id: Long) = "https://cdn.akamai.steamstatic.com/steam/apps/$id/library_600x900.jpg"
    fun header(id: Long) = "https://cdn.akamai.steamstatic.com/steam/apps/$id/header.jpg"
    fun hero(id: Long) = "https://cdn.akamai.steamstatic.com/steam/apps/$id/library_hero.jpg"
}
