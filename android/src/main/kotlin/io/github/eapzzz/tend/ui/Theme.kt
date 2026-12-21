package io.github.eapzzz.tend.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import android.content.Context
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.dynamiccolor.MaterialDynamicColors
import com.materialkolor.hct.Hct
import com.materialkolor.scheme.SchemeTonalSpot
import tend.core.Palette

/** An item colour, stored by palette key; names written by 0.2 map through [Palette.key]. */
@Immutable
data class Hue(val name: String, val label: String, val color: Color) {
    val soft get() = color.copy(alpha = 0.22f)
    val onColor get() = color.onTone

    companion object {
        val all get() = Palette.keys.map { Hue(it, Palette.labels.getValue(it), Tok.palette(it)) }
        val neutral get() = Hue("none", "Brak", Tok.text2)

        fun of(name: String?): Hue = Palette.key(name)?.let { k -> Hue(k, Palette.labels.getValue(k), Tok.palette(k)) } ?: neutral

        /** Stable default for things the user never coloured, so lists still look varied. */
        fun auto(seed: String): Hue = Palette.keys[Math.floorMod(seed.hashCode(), Palette.keys.size)].let(::of)
    }
}

/** Priority 1–4 as in Todoist; 4 means "none". Rows never rely on colour alone. */
fun priorityColor(p: Int): Color = when (p) {
    1 -> Tok.palette("red")
    2 -> Tok.palette("orange")
    3 -> Tok.palette("night")
    else -> Tok.text3
}

/** The 0.2 names, kept for screens that still say Ink. */
object Ink {
    val night get() = Tok.bgTop
    val surface1 get() = Tok.sheet
    val surface2 get() = Tok.card
    val surface3 get() = Tok.pillIdle
    val line get() = Tok.divider
    val text get() = Tok.text
    val muted get() = Tok.text2
    val faint get() = Tok.text3
    val marigold get() = Tok.accent
    val danger get() = Tok.danger
}

/** A dark Material scheme grown from one colour (Material 3 Expressive's 2025 colour spec). */
/** The app's colours, also for widgets, which draw without [TendTheme]. */
fun tendScheme(context: Context, wallpaper: Boolean, accentKey: String): ColorScheme =
    if (wallpaper) dynamicDarkColorScheme(context) else schemeFrom(Color(Palette.argb[Palette.key(accentKey) ?: Palette.DEFAULT]!!))

private fun schemeFrom(seed: Color): ColorScheme {
    val s = SchemeTonalSpot(Hct.fromInt(android.graphics.Color.argb(255, (seed.red * 255).toInt(), (seed.green * 255).toInt(), (seed.blue * 255).toInt())), true, 0.0, ColorSpec.SpecVersion.SPEC_2025)
    val m = MaterialDynamicColors()
    fun c(d: com.materialkolor.dynamiccolor.DynamicColor) = Color(d.getArgb(s))
    return darkColorScheme(
        primary = c(m.primary), onPrimary = c(m.onPrimary), primaryContainer = c(m.primaryContainer), onPrimaryContainer = c(m.onPrimaryContainer),
        inversePrimary = c(m.inversePrimary),
        secondary = c(m.secondary), onSecondary = c(m.onSecondary), secondaryContainer = c(m.secondaryContainer), onSecondaryContainer = c(m.onSecondaryContainer),
        tertiary = c(m.tertiary), onTertiary = c(m.onTertiary), tertiaryContainer = c(m.tertiaryContainer), onTertiaryContainer = c(m.onTertiaryContainer),
        background = c(m.background), onBackground = c(m.onBackground), surface = c(m.surface), onSurface = c(m.onSurface),
        surfaceVariant = c(m.surfaceVariant), onSurfaceVariant = c(m.onSurfaceVariant), surfaceTint = c(m.surfaceTint),
        inverseSurface = c(m.inverseSurface), inverseOnSurface = c(m.inverseOnSurface),
        error = c(m.error), onError = c(m.onError), errorContainer = c(m.errorContainer), onErrorContainer = c(m.onErrorContainer),
        outline = c(m.outline), outlineVariant = c(m.outlineVariant), scrim = Color.Black,
        surfaceBright = c(m.surfaceBright), surfaceDim = c(m.surfaceDim),
        surfaceContainerLowest = c(m.surfaceContainerLowest), surfaceContainerLow = c(m.surfaceContainerLow), surfaceContainer = c(m.surfaceContainer),
        surfaceContainerHigh = c(m.surfaceContainerHigh), surfaceContainerHighest = c(m.surfaceContainerHighest),
    )
}

/** Material 3 Expressive's corner scale; cards use large, sheets extra large. */
private val TendShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Material You: the wallpaper's colours by default, or a scheme from the chosen app colour.
 * Always dark (the owner's choice); motion uses Material 3 Expressive springs.
 */
@Composable
fun TendTheme(wallpaper: Boolean, accentKey: String, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val scheme = remember(wallpaper, accentKey) { tendScheme(context, wallpaper, accentKey) }
    // Set during composition so everything below reads the new colours in this very frame.
    Tok.follow(scheme)
    SideEffect { Tok.follow(scheme) }
    MaterialExpressiveTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), shapes = TendShapes, typography = TendTypography, content = content)
}
