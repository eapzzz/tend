@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.mini

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.grownTitle
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics

/** Title row of a mini-app's place: back to Tend, what can be done here, then the big name. [first] for the one the tile grows into. */
@Composable
fun MiniHeader(nav: MiniNav, title: String, sub: String?, first: Boolean = false, actions: @Composable RowScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            MiniHome(nav)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
        Text(title, style = Ty.largeTitle, modifier = Modifier.padding(start = 6.dp, top = 8.dp).then(if (first) Modifier.grownTitle(Ty.largeTitle) else Modifier))
        if (sub != null) Text(sub, style = Ty.meta, color = Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp, top = 3.dp))
    }
}

/** The whole-card press: it gives a little under the finger. */
@Composable
fun Modifier.card(color: Color, shape: Shape, onClick: (() -> Unit)? = null): Modifier {
    if (onClick == null) return clip(shape).background(color)
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed && !reducedMotionFlag) 0.975f else 1f, Motion.press(), label = "press")
    return graphicsLayer { scaleX = s; scaleY = s }.clip(shape).background(color).clickable(source, ripple()) { haptics.tick(); onClick() }
}

/** Keeps the clock readable over what scrolls under it; a coloured head has its own colour there until it is gone. */
@Composable
fun StatusShade(shown: Boolean) {
    val alpha by animateFloatAsState(if (shown) 1f else 0f, Motion.effect(), label = "shade")
    Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).graphicsLayer { this.alpha = alpha }.background(Brush.verticalGradient(listOf(Tok.bgTop, Tok.bgTop.copy(alpha = 0.6f)))))
}

/** A slow morph while waiting for the owner, Material's loading shape while waiting for the other side. */
@Composable
fun Emblem(busy: Boolean, glyph: String) {
    val loop = rememberInfiniteTransition(label = "emblem")
    val p by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(3600), RepeatMode.Reverse), label = "morph")
    val turn by loop.animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "turn")
    val morph = remember { Morph(MaterialShapes.Cookie12Sided, MaterialShapes.Clover8Leaf) }
    val tint = Tok.accentContainer
    Box(Modifier.size(148.dp), contentAlignment = Alignment.Center) {
        AnimatedContent(busy, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, contentAlignment = Alignment.Center, label = "busy") { b ->
            if (b) LoadingIndicator(Modifier.size(148.dp), color = Tok.accent)
            else Box(Modifier.size(148.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else turn }.drawBehind { val path = morph.toPath(if (reducedMotionFlag) 0f else p); path.transform(Matrix().apply { scale(size.width, size.height) }); drawPath(path, tint) })
                Glyph(glyph, size = 68.dp, tint = Tok.onAccentContainer)
            }
        }
    }
}

/** A quiet line worth knowing before signing in somewhere. */
@Composable
fun Fact(glyph: String, text: String) = Row { Glyph(glyph, size = 20.dp, tint = Tok.text3); Text(text, style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(start = 12.dp)) }

/** What went wrong, sliding in where the owner is looking. */
@Composable
fun ColumnScope.Oops(error: String?) = AnimatedVisibility(error != null, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
    val last = remember { mutableStateOf("") }; error?.let { last.value = it }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Tok.dangerContainer).padding(14.dp)) { Glyph("error", size = 22.dp, tint = Tok.danger); Text(last.value, style = Ty.meta, color = Tok.text, modifier = Modifier.padding(start = 12.dp)) }
}
