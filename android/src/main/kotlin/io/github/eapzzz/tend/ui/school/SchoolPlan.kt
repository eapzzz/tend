@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package io.github.eapzzz.tend.ui.school

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.graphics.shapes.Morph
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Pill
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.mini.card
import io.github.eapzzz.tend.ui.onTone
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Pl
import tend.core.School
import tend.core.school.Attendance
import tend.core.school.Block
import tend.core.school.Diary
import tend.core.school.Marks
import tend.core.school.TestAhead
import tend.core.school.Tests
import tend.core.school.Timetable
import tend.core.school.Twist

/*
 * The timetable: hours down the side, lessons as long as they last. An ordinary lesson has no
 * colour at all, so whatever has one is different from every other week: a swap, a hole, a test.
 */

internal fun LocalDate.monday(): LocalDate = minusDays((dayOfWeek.value - 1).toLong())
internal fun hm(minute: Int) = "${minute / 60}:${(minute % 60).toString().padStart(2, '0')}"
fun lessonsWord(n: Int) = "$n ${Pl.plural(n.toLong(), "lekcja", "lekcje", "lekcji")}"

/** What each kind of change looks like, here and wherever else it is told. */
internal val Twist.color: Color get() = Tok.palette(when (this) { Twist.OFF -> "red"; Twist.SWAP -> "yellow"; Twist.ROOM -> "night" })
internal val Twist.word: String get() = when (this) { Twist.OFF -> "Odwołana"; Twist.SWAP -> "Zastępstwo"; Twist.ROOM -> "Inna sala" }
internal val TestColor: Color get() = Tok.palette("coral")

private val Side = 16.dp
/** The hours. The days stand over their columns in both views, so nothing jumps between them. */
private val Rail: Dp @Composable get() = 42.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
private const val BACK = 5
private const val WEEKS = 11

/** A day and its week are one picture, near and far: a lesson keeps its place in it. */
private class Zoom(val shared: SharedTransitionScope, val seen: AnimatedVisibilityScope)
private val LocalZoom = compositionLocalOf<Zoom?> { null }
private val zoomed = BoundsTransform { _, _ -> spring(dampingRatio = 0.84f, stiffness = 340f) }

@Composable
private fun Modifier.zooms(key: String): Modifier {
    val z = LocalZoom.current
    if (z == null || reducedMotionFlag) return this
    return with(z.shared) { this@zooms.sharedBounds(rememberSharedContentState(key), z.seen, fadeIn(tween(180, 60)), fadeOut(tween(160)), zoomed, resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds) }
}

/** Words keep their size while the lesson around them grows or shrinks. */
@Composable
private fun Modifier.steady(): Modifier {
    val z = LocalZoom.current
    return if (z == null || reducedMotionFlag) this else with(z.shared) { this@steady.skipToLookaheadSize() }
}

@Composable
fun Timetables(d: Diary, day: LocalDate, today: LocalDate, now: Int, st: SchoolState) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val origin = remember(today) { today.monday().minusWeeks(BACK.toLong()) }
    fun page(x: LocalDate) = ChronoUnit.WEEKS.between(origin, x.monday()).toInt().coerceIn(0, WEEKS - 1)
    val strip = rememberPagerState(initialPage = page(day)) { WEEKS }
    LaunchedEffect(day) { if (page(day) != strip.currentPage) strip.animateScrollToPage(page(day)) }
    // A week nobody has looked at yet is fetched when it comes to rest.
    val asked = remember { HashSet<LocalDate>() }
    LaunchedEffect(strip.settledPage) {
        val monday = origin.plusWeeks(strip.settledPage.toLong())
        if ((0L..4L).none { monday.plusDays(it).toString() in d.timetable } && asked.add(monday)) ui.launch { runCatching { ui.data.school.week(monday.toKotlinLocalDate()) } }
    }
    fun pick(x: LocalDate, lesson: Int? = null) { st.day = x; st.lesson = lesson; st.week = false }

    Column(Modifier.fillMaxWidth()) {
        Head(d, day, origin.plusWeeks(strip.targetPage.toLong()), today, now, st.week) { haptics.tick(); st.lesson = null; st.week = !st.week }
        HorizontalPager(strip, Modifier.fillMaxWidth().padding(bottom = 10.dp), userScrollEnabled = !st.week, contentPadding = PaddingSide, pageSpacing = Side) { p ->
            val monday = origin.plusWeeks(p.toLong())
            Row(Modifier.fillMaxWidth().padding(start = Rail)) {
                daysOf(d, monday).forEach { x ->
                    DayDot(d, x, !st.week && x == day, x == today, Modifier.weight(1f)) { if (st.week || x != day) haptics.tick(); pick(x) }
                }
            }
        }
        SharedTransitionLayout {
            AnimatedContent(
                st.week, transitionSpec = {
                    if (reducedMotionFlag) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                    else fadeIn(tween(220, 90)) togetherWith fadeOut(tween(150)) using SizeTransform(clip = false) { _, _ -> Motion.spatial() }
                }, label = "zoom",
            ) { far ->
                CompositionLocalProvider(LocalZoom provides Zoom(this@SharedTransitionLayout, this)) {
                    if (far) Weeks(d, origin, strip, today, now) { x, from -> haptics.tick(); pick(x, from) }
                    else Days(d, day, today, now, st) { step -> generateSequence(day.plusDays(step.toLong())) { it.plusDays(step.toLong()) }.first { it.dayOfWeek < DayOfWeek.SATURDAY || d.lessons(it.toKotlinLocalDate()).isNotEmpty() }.takeIf { it >= origin && it < origin.plusWeeks(WEEKS.toLong()) }?.let { haptics.tick(); pick(it) } }
                }
            }
        }
    }
}
private val PaddingSide = androidx.compose.foundation.layout.PaddingValues(horizontal = Side)

