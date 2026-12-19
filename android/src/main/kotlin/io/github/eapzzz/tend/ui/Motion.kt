package io.github.eapzzz.tend.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/** Spring settings shared by every moving part; starting values, tuned on the Pixel. */
object Motion {
    /** Sheets and the editor rising: about 300 ms with a slight overshoot. */
    fun <T> sheet(): SpringSpec<T> = spring(dampingRatio = 0.82f, stiffness = 380f)

    /** Selection indicators gliding between items. */
    fun <T> indicator(): SpringSpec<T> = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)

    /** Press squash on buttons and pills. */
    fun <T> press(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 900f)

    const val fadeMs = 150
}
