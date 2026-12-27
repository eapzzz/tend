package io.github.eapzzz.tend.ui.cash

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import io.github.eapzzz.tend.cash.Where
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan
import kotlinx.coroutines.channels.Channel
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import tend.core.cash.MallPlan
import tend.core.cash.MallRoom
import tend.core.cash.MallRoute
import tend.core.cash.MallSpot
import tend.core.cash.MallStep

/** A number on a spring that does not bounce. It can be sent elsewhere at any moment and keeps its speed. */
internal class Glide(at: Float, private val fine: Float) {
    var at = at; private set
    var to = at; private set
    private var speed = 0f
    fun set(v: Float) { at = v; to = v; speed = 0f }
    fun go(v: Float) { to = v }
    /** Lets go of it with a push, as after a swipe. */
    fun throwAt(v: Float) { speed = v; to = at + v * 0.22f }
    val still get() = at == to && speed == 0f

    /** [quick] is how fast it closes in: most of the way in 3 / quick seconds. */
    fun step(dt: Float, quick: Float): Boolean {
        if (still) return false
        val off = at - to; val push = speed + quick * off; val left = exp(-quick * dt)
        at = to + (off + push * dt) * left
        speed = (speed - quick * push * dt) * left
        if (abs(at - to) < fine && abs(speed) < fine * 8) { at = to; speed = 0f }
        return true
    }
}

/** A place one can walk from or to. */
class Stop(val spot: MallSpot, val name: String, /** Which machine, when it is one. */ val id: String? = null, val door: Boolean = false)

/** The way between two places in a mall, ready to be drawn, read and walked through. */
class Tour(val from: Stop, val to: Stop, val route: MallRoute, val steps: List<MallStep>, levels: List<Int>) {
    val trail = Trail(route, levels)
    /** Where along the trail each step happens. */
    val marks: List<Float> = steps.runningFold(0f) { before, s -> trail.near(levels.indexOf(s.level).toFloat(), s.x / 10f, s.y / 10f, before) }.drop(1)
    /** Until where each step is the one to think of: a turn until it is taken, stairs until their other end. */
    val ends: List<Float> = steps.mapIndexed { i, s -> if (s.to != s.level) trail.landing(marks[i]) else marks[i] + 3 }
}

/**
 * How the model of a mall is seen at the moment: the camera, the floors and the walk through them.
 * Every number is on its own spring, so a touch, a button and a running flight can follow each
 * other at any time without a jump. Nothing runs while nothing moves.
 */
@Stable
internal class MallScene(val model: MallModel, val calm: Boolean, private val density: Float) {
    private val top = model.levels.size - 1
    private val single = top == 0
    private val x = Glide(0f, 0.02f); private val y = Glide(0f, 0.02f)
    /** The logarithm: twice as close takes as long from anywhere. */
    private val near = Glide(0f, 0.0005f)
    private val bearing = Glide(0f, 0.03f); private val pitch = Glide(0f, 0.03f)
    private val floor = Glide(model.levels.indexOf(0).coerceAtLeast(0).toFloat(), 0.001f)
    private val solo = Glide(if (single) 1f else 0f, 0.002f)
    private val gap = Glide(STOREY, 0.02f)
    private val cy = Glide(0f, 0.3f)
    private val drawn = Glide(0f, 0.001f)
    /** 0: the map is in front, 1: only the model. */
    private val cover = Glide(0f, 0.002f)
    private val camera = listOf(x, y, near, bearing, pitch)
    private val probe = Eye()
    private val wake = Channel<Unit>(Channel.CONFLATED)

    /** Changes with every frame worth drawing. */
    var frame by mutableLongStateOf(0L); private set
    /** The floor in front, by its place in the list. */
    var front by mutableIntStateOf(floor.at.toInt()); private set
    /** All floors at once, one over another. */
    var apart by mutableStateOf(!single); private set
    var playing by mutableStateOf(false); private set
    /** The step of the walk the picture is about; null: the whole way. */
    var step by mutableStateOf<Int?>(null); private set
    var walker: Float? = null; private set
    var tour: Tour? = null; private set
    val veil get() = cover.at.let { it * it * (3 - 2 * it) }
    val here get() = (cover.at * 2.2f).coerceAtMost(1f)
    val floorAt get() = floor.at
    val soloAt get() = solo.at
    val bearingAt get() = bearing.at

