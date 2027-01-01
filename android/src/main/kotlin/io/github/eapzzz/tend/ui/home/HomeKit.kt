@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.eapzzz.tend.home.HomeError
import io.github.eapzzz.tend.home.HomeSource
import io.github.eapzzz.tend.home.Line
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tend.core.home.Kind
import tend.core.home.Pick
import tend.core.home.Room
import tend.core.home.Thing
import tend.core.home.glyph
import tend.core.home.shines
import tend.core.home.told

/** The house as the tiles see it in this frame. */
class Hand(val source: HomeSource, val things: Map<String, Thing>, val picks: List<Pick>, val silent: Set<String>, val line: Line, val trouble: String?) {
    private val room = Room.of(things)
    fun thing(p: Pick) = things[p.id] ?: Room.routine(p.id)
    fun name(p: Pick) = p.name ?: (thing(p) ?: Thing(p.id, "")).name
    fun glyph(p: Pick) = p.glyph ?: (things[p.id] ?: Thing(p.id, "")).let { if (it.kind == Kind.MEDIA && remote(p) != null) "tv" else it.glyph }
    fun remote(p: Pick) = p.remote ?: room?.remote(p.id)
    /** A routine that is going on right now. */
    fun runs(p: Pick) = room?.runs(p.id) == true || p.id.startsWith("script.") && things[p.id]?.on == true
    val scenes = picks.filter { isScene(it.id) }
    val devices = picks.filter { !isScene(it.id) }
}

/** Scenes, scripts and routines stand apart from things: they are done, not switched. */
fun isScene(id: String) = Room.isRoutine(id) || Thing(id, "").kind == Kind.RUN

/** The house for a screen; the line stays open for as long as that screen is looked at. */
@Composable
fun hand(): Hand {
    val source = LocalUi.current.data.home
    val things by source.things.collectAsStateWithLifecycle()
    val picks by source.picks.collectAsStateWithLifecycle()
    val silent by source.silent.collectAsStateWithLifecycle()
    val line by source.line.collectAsStateWithLifecycle()
    var trouble by remember { mutableStateOf<String?>(null) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(source) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { source.watch() } }
    LaunchedEffect(source) { source.trouble.collectLatest { trouble = words(it); delay(5_000); trouble = null } }
    return Hand(source, things, picks, silent, line, trouble)
}

/** What went wrong, in words that say what to do. */
fun words(e: HomeError): String = when (e.kind) {
    "address" -> "Pod tym adresem nie odpowiada Home Assistant."
    "open" -> "Bez szyfrowania (http://) łączę się tylko w domowej sieci. Spoza domu potrzebny jest adres https://."
    "unreachable" -> "Nie widzę Home Assistanta. Sprawdź adres i czy telefon jest w tej samej sieci."
    "password" -> "Home Assistant nie przyjął nazwy lub hasła."
    "code" -> "Ten kod nie pasuje. Poczekaj na następny i wpisz go od razu."
    "expired" -> "To trwało za długo. Spróbuj jeszcze raz."
    "locked" -> "Home Assistant wylogował Tend."
    else -> "Nie wyszło. " + (e.told ?: "Home Assistant odmówił, bez podania powodu.")
}

/** One line under the name of the house: first what is wrong, then what is going on. */
@Composable
fun Told(h: Hand, modifier: Modifier = Modifier) {
    val (text, color) = when {
        h.line == Line.LOCKED -> "Home Assistant wylogował Tend" to Tok.danger
        h.line == Line.AWAY -> "Bez połączenia, próbuję dalej" to Tok.danger
        h.trouble != null -> h.trouble to Tok.danger
        h.line == Line.REACHING && h.things.isEmpty() -> "Łączę z domem…" to Tok.text2
        else -> told(h.picks.mapNotNull(h::thing)).ifEmpty { "Wszystko pod ręką" } to Tok.text2
    }
    AnimatedContent(text to color, modifier, transitionSpec = { fadeIn(tween(200, 80)) togetherWith fadeOut(tween(100)) }, label = "told") { (t, c) -> Text(t, style = Ty.meta, color = c, maxLines = if (c == Tok.danger) 3 else 1, overflow = TextOverflow.Ellipsis) }
}

/** The light's own colour, or the colour of what the thing does. */
fun Thing.colour(): Color = when (kind) {
    Kind.LIGHT -> rgb?.let { Tones.fill(Color(0xFF000000 or it.toLong())) } ?: Tok.palette("yellow")
    Kind.COVER -> Tok.palette("deepblue")
    Kind.CLIMATE -> Tok.palette("orange")
    Kind.MEDIA -> Tok.palette("night")
    Kind.SWITCH -> Tok.palette(if (shines) "yellow" else "leaf")
    else -> Tok.accent
}

/** How far it is from off (0) to all the way (1). */
val Thing.level: Float get() = when {
    !here -> 0f
    dims -> brightness / 100f
    places -> position / 100f
    kind == Kind.SENSOR || kind == Kind.RUN -> 0f
    else -> if (on) 1f else 0f
}

/** What a tile's fill is painted with: deep enough for light words on it, warmer than a plain container. */
fun glow(c: Color) = lerp(lerp(Tones.container(c), c, 0.12f), Tok.card, 0.24f)

