package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals

class LinksTest {
    @Test
    fun readsOpenGraphAndProductPrice() {
        val html = """
            <html><head><title>Ignored</title>
            <meta content="Monitor 27&quot; 4K" property="og:title">
            <meta property='og:image' content='/img/m.jpg'>
            <meta property="product:price:amount" content="1 999,00">
            <meta property="product:price:currency" content="pln">
            </head></html>
        """.trimIndent()
        val p = Links.preview(html, "https://shop.example/p/1")
        assertEquals("Monitor 27\" 4K", p.title)
        assertEquals("https://shop.example/img/m.jpg", p.imageUrl)
        assertEquals(199_900L, p.priceMinor)
        assertEquals("PLN", p.currency)
    }

    @Test
    fun decodesNumberedSymbols() {
        assertEquals("Kubek 🎁 – ó", Links.preview("<title>Kubek &#127873; &#x2013; &#xF3;&#9999999999;</title>", "https://x.example/").title)
    }

    @Test
    fun fallsBackToTitleAndJsonLd() {
        val html = """<title>Słuchawki &amp; etui</title><script type="application/ld+json">{"offers":{"price":"349.99","priceCurrency":"PLN"}}</script>"""
        val p = Links.preview(html, "https://x.example/")
        assertEquals("Słuchawki & etui", p.title)
        assertEquals(34_999L, p.priceMinor)
        assertEquals("PLN", p.currency)
        assertEquals(null, p.imageUrl)
    }

    @Test
    fun priceFormats() {
        assertEquals(199_900L, Links.price("1999.00"))
        assertEquals(199_900L, Links.price("1,999.00"))
        assertEquals(199_950L, Links.price("1.999,50"))
        assertEquals(5_000L, Links.price("50"))
    }

    @Test
    fun parsesSteamSearch() {
        val json = """{"total":2,"items":[{"type":"app","name":"Outer Wilds","id":753640},{"type":"app","name":"Hades","id":1145360}]}"""
        assertEquals(listOf(SteamApp(753640, "Outer Wilds"), SteamApp(1145360, "Hades")), Steam.parseSearch(json))
        assertEquals(emptyList(), Steam.parseSearch("not json"))
    }
}
