package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import tend.core.cash.*

/** An invented mall: a hall 10 m wide between two rows of shops, on two floors; the lift is at the far east end. */
class MallTest {
    private fun box(x: Int, y: Int, w: Int, h: Int) = intArrayOf(x, y, x + w, y, x + w, y + h, x, y + h, x, y)
    private fun room(x: Int, y: Int, name: String, bank: String? = null) = MallRoom(box(x, y, 200, 200), name, if (bank != null) RoomKind.BANK else RoomKind.SHOP, bank)
    /** Shops of 20 by 20 m: a row to the south from y -250 to -50, one to the north from 50 to 250. */
    private fun floor(level: Int, vararg names: String) = MallFloor(level, names.mapIndexed { i, n -> room(i / 2 * 200, if (i % 2 == 0) -250 else 50, n, if (n.startsWith("ING")) "ing" else null) })

    private val ground = floor(0, "Buty", "Książki", "Zabawki", "Kwiaty", "Mapy", "Lampy")
    private val upper = floor(1, "Czapki", "Obrazy", "Zegary", "Dywany", "ING Bank Zmyślony", "Rowery")
    private fun mall(vararg links: MallLink, floors: List<MallFloor> = listOf(ground, upper), machines: List<MallMachine> = emptyList()) =
        MallPlan(1, "Galeria Zmyślona", 52.05, 21.95, floors, links.toList(), listOf(MallDoor(0, 0, 0, main = true)), machines)
    private val up = MallLink(LinkKind.ESCALATOR, intArrayOf(0, 1), intArrayOf(200, 0, 300, 0), oneWay = true)
    private val lift = MallLink(LinkKind.LIFT, intArrayOf(0, 1), intArrayOf(590, 0))
    private val door = MallSpot(0, 0, 0)
    private fun point(network: String = "euronet", place: String = "Galeria Zmyślona", x: Double = 0.0, y: Double = 0.0, id: String = "euronet:AAXX0001", inside: String? = null) =
        mall().let { CashPoint(id, network, place, "ul. Przykładowa 1", "Zmyślone Miasto", it.lat(y), it.lon(x), inside = inside) }

    @Test fun walksOnlyBetweenTheShops() {
        val walk = MallWalk(mall())
        assertTrue(walk.open(0, 300, 0), "the hall, though nobody mapped it")
        assertTrue(!walk.open(0, 300, 100), "inside a shop")
        assertTrue(!walk.open(0, 300, 400), "outside, behind the shops")
        val r = assertNotNull(walk.to(MallSpot(0, 550, 0))?.from(door))
        assertEquals(listOf(0), r.legs.map { it.level })
        assertTrue(r.metres in 53..58, "straight along the hall: ${r.metres}")
    }

    @Test fun changesFloors() {
        val walk = MallWalk(mall(up, lift))
        val bank = MallSpot(1, 500, -150, upper.rooms[4])
        val r = assertNotNull(walk.to(bank)?.from(door))
        assertEquals(listOf(0, 1), r.legs.map { it.level })
        assertEquals(LinkKind.ESCALATOR, r.legs[0].link?.kind)
        assertEquals(listOf(Turn.START, Turn.ESCALATOR, Turn.END), walk.steps(r).map { it.turn }.filter { it != Turn.LEFT && it != Turn.RIGHT })
        val easy = assertNotNull(walk.to(bank, stairs = false)?.from(door))
        assertEquals(LinkKind.LIFT, easy.legs[0].link?.kind)
        // The escalator only goes up, so the way back is by lift.
        assertEquals(LinkKind.LIFT, assertNotNull(walk.to(door)?.from(bank)).legs[0].link?.kind)
        assertNull(MallWalk(mall()).to(bank)?.from(door), "no stairs on the map, no way up")
    }

    @Test fun respectsTheChosenLinkAtSharedLandings() {
        val escalator = MallLink(LinkKind.ESCALATOR, intArrayOf(0, 1), intArrayOf(590, 0, 590, 0), oneWay = true)
        val walk = MallWalk(mall(lift, escalator))
        val upstairs = MallSpot(1, 200, 0)
        assertEquals(LinkKind.LIFT, walk.to(upstairs, stairs = false)?.from(door)?.legs?.first()?.link?.kind)
        assertEquals(LinkKind.ESCALATOR, walk.to(upstairs)?.from(door)?.legs?.first()?.link?.kind)
        assertEquals(LinkKind.LIFT, walk.to(door)?.from(upstairs)?.legs?.first()?.link?.kind)
    }

    @Test fun distinguishesFloorsFromOtherNumbers() {
        fun find(text: String) = mall().stand(point(inside = text))?.level
        assertNull(find("Lokal 1 przy wejściu 0"))
        assertEquals(1, find("Bramka 8, na 1. piętrze"))
        assertEquals(0, find("Na parterze przy kasie 1"))
        assertEquals(1, find("Lokal 22, poziom +1"))
        assertNull(find("Na poziomie -2"))
    }

    @Test fun rejectsBrokenPlans() {
        assertTrue(mall().usable())
        assertTrue(!mall(floors = emptyList()).usable())
        assertTrue(!mall(floors = listOf(MallFloor(0, emptyList()))).usable())
        assertTrue(!mall(floors = listOf(MallFloor(0, ground.rooms, paths = listOf(intArrayOf(0, 0, 800_000, 10))))).usable())
    }