private fun daysOf(d: Diary, monday: LocalDate) = (0L..6L).map(monday::plusDays).filter { it.dayOfWeek < DayOfWeek.SATURDAY || d.lessons(it.toKotlinLocalDate()).isNotEmpty() }

/** Which day or week this is and how long it takes; when that differs from every other week, it says so in colour. */
@Composable
private fun Head(d: Diary, day: LocalDate, monday: LocalDate, today: LocalDate, now: Int, week: Boolean, onSwitch: () -> Unit) {
    val title = if (week) "Tydzień" else when (ChronoUnit.DAYS.between(today, day)) { 0L -> "Dziś"; 1L -> "Jutro"; else -> Dates.weekday(day).replaceFirstChar(Char::uppercase) }
    val sub: Pair<String, Boolean> = remember(d, day, monday, today, now, week) {
        if (week) {
            val last = daysOf(d, monday).last()
            val changes = daysOf(d, monday).sumOf { x -> if (d.freeDay(x.toKotlinLocalDate()) != null) 0 else Timetable.blocks(d, x.toKotlinLocalDate()).count { it.twist != null } }
            (if (monday.month == last.month) "${monday.dayOfMonth}–${Dates.dayMonth(last)}" else "${Dates.dayMonth(monday)} – ${Dates.dayMonth(last)}") + (if (changes > 0) ", $changes ${Pl.plural(changes.toLong(), "zmiana", "zmiany", "zmian")}" else "") to (changes > 0)
        } else {
            val k = day.toKotlinLocalDate()
            val held = Timetable.blocks(d, k).filter { it.twist != Twist.OFF }
            val moved = Timetable.changes(d, k, 1).firstOrNull()
            val date = if (ChronoUnit.DAYS.between(today, day) in 0L..1L) Dates.long(day) else Dates.dayMonth(day)
            when {
                held.isEmpty() || d.freeDay(k) != null -> date to false
                moved?.start != null -> "Zaczynasz później, o ${hm(held.first().from)}" to true
                moved?.end != null -> "Kończysz wcześniej, o ${hm(held.last().to)}" to true
                day == today && now < held.first().from -> "Zaczynasz o ${hm(held.first().from)}, za ${Pl.minutes(held.first().from - now)}" to false
                day == today && now < held.last().to -> "Kończysz o ${hm(held.last().to)}" to false
                day == today -> "Koniec na dziś" to false
                else -> "$date, ${hm(held.first().from)}–${hm(held.last().to)}" to false
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = Side, top = 18.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            AnimatedContent(title, transitionSpec = { fadeIn(tween(200, 50)) togetherWith fadeOut(tween(90)) using SizeTransform(clip = false) }, label = "title") { Text(it, style = Ty.editorTitle.copy(fontSize = 26.sp, lineHeight = 30.sp), maxLines = 1) }
            AnimatedContent(sub, transitionSpec = { fadeIn(tween(200, 50)) togetherWith fadeOut(tween(90)) using SizeTransform(clip = false) }, label = "sub") { (t, odd) -> Text(t, style = if (odd) Ty.chip else Ty.meta, color = if (odd) Twist.SWAP.color else Tok.text2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)) }
        }
        Spacer(Modifier.width(10.dp))
        Pill(if (week) "Dzień" else "Tydzień", glyph = if (week) "today" else "calendar_view_week", onClick = onSwitch)
    }
}

