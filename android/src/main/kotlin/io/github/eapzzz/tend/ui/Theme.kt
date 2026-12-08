package io.github.eapzzz.tend.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Dark graphite with a restrained sage accent (docs/design/direction.md). */
private val Graphite = darkColorScheme(
    primary = Color(0xFFB3D19F),
    onPrimary = Color(0xFF1D3617),
    primaryContainer = Color(0xFF34502A),
    onPrimaryContainer = Color(0xFFCFEDB9),
    secondary = Color(0xFFBCCBB0),
    onSecondary = Color(0xFF273421),
    secondaryContainer = Color(0xFF3B4A35),
    onSecondaryContainer = Color(0xFFD8E7CB),
    tertiary = Color(0xFFE8C08A),
    onTertiary = Color(0xFF432C05),
    tertiaryContainer = Color(0xFF5C421A),
    onTertiaryContainer = Color(0xFFFFDDB3),
    background = Color(0xFF121512),
    onBackground = Color(0xFFE2E8DE),
    surface = Color(0xFF121512),
    onSurface = Color(0xFFE2E8DE),
    surfaceVariant = Color(0xFF2A3128),
    onSurfaceVariant = Color(0xFFBAC4B5),
    surfaceContainerLowest = Color(0xFF0D100D),
    surfaceContainerLow = Color(0xFF171B17),
    surfaceContainer = Color(0xFF1B201B),
    surfaceContainerHigh = Color(0xFF222822),
    surfaceContainerHighest = Color(0xFF2C332C),
    outline = Color(0xFF8B9486),
    outlineVariant = Color(0xFF3F483D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

/** Priority 1–4 as in Todoist; 4 means "no priority". Never the only signal: rows also say "p1". */
fun priorityColor(p: Int): Color = when (p) {
    1 -> Color(0xFFFF8A80)
    2 -> Color(0xFFFFB86B)
    3 -> Color(0xFF8AB4F8)
    else -> Graphite.outline
}

private val base = Typography()
private val TendType = base.copy(
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium),
    bodyLarge = base.bodyLarge.copy(lineHeight = 22.sp),
    labelMedium = base.labelMedium.copy(letterSpacing = 0.2.sp),
)

/** Big numerals for "6 dni temu" on rhythm cards. */
val Numeral = TextStyle(fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp)

private val TendShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun TendTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Graphite, typography = TendType, shapes = TendShapes, content = content)
