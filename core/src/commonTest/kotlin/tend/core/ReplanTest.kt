package tend.core

import kotlin.test.Test
import kotlin.test.assertEquals

class ReplanTest {
    @Test fun backToBackFromTheNextFiveMinutes() = assertEquals(
        listOf("a" to 10 * 60 + 5, "b" to 10 * 60 + 35),
        Replan.place(listOf(Triple("b", 9 * 60, 15), Triple("a", 8 * 60, 30)).reversed(), emptyList(), 10 * 60 + 2),
    )

    @Test fun skipsAroundPlannedTasks() = assertEquals(
        listOf("a" to 11 * 60),
        Replan.place(listOf(Triple("a", 8 * 60, 30)), listOf(10 * 60 to 60), 10 * 60 - 10),
    )

    @Test fun whatDoesNotFitTodayIsNull() = assertEquals(
        listOf("a" to null),
        Replan.place(listOf(Triple("a", 8 * 60, 60)), emptyList(), 23 * 60 + 30),
    )

    @Test fun orderFollowsTheOriginalStart() = assertEquals(
        listOf("first", "second"),
        Replan.place(listOf(Triple("second", 9 * 60, 10), Triple("first", 7 * 60, 10)), emptyList(), 12 * 60).map { it.first },
    )
}
