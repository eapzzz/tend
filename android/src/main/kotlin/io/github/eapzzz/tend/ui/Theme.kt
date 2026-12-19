package io.github.eapzzz.tend.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.eapzzz.tend.R
import tend.core.Palette

/**
 * The old palette names, now pointing at Structured's dark tokens ([Tok]).
 * Bridge for screens not rebuilt yet; removed in stage 2.
 */
object Ink {
    val night get() = Tok.sheet
    val surface1 get() = Tok.card
    val surface2 get() = Tok.control
    val surface3 get() = Tok.pillIdle
    val line get() = Tok.divider
    val text get() = Tok.text
    val muted get() = Tok.text2
    val faint get() = Tok.text3
    val marigold get() = Tok.accent
    val onMarigold get() = Tok.onAccent
    val danger get() = Tok.danger
}

/** An item colour, stored by palette key; names written by 0.2 map through [Palette.key]. */
@Immutable
data class Hue(val name: String, val label: String, val color: Color) {
    /** Soft tile behind a glyph or emoji. */
    val soft get() = color.copy(alpha = 0.22f)
    val onColor get() = Tok.onAccent

    companion object {
        val all = Palette.keys.map { Hue(it, Palette.labels.getValue(it), Tok.palette(it)) }
        private val byName = all.associateBy { it.name }
        val neutral = Hue("none", "Brak", Tok.text2)

        fun of(name: String?): Hue = Palette.key(name)?.let(byName::get) ?: neutral

        /** Stable default for things the user never coloured, so lists still look varied. */
        fun auto(seed: String): Hue = all[Math.floorMod(seed.hashCode(), all.size)]
    }
}

/** Priority 1–4 as in Todoist; 4 means "none". Rows never rely on colour alone. */
fun priorityColor(p: Int): Color = when (p) {
    1 -> Tok.palette("red")
    2 -> Tok.palette("orange")
    3 -> Tok.palette("night")
    else -> Tok.text3
}

private fun inter(weight: Int) = Font(R.font.inter, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Inter everywhere, as Structured uses one sans; times use tabular figures. */
val Inter = FontFamily(inter(400), inter(500), inter(600), inter(700), inter(800))

private fun style(size: Int, weight: Int, line: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Inter, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp,
    letterSpacing = tracking.sp, fontFeatureSettings = "tnum",
)

private val TendType = Typography(
    displayLarge = style(48, 700, 52, -1.2),
    displayMedium = style(40, 700, 44, -1.0),
    displaySmall = style(34, 700, 38, -0.6),
    headlineLarge = style(30, 700, 36, -0.5), // header date
    headlineMedium = style(26, 700, 32, -0.4),
    headlineSmall = style(22, 700, 28, -0.3),
    titleLarge = style(22, 700, 28, -0.3), // section titles
    titleMedium = style(17, 600, 22, -0.2), // task title
    titleSmall = style(15, 600, 20, -0.1),
    bodyLarge = style(16, 400, 22), // settings rows
    bodyMedium = style(14, 400, 20), // gap hint
    bodySmall = style(13, 400, 18), // time range
    labelLarge = style(15, 600, 20),
    labelMedium = style(13, 500, 16),
    labelSmall = style(11, 500, 14), // hour labels, tab labels
)

private val TendColors = darkColorScheme(
    primary = Tok.accent,
    onPrimary = Tok.onAccent,
    primaryContainer = Tok.control,
    onPrimaryContainer = Tok.text,
    secondary = Tok.accent,
    onSecondary = Tok.onAccent,
    secondaryContainer = Tok.control,
    onSecondaryContainer = Tok.text,
    tertiary = Tok.palette("leaf"),
    onTertiary = Tok.onAccent,
    background = Tok.sheet,
    onBackground = Tok.text,
    surface = Tok.sheet,
    onSurface = Tok.text,
    surfaceVariant = Tok.control,
    onSurfaceVariant = Tok.text2,
    surfaceContainerLowest = Tok.bgTop,
    surfaceContainerLow = Tok.sheet,
    surfaceContainer = Tok.card,
    surfaceContainerHigh = Tok.card,
    surfaceContainerHighest = Tok.control,
    inverseSurface = Tok.text,
    inverseOnSurface = Tok.sheet,
    inversePrimary = Tok.accent,
    outline = Tok.text3,
    outlineVariant = Tok.divider,
    error = Tok.danger,
    onError = Tok.onAccent,
    scrim = Color(0xCC000000),
)

/** Corners follow hierarchy: sheets 28, cards 22, rows tighter, chips are pills. */
private val TendShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TendTheme(content: @Composable () -> Unit) {
    // The accent is read here so material components follow the app colour live.
    val colors = TendColors.copy(primary = Tok.accent, secondary = Tok.accent, inversePrimary = Tok.accent)
    MaterialTheme(colorScheme = colors, typography = TendType, shapes = TendShapes, content = content)
}
