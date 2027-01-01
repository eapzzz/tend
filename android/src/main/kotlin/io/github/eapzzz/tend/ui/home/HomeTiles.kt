@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.home.Line
import io.github.eapzzz.tend.ui.Burst
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tend.core.home.Act
import tend.core.home.Acts
import tend.core.home.Kind
import tend.core.home.Pick
import tend.core.home.Room
import tend.core.home.Thing
import tend.core.home.shines

private val shapes = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Cookie4Sided, MaterialShapes.Sunny, MaterialShapes.Pentagon,
    MaterialShapes.Cookie7Sided, MaterialShapes.Gem, MaterialShapes.Flower, MaterialShapes.Cookie6Sided, MaterialShapes.Arch,
)

/** Everything at hand: what is done on top, what is switched below. The screen and the panel show the same. [fresh] the first time it comes up. */
@Composable
fun AtHand(h: Hand, fresh: Boolean, modifier: Modifier = Modifier, onOpen: (Pick) -> Unit, onRemote: (Pick) -> Unit) {
    val dim by animateFloatAsState(if (h.line == Line.AWAY || h.line == Line.LOCKED) 0.55f else 1f, Motion.slowEffect(), label = "away")
    Column(modifier.fillMaxWidth().graphicsLayer { alpha = dim }) {
        // Everything fits at once: a thumb that knows the place is faster than any scrolling.
        val across = if (LocalDensity.current.fontScale >= 1.3f) 3 else if (h.scenes.size > 8) 5 else 4
        h.scenes.chunked(across).forEachIndexed { row, some ->
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                some.forEachIndexed { i, p -> key(p.id) { Rise(fresh, row * across + i, Modifier.weight(1f)) { SceneButton(h, p, row * across + i, if (across == 5) 58 else 66) } } }
                repeat(across - some.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (h.scenes.isNotEmpty() && h.devices.isNotEmpty()) Spacer(Modifier.height(6.dp))
        rows(h).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEachIndexed { i, p ->
                    key(p.id) {
                        Rise(fresh, h.scenes.size / 2 + row * 2 + i, Modifier.weight(1f).fillMaxHeight()) {
                            if (h.thing(p)?.kind == Kind.MEDIA || Thing(p.id, "").kind == Kind.MEDIA) PlayerCard(h, p, { onOpen(p) }, { onRemote(p) }) else ThingTile(h, p, Modifier.fillMaxSize()) { onOpen(p) }
                        }
                    }
                }
            }
        }
    }
}

/** Two to a row; a TV takes a whole one, and so does a tile left without a pair. */
private fun rows(h: Hand): List<List<Pick>> = buildList {
    var half: Pick? = null
    h.devices.forEach { p ->
        if (Thing(p.id, "").kind == Kind.MEDIA) { add(listOf(p)) } else if (half == null) half = p else { add(listOf(half!!, p)); half = null }
    }
    half?.let { add(listOf(it)) }
}

/** Comes up in its turn the first time it is seen. */
@Composable
private fun Rise(fresh: Boolean, index: Int, modifier: Modifier, content: @Composable () -> Unit) {
    val rise = remember { Animatable(if (reducedMotionFlag || !fresh) 1f else 0f) }
    LaunchedEffect(Unit) { delay(22L * index.coerceAtMost(14)); rise.animateTo(1f, Motion.spatial()) }
    Box(modifier.graphicsLayer { alpha = rise.value.coerceIn(0f, 1f); translationY = (1f - rise.value) * 28.dp.toPx() }) { content() }
}

