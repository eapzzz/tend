@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.school

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.onTone
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.ui.rise
import java.time.Instant
import java.time.ZoneId
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tend.core.school.Diary
import tend.core.school.DiaryNews
import kotlinx.datetime.toKotlinLocalDate
import tend.core.school.Marks
import tend.core.school.News
import tend.core.school.NewsKind
import tend.core.school.Sign

/*
 * News read like the history of a program: what came, what is different, what is gone. It lives in
 * one line under the title and unrolls from there over the day, like a blind.
 */

/** A lesson never simply appears: it changes or goes. News kept since before signs says it in its title. */
private val News.diff: Sign get() = if (kind == NewsKind.LESSON && sign == Sign.NEW) (if (title.startsWith("Odwołane")) Sign.GONE else Sign.CHANGED) else sign
private val Sign.glyph get() = when (this) { Sign.NEW -> "add"; Sign.CHANGED -> "swap_horiz"; Sign.GONE -> "remove" }
private val Sign.word get() = when (this) { Sign.NEW -> "nowe"; Sign.CHANGED -> "zmienione"; Sign.GONE -> "odwołane" }
private val Sign.color: Color get() = Tok.palette(when (this) { Sign.NEW -> "leaf"; Sign.CHANGED -> "yellow"; Sign.GONE -> "red" })

/** The one line: what is new, or how long ago nothing was. */
@Composable
fun Pulse(news: List<News>, running: Boolean, at: Long?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val fresh = news.filter { !it.seen }
    val bg by animateColorAsState(if (fresh.isNotEmpty()) Tok.accentContainer else Tok.card, Motion.effect(), label = "pulse")
    Box(modifier.clip(CircleShape).background(bg).clickable(onClickLabel = "Pokaż zmiany", onClick = onClick)) { PulseBody(fresh, running, at) }
}

@Composable
private fun PulseBody(fresh: List<News>, running: Boolean, at: Long?) {
    val ink = if (fresh.isNotEmpty()) Tok.onAccentContainer else Tok.text2
    var checked by remember { mutableStateOf("") }
    LaunchedEffect(at) { while (true) { checked = at?.let { Dates.relativeTime(it) }.orEmpty(); delay(20_000) } }
    Row(Modifier.fillMaxWidth().height(52.dp).padding(start = 9.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (fresh.isNotEmpty()) Box(Modifier.size(34.dp).clip(MaterialShapes.Cookie7Sided.toShape()).background(Tok.accent), contentAlignment = Alignment.Center) { Text("${fresh.size}", style = Ty.chip, color = Tok.onAccent) }
        else Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { Glyph("history", size = 20.dp, tint = ink) }
        Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            AnimatedContent(
                if (running) "Sprawdzam Librusa…" else fresh.firstOrNull()?.title ?: ("Nic nowego" + if (checked.isEmpty()) "" else ", sprawdzone $checked"),
                transitionSpec = { (slideInVertically(Motion.spatial()) { it / 2 } + fadeIn(tween(180, 40))) togetherWith (slideOutVertically(tween(140)) { -it / 2 } + fadeOut(tween(90))) }, label = "pulse",
            ) { Text(it, style = if (fresh.isNotEmpty()) Ty.rowStrong else Ty.meta, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Glyph("expand_more", size = 22.dp, tint = ink)
    }
}

/** The blind itself. [from] is where the line stands on the screen; the blind comes out of it and goes back into it. */
@Composable
fun Changelog(from: Rect?, news: List<News>, d: Diary, st: SchoolState, running: Boolean, at: Long?) {
    val ui = LocalUi.current
    val open = st.news
    val p = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(open) { if (reducedMotionFlag) p.snapTo(if (open) 1f else 0f) else p.animateTo(if (open) 1f else 0f, if (open) spring(0.78f, 300f) else spring(1f, 520f)) }
    if (!open && p.value < 0.002f || from == null) return
    // What was new when it opened stays marked until it closes.
    val fresh = remember { news.filter { !it.seen } }
    LaunchedEffect(Unit) { delay(900); fresh.map { it.id }.let { ui.data.school.seen(it); clearNotes(ui, it) } }
    PredictiveBackHandler(open) { held -> try { held.collect { p.snapTo(1f - it.progress * 0.16f) }; st.news = false } catch (e: CancellationException) { scope.launch { p.animateTo(1f, Motion.spatial()) }; throw e } }
    val status = WindowInsets.statusBars.getTop(LocalDensity.current)
    BoxWithConstraints(Modifier.fillMaxSize().semantics { paneTitle = "Co nowego" }) {
        val w = constraints.maxWidth; val h = constraints.maxHeight
        val side = with(LocalDensity.current) { 10.dp.toPx() }
        val to = Rect(side, status + side * 0.4f, w - side, h * 0.84f)
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = p.value.coerceIn(0f, 1f) * 0.62f }.background(Color.Black).clickable(remember { MutableInteractionSource() }, null, enabled = open) { st.news = false }.clearAndSetSemantics { })
        // It opens as the line was and closes as the line will be: nothing new any more.
        val said = if (open) fresh else news.filter { !it.seen }
        val line = if (said.isNotEmpty()) Tok.accentContainer else Tok.card
        val sheet = Tok.sheet
        Box(
            Modifier.layout { m, _ ->
                val r = lerp(from, to, p.value)
                val placed = m.measure(Constraints.fixed(r.width.roundToInt().coerceAtLeast(0), r.height.roundToInt().coerceAtLeast(0)))
                layout(w, h) { placed.place(r.left.roundToInt(), r.top.roundToInt()) }
            }.graphicsLayer { clip = true; shape = RoundedCornerShape(lerp(26f, 34f, p.value).coerceAtLeast(0f).dp) }.drawBehind { drawRect(lerp(line, sheet, (p.value * 2.5f).coerceIn(0f, 1f))) }
                .clickable(remember { MutableInteractionSource() }, null) { },
        ) {
            if (p.value < 0.4f) Box(Modifier.fillMaxWidth().graphicsLayer { alpha = (1f - p.value * 3.2f).coerceIn(0f, 1f) }) { PulseBody(said, running, at) }
            // Laid out once at its full size; the blind only uncovers it.
            with(LocalDensity.current) { Box(Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(to.width.toDp(), to.height.toDp()).graphicsLayer { alpha = ((p.value - 0.22f) / 0.5f).coerceIn(0f, 1f) }) { History(news, fresh.map { it.id }.toSet(), d, st) } }
        }
    }
}

@Composable
private fun History(news: List<News>, fresh: Set<String>, d: Diary, st: SchoolState) {
    val haptics = rememberHaptics()
    val opened = remember { System.currentTimeMillis() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 12.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Co nowego", style = Ty.editorTitle.copy(fontSize = Ty.navTitle.fontSize * 1.2f), modifier = Modifier.weight(1f))
            RoundButton("close", 44.dp, label = "Zamknij") { st.news = false }
        }
        if (news.isEmpty()) Column(Modifier.weight(1f).fillMaxWidth().padding(36.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Historia zacznie się od pierwszej zmiany", style = Ty.navTitle); Text("Nowa ocena, zastępstwo, przełożony sprawdzian: wszystko trafi tutaj.", style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(top = 6.dp))
        } else {
            val zone = ZoneId.systemDefault()
            val days = remember(news) { news.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.toList() }
            LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp)) {
                var base = 0
                days.forEach { (day, these) ->
                    val first = base
                    item(key = "d$day") { SectionLabel(near(day).replaceFirstChar(Char::uppercase), Modifier.padding(horizontal = 14.dp)) }
                    itemsIndexed(these, key = { _, n -> n.id }) { i, n ->
                        val time = Instant.ofEpochMilli(n.at).atZone(zone).let { hm(it.hour * 60 + it.minute) }
                        Entry(n, d, n.id in fresh, time.takeIf { i == 0 || these[i - 1].at != n.at }, i > 0, i < these.lastIndex, Modifier.rise(first + i, opened)) { haptics.tick(); st.news = false; if (!show(n, st, d)) st.news = true }
                    }
                    base += these.size
                }
            }
        }
        // A pull upwards rolls it back.
        Box(
            Modifier.fillMaxWidth().height(34.dp).pointerInput(Unit) { var y = 0f; detectVerticalDragGestures(onDragStart = { y = 0f }, onDragEnd = { if (y < -40) st.news = false }) { _, by -> y += by } }.clickable(onClickLabel = "Zwiń") { st.news = false }.semantics { contentDescription = "Zwiń" },
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.size(width = 36.dp, height = 5.dp).clip(CircleShape).background(Tok.text3)) }
    }
}

