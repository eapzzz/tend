package io.github.eapzzz.tend.notify

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.core.content.res.ResourcesCompat
import androidx.graphics.shapes.toPath
import com.materialkolor.palettes.TonalPalette
import io.github.eapzzz.tend.R
import tend.core.IconCatalog
import tend.core.Palette
import tend.core.Task

/** The app's shapes and symbols as bitmaps, for notifications, widgets and launcher shortcuts. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object Badges {
    private var symbols: Typeface? = null
    private var letters: Typeface? = null

    /** A task's icon: its symbol (or first letter) on a disc in its colour, or on a cookie shape. */
    fun icon(context: Context, t: Task, px: Int, quiet: Boolean = false, cookie: Boolean = false): Bitmap {
        val tones = TonalPalette.fromInt(Palette.argb[Palette.key(t.color) ?: Palette.DEFAULT]!!.toInt())
        val disc = if (quiet) tones.tone(30) else tones.tone(80)
        val ink = if (quiet) tones.tone(90) else tones.tone(20)
        val glyph = (t.icon ?: IconCatalog.guess(t.title))?.let(IconCatalog::codepoint)
        return shape(px, disc, cookie) { c, p ->
            p.color = ink
            if (glyph != null) return@shape symbol(context, c, p, glyph, px, 0.56f)
            p.typeface = letters ?: ResourcesCompat.getFont(context, R.font.sans_flex)!!.also { letters = it }
            p.fontVariationSettings = "'wght' 900, 'ROND' 100"
            p.textSize = px * 0.5f
            p.textAlign = Paint.Align.CENTER
            val letter = t.title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "•"
            val fm = p.fontMetrics
            c.drawText(letter, px / 2f, px / 2f - (fm.ascent + fm.descent) / 2f, p)
        }
    }

    /** One of the app's symbols on a cookie shape; [square] fills the whole bitmap for adaptive icons. */
    fun symbol(context: Context, name: String, px: Int, disc: Int, ink: Int, square: Boolean = false): Bitmap = shape(px, disc, cookie = true, square) { c, p ->
        p.color = ink
        symbol(context, c, p, IconCatalog.codepoint(name)!!, px, if (square) 0.36f else 0.5f)
    }

    /** The check of a task row: a ring, or a filled cookie with a tick once it is done. */
    fun check(context: Context, px: Int, color: Int, ink: Int, done: Boolean): Bitmap =
        if (done) shape(px, color, cookie = true) { c, p -> p.color = ink; symbol(context, c, p, IconCatalog.codepoint("check")!!, px, 0.6f) }
        else Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { b ->
            val w = px * 0.1f
            Canvas(b).drawCircle(px / 2f, px / 2f, px / 2f - w, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w; this.color = color })
        }

    private fun shape(px: Int, color: Int, cookie: Boolean, square: Boolean = false, draw: (Canvas, Paint) -> Unit): Bitmap {
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        when {
            square -> c.drawColor(color)
            cookie -> c.drawPath(MaterialShapes.Cookie9Sided.toPath().apply { transform(Matrix().apply { setScale(px.toFloat(), px.toFloat()) }) }, p)
            else -> c.drawCircle(px / 2f, px / 2f, px / 2f, p)
        }
        draw(c, p)
        return b
    }

    private fun symbol(context: Context, c: Canvas, p: Paint, glyph: Int, px: Int, part: Float) {
        p.typeface = symbols ?: ResourcesCompat.getFont(context, R.font.symbols)!!.also { symbols = it }
        p.fontVariationSettings = "'FILL' 1, 'wght' 600"
        val s = px * part
        p.textSize = s
        // The icon font's em is the symbol's square, sitting on the baseline.
        c.drawText(String(Character.toChars(glyph)), (px - s) / 2f, (px + s) / 2f, p)
    }
}
