package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

class AlertsTest {
    private val zone = TimeZone.UTC
    private fun at(s: String) = LocalDateTime.parse(s).toInstant(zone).toEpochMilliseconds()
    private val walk = Task(title = "Spacer", createdAt = 1, plannedDate = "2026-12-19", plannedTime = "21:45", durationMin = 30)
    private val defaults = listOf(Alert(Anchor.START, 0), Alert(Anchor.END, 0))

    @Test fun startAndEndWithBoundaries() {
        val fires = Alerts.upcoming(listOf("a" to walk), defaults, zone, at("2026-12-19T00:00"), at("2026-12-20T00:00"))
        assertEquals(listOf(at("2026-12-19T21:45"), at("2026-12-19T21:45"), at("2026-12-19T22:15"), at("2026-12-19T22:15")), fires.map { it.at })
        assertEquals(listOf("Teraz, 30 min", "Koniec"), fires.filter { !it.boundary }.map { it.text })
    }

    @Test fun ownAlertsWinAndPastOnesAreSkipped() {
        val t = walk.copy(alerts = listOf(Alert(Anchor.START, -15)))
        fun shown(after: String) = Alerts.upcoming(listOf("a" to t), defaults, zone, at(after), at("2026-12-20T00:00")).filter { !it.boundary }.map { it.text }
        assertEquals(listOf("Za 15 min"), shown("2026-12-19T21:29"))
        assertEquals(emptyList(), shown("2026-12-19T21:31"))
    }

    @Test fun noEndAlertOrLiveWindowWithoutLength() {
        val t = walk.copy(durationMin = null)
        val fires = Alerts.upcoming(listOf("a" to t), defaults, zone, at("2026-12-19T00:00"), at("2026-12-20T00:00"))
        assertEquals(listOf("Teraz"), fires.map { it.text })
        assertNull(Alerts.running(listOf("a" to t), zone, at("2026-12-19T21:45")))
    }

    @Test fun doneUndatedAndTemplatesAreQuiet() {
        val tasks = listOf(
            "done" to walk.copy(completedAt = 5),
            "inbox" to walk.copy(plannedDate = null),
            "series" to walk.copy(repeat = Repeat(Freq.DAILY)),
        )
        assertEquals(emptyList(), Alerts.upcoming(tasks, defaults, zone, 0, Long.MAX_VALUE))
    }

    @Test fun runningPicksTheLatestStart() {
        val later = walk.copy(title = "Telefon", plannedTime = "22:00", durationMin = 10)
        assertEquals("b", Alerts.running(listOf("a" to walk, "b" to later), zone, at("2026-12-19T22:05"))?.taskId)
        assertEquals("a", Alerts.running(listOf("a" to walk, "b" to later), zone, at("2026-12-19T22:12"))?.taskId)
        assertNull(Alerts.running(listOf("a" to walk), zone, at("2026-12-19T22:15")))
    }
}
