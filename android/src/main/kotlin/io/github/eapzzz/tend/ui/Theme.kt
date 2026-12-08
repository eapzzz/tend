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

/**
 * Tend's palette (docs/product/design/direction.md): a quiet plum-ink night where the colour comes
 * from the user's own things (each project, rhythm, wish, game has a hue and a symbol) and one warm
 * marigold for "add" and "now".
 */
object Ink {
    val night = Color(0xFF1A1625)
    val surface1 = Color(0xFF221D30)
    val surface2 = Color(0xFF2B2540)
    val surface3 = Color(0xFF352E4C)
    val line = Color(0xFF40385A)
    val text = Color(0xFFF4EFFB)
    val muted = Color(0xFFA9A0BF)
    val faint = Color(0xFF6F6787)
    val marigold = Color(0xFFFFC55C)
    val onMarigold = Color(0xFF2A1B00)
    val danger = Color(0xFFFF8A7A)
}

/** Item hues, stored by name so the palette can be tuned without migrating data. */
@Immutable
data class Hue(val name: String, val label: String, val color: Color) {
    /** Soft tile behind an emoji. */
    val soft get() = color.copy(alpha = 0.18f)
    val onColor get() = Ink.night

    companion object {
        val all = listOf(
            Hue("coral", "Koral", Color(0xFFFF8A7A)),
            Hue("peach", "Brzoskwinia", Color(0xFFFFB27D)),
            Hue("marigold", "Nagietek", Color(0xFFFFD36E)),
            Hue("lime", "Limonka", Color(0xFFC6E37C)),
            Hue("mint", "Mięta", Color(0xFF7EDDB4)),
            Hue("teal", "Morski", Color(0xFF6FD3D8)),
            Hue("sky", "Niebo", Color(0xFF8DC1FF)),
            Hue("periwinkle", "Barwinek", Color(0xFFA9A8FF)),
            Hue("lilac", "Bez", Color(0xFFCDA3FF)),
            Hue("rose", "Róż", Color(0xFFFF97C1)),
            Hue("sand", "Piasek", Color(0xFFD9C3A5)),
            Hue("slate", "Łupek", Color(0xFFA6B0C3)),
        )
        private val byName = all.associateBy { it.name }
        val neutral = Hue("none", "Brak", Ink.muted)

        fun of(name: String?): Hue = name?.let(byName::get) ?: neutral

        /** Stable default for things the user never coloured, so lists still look varied. */
        fun auto(seed: String): Hue = all[Math.floorMod(seed.hashCode(), all.size)]
    }
}

/** Priority 1–4 as in Todoist; 4 means "none". Rows never rely on colour alone. */
fun priorityColor(p: Int): Color = when (p) {
    1 -> Color(0xFFFF7A6B)
    2 -> Color(0xFFFFB45C)
    3 -> Color(0xFF8DC1FF)
    else -> Ink.faint
}

private fun bricolage(weight: Int, width: Float = 100f, opsz: Float = 24f) = Font(
    R.font.bricolage,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width), FontVariation.Setting("opsz", opsz)),
)

private fun figtree(weight: Int) = Font(R.font.figtree, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

/** Display face: characterful grotesque for headings and big numbers. */
val Display = FontFamily(bricolage(500), bricolage(600), bricolage(700), bricolage(800, width = 92f, opsz = 72f))
private val DisplayTight = FontFamily(bricolage(700, width = 88f, opsz = 72f))

/** Reading face for everything else. */
val Body = FontFamily(figtree(400), figtree(500), figtree(600), figtree(700))

private val TendType = Typography(
    displayLarge = TextStyle(fontFamily = DisplayTight, fontWeight = FontWeight(700), fontSize = 52.sp, lineHeight = 52.sp, letterSpacing = (-1.5).sp),
    displayMedium = TextStyle(fontFamily = DisplayTight, fontWeight = FontWeight(700), fontSize = 40.sp, lineHeight = 42.sp, letterSpacing = (-1).sp),
    displaySmall = TextStyle(fontFamily = DisplayTight, fontWeight = FontWeight(700), fontSize = 32.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp),
    headlineLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight(700), fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontFamily = Display, fontWeight = FontWeight(600), fontSize = 24.sp, lineHeight = 28.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = Display, fontWeight = FontWeight(600), fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = Display, fontWeight = FontWeight(600), fontSize = 20.sp, lineHeight = 24.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight(600), fontSize = 16.sp, lineHeight = 21.sp),
    titleSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight(600), fontSize = 14.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight(500), fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight(400), fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Body, fontWeight = FontWeight(400), fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(fontFamily = Body, fontWeight = FontWeight(600), fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = Body, fontWeight = FontWeight(600), fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Body, fontWeight = FontWeight(600), fontSize = 11.sp, lineHeight = 14.sp),
)

private val TendColors = darkColorScheme(
    primary = Ink.marigold,
    onPrimary = Ink.onMarigold,
    primaryContainer = Color(0xFF4A3A1C),
    onPrimaryContainer = Color(0xFFFFE2AE),
    secondary = Color(0xFFCDA3FF),
    onSecondary = Ink.night,
    secondaryContainer = Ink.surface3,
    onSecondaryContainer = Ink.text,
    tertiary = Color(0xFF7EDDB4),
    onTertiary = Ink.night,
    background = Ink.night,
    onBackground = Ink.text,
    surface = Ink.night,
    onSurface = Ink.text,
    surfaceVariant = Ink.surface2,
    onSurfaceVariant = Ink.muted,
    surfaceContainerLowest = Color(0xFF15111E),
    surfaceContainerLow = Ink.surface1,
    surfaceContainer = Ink.surface1,
    surfaceContainerHigh = Ink.surface2,
    surfaceContainerHighest = Ink.surface3,
    inverseSurface = Ink.text,
    inverseOnSurface = Ink.night,
    inversePrimary = Color(0xFF7A5A12),
    outline = Ink.faint,
    outlineVariant = Ink.line,
    error = Ink.danger,
    onError = Ink.night,
    scrim = Color(0xFF0B0812),
)

/** Corners follow hierarchy: sheets are softest, rows tighter, chips are pills. */
private val TendShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun TendTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = TendColors, typography = TendType, shapes = TendShapes, content = content)