    /** Taken by the buttons on the right. */
    private var aside = 0f
    private var wide = 0f; private var high = 0f; private var above = 0f; private var below = 0f
    /** What the camera was last sent to, for when the free part of the screen changes. Null: it is in the owner's hands. */
    private var framing: (() -> Unit)? = null
    private var leaving: (() -> Unit)? = null
    private var follow: ((Pose, Float) -> Unit)? = null
    private var quick = 7f
    /** Seconds to stand still before a walk goes on. */
    private var rest = 0f

    // --- frames

    fun poke() { wake.trySend(Unit) }

    /** Runs as long as the screen does. [more]: something else still moves, such as a name fading in. */
    suspend fun run(more: () -> Boolean) {
        while (true) {
            wake.receive()
            var last = withFrameNanos { it }
            do {
                val moving = withFrameNanos { now -> step(((now - last) / 1e9f).coerceAtMost(0.05f)).also { last = now } }
            } while (moving || more())
        }
    }

    private fun step(dt: Float): Boolean {
        var moving = false
        if (playing) { walk(dt); moving = true }
        val jump = if (calm) 1_000f else 0f
        for (g in camera) if (g.step(dt, quick + jump)) moving = true
        for (g in listOf(floor, solo, gap, cy)) if (g.step(dt, 9f + jump)) moving = true
        if (drawn.step(dt, 2.6f + jump)) moving = true
        if (cover.step(dt, 6f + jump)) moving = true
        if (cover.at < 1f) follow?.invoke(pose(), cy.at)
        if (cover.at < 0.01f && leaving != null) { leaving?.invoke(); leaving = null }
        frame++
        return moving
    }

    fun pose() = Pose(x.at, y.at, (1 - solo.at) * (top / 2f - floor.at) * gap.at, exp(near.at), bearing.at, pitch.at)
    fun look(target: MallRoom?, picked: MallRoom?, hue: androidx.compose.ui.graphics.Color, flags: List<Flag>) =
        MallLook(pose(), wide / 2, cy.at, high, wide, floor.at, solo.at, gap.at, target, picked, hue, tour?.trail, drawn.at, walker, flags, names = cover.at > 0.6f)

    // --- framing

    /** The screen in pixels and how much of it the controls cover. */
    fun room(w: Float, h: Float, top: Float, bottom: Float, right: Float = 0f) {
        if (w == wide && h == high && top == above && bottom == below) return
        aside = right
        val first = high == 0f
        if (w != wide) best.clear()
        wide = w; high = h; above = top; below = bottom
        if (first) cy.set(middle) else cy.go(middle)
        framing?.invoke(); poke()
    }
    private val middle get() = above + (high - above - below) / 2

    private fun frame(f: () -> Unit) { framing = f; quick = 7f; if (high > 0) f(); poke() }
    private fun fly(p: Pose) { x.go(p.x); y.go(p.y); near.go(ln(p.scale)); bearing.go(bearing.at + Where.turn(bearing.at, p.bearing)); pitch.go(p.pitch) }

    /** Metres between floors pulled apart: enough to see most of each one from [turn], more when the screen has room for it. */
    private fun spread(turn: Float): Float {
        val deep = depth(turn)
        val scale = (wide - aside) * 0.9f / depth(turn + 90)
        val fits = ((high - above - below) * 0.8f / scale / (deep * cos(TILT * PI / 180).toFloat()) - 1) / max(top, 1)
        return deep / tan(TILT * PI / 180).toFloat() * fits.coerceIn(if (top <= 2) 0.78f else 0.6f, 1.5f)
    }

    /** Metres from the front of the building to its back. */
    private fun depth(turn: Float): Float {
        val s = sin(turn * PI / 180).toFloat(); val c = cos(turn * PI / 180).toFloat()
        var l = Float.MAX_VALUE; var h = -Float.MAX_VALUE
        for (i in all.indices step 3) { val d = all[i] * s + all[i + 1] * c; l = min(l, d); h = max(h, d) }
        return h - l
    }

