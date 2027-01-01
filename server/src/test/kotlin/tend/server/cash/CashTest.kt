package tend.server.cash

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.io.InputStream
import java.nio.file.Files
import java.time.LocalDate
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import tend.core.TendJson
import tend.core.cash.CashFeed
import tend.core.cash.CashFilter
import tend.core.cash.Branches
import tend.core.cash.CashPoint
import tend.core.cash.CashStore
import tend.core.cash.Collector
import tend.core.cash.Lists
import tend.core.cash.Overpass
import tend.core.cash.Register
import tend.core.cash.Web
import tend.core.cash.WalkGraph
import tend.core.cash.WalkTile
import tend.core.cash.Op
import tend.core.cash.fee
import tend.server.Config
import tend.server.tend

/** Invented machines in the shape of the real pages. */
private object Pages {
    private fun atm(id: String, supplier: String, hours: String, lat: Double = 52.05, lon: Double = 21.95, cdm: Boolean = true, place: String = "Galeria Zmyślona") =
        """{"id":"1","attributes":{"city":" Zmyślone Miasto ","location":"$place","address":"ul. Przykładowa  1","hours":"$hours","supplier":"$supplier","deviceId":"$id","type":"REC","latitude":$lat,"longitude":$lon,"isAtm":true,"isCdm":$cdm,"accessibilityFilters":{"data":[]}}}"""

    fun mbank(atms: List<String>) = """<html><script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":{"pageDataAttributes":{"mapInfo":"<p>Listę prezentujemy według stanu na 18.08.2026 r.</p>","other":[1,{"a":null}],"atms":{"data":[${atms.joinToString(",")}]}}}}}</script></html>"""
    val bank = mbank(listOf(
        atm("RNET0001", "PlanetCash", "W godzinach pracy obiektu<br>usługa: mobilna wpłata"),
        atm("RNET0002", "mBank", "Całodobowo<br>"),
        atm("RNET0003", "PlanetBNPP", "<br>"),
        atm("RNET0004", "PlanetCash", "Całodobowo<br>", cdm = false),
        atm("RNET0005", "PlanetCash", "Całodobowo<br>", lat = 0.0),
        atm("MBXA001K", "Euronet Poland", "09:00-22:00"),
        atm("MBXA099K", "Euronet Poland", "09:00-22:00"),
        atm("900001", "CashLine", "W godzinach pracy obiektu"),
    ))

    private fun marker(id: String, deposit: Int, blik: Int, withdraw: Int = 1, week: String = "06:00-22:00", sunday: String = "00:00-00:00") =
        """{ position: { lat: 52.06000000, lng: 21.96000000 }, title: 'O\'Sklep "X"',atm: '$id',id: '7',Name: 'Sklep Zmyślony',City: 'Zmyślone Miasto',Address: 'ul. Inna 2',""" +
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat").joinToString("") { "Acc_Cust$it: '$week'," } + "Acc_CustSun: '$sunday',wplata_pln: '$deposit',blik_wplata: '$blik',wyplata_pln: '$withdraw',blik_wyplata: '1',wyplata_zblizeniowa: '1'}"
    fun euronet(vararg m: String) = "<script>var x = 1; var markers1 = [${m.joinToString(",")}];</script>"
    val euro = euronet(
        marker("RCXX0001", 1, 1), marker("RCXX0002", 0, 0, withdraw = 0), marker("PLXX0001", 0, 0), marker("SAXX0001", 0, 0), marker("MBXB001K", 1, 0, week = "09:00-21:00", sunday = "10:00-20:00"),
        marker("ARXX0001", 1, 0), marker("SRXX0001", 1, 0, week = "00:00-23:59", sunday = "00:00-23:59"),
    )
    const val CASHLINE = """<script>var markers = []; var mark = [
  [52.07,21.97,"CH Zmyślone","ul. Trzecia 3","Zmyślone Miasto","pn.-sob. 08:30-22:00 ndz. 9:00-21:00","1","obok windy","zmyślone","2","900001"],
  [52.08,21.98,"CH Drugie","ul. Czwarta 4","Zmyślone Miasto","pn.-pt. 07:00-19:00 sob. 07:00-15:00","0","","zmyślone","0","900002"]
 ];</script>"""
    const val SHOPS = """{"elements":[{"type":"way","id":5,"center":{"lat":52.0504,"lon":21.9503},"tags":{"name":"Galeria Zmyślona","opening_hours":"Mo-Sa 09:00-21:00; Su 10:00-20:00"}},{"type":"node","id":6,"lat":52.05,"lon":21.95,"tags":{"name":"Zupełnie Inny","opening_hours":"24/7"}}]}"""
}

