@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.cash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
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
import tend.core.IconCatalog
import tend.core.cash.Fee

/** How a machine is drawn everywhere: by what it costs, never by colour alone. */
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

    /** The name says what to draw: "dot:FREE", "dim:PAID", "c:FREE:120", "pill:FREE:4 min", "pin:PAID", "me", "cone", "from", "to". */
    fun draw(name: String): Bitmap? {
        val p = name.split(":", limit = 3)
        return when (p[0]) {
            "dot" -> dot(Look.valueOf(p[1]), dim = false)
            "dim" -> dot(Look.valueOf(p[1]), dim = true)
            "c" -> cluster(p[2], Look.valueOf(p[1]).color)
            "pill" -> pill(p[2], Look.valueOf(p[1]))
            "pin" -> pin(Look.valueOf(p[1]))
            "me" -> me()
            "cone" -> cone()
            "from" -> flag("location_on", Tok.accent)
            "to" -> flag("flag", Tok.tertiary)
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

    private fun dot(look: Look, dim: Boolean) = bitmap(34f, 34f) { c ->
        val fill = if (dim) Tones.container(look.color) else look.color
        c.shape(MaterialShapes.Cookie9Sided, 17f, 17f, 33f, ink(edge))
        c.shape(MaterialShapes.Cookie9Sided, 17f, 17f, 28f, ink(fill.toArgb()))
        c.glyph(look.glyph, 17f, 17f, 16f, (if (dim) Tones.onContainer(look.color) else look.color.onTone).toArgb())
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
        return bitmap(w + 4, 34f) { c ->
            val tail = Path().apply { moveTo(w / 2 - 4, 27f); lineTo(w / 2 + 2, 33f); lineTo(w / 2 + 8, 27f); close() }
            c.drawRoundRect(RectF(0f, 0f, w + 4, 29f), 14.5f, 14.5f, ink(edge)); c.drawPath(tail, ink(edge))
            c.drawRoundRect(RectF(2f, 2f, w + 2, 27f), 12.5f, 12.5f, ink(look.color.toArgb()))
            c.centred(label, w / 2 + 2, 14.5f, p)
        }
    }

    private fun pin(look: Look) = bitmap(60f, 72f) { c ->
        val body = Path().apply { addCircle(30f, 28f, 26f, Path.Direction.CW); moveTo(14f, 46f); quadTo(27f, 58f, 30f, 70f); quadTo(33f, 58f, 46f, 46f); close() }
        c.drawPath(body, ink(edge))
        val inner = Path().apply { addCircle(30f, 28f, 23f, Path.Direction.CW); moveTo(17f, 46f); quadTo(28f, 56f, 30f, 65f); quadTo(32f, 56f, 43f, 46f); close() }
        c.drawPath(inner, ink(look.color.toArgb()))
        c.shape(MaterialShapes.Cookie9Sided, 30f, 28f, 36f, ink(look.color.onTone.toArgb()))
        c.glyph(look.glyph, 30f, 28f, 21f, look.color.toArgb())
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
}