    /** The closest look at [turn] that keeps all corners in the free part of the screen. */
    private fun fit(corners: FloatArray, turn: Float, tilt: Float, alone: Boolean, most: Float = 9f, side: Float = 18f): Pose {
        val apart = if (alone) 0f else spread(turn)
        val z = (top / 2f - front) * apart
        var p = Pose(model.box.centerX(), model.box.centerY(), z, 0.5f * density, turn, tilt)
        val w = max(1f, wide - aside - 2 * side * density); val h = max(1f, high - above - below - 2 * side * density)
        repeat(8) {
            probe.aim(p, wide / 2, middle, high)
            var l = Float.MAX_VALUE; var t = Float.MAX_VALUE; var r = -Float.MAX_VALUE; var b = -Float.MAX_VALUE
            for (i in corners.indices step 3) {
                probe.see(corners[i], corners[i + 1], if (alone) 0f else (corners[i + 2] - front) * apart)
                l = min(l, probe.x); r = max(r, probe.x); t = min(t, probe.y); b = max(b, probe.y)
            }
            val m = probe.touch((l + r + aside) / 2, (t + b) / 2, z) ?: return p
            p = p.copy(x = m.first, y = m.second, scale = (p.scale * min(w / max(r - l, 1f), h / max(b - t, 1f))).coerceAtMost(most * density))
        }
        return p
    }

    private val whole = (0..top).map(model::corners)
    private val all = whole.fold(FloatArray(0)) { a, b -> a + b }
    private val best = HashMap<Int?, Float>()
    /** The way round that shows the most of a floor, or of all of them; north wins when it hardly matters. */
    private fun turn(f: Int? = null): Float = best.getOrPut(f) {
        // On a tall screen all floors are seen a little from a corner, which gives them depth.
        val most = if (f == null && high > wide) 70 else 90
        (-most..most step 10).maxBy { b ->
            // Floors that lie one over another read better than floors that lie one behind another.
            val deep = if (f == null) 1f - 0.55f * depth(b.toFloat()) / hypot(model.box.width(), model.box.height()) else 1f
            fit(f?.let { whole[it] } ?: all, b.toFloat(), if (f == null) TILT else FLAT, alone = f != null).scale * deep * (1 - abs(b) * 0.0004f)
        }.toFloat()
    }

    /** All floors, pulled apart. */
    fun overview() {
        stop(); step = null
        if (single) return open(0)
        apart = true; solo.go(0f)
        frame { gap.go(spread(turn())); fly(fit(all, turn(), TILT, alone = false)) }
    }

    /** One floor on its own. [stay] keeps looking at the same place, as from a lift. */
    fun open(f: Int, stay: Boolean = false) {
        stop()
        val same = stay && !apart
        alone(f)
        if (same) { framing = null; poke(); return }
        step = null
        frame { fly(fit(whole[f], turn(f), FLAT, alone = true)) }
    }

    private fun alone(f: Int) { front = f; floor.go(f.toFloat()); apart = false; solo.go(1f); gap.go(LIFTED) }

    /** Between floors, as a finger slides over their buttons. True when another one comes to the front. */
    fun scrub(f: Float): Boolean {
        stop(); val before = front
        if (apart) { alone(front); framing = null }
        floor.set(f.coerceIn(0f, top.toFloat())); front = Math.round(floor.at); step = null
        poke()
        return front != before
    }
    fun settle() { floor.go(front.toFloat()); poke() }

    /** Close to a place, from the side one comes from. */
    fun close(f: Int, px: Float, py: Float, heading: Float? = null, scale: Float = 6f) {
        alone(f)
        frame { fly(Pose(px, py, 0f, scale * density, heading ?: bearing.to, 52f)) }
    }

    fun go(t: Tour?) {
        if (t?.trail === tour?.trail) return
        stop(); tour = t; walker = null; step = null
        drawn.set(0f); if (t != null) drawn.go(1f)
        poke()
    }

    /** The way as a whole: all floors it passes, or the one it stays on. */
    fun route() {
        val t = tour ?: return overview()
        val floors = t.route.legs.map { it.level }.distinct()
        if (floors.size > 1 && !single) return overview()
        stop(); step = null
        alone(model.levels.indexOf(floors[0]))
        frame { fly(fit(t.trail.corners(), turn(front), 50f, alone = true, most = 6f, side = 56f)) }
    }