/** A scene: pressing turns its shape, and for a moment it lights up to say "on its way". */
@Composable
private fun SceneButton(h: Hand, p: Pick, index: Int, size: Int) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val turn by animateFloatAsState(if (pressed) 30f else 0f, Motion.fastSpatial(), label = "turn")
    val squash by animateFloatAsState(if (pressed) 0.9f else 1f, Motion.fastSpatial(), label = "squash")
    val flash = remember { Animatable(0f) }
    var burst by remember { mutableIntStateOf(0) }
    val runs = h.runs(p)
    val on by animateFloatAsState(if (runs) 1f else 0f, Motion.slowEffect(), label = "runs")
    val spin = if (runs && !reducedMotionFlag) rememberInfiniteTransition(label = "runs").animateFloat(0f, 360f, infiniteRepeatable(tween(14_000, easing = androidx.compose.animation.core.LinearEasing)), label = "spin") else null
    val name = h.name(p)
    val lit = maxOf(flash.value, on)
    Column(
        Modifier.fillMaxWidth().semantics { if (runs) stateDescription = "Trwa" }.clickable(source, null, onClickLabel = "Włącz", role = Role.Button) {
            haptics.complete(); burst++
            h.source.act(if (Room.isRoutine(p.id)) Room.run(p.id) else Acts.tap(Thing(p.id, ""))!!)
            scope.launch { flash.snapTo(1f); flash.animateTo(0f, tween(1100, 250)) }
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(size.dp).graphicsLayer { scaleX = squash; scaleY = squash }, contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn + (spin?.value ?: 0f) - 60f * flash.value }.clip(shapes[index % shapes.size].toShape()).background(lerp(Tok.secondaryContainer, Tok.accent, lit)))
            Glyph(h.glyph(p), size = (size * 0.44f).dp, tint = lerp(Tok.onSecondaryContainer, Tok.onAccent, lit))
            Burst(burst, Tok.accent, Modifier.size((size * 1.5f).dp))
        }
        Text(name, style = Ty.footnote, color = if (runs) Tok.accent else Tok.text, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp).padding(horizontal = if (size > 58) 8.dp else 0.dp))
    }
}

/** What a tile says in its corner. */
internal fun said(t: Thing, level: Float): String = when (t.kind) {
    Kind.LIGHT -> if (level <= 0f) "zgaszone" else if (t.dims) "${(level * 100).roundToInt().coerceAtLeast(1)}%" else "świeci"
    Kind.COVER -> if (level <= 0f) "zamknięte" else if (t.places && level < 1f) "${(level * 100).roundToInt()}%" else "otwarte"
    Kind.CLIMATE -> if (!t.on) "wyłączone" else t.target?.let { degrees(it) } ?: "działa"
    Kind.SENSOR -> sensed(t)
    else -> if (t.shines) (if (t.on) "świeci" else "zgaszone") else if (t.on) "włączone" else "wyłączone"
}

fun degrees(v: Double) = (if (v % 1.0 == 0.0) "${v.toInt()}" else "%.1f".format(java.util.Locale.ROOT, v).replace('.', ',')) + "°"

private fun sensed(t: Thing): String = when {
    t.domain != "binary_sensor" -> (t.state.toDoubleOrNull()?.let { if (t.text("device_class") == "temperature") degrees((it * 10).roundToInt() / 10.0) else null } ?: "${t.state.replace('.', ',')} ${t.text("unit_of_measurement").orEmpty()}".trim())
    t.text("device_class") in setOf("door", "garage_door", "window", "opening") -> if (t.on) "otwarte" else "zamknięte"
    t.text("device_class") in setOf("motion", "occupancy", "presence") -> if (t.on) "ktoś jest" else "nikogo"
    else -> if (t.on) "tak" else "nie"
}

