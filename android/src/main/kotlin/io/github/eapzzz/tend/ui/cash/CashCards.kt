@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.cash

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import kotlin.math.roundToInt
import tend.core.cash.CashRules
import tend.core.cash.Offer
import tend.core.cash.Open
import tend.core.cash.Reason

/** A machine's mark, the same shape and symbol as on the map. */
@Composable
internal fun LookMark(look: Look, size: Dp = 40.dp, dim: Boolean = false) {
    val fill = if (dim) Tones.container(look.color) else look.color
    Box(Modifier.size(size).clip(MaterialShapes.Cookie9Sided.toShape()).background(fill), contentAlignment = Alignment.Center) {
        Glyph(look.glyph, size = size * 0.55f, tint = if (dim) Tones.onContainer(look.color) else Tones.on(look.color))
    }
}

/** A small fact with a symbol; [loud] lifts it out of the card. */
@Composable
internal fun Fact(glyph: String, text: String, ink: Color, bg: Color) {
    Row(Modifier.clip(CircleShape).background(bg).padding(start = 9.dp, end = 12.dp).heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(glyph, size = 17.dp, tint = ink)
        Spacer(Modifier.width(6.dp))
        Text(text, style = Ty.meta, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

internal const val FAR = 180

/** The walk, bigger than anything else on the card. Changes roll instead of blinking. */
@Composable
internal fun WalkTime(o: Offer, extra: Int?, arrival: String?, ink: Color) {
    // Nobody walks for half a day; then the distance says more.
    val far = extra == null && o.minutes > FAR
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = if (far) "${distanceWords(o.way.metres)} stąd" else if (extra != null) "Nadkładasz $extra min" else "${walkWords(o)} pieszo" }) {
        Row(verticalAlignment = Alignment.Bottom) {
            AnimatedContent(
                if (far) "${o.way.metres / 1000}" else if (extra != null) "+$extra" else walkNumber(o.minutes),
                transitionSpec = {
                    if (reducedMotionFlag) fadeIn() togetherWith fadeOut()
                    else (slideInVertically(Motion.spatial()) { it / 2 } + fadeIn()) togetherWith (slideOutVertically(Motion.spatial()) { -it / 2 } + fadeOut())
                }, label = "minutes",
            ) { Text(it, style = Ty.number.copy(fontSize = 52.sp, lineHeight = 54.sp, letterSpacing = (-1.5).sp), color = ink, maxLines = 1) }
            Text(if (far) "km" else "min", style = Ty.navTitle, color = ink, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp))
        }
        // Honest about guesses: without a route, or from a position good to a few streets only.
        Text(if (far) "stąd" else if (extra != null) "nadkładasz" else if (arrival == null) (if (o.way.exact) "pieszo" else "ok., pieszo") else if (o.way.exact) "będziesz o $arrival" else "ok., na $arrival", style = Ty.footnote, color = ink.copy(alpha = 0.75f), maxLines = 1)
    }
}

/**
 * The answer: one machine, how far, for how much and until when. Tinted by its fee, like its
 * marker. [peek] is 1 when the sheet shows only the top of the card, where a round button
 * stands in for the row below. Not [placed]: nobody knows from where to walk, so no time is shown.
 */
