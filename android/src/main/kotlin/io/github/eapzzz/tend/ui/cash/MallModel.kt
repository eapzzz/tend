package io.github.eapzzz.tend.ui.cash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.CornerPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.materialkolor.hct.Hct
import io.github.eapzzz.tend.R
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import tend.core.IconCatalog
import tend.core.cash.LinkKind
import tend.core.cash.MallLink
import tend.core.cash.MallRoom
import tend.core.cash.MallRoute
import tend.core.cash.MallWalk
import tend.core.cash.RoomKind
import tend.core.cash.holds
import tend.core.cash.tidy
import tend.core.cash.triangles

/** Where the model is looked at from. The map's own camera, so one can turn into the other. */
data class Pose(
    /** Metres east and north of the middle of the plan, and up from the floor in front. */
    val x: Float, val y: Float, val z: Float,
    /** Pixels to a metre. */
    val scale: Float, val bearing: Float, val pitch: Float,
)

/** Turns places in the model into places on the screen and back. */
class Eye {
    private var p = Pose(0f, 0f, 0f, 1f, 0f, 0f)
    private var sinB = 0f; private var cosB = 1f; private var sinP = 0f; private var cosP = 1f
    private var cx = 0f; private var cy = 0f; private var far = 1f
    var x = 0f; private set
    var y = 0f; private set
    /** Pixels from the camera; at or below [near] a place is behind it. */
    var depth = 0f; private set
    val near get() = far * 0.12f

    /** [cx], [cy] is where the camera points; the map stands one and a half screens away from what it shows. */
    fun aim(pose: Pose, cx: Float, cy: Float, height: Float) {
        p = pose; this.cx = cx; this.cy = cy; far = height * 1.5f
        val b = pose.bearing * PI / 180; val t = pose.pitch * PI / 180
        sinB = sin(b).toFloat(); cosB = cos(b).toFloat(); sinP = sin(t).toFloat(); cosP = cos(t).toFloat()
    }

    fun see(mx: Float, my: Float, mz: Float) {
        val dx = (mx - p.x) * p.scale; val dy = (my - p.y) * p.scale; val up = (mz - p.z) * p.scale
        val right = dx * cosB - dy * sinB; val ahead = dx * sinB + dy * cosB
        depth = far + ahead * sinP - up * cosP
        val k = far / max(depth, near)
        x = cx + right * k; y = cy - (ahead * cosP + up * sinP) * k
    }

    /** The place at height [mz] under a point of the screen: x and y, or null above the horizon. */
    fun touch(sx: Float, sy: Float, mz: Float): Pair<Float, Float>? {
        val up = (mz - p.z) * p.scale; val v = cy - sy
        val under = v * sinP - far * cosP
        if (under > -far * 0.02f) return null
        val ahead = (far * up * sinP - v * (far - up * cosP)) / under
        val right = (sx - cx) * (far + ahead * sinP - up * cosP) / far
        return p.x + (right * cosB + ahead * sinB) / p.scale to p.y + (ahead * cosB - right * sinB) / p.scale
    }
}

/** A route as one line through the model; a place on it is named by its distance from the start. */
class Trail(route: MallRoute, levels: List<Int>) {
    private val xs = ArrayList<Float>(); private val ys = ArrayList<Float>(); private val floors = ArrayList<Float>(); private val at = ArrayList<Float>()
    val size get() = xs.size
    val long get() = at.lastOrNull() ?: 0f
    fun x(i: Int) = xs[i]; fun y(i: Int) = ys[i]; fun floor(i: Int) = floors[i]; fun at(i: Int) = at[i]

    init {
        for (leg in route.legs) {
            val f = levels.indexOf(leg.level).toFloat()
            for (i in leg.line.indices step 2) add(leg.line[i] / 10f, leg.line[i + 1] / 10f, f)
            val link = leg.link ?: continue
            val to = levels.indexOf(route.legs[route.legs.indexOf(leg) + 1].level).toFloat()
            val n = link.line.size
            val (a, b) = if (leg.back) n - 2 to 0 else 0 to n - 2
            add(link.line[a] / 10f, link.line[a + 1] / 10f, f); add(link.line[b] / 10f, link.line[b + 1] / 10f, to)
        }
    }

    private fun add(x: Float, y: Float, f: Float) {
        // Between floors time passes, however short the way looks from above.
        if (xs.isNotEmpty()) at += at.last() + max(hypot(x - xs.last(), y - ys.last()), abs(f - floors.last()) * 22f) else at += 0f
        xs += x; ys += y; floors += f
    }

