@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package io.github.eapzzz.tend.ui.school

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.graphics.shapes.RoundedPolygon
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Hue
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.grownTitle
import io.github.eapzzz.tend.ui.mini.MiniHome
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.onTone
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay
import tend.core.foldPl
import tend.core.school.Marks

/** How a subject looks everywhere: its own symbol and colour, so a list reads before its words do. */
class SubjectLook(val glyph: String, hue: String, val shape: RoundedPolygon) {
    private val key = hue
    val color: Color get() = Hue.of(key).color
    val container: Color get() = Tones.container(color)
    val ink: Color get() = Tones.onContainer(color)
}

object Looks {
    // The first hit wins, so "wychowanie fizyczne" is asked before "fizy".
    private val known = listOf(
        listOf("wychowanie fiz", "wf", "w-f") to SubjectLook("sports_gymnastics", "leaf", MaterialShapes.Sunny),
        listOf("matem") to SubjectLook("calculate", "deepblue", MaterialShapes.Cookie4Sided),
        listOf("polski") to SubjectLook("menu_book", "red", MaterialShapes.Cookie9Sided),
        listOf("angiel", "niemiec", "hiszpan", "francus", "wlosk", "rosyj", "lacin", "jezyk") to SubjectLook("translate", "orange", MaterialShapes.Pill),
        listOf("fizy") to SubjectLook("bolt", "night", MaterialShapes.Gem),
        listOf("chemi") to SubjectLook("science", "forest", MaterialShapes.Cookie6Sided),
        listOf("biolog", "przyrod") to SubjectLook("biotech", "leaf", MaterialShapes.Clover4Leaf),
        listOf("histor", "wiedza o spol", "wos") to SubjectLook("history_edu", "yellow", MaterialShapes.Cookie12Sided),
        listOf("geogr") to SubjectLook("public", "forest", MaterialShapes.Circle),
        listOf("informat", "programow", "kompute", "sieci", "baz dan", "stron", "systemy") to SubjectLook("computer", "night", MaterialShapes.Square),
        listOf("relig", "etyk") to SubjectLook("groups", "coral", MaterialShapes.Arch),
        listOf("plasty") to SubjectLook("palette", "coral", MaterialShapes.Flower),
        listOf("muzy") to SubjectLook("music_note", "coral", MaterialShapes.Cookie7Sided),
        listOf("bezpiecz") to SubjectLook("health_and_safety", "red", MaterialShapes.Pentagon),
        listOf("wychowawcz") to SubjectLook("groups", "yellow", MaterialShapes.Ghostish),
        listOf("biznes", "przedsieb", "ekonom") to SubjectLook("savings", "yellow", MaterialShapes.Cookie7Sided),
    )
    private val cache = HashMap<String, SubjectLook>()

    fun of(name: String): SubjectLook = cache.getOrPut(name) {
        val n = name.trim().foldPl()
        known.firstOrNull { (words, _) -> words.any { if (it.length < 4) n == it else it in n } }?.second
            ?: SubjectLook("school", listOf("deepblue", "orange", "leaf", "coral", "night", "yellow", "forest", "red")[Math.floorMod(n.hashCode(), 8)], MaterialShapes.Cookie9Sided)
    }
}

/** The colour of a mark: cold and calm from four up, warm below, never the only sign of it. */
fun markColor(value: Double?): Color = when {
    value == null -> Tok.text3
    value < 1.75 -> Tok.palette("red")
    value < 2.75 -> Tok.palette("orange")
    value < 3.75 -> Tok.palette("yellow")
    value < 4.75 -> Tok.palette("leaf")
    else -> Tok.palette("night")
}

fun avg(v: Double?): String = if (v == null) "–" else "%.2f".format(java.util.Locale.ROOT, v).replace('.', ',')