/** A day over its column. The chosen one blooms into a cookie; the dots say what waits there. */
@Composable
private fun DayDot(d: Diary, x: LocalDate, on: Boolean, today: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val k = x.toKotlinLocalDate()
    val free = d.freeDay(k) != null || d.timetable[x.toString()]?.isEmpty() == true
    val tests = remember(d, x) { Tests.on(d, k).size }
    val changed = remember(d, x) { !free && Timetable.blocks(d, k).any { it.twist != null } }
    val bloom by animateFloatAsState(if (on) 1f else 0f, Motion.fastSpatial(), label = "bloom")
    val bg by animateColorAsState(if (on) Tok.accent else if (today) Tok.accentContainer else Tok.control.copy(alpha = 0f), Motion.effect(), label = "bg")
    val fg by animateColorAsState(if (on) Tok.onAccent else if (free) Tok.text3 else Tok.text, Motion.effect(), label = "fg")
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick).semantics { selected = on; contentDescription = Dates.long(x) + (if (changed) ", zmiany w planie" else "") + if (tests > 0) ", sprawdziany: $tests" else "" }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(Dates.dayShort(x).substringBefore(' '), style = Ty.weekday, color = if (on || today) Tok.accent else Tok.text3)
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier.size(44.dp).graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else 40f * bloom; val s = 0.92f + 0.08f * bloom; scaleX = s; scaleY = s }.drawBehind {
                val path = morph.toPath(bloom.coerceIn(0f, 1f))
                path.transform(Matrix().apply { scale(size.width, size.height) })
                drawPath(path, bg)
            },
            contentAlignment = Alignment.Center,
        ) { Text("${x.dayOfMonth}", style = Ty.dayNumber, color = fg, modifier = Modifier.graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else -40f * bloom }) }
        Row(Modifier.height(11.dp).padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            if (changed) Box(Modifier.size(width = 12.dp, height = 6.dp).clip(CircleShape).background(Twist.SWAP.color))
            repeat(tests.coerceAtMost(3)) { Box(Modifier.size(6.dp).clip(CircleShape).background(TestColor)) }
        }
    }
}

// ---------------------------------------------------------------- one day