    class Place(val x: Float, val y: Float, val floor: Float)
    fun place(d: Float): Place {
        val i = at.indexOfLast { it <= d }.coerceIn(0, max(0, size - 2))
        if (size < 2) return Place(xs[0], ys[0], floors[0])
        val t = if (at[i + 1] - at[i] < 1e-3f) 0f else ((d - at[i]) / (at[i + 1] - at[i])).coerceIn(0f, 1f)
        return Place(xs[i] + (xs[i + 1] - xs[i]) * t, ys[i] + (ys[i + 1] - ys[i]) * t, floors[i] + (floors[i + 1] - floors[i]) * t)
    }

    /** Which way it leads there, degrees from north; a little ahead, so a corner is seen before it comes. */
    fun heading(d: Float): Float? {
        val a = place(d); val b = place(min(d + 9f, long))
        // The last steps aside to the machine turn nobody around.
        if (hypot(b.x - a.x, b.y - a.y) < 4f) return null
        return (Math.toDegrees(kotlin.math.atan2((b.x - a.x).toDouble(), (b.y - a.y).toDouble()))).toFloat()
    }

    /** The distance at which it passes a place, not before [after]. */
    fun near(floor: Float, x: Float, y: Float, after: Float = 0f): Float = xs.indices.filter { floors[it] == floor && at[it] >= after }.minByOrNull { hypot(xs[it] - x, ys[it] - y) }?.let { at[it] } ?: after

    /** Where a way between floors that begins at [d] ends. */
    fun landing(d: Float): Float { val i = at.indexOfLast { it <= d }; return (i + 1 until size).firstOrNull { floors[it] != floors[i] }?.let { at[it] } ?: d }

    /** Corners as x, y and floor, for fitting it into the screen. */
    fun corners() = FloatArray(size * 3) { i -> when (i % 3) { 0 -> xs[i / 3]; 1 -> ys[i / 3]; else -> floors[i / 3] } }
}

/** A machine or a mark drawn over the model. */
class Flag(val name: String, val x: Float, val y: Float, val floor: Int, /** Stands with its lower edge on the place instead of over it. */ val pin: Boolean = false, val id: String? = null, /** Metres over the floor: on the roof of a room, not under it. */ val up: Float = if (pin) 0f else 1f)

/** Everything about one frame except the building. */
class MallLook(
    val pose: Pose, val cx: Float, val cy: Float, val height: Float, val width: Float,
    /** The floor in front, by its place in the list; between two while one changes to the other. */
    val floor: Float,
    /** 0: all floors stand apart, 1: only the one in front. */
    val solo: Float,
    /** Metres between floors. */
    val gap: Float,
    /** The rooms to light up, and in what colour. */
    val target: MallRoom?, val picked: MallRoom?, val hue: Color,
    val trail: Trail?, /** How much of it is drawn. */ val drawn: Float, val walker: Float?,
    val flags: List<Flag>, val names: Boolean = true,
)

/** The building, ready to draw. Making it belongs on a background thread. */
class MallModel(val walk: MallWalk) {
    val plan = walk.plan
    val levels = plan.floors.map { it.level }

    /** One room; [p] are its corners in metres against the clock. */
    private class Block(val room: MallRoom, val p: FloatArray, val tri: IntArray, val high: Float, /** How much light each wall gets. */ val lit: FloatArray, val x: Float, val y: Float, val area: Float)
    private class Storey(val blocks: List<Block>, val plates: List<FloatArray>)

    /** Where a floor lies on the screen: its left, top, right and bottom. The eye must be aimed. */
    internal fun spread(floor: Int, look: MallLook): RectF {
        val r = RectF(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE); val z = z(floor.toFloat(), look)
        for (p in storeys[floor].plates) for (i in p.indices step 2) { eye.see(p[i], p[i + 1], z); r.set(min(r.left, eye.x), min(r.top, eye.y), max(r.right, eye.x), max(r.bottom, eye.y)) }
        return r
    }

    /** Metres from the floor to the roof of a room. */
    fun high(r: MallRoom) = if (r.stand) 1.3f else if (r.kind == RoomKind.LIFT) 5.5f else 4f

    private fun metres(p: IntArray) = FloatArray(p.size) { p[it] / 10f }
    private val storeys = plan.floors.mapIndexed { n, f ->
        Storey(f.rooms.mapNotNull { r ->
            val s = r.shape.tidy(); if (s.size < 6) return@mapNotNull null
            val p = metres(s); var area = 0f
            for (i in p.indices step 2) { val k = (i + 2) % p.size; area += (p[i] * p[k + 1] - p[k] * p[i + 1]) / 2 }
            Block(r, p, s.triangles(), high(r), FloatArray(p.size / 2) { i ->
                val k = (i * 2 + 2) % p.size; val dx = p[k] - p[i * 2]; val dy = p[k + 1] - p[i * 2 + 1]; val long = max(hypot(dx, dy), 0.01f)
                // Light from the north-west, low enough to tell the sides of a corner apart.
                0.60f + 0.20f * ((dy / long) * -0.8f + (-dx / long) * -0.35f)
            }, r.middle[0] / 10f, r.middle[1] / 10f, area)
        }, walk.plates[n].map(::metres))
    }

