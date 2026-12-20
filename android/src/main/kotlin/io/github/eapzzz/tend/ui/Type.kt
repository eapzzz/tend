package io.github.eapzzz.tend.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.eapzzz.tend.R

/**
 * Google Sans Flex in three cuts: rounded for titles and numbers, wide for labels and the dock,
 * plain for reading. Every weight is a real instance of the variable font, never synthesized.
 */
@OptIn(ExperimentalTextApi::class)
private fun cut(width: Float, round: Float, opsz: Float, grade: Int = 0) = FontFamily(
    (100..1000 step 100).map { w ->
        Font(
            R.font.sans_flex, FontWeight(w),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(w), FontVariation.width(width), FontVariation.grade(grade),
                FontVariation.Setting("ROND", round), FontVariation.Setting("opsz", opsz),
            ),
        )
    },
)

val Rounded = cut(width = 100f, round = 100f, opsz = 32f)
val Wide = cut(width = 112f, round = 60f, opsz = 16f)
val Plain = cut(width = 100f, round = 0f, opsz = 16f, grade = 20)

private fun s(family: FontFamily, size: Double, weight: Int, line: Double = size * 1.25, tracking: Double = 0.0) = TextStyle(
    fontFamily = family, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = tracking.sp, fontFeatureSettings = "tnum",
)

/** Tend's text styles; names describe where they are used. */
object Ty {
    /** "20 grudnia" over the week strip. */
    val headerDate = s(Rounded, 40.0, 900, 44.0, -0.8)
    /** Screen titles. */
    val largeTitle = s(Rounded, 36.0, 900, 42.0, -0.6)
    val navTitle = s(Rounded, 22.0, 800, 28.0, -0.2)
    val weekday = s(Wide, 12.0, 700, 16.0, 0.2)
    val dayNumber = s(Rounded, 18.0, 800, 22.0)
    /** Task titles on the timeline and in lists. */
    val taskTitle = s(Rounded, 18.0, 750, 23.0, -0.1)
    /** "20:05–20:50 · 45 min", hints. */
    val meta = s(Plain, 14.0, 500, 18.0, 0.1)
    val hour = s(Wide, 11.0, 700, 14.0, 0.2)
    /** Rows in cards. */
    val row = s(Plain, 16.0, 500, 22.0, 0.1)
    val rowStrong = s(Rounded, 16.5, 750, 22.0)
    /** Section labels in the app colour, as Material settings do. */
    val section = s(Wide, 14.0, 800, 20.0, 0.2)
    val footnote = s(Plain, 13.0, 500, 17.0, 0.1)
    val chip = s(Wide, 14.0, 750, 18.0, 0.1)
    /** The dock's label. */
    val tab = s(Wide, 15.0, 900, 18.0, 0.1)
    val button = s(Wide, 16.0, 850, 20.0, 0.1)
    /** The editor's title. */
    val editorTitle = s(Rounded, 30.0, 900, 34.0, -0.5)
    val countdown = s(Rounded, 76.0, 1000, 80.0, -2.0)
    /** Big numbers on cards. */
    val number = s(Rounded, 34.0, 950, 38.0, -0.8)
}

val TendTypography = Typography(
    displayLarge = s(Rounded, 57.0, 900, 64.0, -0.25),
    displayMedium = s(Rounded, 45.0, 900, 52.0),
    displaySmall = s(Rounded, 36.0, 900, 44.0),
    headlineLarge = s(Rounded, 32.0, 850, 40.0),
    headlineMedium = s(Rounded, 28.0, 850, 36.0),
    headlineSmall = s(Rounded, 24.0, 800, 32.0),
    titleLarge = s(Rounded, 22.0, 800, 28.0),
    titleMedium = s(Rounded, 16.0, 750, 24.0, 0.15),
    titleSmall = s(Rounded, 14.0, 750, 20.0, 0.1),
    bodyLarge = s(Plain, 16.0, 500, 24.0, 0.3),
    bodyMedium = s(Plain, 14.0, 500, 20.0, 0.2),
    bodySmall = s(Plain, 12.0, 500, 16.0, 0.3),
    labelLarge = s(Wide, 14.0, 800, 20.0, 0.1),
    labelMedium = s(Wide, 12.0, 800, 16.0, 0.4),
    labelSmall = s(Wide, 11.0, 800, 16.0, 0.4),
)
