package io.github.eapzzz.tend.ui

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Text styles measured on the owner's Structured recording (880 px wide = 402 pt, so
 * 1 pt = 2.19 px; sizes are cap height / 0.73 for Inter).
 */
object Ty {
    private fun s(size: Double, weight: Int, line: Double = size * 1.25, tracking: Double = 0.0) = TextStyle(
        fontFamily = Inter, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp,
        letterSpacing = tracking.sp, fontFeatureSettings = "tnum",
    )

    /** "18 December 2026 ›" over the week strip. */
    val headerDate = s(29.0, 700, 34.0, -0.6)
    /** Inbox / Settings large titles. */
    val largeTitle = s(32.0, 700, 38.0, -0.6)
    val navTitle = s(17.0, 600, 22.0, -0.2)
    val weekday = s(13.0, 400, 16.0)
    val dayNumber = s(20.0, 600, 24.0, -0.2)
    /** Task title on the timeline and in lists. */
    val taskTitle = s(18.0, 600, 23.0, -0.3)
    /** "20:05–20:50 (45 min)", gap hints. */
    val meta = s(14.0, 400, 18.0, -0.1)
    val hour = s(11.5, 500, 14.0)
    /** Grouped rows in the editor and Settings. */
    val row = s(17.0, 400, 22.0, -0.3)
    val rowStrong = s(17.0, 600, 22.0, -0.3)
    val section = s(15.0, 600, 20.0, -0.2)
    val footnote = s(13.0, 400, 17.0)
    val chip = s(15.0, 500, 18.0, -0.2)
    val tab = s(11.0, 600, 12.0, -0.25)
    val button = s(18.0, 600, 22.0, -0.3)
    /** Editor header title. */
    val editorTitle = s(25.0, 700, 30.0, -0.5)
    val countdown = s(60.0, 700, 66.0, -1.5)
}