    /** Those between two floors that are drawn; stairs to a platform next door would hang in the air. */
    private val joined = plan.links.filter { l -> val n = l.line.size; l.levels.withIndex().all { (i, v) -> val at = if (i == 0 || l.kind == LinkKind.LIFT) 0 else n - 2; levels.indexOf(v).let { it >= 0 && onFloor(it, l.line[at] / 10f, l.line[at + 1] / 10f) } } }

    /** Those of this building; the map knows doors of its neighbours too. */
    internal val doors = plan.doors.filter { walk.holds(it.x, it.y) }

    /** The box around all rooms. */
    val box: RectF = storeys.flatMap { it.blocks }.map { it.p }.let { all ->
        RectF(all.minOf { p -> p.filterIndexed { i, _ -> i % 2 == 0 }.min() }, all.minOf { p -> p.filterIndexed { i, _ -> i % 2 == 1 }.min() }, all.maxOf { p -> p.filterIndexed { i, _ -> i % 2 == 0 }.max() }, all.maxOf { p -> p.filterIndexed { i, _ -> i % 2 == 1 }.max() })
    }
    /** Corners of the outline of a floor as x, y and floor, for fitting it into the screen. */
    fun corners(floor: Int): FloatArray = storeys[floor].plates.flatMap { r -> r.indices.step(2).flatMap { listOf(r[it], r[it + 1], floor.toFloat()) } }.toFloatArray()

    fun roomAt(floor: Int, x: Float, y: Float): MallRoom? = storeys[floor].blocks.filter { it.room.kind != RoomKind.LIFT }.sortedBy { !it.room.stand }.firstOrNull { it.room.shape.holds((x * 10).toInt(), (y * 10).toInt()) }?.room
    fun onFloor(floor: Int, x: Float, y: Float) = storeys[floor].plates.count { r -> var c = false; var i = 0; var k = r.size - 2; while (i < r.size) { if ((r[i + 1] > y) != (r[k + 1] > y) && x < (r[k] - r[i]) * (y - r[i + 1]) / (r[k + 1] - r[i + 1]) + r[i]) c = !c; k = i; i += 2 }; c } % 2 == 1

    // --- drawing; buffers are kept from frame to frame
    val eye = Eye()
    private var verts = FloatArray(16_384); private var colors = IntArray(8_192); private var order = ShortArray(24_576); private var lines = FloatArray(16_384)
    private var nv = 0; private var ni = 0; private var nl = 0
    private var keys = LongArray(4_096)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val path = Path()

    private fun corner(x: Float, y: Float, color: Int): Int {
        if (nv * 2 + 2 > verts.size) { verts = verts.copyOf(verts.size * 2); colors = colors.copyOf(colors.size * 2) }
        verts[nv * 2] = x; verts[nv * 2 + 1] = y; colors[nv] = color
        return nv++
    }
    private fun index(v: Int) { if (ni == order.size) order = order.copyOf(order.size * 2); order[ni++] = v.toShort() }
    private fun flush(c: Canvas) {
        if (ni > 0) c.drawVertices(Canvas.VertexMode.TRIANGLES, nv * 2, verts, 0, null, 0, colors, 0, order, 0, ni, fill)
        nv = 0; ni = 0
    }
    private fun stroke(x1: Float, y1: Float, x2: Float, y2: Float) { if (nl + 4 > lines.size) lines = lines.copyOf(lines.size * 2); lines[nl++] = x1; lines[nl++] = y1; lines[nl++] = x2; lines[nl++] = y2 }
    private fun shade(c: Int, k: Float): Int = (c and 0xFF000000.toInt()) or (((c shr 16 and 255) * k).toInt() shl 16) or (((c shr 8 and 255) * k).toInt() shl 8) or ((c and 255) * k).toInt()

    /** Each floor has a hue of its own, a step away from the app's colour. */
    fun hue(floor: Int): Color = hues.getOrPut(Tok.accent.toArgb().toLong() shl 8 or floor.toLong()) { Hct.fromInt(Tok.accent.toArgb()).let { a -> Color(Hct.from((a.hue + levels[floor] * 42 + 360) % 360, max(a.chroma, 30.0), 80.0).toInt()) } }
    private val hues = HashMap<Long, Color>()

    fun z(floor: Float, look: MallLook) = (floor - look.floor) * look.gap
    /** Floors above lift off and vanish; those below sink out of sight. */
    fun seen(floor: Int, look: MallLook): Float {
        val d = floor - look.floor
        // Halfway between two floors one still sees both, or the model would blink.
        val alone = if (d >= 0) 1 - d * 1.2f else 1 + d
        return (1 + (alone - 1) * look.solo).coerceIn(0f, 1f)
    }

