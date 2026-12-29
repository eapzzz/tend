package tend.core

import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuickAddTest {
    private val tue = LocalDate(2026, 12, 8) // a Tuesday

    private fun p(s: String) = QuickAdd.parse(s, tue)

    @Test fun plainTextStaysPlain() {
        val r = p("odkurzyć")
        assertEquals("odkurzyć", r.title)
        assertNull(r.plannedDate); assertNull(r.deadline); assertEquals(4, r.priority)
    }

    @Test fun fullExample() {
        val r = p("odebrać paczkę jutro 17:00 #dom @poczta p2")
        assertEquals("odebrać paczkę", r.title)
        assertEquals("2026-12-09", r.plannedDate)
        assertEquals("17:00", r.plannedTime)
        assertEquals("dom", r.project)
        assertEquals(listOf("poczta"), r.tags)
        assertEquals(2, r.priority)
    }

    @Test fun amountsAreNotDates() {
        for (s in listOf("kupić 1.5 kg ziemniaków", "mleko 1.5l", "1/2 szklanki cukru", "oprocentowanie 5.5%")) {
            assertEquals(s, p(s).title); assertNull(p(s).plannedDate)
        }
        assertEquals("2027-01-05", p("lekarz 5.1").plannedDate)
        assertEquals("2027-01-05", p("5.1 mama").plannedDate)
    }

    @Test fun deadlineIsSeparateFromPlan() {
        val r = p("raport w środę do piątku")
        assertEquals("raport", r.title)
        assertEquals("2026-12-09", r.plannedDate)
        assertEquals("2026-12-11", r.deadline)
    }

    @Test fun hourOnlyAfterADay() {
        assertEquals("17:00", p("jutro o 17 dentysta").plannedTime)
        val r = p("pomyśleć o 3 sprawach")
        assertNull(r.plannedTime)
        assertEquals("pomyśleć o 3 sprawach", r.title)
    }

    @Test fun timeAloneMeansToday() {
        val r = p("zadzwonić 9:30")
        assertEquals("2026-12-08", r.plannedDate)
        assertEquals("09:30", r.plannedTime)
    }

    @Test fun sameWeekdayMeansNextWeek() = assertEquals("2026-12-15", p("we wtorek siłownia").plannedDate)

    @Test fun relativeAndNumericDates() {
        assertEquals("2026-12-18", p("za 10 dni coś").plannedDate)
        assertEquals("2026-12-22", p("za 2 tygodnie coś").plannedDate)
        assertEquals("2027-03-12", p("przegląd 12.03").plannedDate) // past this year -> next year
        assertEquals("2026-12-24", p("wigilia 24.12").plannedDate)
    }

    @Test fun invalidDateIsLeftInTitle() {
        val r = p("coś 31.02")
        assertNull(r.plannedDate)
        assertEquals("coś 31.02", r.title)
    }

    @Test fun bareAbbreviationsNeedContext() {
        assertNull(p("kupić pt cruisera").plannedDate)
        assertEquals("2026-12-11", p("oddać do pt").deadline)
    }

    @Test fun onlyTokensFallsBackToText() = assertEquals("jutro", p("jutro").title)

    @Test fun ordinaryWordsAreNotDates() {
        val r = p("iść do sklepu po chleb")
        assertNull(r.deadline)
        assertEquals("iść do sklepu po chleb", r.title)
    }
}

class RhythmTest {
    private val day = 86_400_000L

    @Test fun emptyAndSingle() {
        assertEquals(RhythmSummary(null, 0, null), Rhythms.summarize(emptyList()))
        assertNull(Rhythms.summarize(listOf(0L)).typicalDays)
        assertNull(Rhythms.summarize(listOf(0L, 9 * day)).typicalDays)
    }

    @Test fun typicalRangeFromGaps() {
        // gaps 8, 9, 11, 10 days, inserted out of order (backdated logs)
        val events = listOf(0L, 17 * day, 8 * day, 38 * day, 28 * day)
        val s = Rhythms.summarize(events)
        assertEquals(38 * day, s.last)
        assertEquals(9..10, s.typicalDays)
    }

    @Test fun polishLabels() {
        assertEquals("dziś", Pl.ago(0))
        assertEquals("wczoraj", Pl.ago(1))
        assertEquals("6 dni temu", Pl.ago(6))
        assertEquals("3 tygodnie temu", Pl.ago(21))
        assertEquals("5 tygodni temu", Pl.ago(35))
        assertEquals("2 miesiące temu", Pl.ago(61))
        assertEquals("zwykle co 8–11 dni", Pl.typical(8..11))
        assertEquals("zwykle co ok. 1 dzień", Pl.typical(1..1))
        assertEquals("zwykle co 3–4 tygodnie", Pl.typical(21..28))
        assertEquals("zwykle co ok. 2 miesiące", Pl.typical(60..65))
        assertEquals("22 dni", Pl.days(22))
        assertEquals("12 tygodni", Pl.weeks(12))
    }

