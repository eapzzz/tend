@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.wake

import android.app.KeyguardManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.Morph
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.Burst
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Pill
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.wake.Wake
import io.github.eapzzz.tend.wake.WakeService
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import tend.core.wake.Off
import tend.core.wake.Ring
import tend.core.wake.Why

private val HOUR = DateTimeFormatter.ofPattern("H:mm")
private val DAY = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("pl"))
internal fun hour(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(HOUR)

/** What the alarm looks like: the sun behind the hour, one sentence, and the one thing that ends it. */
@Composable
fun RingScreen(wake: Wake, onUnlock: () -> Unit, onGone: () -> Unit) {
    val ring by wake.ring.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(250) } }
    /** The last thing known, so the good-bye still has its words. */
    val last = remember { mutableStateOf(ring) }
    ring?.let { last.value = it }
    val r = last.value
    // Opened with nothing to show: an old notification, or the alarm ended in between.
    LaunchedEffect(Unit) { if (ring == null && r == null) onGone() }
    if (r == null) return
    val loud = ring?.loud == true
    BackHandler(loud) { }

    var bursts by remember { mutableIntStateOf(0) }
    /** What was shown instead of the right thing, for a moment. */
    var wrong by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(wrong) { if (wrong != null) { delay(2_500); wrong = null } }
    LaunchedEffect(loud) { if (!loud) { haptics.complete(); bursts++; delay(if (ring == null) 2_600 else 9_000); onGone() } }

    val day by animateFloatAsState(if (loud) 0f else 1f, tween(if (reducedMotionFlag) 0 else 900), label = "day")
    val warm = Tok.palette("yellow"); val glow = Tok.palette("orange")
    Box(
        Modifier.fillMaxSize().background(Tok.bgTop).drawBehind {
            // The sun is under the edge while it rings and comes up once it is quiet.
            val c = Offset(size.width / 2, size.height * (1.08f - 0.16f * day))
            drawRect(Brush.radialGradient(listOf(lerp(glow, warm, day).copy(alpha = 0.34f + 0.16f * day), Color.Transparent), c, size.height * (0.62f + 0.22f * day)))
        },
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(34.dp))
            Text(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).format(DAY), style = Ty.chip, color = Tok.text2)
            val watching = loud && r.off == Off.CODE
            AnimatedVisibility(watching, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) { Text(hour(now), style = Ty.countdown, color = Tok.text) }
            Spacer(Modifier.weight(0.6f))
            Box(Modifier.size(320.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(watching, transitionSpec = { (fadeIn(tween(260, 80)) + scaleIn(Motion.spatial(), 0.9f)) togetherWith (fadeOut(tween(140)) + scaleOut(tween(200), 0.9f)) }, contentAlignment = Alignment.Center, label = "middle") { w ->
                    if (w) Window(wake) { wrong = "To nie ten kod" } else Sun(if (loud) r.gain(now, 1).coerceAtLeast(0.4f) else 0f, day, hour(now), if (loud && r.off == Off.TAG) "contactless" else if (loud && r.off == Off.BED) "bed" else null)
                }
                Burst(bursts, warm, Modifier.requiredSize(420.dp))
            }
            Spacer(Modifier.weight(0.5f))
            AnimatedContent(title(r, ring, loud) to said(r, ring, loud) + if (loud && r.soft(now)) " Łagodnie tylko do ${hour(r.start + r.gentle)}." else "", transitionSpec = { (fadeIn(tween(260, 90)) + slideInVertically(Motion.spatial()) { it / 3 }) togetherWith (fadeOut(tween(110)) + slideOutVertically(tween(160)) { -it / 4 }) }, label = "words") { (t, s) ->
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(t, style = Ty.headerDate, color = Tok.text, textAlign = TextAlign.Center)
                    Text(s, style = Ty.row, color = Tok.text2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, start = 12.dp, end = 12.dp))
                }
            }
            Spacer(Modifier.weight(0.6f))
            Box(Modifier.fillMaxWidth().height(132.dp), contentAlignment = Alignment.Center) { Out(wake, r, loud, now, wrong, { wrong = it }, onUnlock) { bursts++; wake.solve() } }
        }
    }
}

