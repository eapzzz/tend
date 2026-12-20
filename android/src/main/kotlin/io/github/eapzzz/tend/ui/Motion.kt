package io.github.eapzzz.tend.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * Material 3 Expressive motion: spatial springs bounce a little, effect springs (colour,
 * opacity) never do. Values are the expressive scheme's fast / default / slow tokens.
 */
object Motion {
    fun <T> fastSpatial(): SpringSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)
    fun <T> spatial(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> slowSpatial(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)
    fun <T> fastEffect(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 3800f)
    fun <T> effect(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 1600f)
    fun <T> slowEffect(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 800f)

    /** Sheets and the editor rising. */
    fun <T> sheet(): SpringSpec<T> = spatial()

    /** Selection indicators gliding between items; a touch bouncier. */
    fun <T> indicator(): SpringSpec<T> = spring(dampingRatio = 0.65f, stiffness = 500f)

    /** Press squash on buttons and pills. */
    fun <T> press(): SpringSpec<T> = fastSpatial()

    const val fadeMs = 150
}
