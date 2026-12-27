package tend.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import tend.core.cash.*

class HoursTest {
    private fun at(text: String) = LocalDateTime.parse(text).localMinutes()
    private val shop = WeekHours.osm("Mo-Sa 06:00-21:00; Su 09:00-18:00")!!

    @Test fun readsTheCommonWaysOfWritingHours() {
        assertEquals("24/7", WeekHours.osm("24/7")!!.encode())
        assertEquals("06:00-21:00;06:00-21:00;06:00-21:00;06:00-21:00;06:00-21:00;06:00-21:00;09:00-18:00", shop.encode())
        assertEquals("08:00-20:00;08:00-20:00;08:00-20:00;08:00-20:00;08:00-20:00;09:00-14:00;;", WeekHours.osm("Mo-Fr 08:00-20:00, Sa 09:00-14:00; PH off")!!.encode())
        assertEquals(WeekHours.osm("Mo-Su 10:00-22:00")!!.encode(), WeekHours.osm("10:00-22:00; 2026 Dec 06 10:00-20:00")!!.encode())
        assertEquals("24/7", WeekHours.daily("00:00-23:59")!!.encode())
        for (odd in listOf("Mo-Fr sunrise-sunset", "Nov-Mar: Mo-Su 10:00-18:00", "Su[1] 10:00-14:00", "by appointment", "08:00+")) assertNull(WeekHours.osm(odd), odd)
        assertNull(WeekHours.parse("06:00-21:00;x;;;;;"))
        for (h in listOf(shop, WeekHours.parse("24/7")!!)) assertEquals(h.encode(), WeekHours.parse(h.encode())!!.encode())
    }

    @Test fun knowsWhenItCloses() {
        // Tuesday.
        assertEquals(OpenState(Open.YES, until = at("2026-11-17T21:00")), shop.at(at("2026-11-17T20:50")))
        assertEquals(OpenState(Open.NO, opens = at("2026-11-18T06:00")), shop.at(at("2026-11-17T21:00")))
        val night = WeekHours.osm("Mo-Su 18:00-02:00")!!
        assertEquals(at("2026-11-18T02:00"), night.at(at("2026-11-18T01:00")).until, "a span after midnight belongs to the evening before")
        val split = WeekHours.parse("00:00-24:00;00:00-24:00;00:00-20:00;;;;")!!
        assertEquals(at("2026-11-18T20:00"), split.at(at("2026-11-16T10:00")).until, "whole days join")
    }

    @Test fun doubtsHolidaysAndSundaysWithoutTrade() {
        assertEquals(Doubt.HOLIDAY, shop.at(at("2026-12-26T12:00")).doubt)
        assertEquals(Open.MAYBE, shop.at(at("2026-12-26T12:00")).open)
        assertEquals(Open.NO, WeekHours.osm("Mo-Sa 06:00-21:00; PH off")!!.at(at("2026-12-26T12:00")).open, "the shop said so itself")
        assertEquals(Doubt.SUNDAY, shop.at(at("2026-11-15T12:00")).doubt)
        assertEquals(at("2026-11-16T06:00"), shop.at(at("2026-11-14T23:00")).opens, "never promises a Sunday without trade")
        assertEquals(OpenState(Open.YES, until = at("2026-12-20T18:00")), shop.at(at("2026-12-20T12:00")), "a trading Sunday")
        assertEquals(Open.YES, WeekHours.parse("24/7")!!.at(at("2026-12-25T03:00")).open)
    }

    @Test fun polishCalendar() {
        for (d in listOf("2026-04-05", "2026-04-06", "2026-05-24", "2026-06-04", "2027-03-28", "2027-05-27", "2026-12-24")) assertTrue(isHoliday(LocalDate.parse(d)), d)
        val year = generateSequence(LocalDate(2026, 1, 1)) { LocalDate.fromEpochDays((it.toEpochDays() + 1).toInt()) }.takeWhile { it.year < 2028 }
        assertEquals(
            listOf("2026-01-25", "2026-03-29", "2026-04-26", "2026-06-28", "2026-08-30", "2026-12-06", "2026-12-13", "2026-12-20",
                "2027-01-31", "2027-03-21", "2027-04-25", "2027-06-27", "2027-08-29", "2027-12-05", "2027-12-12", "2027-12-19"),
            year.filter(::isTradingSunday).map { it.toString() }.toList(),
        )
    }
}