class ListsTest {
    @Test fun readsTheBanksPage() {
        val l = Lists.mbank(Pages.bank)
        assertEquals("2026-08-18", l.asOf)
        assertEquals(listOf("itcard:RNET0001", "itcard:RNET0002", "itcard:RNET0003", "itcard:RNET0004", "euronet:MBX001K", "euronet:MBX099K", "cashline:900001"), l.points.map { it.id }, "no machine without a place on the map")
        assertEquals(listOf("itcard:RNET0004"), l.points.filter { !it.deposit }.map { it.id }, "a plain ATM")
        val first = l.points[0]
        assertEquals(CashPoint("itcard:RNET0001", "planetcash", "Galeria Zmyślona", "Przykładowa 1", "Zmyślone Miasto", 52.05, 21.95, siteHours = true, phone = true, sources = listOf("mbank"), withdraw = true), first)
        assertEquals("24/7" to "bank", l.points[1].let { it.hours to it.hoursFrom })
        assertNull(l.points[2].hours)
        assertFailsWith<IllegalArgumentException> { Lists.mbank("<html>Przerwa techniczna</html>") }
    }

    @Test fun writesStreetsOneWay() = assertEquals(
        listOf("Złota 59", "Złota 59", "Ulubiona 1", "al. Pokoju 67", "pl. Zmyślony 2", "Osiedlowa 3", "Św. Jana 23", "3 Maja 47a"),
        listOf("ul. Złota 59", "ul  Złota 59", "Ulubiona 1", "Al.Pokoju 67", "pl Zmyślony 2", "Osiedlowa 3", "Św.Jana 23", "3 Maja 47a").map(Lists::street),
    )

    @Test fun readsTheOperatorsPages() {
        val (e, atms) = Lists.euronet(Pages.euro).points.partition { it.deposit }
        assertEquals(listOf("euronet:PLXX0001" to "euronet", "euronet:SAXX0001" to "erste"), atms.map { it.id to it.network }, "one that does nothing with złoty is left out")
        assertTrue(atms.all { it.withdraw && it.blik && it.phone } && e.all { it.withdraw })
        assertEquals(listOf("euronet:RCXX0001" to "euronet", "euronet:MBX001K" to "euronet-mbank", "euronet:ARXX0001" to "euronet-alior", "euronet:SRXX0001" to "erste"), e.map { it.id to it.network })
        assertEquals("06:00-22:00;".repeat(6), e[0].hours, "closed on Sunday")
        assertEquals("24/7", e[3].hours)
        assertTrue(e[0].blik && !e[1].blik)
        val c = Lists.cashline(Pages.CASHLINE).points
        assertEquals("08:30-22:00;".repeat(6) + "09:00-21:00", c[0].hours)
        assertEquals("obok windy", c[0].inside)
        assertTrue(!c[0].out && c[1].out)
        assertNull(Lists.polishWeek("po uzgodnieniu"))
        assertNull(Lists.polishWeek("pn.-sob. 08:00-20:00 w święta zamknięte"), "words it does not know")
    }
}

class CashTest {
    private fun file() = Files.createTempDirectory("cash").resolve("cash.db").toString()
    private val hour = 3_600_000L

    private class Fake(var bank: String = many(3_000), var euronet: String = many2(3_000), var cashline: String = many3(80)) : Web {
        var pages = 0
        val houses = HashMap<String, String>()
        override suspend fun page(url: String): String {
            pages++
            return when {
                "tab=wplatomaty" in url -> bank
                "euronet" in url -> euronet
                "cashline" in url -> cashline
                "gugik" in url -> houses.entries.firstOrNull { it.key in url }?.value ?: """{"found objects":0,"results":null}"""
                else -> "<a href='taryfa-osobyfiz-22-10-2026.pdf'>"
            }
        }
        /** What OpenStreetMap answers; nothing: it does not. */
        var map: String? = null
        val questions = ArrayList<String>()
        override suspend fun <T> overpass(query: String, read: (InputStream) -> T): T { questions += query; return read((map ?: error("offline")).byteInputStream()) }

