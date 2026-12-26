package io.github.eapzzz.tend.ui.mini

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Where a mini-app's sheet comes to rest. */
enum class Rest { PEEK, HALF, FULL }

/**
 * A sheet that lives on the screen instead of over it: no scrim, no focus, everything outside it
 * stays usable. One number, the height of its top edge, follows the finger directly; letting go
 * hands the speed to a spring that ends in one of three places.
 */
@Stable
class MiniSheetState(start: Rest) {
    /** Top edge in pixels from the top of the screen. Read it in layout or drawing, not in composition. */
    var y by mutableFloatStateOf(-1f)
        private set
    /** Where it is, or is going to be when the finger lifts. */
    var rest by mutableStateOf(start)
        private set
    internal var stops: Map<Rest, Float> = emptyMap()
    internal var scope: CoroutineScope? = null
    internal var onRest: () -> Unit = {}
    private var move: Job? = null

    /** Height of the screen it lives on, in pixels. */
    var room by mutableFloatStateOf(0f)
        private set

    fun stop(r: Rest) = stops[r] ?: 0f

    /** 1 at the lowest position, 0 from the middle one up. */
    fun lowered(): Float = (stop(Rest.PEEK) - stop(Rest.HALF)).let { if (it <= 0f) 0f else ((y - stop(Rest.HALF)) / it).coerceIn(0f, 1f) }
    val full get() = stop(Rest.FULL)

    internal fun place(next: Map<Rest, Float>, high: Float) {
        room = high
        if (stops == next) return
        stops = next
        if (move?.isActive != true) y = stop(rest) else go(rest)
    }

    /** Moves with the finger; returns how much of [by] it could use. */
    fun drag(by: Float): Float {
        move?.cancel()
        val before = y
        y = (y + by).coerceIn(full, stop(Rest.PEEK))
        return y - before
    }

    /** The finger pushed it all the way to a stop, so nothing is left to spring. */
    fun landed() { stops.entries.firstOrNull { abs(it.value - y) < 0.5f }?.key?.let { if (it != rest) { rest = it; onRest() } } }

    val between get() = stops.values.none { abs(it - y) < 0.5f }

    /** Lets go at [speed] pixels a second: the stop nearest to where it would have slid. */
    fun release(speed: Float) {
        val aim = y + speed * 0.16f
        go(stops.minBy { abs(it.value - aim) }.key, speed)
    }

    fun go(to: Rest, speed: Float = 0f) {
        if (to != rest) { rest = to; onRest() }
        move?.cancel()
        move = scope?.launch {
            if (reducedMotionFlag) { y = stop(to); return@launch }
            animate(y, stop(to), speed, spring(dampingRatio = 0.82f, stiffness = 420f)) { v, _ -> y = v.coerceAtLeast(full * 0.9f) }
        }
    }

    /** While the owner still holds the back gesture: leans towards where back would take it. */
    fun lean(to: Rest, part: Float) { move?.cancel(); y = stop(rest) + (stop(to) - stop(rest)) * part * 0.35f }
}

/** [peek] is the height of what must stay readable, [half] the share of the screen in the middle position, [top] what stays free above. */
@Composable
fun MiniSheet(state: MiniSheetState, title: String, peek: Dp, half: Float, top: Dp, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val high = constraints.maxHeight.toFloat()
        val stops = with(density) { mapOf(Rest.PEEK to high - peek.toPx(), Rest.HALF to minOf(high * (1 - half), high - peek.toPx() - 60.dp.toPx()), Rest.FULL to top.toPx()) }
        SideEffect { state.scope = scope; state.onRest = { haptics.lowTick() }; state.place(stops, high) }
        val scroll = remember(state) {
            object : NestedScrollConnection {
                // Up: the sheet grows before its list scrolls.
                override fun onPreScroll(available: Offset, source: NestedScrollSource) =
                    if (available.y < 0 && source == NestedScrollSource.UserInput && state.y > state.full) Offset(0f, state.drag(available.y)) else Offset.Zero

                // Down: the sheet follows only once its list is at the top.
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
                    if (available.y > 0 && source == NestedScrollSource.UserInput) Offset(0f, state.drag(available.y)) else Offset.Zero

                override suspend fun onPreFling(available: Velocity): Velocity =
                    if (state.between) { state.release(available.y); available } else { state.landed(); Velocity.Zero }
            }
        }
        Column(
            Modifier.offset { IntOffset(0, (if (state.y < 0) stops.getValue(state.rest) else state.y).roundToInt()) }
                .fillMaxWidth().height(with(density) { (high - stops.getValue(Rest.FULL)).toDp() })
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Tok.sheet)
                .draggable(rememberDraggableState { state.drag(it) }, Orientation.Vertical, onDragStopped = { state.release(it) })
                .nestedScroll(scroll)
                .semantics {
                    paneTitle = title
                    customActions = listOf(
                        CustomAccessibilityAction("Rozwiń panel") { state.go(Rest.FULL); true },
                        CustomAccessibilityAction("Zwiń panel") { state.go(Rest.PEEK); true },
                    )
                },
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(36.dp, 4.dp).clip(CircleShape).background(Tok.text3.copy(alpha = 0.6f)))
            }
            content()
        }
    }
}
