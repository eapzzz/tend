package io.github.eapzzz.tend.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import io.github.eapzzz.tend.R
import tend.core.IconCatalog
import tend.core.Task

/** One paint per fill step and weight; the variable icon font draws any of them. */
private object GlyphPaints {
    private var face: Typeface? = null
    private val paints = HashMap<Int, Paint>()

    fun get(context: android.content.Context, fill: Float, weight: Int): Paint {
        val f = face ?: ResourcesCompat.getFont(context, R.font.symbols)!!.also { face = it }
        val step = (fill.coerceIn(0f, 1f) * 10).toInt()
        return paints.getOrPut(step * 10_000 + weight) {
            Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = f; fontVariationSettings = "'FILL' ${step / 10f}, 'wght' $weight" }
        }
    }
}

/**
 * A Material Symbols Rounded icon by name, drawn by hand into its exact square so it is always
 * centred (the font's own metrics are not). [fill] 0 is the outline, 1 the filled form.
 */
@Composable
fun Glyph(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
    contentDescription: String? = null,
    fill: Float = 1f,
    weight: Int = 500,
) {
    val cp = IconCatalog.codepoint(name) ?: IconCatalog.codepoint("circle")!!
    val text = remember(cp) { String(Character.toChars(cp)) }
    val context = LocalContext.current
    Box(
        modifier.size(size)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier.clearAndSetSemantics {})
            .drawBehind {
                val paint = GlyphPaints.get(context, fill, weight)
                val s = this.size.minDimension
                paint.textSize = s
                paint.color = tint.toArgb()
                // The font's em is the icon's 24-unit box, sitting on the baseline.
                drawIntoCanvas { it.nativeCanvas.drawText(text, (this.size.width - s) / 2f, (this.size.height + s) / 2f, paint) }
            },
    )
}

/** A task's icon, or its first letter when it has none: never a meaningless dot. */
@Composable
fun TaskGlyph(task: Task, glyph: String?, size: Dp, tint: Color, modifier: Modifier = Modifier) {
    val name = glyph?.takeIf { it != "circle" } ?: IconCatalog.guess(task.title)
    if (name != null) Glyph(name, modifier, size = size, tint = tint)
    else Box(modifier.size(size), contentAlignment = Alignment.Center) {
        val sp = with(LocalDensity.current) { (size * 0.78f).toSp() }
        Text(
            task.title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "•",
            style = TextStyle(fontFamily = Rounded, fontWeight = FontWeight(900), fontSize = sp, lineHeight = sp, textAlign = TextAlign.Center),
            color = tint,
        )
    }
}