@Composable
private fun Days(d: Diary, day: LocalDate, today: LocalDate, now: Int, st: SchoolState, onStep: (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    val pulled = remember { Animatable(0f) }
    val far = with(LocalDensity.current) { 34.dp.toPx() }
    AnimatedContent(
        day,
        // The day gives under the finger and lets go past a point: the next one comes from that side.
        Modifier.pointerInput(onStep) {
            detectHorizontalDragGestures(
                onDragEnd = { val v = pulled.value; if (abs(v) > far) onStep(if (v < 0) 1 else -1); scope.launch { pulled.animateTo(0f, Motion.spatial()) } },
                onDragCancel = { scope.launch { pulled.animateTo(0f, Motion.spatial()) } },
            ) { change, by -> change.consume(); scope.launch { pulled.snapTo(pulled.value + by * 0.4f) } }
        }.graphicsLayer { translationX = pulled.value },
        transitionSpec = {
            val side = if (targetState > initialState) 1 else -1
            if (reducedMotionFlag) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
            else (slideInHorizontally(Motion.spatial()) { side * it / 4 } + fadeIn(tween(200, 60))) togetherWith (slideOutHorizontally(Motion.spatial()) { -side * it / 4 } + fadeOut(tween(110))) using SizeTransform(clip = false) { _, _ -> Motion.spatial() }
        }, label = "day",
    ) { shown -> Day(d, shown, today, now, st) }
}

@Composable
private fun Day(d: Diary, day: LocalDate, today: LocalDate, now: Int, st: SchoolState) {
    val k = day.toKotlinLocalDate()
    val blocks = remember(d, day) { Timetable.blocks(d, k) }
    val loose = remember(d, day) { Timetable.loose(d, k) }
    val others = remember(d, day) { d.homeworks.filter { it.date?.take(10) == day.toString() && !Tests.isTest(d, it) } }
    val due = remember(d, day) { d.homeworkAssignments.filter { it.dueDate?.take(10) == day.toString() } }
    val free = d.freeDay(k)
    Column(Modifier.fillMaxWidth().padding(horizontal = Side)) {
        when {
            free != null -> Free(free.name.trim().trimEnd('.').ifBlank { "Dzień wolny" }, "Bez szkoły", "sunny")
            blocks.isEmpty() && day.toString() !in d.timetable -> Free("Planu jeszcze nie ma", "Szkoła pokaże go bliżej tego tygodnia", "calendar_clock")
            blocks.isEmpty() -> Free("Wolne", "Żadnych lekcji", "sunny")
            else -> blocks.forEachIndexed { i, b ->
                val before = blocks.getOrNull(i - 1)
                if (before != null) Pause(before, b, if (day == today) now else null)
                Lesson(b, d, day, today, now, st)
            }
        }
        loose.forEach { t -> Row(Modifier.padding(start = Rail, top = 10.dp)) { Note(t, "note/${t.id}", Modifier.fillMaxWidth(), d.subject(t.subjectId).takeIf { t.subjectId != null }) { st.open(Level.Test(t.id, "note")) } } }
        (others.map { (d.homeworkCategories[it.categoryId] ?: "Terminarz") to listOfNotNull(time(" ".repeat(11) + it.timeFrom.orEmpty()), it.content.trim()).joinToString(", ") } +
            due.map { "Do oddania: ${it.topic.trim()}" to it.text.trim() }).forEach { (title, text) ->
            Column(Modifier.padding(start = Rail, top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Tok.secondaryContainer).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(title, style = Ty.rowStrong, color = Tok.onSecondaryContainer)
                if (text.isNotBlank()) Text(text, style = Ty.footnote, color = Tok.onSecondaryContainer, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
        d.luckyNumber?.takeIf { it.day?.take(10) == day.toString() }?.let { l -> Box(Modifier.padding(start = Rail, top = 12.dp)) { Lucky(l.number, l.number == d.studentNumber) } }
    }
}

/** The gap between two lessons: as tall as it is long, and counting while it lasts. */
@Composable
private fun Pause(before: Block, next: Block, now: Int?) {
    val long = next.from - before.to
    val on = now != null && now >= before.to && now < next.from
    val h by animateDpAsState(if (on) 34.dp else (long * 0.45f).dp.coerceIn(3.dp, 14.dp), Motion.spatial(), label = "pause")
    Box(Modifier.fillMaxWidth().heightIn(min = h), contentAlignment = Alignment.CenterStart) {
        if (on) Row(Modifier.padding(start = Rail), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).clip(CircleShape).background(Tok.accent)); Text("Przerwa, jeszcze ${next.from - now!!} min", style = Ty.chip, color = Tok.accent, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/** 45 minutes are about one line of text; two lessons in a row are twice that. */
private fun tall(minutes: Int): Dp = (minutes * 0.95f).dp.coerceAtLeast(56.dp)

@Composable
private fun Lesson(b: Block, d: Diary, day: LocalDate, today: LocalDate, now: Int, st: SchoolState) {
    val haptics = rememberHaptics()
    val open = st.lesson == b.from
    val off = b.twist == Twist.OFF
    val live = day == today && now >= b.from && now < b.to && !off
    val past = day < today || day == today && now >= b.to
    val round by animateDpAsState(if (open) 28.dp else 18.dp, Motion.spatial(), label = "round")
    val shape = RoundedCornerShape(round)
    val color by animateColorAsState(if (b.twist == Twist.SWAP) Tones.container(Twist.SWAP.color) else if (live) Tok.accentContainer else if (open) Tok.control else Tok.card, Motion.effect(), label = "lesson")
    val ink = when { b.twist == Twist.SWAP -> Tones.onContainer(Twist.SWAP.color); live -> Tok.onAccentContainer; off -> Tok.text2; else -> Tok.text }
    val done by animateFloatAsState(if (live) (now - b.from) / (b.to - b.from).toFloat() else 0f, Motion.slowSpatial(), label = "done")
    val wash = Tok.accent.copy(alpha = 0.22f)
    // A long name, or a room with a name of its own, leaves no place for a note next to it.
    val scale = LocalDensity.current.fontScale
    val beside = d.subject(b.subjectId).let { it.length * scale <= 21 && it.split(' ').maxOf(String::length) * scale <= 11 } && (d.room(b.first.classroomId)?.length ?: 0) <= 4
    // Opened from "Przed tobą" or close to the dock, it comes to where all of it can be read.
    val bring = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    var taken by remember { mutableStateOf(IntSize.Zero) }
    LaunchedEffect(open) { if (open) { delay(340); bring.bringIntoView(with(density) { Rect(0f, -70.dp.toPx(), taken.width.toFloat(), taken.height + 120.dp.toPx()) }) } }
    Row(Modifier.fillMaxWidth().bringIntoViewRequester(bring).onSizeChanged { taken = it }) {
        Text(hm(b.from), style = Ty.hour, color = if (live) Tok.accent else Tok.text3, softWrap = false, modifier = Modifier.width(Rail).padding(top = 7.dp).alpha(if (past && !live) 0.6f else 1f))
        Column(
            Modifier.zooms("$day/${b.from}").fillMaxWidth().alpha(if (past && !open) 0.55f else 1f)
                .then(if (off) Modifier.hole(shape = round, color = Twist.OFF.color).clip(shape) else Modifier.clip(shape).background(color).drawBehind { if (done > 0f) drawRect(wash, size = Size(size.width, size.height * done)) })
                .clickable(onClickLabel = if (open) "Zwiń" else "Szczegóły") { haptics.tick(); st.lesson = if (open) null else b.from }
                .semantics { stateDescription = listOfNotNull(b.twist?.word, if (live) "trwa" else null, if (open) "rozwinięte" else null).joinToString(", ") },
        ) {
            Row(Modifier.steady().fillMaxWidth().heightIn(min = if (off || !beside && b.test != null) 56.dp else tall(b.to - b.from)).padding(start = 16.dp, end = 14.dp, top = 9.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (b.twist != null && b.twist != Twist.ROOM) Word(b.twist!!, ink)
                    if (off) Struck(d.subject(b.subjectId), Ty.taskTitle, ink, Twist.OFF.color)
                    else Text(d.subject(b.subjectId).replaceFirstChar(Char::uppercase), style = Ty.taskTitle, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    b.instead?.let { was -> Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) { Text("zamiast ", style = Ty.footnote, color = ink); Struck(d.subject(was), Ty.footnote, ink, ink) } }
                    if (live) Text("Jeszcze ${b.to - now} min", style = Ty.chip, color = ink, modifier = Modifier.padding(top = 3.dp))
                }
                if (beside) b.test?.let { t -> Note(t, "note/${t.id}", Modifier.padding(start = 8.dp).widthIn(min = 92.dp, max = 130.dp)) { st.open(Level.Test(t.id, "note")) } }
                if (!off) d.room(b.first.classroomId)?.let { Room(it, b.twist == Twist.ROOM, ink) }
            }
            if (!beside) b.test?.let { t -> Note(t, "note/${t.id}", Modifier.padding(start = 16.dp, end = 40.dp, bottom = 14.dp).fillMaxWidth()) { st.open(Level.Test(t.id, "note")) } }
            AnimatedVisibility(open, enter = expandVertically(Motion.spatial()) + fadeIn(tween(200, 80)), exit = shrinkVertically(Motion.spatial()) + fadeOut(tween(90))) { Details(b, d, day, today, now, ink, st) }
        }
    }
}

/** "21", or "sala gimn." for one with a name. In another room than usual it is filled. */
@Composable
private fun Room(room: String, changed: Boolean, ink: Color) {
    val number = room.length <= 4
    val night = Twist.ROOM.color
    Column(Modifier.padding(start = 10.dp).then(if (changed) Modifier.clip(RoundedCornerShape(12.dp)).background(night).padding(horizontal = 10.dp, vertical = 6.dp) else Modifier).semantics(mergeDescendants = true) { contentDescription = School.room(room) + if (changed) ", inna niż zwykle" else "" }, horizontalAlignment = Alignment.End) {
        if (changed) Text("inna sala", style = Ty.hour, color = night.onTone)
        Text(room, style = if (number) Ty.navTitle else Ty.chip, color = if (changed) night.onTone else ink, maxLines = 2, textAlign = TextAlign.End, modifier = Modifier.widthIn(max = 92.dp))
    }
}

@Composable
private fun Word(t: Twist, ink: Color) = Row(Modifier.padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
    val c = if (t == Twist.OFF) t.color else ink
    Glyph(if (t == Twist.OFF) "event_busy" else "swap_horiz", size = 16.dp, tint = c); Text(t.word, style = Ty.weekday, color = c, modifier = Modifier.padding(start = 5.dp))
}

/** Crossed out by hand: the line is drawn the first time it is seen. */
@Composable
private fun Struck(text: String, style: TextStyle, ink: Color, line: Color, fit: TextAutoSize? = null) {
    val p = drawnOnce(420, 260)
    Text(text, style = style, color = ink, maxLines = 1, softWrap = fit == null, overflow = if (fit == null) TextOverflow.Ellipsis else TextOverflow.Clip, autoSize = fit, modifier = Modifier.drawWithContent { drawContent(); val y = size.height * 0.56f; if (p > 0f) drawLine(line, Offset(-2.dp.toPx(), y), Offset((size.width + 2.dp.toPx()) * p, y - 1.5.dp.toPx()), 2.dp.toPx(), StrokeCap.Round) })
}

/** What is left of a lesson that will not happen: its place. */
private fun Modifier.hole(shape: Dp, color: Color) = drawBehind {
    val w = 2.dp.toPx()
    drawRoundRect(color.copy(alpha = 0.75f), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(shape.toPx()), style = Stroke(w, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 6.dp.toPx()))))
}

private val Paper = GenericShape { s, _ -> val r = s.minDimension * 0.08f; val f = s.minDimension * 0.28f; moveTo(r, 0f); lineTo(s.width - r, 0f); quadraticTo(s.width, 0f, s.width, r); lineTo(s.width, s.height - f); lineTo(s.width - f, s.height); lineTo(r, s.height); quadraticTo(0f, s.height, 0f, s.height - r); lineTo(0f, r); quadraticTo(0f, 0f, r, 0f); close() }

/** A test the way one marks it on a paper plan: a note stuck on the lesson, a little crooked, with a corner coming off. */
@Composable
fun Note(t: TestAhead, key: String, modifier: Modifier = Modifier, over: String? = null, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    var seen by rememberSaveable(t.id) { mutableStateOf(false) }
    val p = remember { Animatable(if (seen || reducedMotionFlag) 1f else 0f) }
    LaunchedEffect(Unit) { seen = true; if (p.value < 1f) { delay(240); p.animateTo(1f, Motion.fastSpatial()) } }
    val paper = TestColor
    val ink = paper.onTone
    // In flight it lies straight; landed, it sticks a little crooked again.
    val f = LocalFlight.current
    val tilt by animateFloatAsState(if (f != null && key in f.cards && f.shared.isTransitionActive) 0f else if (over == null) -2.5f else -0.8f, Motion.fastSpatial(), label = "tilt")
    Box(modifier.graphicsLayer { rotationZ = lerp(-16f, tilt, p.value); val s = lerp(1.35f, 1f, p.value); scaleX = s; scaleY = s; alpha = (p.value * 2).coerceIn(0f, 1f); transformOrigin = TransformOrigin(0.5f, 0f) }) {
        Column(
            Modifier.seedCard(key, RoundedCornerShape(6.dp), paper).clip(Paper).drawBehind {
                val f = size.minDimension * 0.28f
                drawPath(Path().apply { moveTo(size.width - f, size.height); lineTo(size.width - f, size.height - f); lineTo(size.width, size.height - f); close() }, ink.copy(alpha = 0.34f))
            }.clickable { haptics.tick(); onClick() }.padding(start = 11.dp, end = 11.dp, top = 8.dp, bottom = 9.dp),
        ) {
            if (over != null) Text(over, style = Ty.rowStrong, color = ink)
            Text(t.kind, style = Ty.weekday, color = ink, maxLines = 1)
            if (t.about.isNotBlank()) Text(t.about, style = Ty.footnote, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 12.dp))
        }
    }
}

/** What one wants to know about a lesson before walking into it. */
@Composable
private fun Details(b: Block, d: Diary, day: LocalDate, today: LocalDate, now: Int, ink: Color, st: SchoolState) {
    val k = today.toKotlinLocalDate()
    val id = b.subjectId
    val info = remember(d, b, day, today) {
        val marks = d.grades.filter { it.subjectId == id && it.ordinary }.sortedByDescending { it.addDate ?: "" }
        val semester = Marks.latest(d, k)
        val average = Marks.sums(d, marks.filter { it.semester == null || it.semester == semester }).average
        val came = Attendance.tally(Attendance.records(d, Attendance.latest(d, k)).filter { it.subjectId == id })
        val topics = d.lessonTopics.filter { it.subjectId == id && it.topic.isNotBlank() && it.date != null }
        val own = topics.firstOrNull { it.date!!.take(10) == day.toString() && it.lessonNo in b.lessons.map { l -> l.lessonNo } }
        val last = own ?: topics.filter { it.date!!.take(10) < day.toString() }.maxByOrNull { it.date!! }
        val test = Tests.ahead(d, k).firstOrNull { it.subjectId == id && it.id != b.test?.id }
        val next = (1L..14L).map(day::plusDays).firstNotNullOfOrNull { x -> Timetable.blocks(d, x.toKotlinLocalDate()).firstOrNull { it.subjectId == id && it.twist != Twist.OFF }?.let { x to it } }
        Info(marks.take(6), average, came, own != null, last, test, next)
    }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Fact("Kiedy", ink) { Said("${hm(b.from)}–${hm(b.to)}" + (b.numbers?.let { ", $it. lekcja" } ?: ""), ink) }
        d.teacher(b.first.teacherId)?.let { Fact("Kto", ink) { Said(it, ink) } }
        b.first.original?.let { o ->
            val was = listOfNotNull(o.subjectId?.let(d::subject), d.room(o.classroomId)?.let(School::room), d.teacher(o.teacherId)).joinToString(", ")
            if (was.isNotBlank()) Fact("Miało być", ink) { Said(was, ink) }
        }
        b.first.substitutionNote?.takeIf { it.isNotBlank() }?.let { Fact("Dopisek", ink) { Said(it.trim(), ink) } }
        info.topic?.let { t -> Fact(if (info.own) "Temat" else "Ostatnio", ink) { Said(t.topic.trim() + if (info.own) "" else day(t.date)?.let { ", ${near(it)}" }.orEmpty(), ink) } }
        if (info.marks.isNotEmpty()) Fact("Oceny", ink) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), maxLines = 1) { info.marks.forEach { m -> MarkTile(m.value, Marks.number(m.value, d.gradingSystem), 30.dp, quiet = !Marks.counts(d, m)) } }
        }
        info.average?.let { Fact("Średnia", ink) { Said(avg(it), ink) } }
        if (info.came.held > 0) Fact("Opuszczone", ink) { Said("${info.came.absent} z ${info.came.held}", ink) }
        info.test?.let { t -> Fact(t.kind, ink) { Said(until(LocalDate.parse(t.date.toString()), today) + if (t.about.isBlank()) "" else ": ${t.about}", ink, Modifier.clip(RoundedCornerShape(8.dp)).clickable { st.open(Level.Test(t.id, "fact")) }) } }
        info.next?.let { (x, n) -> Fact("Następna", ink) { Said("${Dates.weekday(x)} ${hm(n.from)}", ink) } }
        if (id != null) Row(Modifier.padding(top = 4.dp).clip(CircleShape).background(ink.copy(alpha = 0.12f)).clickable { st.open(Level.Subject(id)) }.heightIn(min = 44.dp).padding(start = 18.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Cały przedmiot", style = Ty.chip, color = ink); Glyph("arrow_forward", Modifier.padding(start = 8.dp), size = 18.dp, tint = ink)
        }
    }
}