    fun show(i: Int) {
        val t = tour ?: return; val s = t.steps.getOrNull(i) ?: return
        stop(); step = i
        // Looking the way one walks, so that left is on the left.
        val d = t.marks[i]
        close(model.levels.indexOf(s.level), s.x / 10f, s.y / 10f, t.trail.heading(max(0f, d - 14f)))
    }

    // --- walking through it

    fun play() {
        val t = tour ?: return
        if (playing) { stop(); return }
        if (calm) { show(t.steps.lastIndex); return }
        walker = walker?.takeIf { it < t.trail.long - 1 } ?: 0f
        // The camera comes down first; meanwhile one reads which door it is.
        rest = if (walker == 0f) 1.1f else 0f
        drawn.go(1f); framing = null; quick = 3.6f; playing = true
        poke()
    }

    fun stop() { if (playing) { playing = false; quick = 7f }; if (walker != null) { walker = null; poke() } }

    /** Set when a walk has come to its end. */
    var arrived by mutableIntStateOf(0); private set

    private fun walk(dt: Float) {
        val t = tour ?: return stop()
        rest -= dt
        val d = if (rest > 0) walker ?: 0f else min(t.trail.long, (walker ?: 0f) + dt * t.trail.long / (t.trail.long / 15f).coerceIn(5f, 16f))
        walker = d
        val p = t.trail.place(d)
        if (apart) alone(Math.round(p.floor))
        floor.set(p.floor); front = Math.round(p.floor)
        x.go(p.x); y.go(p.y); near.go(ln(5.4f * density)); pitch.go(58f)
        t.trail.heading(d)?.let { bearing.go(bearing.at + Where.turn(bearing.at, it)) }
        val at = t.ends.indexOfFirst { d <= it }.let { if (it < 0) t.steps.lastIndex else it }
        if (at != step) step = at
        if (d >= t.trail.long) { playing = false; quick = 7f; walker = null; step = t.steps.lastIndex; arrived++; floor.go(front.toFloat()) }
    }

    // --- fingers

    private fun hold() { framing = null; if (playing) stop(); quick = 9f }
    private fun probe() = probe.also { it.aim(pose(), wide / 2, cy.at, high) }

    fun turnBy(dx: Float, dy: Float) {
        hold(); bearing.set(bearing.at + dx / density * 0.32f); pitch.set((pitch.at - dy / density * 0.16f).coerceIn(20f, 74f)); poke()
    }

    /** The floor stays under the fingers. */
    fun drag(fromX: Float, fromY: Float, toX: Float, toY: Float, by: Float = 1f, turn: Float = 0f) {
        hold()
        val z = pose().z
        val a = probe().touch(fromX, fromY, z) ?: return
        if (by != 1f) near.set((near.at + ln(by)).coerceIn(ln(0.12f * density), ln(16f * density)))
        if (turn != 0f) bearing.set(bearing.at - turn)
        val b = probe().touch(toX, toY, z) ?: return
        x.set((x.at + a.first - b.first).coerceIn(model.box.left, model.box.right)); y.set((y.at + a.second - b.second).coerceIn(model.box.top, model.box.bottom))
        poke()
    }

    fun tilt(dy: Float) { hold(); pitch.set((pitch.at - dy / density * 0.2f).coerceIn(0f, 70f)); poke() }

    /** Lets go: a swipe slides on, and a look from too far away ends up as what it was heading for. */
    fun release(vx: Float, vy: Float) {
        if (apart) { bearing.throwAt((vx / density * 0.32f).coerceIn(-420f, 420f)); poke(); return }
        val z = pose().z; val p = probe()
        val a = p.touch(wide / 2, middle, z); val b = p.touch(wide / 2 + vx / 60, middle + vy / 60, z)
        if (a != null && b != null) {
            quick = 5f
            fun slide(axis: Glide, d: Float, low: Float, high: Float) {
                val end = (axis.at + d * 60 * 0.22f).coerceIn(low, high)
                axis.throwAt((end - axis.at) / 0.22f)
            }
            slide(x, a.first - b.first, model.box.left, model.box.right)
            slide(y, a.second - b.second, model.box.top, model.box.bottom)
        }
        poke()
    }