    @Test fun daysSinceUsesCalendarDays() {
        loadTimeZones()
        val zone = TimeZone.of("Europe/Warsaw")
        val lateEvening = LocalDateTime(2026, 12, 7, 23, 30).toInstant(zone).toEpochMilliseconds()
        val earlyMorning = LocalDateTime(2026, 12, 8, 0, 30).toInstant(zone).toEpochMilliseconds()
        assertEquals(1, Rhythms.daysSince(lateEvening, earlyMorning, zone))
    }
}

class MoneyTest {
    @Test fun independentCoverage() {
        val monitor = coverage(200_000, 150_000)!!
        assertEquals(75, monitor.percent); assertEquals(50_000, monitor.shortfallMinor)
        val mouse = coverage(40_000, 150_000)!!
        assertEquals(100, mouse.percent); assertTrue(mouse.affordable); assertEquals(110_000, mouse.remainingMinor)
    }

    @Test fun edgeCases() {
        assertNull(coverage(0, 100)); assertNull(coverage(100, null)); assertNull(coverage(null, 100))
        val negative = coverage(10_000, -500)!!
        assertEquals(0, negative.percent); assertEquals(10_500, negative.shortfallMinor)
        assertEquals(99, coverage(100_000, 99_999)!!.percent)
    }

    @Test fun parsingAndFormatting() {
        assertEquals(200_000, parsePriceMinor("2 000 zł"))
        assertEquals(199_999, parsePriceMinor("1999,99"))
        assertEquals(1_050, parsePriceMinor("10.5"))
        assertNull(parsePriceMinor("dużo"))
        assertEquals("2 000 zł", Pl.money(200_000))
        assertEquals("1 234,56 zł", Pl.money(123_456))
        assertEquals("−5 zł", Pl.money(-500))
    }
}

class SyncTest {
    @Test fun lastWriteWins() {
        assertTrue(wins(5, null)); assertTrue(wins(6, 5))
        assertTrue(!wins(5, 5)); assertTrue(!wins(4, 5))
    }

    @Test fun recordRoundTrip() {
        val task = Task(title = "test", createdAt = 1, tags = listOf("a"))
        val rec = SyncRecord(Kind.TASK, "id1", 10, data = encodeData(task))
        val back = TendJson.decodeFromString(SyncRecord.serializer(), TendJson.encodeToString(SyncRecord.serializer(), rec))
        assertEquals(task, decodeData<Task>(back.data))
    }
}

class DurationTest {
    private val sat = LocalDate(2026, 12, 19)
    private fun p(s: String) = QuickAdd.parse(s, sat)

    @Test fun durations() {
        p("trening 45 min").let { assertEquals(45, it.durationMin); assertEquals("trening", it.title) }
        assertEquals(90, p("nauka 1,5 h").durationMin)
        assertEquals(90, p("nauka 1.5h").durationMin)
        assertEquals(90, p("film 1h30").durationMin)
        assertEquals(90, p("film 1 h 30 min").durationMin)
        assertEquals(120, p("sprzątanie 2 godziny").durationMin)
        assertEquals(15, p("telefon 15 minut").durationMin)
        assertEquals("1 h 30 min", p("film 1h30").tokens.single { it.kind == TokenKind.DURATION }.label)
    }

    @Test fun structuredExample() {
        val r = p("trening jutro 18 45 min")
        assertEquals("trening", r.title)
        assertEquals("2026-12-20", r.plannedDate)
        assertEquals("18:00", r.plannedTime)
        assertEquals(45, r.durationMin)
    }

    @Test fun bareHourAtTheEnd() = assertEquals("09:00", p("dentysta w poniedziałek 9").plannedTime)

    @Test fun bareNumbersStayInTitle() {
        p("kupić 3 jabłka jutro").let { assertEquals("kupić 3 jabłka", it.title); assertNull(it.plannedTime) }
        p("jutro 3 jabłka").let { assertEquals("3 jabłka", it.title); assertNull(it.plannedTime) }
        p("spotkanie o 3 sprawach").let { assertNull(it.plannedTime); assertNull(it.plannedDate) }
        assertNull(p("pokój 12").durationMin)
    }

    @Test fun durationOutOfRangeStaysInTitle() {
        val r = p("maraton 999 min")
        assertNull(r.durationMin)
        assertEquals("maraton 999 min", r.title)
    }

    @Test fun durationDoesNotEatClockTime() {
        val r = p("jutro 18:00 30 min")
        assertEquals("18:00", r.plannedTime)
        assertEquals(30, r.durationMin)
    }
}