    @Test fun aPathAlongAWallDoesNotOpenTheShop() {
        val p = MallFloor(0, ground.rooms, paths = listOf(intArrayOf(0, 50, 600, 50)))
        assertTrue(!MallWalk(mall(floors = listOf(p))).open(0, 100, 55))
    }

    @Test fun saysWhereToTurn() {
        // One shop is missing, and a machine stands at the back of the gap.
        val walk = MallWalk(mall(floors = listOf(MallFloor(0, ground.rooms.filter { it.name != "Kwiaty" }, listOf(listOf(box(0, -50, 600, 100)), listOf(box(200, 50, 200, 200)))))))
        val steps = walk.steps(assertNotNull(walk.to(MallSpot(0, 300, 230))?.from(door)))
        assertEquals(listOf(Turn.START, Turn.LEFT, Turn.END), steps.map { it.turn })
        assertEquals("Książki", steps[1].by)
    }

    @Test fun keepsOutOfTheVoid() {
        val hole = MallFloor(0, ground.rooms, listOf(listOf(box(0, -50, 600, 100), box(200, -30, 200, 60))))
        val walk = MallWalk(mall(floors = listOf(hole)))
        assertTrue(!walk.open(0, 300, 0))
        val line = assertNotNull(walk.to(MallSpot(0, 550, 0))?.from(door)).legs.single().line
        for (i in 2 until line.size step 2) for (k in 0..20) {
            val x = line[i - 2] + (line[i] - line[i - 2]) * k / 20; val y = line[i - 1] + (line[i + 1] - line[i - 1]) * k / 20
            assertTrue(x < 190 || x > 410 || y < -20 || y > 20, "steps over the edge at $x, $y")
        }
    }

    @Test fun findsTheFloorOfAMachine() {
        val known = listOf(MallMachine(100, 0, 1, "AAXX0001", "euronet"), MallMachine(500, 10, 0, null, "euronet"))
        val plan = mall(machines = known)
        assertEquals(1, plan.stand(point())?.level, "by the number on the machine")
        assertEquals("ING Bank Zmyślony", plan.stand(point("ing", "ING Bank", id = "ing:1"))?.room?.name, "in its own branch")
        assertEquals(0, plan.stand(point(), level = 0)?.level, "where the owner pointed")
        assertNull(plan.stand(point("planetcash", id = "itcard:X"), level = -1), "the corrected floor no longer exists")
        assertEquals(1, plan.stand(point("planetcash", x = 550.0, id = "itcard:X", inside = "Poziom +1"))?.level)
        assertEquals(1, plan.stand(point("planetcash", "Rowery, przy kasach", id = "itcard:X"))?.level, "by the shop")
        assertNull(plan.stand(point("planetcash", id = "itcard:X")), "nobody says, and two floors are possible")
        assertEquals(false, plan.stand(point(x = 540.0, id = "euronet:X"))?.sure)
        assertEquals(0, mall(floors = listOf(ground)).stand(point("planetcash", id = "itcard:X"))?.level, "only one floor")
        assertEquals(listOf("Mapy", "Lampy"), plan.beside(MallSpot(0, 500, -10)))
    }

    @Test fun drawsTheFloorInOnePiece() {
        val hole = MallFloor(0, ground.rooms, listOf(listOf(box(0, -50, 600, 100), box(200, -30, 200, 60))))
        val rings = MallWalk(mall(floors = listOf(hole))).plates.single()
        assertEquals(2, rings.size, "the outline and the void")
        val outer = rings.first { it.holds(100, 100) }
        assertTrue(outer.size / 2 <= 8, "straight walls stay straight: ${outer.toList()}")
        assertTrue(listOf(-9 to -150, 609 to 150).all { (x, y) -> outer.holds(x, y) } && !outer.holds(-40, 0), "with a rim around the rooms")
        assertTrue(rings.first { it !== outer }.holds(300, 0))
    }

    @Test fun cutsShapesIntoTriangles() {
        fun size(s: IntArray, t: IntArray) = (t.indices step 3).sumOf { i ->
            val (a, b, c) = listOf(t[i] * 2, t[i + 1] * 2, t[i + 2] * 2)
            ((s[b] - s[a]) * (s[c + 1] - s[a + 1]) - (s[b + 1] - s[a + 1]) * (s[c] - s[a])).also { assertTrue(it > 0) } / 2
        }
        // Clockwise, closed, bent like a U: seven squares of a hundred.
        val u = intArrayOf(0, 0, 0, 30, 10, 30, 10, 10, 20, 10, 20, 30, 30, 30, 30, 0, 0, 0).tidy()
        assertEquals(16, u.size)
        assertEquals(700, size(u, u.triangles()))
    }

    @Test fun placesANameInsideABentRoom() {
        val bent = MallRoom(intArrayOf(0, 0, 300, 0, 300, 100, 100, 100, 100, 300, 0, 300))
        assertTrue(bent.shape.holds(bent.middle[0], bent.middle[1]))
        assertEquals(0.0, bent.away(50, 50)); assertEquals(50.0, bent.away(150, 150))
    }
}
