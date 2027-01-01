@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.ui.FloatingSheet
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Group
import io.github.eapzzz.tend.ui.GroupDivider
import io.github.eapzzz.tend.ui.GroupRow
import io.github.eapzzz.tend.ui.LocalOnSheet
import io.github.eapzzz.tend.ui.LocalSheetClose
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Pill
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.SoftField
import io.github.eapzzz.tend.ui.TendSwitch
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import kotlin.math.abs
import kotlin.math.roundToInt
import tend.core.home.Act
import tend.core.home.Acts
import tend.core.home.Kind
import tend.core.home.Pick
import tend.core.home.Thing
import tend.core.home.rgbOf

/** What a sheet of Dom can show; each one opens over the last. */
sealed interface At {
    data object All : At
    data class Of(val id: String) : At
    data class Remote(val id: String) : At
    data class Edit(val id: String) : At
}

/**
 * Dom in a sheet: the panel over whatever is on screen, or one thing of it over the Dom screen. [onWhole] leads
 * from the panel to the whole of Dom.
 */
@Composable
fun HomeSheet(start: At, onWhole: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val h = hand()
    val path = remember { mutableStateListOf(start) }
    var back by remember { mutableStateOf(false) }
    var fresh by remember { mutableStateOf(true) }
    fun open(a: At) { back = false; fresh = false; path.add(a) }
    fun up() { back = true; path.removeAt(path.lastIndex) }
    FloatingSheet(onDismiss) {
        CompositionLocalProvider(LocalOnSheet provides true) {
            val close = LocalSheetClose.current
            BackHandler(path.size > 1) { up() }
            AnimatedContent(
                path.last(),
                transitionSpec = {
                    val side = if (back) -1 else 1
                    val t = if (reducedMotionFlag) fadeIn(tween(120)) togetherWith fadeOut(tween(120)) else (slideInHorizontally(Motion.spatial()) { side * it / 6 } + fadeIn(tween(180, 40))) togetherWith (slideOutHorizontally(Motion.spatial()) { -side * it / 6 } + fadeOut(tween(90)))
                    t using SizeTransform(clip = false) { _, _ -> Motion.spatial() }
                },
                label = "level",
            ) { at ->
                Column(Modifier.fillMaxWidth()) {
                    val p = (at as? At.Of)?.id ?: (at as? At.Remote)?.id ?: (at as? At.Edit)?.id
                    val pick = h.picks.firstOrNull { it.id == p } ?: p?.let { Pick(it) }
                    val onBack = if (path.size > 1 && at != start) ::up else null
                    when (at) {
                        At.All -> {
                            Row(Modifier.padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text("Dom", style = Ty.navTitle); Told(h) }
                                if (onWhole != null) RoundButton("open_in_full", 44.dp, label = "Cały Dom") { close(); onWhole() }
                            }
                            AtHand(h, fresh, onOpen = { open(At.Of(it.id)) }, onRemote = { open(At.Remote(it.id)) })
                        }
                        is At.Of -> Detail(h, pick!!, onBack, onRemote = { open(At.Remote(pick.id)) }, onEdit = { open(At.Edit(pick.id)) })
                        is At.Remote -> Remote(h, pick!!, onBack)
                        is At.Edit -> Edit(h, pick!!, onBack) { if (path.size > 1) up() else close() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Head(glyph: String, name: String, sub: String?, on: Boolean, color: Color, onBack: (() -> Unit)?, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) { RoundButton("arrow_back", 44.dp, label = "Wstecz", onClick = onBack); Spacer(Modifier.width(12.dp)) }
        Bloom(glyph, on, color, 48.dp)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(name, style = Ty.navTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!sub.isNullOrEmpty()) Text(sub, style = Ty.meta, color = Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

/** Everything one thing can do. */
@Composable
private fun Detail(h: Hand, p: Pick, onBack: (() -> Unit)?, onRemote: () -> Unit, onEdit: () -> Unit) {
    val t = h.thing(p) ?: Thing(p.id, "unavailable")
    val own = t.colour()
    val haptics = rememberHaptics()
    fun ask(a: Act) = h.source.act(a)
    var held by remember { mutableStateOf<Float?>(null) }
    val note = when { !t.here -> "niedostępne"; p.id in h.silent -> "nie odpowiada"; t.kind == Kind.MEDIA -> listOfNotNull(t.title, t.under).distinct().joinToString(" · ").ifEmpty { if (t.on) "włączony" else "wyłączony" }; else -> said(t, held ?: t.level) }
    Head(h.glyph(p), h.name(p), note, t.on, own, onBack) { if (t.here && t.kind != Kind.SENSOR) TendSwitch(t.on) { haptics.click(); ask(Acts.power(t, it)) } }
    when (t.kind) {
        Kind.LIGHT -> {
            if (t.dims) FatSlider(t.level, "Jasność", said(t, t.level), own, height = 92.dp, glyph = h.glyph(p), onMove = { held = it }) { ask(Acts.brightness(t, (it * 100).roundToInt())) }
            if (t.warms) {
                val range = t.kelvins
                SectionLabel("Ciepło światła")
                // Warm on the left, like a sunset; the steps between are what the lamp can really do.
                val scale = remember(range) { Brush.horizontalGradient((0..6).map { Color(0xFF000000 or rgbOf(range.first + (range.last - range.first) * it / 6).toLong()) }) }
                val at = ((t.kelvin ?: ((range.first + range.last) / 2)) - range.first).toFloat() / (range.last - range.first).coerceAtLeast(1)
                FatSlider(at.coerceIn(0f, 1f), "Ciepło światła", t.kelvin?.let { "$it kelwinów" } ?: "kolor", own, height = 56.dp, track = scale) { ask(Acts.warmth(t, ((range.first + (range.last - range.first) * it) / 50).roundToInt() * 50)) }
            }
            if (t.colours) {
                SectionLabel("Kolor")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    hues.forEach { (hue, label) ->
                        val c = Color(0xFF000000 or rgbOf(hue.toDouble(), 100.0).toLong())
                        val chosen = t.on && t.kelvin == null && t.rgb?.let { near(it, rgbOf(hue.toDouble(), 100.0)) } == true
                        val turn by animateFloatAsState(if (chosen) 1f else 0f, Motion.fastSpatial(), label = "chosen")
                        Box(
                            Modifier.size(38.dp).graphicsLayer { rotationZ = 45f * turn }.clip(if (chosen) MaterialShapes.Cookie6Sided.toShape() else CircleShape).background(c)
                                .clickable(role = Role.RadioButton) { haptics.tick(); ask(Acts.colour(t, hue, 100)) }.semantics { contentDescription = label; selected = chosen },
                            contentAlignment = Alignment.Center,
                        ) { if (chosen) Glyph("check", Modifier.graphicsLayer { rotationZ = -45f * turn }, size = 20.dp, tint = Color.Black, weight = 700) }
                    }
                }
            }
        }
        Kind.COVER -> {
            if (t.places) { FatSlider(t.level, "Otwarcie", said(t, t.level), own, height = 92.dp, glyph = h.glyph(p), onMove = { held = it }) { ask(Acts.position(t, (it * 100).roundToInt())) }; Spacer(Modifier.height(12.dp)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Triple("keyboard_arrow_up", "Otwórz", Acts.power(t, true)), Triple("stop", "Zatrzymaj", Acts.halt(t)), Triple("keyboard_arrow_down", "Zamknij", Acts.power(t, false))).forEach { (g, label, act) -> Key(g, label, Modifier.weight(1f)) { ask(act) } }
            }
        }
        Kind.CLIMATE -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            val want = t.target
            fun step(by: Double) { if (want != null) ask(Acts.warm(t, (want + by).coerceIn(t.num("min_temp") ?: 5.0, t.num("max_temp") ?: 35.0))) }
            RoundButton("remove", 68.dp, label = "Chłodniej") { step(-t.step) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(want, transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(90)) }, label = "want") { Text(it?.let(::degrees) ?: "–", style = Ty.countdown.copy(fontSize = Ty.number.fontSize * 1.6f), color = if (t.on) own else Tok.text2) }
                t.now?.let { Text("teraz ${degrees(it)}", style = Ty.meta, color = Tok.text2) }
            }
            RoundButton("add", 68.dp, label = "Cieplej") { step(t.step) }
        }
        Kind.MEDIA -> if (t.on) {
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) { Transport(h, t, own, 64) }
            if (t.volumeSet && t.volume != null) FatSlider(if (t.muted) 0f else t.volume!! / 100f, "Głośność", "${t.volume}%", own, height = 72.dp, glyph = if (t.muted || t.volume == 0) "volume_off" else "volume_up") { ask(Acts.volume(t, (it * 100).roundToInt())) }
            val sources = t.list("source_list")
            if (sources.isNotEmpty()) {
                SectionLabel("Źródło")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { sources.take(16).forEach { s -> Pill(s, selected = s == t.text("source")) { haptics.tick(); ask(Acts.source(t, s)) } } }
            }
        }
        else -> Unit
    }
    Spacer(Modifier.height(18.dp))
    Group {
        if (h.remote(p) != null) { GroupRow("Pilot", glyph = "settings_remote", onClick = onRemote); GroupDivider() }
        GroupRow("Nazwa i ikona", sub = "Jak to się nazywa w Tend", glyph = "edit", onClick = onEdit)
    }
}

private val hues = listOf(0 to "czerwony", 28 to "pomarańczowy", 52 to "żółty", 120 to "zielony", 178 to "turkusowy", 222 to "niebieski", 272 to "fioletowy", 318 to "różowy")
private fun near(a: Int, b: Int) = listOf(16, 8, 0).all { abs((a shr it and 255) - (b shr it and 255)) < 26 }

/** A wide tonal key with a symbol. */
@Composable
private fun Key(glyph: String, label: String, modifier: Modifier = Modifier, color: Color = Tok.control, ink: Color = Tok.text, tall: Int = 60, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(if (pressed) 14.dp else (tall / 2).dp, Motion.fastSpatial(), label = "corner")
    Box(modifier.height(tall.dp).clip(RoundedCornerShape(corner)).background(color).clickable(source, ripple()) { haptics.click(); onClick() }, contentAlignment = Alignment.Center) { Glyph(glyph, size = 28.dp, tint = ink, contentDescription = label) }
}

// ---------------------------------------------------------------- the remote

/** Repeats while held, like the arrows of a real remote: once at once, then after a pause in a steady run. */
private fun Modifier.repeating(label: String, onPress: (Boolean) -> Unit, act: () -> Unit): Modifier = this
    .semantics { contentDescription = label; role = Role.Button; onClick { act(); true } }
    .pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown().consume()
            onPress(true); act()
            var wait = 420L
            while (true) {
                try { withTimeout(wait) { waitForUpOrCancellation() }; break } catch (e: PointerEventTimeoutCancellationException) { act(); wait = 150 }
            }
            onPress(false)
        }
    }