class PickTest {
    private val bank = CashBank(
        id = "bank", name = "Bank", accounts = listOf(CashAccount("young", "Young"), CashAccount("plain", "Plain")),
        accepts = mapOf(
            "own" to Accept(fees = mapOf("*" to Fee())),
            "paid" to Accept(fees = mapOf("young" to Fee(0.2, 200), "*" to Fee(0.5, 500))),
            "silent" to Accept(),
            "rumour" to Accept(sure = false),
        ),
    )
    private fun at(text: String) = LocalDateTime.parse(text).localMinutes()
    private val now = at("2026-11-17T12:00")
    private val want = Want(bank, "young", now)
    private fun point(id: String, network: String, lat: Double = 50.0, hours: String? = "24/7") =
        CashPoint(id, network, "Place $id", "Street 1", "City", lat, 20.0, hours = hours)
    private fun offer(p: CashPoint, minutes: Int, want: Want = this.want) = offer(Spot(listOf(p)), Way(minutes * 60, minutes * 80, true), want)

    @Test fun showsOnlyWhatTheBankAccepts() {
        val all = listOf("own", "paid", "silent", "rumour", "foreign").map { point(it, it) }
        fun shown(f: CashFilter) = all.filter { f.fits(it, bank, "young") }.map { it.id }
        assertEquals(listOf("own", "paid", "silent"), shown(CashFilter()))
        assertEquals(listOf("own"), shown(CashFilter(free = true)), "an unknown fee is not a free one")
        assertEquals(listOf("own", "paid", "silent", "rumour"), shown(CashFilter(unsure = true)), "a network without a rule never shows")
        assertEquals(emptyList(), all.filter { CashFilter().fits(it, CashBank("other", "Other"), "x") })
    }

    @Test fun feesFollowTheAccount() {
        val p = point("a", "paid")
        assertEquals(200, bank.fee(p, "young")!!.of(50_000), "the minimum")
        assertEquals(400, bank.fee(p, "young")!!.of(200_000))
        assertEquals(1_000, bank.fee(p, "plain")!!.of(200_000))
        assertNull(bank.fee(point("b", "silent"), "young"))
        assertTrue(bank.fee(point("c", "own"), "anything")!!.free)
    }

    @Test fun walksALittleFurtherToPayNothing() {
        val paid = offer(point("paid", "paid"), 3)
        val free = offer(point("free", "own"), 4)
        assertEquals(free, listOf(paid, free).minBy { it.cost })
        assertEquals(Reason(1, Why.FREE, 200), reason(free, paid))
        assertEquals(paid, listOf(paid, offer(point("later", "own"), 6)).minBy { it.cost }, "two złoty are not worth three minutes")
        val far = offer(point("far", "own"), 12)
        assertEquals(paid, listOf(paid, far).minBy { it.cost }, "but not across the city")
        assertNull(reason(paid, paid))
    }

    @Test fun looksAtTheClockOnArrival() {
        val closing = point("c", "own", hours = "06:00-12:10;".repeat(6) + "06:00-12:10")
        assertEquals(Open.YES, offer(closing, 5).state.open)
        assertEquals(5, offer(closing, 5).margin(now))
        assertEquals(Open.NO, offer(closing, 15).state.open)
        assertTrue(!offer(closing, 15).usable)
        assertTrue(offer(closing, 5).cost > offer(point("d", "own"), 9).cost, "five minutes to spare are not enough")
        assertEquals(Open.UNKNOWN, offer(point("e", "own", hours = null), 5).state.open)
        assertEquals(Why.OPEN, reason(offer(point("d", "own"), 20), offer(closing, 15))!!.why)
    }

    @Test fun prefersADoorThatIsOpenForSure() {
        val shop = point("shop", "own", hours = "06:00-21:00;".repeat(6) + "06:00-21:00")
        fun better(day: String, near: CashPoint) = at(day).let { t -> offer(point("always", "own"), 15, want.copy(now = t)).cost < offer(near, 3, want.copy(now = t)).cost }
        assertTrue(!better("2026-11-17T12:00", shop) && !better("2026-11-17T12:00", shop.copy(hours = null)), "an ordinary Tuesday")
        assertTrue(better("2026-12-26T12:00", shop) && better("2026-12-26T12:00", shop.copy(hours = null)), "Boxing Day")
        assertTrue(better("2026-11-17T23:00", shop.copy(hours = null)), "nobody says it is open at night")
        assertEquals(Doubt.SUNDAY, offer(shop.copy(hours = null), 3, want.copy(now = at("2026-11-15T12:00"))).state.doubt)
    }