private class Info(val marks: List<tend.core.school.Mark>, val average: Double?, val came: tend.core.school.Tally, val own: Boolean, val topic: tend.core.school.LessonTopic?, val test: TestAhead?, val next: Pair<LocalDate, Block>?)

@Composable
private fun Fact(name: String, ink: Color, content: @Composable () -> Unit) = Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }) {
    Text(name, style = Ty.footnote, color = ink.copy(alpha = 0.72f), modifier = Modifier.width(92.dp).padding(top = 2.dp)); Box(Modifier.weight(1f)) { content() }
}

@Composable
private fun Said(text: String, ink: Color, modifier: Modifier = Modifier) = Text(text, style = Ty.rowStrong.copy(fontSize = 15.sp, lineHeight = 20.sp), color = ink, modifier = modifier)

/** "dziś", "jutro", "za 11 dni". */
internal fun until(x: LocalDate, today: LocalDate) = when (val n = ChronoUnit.DAYS.between(today, x)) { 0L -> "dziś"; 1L -> "jutro"; else -> "za ${Pl.days(n)}" }

/** The lucky number, loud only when it is the student's own. */
@Composable
private fun Lucky(number: Int, mine: Boolean) {
    if (!mine) return Text("Szczęśliwy numerek: $number", style = Ty.footnote, color = Tok.text3)
    val turn = if (!reducedMotionFlag) rememberInfiniteTransition(label = "lucky").animateFloat(0f, 360f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "turn") else null
    Row(Modifier.clip(CircleShape).background(Tok.tertiaryContainer).padding(start = 5.dp, end = 14.dp, top = 5.dp, bottom = 5.dp).semantics(mergeDescendants = true) { contentDescription = "Szczęśliwy numerek $number, to ty" }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn?.value ?: 0f }.clip(MaterialShapes.Clover4Leaf.toShape()).background(Tok.tertiary))
            Text("$number", style = Ty.hour, color = Tok.tertiary.onTone)
        }
        Text("Szczęśliwy numerek to ty!", style = Ty.weekday, color = Tok.onTertiaryContainer, modifier = Modifier.padding(start = 9.dp))
    }
}

