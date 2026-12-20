package io.github.eapzzz.tend.notify

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.materialkolor.palettes.TonalPalette
import io.github.eapzzz.tend.R
import tend.core.IconCatalog
import tend.core.Palette
import tend.core.Task

/** A task's icon as a bitmap for notifications: the symbol (or first letter) on a disc in its colour. */
object Badges {
    private var symbols: Typeface? = null
    private var letters: Typeface? = null

    fun icon(context: Context, t: Task, px: Int, quiet: Boolean = false): Bitmap {
        val argb = Palette.argb[Palette.key(t.color) ?: Palette.DEFAULT]!!.toInt()
        val tones = TonalPalette.fromInt(argb)
        val disc = if (quiet) tones.tone(30) else tones.tone(80)
        val ink = if (quiet) tones.tone(90) else tones.tone(20)
        val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = disc
        c.drawCircle(px / 2f, px / 2f, px / 2f, p)
        p.color = ink
        val glyph = (t.icon ?: IconCatalog.guess(t.title))?.let(IconCatalog::codepoint)
        if (glyph != null) {
            p.typeface = symbols ?: ResourcesCompat.getFont(context, R.font.symbols)!!.also { symbols = it }
            p.fontVariationSettings = "'FILL' 1, 'wght' 500"
            val s = px * 0.56f
            p.textSize = s
            // The icon font's em is the symbol's square, sitting on the baseline.
            c.drawText(String(Character.toChars(glyph)), (px - s) / 2f, (px + s) / 2f, p)
        } else {
            p.typeface = letters ?: ResourcesCompat.getFont(context, R.font.sans_flex)!!.also { letters = it }
            p.fontVariationSettings = "'wght' 900, 'ROND' 100"
            p.textSize = px * 0.5f
            p.textAlign = Paint.Align.CENTER
            val letter = t.title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "•"
            val fm = p.fontMetrics
            c.drawText(letter, px / 2f, px / 2f - (fm.ascent + fm.descent) / 2f, p)
        }
        return b
    }
}
