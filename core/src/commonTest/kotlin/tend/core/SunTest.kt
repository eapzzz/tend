package tend.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue

class SunTest {
    private fun near(a: Double, b: Double, by: Double, what: String) = assertTrue(abs(a - b) < by, "$what: $a instead of $b")

    @Test fun standsSouthAtNoonAndAsHighAsTheSeasonSays() {
        // Warsaw, solar noon on the solstices: 90 - 52.2 +- 23.4.
        val june = Sun.at(52.2, 21.0, 1_782_038_280_000) // 21 June 2026, 10:38 UTC
        near(june.height, 61.2, 0.6, "height in June"); near(june.azimuth, 180.0, 3.0, "azimuth in June")
        val december = Sun.at(52.2, 21.0, 1_797_849_840_000) // 21 December 2026, 10:44 UTC
        near(december.height, 14.4, 0.6, "height in December"); near(december.azimuth, 180.0, 3.0, "azimuth in December")
    }

    @Test fun risesInTheEastAndIsGoneAtNight() {
        val morning = Sun.at(52.2, 21.0, 1_774_065_600_000) // 21 March 2026, 04:00 UTC
        near(morning.azimuth, 85.0, 12.0, "azimuth at an equinox dawn")
        assertTrue(Sun.at(52.2, 21.0, 1_797_894_000_000).height < -40)
    }
}
