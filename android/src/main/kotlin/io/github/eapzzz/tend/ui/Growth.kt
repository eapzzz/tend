@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

// A tile in Więcej and its screen are one thing. The tile's card grows into the screen, its icon
// turns into the way back and its name into the title; closing runs the same film backwards.

/** How a tile looks and where its parts are (root coordinates), so its screen can start as exactly that. */
class Seed(
    val name: String, val line: String, val glyph: String, val shape: RoundedPolygon, val hue: Color, val glyphTint: Color, val card: Color, val ink: Color, val lineInk: Color,
    val corner: Dp = 28.dp, val nameStyle: TextStyle = Ty.navTitle, val glyphPart: Float = 0.5f,
) {
    var whole = Rect.Zero
    var icon = Rect.Zero
    var title = Rect.Zero
    var sub = Rect.Zero
    /** Its size under the finger, 1 at rest. */
    var press: () -> Float = { 1f }
}

object Seeds {
    val all = HashMap<String, Seed>()
    /** Cards in Moduły: while that screen lies over Więcej, modules grow out of them instead. */
    val front = HashMap<String, Seed>()
    /** Tiles whose screens are open: their place stays empty meanwhile. */
    val away = mutableStateMapOf<String, Growth>()
}

private fun LayoutCoordinates.rootRect() = Rect(positionInRoot(), size.toSize())

/** Marks parts of a tile. Apply outside the tile's own scaling. */
fun Modifier.seed(put: (Rect) -> Unit): Modifier = onGloballyPositioned { put(it.rootRect()) }

/** What the screen of [route] grows out of; the place stays empty while it is open. */
@Composable
internal fun Modifier.grows(route: Route, seed: Seed, among: HashMap<String, Seed> = Seeds.all): Modifier {
    val key = route.seed!!
    DisposableEffect(key) { onDispose { among.remove(key) } }
    SideEffect { among[key] = seed }
    return seed { seed.whole = it }.graphicsLayer { alpha = if (key in Seeds.away) 0f else 1f }
}

/** One screen on its way out of its tile or back. Without a tile on screen it only fades in. */
@Stable
class Growth(private val key: String) {
    private val open = Animatable(if (reducedMotionFlag) 1f else 0f)
    val progress get() = open.value.coerceIn(0f, 1f)
    internal var seed by mutableStateOf(here())
    internal var pressed = seed?.press?.invoke() ?: 1f
    /** At rest the screen is drawn plainly, with nothing in between. */
    var resting by mutableStateOf(reducedMotionFlag)
        private set

    internal var body: LayoutCoordinates? = null
    internal var home by mutableStateOf<Rect?>(null)
    internal var title by mutableStateOf<Rect?>(null)
    /** Null when the screen has something else than the tile's name there. */
    internal var titleStyle by mutableStateOf<TextStyle?>(null)

    private fun here() = (Seeds.front[key] ?: Seeds.all[key])?.takeIf { !reducedMotionFlag && !it.whole.isEmpty }

    suspend fun grow() {
        Seeds.away[key] = this
        // The screen is built first and moves afterwards; doing both at once drops the first frames.
        if (!resting) { withFrameNanos { }; withFrameNanos { } }
        open.animateTo(1f, tween(480, easing = curve))
        resting = true
    }

    /** To be drawn as something that moves, for a gesture or for [shrink]. */
    fun loosen() {
        if (!resting || reducedMotionFlag) return
        // The list below may have changed or be there only now.
        seed = here(); pressed = 1f
        resting = false
    }

    /** Back into the tile; not [home] when the owner went somewhere else and only the screen has to go. */
    suspend fun shrink(home: Boolean = true) {
        loosen()
        if (!home) seed = null
        if (!reducedMotionFlag) open.animateTo(0f, if (home) tween(360, easing = away) else tween(140))
    }

    /** Follows the back gesture a little of the way. */
    suspend fun lean(by: Float) { if (!reducedMotionFlag) open.snapTo(1f - 0.2f * by) }

