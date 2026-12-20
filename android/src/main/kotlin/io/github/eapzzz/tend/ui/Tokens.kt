package io.github.eapzzz.tend.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.blend.Blend
import com.materialkolor.palettes.TonalPalette
import tend.core.Palette

/**
 * The live colours of the running scheme under short names, so code outside composition
 * (draw lambdas, notifications) can read them. [TendTheme] keeps them in step with Material You.
 */
object Tok {
    /** The app background, behind the header. */
    var bgTop by mutableStateOf(Color(0xFF111318))
    /** The day sheet and sheets. */
    var sheet by mutableStateOf(Color(0xFF191C20))
    /** Cards on the background. */
    var card by mutableStateOf(Color(0xFF1D2024))
    var divider by mutableStateOf(Color(0xFF43474E))
    /** Chips, tracks and secondary buttons. */
    var control by mutableStateOf(Color(0xFF32353A))
    /** Future pills and the line ahead. */
    var pillIdle by mutableStateOf(Color(0xFF32353A))
    var onAccent by mutableStateOf(Color(0xFF003258))
    var text by mutableStateOf(Color(0xFFE2E2E9))
    var text2 by mutableStateOf(Color(0xFFC3C6CF))
    var text3 by mutableStateOf(Color(0xFF8D9199))
    var danger by mutableStateOf(Color(0xFFFFB4AB))
    var dangerContainer by mutableStateOf(Color(0xFF93000A))
    var accent by mutableStateOf(Color(0xFFA0CAFD))
    var accentContainer by mutableStateOf(Color(0xFF194975))
    var onAccentContainer by mutableStateOf(Color(0xFFD1E4FF))
    var secondaryContainer by mutableStateOf(Color(0xFF3B4858))
    var onSecondaryContainer by mutableStateOf(Color(0xFFD7E3F7))
    var tertiary by mutableStateOf(Color(0xFFD8BDE3))
    var tertiaryContainer by mutableStateOf(Color(0xFF543F5E))
    var onTertiaryContainer by mutableStateOf(Color(0xFFF5D9FF))

    fun follow(c: ColorScheme) {
        bgTop = c.surface; sheet = c.surfaceContainerLow; card = c.surfaceContainer; divider = c.outlineVariant
        control = c.surfaceContainerHighest; pillIdle = c.surfaceContainerHighest
        onAccent = c.onPrimary; text = c.onSurface; text2 = c.onSurfaceVariant; text3 = c.outline
        danger = c.error; dangerContainer = c.errorContainer
        accent = c.primary; accentContainer = c.primaryContainer; onAccentContainer = c.onPrimaryContainer
        secondaryContainer = c.secondaryContainer; onSecondaryContainer = c.onSecondaryContainer
        tertiary = c.tertiary; tertiaryContainer = c.tertiaryContainer; onTertiaryContainer = c.onTertiaryContainer
    }

    /** A task colour, nudged towards the app colour and lifted to the dark theme's pastel tone. */
    fun palette(key: String?): Color = Tones.fill(Color(Palette.argb[Palette.key(key) ?: Palette.DEFAULT]!!), accent)
}

/** Material tones of task colours: pastel fills with dark content, as Material You draws its own. */
object Tones {
    private val cache = HashMap<Long, Color>()

    private fun tone(base: Color, toward: Color?, t: Int): Color {
        val key = (base.toArgb().toLong() shl 32) xor ((toward?.toArgb() ?: 0).toLong() and 0xFFFFFFFF) xor (t.toLong() shl 56)
        return cache.getOrPut(key) {
            val argb = if (toward == null) base.toArgb() else Blend.harmonize(base.toArgb(), toward.toArgb())
            Color(TonalPalette.fromInt(argb).tone(t))
        }
    }

    fun fill(base: Color, toward: Color? = null) = tone(base, toward, 80)

    /** Icons and text on a [fill]. */
    fun on(c: Color) = tone(c, null, 20)

    /** A deep container of the same hue, for headers. */
    fun container(c: Color) = tone(c, null, 30)
    fun onContainer(c: Color) = tone(c, null, 90)
}

/** Icons and text that sit on a task colour. */
val Color.onTone: Color get() = Tones.on(this)

/** The editor header's shade of a task colour. */
fun Color.headerShade(): Color = Tones.container(this)