private fun title(r: Ring, now: Ring?, loud: Boolean) = when {
    !loud && r.why == Why.TEST && now == null -> "Działa"
    !loud -> if (r.nap) "I już" else "Dzień dobry"
    r.backs > 0 -> "Wracasz do łóżka?"
    r.nap -> WakeService.napTitle(r.why)
    r.why == Why.TEST -> "To tylko próba"
    r.off == Off.BED -> "Wstań z łóżka"
    else -> "Pobudka"
}

private fun said(r: Ring, now: Ring?, loud: Boolean) = when {
    !loud && now == null -> if (r.why == Why.TEST) "Tak samo skończy się prawdziwy budzik." else "Udanego dnia."
    !loud -> "Do ${hour(r.start + r.guard)} zadzwonię od razu głośno, jeśli się położysz."
    r.off == Off.BUTTON -> "Przesuń słońce w prawo."
    r.off == Off.CODE -> "Pokaż swój kod, najlepiej z 20 cm."
    r.off == Off.TAG -> "Przyłóż telefon do swojego tagu NFC."
    else -> "Ucichnie dwie sekundy po tym, jak wstaniesz."
}

/** The way out: what the owner chose, and the slider when that way seems broken. */
@Composable
private fun Out(wake: Wake, r: Ring, loud: Boolean, now: Long, wrong: String?, onWrong: (String) -> Unit, onUnlock: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val plan by wake.plan.collectAsStateWithLifecycle()
    val yields = loud && r.yields(now)
    val locked = loud && r.off == Off.TAG && context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
    if (loud && r.off == Off.TAG && !locked) TagReader { id -> if (id == plan.tag) onDone() else { haptics.thud(); onWrong("To nie ten tag") } }
    AnimatedContent(
        when { yields -> "slide"; locked -> "unlock"; wrong != null -> "wrong"; else -> "" },
        transitionSpec = { (fadeIn(tween(220, 60)) + scaleIn(Motion.spatial(), 0.94f)) togetherWith fadeOut(tween(120)) }, contentAlignment = Alignment.Center, label = "out",
    ) { what ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (what) {
                "slide" -> {
                    if (r.off != Off.BUTTON) Text(if (r.off == Off.BED) "Czujnik łóżka milczy, więc wystarczy ręka." else "Długo to trwa. Możesz też wyłączyć ręką.", style = Ty.meta, color = Tok.text2, textAlign = TextAlign.Center)
                    Slide(onDone)
                }
                "unlock" -> PrimaryButton("Odblokuj telefon", glyph = "lock_open") { onUnlock() }
                "wrong" -> Pill(wrong ?: "To nie to")
            }
        }
    }
}

/** The camera, in the shape the sun has on the other alarms. */
@Composable
private fun Window(wake: Wake, onWrong: () -> Unit) {
    val haptics = rememberHaptics()
    val plan by wake.plan.collectAsStateWithLifecycle()
    var torch by remember { mutableStateOf(false) }
    var wrong by remember { mutableIntStateOf(0) }
    var blind by remember { mutableStateOf(!mayLook(wake.context)) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(wrong) { if (wrong > 0) { haptics.thud(); repeat(3) { shake.animateTo(if (it % 2 == 0) 14f else -14f, tween(60)) }; shake.animateTo(0f, Motion.fastSpatial()) } }
    Box(Modifier.size(320.dp).graphicsLayer { translationX = shake.value }, contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().clip(MaterialShapes.Cookie12Sided.toShape()).background(Tok.card), contentAlignment = Alignment.Center) {
            if (blind) Text("Aparat nie działa. Za chwilę wyłączysz ręką.", style = Ty.meta, color = Tok.text2, textAlign = TextAlign.Center, modifier = Modifier.padding(48.dp))
            else {
                var seen by remember { mutableStateOf("") }
                Scanner(torch, Modifier.fillMaxSize(), onBlind = { blind = true }) { text, _ ->
                    val print = Wake.print(text)
                    if (print == plan.code) wake.solve() else if (print != seen) { seen = print; wrong++; onWrong() }
                }
            }
        }
        if (!blind) RoundButton("flashlight_on", 56.dp, bg = if (torch) Tok.accent else Tok.control, tint = if (torch) Tok.onAccent else Tok.text, label = if (torch) "Zgaś latarkę" else "Zapal latarkę") { torch = !torch }
    }
}