    fun gone() { if (Seeds.away[key] === this) Seeds.away.remove(key) }

    private companion object {
        val curve = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)
        /** Going back answers the finger at once. */
        val away = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    }
}

private val LocalGrowth = staticCompositionLocalOf<Growth?> { null }

/** Inside a screen that grew out of a tile, also while it shrinks and is no longer on the stack. */
@Composable
fun isGrown() = LocalGrowth.current != null

/** The screen's way back: the tile's icon turns into it. */
@Composable
fun Modifier.grownIcon(): Modifier = grown({ g, r -> g.home = r })

/** The screen's title, or what stands in its place; [style] when it is the tile's name itself. */
@Composable
fun Modifier.grownTitle(style: TextStyle?): Modifier {
    val g = LocalGrowth.current
    if (g != null) DisposableEffect(style) { g.titleStyle = style; onDispose { } }
    return grown({ growth, r -> growth.title = r }, hide = style != null)
}

@Composable
private fun Modifier.grown(put: (Growth, Rect?) -> Unit, hide: Boolean = true): Modifier {
    val g = LocalGrowth.current ?: return this
    // Scrolled away: then the parts fade where the tile has them.
    DisposableEffect(g) { onDispose { put(g, null) } }
    return onGloballyPositioned { c -> g.body?.takeIf { it.isAttached }?.let { put(g, it.localBoundingBoxOf(c, clipBounds = false)) } }
        .graphicsLayer { alpha = if (hide && !g.resting && g.seed != null) 0f else 1f }
}

private fun part(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

/** Draws [content] as far on its way as [g] says. */
@Composable
internal fun Grow(g: Growth, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val seed = g.seed
    // Turning the demo on or off rebuilds everything at once, without closing; the tile must not stay away then.
    DisposableEffect(g) { onDispose { g.gone() } }
    fun start(): Rect = seed!!.whole.let { val dx = it.width * (1 - g.pressed) / 2; val dy = it.height * (1 - g.pressed) / 2; Rect(it.left + dx, it.top + dy, it.right - dx, it.bottom - dy) }
    fun box(size: Size) = lerp(start(), size.toRect(), g.progress)
    val moving = !g.resting
    val back = Tok.bgTop
    Box(
        modifier.fillMaxSize().then(
            when {
                !moving -> Modifier.background(back)
                seed == null -> Modifier.graphicsLayer { alpha = part(g.progress, 0f, 0.6f); val s = lerp(0.94f, 1f, g.progress); scaleX = s; scaleY = s }.background(back)
                else -> Modifier.graphicsLayer {
                    clip = true
                    val r = box(size); val corner = CornerRadius(lerp(seed.corner.toPx() * g.pressed, 28.dp.toPx() * (1 - part(g.progress, 0.8f, 1f)), g.progress))
                    shape = object : Shape { override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) = Outline.Rounded(RoundRect(r, corner)) }
                }.drawBehind { drawRect(lerp(seed.card, back, part(g.progress, 0.1f, 0.7f))) }
            },
        ),
    ) {
        Box(
            if (!moving || seed == null) Modifier.fillMaxSize() else Modifier.fillMaxSize().graphicsLayer {
                // Comes into view once the tile's own words are gone, so two texts never lie on each other.
                val r = box(size); val s = r.width / size.width
                transformOrigin = TransformOrigin(0f, 0f); translationX = r.left; translationY = r.top; scaleX = s; scaleY = s
                alpha = part(g.progress, 0.35f, 0.8f)
            },
        ) { Box(Modifier.fillMaxSize().onPlaced { g.body = it }) { CompositionLocalProvider(LocalGrowth provides g, content = content) } }
        if (moving && seed != null) Travellers(g, seed)
    }
}

/**
 * The tile's icon, name and line on their way. They move inside the card: from where the tile has
 * them to where the growing screen has its own, and are there before the rest of it shows.
 */