        companion object {
            fun many(n: Int, hours: String = "Całodobowo<br>") = Pages.mbank((1..n).map { """{"attributes":{"city":"K","location":"L$it","address":"A","hours":"$hours","supplier":"PlanetCash","deviceId":"RNET$it","latitude":50.0,"longitude":20.0,"isCdm":true}}""" })
            fun many2(n: Int) = "var markers1 = [" + (1..n).joinToString(",") { "{position:{lat:51.0,lng:20.0},atm:'RCXX$it',Name:'E',City:'K',Address:'A',wplata_pln:'1',blik_wplata:'1'}" } + "];"
            fun many3(n: Int) = "var mark = [" + (1..n).joinToString(",") { """[52.0,20.0,"C","A","K","24 h","1","","w","0","$it"]""" } + "];"
        }
    }

    private fun all(cash: Cash): CashFeed {
        var feed = cash.feed(0, 1_000); val points = feed.points.toMutableList()
        while (feed.hasMore) { feed = cash.feed(feed.seq, 1_000); points += feed.points }
        return feed.copy(points = points)
    }

    @Test fun sendsOnlyWhatChanged() = runBlocking {
        val web = Fake(); val cash = Cash(CashDb(file()), web)
        cash.refresh(0)
        val first = all(cash)
        assertEquals(6_080, first.points.size)
        cash.refresh(24 * hour)
        assertTrue(cash.feed(first.seq, 100).let { it.points.isEmpty() && it.gone.isEmpty() && !it.full }, "the same lists change nothing")
        web.bank = Fake.many(3_001).replaceFirst("\"location\":\"L5\"", "\"location\":\"Nowa nazwa\"")
        cash.refresh(48 * hour)
        val delta = cash.feed(first.seq, 100)
        assertEquals(setOf("itcard:RNET3001", "itcard:RNET5"), delta.points.map { it.id }.toSet())
        web.bank = web.bank.replaceFirst("\"isCdm\":true", "\"isAtm\":true")
        cash.refresh(72 * hour)
        assertEquals(listOf("itcard:RNET1") to emptyList(), cash.feed(delta.seq, 100).let { f -> f.points.map { it.id } to f.gone })
        assertEquals(emptyList<String>() to listOf("itcard:RNET1"), cash.feed(delta.seq, 100, atms = false).let { f -> f.points.map { it.id } to f.gone }, "an older phone would offer it for a deposit")
        assertTrue(cash.feed(0, 3_000, atms = false).points.none { it.id == "itcard:RNET1" })
        assertTrue(cash.feed(999_999, 10).full, "a cursor this server never gave out starts over")
        assertTrue(cash.feed(5, 10).full, "and so does one from before the file was rebuilt")
    }

    @Test fun removesAMachineOnlyWhenItStaysAway() = runBlocking {
        val web = Fake(); val cash = Cash(CashDb(file()), web)
        cash.refresh(0); val seq = all(cash).seq
        web.bank = Fake.many(2_999)
        cash.refresh(24 * hour)
        assertEquals(emptyList(), cash.feed(seq, 10).gone, "missing once")
        cash.refresh(25 * hour)
        assertEquals(emptyList(), cash.feed(seq, 10).gone, "an hour later is not a second opinion")
        cash.refresh(48 * hour)
        assertEquals(listOf("itcard:RNET3000"), cash.feed(seq, 10).gone)
        assertEquals(6_079, all(cash).points.size)
        web.bank = Fake.many(3_000)
        cash.refresh(72 * hour)
        assertEquals(6_080, all(cash).points.size, "and it can come back")
    }

    @Test fun aBrokenSourceNeverEmptiesTheMap() = runBlocking {
        val web = Fake(); val cash = Cash(CashDb(file()), web)
        cash.refresh(0)
        for (bad in listOf("", "<html>503</html>", Pages.mbank(emptyList()), Fake.many(1_000), Fake.many(2_050))) for (day in 1..2) {
            web.bank = bad
            cash.refresh(day * 24 * hour)
            assertEquals(6_080, all(cash).points.size, bad.take(40))
        }
        val bank = cash.feed(0, 1).sources.first { it.id == "mbank" }
        assertEquals("stale" to 0L, bank.status to bank.fetchedAt)
        assertEquals("ok", cash.feed(0, 1).sources.first { it.id == "euronet" }.status, "the others went on")
    }