    fun draw(c: Canvas, look: MallLook, art: MallArt) {
        eye.aim(look.pose, look.cx, look.cy, look.height)
        for (f in storeys.indices) {
            val a = seen(f, look)
            if (a >= 0.02f) {
                val layer = if (a < 0.98f) c.saveLayerAlpha(0f, 0f, look.width, look.height, (a * 255).toInt()) else -1
                floor(c, f, look, art.density)
                if (layer >= 0) c.restoreToCount(layer)
            }
            // What leads up from here goes under the next floor.
            if (look.solo < 0.95f) shafts(c, f, look, art.density)
            look.trail?.let { climbs(c, it, f, look, art.density, 1f) }
        }
        look.trail?.let { climbs(c, it, null, look, art.density, 0.35f) }
        art.over(c, this, look)
    }

    private fun floor(c: Canvas, f: Int, look: MallLook, density: Float) {
        val s = storeys[f]; val z = z(f.toFloat(), look)
        val hue = hue(f)
        // Among all floors the one with the goal stands out.
        val goal = look.trail?.let { t -> t.floor(t.size - 1).toInt() == f || t.floor(0).toInt() == f } ?: (look.target == null || s.blocks.any { it.room === look.target })
        val dim = if (goal) 0f else 0.35f * (1 - look.solo)
        val ground = lerp(Tok.bgTop, lerp(Tok.control, hue, 0.10f), 1 - dim)
        val top = lerp(Tones.container(hue), Tok.bgTop, dim)
        val empty = lerp(top, ground, 0.55f)

        // The plate: its edge first, then its face.
        val under = shade(ground.toArgb(), 0.55f)
        for (r in s.plates) for (i in r.indices step 2) {
            val k = (i + 2) % r.size
            eye.see(r[i], r[i + 1], z - 0.9f); val ax = eye.x; val ay = eye.y; if (eye.depth <= eye.near) continue
            eye.see(r[k], r[k + 1], z - 0.9f); val bx = eye.x; val by = eye.y; if (eye.depth <= eye.near) continue
            eye.see(r[k], r[k + 1], z); val tx = eye.x; val ty = eye.y
            eye.see(r[i], r[i + 1], z)
            if ((bx - ax) * (eye.y - ay) - (by - ay) * (eye.x - ax) >= 0) continue
            val v = corner(ax, ay, under); corner(bx, by, under); corner(tx, ty, under); corner(eye.x, eye.y, under)
            index(v); index(v + 1); index(v + 2); index(v); index(v + 2); index(v + 3)
        }
        flush(c)
        path.rewind(); path.fillType = Path.FillType.EVEN_ODD
        for (r in s.plates) { for (i in r.indices step 2) { eye.see(r[i], r[i + 1], z); if (i == 0) path.moveTo(eye.x, eye.y) else path.lineTo(eye.x, eye.y) }; path.close() }
        fill.color = ground.toArgb(); c.drawPath(path, fill)
        line.pathEffect = null; line.strokeWidth = density; line.color = lerp(ground, hue, 0.35f).toArgb(); c.drawPath(path, line)

        // Rooms darken the floor around them a little, which seats them on it.
        path.rewind()
        for (b in s.blocks) if (!b.room.stand) {
            var open = false
            for (i in b.p.indices step 2) { eye.see(b.p[i], b.p[i + 1], z); if (eye.depth <= eye.near) { open = false; continue }; if (open) path.lineTo(eye.x, eye.y) else path.moveTo(eye.x, eye.y); open = true }
        }
        // As one stroke: laid over each other the corners would come out as dots.
        line.color = Color.Black.copy(alpha = 0.2f).toArgb(); line.strokeWidth = min(2.6f * look.pose.scale, 14 * density)
        c.drawPath(path, line)

        look.trail?.let { trail(c, it, look, density, f, 1f) }

        // Walls from the far ones to the near ones, then roofs: all rooms are equally high, so no wall hides a roof behind it.
        var n = 0
        val starts = ArrayList<IntArray>(1_024)
        nl = 0
        fun colour(b: Block): Color = when {
            b.room === look.target -> look.hue
            b.room === look.picked -> lerp(top, Tok.text, 0.45f)
            b.room.kind == RoomKind.LIFT || b.room.kind == RoomKind.TOILET -> lerp(Tok.control, Tok.text3, 0.35f).let { lerp(it, Tok.bgTop, dim) }
            b.room.name.isEmpty() -> empty
            b.room.kind == RoomKind.BANK -> lerp(top, Color.White, 0.16f)
            b.room.kind == RoomKind.FOOD -> lerp(top, FOOD, 0.22f)
            b.room.kind == RoomKind.CARE -> lerp(top, CARE, 0.16f)
            else -> top
        }
        val faces = arrayOfNulls<IntArray>(s.blocks.size)
        s.blocks.forEachIndexed { at, b ->
            val p = b.p; val count = p.size / 2
            val face = colour(b).toArgb()
            // First its corners at the top, kept for the roof.
            var hidden = false
            val roof = nv
            for (i in 0 until count) { eye.see(p[i * 2], p[i * 2 + 1], z + b.high); if (eye.depth <= eye.near) hidden = true; corner(eye.x, eye.y, face) }
            if (hidden) { nv = roof; return@forEachIndexed }
            faces[at] = intArrayOf(roof)
            for (i in 0 until count) {
                val k = (i + 1) % count
                eye.see(p[i * 2], p[i * 2 + 1], z); val ax = eye.x; val ay = eye.y; val d = eye.depth
                eye.see(p[k * 2], p[k * 2 + 1], z)
                val tx = verts[(roof + i) * 2]; val ty = verts[(roof + i) * 2 + 1]
                if ((eye.x - ax) * (ty - ay) - (eye.y - ay) * (tx - ax) >= 0) continue
                val col = shade(face, b.lit[i]); val low = shade(face, b.lit[i] * 0.78f)
                val v = corner(ax, ay, low); corner(eye.x, eye.y, low); corner(verts[(roof + k) * 2], verts[(roof + k) * 2 + 1], col); corner(tx, ty, col)
                if (n == keys.size) keys = keys.copyOf(n * 2)
                keys[n++] = key((d + eye.depth) / 2, starts.size); starts += intArrayOf(v)
            }
            if (b.room.stand) { if (n == keys.size) keys = keys.copyOf(n * 2); eye.see(b.x, b.y, z + b.high); keys[n++] = key(eye.depth, starts.size); starts += intArrayOf(roof, at) }
        }
        keys.sort(0, n)
        for (i in n - 1 downTo 0) {
            val w = starts[(keys[i] and 0xFFFFF).toInt()]; val v = w[0]
            if (w.size == 1) { index(v); index(v + 1); index(v + 2); index(v); index(v + 2); index(v + 3) } else for (t in s.blocks[w[1]].tri) index(v + t)
        }
        s.blocks.forEachIndexed { at, b ->
            if (b.room.stand) return@forEachIndexed
            val v = faces[at]?.get(0) ?: return@forEachIndexed
            for (t in b.tri) index(v + t)
            val count = b.p.size / 2
            for (i in 0 until count) { val k = (i + 1) % count; stroke(verts[(v + i) * 2], verts[(v + i) * 2 + 1], verts[(v + k) * 2], verts[(v + k) * 2 + 1]) }
        }
        flush(c)
        line.strokeWidth = density * 1.1f; line.color = lerp(top, hue, 0.38f).toArgb(); c.drawLines(lines, 0, nl, line)
        // Walls do not hide the way, they only mute it.
        look.trail?.let { trail(c, it, look, density, f, 0.38f) }
    }

