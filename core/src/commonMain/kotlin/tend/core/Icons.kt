package tend.core

enum class IconCategory(val label: String) {
    DOM("Dom"), JEDZENIE("Jedzenie"), SPORT("Sport"), SZKOLA("Szkoła"), PRACA("Praca"), TRANSPORT("Transport"),
    ZDROWIE("Zdrowie"), LUDZIE("Ludzie"), ROZRYWKA("Rozrywka"), NATURA("Natura"), ZAKUPY("Zakupy"), INNE("Inne"),
}

/** One Material Symbols Rounded icon; [keywords] are folded Polish word starts. */
data class IconDef(val name: String, val codepoint: Int, val category: IconCategory, val keywords: List<String>)

private val diacritics = mapOf('ą' to 'a', 'ć' to 'c', 'ę' to 'e', 'ł' to 'l', 'ń' to 'n', 'ó' to 'o', 'ś' to 's', 'ź' to 'z', 'ż' to 'z')

/** Lowercase without Polish diacritics, so "Siłownia" and "silownia" match. */
fun String.foldPl(): String = lowercase().map { diacritics[it] ?: it }.joinToString("")

/** The curated icon set ([scripts/icons/icons.tsv]) behind the picker and icon guessing. */
object IconCatalog {
    val all: List<IconDef> = iconRows
    private val byName = all.associateBy { it.name }

    fun byName(name: String): IconDef? = byName[name]

    /** Codepoint of a catalogue icon or an interface glyph, null if unknown. */
    fun codepoint(name: String): Int? = byName[name]?.codepoint ?: uiGlyphs[name]

    /** Icons whose keyword or name starts with the query; whole-keyword hits first. */
    fun search(query: String): List<IconDef> {
        val q = query.trim().foldPl()
        if (q.isEmpty()) return all
        val hits = all.filter { d -> d.name.startsWith(q) || d.keywords.any { it.startsWith(q) || q.startsWith(it) && it.length >= 4 } }
        return hits.sortedBy { d -> if (d.keywords.any { it == q }) 0 else 1 }
    }

    /** The icon a title suggests ("Trening siłowy" → fitness_center), or null. Longest keyword wins. */
    fun guess(title: String): String? {
        val words = title.foldPl().split(Regex("[^\\p{L}\\d]+")).filter { it.isNotEmpty() }
        var best: IconDef? = null
        var bestLength = 0
        all.forEach { d ->
            d.keywords.forEach { k ->
                val hit = words.any { w -> if (k.length < 4) w == k else w.startsWith(k) }
                if (hit && k.length > bestLength) { best = d; bestLength = k.length }
            }
        }
        return best?.name
    }
}