    @Test fun standsWhereItsAddressIs() = runBlocking {
        fun house(street: String, lat: Double, city: String = "Zmyślone") = """{"city":"$city","street":"$street","number":"41","x":"20.0","y":"$lat"}"""
        val web = Fake(bank = Fake.many(2_998).replace("]}}}}}", listOf("RNET9001" to "al. Zmyślona 41", "RNET9002" to "Prosta 41").joinToString("") { (id, street) ->
            """,{"attributes":{"city":"Zmyślone","location":"L","address":"$street","hours":"","supplier":"PlanetCash","deviceId":"$id","latitude":50.0,"longitude":20.0,"isCdm":true}}"""
        } + "]}}}}}"))
        web.houses["Prosta"] = """{"results":{"1":${house("Prosta", 50.004)}}}"""
        web.houses["Zmy%C5%9Blona"] = """{"results":{"1":${house("Inna", 50.0)},"2":${house("gen. Jana Zmyślona", 50.06)},"3":${house("Zmyślona", 50.0, "Gdzie Indziej")}}}"""
        val cash = Cash(CashDb(file()), web)
        cash.refresh(0); val seq = all(cash).seq
        cash.check(hour, pause = 0)
        val moved = cash.feed(seq, 10).points
        assertEquals(listOf("itcard:RNET9001"), moved.map { it.id }, "450 m is still the same mall")
        assertEquals(Triple(50.06, 20.0, true), moved[0].let { Triple(it.lat, it.lon, it.byAddress) })
        val asked = web.pages
        cash.check(2 * hour, pause = 0)
        assertEquals(asked, web.pages, "an address is asked about once")
        cash.refresh(24 * hour)
        assertTrue(cash.feed(all(cash).seq, 10).points.isEmpty())
    }

    /** What a phone keeps in files. */
    private class Notes : CashStore {
        private val notes = HashMap<String, String>(); private val houses = HashMap<String, List<List<Double>>>()
        override fun get(key: String) = notes[key]
        override fun set(key: String, value: String) { notes[key] = value }
        override fun addresses() = houses.toMap()
        override fun setAddress(key: String, at: List<List<Double>>) { houses[key] = at }
    }

    @Test fun aPhoneManagesWithoutAServer() = runBlocking {
        val web = Fake(); val put = ArrayList<List<CashPoint>>(); val day = 24 * hour; val start = 100 * day
        val phone = Collector(Notes(), web) { all, _ -> put += all }
        suspend fun gather(at: Long, near: Pair<Double, Double>? = null, again: Boolean = false) = phone.gather(near, again, at, pause = 0)
        val lists = listOf(web.bank, web.euronet, web.cashline)
        web.bank = ""; web.euronet = ""; web.cashline = ""
        assertTrue(!gather(start) && put.isEmpty() && phone.latest == null, "no network, and it says so")
        web.bank = lists[0]; web.euronet = lists[1]
        assertTrue(gather(start) && phone.due(null, start))
        assertEquals(6_000, put.single().size)
        web.cashline = lists[2]
        var pages = web.pages
        assertTrue(gather(start + hour) && !phone.due(null, start + hour))
        assertEquals(pages + 1, web.pages, "only the list that was missing")
        assertEquals(6_080, put.last().size)
        pages = web.pages
        gather(start + hour + 60_000, again = true); assertEquals(pages, web.pages, "strangers' servers, so not every minute")
        gather(start + 2 * hour, again = true); assertEquals(pages + 3, web.pages)

        assertTrue(web.questions.isEmpty() && phone.due(50.0 to 20.0, start + 2 * hour), "nobody knew yet where the owner is")
        gather(start + 2 * hour, 50.01 to 20.01)
        assertTrue(phone.due(50.0 to 20.0, start + 3 * hour), "the map did not answer")
        web.map = """{"elements":[{"type":"node","id":1,"lat":50.1,"lon":20.0,"tags":{"amenity":"atm","operator":"PKO BP"}}]}"""; web.questions.clear()
        gather(start + 3 * hour, 50.01 to 20.01)
        assertEquals(3, web.questions.size)
        assertTrue(web.questions.all { it.startsWith("[out:json][timeout:180][bbox:49.7500,19.6000,50.2500,20.4000];(") && "area" !in it.replace("room|area", "") }, web.questions[0])
        assertEquals("osm:node/1", put.last().last().id)
        assertTrue(!phone.due(50.1 to 19.9, start + 4 * hour) && phone.due(50.0 to 20.5, start + 4 * hour) && phone.due(50.0 to 20.0, start + 11 * day), "asks again in another town and after a week")
        assertTrue("K, A" in Register.key(put.last().first()) && web.pages > pages + 3, "and the register about the machines nearby")
    }