@Composable
private fun Travellers(g: Growth, seed: Seed) = Box(Modifier.fillMaxSize().clearAndSetSemantics {}) {
    val density = LocalDensity.current
    fun dp(px: Float) = with(density) { px.toDp() }
    fun corner(): Offset = lerp(seed.whole.topLeft, Offset.Zero, g.progress)
    fun scale(): Float { val full = g.body?.takeIf { it.isAttached }?.size?.width ?: return 1f; return lerp(seed.whole.width, full.toFloat(), g.progress) / full }
    fun tile(r: Rect) = r.translate(corner() - seed.whole.topLeft)
    fun screen(r: Rect): Rect { val s = scale(); return Rect(r.topLeft * s, r.size * s).translate(corner()) }
    fun way() = part(g.progress, 0f, 0.55f).let { it * it * (3 - 2 * it) }

    // The line: gone before anything of the screen shows.
    if (seed.line.isNotEmpty()) Text(
        seed.line, style = Ty.footnote, color = seed.lineInk, maxLines = 2, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.width(dp(seed.sub.width) + 1.dp).graphicsLayer { val at = tile(seed.sub); translationX = at.left; translationY = at.top; alpha = 1f - part(g.progress, 0f, 0.18f) },
    )

    // The name, once in each style; the two are close enough to change places unseen.
    val to = g.title
    val large = g.titleStyle.takeIf { to != null }
    @Composable
    fun name(own: TextStyle, color: Color, seen: (Float) -> Float) = Text(
        seed.name, style = own, color = color, maxLines = 1, softWrap = false,
        modifier = Modifier.graphicsLayer {
            val from = tile(seed.title).centerLeft
            val at = if (to == null) from else lerp(from, screen(to).centerLeft, way())
            val small = seed.nameStyle.fontSize.toPx()
            val s = (if (large == null) small else lerp(small, large.fontSize.toPx() * scale(), way())) / own.fontSize.toPx()
            transformOrigin = TransformOrigin(0f, 0.5f); scaleX = s; scaleY = s
            translationX = at.x; translationY = at.y - size.height / 2
            alpha = seen(g.progress)
        },
    )
    if (large != null) name(large, Tok.text) { part(it, 0f, 0.3f) }
    name(seed.nameStyle, seed.ink) { 1f - if (large != null) part(it, 0.15f, 0.4f) else part(it, 0f, 0.35f) }

    // The icon: its shape rounds off, its colour cools and the symbol turns into an arrow.
    val home = g.home
    val morph = remember(seed) { Morph(seed.shape, MaterialShapes.Circle) }
    val control = Tok.control
    val full = seed.icon.width
    Box(
        Modifier.size(dp(full)).graphicsLayer {
            val from = tile(seed.icon)
            val r = if (home != null) lerp(from, screen(home), way()) else from
            transformOrigin = TransformOrigin(0f, 0f); scaleX = r.width / full; scaleY = scaleX; translationX = r.left; translationY = r.top
            alpha = if (home != null) 1f else 1f - part(g.progress, 0f, 0.4f)
        }.drawBehind {
            val path = morph.toPath(part(g.progress, 0f, 0.6f)); path.transform(Matrix().apply { scale(size.width, size.height) })
            drawPath(path, lerp(seed.hue, control, part(g.progress, 0.1f, 0.7f)))
        },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(seed.glyph, Modifier.graphicsLayer { alpha = 1f - part(g.progress, 0.1f, 0.4f); rotationZ = -40f * g.progress }, size = dp(full * seed.glyphPart), tint = seed.glyphTint)
        if (home != null) Glyph("arrow_back", Modifier.graphicsLayer { alpha = part(g.progress, 0.3f, 0.6f); rotationZ = 60f * (1 - part(g.progress, 0.3f, 0.8f)) }, size = dp(full * 0.55f), tint = Tok.text)
    }
}