/** A thing's symbol: round and quiet when off, in bloom when on. */
@Composable
fun Bloom(glyph: String, on: Boolean, color: Color, size: Dp, modifier: Modifier = Modifier, shape: RoundedPolygon = MaterialShapes.Sunny) {
    val bloom by animateFloatAsState(if (on) 1f else 0f, if (reducedMotionFlag) snap() else Motion.slowSpatial(), label = "bloom")
    val warm by animateFloatAsState(if (on) 1f else 0f, Motion.slowEffect(), label = "warm")
    val tint by animateColorAsState(color, Motion.slowEffect(), label = "tint")
    val morph = remember(shape) { Morph(MaterialShapes.Circle, shape) }
    val idle = Tok.control
    val ink = lerp(Tok.text2, Tones.on(tint), warm)
    Box(
        modifier.size(size).drawBehind {
            val path = morph.toPath(bloom.coerceIn(0f, 1f)); path.transform(Matrix().apply { scale(this@drawBehind.size.width, this@drawBehind.size.height) })
            val s = 1f + 0.06f * bloom
            withTurn(60f * bloom, s) { drawPath(path, lerp(idle, tint, warm)) }
        },
        contentAlignment = Alignment.Center,
    ) { Glyph(glyph, size = size * 0.52f, tint = ink, fill = warm) }
}

private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.withTurn(degrees: Float, scale: Float, crossinline draw: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    drawContext.canvas.save()
    drawContext.transform.rotate(degrees, center); drawContext.transform.scale(scale, scale, center)
    draw()
    drawContext.canvas.restore()
}

/**
 * Material's thick slider: the part that is set, a bar for the finger, the part that is left.
 * It follows the finger at once and tells the house only when the finger lifts. With a [track] the
 * whole width is painted with that instead, for a choice along a scale.
 */
@Composable
fun FatSlider(value: Float, label: String, said: String, color: Color, modifier: Modifier = Modifier, height: Dp = 64.dp, glyph: String? = null, track: Brush? = null, onMove: (Float?) -> Unit = {}, onSet: (Float) -> Unit) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf<Float?>(null) }
    val at = remember { Animatable(value) }
    LaunchedEffect(value) { if (held == null) at.animateTo(value, if (reducedMotionFlag) snap() else Motion.spatial()) }
    val grip by animateFloatAsState(if (held != null) 1f else 0f, Motion.fastSpatial(), label = "grip")
    val tint by animateColorAsState(color, Motion.slowEffect(), label = "tint")
    val set by rememberUpdatedState(onSet)
    val move by rememberUpdatedState(onMove)
    val idle = Tok.control
    fun to(x: Float, width: Int) { val v = (x / width).coerceIn(0f, 1f); if ((v * 20).roundToInt() != ((held ?: at.value) * 20).roundToInt()) haptics.tick(); held = v; move(v) }
    Box(
        modifier.fillMaxWidth().height(height)
            .semantics {
                contentDescription = label; stateDescription = said; progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
                setProgress { set(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // A finger that goes up or down is scrolling; only a tap or a sideways move sets anything.
                    val first = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                    if (first == null) {
                        val up = currentEvent.changes.firstOrNull { it.id == down.id }
                        if (up == null || up.pressed || up.isConsumed) return@awaitEachGesture
                        to(down.position.x, size.width)
                    } else { to(first.position.x, size.width); horizontalDrag(first.id) { it.consume(); to(it.position.x, size.width) } }
                    held?.let { v -> set(v); scope.launch { at.snapTo(v); held = null; move(null) } }
                }
            }
            .drawBehind {
                val v = (held ?: at.value).coerceIn(0f, 1f)
                val bar = 4.dp.toPx() - 1.dp.toPx() * grip; val gap = 6.dp.toPx(); val edge = bar / 2 + 2.dp.toPx()
                val x = edge + (size.width - 2 * edge) * v
                val outer = CornerRadius(minOf(size.height / 2, 24.dp.toPx())); val inner = CornerRadius(5.dp.toPx())
                fun piece(from: Float, to: Float, left: Boolean, right: Boolean, fill: Brush) {
                    if (to - from < 1f) return
                    drawPath(Path().apply { addRoundRect(RoundRect(Rect(from, 0f, to, size.height), if (left) outer else inner, if (right) outer else inner, if (right) outer else inner, if (left) outer else inner)) }, fill)
                }
                piece(0f, x - bar / 2 - gap, true, false, track ?: SolidColor(tint))
                piece(x + bar / 2 + gap, size.width, false, true, track ?: SolidColor(idle))
                val tall = size.height * (0.78f + 0.22f * grip)
                drawRoundRect(if (track != null) Color.White else tint, Offset(x - bar / 2, (size.height - tall) / 2), Size(bar, tall), CornerRadius(bar / 2))
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (glyph != null) {
            // The symbol stands on whichever part is under it.
            val over = (held ?: at.value) > 0.16f
            val ink by animateColorAsState(if (over) Tones.on(tint) else Tok.text2, Motion.effect(), label = "ink")
            Glyph(glyph, Modifier.padding(start = 16.dp), size = minOf(height * 0.42f, 28.dp), tint = ink)
        }
    }
}
