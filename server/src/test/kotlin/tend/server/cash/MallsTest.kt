package tend.server.cash

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.io.InputStream
import java.nio.file.Files
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import tend.core.TendJson
import tend.core.cash.CashPoint
import tend.core.cash.LinkKind
import tend.core.cash.MallPlan
import tend.core.cash.Malls
import tend.core.cash.Overpass
import tend.core.cash.Web
import tend.core.cash.MallSpot
import tend.core.cash.MallWalk
import tend.core.cash.RoomKind
import tend.server.Config
import tend.server.tend

/** An invented mall as OpenStreetMap would answer; positions are metres from its corner. */
class MallsTest {
    private val lat = 52.05; private val lon = 21.95
    private fun y(m: Int) = lat + m / 111_195.0
    private fun x(m: Int) = lon + m / 68_380.0
    private fun p(x: Int, y: Int) = """{"lat":${y(y)},"lon":${x(x)}}"""
    private fun tags(vararg t: Pair<String, String>) = t.joinToString(",", "{", "}") { "\"${it.first}\":\"${it.second}\"" }
    private var id = 100L
    private fun way(points: List<Pair<Int, Int>>, vararg t: Pair<String, String>) =
        """{"type":"way","id":${id++},"bounds":{"minlat":${y(points.minOf { it.second })},"minlon":${x(points.minOf { it.first })},"maxlat":${y(points.maxOf { it.second })},"maxlon":${x(points.maxOf { it.first })}},"geometry":[${points.joinToString(",") { p(it.first, it.second) }}],"tags":${tags(*t)}}"""
    private fun box(x: Int, y: Int, w: Int, h: Int) = listOf(x to y, x + w to y, x + w to y + h, x to y + h, x to y)
    private fun node(x: Int, y: Int, vararg t: Pair<String, String>) = """{"type":"node","id":${id++},"lat":${y(y)},"lon":${x(x)},"tags":${tags(*t)}}"""
    private fun answer(vararg e: String) = """{"elements":[${e.joinToString(",")}]}"""
    private fun read(json: String) = TendJson.decodeFromString<Overpass.Answer>(json)

    private fun rows(level: String, first: Int = 0) = (0 until 7).flatMap { i -> listOf(
        way(box(i * 10, 0, 10, 10), "indoor" to "room", "level" to level, "shop" to "shoes", "name" to "Sklep ${first + i}"),
        way(box(i * 10, 20, 10, 10), "indoor" to "room", "level" to level, "amenity" to "cafe", "name" to "Kawa ${first + i}"),
    ) }
    private val building = way(box(-5, -5, 90, 45), "shop" to "mall", "name" to "Galeria Zmyślona")

    @Test fun findsMallsAmongMappedRooms() {
        val hotel = (0 until 30).map { way(box(it * 10, 900, 10, 10), "indoor" to "room", "level" to "1") } + way(box(0, 920, 10, 10), "indoor" to "room", "shop" to "gift", "name" to "Upominki")
        val nameless = (0 until 12).map { way(box(it * 10, 2_000, 10, 10), "indoor" to "room", "shop" to "gift", "name" to "Stoisko $it") }
        val malls = Malls.read(read(answer(*(rows("0") + rows("1") + building + hotel + nameless).toTypedArray()))).sortedBy { it.lat }
        assertEquals(listOf("Galeria Zmyślona" to 2, "" to 1), malls.map { it.name to it.floors })
        assertEquals(28, malls[0].shops)
        fun machine(x: Int, y: Int, place: String) = CashPoint("a:$x", "euronet", place, "", "", y(y), x(x))
        assertEquals(listOf("CH Bezimienne"), Malls.named(malls, listOf(machine(20, 2_005, "CH Bezimienne"), machine(20, 5_000, "Gdzie indziej"))).map { it.name }, "a mall without a machine is of no use here")
        assertEquals(listOf("CH Bezimienne"), Malls.named(malls, listOf(machine(20, 2_005, "mkiosk w ch bezimienne"), machine(40, 2_005, "CH Bezimienne"))).map { it.name }, "called like the mall, not like the stand in it")
    }

    @Test fun readsLevels() {
        assertEquals(listOf(0, 1), Malls.levels("0;1")); assertEquals(listOf(-1, 0, 1), Malls.levels("-1-1")); assertEquals(listOf(-2), Malls.levels("-2"))
        assertEquals(listOf(0), Malls.levels("-0.5")); assertEquals(listOf(-1), Malls.levels("-0.67")); assertEquals(listOf(0), Malls.levels(null))
    }