@Composable
private fun Free(title: String, body: String, glyph: String) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) { Box(Modifier.fillMaxSize().clip(MaterialShapes.Cookie12Sided.toShape()).background(Tok.tertiaryContainer)); Glyph(glyph, size = 30.dp, tint = Tok.onTertiaryContainer) }
    Column(Modifier.padding(start = 16.dp)) { Text(title, style = Ty.navTitle); Text(body, style = Ty.meta, color = Tok.text2) }
}

// ---------------------------------------------------------------- the week

@Composable
private fun Weeks(d: Diary, origin: LocalDate, strip: PagerState, today: LocalDate, now: Int, onPick: (LocalDate, Int?) -> Unit) {
    val grid = rememberPagerState(initialPage = strip.currentPage) { WEEKS }
    // The days above move with the week under the finger.
    LaunchedEffect(grid) { snapshotFlow { grid.currentPage to grid.currentPageOffsetFraction }.collect { (p, f) -> strip.scrollToPage(p, f) } }
    HorizontalPager(grid, Modifier.fillMaxWidth(), contentPadding = PaddingSide, pageSpacing = Side, verticalAlignment = Alignment.Top) { p -> Week(d, origin.plusWeeks(p.toLong()), today, now, onPick) }
}

@Composable
private fun Week(d: Diary, monday: LocalDate, today: LocalDate, now: Int, onPick: (LocalDate, Int?) -> Unit) {
    val days = daysOf(d, monday)
    val plan = remember(d, monday) { days.associateWith { x -> if (d.freeDay(x.toKotlinLocalDate()) != null) emptyList() else Timetable.blocks(d, x.toKotlinLocalDate()) } }
    val all = plan.values.flatten()
    if (all.isEmpty()) return Box(Modifier.fillMaxWidth()) {
        val free = days.firstNotNullOfOrNull { d.freeDay(it.toKotlinLocalDate()) }
        if (free != null) Free(free.name.trim().trimEnd('.').ifBlank { "Wolne" }, "Cały tydzień bez szkoły", "sunny") else Free("Planu jeszcze nie ma", "Szkoła pokaże go bliżej tego tygodnia", "calendar_clock")
    }
    val start = all.minOf { it.from }
    val end = all.maxOf { it.to }
    // Larger letters need taller lessons.
    val unit = 0.78f * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
    fun y(m: Int) = ((m - start) * unit).dp
    val hours = remember(d, monday) { all.flatMap { it.lessons }.mapNotNull { tend.core.school.hhmm(it.hourFrom)?.let(School::minutes) }.distinct().sorted().fold(listOf<Int>()) { l, m -> if (l.isEmpty() || (m - l.last()) * 0.78f >= 15f) l + m else l } }
    Row(Modifier.fillMaxWidth().height(y(end) + 2.dp)) {
        Box(Modifier.width(Rail).fillMaxSize()) { hours.forEach { Text(hm(it), style = Ty.hour.copy(fontSize = 10.sp), color = Tok.text3, softWrap = false, modifier = Modifier.offset(y = y(it) + 2.dp)) } }
        days.forEach { x ->
            Box(Modifier.weight(1f).fillMaxSize().padding(horizontal = 1.5.dp)) {
                val blocks = plan.getValue(x)
                if (blocks.isEmpty()) Away(d.freeDay(x.toKotlinLocalDate())?.name?.trim()?.trimEnd('.')?.ifBlank { null } ?: if (x.toString() in d.timetable) "Wolne" else "Planu brak") { onPick(x, null) }
                blocks.forEach { b -> Cell(b, d, x, x == today, x < today || x == today && now >= b.to, x == today && now >= b.from && now < b.to, Modifier.offset(y = y(b.from)).height(y(b.to) - y(b.from) - 2.dp).fillMaxWidth()) { onPick(x, b.from) } }
                if (x == today && now in start..end) Box(Modifier.offset(y = y(now) - 1.dp).fillMaxWidth().height(2.dp).background(Tok.accent)) { Box(Modifier.offset(x = (-3).dp).wrapContentSize(unbounded = true).size(8.dp).clip(CircleShape).background(Tok.accent)) }
            }
        }
    }
}