    @Test fun movesAMachineOnlyWhenItIsSureWhoIsWrong() {
        val p = CashPoint("itcard:RNET0001", "planetcash", "Biedronka", "Zmyślona 1", "Zmyślone", 50.0, 20.0)
        fun put(lat: Double, seen: Boolean = false) = Register.place(p, mapOf(Register.key(p) to listOf(listOf(lat, 20.0))), seen)
        assertEquals(p, put(50.004), "a large mall")
        assertEquals(p.copy(apart = 1111), put(50.01), "either may be wrong")
        assertEquals(p.copy(lat = 50.03, byAddress = true), put(50.03))
        assertEquals(p, put(50.03, seen = true), "a shop of that name stands where the list says")
    }

    @Test fun tellsStreetsOfOneNameApart() {
        fun p(address: String) = CashPoint("itcard:RNET0001", "planetcash", "Bank", address, "Zmyślone", 50.0, 20.0)
        fun hits(vararg h: Pair<String, String>) = h.withIndex().joinToString(",", """{"results":{""", "}}") { (i, v) -> """"$i":{"city":"Zmyślone","street":"${v.first}","number":"${v.second}","x":"20.0","y":"5$i.0"}""" }
        val both = hits("Wolności" to "2", "Plac Wolności" to "2")
        assertEquals(listOf(listOf(51.0, 20.0)), Register.read(both, p("pl. Wolności 2")))
        assertEquals(2, Register.read(both, p("Wolności 2")).size, "no word about which one")
        assertEquals(1, Register.read(hits("Wolności" to "2"), p("pl. Wolności 2")).size, "the register leaves the word out at times")
        assertEquals(emptyList(), Register.read(hits("ulica Zmyślona" to "2"), p("al. Zmyślona 2")))
        assertTrue(Register.confirms(hits("Rynek Główny" to "5"), p("Rynek 5")))
        assertTrue(!Register.confirms(hits("Rynek Główny" to "7"), p("Rynek 5")) && !Register.confirms(hits("Plac Inny" to "5"), p("pl. Wolności 5")))
        assertTrue(!Register.confirms("""{"results":null}""", p("Rynek 5")))
    }

    @Test fun believesASmallerListAfterThreeDays() {
        assertTrue(Collector.believable(3_000, 3_100, 2_500, emptyList()))
        assertTrue(!Collector.believable(2_600, 4_800, 2_500, listOf(2_600)))
        assertTrue(Collector.believable(2_600, 4_800, 2_500, listOf(2_610, 2_590)))
        assertTrue(!Collector.believable(2_600, 4_800, 2_500, listOf(1_000, 2_600)), "only when the days agree")
        assertTrue(!Collector.believable(10, 4_800, 2_500, listOf(10, 10)), "and never under the floor")
    }

    @Test fun mergesTheSameMachineFromSeveralLists() {
        val hosts = Lists.hosts(TendJson.decodeFromString(Pages.SHOPS))
        val all = Collector.merge(Lists.mbank(Pages.bank).points, Lists.euronet(Pages.euro).points, Lists.cashline(Pages.CASHLINE).points, hosts).associateBy { it.id }
        assertEquals(12, all.size)
        assertTrue(all.getValue("cashline:900001").withdraw && !all.getValue("cashline:900002").withdraw, "only the bank says that it also gives cash")
        val branch = all.getValue("euronet:MBX001K")
        assertEquals(listOf("mbank", "euronet"), branch.sources)
        assertEquals("09:00-21:00;".repeat(6) + "10:00-20:00", branch.hours, "the operator knows its hours better")
        assertTrue("euronet:MBX099K" !in all, "gone from the operator's own list")
        assertEquals("CH Zmyślone", all.getValue("cashline:900001").place)
        assertEquals("osm" to "09:00-21:00;".repeat(6) + "10:00-20:00", all.getValue("itcard:RNET0001").let { it.hoursFrom to it.hours }, "the mall's hours, by its name, not the closest shop's")
    }