/** One change: its sign on the line of time, and what it is about. */
@Composable
private fun Entry(n: News, d: Diary, fresh: Boolean, time: String?, above: Boolean, below: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val mark = if (n.kind == NewsKind.MARK) d.grades.firstOrNull { it.id == n.about } else null
    val sign = n.diff
    val body = DiaryNews.told(n, Instant.ofEpochMilli(n.at).atZone(ZoneId.systemDefault()).toLocalDate().toKotlinLocalDate(), Dates.today().toKotlinLocalDate())
    val rail = Tok.control
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).semantics(mergeDescendants = true) { stateDescription = if (fresh) "${sign.word}, jeszcze nie widziane" else sign.word }
            .drawBehind { val x = 40.dp.toPx(); val y = 27.dp.toPx(); if (above) drawLine(rail, Offset(x, 0f), Offset(x, y), 3.dp.toPx()); if (below) drawLine(rail, Offset(x, y), Offset(x, size.height), 3.dp.toPx()) }
            .heightIn(min = 58.dp).padding(start = 22.dp, end = 18.dp, top = 9.dp, bottom = 9.dp),
    ) {
        if (mark != null) MarkTile(mark.value, Marks.number(mark.value, d.gradingSystem), 36.dp, Modifier.widthIn(max = 36.dp), style = Ty.chip)
        else Box(Modifier.size(36.dp).clip(if (sign == Sign.NEW) CircleShape else if (sign == Sign.CHANGED) MaterialShapes.Cookie4Sided.toShape() else RoundedCornerShape(11.dp)).background(if (fresh) sign.color else Tones.container(sign.color)), contentAlignment = Alignment.Center) { Glyph(sign.glyph, size = 20.dp, tint = if (fresh) sign.color.onTone else Tones.onContainer(sign.color), weight = 700) }
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 8.dp, top = 1.dp)) {
            Text(if (mark != null && sign == Sign.NEW) d.subject(mark.subjectId).replaceFirstChar(Char::uppercase) else n.title, style = Ty.rowStrong, color = if (fresh) Tok.text else Tok.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (body.isNotBlank()) Text(body.replace(" · ", ", ").replace(" o ", " o\u00A0"), style = Ty.footnote, color = if (fresh) Tok.text2 else Tok.text3, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        if (time != null) Text(time, style = Ty.hour, color = Tok.text3, modifier = Modifier.padding(top = 5.dp))
    }
}
