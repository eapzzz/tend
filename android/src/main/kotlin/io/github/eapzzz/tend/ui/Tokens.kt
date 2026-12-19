package io.github.eapzzz.tend.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import tend.core.Palette

/**
 * Tend's design tokens: Structured's dark theme as measured from the owner's recording
 * (docs/design/structured-study.md), corrected for the recording's slight darkening.
 */
object Tok {
    /** Behind the header and the status bar. */
    val bgTop = Color(0xFF000000)
    /** Timeline sheet, editor body, sheets. */
    val sheet = Color(0xFF19181B)
    val card = Color(0xFF252427)
    val divider = Color(0xFF2A292C)
    /** Secondary buttons, chips, tracks. */
    val control = Color(0xFF2F2E31)
    /** Future and running pills, the timeline line. */
    val pillIdle = Color(0xFF343434)
    val onAccent = Color.White
    val text = Color.White
    val text2 = Color.White.copy(alpha = 0.55f)
    val text3 = Color.White.copy(alpha = 0.30f)
    val danger = Color(0xFFF2706B)

    /** The app colour; set from the synced preferences, so reads recompose when it changes. */
    var accent by mutableStateOf(palette(Palette.DEFAULT))

    fun palette(key: String?): Color = Color(Palette.argb[Palette.key(key) ?: Palette.DEFAULT]!!)
}

/** The editor header's shade of a task colour: 15 % darker. */
fun Color.headerShade(): Color = Color(red * 0.85f, green * 0.85f, blue * 0.85f, alpha)
