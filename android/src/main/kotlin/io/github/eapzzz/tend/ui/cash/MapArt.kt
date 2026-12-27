@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.cash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import io.github.eapzzz.tend.R
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.onTone
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import tend.core.IconCatalog
import tend.core.cash.Fee
import tend.core.cash.Op

/** What a machine costs: the ring around its sign, and the symbol next to the words. */
enum class Look(val glyph: String) {
    FREE("payments"), PAID("percent"), UNKNOWN("help");

    /** Mint for free, amber for a fee, grey for "nobody says". */
    val color: Color get() = when (this) {
        FREE -> Tones.fill(MINT, Tok.accent)
        PAID -> Tones.fill(AMBER, Tok.accent)
        UNKNOWN -> Tones.fill(Color(0xFF7A828C))
    }

    companion object {
        val MINT = Color(0xFF17B8A0)
        val AMBER = Color(0xFFF0A030)
        fun of(fee: Fee?) = if (fee == null) UNKNOWN else if (fee.free) FREE else PAID
    }
}

/** Pictures for the map, drawn once per name and kept by the map engine. */
class MapArt(private val context: Context) {
    private val d = context.resources.displayMetrics.density
    private val symbols: Typeface = ResourcesCompat.getFont(context, R.font.symbols)!!
    private val letters: Typeface = ResourcesCompat.getFont(context, R.font.sans_flex)!!
    private fun ink(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private val edge get() = MapStyle.land.toArgb()

    /** The name says what to draw: see [dotName] and [pinName], "c:FREE:120", "pill:FREE:4 min", "me", "cone", "from", "to", "door", "walker", "mall:Name". */
    fun draw(name: String): Bitmap? {
        if (name.startsWith("mall:")) return mall(name.removePrefix("mall:"))
        val p = name.split(":", limit = 3)
        return when (p[0]) {
            "dot" -> dot(Look.valueOf(p[1]), p[2], Op.DEPOSIT, dim = false)
            "dim" -> dot(Look.valueOf(p[1]), p[2], Op.DEPOSIT, dim = true)
            "atm" -> dot(Look.valueOf(p[1]), p[2], Op.WITHDRAW, dim = false)
            "atmdim" -> dot(Look.valueOf(p[1]), p[2], Op.WITHDRAW, dim = true)
            "c" -> cluster(p[2], Look.valueOf(p[1]).color)
            "pill" -> pill(p[2], Look.valueOf(p[1]))
            "pin" -> pin(Look.valueOf(p[1]), p[2])
            "me" -> me()
            "cone" -> cone()
            "from" -> flag("location_on", Tok.accent)
            "to" -> flag("flag", Tok.tertiary)
            "door" -> flag("door_open", Tok.accent)
            "walker" -> flag("directions_walk", Tok.text)
            else -> null
        }
    }

    private fun bitmap(w: Float, h: Float, draw: (Canvas) -> Unit): Bitmap = Bitmap.createBitmap((w * d).toInt(), (h * d).toInt(), Bitmap.Config.ARGB_8888).also { b ->
        b.density = context.resources.displayMetrics.densityDpi
        draw(Canvas(b).apply { scale(d, d) })
    }

    private fun Canvas.shape(shape: RoundedPolygon, cx: Float, cy: Float, size: Float, paint: Paint) =
        drawPath(shape.toPath().apply { transform(Matrix().apply { setScale(size, size); postTranslate(cx - size / 2, cy - size / 2) }) }, paint)

    private fun Canvas.glyph(name: String, cx: Float, cy: Float, size: Float, color: Int) {
        val p = ink(color).apply { typeface = symbols; fontVariationSettings = "'FILL' 1, 'wght' 600"; textSize = size }
        drawText(String(Character.toChars(IconCatalog.codepoint(name)!!)), cx - size / 2, cy + size / 2, p)
    }

    private fun text(size: Float, color: Int) = ink(color).apply { typeface = letters; fontVariationSettings = "'wght' 850, 'ROND' 100"; textSize = size; textAlign = Paint.Align.CENTER }
    private fun Canvas.centred(s: String, cx: Float, cy: Float, p: Paint) = p.fontMetrics.let { drawText(s, cx, cy - (it.ascent + it.descent) / 2, p) }

    /** The operator's sign in a circle. */
    private fun Canvas.sign(sign: String, cx: Float, cy: Float, size: Float, dim: Boolean = false) {
        val fade = if (dim) (DIM_ALPHA * 255).toInt() else 255
        // Read already about as small as it is drawn, or thin lines of a logo would break up.
        val mark = brand(sign)?.let { BitmapFactory.decodeResource(context.resources, it, BitmapFactory.Options().apply { inScaled = false; inSampleSize = (192 / (size * d)).toInt().coerceAtLeast(1) }) }
        if (mark == null) {
            drawCircle(cx, cy, size / 2, ink(android.graphics.Color.WHITE).apply { alpha = fade })
            return glyph(NO_BRAND, cx, cy, size * 0.62f, NO_BRAND_INK.toArgb())
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(mark, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(Matrix().apply { setScale(size / mark.width, size / mark.height); postTranslate(cx - size / 2, cy - size / 2) }) }
            if (dim) { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(DIM_SATURATION) }); alpha = fade }
        }
        drawCircle(cx, cy, size / 2, paint)
    }

    /** The sign says whose machine, the ring what it costs, a wavy edge that it takes cash in. */
    private fun dot(look: Look, sign: String, op: Op, dim: Boolean) = bitmap(40f, 40f) { c ->
        val ring = ink((if (dim) Tones.container(look.color) else look.color).toArgb())
        if (op == Op.DEPOSIT) { c.shape(MaterialShapes.Cookie9Sided, 20f, 20f, 39f, ink(edge)); c.shape(MaterialShapes.Cookie9Sided, 20f, 20f, 35f, ring) }
        else { c.drawCircle(20f, 20f, 17.5f, ink(edge)); c.drawCircle(20f, 20f, 15.5f, ring) }
        c.sign(sign, 20f, 20f, 25f, dim)
    }

    /** Machines too close to tell apart, in the colour of the cheapest. */
    private fun cluster(count: String, base: Color): Bitmap {
        val size = when (count.length) { 1 -> 38f; 2 -> 42f; 3 -> 48f; else -> 54f }
        return bitmap(size, size) { c ->
            c.shape(MaterialShapes.Cookie12Sided, size / 2, size / 2, size - 1, ink(edge))
            c.shape(MaterialShapes.Cookie12Sided, size / 2, size / 2, size - 5, ink(Tones.container(base).toArgb()))
            c.centred(count, size / 2, size / 2, text(if (count.length > 3) 13f else 15f, Tones.onContainer(base).toArgb()))
        }
    }

    /** The walking time above a machine. */
    private fun pill(label: String, look: Look): Bitmap {
        val p = text(13.5f, look.color.onTone.toArgb())
        val w = p.measureText(label) + 20
        return bitmap(w + 4, 29f) { c ->
            c.drawRoundRect(RectF(0f, 0f, w + 4, 29f), 14.5f, 14.5f, ink(edge))
            c.drawRoundRect(RectF(2f, 2f, w + 2, 27f), 12.5f, 12.5f, ink(look.color.toArgb()))
            c.centred(label, w / 2 + 2, 14.5f, p)
        }
    }

    /** A mall one can look into. */
    private fun mall(name: String): Bitmap {
        val short = if (name.length > 26) name.take(25).trimEnd() + "\u2026" else name
        val p = text(12.5f, Tok.text.toArgb())
        val w = p.measureText(short) + 40
        return bitmap(w + 4, 32f) { c ->
            c.drawRoundRect(RectF(0f, 0f, w + 4, 32f), 12f, 12f, ink(edge))
            c.drawRoundRect(RectF(2f, 2f, w + 2, 30f), 10f, 10f, ink(Tok.secondaryContainer.toArgb()))
            c.glyph("view_in_ar", 17f, 16f, 18f, Tok.accent.toArgb())
            p.textAlign = Paint.Align.LEFT
            c.centred(short, 30f, 16f, p)
        }
    }

    /** A drop hanging over the exact place: one outline all around, so the head and the tip cannot come apart. */
    private fun pin(look: Look, sign: String) = bitmap(68f, 80f + PIN_FOOT) { c ->
        val x = 34f; val y = 32f; val r = 24f; val tip = 80f
        // Where straight sides leave the circle without a corner.
        val a = acos(r / (tip - y))
        val turn = Math.toDegrees(a.toDouble()).toFloat()
        val body = Path().apply {
            arcTo(RectF(x - r, y - r, x + r, y + r), 90 + turn, 360 - 2 * turn, true)
            val sx = r * sin(a); val sy = y + r * cos(a)
            // The last tenth of each side bends into a round tip.
            lineTo(x + sx * 0.1f, tip - (tip - sy) * 0.1f)
            quadTo(x, tip, x - sx * 0.1f, tip - (tip - sy) * 0.1f)
            close()
        }
        val line = ink(edge).apply { style = Paint.Style.STROKE; strokeWidth = 5f; strokeJoin = Paint.Join.ROUND }
        // The walk ends in this spot instead of peeking out from behind the tip.
        c.drawCircle(x, tip, PIN_FOOT, ink(edge))
        c.drawPath(body, ink(edge).apply { setShadowLayer(4f, 0f, 1.5f, 0x73000000) })
        c.drawPath(body, line)
        c.drawPath(body, ink(look.color.toArgb()))
        c.sign(sign, x, y, 38f)
    }

    private fun me() = bitmap(26f, 26f) { c ->
        c.drawCircle(13f, 13f, 12.5f, ink(android.graphics.Color.WHITE))
        c.drawCircle(13f, 13f, 9f, ink(Tones.fill(Color(0xFF3D8BFF)).toArgb()))
    }

    private fun cone() = bitmap(76f, 76f) { c ->
        val blue = Tones.fill(Color(0xFF3D8BFF)).toArgb()
        val p = ink(blue).apply { shader = LinearGradient(38f, 38f, 38f, 2f, blue and 0x00FFFFFF or (0xB0 shl 24), blue and 0x00FFFFFF, Shader.TileMode.CLAMP) }
        c.drawPath(Path().apply { moveTo(38f, 38f); lineTo(18f, 4f); quadTo(38f, -4f, 58f, 4f); close() }, p)
    }

    private fun flag(glyph: String, color: Color) = bitmap(40f, 40f) { c ->
        c.drawCircle(20f, 20f, 19f, ink(edge))
        c.drawCircle(20f, 20f, 16.5f, ink(color.toArgb()))
        c.glyph(glyph, 20f, 20f, 20f, color.onTone.toArgb())
    }

    companion object {
        /** Room under the tip of the pin for its edge and shadow. */
        const val PIN_FOOT = 5f
        fun dotName(look: Look, sign: String, op: Op, dim: Boolean) = (if (op == Op.DEPOSIT) (if (dim) "dim" else "dot") else if (dim) "atmdim" else "atm") + ":${look.name}:$sign"
        fun pinName(look: Look, sign: String) = "pin:${look.name}:$sign"
    }
}
