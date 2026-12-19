package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IconsTest {
    @Test fun guessCommonTitles() {
        mapOf(
            "Trening siłowy" to "fitness_center",
            "Zakupy w Biedronce" to "shopping_cart",
            "Pranie" to "local_laundry_service",
            "nauka do sprawdzianu" to "school",
            "Obiad" to "restaurant",
            "pograć w gry" to "sports_esports",
            "Dentysta" to "dentistry",
            "Wynieść śmieci" to "delete",
            "Koszykówka z ekipą" to "sports_basketball",
            "Lot do Rzymu" to "flight",
        ).forEach { (title, icon) -> assertEquals(icon, IconCatalog.guess(title), title) }
        assertNull(IconCatalog.guess("xyzzy"))
        assertNull(IconCatalog.guess("lotto"))
    }

    @Test fun searchIgnoresDiacritics() {
        val a = IconCatalog.search("silownia")
        assertTrue(a.isNotEmpty())
        assertEquals(a.first(), IconCatalog.search("siłownia").first())
        assertEquals("fitness_center", a.first().name)
    }

    @Test fun catalogueIsConsistent() {
        assertEquals(IconCatalog.all.size, IconCatalog.all.map { it.name }.toSet().size)
        assertTrue(IconCatalog.all.all { it.codepoint > 0 })
        IconCategory.entries.forEach { c -> assertTrue(IconCatalog.all.count { it.category == c } >= 10, c.name) }
        assertNotNull(IconCatalog.codepoint("add"))
        assertNotNull(IconCatalog.codepoint("circle"))
        assertNull(IconCatalog.codepoint("nope"))
    }
}