/** The shared element machinery of the level on screen; null where nothing flies. */
/** [cards] are the keys of the screens now open, coming or leaving. */
class Flight(val shared: SharedTransitionScope, val visible: AnimatedVisibilityScope, internal val seeds: HashMap<String, Pair<RoundedCornerShape, Color>>, internal val cards: Set<String>)
val LocalFlight = compositionLocalOf<Flight?> { null }

private val travel = BoundsTransform { _, _ -> spring(dampingRatio = 0.86f, stiffness = 380f) }

/** A card that grows into a screen. In flight only the screen's surface is drawn, so it never turns pale halfway. */
@Composable
fun Modifier.seedCard(key: String, shape: RoundedCornerShape, color: Color): Modifier {
    val f = LocalFlight.current
    if (f == null || reducedMotionFlag) return clip(shape).background(color)
    SideEffect { f.seeds[key] = shape to color }
    return with(f.shared) {
        val flying = key in f.cards
        this@seedCard.sharedBounds(rememberSharedContentState("card/$key"), f.visible, EnterTransition.None, ExitTransition.None, travel, SharedTransitionScope.ResizeMode.RemeasureToBounds, zIndexInOverlay = 1f, clipInOverlayDuringTransition = OverlayClip { _, _ -> shape })
            .clip(shape).drawBehind { if (!flying || !isTransitionActive) drawRect(color) }
    }
}

/** The surface of the screen that card becomes: its colour and corners start as the card's. */
@Composable
fun Modifier.grownCard(key: String, shape: RoundedCornerShape, color: Color): Modifier {
    val f = LocalFlight.current
    if (f == null || reducedMotionFlag) return clip(shape).background(color)
    val (fromShape, fromColor) = remember(key) { f.seeds[key] } ?: (shape to color)
    val p by f.visible.transition.animateFloat({ spring(dampingRatio = 1f, stiffness = 420f) }, label = "surface") { if (it == EnterExitState.Visible) 1f else 0f }
    fun now(size: Size, density: Density): Shape {
        fun c(pick: (RoundedCornerShape) -> CornerSize) = CornerSize(lerp(pick(fromShape).toPx(size, density), pick(shape).toPx(size, density), p).coerceAtLeast(0f))
        return if (p == 1f) shape else RoundedCornerShape(c { it.topStart }, c { it.topEnd }, c { it.bottomEnd }, c { it.bottomStart })
    }
    return with(f.shared) {
        this@grownCard.sharedBounds(rememberSharedContentState("card/$key"), f.visible, EnterTransition.None, ExitTransition.None, travel, SharedTransitionScope.ResizeMode.RemeasureToBounds, clipInOverlayDuringTransition = OverlayClip(::now))
            .graphicsLayer { clip = true; this.shape = now(size, this) }.drawBehind { drawRect(lerp(fromColor, color, p)) }
    }
}

/** What stands on such a card: laid out once for its final size, there only after the surface has moved, gone before it leaves. */
@Composable
fun Modifier.onCard(): Modifier {
    val f = LocalFlight.current
    if (f == null || reducedMotionFlag) return this
    return with(f.shared) { with(f.visible) { this@onCard.skipToLookaheadSize().animateEnterExit(fadeIn(tween(240, 130)), fadeOut(tween(110))) } }
}

/** The dock stays above whatever flies and slides away under the screen that comes. */
@Composable
fun Modifier.overFlight(): Modifier {
    val f = LocalFlight.current
    if (f == null || reducedMotionFlag) return this
    return with(f.shared) { with(f.visible) { this@overFlight.renderInSharedTransitionScopeOverlay(zIndexInOverlay = 2f).animateEnterExit(slideInVertically(Motion.spatial()) { it } + fadeIn(tween(160, 80)), slideOutVertically(tween(200)) { it } + fadeOut(tween(160))) } }
}

private class OverlayClip(private val shape: (Size, Density) -> Shape) : SharedTransitionScope.OverlayClip {
    private val path = androidx.compose.ui.graphics.Path()
    override fun getClipPath(sharedContentState: SharedTransitionScope.SharedContentState, bounds: androidx.compose.ui.geometry.Rect, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: Density): androidx.compose.ui.graphics.Path {
        path.reset(); path.addOutline(shape(bounds.size, density).createOutline(bounds.size, layoutDirection, density)); path.translate(bounds.topLeft)
        return path
    }
}

