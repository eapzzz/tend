package io.github.eapzzz.tend.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Closes the sheet it was given to, with its slide-down animation. */
val LocalSheetClose = androidx.compose.runtime.staticCompositionLocalOf<() -> Unit> { {} }

/**
 * A Material bottom sheet: drag handle, extra-large top corners, predictive back.
 * Used for pickers (month, time, colour and icon, repeat). With [edge] rows of chips scroll out to
 * the sheet's edge, so the content pads itself.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingSheet(onDismiss: () -> Unit, scroll: Boolean = true, edge: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { state.hide() }.invokeOnCompletion { onDismiss() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = state,
        containerColor = Tok.sheet, contentColor = Tok.text,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Tok.text3.copy(alpha = 0.6f)) },
    ) {
        CompositionLocalProvider(LocalSheetClose provides close, LocalContentColor provides Tok.text) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 680.dp).imePadding()
                    .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = if (edge) 0.dp else 20.dp).padding(bottom = 20.dp).navigationBarsPadding(),
                content = content,
            )
        }
    }
}

/** Title row of a sheet: big rounded title and a tonal ✕. */
@Composable
fun SheetTitle(title: String, onClose: () -> Unit) {
    val close = LocalSheetClose.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = Ty.navTitle, modifier = Modifier.weight(1f))
        RoundButton("close", label = "Zamknij") { close(); onClose() }
    }
    Spacer(Modifier.height(16.dp))
}

/** A tonal icon button; squares its corners a little while pressed, as expressive buttons do. */
@Composable
fun RoundButton(glyph: String, size: Dp = 40.dp, bg: Color = Tok.control, tint: Color = Tok.text, label: String? = null, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) size * 0.3f else size / 2, Motion.fastSpatial(), label = "corner")
    Box(
        Modifier.size(size).clip(RoundedCornerShape(corner)).background(bg)
            .clickable(source, ripple()) { haptics.tick(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Glyph(glyph, size = size * 0.55f, tint = tint, contentDescription = label) }
}

/** Round buttons on a coloured header (✕, ···, palette). */
@Composable
fun GlassCircle(glyph: String, size: Dp = 44.dp, modifier: Modifier = Modifier, tint: Color = Color.White, label: String? = null, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(
        modifier.size(size).clip(CircleShape).background(tint.copy(alpha = 0.16f)).clickable { haptics.tick(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Glyph(glyph, size = size * 0.52f, tint = tint, contentDescription = label) }
}

/** The big filled button ("Dalej", "Utwórz zadanie"); its corners tighten under the finger. */
@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Tok.accent, glyph: String? = null, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 16.dp else 28.dp, Motion.fastSpatial(), label = "corner")
    val bg by animateColorAsState(if (enabled) color else Tok.control, Motion.effect(), label = "bg")
    // Light fills get dark ink, dark (container) fills get light ink.
    val fg = if (!enabled) Tok.text3 else if (color == Tok.accent) Tok.onAccent else if (color.luminance() < 0.3f) Tones.onContainer(color) else color.onTone
    Row(
        modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(corner)).background(bg)
            .clickable(source, ripple(), enabled = enabled) { haptics.click(); onClick() },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) { Glyph(glyph, size = 22.dp, tint = fg); Spacer(Modifier.width(8.dp)) }
        Text(label, style = Ty.button, color = fg)
    }
}

/** Shape of item [i] of [n] in a Material segmented list: round outside, tight inside. */
fun segment(i: Int, n: Int, outer: Dp = 24.dp, inner: Dp = 6.dp) = RoundedCornerShape(
    topStart = if (i == 0) outer else inner, topEnd = if (i == 0) outer else inner,
    bottomStart = if (i == n - 1) outer else inner, bottomEnd = if (i == n - 1) outer else inner,
)

/**
 * A group of rows drawn as Material Expressive's connected list: each row its own surface,
 * 2 dp apart, the outer corners round. Rows mark their place with [CardRow]'s divider flag.
 */
@Composable
fun CardGroup(modifier: Modifier = Modifier, color: Color = Tok.card, plain: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    if (plain) {
        Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(color)) { CompositionLocalProvider(LocalRowColor provides Color.Transparent) { content() } }
        return
    }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        CompositionLocalProvider(LocalRowColor provides color) { content() }
    }
}

/** Background of rows inside a [CardGroup]. */
val LocalRowColor = androidx.compose.runtime.compositionLocalOf { Color.Unspecified }

@Composable
fun CardRow(
    glyph: String?, title: String, value: String? = null, glyphTint: Color = Tok.accent, titleColor: Color = Tok.text,
    chevron: Boolean = true, divider: Boolean = false, iconTile: Color? = null, onClick: (() -> Unit)? = null,
    sub: String? = null, trailing: (@Composable () -> Unit)? = null, lead: (@Composable () -> Unit)? = null,
) {
    val bg = LocalRowColor.current.let { if (it == Color.Unspecified) Tok.card else it }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(bg).heightIn(min = 60.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            if (iconTile != null) Box(Modifier.size(40.dp).clip(CircleShape).background(iconTile.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) { Glyph(glyph, size = 22.dp, tint = iconTile) }
            else Glyph(glyph, size = 24.dp, tint = glyphTint)
            Spacer(Modifier.width(16.dp))
        }
        if (lead != null) { lead(); Spacer(Modifier.width(14.dp)) }
        Column(Modifier.weight(1f).padding(vertical = 14.dp)) {
            Text(title, style = Ty.rowStrong, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (sub != null) Text(sub, style = Ty.footnote, color = Tok.text2, maxLines = 3)
        }
        if (value != null) Text(value, style = Ty.row, color = Tok.text2, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
        trailing?.invoke()
        if (chevron && onClick != null) { Spacer(Modifier.width(4.dp)); Glyph("chevron_right", size = 22.dp, tint = Tok.text3) }
    }
}

/** Section label in the app colour, as Material's settings lists have. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = Ty.section, color = Tok.accent, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** Waits for the first frame so a sheet can animate in, then runs [block]. */
@Composable
fun AfterFirstFrame(block: () -> Unit) {
    LaunchedEffect(Unit) { delay(16); block() }
}
