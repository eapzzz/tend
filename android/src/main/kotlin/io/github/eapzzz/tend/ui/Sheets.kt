package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay

/**
 * Structured's floating sheet: a rounded card that rises from the bottom with side margins
 * over a dimmed screen. Used for pickers (month, time, colour and icon, repeat).
 */
@Composable
fun FloatingSheet(onDismiss: () -> Unit, scroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val shown = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { shown.targetState = true }
    fun close() { shown.targetState = false }
    LaunchedEffect(shown.currentState, shown.targetState) {
        if (!shown.targetState && !shown.currentState) onDismiss()
    }
    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize()) {
            AnimatedVisibility(shown, enter = fadeIn(tween(180)), exit = fadeOut(tween(160))) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable(remember { MutableInteractionSource() }, null, onClick = ::close))
            }
            AnimatedVisibility(
                shown, Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(0.82f, Spring.StiffnessMediumLow)) { it / 3 } + scaleIn(spring(0.8f, Spring.StiffnessMediumLow), 0.92f) + fadeIn(tween(120)),
                exit = slideOutVertically(tween(200)) { it / 3 } + scaleOut(tween(200), 0.94f) + fadeOut(tween(160)),
            ) {
                Column(
                    Modifier.navigationBarsPadding().imePadding().padding(8.dp).fillMaxWidth().heightIn(max = 640.dp)
                        .clip(RoundedCornerShape(34.dp)).background(Color(0xFF2A292D))
                        .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(34.dp))
                        .then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                        .padding(18.dp),
                ) {
                    // Dialogs start a new composition tree: carry the text colour over.
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Tok.text) { content() }
                }
            }
        }
    }
}

/** Title row of a floating sheet: bold title, optional ···, and a round ✕. */
@Composable
fun SheetTitle(title: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = Ty.rowStrong.copy(fontSize = 19.sp), modifier = Modifier.weight(1f))
        RoundButton("close", onClick = onClose)
    }
    Spacer(Modifier.height(14.dp))
}


@Composable
fun RoundButton(glyph: String, size: Dp = 34.dp, bg: Color = Tok.control, tint: Color = Tok.text2, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(Modifier.size(size).clip(CircleShape).background(bg).clickable { haptics.tick(); onClick() }, contentAlignment = Alignment.Center) {
        Glyph(glyph, size = size * 0.55f, tint = tint)
    }
}

/** The translucent round buttons on a coloured header (✕, ···, palette). */
@Composable
fun GlassCircle(glyph: String, size: Dp = 44.dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(
        modifier.size(size).clip(CircleShape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.10f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.10f))), CircleShape)
            .clickable { haptics.tick(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Glyph(glyph, size = size * 0.52f, tint = Color.White) }
}

/** Full-width app-colour capsule ("Dalej", "Utwórz zadanie"). */
@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Tok.accent, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Box(
        modifier.fillMaxWidth().height(56.dp).clip(CircleShape)
            .background(if (enabled) color else Tok.control)
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (enabled) 0.35f else 0.05f), Color.Transparent)), CircleShape)
            .pressable(enabled = enabled) { haptics.click(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Text(label, style = Ty.button, color = if (enabled) Color.White else Tok.text3) }
}

/** A white-on-dark grouped card as in Structured's editor and Settings. */
@Composable
fun CardGroup(modifier: Modifier = Modifier, color: Color = Tok.card, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(color), content = content)
}

@Composable
fun CardRow(
    glyph: String?, title: String, value: String? = null, glyphTint: Color = Tok.accent, titleColor: Color = Tok.text,
    chevron: Boolean = true, divider: Boolean = false, iconTile: Color? = null, onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 54.dp).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (glyph != null) {
                if (iconTile != null) Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(iconTile), contentAlignment = Alignment.Center) { Glyph(glyph, size = 19.dp, tint = Color.White) }
                else Glyph(glyph, size = 25.dp, tint = glyphTint)
                Spacer(Modifier.width(16.dp))
            }
            Text(title, style = Ty.row, color = titleColor, modifier = Modifier.weight(1f).padding(vertical = 14.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (value != null) Text(value, style = Ty.row, color = Tok.text2, maxLines = 1)
            trailing?.invoke()
            if (chevron && onClick != null) { Spacer(Modifier.width(6.dp)); Glyph("chevron_right", size = 20.dp, tint = Tok.text3) }
        }
        if (divider) HorizontalDivider(Modifier.padding(start = if (glyph != null) 57.dp else 16.dp, end = 16.dp), thickness = 0.7.dp, color = Color(0xFF302F32))
    }
}

/** Small grey section label above a card, Structured's "Suggestions", "Time". */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = Ty.section, color = Tok.text2, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** Waits for the first frame so a sheet can animate in, then runs [block]. */
@Composable
fun AfterFirstFrame(block: () -> Unit) {
    LaunchedEffect(Unit) { delay(16); block() }
}
