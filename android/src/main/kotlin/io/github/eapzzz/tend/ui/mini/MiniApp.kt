package io.github.eapzzz.tend.ui.mini

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.cash.CashApp
import io.github.eapzzz.tend.ui.growFrom
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What Tend needs to know about a tool that lives inside it; everything else is the tool's own
 * business. See docs/engineering/mini-apps.md for how to add one.
 */
class MiniApp(
    /** Stable: part of deep links, shortcuts and tasks. */
    val id: String,
    val title: String,
    val glyph: String,
    private val base: Color,
    val shape: RoundedPolygon,
    /** Lowercase without Polish marks; any of them finds it in Szukaj w Tend. */
    val words: List<String>,
    /** The tile's second line. Only from what is already stored: no sensors, no network, no database. */
    val line: (Tend) -> String,
    /** Name of its launcher shortcut, if it has one. */
    val shortcut: String? = null,
    val screen: @Composable (MiniNav) -> Unit,
) {
    val hue: Color get() = Tones.fill(base, Tok.accent)
}

/** Every mini-app, in the order of their tiles. */
object MiniApps {
    val all: List<MiniApp> = listOf(CashApp)
    fun of(id: String) = all.firstOrNull { it.id == id }
}

/** A mini-app's line to the shell around it. */
@Stable
class MiniNav internal constructor(path: String?) {
    /** What a link asked to see inside, e.g. a machine's id; the screen shows it and clears it. */
    var path by mutableStateOf(path)
    /** The opening animation is over: the time to start anything heavy. */
    var settled by mutableStateOf(false)
        internal set
    /** Shrinking back into the tile, or held by the back gesture. */
    var leaving by mutableStateOf(false)
        internal set
    /** Runs before the screen starts to shrink: the moment to swap a live surface, which cannot follow, for a picture. */
    var freeze: suspend () -> Unit = {}
    internal var onClose: () -> Unit = {}
    fun close() = onClose()
}

/**
 * The frame every mini-app runs in: grows out of its tile, owns the whole screen, shrinks back.
 * Back inside a mini-app is its own ([androidx.activity.compose.BackHandler] in its screen wins);
 * when it has no level left, back follows the finger home to Tend. [onCover] tells when it hides
 * everything below, so the shell can stop drawing that.
 */
@Composable
fun MiniHost(app: MiniApp, path: String?, origin: () -> Rect?, onCover: (Boolean) -> Unit, onClosed: () -> Unit) {
    val open = remember { Animatable(if (reducedMotionFlag) 1f else 0f) }
    val scope = rememberCoroutineScope()
    val nav = remember { MiniNav(path) }
    LaunchedEffect(path) { if (path != null) nav.path = path }
    LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 300f)); nav.settled = true; onCover(true) }
    // Set while the screen is transformed; at rest it is drawn plainly, straight to the display.
    var loose by remember { mutableStateOf(false) }
    suspend fun loosen() {
        if (nav.leaving) return
        nav.leaving = true
        withTimeoutOrNull(160) { nav.freeze() }
        onCover(false); loose = true
    }
    fun close() {
        scope.launch {
            loosen()
            if (!reducedMotionFlag) open.animateTo(0f, spring(dampingRatio = 1f, stiffness = 420f))
            onClosed()
        }
    }
    nav.onClose = ::close
    PredictiveBackHandler { held ->
        try {
            held.collect { scope.launch { loosen() }; if (!reducedMotionFlag) open.snapTo(1f - 0.16f * it.progress) }
            close()
        } catch (e: CancellationException) {
            scope.launch { open.animateTo(1f, Motion.spatial()); loose = false; nav.leaving = false; onCover(true) }
            throw e
        }
    }
    val still = nav.settled && !loose
    Box(
        Modifier.fillMaxSize().then(if (still) Modifier else Modifier.growFrom(origin, { open.value }, app.hue, endCorner = if (nav.leaving) 32.dp else 0.dp)).background(Tok.bgTop)
            // Nothing below may be touched through it.
            .clickable(interactionSource = null, indication = null) {},
    ) { app.screen(nav) }
}

/**
 * The way back to Tend, the same in every mini-app: a floating pill in the top left corner. It
 * says where it leads for a moment, then folds into a round button out of the way.
 */
@Composable
fun MiniHome(nav: MiniNav, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    var named by remember { mutableStateOf(true) }
    LaunchedEffect(nav.settled) { if (nav.settled) { delay(2_200); named = false } }
    Row(
        modifier.height(52.dp).widthIn(min = 52.dp).clip(CircleShape).background(Tok.control)
            .clickable { haptics.tick(); nav.close() }.semantics { contentDescription = "Wróć do Tend" }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph("arrow_back", size = 24.dp, tint = Tok.text)
        AnimatedVisibility(named, enter = expandHorizontally(Motion.spatial()) + fadeIn(), exit = shrinkHorizontally(Motion.spatial()) + fadeOut()) {
            Text("Tend", style = Ty.chip, color = Tok.text, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 8.dp, end = 4.dp))
        }
    }
}
