@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.cash

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import io.github.eapzzz.tend.R
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Tones
import tend.core.cash.Op

// Whose machine it is. The marks belong to the banks and operators; they only name them, see docs/engineering/mini-apps.md.

/** The mark for a [tend.core.cash.sign] or a bank's id; null when Tend has none. */
internal fun brand(sign: String): Int? = when (sign) {
    "mbank" -> R.drawable.brand_mbank
    "ing", "planeting" -> R.drawable.brand_ing
    "erste" -> R.drawable.brand_erste
    "alior" -> R.drawable.brand_alior
    "millennium" -> R.drawable.brand_millennium
    "velo", "velobank" -> R.drawable.brand_velo
    "bnpp" -> R.drawable.brand_bnpp
    "creditagricole" -> R.drawable.brand_creditagricole
    "pko" -> R.drawable.brand_pko
    "pekao" -> R.drawable.brand_pekao
    "stefczyk", "euronet-stefczyk" -> R.drawable.brand_stefczyk
    "euronet-unicredit" -> R.drawable.brand_unicredit
    "planetcash" -> R.drawable.brand_planetcash
    "cashline" -> R.drawable.brand_cashline
    "euronet" -> R.drawable.brand_euronet
    "ncr" -> R.drawable.brand_ncr
    else -> null
}

internal const val NO_BRAND = "account_balance"
internal val NO_BRAND_INK = Color(0xFF4A5560)

/** Greyed, but still the same sign. */
internal const val DIM_SATURATION = 0.1f
internal const val DIM_ALPHA = 0.55f

/** The sign alone. Its name always stands next to it, so it says nothing to a screen reader. */
@Composable
internal fun BrandTile(sign: String, size: Dp, modifier: Modifier = Modifier, dim: Boolean = false) {
    val mark = brand(sign)
    val round = modifier.size(size).clip(CircleShape)
    if (mark != null) Image(
        painterResource(mark), null, round, alpha = if (dim) DIM_ALPHA else 1f,
        colorFilter = if (dim) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(DIM_SATURATION) }) else null,
    ) else Box(round.background(Color.White.copy(alpha = if (dim) DIM_ALPHA else 1f)), contentAlignment = Alignment.Center) { Glyph(NO_BRAND, size = size * 0.62f, tint = NO_BRAND_INK) }
}

/** The machine as on the map: the sign says whose it is, the ring what it costs, a wavy edge that it takes cash in. */
@Composable
internal fun BrandMark(sign: String, look: Look, op: Op, size: Dp, dim: Boolean = false) {
    val ring = if (op == Op.DEPOSIT) MaterialShapes.Cookie9Sided.toShape() else CircleShape
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.size(if (op == Op.DEPOSIT) size else size * 0.9f).clip(ring).background(if (dim) Tones.container(look.color) else look.color))
        BrandTile(sign, size * 0.7f, dim = dim)
    }
}