    private fun key(depth: Float, at: Int): Long = ((depth * 16).toLong().coerceAtLeast(0) shl 20) or at.toLong()

    /** Stairs, escalators and lifts as threads up from [lower]. */
    private fun shafts(c: Canvas, lower: Int, look: MallLook, density: Float) {
        nl = 0
        for (l in joined) for (n in 1 until l.levels.size) {
            val a = levels.indexOf(l.levels[n - 1]); val b = levels.indexOf(l.levels[n]); if (a != lower || b < 0) continue
            val last = if (l.kind == LinkKind.LIFT) 0 else l.line.size - 2
            eye.see(l.line[0] / 10f, l.line[1] / 10f, z(a.toFloat(), look)); val x = eye.x; val y = eye.y
            eye.see(l.line[last] / 10f, l.line[last + 1] / 10f, z(b.toFloat(), look)); stroke(x, y, eye.x, eye.y)
        }
        line.pathEffect = null; line.color = Tok.text.copy(alpha = 0.22f * (1 - look.solo)).toArgb(); line.strokeWidth = 1.5f * density
        c.drawLines(lines, 0, nl, line)
    }

    private fun thick(look: MallLook, density: Float) = (1.9f * look.pose.scale).coerceIn(4 * density, 8 * density)

    /** Paints what is in [path] as a piece of the way; below full [alpha] only the way itself, over what hides it. */
    private fun paint(c: Canvas, look: MallLook, density: Float, alpha: Float, ghost: Boolean) {
        val thick = thick(look, density)
        if (!ghost) { line.strokeWidth = thick + 4.5f * density; line.color = Tok.bgTop.copy(alpha = 0.8f * alpha).toArgb(); c.drawPath(path, line) }
        line.strokeWidth = thick; line.color = look.hue.copy(alpha = alpha).toArgb(); c.drawPath(path, line)
    }