@Composable
internal fun Hero(
    o: Offer, rules: CashRules, now: Long, amount: Long?, extra: Int?, title: String?, reason: Reason?, fromHere: Boolean, placed: Boolean = true,
    peek: () -> Float, onOpen: (() -> Unit)?, onGo: () -> Unit, actions: @Composable () -> Unit = {}, more: @Composable ColumnScope.() -> Unit = {},
) {
    val look = Look.of(o.fee)
    val bg = Tones.container(look.color); val ink = Tones.onContainer(look.color)
    val haptics = rememberHaptics()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(bg)
            .then(if (onOpen != null) Modifier.clickable(onClickLabel = "Szczegóły") { haptics.tick(); onOpen() } else Modifier).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (placed) WalkTime(o, extra, if (fromHere) clockWords(now + o.minutes) else null, look.color) else LookMark(look, 56.dp)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                if (title != null) Text(title, style = Ty.footnote, color = ink.copy(alpha = 0.75f), maxLines = 1)
                Text(rules.title(o.point), style = Ty.navTitle.copy(lineHeight = 25.sp), color = ink, maxLines = if (onOpen == null) 4 else 2, overflow = TextOverflow.Ellipsis)
                Text(rules.stands(o), style = Ty.meta, color = ink.copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(
                // Takes room only as it appears; at rest the whole width belongs to the name.
                Modifier.layout { m, c -> val b = m.measure(c); val w = (b.width * peek()).roundToInt(); layout(w, b.height) { b.place(w - b.width, 0) } }
                    .graphicsLayer { val p = peek(); alpha = p; scaleX = 0.6f + 0.4f * p; scaleY = scaleX }.padding(start = 8.dp).size(52.dp)
                    .clip(RoundedCornerShape(18.dp)).background(look.color).clickable(onClickLabel = "Prowadź") { if (peek() > 0.5f) { haptics.click(); onGo() } else onOpen?.invoke() },
                contentAlignment = Alignment.Center,
            ) { Glyph("navigation", size = 26.dp, tint = Tones.on(look.color), contentDescription = "Prowadź") }
        }
        Spacer(Modifier.height(12.dp))
        val chip = ink.copy(alpha = 0.12f)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Fact(look.glyph, feeWords(o.fee, amount), if (look == Look.FREE) Tones.on(look.color) else ink, if (look == Look.FREE) look.color else chip)
            val worry = openWorry(o, now)
            Fact(if (worry) "schedule" else if (o.state.open == Open.UNKNOWN) "help" else "check_circle", openWords(o, now), if (worry) Tones.on(Look.PAID.color) else ink, if (worry) Look.PAID.color else chip)
            // Half the machines take only the card itself; better to know it at home.
            if (!o.point.phone) Fact("credit_card", "Weź kartę", ink, chip)
            if (o.point.apart != null) Fact("help", "Miejsce niepewne", ink, chip)
            if (o.point.out) Fact("report", "Operator zgłasza awarię", Tok.danger, Tok.dangerContainer)
        }
        if (reason != null) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph("verified", size = 20.dp, tint = look.color)
            Spacer(Modifier.width(8.dp))
            Text(reasonWords(reason), style = Ty.meta, color = ink)
        }
        more()
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("Prowadź", Modifier.weight(1f), color = look.color, glyph = "navigation", onClick = onGo)
            actions()
        }
    }
}

/** A round action beside "Prowadź". */
@Composable
internal fun HeroAction(glyph: String, label: String, look: Look, on: Boolean = false, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val ink = if (on) Tones.on(look.color) else Tones.onContainer(look.color)
    Box(
        Modifier.size(56.dp).clip(CircleShape).background(if (on) look.color else Tones.onContainer(look.color).copy(alpha = 0.12f)).clickable { haptics.click(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Glyph(glyph, size = 26.dp, tint = ink, fill = if (on) 1f else 0f, contentDescription = label) }
}

/** One machine in the list. */
@Composable
internal fun OfferRow(o: Offer, rules: CashRules, now: Long, amount: Long?, extra: Int?, shape: Shape, modifier: Modifier = Modifier, label: String? = null, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val look = Look.of(o.fee)
    val faded = !o.usable
    Row(
        modifier.fillMaxWidth().clip(shape).background(Tok.card).clickable { haptics.tick(); onClick() }.heightIn(min = 72.dp).padding(start = 14.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LookMark(look, 40.dp, dim = faded)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            if (label != null) Text(label, style = Ty.footnote, color = Tok.accent)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rules.title(o.point), style = Ty.rowStrong, color = if (faded) Tok.text3 else Tok.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (o.favourite) Glyph("star", Modifier.padding(start = 4.dp), size = 16.dp, tint = Look.PAID.color, contentDescription = "Ulubiony")
            }
            Text(rules.stands(o), style = Ty.footnote, color = if (faded) Tok.text3 else Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (o.avoided) "Ukryty, bo nie działał" else if (o.point.out) "Operator zgłasza awarię" else feeWords(o.fee, amount) + " · " + openWords(o, now),
                style = Ty.footnote, color = if (faded) Tok.text3 else if (openWorry(o, now)) Look.PAID.color else if (look == Look.FREE) look.color else Tok.text2, maxLines = 2,
            )
        }
        Column(Modifier.padding(start = 10.dp).widthIn(min = 44.dp), horizontalAlignment = Alignment.End) {
            val far = extra == null && o.minutes > FAR
            Text(if (far) "${o.way.metres / 1000}" else if (extra != null) "+$extra" else walkNumber(o.minutes), style = Ty.number.copy(fontSize = 24.sp, lineHeight = 26.sp), color = if (faded) Tok.text3 else Tok.text, maxLines = 1)
            Text(if (far) "km" else if (extra != null || o.way.exact) "min" else "min ok.", style = Ty.footnote, color = Tok.text3, maxLines = 1)
        }
    }
}
