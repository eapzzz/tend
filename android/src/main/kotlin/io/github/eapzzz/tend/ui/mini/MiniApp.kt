package io.github.eapzzz.tend.ui.mini

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.ui.Grow
import io.github.eapzzz.tend.ui.Growth
import io.github.eapzzz.tend.ui.Pitch
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.cash.CashApp
import io.github.eapzzz.tend.ui.grownIcon
import io.github.eapzzz.tend.ui.home.HomeApp
import io.github.eapzzz.tend.ui.school.SchoolApp
import io.github.eapzzz.tend.ui.wake.WakeApp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.first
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
    /** What Moduły says about it. */
    val pitch: Pitch,
    val screen: @Composable (MiniNav) -> Unit,
) {
    val hue: Color get() = Tones.fill(base, Tok.accent)
}

/** Every mini-app, in the order of their tiles. */
object MiniApps {
    val all: List<MiniApp> = listOf(WakeApp, SchoolApp, HomeApp, CashApp)
    fun of(id: String) = all.firstOrNull { it.id == id }
}

/** A mini-app's line to the shell around it. */
@Stable
class MiniNav internal constructor(path: String?) {
    /** What a link asked to see inside, e.g. a machine's id; the screen shows it and clears it. */
    var path by mutableStateOf(path)
    /** The screen is as good as in its place: what is ready may come in now, without costing the movement a frame. */
    var arriving by mutableStateOf(false)
        internal set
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
fun MiniHost(app: MiniApp, path: String?, onCover: (Boolean) -> Unit, onClosed: () -> Unit) {
    val growth = remember { Growth("mini:${app.id}") }
    val scope = rememberCoroutineScope()
    val nav = remember { MiniNav(path) }
    LaunchedEffect(path) { if (path != null) nav.path = path }
    LaunchedEffect(Unit) { snapshotFlow { growth.progress }.first { it > 0.94f }; nav.arriving = true }
    LaunchedEffect(Unit) { growth.grow(); nav.settled = true; onCover(true) }
    suspend fun loosen() {
        if (nav.leaving) return
        nav.leaving = true
        withTimeoutOrNull(160) { nav.freeze() }
        onCover(false); growth.loosen()
    }
    fun close() { scope.launch { loosen(); growth.shrink(); growth.gone(); onClosed() } }
    nav.onClose = ::close
    PredictiveBackHandler { held ->
        try {
            held.collect { scope.launch { loosen() }; growth.lean(it.progress) }
            close()
        } catch (e: CancellationException) {
            scope.launch { growth.grow(); nav.leaving = false; onCover(true) }
            throw e
        }
    }
    // Nothing below may be touched through it.
    Grow(growth, Modifier.clickable(interactionSource = null, indication = null) {}) { app.screen(nav) }
}

/** The way back to Tend, the same in every mini-app: a round button in the top left corner. */
@Composable
fun MiniHome(nav: MiniNav, modifier: Modifier = Modifier) = Box(modifier.grownIcon()) { RoundButton("arrow_back", size = 52.dp, label = "Wróć do Tend") { nav.close() } }
