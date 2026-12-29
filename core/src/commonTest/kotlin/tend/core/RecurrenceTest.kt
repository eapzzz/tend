package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

class RecurrenceTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun days(vararg s: String) = s.map(::d)
    private fun series(start: String, repeat: Repeat, title: String = "Siłownia") =
        Task(title = title, createdAt = 1, plannedDate = start, plannedTime = "07:00", durationMin = 60, repeat = repeat)
    private fun occ(seriesId: String, series: Task, date: String) =
        series.copy(repeat = null, seriesId = seriesId, occurrenceDate = date, plannedDate = date)

    // ---------------------------------------------------------------- dates

    @Test fun dailyEveryTwo() = assertEquals(
        days("2026-12-01", "2026-12-03", "2026-12-05", "2026-12-07", "2026-12-09"),
        Recurrence.dates(Repeat(Freq.DAILY, 2), d("2026-12-01"), d("2026-12-01"), d("2026-12-09")),
    )

    @Test fun weeklyOnWeekdays() = assertEquals(
        days("2026-12-02", "2026-12-07", "2026-12-09", "2026-12-14"),
        Recurrence.dates(Repeat(Freq.WEEKLY, weekdays = listOf(1, 3)), d("2026-12-01"), d("2026-11-30"), d("2026-12-14")),
    )

    @Test fun weeklyEmptyWeekdaysUsesStartDay() = assertEquals(
        days("2026-12-04", "2026-12-11", "2026-12-18"),
        Recurrence.dates(Repeat(Freq.WEEKLY), d("2026-12-04"), d("2026-12-01"), d("2026-12-20")),
    )

    @Test fun everyTwoWeeksAcrossYearEnd() = assertEquals(
        days("2026-12-21", "2027-01-04", "2027-01-18"),
        Recurrence.dates(Repeat(Freq.WEEKLY, 2), d("2026-12-21"), d("2026-12-01"), d("2027-01-24")),
    )

    @Test fun monthlyOn31stFallsBack() = assertEquals(
        days("2028-01-31", "2028-02-29", "2028-03-31", "2028-04-30"),
        Recurrence.dates(Repeat(Freq.MONTHLY), d("2028-01-31"), d("2028-01-01"), d("2028-04-30")),
    )

    @Test fun yearlyIsMonthlyEvery12() = assertEquals(
        days("2028-02-29", "2029-02-28", "2030-02-28"),
        Recurrence.dates(Repeat(Freq.MONTHLY, 12), d("2028-02-29"), d("2028-01-01"), d("2030-12-31")),
    )

    @Test fun untilIsInclusive() {
        assertEquals(
            days("2026-12-03", "2026-12-04", "2026-12-05"),
            Recurrence.dates(Repeat(Freq.DAILY, until = "2026-12-05"), d("2026-12-03"), d("2026-12-01"), d("2026-12-31")),
        )
        assertEquals(
            days("2026-12-04", "2026-12-11"),
            Recurrence.dates(Repeat(Freq.WEEKLY, until = "2026-12-15"), d("2026-12-04"), d("2026-12-01"), d("2026-12-31")),
        )
    }

    @Test fun rangeBeforeStartIsEmpty() =
        assertEquals(emptyList(), Recurrence.dates(Repeat(Freq.DAILY), d("2026-12-10"), d("2026-12-01"), d("2026-12-09")))

    @Test fun resultsAreCapped() =
        assertEquals(1000, Recurrence.dates(Repeat(Freq.DAILY), d("2026-01-01"), d("2026-01-01"), d("2036-01-01")).size)

    // ---------------------------------------------------------------- occurrences

    @Test fun virtualSkipsStoredAndTombstones() {
        val s = series("2026-12-01", Repeat(Freq.DAILY))
        val moved = occ("s", s, "2026-12-05").copy(plannedDate = "2026-12-06")
        val v = Recurrence.virtual("s", s, listOf(Stored("s@2026-12-03", null), Stored("s@2026-12-05", moved)), d("2026-12-01"), d("2026-12-06"))
        // The 5th moved onto the 6th, so the 6th shows that one, not a second copy.
        assertEquals(listOf("s@2026-12-01", "s@2026-12-02", "s@2026-12-04"), v.map { it.first })
        val first = v.first().second
        assertEquals("2026-12-01", first.plannedDate)
        assertEquals("2026-12-01", first.occurrenceDate)
        assertEquals("s", first.seriesId)
        assertNull(first.repeat)
        assertEquals("07:00", first.plannedTime)
    }

    @Test fun occurrenceIdsAreDeterministic() {
        val s = series("2026-12-01", Repeat(Freq.DAILY))
        val a = Recurrence.complete("s", s, d("2026-12-02"), occ("s", s, "2026-12-02"), at = 5, completedOn = d("2026-12-02"))
        val b = Recurrence.complete("s", s, d("2026-12-02"), occ("s", s, "2026-12-02"), at = 9, completedOn = d("2026-12-02"))
        assertEquals((a.single() as Change.Put).id, (b.single() as Change.Put).id)
        assertEquals("s@2026-12-02", occurrenceId("s", d("2026-12-02")))
        assertEquals("s" to d("2026-12-02"), parseOccurrenceId("s@2026-12-02"))
        assertEquals("a-b" to d("2026-12-02"), parseOccurrenceId("a-b@2026-12-02"))
        assertNull(parseOccurrenceId("abc"))
        assertNull(parseOccurrenceId("a@2026-13-01"))
    }

    @Test fun afterDoneMovesStart() {
        val s = series("2026-12-07", Repeat(Freq.WEEKLY, afterDone = true))
        val changes = Recurrence.complete("s", s, d("2026-12-07"), occ("s", s, "2026-12-07"), at = 5, completedOn = d("2026-12-10"))
        val done = changes.filterIsInstance<Change.Put>().single { it.id == "s@2026-12-07" }
        assertEquals(5L, done.task.completedAt)
        val template = changes.filterIsInstance<Change.Put>().single { it.id == "s" }.task
        assertEquals("2026-12-17", template.plannedDate)
        val v = Recurrence.virtual("s", template, listOf(Stored("s@2026-12-07", done.task)), d("2026-12-01"), d("2026-12-31"))
        assertEquals(listOf("s@2026-12-17"), v.map { it.first })
    }

    @Test fun afterDoneWaitsWhenLate() {
        val s = series("2026-12-07", Repeat(Freq.WEEKLY, afterDone = true))
        fun ids(from: String, to: String, vararg stored: Stored) = Recurrence.virtual("s", s, stored.toList(), d(from), d(to)).map { it.first }
        assertEquals(listOf("s@2026-12-07"), ids("2026-12-10", "2026-12-10"))
        assertEquals(emptyList(), ids("2026-12-01", "2026-12-06"))
        // Moved to another day, it is still the one open occurrence.
        assertEquals(emptyList(), ids("2026-12-10", "2026-12-10", Stored("s@2026-12-01", occ("s", s, "2026-12-01"))))
    }

    @Test fun afterDoneGoesOnWhenDoneEarlyOrSkipped() {
        val s = series("2026-12-17", Repeat(Freq.WEEKLY, afterDone = true))
        fun template(c: List<Change>) = c.filterIsInstance<Change.Put>().single { it.id == "s" }.task.plannedDate
        assertEquals("2026-12-18", template(Recurrence.complete("s", s, d("2026-12-17"), occ("s", s, "2026-12-17"), 5, d("2026-12-10"))))
        val skipped = Recurrence.delete(Scope.THIS, "s", s, d("2026-12-17"), emptyList())
        assertEquals("2026-12-24", template(skipped))
        assertEquals("s@2026-12-17", skipped.filterIsInstance<Change.Delete>().single().id)
    }

    // ---------------------------------------------------------------- edits

    @Test fun editThisWritesOccurrence() {
        val s = series("2026-12-01", Repeat(Freq.DAILY))
        val before = occ("s", s, "2026-12-03")
        val changes = Recurrence.edit(Scope.THIS, "s", s, d("2026-12-03"), before, before.copy(title = "Basen", plannedTime = "08:00"), emptyList(), "n")
        val put = changes.single() as Change.Put
        assertEquals("s@2026-12-03", put.id)
        assertEquals("Basen", put.task.title)
        assertEquals("s", put.task.seriesId)
        assertEquals("2026-12-03", put.task.occurrenceDate)
        assertNull(put.task.repeat)
    }

    @Test fun editFutureSplitsSeries() {
        val s = series("2026-12-01", Repeat(Freq.DAILY))
        val before = occ("s", s, "2026-12-05")
        val later = occ("s", s, "2026-12-07").copy(notes = "własne")
        val laterDone = occ("s", s, "2026-12-08").copy(completedAt = 3)
        val stored = listOf(
            Stored("s@2026-12-02", occ("s", s, "2026-12-02")),
            Stored("s@2026-12-07", later),
            Stored("s@2026-12-08", laterDone),
            Stored("s@2026-12-09", null),
        )
        val changes = Recurrence.edit(Scope.FUTURE, "s", s, d("2026-12-05"), before, before.copy(title = "Basen"), stored, "n")
        val puts = changes.filterIsInstance<Change.Put>().associate { it.id to it.task }
        val deletes = changes.filterIsInstance<Change.Delete>().map { it.id }.toSet()

        assertEquals("2026-12-04", puts.getValue("s").repeat?.until)
        assertEquals("Siłownia", puts.getValue("s").title)
        val fresh = puts.getValue("n")
        assertEquals("2026-12-05", fresh.plannedDate)
        assertEquals("Basen", fresh.title)
        assertEquals(Repeat(Freq.DAILY), fresh.repeat)
        assertNull(fresh.seriesId)

        assertEquals("Basen", puts.getValue("n@2026-12-07").title)
        assertEquals("własne", puts.getValue("n@2026-12-07").notes)
        assertEquals("n", puts.getValue("n@2026-12-07").seriesId)
        assertEquals("Siłownia", puts.getValue("n@2026-12-08").title)
        assertEquals(setOf("s@2026-12-07", "s@2026-12-08", "n@2026-12-09"), deletes)
        assertEquals(false, "s@2026-12-02" in puts || "s@2026-12-02" in deletes)
    }

    @Test fun editFutureOnStartActsAsAll() {
        val s = series("2026-12-01", Repeat(Freq.DAILY))
        val before = occ("s", s, "2026-12-01")
        val changes = Recurrence.edit(Scope.FUTURE, "s", s, d("2026-12-01"), before, before.copy(title = "Basen"), emptyList(), "n")
        val put = changes.single() as Change.Put
        assertEquals("s", put.id)
        assertEquals("Basen", put.task.title)
        assertNull(put.task.repeat?.until)
    }

    @Test fun editAllAppliesChangedFieldsOnly() {
        val s = series("2026-12-01", Repeat(Freq.DAILY))
        val before = occ("s", s, "2026-12-03")
        val own = occ("s", s, "2026-12-05").copy(notes = "własne", plannedDate = "2026-12-06")
        val done = occ("s", s, "2026-12-02").copy(completedAt = 3)
        val changes = Recurrence.edit(
            Scope.ALL, "s", s, d("2026-12-03"), before, before.copy(title = "Basen", plannedTime = "08:00"),
            listOf(Stored("s@2026-12-05", own), Stored("s@2026-12-02", done), Stored("s@2026-12-04", null)), "n",
        )
        val puts = changes.filterIsInstance<Change.Put>().associate { it.id to it.task }
        assertEquals(setOf("s", "s@2026-12-05"), puts.keys)
        assertEquals("Basen", puts.getValue("s").title)
        assertEquals("08:00", puts.getValue("s").plannedTime)
        assertEquals("2026-12-01", puts.getValue("s").plannedDate)
        assertEquals(Repeat(Freq.DAILY), puts.getValue("s").repeat)
        val moved = puts.getValue("s@2026-12-05")
        assertEquals("Basen", moved.title)
        assertEquals("08:00", moved.plannedTime)
        assertEquals("własne", moved.notes)
        assertEquals("2026-12-06", moved.plannedDate)
    }

    @Test fun editAllShiftsStartWhenDateChanges() {
        val s = series("2026-12-04", Repeat(Freq.WEEKLY))
        val before = occ("s", s, "2026-12-11")
        val changes = Recurrence.edit(Scope.ALL, "s", s, d("2026-12-11"), before, before.copy(plannedDate = "2026-12-12"), emptyList(), "n")
        assertEquals("2026-12-05", (changes.single() as Change.Put).task.plannedDate)
    }

    @Test fun editAllRemovesClearedField() {
        val s = series("2026-12-01", Repeat(Freq.DAILY)).copy(icon = "pool")
        val before = occ("s", s, "2026-12-03")
        val stored = occ("s", s, "2026-12-05")
        val changes = Recurrence.edit(Scope.ALL, "s", s, d("2026-12-03"), before, before.copy(icon = null), listOf(Stored("s@2026-12-05", stored)), "n")
        changes.filterIsInstance<Change.Put>().forEach { assertNull(it.task.icon, it.id) }
    }

    // ---------------------------------------------------------------- deletes

    @Test fun deleteThisTombstones() {
        val s = series("2026-12-01", Repeat(Freq.DAILY))
        assertEquals(listOf<Change>(Change.Delete("s@2026-12-03")), Recurrence.delete(Scope.THIS, "s", s, d("2026-12-03"), emptyList()))
    }

    @Test fun deleteFutureSetsUntil() {
        val s = series("2026-12-01", Repeat(Freq.DAILY))
        val stored = listOf(
            Stored("s@2026-12-02", occ("s", s, "2026-12-02")),
            Stored("s@2026-12-06", occ("s", s, "2026-12-06")),
            Stored("s@2026-12-07", occ("s", s, "2026-12-07").copy(completedAt = 3)),
        )
        val changes = Recurrence.delete(Scope.FUTURE, "s", s, d("2026-12-05"), stored)
        assertEquals("2026-12-04", changes.filterIsInstance<Change.Put>().single { it.id == "s" }.task.repeat?.until)
        assertEquals(setOf("s@2026-12-06"), changes.filterIsInstance<Change.Delete>().map { it.id }.toSet())
    }

    @Test fun deleteAllKeepsCompleted() {
        val s = series("2026-12-01", Repeat(Freq.DAILY))
        val stored = listOf(
            Stored("s@2026-12-02", occ("s", s, "2026-12-02").copy(completedAt = 3)),
            Stored("s@2026-12-06", occ("s", s, "2026-12-06")),
        )
        val changes = Recurrence.delete(Scope.ALL, "s", s, d("2026-12-05"), stored)
        assertEquals(setOf<Change>(Change.Delete("s"), Change.Delete("s@2026-12-06")), changes.toSet())
    }
}
