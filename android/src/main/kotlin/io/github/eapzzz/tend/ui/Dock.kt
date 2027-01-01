package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/** One place in a [Dock]; [mark] puts a dot on it for something unread, [hold] is what [holds] to it does when held. */
class DockPlace(val label: String, val glyph: String, val mark: Boolean = false, val holds: String? = null, val hold: (() -> Unit)? = null)

/**
 * The dock: a floating toolbar in the primary container colour. The open place is a pill in the
 * primary colour with a filled icon and its name, which slides out with a little bounce. Tend's own
 * tabs and mini-apps with more than one screen use the same one.
 */
@Composable
fun Dock(places: List<DockPlace>, selected: Int, onSelect: (Int) -> Unit) {
    val haptics = rememberHaptics()
    Row(
        Modifier.height(68.dp).clip(CircleShape).background(Tok.accentContainer).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        places.forEachIndexed { i, t ->
            val active = i == selected
            val bg by animateColorAsState(if (active) Tok.accent else Tok.accent.copy(alpha = 0f), Motion.effect(), label = "pill")
            val tint by animateColorAsState(if (active) Tok.onAccent else Tok.onAccentContainer, Motion.effect(), label = "tint")
            val fill by animateFloatAsState(if (active) 1f else 0f, Motion.effect(), label = "fill")
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val squash by animateFloatAsState(if (pressed) 0.9f else 1f, Motion.fastSpatial(), label = "squash")
            val dot by animateFloatAsState(if (t.mark) 1f else 0f, Motion.fastSpatial(), label = "dot")
            Row(
                Modifier.fillMaxHeight().graphicsLayer { scaleX = squash; scaleY = squash }.clip(CircleShape).background(bg)
                    .combinedClickable(source, ripple(color = Tok.onAccentContainer), onClickLabel = t.label, onLongClickLabel = t.holds, onLongClick = t.hold?.let { act -> { haptics.long(); act() } }, hapticFeedbackEnabled = false) { if (!active) haptics.tick(); onSelect(i) }
                    .semantics { this.selected = active; if (t.mark) stateDescription = "nieprzeczytane" }
                    .padding(horizontal = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    Glyph(t.glyph, size = 26.dp, tint = tint, fill = fill, weight = if (active) 600 else 500, contentDescription = if (active) null else t.label)
                    Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp).size(10.dp).graphicsLayer { scaleX = dot; scaleY = dot }.clip(CircleShape).background(Tok.danger))
                }
                AnimatedVisibility(
                    active,
                    enter = expandHorizontally(Motion.indicator(), expandFrom = Alignment.Start) + fadeIn(tween(160, 60)) + slideInHorizontally(Motion.indicator()) { -it / 3 },
                    exit = shrinkHorizontally(Motion.spatial(), shrinkTowards = Alignment.Start) + fadeOut(tween(90)),
                ) {
                    Text(t.label, style = Ty.tab, color = tint, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 8.dp, end = 4.dp))
                }
            }
        }
    }
}