/** A part of that card that lands somewhere on the screen: its icon, its name, its number. */
@Composable
fun Modifier.samePart(key: String): Modifier {
    val f = LocalFlight.current ?: return this
    if (reducedMotionFlag) return this
    return with(f.shared) { this@samePart.sharedBounds(rememberSharedContentState("part/$key"), f.visible, fadeIn(tween(160, 60)), fadeOut(tween(200, 60)), travel, SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillHeight, Alignment.CenterStart), zIndexInOverlay = 1.5f) }
}

/** Title row of the four places: back to Tend, what can be done here, then the big name. */
@Composable
fun SchoolHeader(nav: MiniNav, title: String, sub: String?, first: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniHome(nav)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
        Text(title, style = Ty.largeTitle, modifier = Modifier.padding(start = 6.dp, top = 8.dp).then(if (first) Modifier.grownTitle(Ty.largeTitle) else Modifier))
        if (sub != null) Text(sub, style = Ty.meta, color = Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp, top = 3.dp))
    }
}

/** A subject's symbol on its own shape. */
@Composable
fun SubjectBadge(look: SubjectLook, size: Dp, modifier: Modifier = Modifier, strong: Boolean = false) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().clip(look.shape.toShape()).background(if (strong) look.color else look.container))
        Glyph(look.glyph, size = size * 0.52f, tint = if (strong) look.color.onTone else look.ink)
    }
}

/** A mark as a small tile; one that does not count is only an outline of itself. */
@Composable
fun MarkTile(value: String, number: Double?, size: Dp, modifier: Modifier = Modifier, quiet: Boolean = false, style: TextStyle = Ty.chip) {
    val c = markColor(number)
    Box(
        modifier.height(size).width(if (value.length > 2) size * (0.55f + 0.24f * value.length) else size).clip(RoundedCornerShape(size * 0.32f)).background(if (quiet || number == null) Tok.control else Tones.container(c)),
        contentAlignment = Alignment.Center,
    ) { Text(value, style = style, color = if (quiet || number == null) Tok.text2 else Tones.onContainer(c), maxLines = 1) }
}