@Composable
private fun Remote(h: Hand, p: Pick, onBack: (() -> Unit)?) {
    val t = h.thing(p) ?: Thing(p.id, "unavailable")
    val own = t.colour()
    val haptics = rememberHaptics()
    val remote = h.remote(p) ?: return
    val player by rememberUpdatedState(t)
    fun key(k: String) { haptics.click(); h.source.act(Acts.key(remote, k)) }
    fun louder(up: Boolean) { haptics.tick(); h.source.act(Acts.louder(player, up)) }
    Head(h.glyph(p), h.name(p), t.title ?: if (t.on) "Pilot" else "wyłączony", t.on, own, onBack) {
        RoundButton("power_settings_new", 52.dp, if (t.on) Tok.dangerContainer else Tok.control, if (t.on) Tok.danger else Tok.text, if (t.on) "Wyłącz" else "Włącz") { h.source.act(Acts.power(t, !t.on)) }
    }
    // The disc leans towards the pressed side, so the thumb feels where it is without looking.
    var lean by remember { mutableStateOf(Offset.Zero) }
    val tx by animateFloatAsState(if (reducedMotionFlag) 0f else lean.x, Motion.fastSpatial(), label = "x")
    val ty by animateFloatAsState(if (reducedMotionFlag) 0f else lean.y, Motion.fastSpatial(), label = "y")
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(264.dp).graphicsLayer { rotationY = 9f * tx; rotationX = -9f * ty; cameraDistance = 14f * density }.clip(CircleShape).background(Tok.control)) {
            @Composable
            fun side(glyph: String, label: String, k: String, at: Alignment, to: Offset) {
                var down by remember { mutableStateOf(false) }
                val ink by animateColorAsState(if (down) own else Tok.text, Motion.effect(), label = "ink")
                Box(
                    Modifier.align(at).size(if (to.x == 0f) 132.dp else 78.dp, if (to.x == 0f) 78.dp else 132.dp).repeating(label, { down = it; lean = if (it) to else Offset.Zero }) { key(k) },
                    contentAlignment = Alignment.Center,
                ) { Glyph(glyph, Modifier.graphicsLayer { val s = if (down) 1.2f else 1f; scaleX = s; scaleY = s }, size = 40.dp, tint = ink, weight = 600) }
            }
            side("keyboard_arrow_up", "W górę", "DPAD_UP", Alignment.TopCenter, Offset(0f, -1f))
            side("keyboard_arrow_down", "W dół", "DPAD_DOWN", Alignment.BottomCenter, Offset(0f, 1f))
            side("keyboard_arrow_left", "W lewo", "DPAD_LEFT", Alignment.CenterStart, Offset(-1f, 0f))
            side("keyboard_arrow_right", "W prawo", "DPAD_RIGHT", Alignment.CenterEnd, Offset(1f, 0f))
            Ok(own) { key("DPAD_CENTER") }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Key("arrow_back", "Wstecz", Modifier.weight(1f)) { key("BACK") }
        Key("home", "Ekran główny", Modifier.weight(1f)) { key("HOME") }
        Key(if (t.playing) "pause" else "play_arrow", "Odtwarzaj lub wstrzymaj", Modifier.weight(1f), own, Tones.on(own)) { h.source.act(Acts.play(t)) }
    }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).height(60.dp).clip(CircleShape).background(Tok.control).repeating("Ciszej", {}) { louder(false) }, contentAlignment = Alignment.Center) { Glyph("volume_down", size = 28.dp) }
        Key("volume_off", if (t.muted) "Włącz dźwięk" else "Wycisz", Modifier.weight(1f), if (t.muted) own else Tok.control, if (t.muted) Tones.on(own) else Tok.text) { h.source.act(Acts.mute(t)) }
        Box(Modifier.weight(1f).height(60.dp).clip(CircleShape).background(Tok.control).repeating("Głośniej", {}) { louder(true) }, contentAlignment = Alignment.Center) { Glyph("volume_up", size = 28.dp) }
    }
}