/** The sun with the hour in it: restless while it rings, calm and full once it is day. */
@Composable
private fun Sun(force: Float, day: Float, hour: String, glyph: String?) {
    val loop = rememberInfiniteTransition(label = "sun")
    val turn by loop.animateFloat(0f, 360f, infiniteRepeatable(tween(36_000, easing = LinearEasing)), label = "turn")
    val beat by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(620), RepeatMode.Reverse), label = "beat")
    val morph = remember { Morph(MaterialShapes.Cookie12Sided, MaterialShapes.Sunny) }
    val yellow = Tok.palette("yellow"); val orange = Tok.palette("orange")
    val calm = reducedMotionFlag
    Box(Modifier.size(320.dp), contentAlignment = Alignment.Center) {
        for (ring in 2 downTo 0) Box(
            Modifier.size((212 + ring * 46).dp).graphicsLayer {
                val b = if (calm) 0f else beat * force
                scaleX = 1f + b * 0.035f * (ring + 1); scaleY = scaleX
                rotationZ = if (calm) 0f else if (ring % 2 == 0) turn else -turn
                alpha = when (ring) { 0 -> 1f; 1 -> 0.30f; else -> 0.14f }
            }.drawBehind { val p = morph.toPath(day.coerceIn(0f, 1f)); p.transform(Matrix().apply { scale(size.width, size.height) }); drawPath(p, lerp(Tones.container(orange), yellow, if (ring == 0) 0.25f + 0.75f * day else 0.6f)) },
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val ink = lerp(Tones.onContainer(orange), Tones.on(yellow), day)
            if (glyph != null) Glyph(glyph, size = 34.dp, tint = ink)
            Text(hour, style = Ty.countdown.copy(fontSize = 64.sp, lineHeight = 66.sp), color = ink)
        }
    }
}

/** Not a button: a hand that only flails does not find the whole way. */
@Composable
private fun Slide(onDone: () -> Unit) {
    val haptics = rememberHaptics()
    var at by remember { mutableFloatStateOf(0f) }
    val knob = 68.dp
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(84.dp).clip(CircleShape).background(Tok.control).semantics { role = Role.Button; contentDescription = "Wyłącz budzik"; onClick { onDone(); true } },
        contentAlignment = Alignment.CenterStart,
    ) {
        val way = with(LocalDensity.current) { (maxWidth - knob - 16.dp).toPx() }
        var ticks by remember { mutableIntStateOf(0) }
        Text("Wyłącz", style = Ty.button, color = Tok.text2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = (1f - at * 1.6f).coerceAtLeast(0f) })
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = at.coerceIn(0f, 1f) }.background(Brush.horizontalGradient(listOf(Tok.palette("orange").copy(alpha = 0.2f), Tok.palette("yellow").copy(alpha = 0.7f)))))
        Box(
            Modifier.padding(8.dp).offset { IntOffset((at * way).roundToInt(), 0) }.size(knob)
                // Before the turning: inside it the finger would be measured in turned axes.
                .draggable(
                    rememberDraggableState { d -> at = (at + d / way).coerceIn(0f, 1f); if ((at * 12).toInt() != ticks) { ticks = (at * 12).toInt(); haptics.tick() } },
                    Orientation.Horizontal, startDragImmediately = true,
                    onDragStopped = { val enough = at > 0.82f; if (enough) onDone(); animate(at, if (enough) 1f else 0f, animationSpec = Motion.spatial()) { v, _ -> at = v } },
                )
                .graphicsLayer { rotationZ = at * 200f }.clip(MaterialShapes.Sunny.toShape()).background(Tok.palette("yellow")),
            contentAlignment = Alignment.Center,
        ) { Glyph("chevron_right", Modifier.graphicsLayer { rotationZ = -at * 200f }, size = 30.dp, tint = Tones.on(Tok.palette("yellow"))) }
    }
}