    /** What people mapped: a kiosk one floor up, another branch of the bank round the corner, a numbered machine. */
    private fun branches(vararg e: String) = Branches.read(TendJson.decodeFromString("""{"elements":[${e.joinToString(",")}]}"""))
    private fun bank(lat: Double, vararg tags: Pair<String, String>, name: String = "mBank") =
        """{"type":"way","id":1,"center":{"lat":$lat,"lon":21.0},"tags":{"amenity":"bank","brand":"$name"${tags.joinToString("") { (k, v) -> ""","$k":"$v"""" }}}}"""
    private fun kiosk(lat: Double = 52.0, id: String = "itcard:RNET0001", network: String = "mbank", place: String = "CH Zmyślone") = CashPoint(id, network, place, "Zmyślona 1", "Zmyślone", lat, 21.0)
    private fun put(p: CashPoint, on: List<Branches.Branch>, vararg address: Double) =
        Collector.merge(listOf(p), null, null, emptyList(), address.takeIf { it.isNotEmpty() }?.let { a -> mapOf(Register.key(p) to a.map { listOf(it, 21.0) }) }.orEmpty(), on).single()

    @Test fun standsWhereItsBranchWasMapped() {
        val near = put(kiosk(), branches(bank(52.0008, "level" to "1"), bank(52.0002, name = "Inny Bank")))
        assertEquals(Triple(52.0008, "Poziom +1", listOf("osm")), near.let { Triple(it.lat, it.inside, it.sources) })
        assertNull(put(kiosk(), branches(bank(52.0008, "level" to "0"))).inside, "the ground floor goes without saying")
        val street = "addr:street" to "ulica Zmyślona"
        assertEquals(52.02, put(kiosk(), branches(bank(52.0003), bank(52.02, street, "addr:housenumber" to "1"))).lat, "its own address says more than the distance")
        assertEquals(52.0, put(kiosk(), branches(bank(52.0012, street, "addr:housenumber" to "8"))).lat, "another branch of the same bank")
        assertEquals(52.0, put(kiosk(), branches(bank(52.0025))).lat, "too far to be sure")
        assertEquals(52.0025, put(kiosk(), branches(bank(52.0025)), 52.0026).lat, "unless the register agrees with it")
        assertEquals(52.0, put(kiosk(), branches(bank(52.0025)), 52.0001).lat, "or not when it agrees with the list")
        assertEquals(52.0601, put(kiosk(), branches(bank(52.0601)), 52.06).let { assertTrue(!it.byAddress); it.lat }, "the list was kilometres off")
        assertEquals(52.06, put(kiosk(), branches(bank(52.0001)), 52.06).lat, "and drew it on top of another branch")
    }

    @Test fun aShopIsNotABranch() {
        val mapped = branches(bank(52.0004, name = "Erste"), """{"type":"node","id":2,"lat":52.0007,"lon":21.0,"tags":{"amenity":"atm","ref":"RNET0002"}}""", """{"type":"node","id":3,"lat":52.0005,"lon":21.0,"tags":{"amenity":"atm","ref":"MBXA001K"}}""")
        assertEquals(52.0, put(kiosk(network = "erste", place = "Sklep Zmyślony"), mapped).lat, "a bank's machine in a shop near its branch")
        assertEquals(52.0004, put(kiosk(network = "erste", place = "Erste Bank"), mapped).lat)
        assertEquals(52.0007, put(kiosk(id = "itcard:RNET0002", network = "planetcash"), mapped).lat, "somebody read its number")
        assertEquals(52.0005, put(kiosk(id = "euronet:MBX001K", network = "euronet-mbank"), mapped).lat, "the fourth character does not count")
    }

    @Test fun addsTheMachinesNoListHas() {
        fun atm(id: Int, lat: Double, vararg tags: Pair<String, String>) = """{"type":"node","id":$id,"lat":$lat,"lon":21.0,"tags":{"amenity":"atm"${tags.joinToString("") { (k, v) -> ""","$k":"$v"""" }}}}"""
        val mapped = Branches.machines(TendJson.decodeFromString("""{"elements":[${listOf(
            atm(1, 52.0, "operator" to "PKO BP", "cash_in" to "yes", "opening_hours" to "24/7"), atm(2, 52.01, "name" to "Bankomat PKO", "level" to "-1"), atm(3, 52.02, "brand" to "Bank Pekao"),
            atm(4, 52.03, "operator" to "Bank Millennium S.A."), atm(5, 52.04, "operator" to "Bank Millennium S.A."), atm(6, 52.05, "operator" to "Euronet"), atm(7, 52.06, "operator" to "PKO SA"), atm(8, 52.07, "operator" to "PKO BP", "access" to "private"),
        ).joinToString(",")}]}"""))
        assertEquals(listOf("osm:node/1" to "pko", "osm:node/2" to "pko", "osm:node/3" to "pekao", "osm:node/4" to "euronet-millennium", "osm:node/5" to "euronet-millennium"), mapped.map { it.id to it.network }, "an unclear name is nobody's")
        assertEquals(listOf(true, false), mapped.take(2).map { it.deposit })
        assertEquals("24/7" to "Poziom -1", mapped[0].hours to mapped[1].inside)
        val listed = listOf(kiosk(52.0305, "euronet:REXX0001", "euronet-millennium"), kiosk(52.0, "euronet:RCXX0001", "euronet"))
        assertEquals(listOf(1, 2, 3, 5).map { "osm:node/$it" }, Branches.missing(mapped, listed).map { it.id }, "the listed machine of the same bank is the same machine")
    }