    /** The part of a way that lies on [floor]. */
    private fun trail(c: Canvas, t: Trail, look: MallLook, density: Float, floor: Int, alpha: Float) {
        val end = t.long * look.drawn; val z = z(floor.toFloat(), look) + 0.2f
        path.rewind(); path.fillType = Path.FillType.WINDING
        var open = false
        for (i in 1 until t.size) {
            if (t.at(i - 1) >= end) break
            if (t.floor(i) != t.floor(i - 1) || t.floor(i).toInt() != floor) { open = false; continue }
            val cut = if (t.at(i) > end) (end - t.at(i - 1)) / (t.at(i) - t.at(i - 1)) else 1f
            // A piece behind the camera would come out upside down.
            if (!open) { eye.see(t.x(i - 1), t.y(i - 1), z); if (eye.depth <= eye.near) continue; path.moveTo(eye.x, eye.y); open = true }
            eye.see(t.x(i - 1) + (t.x(i) - t.x(i - 1)) * cut, t.y(i - 1) + (t.y(i) - t.y(i - 1)) * cut, z)
            if (eye.depth <= eye.near) { open = false; continue }
            path.lineTo(eye.x, eye.y)
        }
        if (path.isEmpty) return
        line.pathEffect = CornerPathEffect(3f * look.pose.scale)
        paint(c, look, density, alpha, ghost = alpha < 1f)
        line.pathEffect = null
    }

    /** The parts of a way between floors: those up from [lower], or all of them. */
    private fun climbs(c: Canvas, t: Trail, lower: Int?, look: MallLook, density: Float, alpha: Float) {
        val end = t.long * look.drawn
        line.pathEffect = null
        for (i in 1 until t.size) {
            val a = t.floor(i - 1); val b = t.floor(i)
            if (t.at(i - 1) >= end) break
            if (a == b || lower != null && min(a, b).toInt() != lower) continue
            val shown = max(1 - look.solo, 1 - min(abs(a - look.floor), abs(b - look.floor)) * 2)
            if (shown < 0.02f) continue
            val cut = ((end - t.at(i - 1)) / (t.at(i) - t.at(i - 1))).coerceAtMost(1f)
            path.rewind()
            eye.see(t.x(i - 1), t.y(i - 1), z(a, look) + 0.2f); if (eye.depth <= eye.near) continue; path.moveTo(eye.x, eye.y)
            eye.see(t.x(i - 1) + (t.x(i) - t.x(i - 1)) * cut, t.y(i - 1) + (t.y(i) - t.y(i - 1)) * cut, z(a + (b - a) * cut, look) + 0.2f); if (eye.depth <= eye.near) continue; path.lineTo(eye.x, eye.y)
            paint(c, look, density, alpha * shown, ghost = lower == null)
        }
    }

    /** Names worth trying on a floor, the largest rooms first. */
    internal class Name(val room: MallRoom, val x: Float, val y: Float, val high: Float, val wide: Float, val area: Float)
    internal val names: List<List<Name>> = storeys.map { s -> s.blocks.filter { it.room.name.isNotEmpty() || it.room.kind == RoomKind.TOILET }.map { Name(it.room, it.x, it.y, it.high, sqrt(it.area) * 1.25f, it.area) }.sortedByDescending { it.area } }

    private companion object {
        val FOOD = Color(0xFFE08A4A)
        val CARE = Color(0xFFD070B0)
    }
}