@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier, glyph: String? = null) {
    Row(modifier.clip(RoundedCornerShape(8.dp)).background(Tones.container(color)).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (glyph != null) { Glyph(glyph, size = 14.dp, tint = Tones.onContainer(color)); Spacer(Modifier.width(4.dp)) }
        Text(text, style = Ty.hour, color = Tones.onContainer(color), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Material's connected button group: one choice out of a few, the chosen one rounder and filled. */
@Composable
fun Choice(labels: List<String>, selected: Int, modifier: Modifier = Modifier, marks: Set<Int> = emptySet(), onPick: (Int) -> Unit) {
    val haptics = rememberHaptics()
    Row(modifier.fillMaxWidth().height(44.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val weight by animateFloatAsState(if (pressed) 1.16f else 1f, Motion.fastSpatial(), label = "width")
            val bg by animateColorAsState(if (on) Tok.accent else Tok.control, Motion.effect(), label = "bg")
            val fg by animateColorAsState(if (on) Tok.onAccent else Tok.text, Motion.effect(), label = "fg")
            val inner by animateDpAsState(if (on) 22.dp else 8.dp, Motion.fastSpatial(), label = "corner")
            Row(
                Modifier.weight(weight * (1f + label.length * 0.085f)).height(44.dp)
                    .clip(RoundedCornerShape(topStart = if (i == 0) 22.dp else inner, bottomStart = if (i == 0) 22.dp else inner, topEnd = if (i == labels.lastIndex) 22.dp else inner, bottomEnd = if (i == labels.lastIndex) 22.dp else inner))
                    .background(bg).clickable(source, ripple(color = fg)) { if (!on) { haptics.tick(); onPick(i) } }.semantics { this.selected = on }.padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = Ty.chip, color = fg, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, autoSize = TextAutoSize.StepBased(9.sp, Ty.chip.fontSize, 0.5.sp))
                val dot by animateFloatAsState(if (i in marks) 1f else 0f, Motion.fastSpatial(), label = "dot")
                Box(Modifier.width(0.dp).align(Alignment.Top).wrapContentWidth(Alignment.Start, unbounded = true).padding(start = 1.dp, top = 9.dp).size(7.dp).graphicsLayer { scaleX = dot; scaleY = dot }.clip(CircleShape).background(if (on) Tok.onAccent else Tok.danger))
            }
        }
    }
}

/** A number that rolls to its new value instead of jumping. */
@Composable
fun RollingAverage(value: Double?, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    val shown = remember { Animatable((value ?: 0.0).toFloat()) }
    LaunchedEffect(value) { if (value != null) { if (reducedMotionFlag || shown.value == 0f) shown.snapTo(value.toFloat()) else shown.animateTo(value.toFloat(), tween(520)) } }
    Text(if (value == null) "–" else avg(shown.value.toDouble()), style = style, color = color, maxLines = 1, modifier = modifier)
}

/** Minutes since midnight, moving on by itself while shown. */
@Composable
fun clock(): State<Int> = produceState(now()) { while (true) { delay(60_000L - System.currentTimeMillis() % 60_000 + 50); value = now() } }
private fun now() = LocalTime.now().let { it.hour * 60 + it.minute }

/** The whole-card press: it gives a little under the finger. */
@Composable
fun Modifier.card(color: Color, shape: Shape, onClick: (() -> Unit)? = null): Modifier {
    if (onClick == null) return clip(shape).background(color)
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && !reducedMotionFlag) 0.975f else 1f, Motion.press(), label = "press")
    return graphicsLayer { scaleX = s; scaleY = s }.clip(shape).background(color).clickable(source, ripple()) { haptics.tick(); onClick() }
}

fun day(s: String?): LocalDate? = s?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

/** "07:48" of "2026-11-18 07:48:00". */
fun time(s: String?): String? = s?.drop(11)?.take(5)?.takeIf { it.length == 5 && it != "00:00" }

/** "Zielińska Anna" is how Librus signs messages; the first letters are enough for a face. */
fun initials(name: String) = name.split(' ', '-').filter { it.firstOrNull()?.isLetter() == true }.take(2).joinToString("") { it.take(1).uppercase() }

fun gradeWord(g: Int?) = when (g) { 1 -> "niedostateczny"; 2 -> "dopuszczający"; 3 -> "dostateczny"; 4 -> "dobry"; 5 -> "bardzo dobry"; 6 -> "celujący"; else -> "" }

val MARK_VALUES = (1..6).map { it to Marks.number("$it")!! }

/** From 0 to 1 the first time something is seen; coming back to it finds it drawn already. */
@Composable
fun drawnOnce(ms: Int, after: Int): Float {
    var seen by rememberSaveable { mutableStateOf(false) }
    val p = remember { Animatable(if (seen || reducedMotionFlag) 1f else 0f) }
    LaunchedEffect(Unit) { seen = true; p.animateTo(1f, tween(ms, after, FastOutSlowInEasing)) }
    return p.value
}

/** "dziś", "pt 11 gru": a school year needs no year in its dates. */
fun near(d: LocalDate): String = Dates.short(d).removeSuffix(" ${d.year}")

/** Keeps the clock readable over what scrolls under it; a coloured head has its own colour there until it is gone. */
@Composable
fun StatusShade(shown: Boolean) {
    val alpha by animateFloatAsState(if (shown) 1f else 0f, Motion.effect(), label = "shade")
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).graphicsLayer { this.alpha = alpha }.background(Brush.verticalGradient(listOf(Tok.bgTop, Tok.bgTop.copy(alpha = 0.6f)))))
}