    @Test fun believesTheListThatAgreesWithTheAddress() {
        val bank = kiosk(52.001, "euronet:MBX001K", "euronet-mbank", "mBank (Galeria Zmyślona)"); val operator = bank.copy(lat = 52.07, place = "mBank Oddział")
        val one = Collector.merge(listOf(bank), listOf(operator), null, emptyList(), mapOf(Register.key(bank) to listOf(listOf(52.0, 21.0)))).single()
        assertEquals(Triple(52.001, "mBank (Galeria Zmyślona)", false), one.let { Triple(it.lat, it.place, it.byAddress) })
    }

    @Test fun rulesAreCompleteAndNoticeANewTariff() = runBlocking {
        val dir = Files.createTempDirectory("rules").toFile()
        val web = Fake(); val db = CashDb(file()); val cash = Cash(db, web, dir.resolve("cash-rules.json"))
        val rules = cash.rules()
        for (b in rules.banks) {
            assertTrue(b.accepts.keys.all { it in rules.networks }, b.id)
            assertTrue(b.accepts.values.all { a -> a.fees.keys.all { k -> k == "*" || b.accounts.any { it.id == k } } }, b.id)
        }
        val m = rules.banks.first { it.id == "mbank" }
        fun p(network: String) = CashPoint("x", network, "", "", "", 50.0, 20.0)
        for (a in m.accounts) for (n in listOf("mbank", "euronet-mbank", "planetcash", "planeting", "cashline")) assertTrue(m.fee(p(n), a.id)!!.free)
        assertEquals(mapOf("mozliwosci" to 200L, "uslugi" to 500L, "junior" to 0L, "intensive" to 0L, "podstawowy" to 200L, "mlodsze" to 200L, "starsze" to 500L), m.accounts.associate { it.id to m.fee(p("euronet"), it.id)!!.of(100_00) })
        assertEquals(20_00, m.fee(p("euronet"), "mozliwosci")!!.of(10_000_00))
        assertNull(m.fee(p("bnpp"), "mozliwosci"))
        assertTrue(!CashFilter().fits(p("bnpp"), m, "mozliwosci") && CashFilter(unsure = true).fits(p("bnpp"), m, "mozliwosci"))
        assertTrue(!CashFilter(unsure = true).fits(p("euronet-alior"), m, "mozliwosci"))

        fun out(network: String, account: String, amount: Long) = m.fee(p(network).copy(withdraw = true), account, Op.WITHDRAW)?.of(amount)
        assertEquals(listOf(0L, 250L), listOf(100_00L, 99_00L).map { out("euronet", "mozliwosci", it) })
        assertEquals(listOf(250L, 0L, 250L), listOf("uslugi", "junior", "intensive").map { out("cooperative", it, 299_00) })
        assertNull(out("euronet", "starsze", 300_00), "depends on which old account it is")
        for (b in rules.banks) assertTrue(b.withdraws.keys.all { it == "*" || it in rules.networks } && CashFilter().fits(p("other").copy(deposit = false, withdraw = true), b, "", Op.WITHDRAW), b.id)

        assertTrue(!m.outdated)
        db.set("tariff:mbank", "2027-02-01")
        assertTrue(cash.rules().banks.first { it.id == "mbank" }.outdated, "never guesses the new fees")
        dir.resolve("cash-rules.json").writeText("""{"version":99,"checked":"2027-02-02","banks":[{"id":"mbank","name":"mBank","validFrom":"2027-02-01"}]}""")
        assertEquals(99 to false, cash.rules().let { it.version to it.banks[0].outdated })
        dir.resolve("cash-rules.json").writeText("{ broken")
        assertEquals(3, cash.rules().version)

        val page = "x/taryfa-osobyfiz-22-10-2026.pdf y/taryfa-osobyfiz-17-04-2026.pdf z/taryfa-osobyfiz-01-03-2027.pdf"
        assertEquals("2026-10-22", Collector.newestTariff(page, LocalDate.of(2026, 12, 26)))
        assertEquals("2027-03-01", Collector.newestTariff(page, LocalDate.of(2027, 3, 1)))
    }

