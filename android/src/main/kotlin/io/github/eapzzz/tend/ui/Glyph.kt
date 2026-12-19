package io.github.eapzzz.tend.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.R
import tend.core.IconCatalog

private val Symbols = FontFamily(Font(R.font.symbols))

/** A Material Symbols Rounded icon by name, drawn from the bundled subset; unknown names draw a circle. */
@Composable
fun Glyph(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
    contentDescription: String? = null,
) {
    val cp = IconCatalog.codepoint(name) ?: IconCatalog.codepoint("circle")!!
    val sp = with(LocalDensity.current) { size.toSp() }
    Text(
        String(Character.toChars(cp)),
        modifier.size(size).then(
            if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier.clearAndSetSemantics {},
        ),
        color = tint,
        style = TextStyle(
            fontFamily = Symbols, fontSize = sp, lineHeight = sp, textAlign = TextAlign.Center,
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
        ),
    )
}