    @Test fun brokenMachinesNeverWin() {
        val near = point("near", "own")
        val broken = offer(near, 1, want.copy(avoid = setOf("near")))
        assertTrue(!broken.usable && broken.cost > offer(point("far", "paid"), 60).cost)
        assertTrue(!offer(near.copy(out = true), 1).usable)
        val both = Spot(listOf(near, point("twin", "paid")))
        assertEquals("twin", offer(both, Way(60, 80, true), want.copy(avoid = setOf("near"))).point.id, "its neighbour still works")
    }

    @Test fun neighboursShareAMarker() {
        fun ids(vararg p: CashPoint) = spots(p.toList()).map { s -> s.points.map { it.id } }
        fun at(id: String, lat: Double, network: String = "planetcash") = point(id, network, lat)
        assertEquals(listOf(listOf("a", "b"), listOf("c"), listOf("d")), ids(at("a", 50.0), at("b", 50.0002), at("c", 50.0004), at("d", 50.01)))
        assertEquals(listOf(listOf("a"), listOf("b")), ids(at("a", 50.0), at("b", 50.0005)), "one mall and one address, two places to walk to")
        assertEquals(listOf(listOf("a"), listOf("b", "c")), ids(at("a", 50.0), at("b", 50.0, "mbank"), at("c", 50.0, "euronet-mbank")), "a bank's kiosk is not the machine by the entrance, wherever a list draws it")
        assertEquals(listOf(listOf("a"), listOf("b")), ids(at("a", 50.0), at("b", 50.0, "euronet")), "two brands are two markers")
        assertEquals(listOf(listOf("a", "b")), crowds(spots(listOf(at("a", 50.0), at("b", 50.0001, "euronet"), at("c", 50.0003, "cashline")))).map { c -> c.map { it.id } }, "drawn side by side")
        assertEquals(listOf("pawła ii 82", "komorowskiego 41", "maja 47a", null), listOf("al. Jana Pawła II 82", "Gen. T. Bora-Komorowskiego 41", "3 Maja 47A", "Rynek").map { it.door() })
    }

    @Test fun takesCashOutToo() {
        val bank = bank.copy(withdraws = mapOf("*" to Accept(fees = mapOf("young" to Fee(min = 250, freeFrom = 10_000)))))
        val atm = point("atm", "foreign").copy(deposit = false, withdraw = true)
        val both = point("both", "paid").copy(withdraw = true)
        val filter = CashFilter()
        assertTrue(!filter.fits(atm, bank, "young"), "never offered for a deposit")
        assertTrue(filter.fits(atm, bank, "young", Op.WITHDRAW) && filter.copy(free = true).fits(atm, bank, "young", Op.WITHDRAW))
        assertNull(bank.fee(atm, "plain", Op.WITHDRAW), "nobody said what it costs this account")
        val fee = bank.fee(atm, "young", Op.WITHDRAW)!!
        assertEquals(listOf(0L, 250L, 0L), listOf(null, 9_900L, 10_000L).map { fee.of(it) })
        assertEquals(listOf(true, false, true), listOf(null, 9_900L, 10_000L).map { fee.at(it).free })
        // One machine that does both is one place, there for the deposit first.
        val all = listOf(atm, both, both.copy(id = "atm2", deposit = false), point("rumour", "rumour", 50.01).copy(withdraw = true))
        assertEquals(listOf("both"), all.filter { filter.op(it, bank, "young") != null }.map { it.id }, "only when asked for")
        val here = spots(all) { filter.copy(atms = true).op(it, bank, "young") }
        assertEquals(listOf(listOf("atm") to Op.WITHDRAW, listOf("atm2", "both") to Op.DEPOSIT, listOf("rumour") to Op.WITHDRAW), here.map { s -> s.points.map { it.id } to s.op })
        val want = want.copy(bank = bank)
        val way = { _: CashPoint -> Way(60, 80, true) }
        assertEquals("both" to 200L, offer(here[1], want, walk = way).let { it.point.id to it.charge })
        assertEquals(0L, offer(here[1], want, Op.WITHDRAW, way).charge)
    }
}