    @Test fun answersOverHttpWithoutTheOutsideWorld() = testApplication {
        val db = CashDb(file()); val cash = Cash(db, Fake())
        runBlocking { cash.refresh(0) }
        val path = Files.createTempDirectory("app").resolve("t.db").toString()
        application { tend(Config(dbPath = path, devNoAuth = true), cash = cash) }
        val feed = TendJson.decodeFromString<CashFeed>(client.get("/api/cash?limit=5").bodyAsText())
        assertTrue(feed.full && feed.hasMore && feed.points.size == 5 && feed.rules.banks.isNotEmpty())
        assertEquals(HttpStatusCode.NotFound, client.get("/api/cash/paths/0/0").status)
        db.setTile(333, 1250, System.currentTimeMillis(), java.io.ByteArrayOutputStream().also { o -> java.util.zip.GZIPOutputStream(o).use { it.write("{}".encodeToByteArray()) } }.toByteArray())
        assertEquals("{}", client.get("/api/cash/paths/333/1250").bodyAsText())
        assertEquals("gzip", client.get("/api/cash/paths/333/1250") { header("Accept-Encoding", "gzip") }.headers["Content-Encoding"])
        assertEquals("[]", client.get("/api/cash/places?q=a").bodyAsText())
    }
}

class PathsTest {
    // A street along the border between two tiles' middles, a side street, a private yard and steps.
    private val edge = 334 * WalkTile.WIDTH
    private fun json() = buildString {
        val nodes = mapOf(1 to (50.01 to edge - 0.004), 2 to (50.01 to edge - 0.001), 3 to (50.01 to edge + 0.003), 4 to (50.01 to edge + 0.006), 5 to (50.012 to edge - 0.001), 6 to (50.012 to edge + 0.003), 7 to (50.010001 to edge - 0.002))
        append("""{"elements":[""")
        append("""{"type":"way","id":10,"nodes":[1,7,2,3,4],"tags":{"highway":"residential","name":"x"}},""")
        append("""{"type":"way","id":11,"nodes":[2,5],"tags":{"highway":"steps"}},""")
        append("""{"type":"way","id":12,"nodes":[5,6],"tags":{"highway":"footway"}},""")
        append("""{"type":"way","id":13,"nodes":[1,5],"tags":{"highway":"service","access":"private"}},""")
        append(nodes.entries.joinToString(",") { (id, p) -> """{"type":"node","id":$id,"lat":${p.first},"lon":${p.second}}""" })
        append("]}")
    }

    @Test fun neighbouringTilesJoinIntoOneWalk() {
        val answer = TendJson.decodeFromString<Overpass.Answer>(json())
        val left = Overpass.tile(333, 1250, answer); val right = Overpass.tile(334, 1250, answer)
        assertTrue(left.edges.isNotEmpty() && right.edges.isNotEmpty())
        val walk = assertNotNull(WalkGraph(listOf(left, right)).from(50.01, edge - 0.004)!!.to(50.01, edge + 0.006))
        assertTrue(abs(walk.metres - 0.01 * 111_195 * 0.6427) < 6, "${walk.metres}")
        assertTrue(1 in left.edges.toList(), "steps are marked")
    }

    @Test fun walksWherePeopleMay() {
        fun ok(vararg t: Pair<String, String>) = Overpass.walkable(mapOf(*t))
        assertTrue(ok("highway" to "footway") && ok("highway" to "path", "access" to "customers"))
        assertTrue(ok("highway" to "cycleway", "foot" to "designated") && !ok("highway" to "cycleway"))
        assertTrue(!ok("highway" to "service", "access" to "private") && ok("highway" to "service", "access" to "private", "foot" to "yes"))
        assertTrue(!ok("highway" to "primary", "foot" to "use_sidepath"))
    }
}