@Composable
private fun Cell(b: Block, d: Diary, day: LocalDate, today: Boolean, past: Boolean, live: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val off = b.twist == Twist.OFF
    val twisted = b.twist?.takeIf { it != Twist.OFF }?.color
    val shape = RoundedCornerShape(12.dp)
    val color = if (twisted != null) Tones.container(twisted) else if (live) Tok.accentContainer else if (today) Tok.control else Tok.card
    val ink = if (twisted != null) Tones.onContainer(twisted) else if (live) Tok.onAccentContainer else if (off) Tok.text2 else Tok.text
    val name = d.subject(b.subjectId)
    Box(modifier.clearAndSetSemantics { contentDescription = listOfNotNull("$name, ${hm(b.from)}–${hm(b.to)}", b.twist?.word, b.test?.kind).joinToString(", "); onClick { onClick(); true } }) {
        Box(Modifier.zooms("$day/${b.from}").fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().alpha(if (past) 0.5f else 1f).then(if (off) Modifier.hole(12.dp, Twist.OFF.color).clip(shape) else Modifier.clip(shape).background(color)).clickable(onClick = onClick).steady().padding(start = 6.dp, end = 3.dp, top = 5.dp, bottom = 3.dp),
        ) {
            val style = Ty.hour.copy(letterSpacing = 0.sp, fontSize = 11.sp, lineHeight = 13.sp)
            val fit = TextAutoSize.StepBased((8.5f / LocalDensity.current.fontScale.coerceAtLeast(1f)).sp, style.fontSize, 0.5.sp)
            if (off) Struck(Timetable.short(name), style, ink, Twist.OFF.color, fit) else Text(Timetable.short(name), style = style, color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, autoSize = fit)
            if (b.to - b.from > 50 && !off) d.room(b.first.classroomId)?.let { Text(it, style = Ty.footnote.copy(fontSize = 11.sp, lineHeight = 14.sp), color = if (twisted != null || live) ink else Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        // The same note, seen from afar.
        if (b.test != null) Box(Modifier.align(Alignment.BottomEnd).offset(x = 1.dp, y = 1.dp).graphicsLayer { rotationZ = -8f }.size(if (b.to - b.from > 50) 20.dp else 17.dp).clip(Paper).background(TestColor), contentAlignment = Alignment.Center) { Text(if (b.test!!.short) "K" else "S", style = Ty.hour, color = TestColor.onTone) }
        }
    }
}

/** A day without school, standing in its column. */
@Composable
private fun Away(name: String, onClick: () -> Unit) = Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(Tok.card.copy(alpha = 0.5f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
    Text(name, style = Ty.chip, color = Tok.text2, maxLines = 1, softWrap = false, modifier = Modifier.wrapContentSize(unbounded = true).graphicsLayer { rotationZ = -90f })
}
