package tend.core

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Where the sun stands, in degrees: [azimuth] clockwise from north, [height] over the horizon. */
class Sun(val azimuth: Double, val height: Double) {
    companion object {
        /** Good to about a degree, from the low-precision formulas of the Astronomical Almanac. */
        fun at(lat: Double, lon: Double, epochMs: Long): Sun {
            val rad = PI / 180
            val days = epochMs / 86_400_000.0 - 10_957.5 // since noon on 1 January 2000
            val mean = (280.460 + 0.9856474 * days) * rad; val turn = (357.528 + 0.9856003 * days) * rad
            val along = mean + (1.915 * sin(turn) + 0.020 * sin(2 * turn)) * rad
            val tilt = 23.439 * rad
            val right = atan2(cos(tilt) * sin(along), cos(along)); val up = asin(sin(tilt) * sin(along))
            val hour = (280.46062 + 360.98564737 * days + lon) * rad - right
            val y = lat * rad
            val height = asin(sin(y) * sin(up) + cos(y) * cos(up) * cos(hour))
            val azimuth = atan2(sin(hour), cos(hour) * sin(y) - tan(up) * cos(y)) + PI
            return Sun((azimuth / rad % 360 + 360) % 360, height / rad)
        }
    }
}