    private val hall = """{"type":"relation","id":${id++},"tags":${tags("indoor" to "corridor", "level" to "0")},"members":[
        {"type":"way","role":"outer","geometry":[${p(0, 10)},${p(70, 10)},${p(70, 20)}]},{"type":"way","role":"outer","geometry":[${p(0, 10)},${p(0, 20)},${p(70, 20)}]},
        {"type":"way","role":"inner","geometry":[${p(30, 14)},${p(36, 14)},${p(36, 16)},${p(30, 16)},${p(30, 14)}]}]}"""
    private fun plan() = answer(*(rows("0") + rows("1", 10) + listOf(
        hall, building,
        way(box(70, 0, 10, 10), "indoor" to "room", "level" to "0"), node(75, 5, "shop" to "books", "name" to "Książki", "level" to "0"),
        way(box(70, 20, 10, 10), "indoor" to "room", "level" to "1", "amenity" to "bank", "name" to "ING Bank Śląski"),
        way(box(44, 14, 2, 2), "indoor" to "area", "level" to "0", "shop" to "gift", "name" to "Stoisko"),
        // Drawn from the top down, moving against the drawing: it goes up.
        way(listOf(36 to 15, 30 to 15), "highway" to "steps", "conveying" to "backward", "level" to "1;0"),
        way(listOf(20 to 15, 26 to 15), "highway" to "steps", "level" to "0;5"),
        node(60, 15, "highway" to "elevator", "level" to "0;1"),
        node(22, 15, "highway" to "elevator"),
        node(45, 15, "highway" to "elevator", "level" to "0;1", "access" to "private"),
        way(listOf(10 to 15, 16 to 15), "highway" to "steps", "level" to "0;1", "foot" to "no"),
        node(12, 15, "entrance" to "yes", "access" to "employees"),
        node(0, 15, "entrance" to "main"), node(5, 10, "entrance" to "yes"), node(66, 15, "entrance" to "emergency"),
        node(50, 19, "amenity" to "atm", "operator" to "Euronet", "ref" to "MBXA001K", "level" to "1"),
    )).toTypedArray())
    private fun cut() = Malls.cut(Malls.read(read(plan())).single(), read(plan()))

    @Test fun cutsAPlan() {
        val plan = cut()
        assertEquals(listOf(0, 1), plan.floors.map { it.level })
        val ground = plan.floor(0)!!
        assertEquals(2, ground.halls.single().size, "two halves joined into one hall with a hole")
        assertTrue(ground.rooms.any { it.name == "Książki" && it.kind == RoomKind.SHOP }, "named by the dot inside")
        assertEquals(listOf("Stoisko"), ground.rooms.filter { it.stand }.map { it.name })
        assertEquals("ing", plan.floor(1)!!.rooms.single { it.kind == RoomKind.BANK }.bank)
        val (stairs, lift) = plan.links.partition { it.kind != LinkKind.LIFT }
        val up = stairs.single()
        assertEquals(LinkKind.ESCALATOR, up.kind); assertTrue(up.oneWay); assertEquals(listOf(0, 1), up.levels.toList())
        assertTrue(up.line.first() < up.line[up.line.size - 2], "turned round to the way it moves")
        assertEquals(listOf(0, 1), lift.single().levels.toList())
        assertEquals(1, plan.doors.size, "neither an emergency exit nor a shop's own door"); assertTrue(plan.doors[0].main)
        assertEquals(Triple("MBX001K", "euronet", 1), plan.machines.single().let { Triple(it.ref, it.sign, it.level) })
        // Positions survive the way there and back.
        assertTrue(abs(plan.lat(plan.doors[0].y.toDouble()) - y(15)) < 2e-6 && abs(plan.lon(plan.doors[0].x.toDouble()) - x(0)) < 2e-6)
    }

    @Test fun leadsFromTheDoorToAFloorAbove() {
        val plan = cut(); val door = plan.doors.single()
        val spot = assertNotNull(plan.stand(CashPoint("ing:1", "ing", "ING Bank", "", "", y(15), x(20))))
        val route = assertNotNull(MallWalk(plan).to(spot)?.from(MallSpot(door.level, door.x, door.y)))
        assertEquals(listOf(0, 1), route.legs.map { it.level })
    }

    @Test fun answersOverHttp() = testApplication {
        val web = object : Web {
            override suspend fun page(url: String): String = error("offline")
            override suspend fun <T> overpass(query: String, read: (InputStream) -> T): T = read(plan().byteInputStream())
        }
        val dir = Files.createTempDirectory("malls")
        val db = CashDb(dir.resolve("cash.db").toString()); val cash = Cash(db, web)
        val mall = Malls.read(read(plan())).single()
        db.set("malls", TendJson.encodeToString(listOf(mall)))
        application { tend(Config(dbPath = dir.resolve("t.db").toString(), devNoAuth = true), cash = cash) }
        val got = TendJson.decodeFromString<MallPlan>(client.get("/api/cash/malls/${mall.id}").bodyAsText())
        assertEquals("Galeria Zmyślona", got.name)
        assertNotNull(runBlocking { db.plan(mall.id) }, "kept for the next time")
        assertEquals(HttpStatusCode.NotFound, client.get("/api/cash/malls/7").status)
    }

    @Test fun looksForMallsRightAfterAnUpdateButOnlyOnce() = runBlocking {
        val offline = object : Web {
            override suspend fun page(url: String): String = error("offline")
            override suspend fun <T> overpass(query: String, read: (InputStream) -> T): T = error("offline")
        }
        val db = CashDb(Files.createTempDirectory("due").resolve("cash.db").toString()); val cash = Cash(db, offline)
        val now = System.currentTimeMillis()
        assertFalse(cash.due(now), "nobody uses it")
        db.set("asked", now.toString()); db.set("tried", now.toString())
        assertTrue(cash.due(now))
        cash.refresh(now)
        assertFalse(cash.due(now), "a failure waits for the next day")
        assertTrue(cash.due(now + 24 * 3_600_000))
    }
}