    /** How the camera stands to the whole: below 1 it has been pulled back further than needed. */
    fun reach(): Float = exp(near.at) / fit(if (apart) all else whole[front], turn(front.takeIf { !apart }), if (apart) TILT else FLAT, alone = !apart).scale

    fun zoomAt(sx: Float, sy: Float, by: Float) {
        val a = probe().touch(sx, sy, 0f) ?: return
        val k = 1 - 1 / by
        framing = null; quick = 9f
        x.go(x.at + (a.first - x.at) * k); y.go(y.at + (a.second - y.at) * k); near.go(min(near.at + ln(by), ln(16f * density))); poke()
    }

    /** The compass: the plan turns with the phone. */
    fun face(heading: Float) { bearing.go(bearing.at + Where.turn(bearing.at, heading)); poke() }
    fun north() { framing = null; bearing.go(bearing.at + Where.turn(bearing.at, 0f)); poke() }

    /** The floor under a finger, the nearest to the eye first, and the place on it in metres. */
    fun hit(sx: Float, sy: Float): Triple<Int, Float, Float>? {
        val p = probe()
        for (f in if (apart) top downTo 0 else front..front) {
            val at = p.touch(sx, sy, (f - floor.at) * gap.at + if (apart) 0f else 3.5f) ?: continue
            if (model.onFloor(f, at.first, at.second)) return Triple(f, at.first, at.second)
        }
        return null
    }

    // --- in and out of the map

    /** Takes over from the map's camera; the floors rise out of the ground where the building stands. */
    fun enter(control: MapControl) {
        val plan = model.plan
        control.map?.let { m ->
            val c = m.cameraPosition; val t = c.target ?: return@let
            x.set(plan.x(t.longitude) / 10f); y.set(plan.y(t.latitude) / 10f)
            near.set(ln(perMetre(plan, c.zoom))); bearing.set(Where.turn(0f, c.bearing.toFloat())); pitch.set(c.tilt.toFloat())
            val pad = c.padding ?: doubleArrayOf(0.0, 0.0, 0.0, 0.0)
            if (high > 0) cy.set((pad[1] + (high - pad[1] - pad[3]) / 2).toFloat())
            cy.go(middle)
        }
        follow = { p, at -> control.map?.moveCamera(CameraUpdateFactory.newCameraPosition(position(plan, p, at))) }
        cover.go(1f); poke()
    }

    /** Folds the floors and lands on the map over the building. */
    fun leave(tilted: Boolean, then: () -> Unit) {
        stop(); framing = null; quick = 7f; leaving = then
        solo.go(0f); gap.go(STOREY); apart = !single
        fly(Pose(model.box.centerX(), model.box.centerY(), 0f, perMetre(model.plan, 16.8), 0f, if (tilted) 55f else 0f))
        cover.go(0f); poke()
    }

    private fun perMetre(plan: MallPlan, zoom: Double) = (density * 512 * 2.0.pow(zoom) / (EARTH * cos(plan.lat * PI / 180))).toFloat()
    private fun position(plan: MallPlan, p: Pose, at: Float): CameraPosition {
        val zoom = ln(p.scale * EARTH * cos(plan.lat * PI / 180) / density / 512) / ln(2.0)
        return CameraPosition.Builder().target(LatLng(plan.lat(p.y * 10.0), plan.lon(p.x * 10.0))).zoom(zoom).bearing((p.bearing + 360.0) % 360).tilt(p.pitch.coerceIn(0f, 60f).toDouble())
            .padding(0.0, max(0f, 2 * at - high).toDouble(), 0.0, max(0f, high - 2 * at).toDouble()).build()
    }

    private companion object {
        const val EARTH = 40_075_016.7
        /** From straight above, degrees: all floors, and one alone. */
        const val TILT = 58f
        const val FLAT = 46f
        /** Metres between floors in a real building. */
        const val STOREY = 4.5f
        /** How far the next floor stands off while one leaves and another comes. */
        const val LIFTED = 16f
    }
}