/**
 * A thing as one big button that is its own slider: a tap switches it, a finger drawn across sets
 * how much, holding opens the rest.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ThingTile(h: Hand, p: Pick, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val haptics = rememberHaptics()
    val t = h.thing(p) ?: Thing(p.id, "unavailable")
    val slides = t.here && (t.dims || t.places)
    val level = t.level
    var held by remember { mutableStateOf<Float?>(null) }
    var wide by remember { mutableFloatStateOf(1f) }
    val fill = remember { Animatable(level) }
    LaunchedEffect(level) { if (held == null) fill.animateTo(level, if (reducedMotionFlag) snap() else Motion.spatial()) }
    val silent = p.id in h.silent
    val shake = remember { Animatable(0f) }
    LaunchedEffect(silent) { if (silent && !reducedMotionFlag) shake.animateTo(0f, keyframes { durationMillis = 420; -9f at 60; 8f at 140; -5f at 230; 3f at 320 }) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val squash by animateFloatAsState(if (pressed && !reducedMotionFlag) 0.965f else 1f, Motion.press(), label = "squash")
    val grip by animateFloatAsState(if (held != null) 1f else 0f, Motion.fastSpatial(), label = "grip")
    val shown = held ?: level
    val on = if (held != null) shown > 0f else t.on
    val own = t.colour()
    val tint by animateColorAsState(own, Motion.slowEffect(), label = "tint")
    val card = Tok.card
    fun set(v: Float) = h.source.act(if (t.places) Acts.position(t, (v * 100).roundToInt()) else Acts.brightness(t, (v * 100).roundToInt()))
    fun tap() { if (t.kind == Kind.CLIMATE) onOpen() else Acts.tap(t)?.let { haptics.click(); h.source.act(it) } }
    val name = h.name(p)
    val note = when {
        h.thing(p) == null -> if (h.line == Line.LIVE) "nie ma tego w domu" else null
        !t.here -> "niedostępne"
        silent -> "nie odpowiada"
        t.kind == Kind.CLIMATE -> t.now?.let { "teraz ${degrees(it)}" }
        else -> null
    }
    Column(
        modifier.heightIn(min = 118.dp).graphicsLayer { scaleX = squash; scaleY = squash; translationX = shake.value.dp.toPx(); alpha = if (t.here) 1f else 0.55f }
            .clip(RoundedCornerShape(26.dp)).background(card).onSizeChanged { wide = it.width.toFloat().coerceAtLeast(1f) }
            .drawBehind {
                val v = (held ?: fill.value).coerceIn(0f, 1f)
                if (v <= 0.001f) return@drawBehind
                drawRect(glow(tint), size = Size(size.width * v, size.height))
                // The bar to take hold of; a thing that is all the way on needs no end.
                if (slides) { val tall = size.height * (0.3f + 0.24f * grip); val w = 4.dp.toPx(); val x = (size.width * v - 10.dp.toPx()).coerceAtLeast(4.dp.toPx()); drawRoundRect(tint.copy(alpha = 0.55f + 0.45f * grip), Offset(x, (size.height - tall) / 2), Size(w, tall), CornerRadius(w / 2)) }
            }
            .draggable(
                rememberDraggableState { dx -> held = held?.let { was -> (was + dx / wide).coerceIn(0f, 1f).also { if ((it * 20).roundToInt() != (was * 20).roundToInt()) haptics.tick() } } },
                Orientation.Horizontal, enabled = slides,
                onDragStarted = { haptics.lowTick(); held = if (fill.targetValue == level) level else fill.value },
                onDragStopped = { held?.let { v -> if ((v * 100).roundToInt() != (level * 100).roundToInt()) set(v); fill.snapTo(v) }; held = null },
            )
            .combinedClickable(source, ripple(), enabled = t.here && t.kind != Kind.SENSOR, onLongClick = { haptics.long(); onOpen() }, onClick = ::tap)
            .clearAndSetSemantics {
                contentDescription = name; stateDescription = listOfNotNull(said(t, level), note).joinToString(", ")
                if (t.here && t.kind != Kind.SENSOR) { role = Role.Button; onClick { tap(); true }; customActions = listOf(CustomAccessibilityAction("Więcej ustawień") { onOpen(); true }) }
                if (slides) { progressBarRangeInfo = ProgressBarRangeInfo(level, 0f..1f); setProgress { set(it.coerceIn(0f, 1f)); true } }
            }
            .padding(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Bloom(h.glyph(p), on, own, 42.dp)
            Spacer(Modifier.weight(1f))
            val word = said(t, shown)
            if (t.here) Text(word, style = if (word.first().isDigit()) Ty.dayNumber else Ty.footnote, color = if (on || t.kind == Kind.SENSOR) Tok.text else Tok.text3, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
        }
        Spacer(Modifier.weight(1f).heightIn(min = 10.dp))
        Text(name, style = Ty.rowStrong, maxLines = if (note == null) 2 else 1, overflow = TextOverflow.Ellipsis)
        if (note != null) Text(note, style = Ty.footnote, color = if (silent || !t.here) Tok.danger else Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A TV or a speaker: what plays, and what one wants to do about it without looking for the remote. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayerCard(h: Hand, p: Pick, onOpen: () -> Unit, onRemote: () -> Unit) {
    val haptics = rememberHaptics()
    val t = h.thing(p) ?: Thing(p.id, "unavailable")
    val own = t.colour()
    val back by animateColorAsState(if (t.on) glow(own) else Tok.card, Motion.slowEffect(), label = "back")
    val name = h.name(p)
    val title = t.title?.takeIf { t.on }
    val note = when {
        h.thing(p) == null -> if (h.line == Line.LIVE) "nie ma tego w domu" else ""
        !t.here -> "niedostępny"
        p.id in h.silent -> "nie odpowiada"
        !t.on -> "wyłączony"
        title != null -> listOfNotNull(t.under?.takeIf { it != title }, name).joinToString(" · ")
        else -> t.under ?: "włączony"
    }
    Column(
        Modifier.fillMaxWidth().graphicsLayer { alpha = if (t.here) 1f else 0.55f }.clip(RoundedCornerShape(26.dp)).background(back)
            .combinedClickable(onClickLabel = "Więcej ustawień", enabled = t.here, onLongClick = { haptics.long(); onOpen() }) { haptics.tick(); onOpen() }
            .animateContentSize(Motion.spatial()).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Bloom(h.glyph(p), t.on, own, 46.dp, shape = MaterialShapes.Cookie7Sided)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                AnimatedContent(title ?: name, transitionSpec = { (fadeIn(tween(220, 60)) + slideInVertically(Motion.spatial()) { it / 2 }) togetherWith (fadeOut(tween(100)) + slideOutVertically(tween(160)) { -it / 2 }) }, label = "title") { Text(it, style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                if (note.isNotEmpty()) Text(note, style = Ty.footnote, color = if (p.id in h.silent || !t.here) Tok.danger else Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
            val quiet = if (t.on) Tones.onContainer(own).copy(alpha = 0.14f) else Tok.control
            if (h.remote(p) != null) { RoundButton("settings_remote", 46.dp, quiet, label = "Pilot", onClick = onRemote); Spacer(Modifier.width(8.dp)) }
            if (t.here) RoundButton("power_settings_new", 46.dp, if (t.on) own else quiet, if (t.on) Tones.on(own) else Tok.text, if (t.on) "Wyłącz" else "Włącz") { h.source.act(Acts.power(t, !t.on)) }
        }
        if (t.on) Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Transport(h, t, own, 46)
            if (t.volumeSet && t.volume != null) FatSlider(if (t.muted) 0f else t.volume!! / 100f, "Głośność", "${t.volume}%", own, Modifier.weight(1f).padding(start = 12.dp), height = 46.dp, glyph = if (t.muted || t.volume == 0) "volume_off" else "volume_up") { v -> h.source.act(Acts.volume(t, (v * 100).roundToInt())) }
        }
    }
}

/** Back, play, on. The one in the middle is the big one and squares itself while something plays. */
@Composable
internal fun Transport(h: Hand, t: Thing, own: Color, size: Int) {
    val ask = { a: Act -> h.source.act(a) }
    val quiet = Tones.onContainer(own).copy(alpha = 0.14f)
    if (t.skips) { RoundButton("skip_previous", size.dp, quiet, label = "Poprzednie") { ask(Acts.previous(t)) }; Spacer(Modifier.width(6.dp)) }
    val haptics = rememberHaptics()
    val corner by animateFloatAsState(if (t.playing) 0.32f else 0.5f, Motion.fastSpatial(), label = "corner")
    Box(
        Modifier.height(size.dp).width((size * 1.3f).dp).clip(RoundedCornerShape((size * corner.coerceIn(0.1f, 0.5f)).dp)).background(own).clickable(onClickLabel = if (t.playing) "Wstrzymaj" else "Odtwarzaj") { haptics.click(); ask(Acts.play(t)) },
        contentAlignment = Alignment.Center,
    ) { AnimatedContent(t.playing, transitionSpec = { (fadeIn(tween(120)) + androidx.compose.animation.scaleIn(Motion.fastSpatial(), 0.6f)) togetherWith (fadeOut(tween(80)) + androidx.compose.animation.scaleOut(tween(100), 0.6f)) }, label = "play") { Glyph(if (it) "pause" else "play_arrow", size = (size * 0.58f).dp, tint = Tones.on(own), contentDescription = if (it) "Wstrzymaj" else "Odtwarzaj") } }
    if (t.skips) { Spacer(Modifier.width(6.dp)); RoundButton("skip_next", size.dp, quiet, label = "Następne") { ask(Acts.next(t)) } }
}