/** Letters, signs and pins over the model. Remembers which names are out, so they fade instead of blinking. */
class MallArt(context: Context) {
    val density = context.resources.displayMetrics.density
    private val scaled = context.resources.displayMetrics.scaledDensity
    private val pictures = MapArt(context)
    private val kept = HashMap<String, Bitmap?>()
    private fun picture(name: String) = kept.getOrPut(name) { pictures.draw(name) }
    private val letters = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = ResourcesCompat.getFont(context, R.font.sans_flex)!!; fontVariationSettings = "'wght' 700, 'ROND' 60"; textAlign = Paint.Align.CENTER; strokeJoin = Paint.Join.ROUND }
    private val symbols = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = ResourcesCompat.getFont(context, R.font.symbols)!!; fontVariationSettings = "'FILL' 1, 'wght' 500"; textAlign = Paint.Align.CENTER }
    private val plain = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val widths = HashMap<String, Float>()
    private val shown = HashMap<MallRoom, Float>()
    /** How far below the middle of its room each name stands, dp. */
    private val aside = HashMap<MallRoom, Float>()
    private var last = 0L
    /** Some name is still coming or going. */
    var moving = false; private set
    private val taken = ArrayList<RectF>()
    private fun free(r: RectF) = taken.none { RectF.intersects(it, r) }

    fun over(c: Canvas, m: MallModel, look: MallLook) {
        val now = System.nanoTime(); val dt = ((now - last) / 1e9f).coerceIn(0f, 0.05f); last = now
        taken.clear(); moving = false
        val eye = m.eye; val d = density
        // Signs take their places first, names go around them.
        class Put(val flag: Flag, val x: Float, val y: Float, val picture: Bitmap, val size: Float, val alpha: Float)
        val puts = look.flags.sortedBy { !it.pin }.mapNotNull { f ->
            val a = m.seen(f.floor, look); if (a < 0.05f) return@mapNotNull null
            eye.see(f.x, f.y, m.z(f.floor.toFloat(), look) + f.up); if (eye.depth <= eye.near) return@mapNotNull null
            val b = picture(f.name) ?: return@mapNotNull null
            val size = if (f.pin) 1f else (0.45f + look.pose.scale / d * 0.11f).coerceIn(0.5f, 0.85f)
            val w = b.width * size; val h = b.height * size
            taken += if (f.pin) RectF(eye.x - w * 0.36f, eye.y - h * 0.95f, eye.x + w * 0.36f, eye.y) else RectF(eye.x - w / 2, eye.y - h / 2, eye.x + w / 2, eye.y + h / 2)
            Put(f, eye.x, eye.y, b, size, a)
        }
        val front = Math.round(look.floor)
        // Names belong to the floor in front, and only once it stands alone or is read from close by.
        val say = look.names && (look.solo > 0.6f || m.levels.size == 1) && abs(look.floor - front) < 0.12f
        val near = look.pose.scale / d
        if (say) links(c, m, look, front, near)
        val names = m.names[front]
        val size = (10.5f + near * 0.35f).coerceAtMost(13.5f) * scaled
        letters.textSize = size
        val want = HashSet<MallRoom>()
        if (say) for (n in names) {
            val special = n.room === look.picked || n.room === look.target
            // The pin stands where the name would be.
            if (n.room.name.isEmpty() || n.room === look.target && look.flags.any { it.pin }) continue
            val wide = widths.getOrPut(n.room.name) { letters.textSize = 100f; letters.measureText(n.room.name) / 100f }.also { letters.textSize = size } * size
            // A little longer than the room is fine, as long as nothing else is there.
            if (!special && wide > n.wide * look.pose.scale * 1.35f + 6 * d) continue
            eye.see(n.x, n.y, m.z(front.toFloat(), look) + n.high)
            if (eye.depth <= eye.near || eye.x < -wide || eye.x > look.width + wide || eye.y < 0 || eye.y > look.height) continue
            val x = eye.x; val y = eye.y
            fun box(by: Float) = RectF(x - wide / 2 - 3 * d, y + by * d - size * 0.7f, x + wide / 2 + 3 * d, y + by * d + size * 0.6f)
            // A machine in the middle of a large shop moves its name aside, not away.
            fun fits(by: Float) = free(box(by)) && (by == 0f || eye.touch(x, y + by * d, m.z(front.toFloat(), look) + n.high)?.let { n.room.shape.holds((it.first * 10).toInt(), (it.second * 10).toInt()) } == true)
            val before = aside[n.room]
            val by = if (special) 0f else before?.takeIf(::fits) ?: ASIDE.firstOrNull(::fits) ?: continue
            if (by != before) { aside[n.room] = by; if (before != null) shown.remove(n.room) }
            taken += box(by); want += n.room
        }
        for (n in names) {
            val to = if (n.room in want) 1f else 0f
            val before = shown[n.room] ?: 0f
            if (to == before && to == 0f) continue
            val a = if (to > before) min(to, before + dt * 6) else max(to, before - dt * 9)
            if (a != to) moving = true
            if (a == 0f) shown.remove(n.room) else shown[n.room] = a
            if (a <= 0f) continue
            eye.see(n.x, n.y, m.z(front.toFloat(), look) + n.high)
            val special = n.room === look.target
            val base = eye.y + (aside[n.room] ?: 0f) * d - (letters.ascent() + letters.descent()) / 2
            if (!special) { letters.style = Paint.Style.STROKE; letters.strokeWidth = 2.6f * d; letters.color = Tok.bgTop.copy(alpha = 0.62f * a).toArgb(); c.drawText(n.room.name, eye.x, base, letters) }
            letters.style = Paint.Style.FILL; letters.color = (if (special) Tones.on(look.hue) else Tok.text).copy(alpha = a).toArgb()
            c.drawText(n.room.name, eye.x, base, letters)
        }
        for (floor in shown.keys.filter { r -> names.none { it.room === r } }) shown.remove(floor)
        for (p in puts.asReversed()) {
            plain.alpha = (p.alpha * 255).toInt()
            val w = p.picture.width * p.size; val h = p.picture.height * p.size
            c.drawBitmap(p.picture, null, if (p.flag.pin) RectF(p.x - w / 2, p.y - h + MapArt.PIN_FOOT * d, p.x + w / 2, p.y + MapArt.PIN_FOOT * d) else RectF(p.x - w / 2, p.y - h / 2, p.x + w / 2, p.y + h / 2), plain)
        }
        if (look.names && m.levels.size > 1) storeys(c, m, look)
        look.walker?.let { at ->
            val t = look.trail ?: return@let
            val w = t.place(at); eye.see(w.x, w.y, m.z(w.floor, look) + 0.5f)
            val b = picture("walker")!!; plain.alpha = 255
            c.drawBitmap(b, eye.x - b.width / 2f, eye.y - b.height / 2f, plain)
        }
    }

    private val corners = HashMap<Int, Int>()
    private val fresh = HashMap<Int, Float>()

    /** While the floors stand apart each has its name beside it, in the first corner around it that nothing covers. */
    private fun storeys(c: Canvas, m: MallModel, look: MallLook) {
        val part = 1 - look.solo * 2; if (part <= 0f) { fresh.clear(); return }
        val d = density
        letters.textSize = 13f * scaled
        for (f in m.levels.indices) {
            val word = levelWords(m.levels[f]); val wide = letters.measureText(word) + 8 * d; val high = 24 * d
            val on = m.spread(f, look)
            fun corner(i: Int): RectF {
                val x = (if (i % 2 == 0) on.right - wide else on.left).coerceIn(6 * d, max(6 * d, look.width - wide - 6 * d)); val y = if (i < 2) on.top else on.bottom - high
                return RectF(x, y, x + wide, y + high)
            }
            fun open(r: RectF) = free(r) && m.levels.indices.none { o ->
                (0..8).any { k -> m.eye.touch(r.left + r.width() * (k % 3) / 2, r.top + r.height() * (k / 3) / 2, m.z(o.toFloat(), look) + 2f)?.let { m.onFloor(o, it.first, it.second) } == true }
            }
            val before = corners[f]
            val now = before?.takeIf { open(corner(it)) } ?: (0..3).firstOrNull { open(corner(it)) }
            if (now != before) { if (now == null) corners.remove(f) else corners[f] = now; fresh[f] = 0f }
            if (now == null) continue
            val a = min(1f, (fresh[f] ?: 0f) + 0.09f); fresh[f] = a
            if (a < 1f) moving = true
            val r = corner(now); taken += r
            letters.style = Paint.Style.FILL; letters.color = m.hue(f).copy(alpha = a * part).toArgb()
            c.drawText(word, r.centerX(), r.centerY() - (letters.ascent() + letters.descent()) / 2, letters)
        }
    }

    /** Small signs where one changes floors, and at toilets. */
    private fun links(c: Canvas, m: MallModel, look: MallLook, front: Int, near: Float) {
        if (near < 1.1f) return
        val r = 9.5f * density
        fun sign(glyph: String, x: Float, y: Float, z: Float) {
            m.eye.see(x, y, m.z(front.toFloat(), look) + z)
            if (m.eye.depth <= m.eye.near) return
            val box = RectF(m.eye.x - r, m.eye.y - r, m.eye.x + r, m.eye.y + r)
            if (!free(box)) return
            taken += box
            plain.color = Tok.sheet.toArgb(); c.drawCircle(m.eye.x, m.eye.y, r, plain)
            symbols.color = Tok.text.toArgb(); symbols.textSize = r * 1.4f
            c.drawText(String(Character.toChars(IconCatalog.codepoint(glyph)!!)), m.eye.x, m.eye.y + r * 0.7f, symbols)
        }
        val level = m.levels[front]
        for (l in m.plan.links) if (level in l.levels) {
            val i = if (l.kind == LinkKind.LIFT || l.levels[0] == level) 0 else l.line.size - 2
            if (m.onFloor(front, l.line[i] / 10f, l.line[i + 1] / 10f)) sign(when (l.kind) { LinkKind.STAIRS -> "stairs"; LinkKind.ESCALATOR -> "escalator"; LinkKind.LIFT -> "elevator" }, l.line[i] / 10f, l.line[i + 1] / 10f, if (l.kind == LinkKind.LIFT) 5.5f else 0.5f)
        }
        for (d in m.doors) if (d.level == level) sign("door_open", d.x / 10f, d.y / 10f, 0.5f)
        for (n in m.names[front]) if (n.room.kind == RoomKind.TOILET) sign("wc", n.x, n.y, n.high)
    }

    private companion object { val ASIDE = listOf(0f, 26f, -26f, 46f, -46f) }

    /** The machine under a finger. */
    fun flagAt(m: MallModel, look: MallLook, x: Float, y: Float): Flag? = look.also { m.eye.aim(it.pose, it.cx, it.cy, it.height) }.flags.filter { it.id != null && m.seen(it.floor, look) > 0.5f }.map { f ->
        m.eye.see(f.x, f.y, m.z(f.floor.toFloat(), look) + f.up); f to hypot(m.eye.x - x, m.eye.y - (if (f.pin) 32 * density else 0f) - y)
    }.minByOrNull { it.second }?.takeIf { it.second < 26 * density }?.first
}