@Composable
private fun BoxScope.Ok(own: Color, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.88f else 1f, Motion.fastSpatial(), label = "ok")
    val turn by animateFloatAsState(if (pressed) 20f else 0f, Motion.fastSpatial(), label = "turn")
    Box(
        Modifier.align(Alignment.Center).size(108.dp).graphicsLayer { scaleX = s; scaleY = s }.clickable(source, null, role = Role.Button, onClickLabel = "OK", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn }.clip(MaterialShapes.Cookie9Sided.toShape()).background(own))
        Text("OK", style = Ty.navTitle, color = Tones.on(own))
    }
}

// ---------------------------------------------------------------- name and icon

private val symbols = mapOf(
    "lightbulb" to "Żarówka", "table_lamp" to "Lampka biurkowa", "light" to "Lampa wisząca", "nightlight" to "Lampka nocna", "bed" to "Łóżko",
    "light_off" to "Zgaszone światło", "tv" to "Telewizor", "speaker" to "Głośnik", "movie" to "Film", "theaters" to "Kino",
    "music_note" to "Muzyka", "sports_esports" to "Gry", "computer" to "Komputer", "power_settings_new" to "Zasilanie", "outlet" to "Gniazdko",
    "bolt" to "Prąd", "curtains" to "Zasłony", "blinds" to "Rolety", "window" to "Okno", "door_open" to "Drzwi",
    "garage" to "Garaż", "thermostat" to "Termometr", "ac_unit" to "Chłodzenie", "mode_fan" to "Wentylator", "local_fire_department" to "Ogień",
    "water_drop" to "Woda", "coffee" to "Kawa", "kitchen" to "Lodówka", "bathtub" to "Łazienka", "celebration" to "Impreza",
    "bedtime" to "Noc", "sunny" to "Dzień", "wb_twilight" to "Zmierzch", "auto_awesome" to "Nastrój", "home" to "Dom",
)