class WalkTest {
    /** Two banks of a river with streets every 0.002°, joined by one bridge in the east. */
    private fun city(bridge: Boolean = true): WalkTile {
        val ids = ArrayList<Long>(); val at = ArrayList<Pair<Int, Int>>()
        val edges = ArrayList<Int>()
        fun node(row: Int, col: Int): Int {
            val id = row * 100L + col + 1
            if (id !in ids) { ids += id; at += (5_000_000 + row * 200) to (2_000_000 + col * 200) }
            return ids.indexOf(id)
        }
        fun edge(r1: Int, c1: Int, r2: Int, c2: Int, bend: Boolean = false) {
            val a = node(r1, c1); val b = node(r2, c2)
            val m = metres(at[a].first / 1e5, at[a].second / 1e5, at[b].first / 1e5, at[b].second / 1e5)
            edges += listOf(a, b, (m * 10).toInt(), 0)
            if (bend) edges += listOf(1, (at[b].first - at[a].first) / 2, (at[b].second - at[a].second) / 2) else edges += 0
        }
        for (r in listOf(0, 1, 2, 4, 5, 6)) for (c in 0..15) {
            if (c < 15) edge(r, c, r, c + 1, bend = true)
            if (r != 2 && r != 6) edge(r, c, r + 1, c)
        }
        if (bridge) edge(2, 15, 4, 15)
        var pid = 0L; var py = 0L; var px = 0L
        val nodes = ids.indices.flatMap { i ->
            val (y, x) = at[i]
            listOf(ids[i] - pid, y - py, x - px).also { pid = ids[i]; py = y.toLong(); px = x.toLong() }
        }
        return WalkTile(0, 0, nodes.toLongArray(), edges.toIntArray())
    }

    @Test fun goesRoundByTheBridge() {
        val reach = WalkGraph(listOf(city())).from(50.004, 20.0)!!
        val across = reach.to(50.008, 20.0)!!
        val along = reach.to(50.004, 20.004)!!
        assertTrue(metres(50.004, 20.0, 50.008, 20.0) < 450)
        assertTrue(across.metres > 4000, "over the bridge and back, was ${across.metres}")
        assertTrue(abs(along.metres - metres(50.004, 20.0, 50.004, 20.004)) < 3)
        assertTrue(abs(along.metres / WalkGraph.SPEED - along.seconds) < 1.5, "level streets at one speed")
        var drawn = 0.0
        for (i in 2 until across.line.size step 2) drawn += metres(across.line[i - 2], across.line[i - 1], across.line[i], across.line[i + 1])
        assertTrue(abs(drawn - across.metres) < 15, "the drawn line is the walked one: $drawn and ${across.metres}")
        assertTrue(across.line.first() == 50.004 && across.line.last() == 20.0)
    }

    @Test fun saysWhenThereIsNoWay() {
        val graph = WalkGraph(listOf(city(bridge = false)))
        assertNull(graph.from(50.004, 20.0)!!.to(50.008, 20.0))
        assertNull(graph.from(51.0, 20.0), "no street near the start")
        assertNull(WalkGraph(emptyList()).from(50.0, 20.0))
    }

    @Test fun startsAndEndsInTheMiddleOfAStreet() {
        val reach = WalkGraph(listOf(city())).from(50.0, 20.0005)!!
        val same = assertNotNull(reach.to(50.0, 20.0015))
        assertTrue(abs(same.metres - metres(50.0, 20.0005, 50.0, 20.0015)) < 2)
        assertEquals(20.0005, same.line[1]); assertEquals(20.0015, same.line.last())
        val next = reach.to(50.0, 20.0035)!!
        assertTrue(abs(next.metres - metres(50.0, 20.0005, 50.0, 20.0035)) < 3)
        assertTrue(abs(reach.to(50.0, 20.0)!!.metres - metres(50.0, 20.0005, 50.0, 20.0)) < 2)
    }

    @Test fun tilesJoinByTheirCrossings() {
        val whole = city()
        // The same city cut in two: every edge in exactly one half, crossings repeated.
        val cut = whole.edges.toList().let { all ->
            var i = 0; val parts = listOf(ArrayList<Int>(), ArrayList())
            var n = 0
            while (i < all.size) { val len = 5 + all[i + 4] * 2; parts[n++ % 2] += all.subList(i, i + len); i += len }
            parts.map { WalkTile(0, 0, whole.nodes, it.toIntArray()) }
        }
        val one = WalkGraph(listOf(whole)).from(50.004, 20.0)!!.to(50.008, 20.0)!!
        val two = WalkGraph(cut).from(50.004, 20.0)!!.to(50.008, 20.0)!!
        assertEquals(one.metres, two.metres)
        assertEquals(listOf(333 to 1250), WalkTile.covering(50.02, 20.01, emptyList()), "the middle of a tile needs no other")
        assertEquals(listOf(333 to 1250, 333 to 1251), WalkTile.covering(50.036, 20.01, emptyList()), "near its edge the neighbour too, nearest first")
    }
}