/** The owner's own word and picture for a thing; Home Assistant keeps its own. */
@Composable
private fun Edit(h: Hand, p: Pick, onBack: (() -> Unit)?, onDone: () -> Unit) {
    val t = h.thing(p)
    var name by remember { mutableStateOf(h.name(p)) }
    var glyph by remember { mutableStateOf(h.glyph(p)) }
    val haptics = rememberHaptics()
    val own = (t ?: Thing(p.id, "")).colour()
    Head(glyph, name.ifBlank { h.name(p.copy(name = null)) }, p.id.substringBefore('.').let { sorts[it] ?: "Z Home Assistanta" }, true, own, onBack)
    SoftField(name, { name = it.take(40) }, "Nazwa")
    SectionLabel("Ikona")
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = 7) {
        symbols.forEach { (s, said) ->
            val on = s == glyph
            val turn by animateFloatAsState(if (on) 1f else 0f, Motion.fastSpatial(), label = "chosen")
            Box(Modifier.size(44.dp).clip(if (on) MaterialShapes.Cookie9Sided.toShape() else CircleShape).background(own.copy(alpha = turn.coerceIn(0f, 1f))).clickable { haptics.tick(); glyph = s }.semantics { contentDescription = said; selected = on }, contentAlignment = Alignment.Center) {
                Glyph(s, size = 25.dp, tint = if (on) Tones.on(own) else Tok.text, fill = if (on) 1f else 0f)
            }
        }
        repeat((7 - symbols.size % 7) % 7) { Spacer(Modifier.size(44.dp)) }
    }
    Spacer(Modifier.height(18.dp))
    PrimaryButton("Zapisz", enabled = name.isNotBlank()) {
        val plain = p.copy(name = null, glyph = null)
        h.source.keep(h.picks.map { if (it.id == p.id) it.copy(name = name.trim().takeIf { n -> n != h.name(plain) }, glyph = glyph.takeIf { g -> g != h.glyph(plain) }) else it })
        onDone()
    }
}
internal val sorts = mapOf("light" to "Światło", "switch" to "Przełącznik", "cover" to "Roleta", "media_player" to "Telewizor lub głośnik", "climate" to "Ogrzewanie", "scene" to "Scena", "script" to "Skrypt", "bedroom_home" to "Scena pokoju")
