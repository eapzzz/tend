@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.graphics.shapes.Morph
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import io.github.eapzzz.tend.data.blocks
import io.github.eapzzz.tend.data.newest
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.toKotlinLocalDate
import kotlinx.datetime.toKotlinTimeZone
import tend.core.Day
import tend.core.DayFeed
import tend.core.Pl
import tend.core.Rhythm
import tend.core.Rhythms
import tend.core.School
import tend.core.Scope
import tend.core.Task
import tend.core.TaskOrder
import tend.core.coverage

// Timeline geometry.
internal val PillLeft = 50.dp
internal val PillWidth = 52.dp
internal val TextLeft = 118.dp
private val LineWidth = 3.dp
internal val LineX = PillLeft + PillWidth / 2

/** Pill height for a length: 30 min ≈ 77 dp, 90 min ≈ 169 dp, capped at 210; a moment is a circle. */
fun pillHeight(min: Int?): Dp = if (min == null || min <= 0) PillWidth else (31f + 1.53f * min).coerceIn(PillWidth.value, 210f).dp

private enum class Phase { PAST, RUNNING, FUTURE }

private class Slot(val e: Entry<Task>, val start: Int, val len: Int?, val phase: Phase, val color: Color) {
    val end get() = start + (len ?: 0)
    val done get() = e.value.completedAt != null
    val moment get() = len == null || len <= 0
    /** Computed from the e-diary; things to do between lessons are not a clash. */
    val school get() = School.isBlock(e.id)
    /** Minutes this task shares with an earlier one, if any. */
    var clash: Int? = null
    var clashed = false
}

/** What sits on the day's line: the wake-up, tasks, the bedtime. */
private sealed interface Node {
    val start: Int
    val end: Int
    data class Wake(override val start: Int, val from: Day.Source) : Node { override val end get() = start }
    data class Bed(override val start: Int, val moved: Boolean, val nextWake: Int) : Node { override val end get() = start }
    class Task(val s: Slot) : Node { override val start get() = s.start; override val end get() = s.end }
}

fun taskColor(look: TaskLookup, t: Task): Color = look.hue(t).let { if (it == Hue.neutral) Tok.accent else it.color }

private val weekdayNames = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
private val monthsGen = listOf("stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia", "września", "października", "listopada", "grudnia")

/** Pages of the day pager count days from here. */
private val firstDay: LocalDate = LocalDate.of(2020, 1, 1)
private fun pageOf(d: LocalDate) = ChronoUnit.DAYS.between(firstDay, d).toInt()
private fun dayOf(page: Int) = firstDay.plusDays(page.toLong())

/** A stretch of the line on screen: root y from [top] to [bottom] stands for minutes [from] to [to]. */
class Span(val top: Float, val bottom: Float, val from: Int, val to: Int)

/** Lets a row tell the drag where on the line it stands. */
private fun Modifier.onLine(state: TasksState, key: String, from: Int, to: Int): Modifier = composed {
    DisposableEffect(key) { onDispose { state.line.remove(key) } }
    onGloballyPositioned { val r = it.boundsInRoot(); state.line[key] = Span(r.top, r.bottom, from, to) }
}

/** The minute under height [y] on the line of [day], snapped; null above the line or without one on screen. */
private fun TasksState.minuteAt(day: LocalDate, y: Float): Int? {
    val spans = line.filterKeys { it.startsWith("$day|") }.values.filter { it.bottom > it.top }.sortedBy { it.top }
    val first = spans.firstOrNull()?.takeIf { y >= it.top } ?: return null
    val s = spans.lastOrNull { it.top <= y } ?: first
    val at = s.from + (s.to - s.from) * ((y - s.top) / (s.bottom - s.top)).coerceIn(0f, 1f)
    val step = if (s.to - s.from >= 60) 15 else 5
    return ((at / step).roundToInt() * step).coerceIn(s.from, maxOf(s.to, s.from)).coerceIn(0, 24 * 60 - 5)
}

/** Minutes since midnight, ticking every 20 s so the running pill and the now dot move. */
@Composable
fun rememberNow(): Int {
    val v by produceState(LocalTime.now().let { it.hour * 60 + it.minute }) {
        while (true) { delay(20_000); value = LocalTime.now().let { it.hour * 60 + it.minute } }
    }
    return v
}

/** Everything with a place between [from] and [to]: open tasks, occurrences of series, finished ones and school. */
@Composable
private fun rememberShown(from: LocalDate, to: LocalDate): List<Entry<Task>> {
    val ui = LocalUi.current
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val stored by ui.repo.stored.collectAsStateWithLifecycle()
    val feed by ui.app.settings.feed.collectAsStateWithLifecycle()
    val shared by ui.repo.prefs.collectAsStateWithLifecycle()
    return remember(tasks, done, stored, from, to, feed, shared.school) {
        (ui.repo.expand(tasks, stored, from, to) + done.filter { it.value.parentId == null }).newest() + feed.blocks(shared.school)
    }
}

private fun List<Entry<Task>>.byDay(): Map<LocalDate?, List<Entry<Task>>> = filter { it.value.parentId == null }.groupBy { Dates.parse(it.value.plannedDate) }

/**
 * The day: a big date and the week on the background, and the timeline on a sheet that can be
 * pulled down to reveal the week. The day opens with the wake-up and closes with the bedtime.
 */
@Composable
fun PlanScreen(state: TasksState) {
    val ui = LocalUi.current
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val feed by ui.app.settings.feed.collectAsStateWithLifecycle()
    val today = Dates.today()
    val day = state.day
    val weekStart = day.minusDays((day.dayOfWeek.value - 1).toLong())
    val shown = rememberShown(weekStart.minusDays(7), weekStart.plusDays(13))
    val look = remember(shown, projects) { TaskLookup(shown, emptyList(), projects) }
    val byDay = remember(shown) { shown.byDay() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pull = remember { Animatable(0f) }
    val openWeekAt = with(density) { 140.dp.toPx() }
    // The day under the finger: swiping moves the pages, picking a date turns to its page.
    val pager = rememberPagerState(initialPage = pageOf(day)) { 40_000 }
    LaunchedEffect(day) { if (pager.targetPage != pageOf(day)) pager.animateScrollToPage(pageOf(day), animationSpec = Motion.spatial()) }
    LaunchedEffect(pager) { snapshotFlow { pager.targetPage }.drop(1).collect { state.day = dayOf(it) } }

    fun setWeek(on: Boolean) {
        state.week = on
        scope.launch { pull.animateTo(0f, Motion.spatial()) }
    }

    Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PlanHeader(day, today, state.week, byDay, look, onPick = { state.day = it }, onToday = { state.day = today })
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val full = constraints.maxHeight.toFloat()
                // The week grid sits behind the sheet and shows as the sheet slides down.
                val reveal = if (state.week) 1f else (pull.value / full).coerceIn(0f, 1f)
                if (reveal > 0f) WeekGrid(weekStart, today, byDay, look, Modifier.turnsWeek(day) { state.day = it }.graphicsLayer { alpha = (reveal * 3f).coerceAtMost(1f) }) { e ->
                    state.day = Dates.parse(e.value.plannedDate) ?: day
                    ui.openTask(e)
                }
                val sheetY by animateFloatAsState(if (state.week) full else 0f, Motion.spatial(), label = "sheet")
                Box(
                    Modifier.fillMaxSize()
                        .offset { IntOffset(0, (sheetY + pull.value).roundToInt()) }
                        .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                        .background(Tok.sheet),
                ) {
                    val pullConnection = remember {
                        object : NestedScrollConnection {
                            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                if (available.y < 0 && pull.value > 0f) {
                                    val used = maxOf(available.y, -pull.value)
                                    scope.launch { pull.snapTo(pull.value + used) }
                                    return Offset(0f, used)
                                }
                                return Offset.Zero
                            }

                            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                                if (available.y > 0 && source == NestedScrollSource.UserInput) {
                                    scope.launch { pull.snapTo(pull.value + available.y * 0.6f) }
                                    return Offset(0f, available.y)
                                }
                                return Offset.Zero
                            }

                            override suspend fun onPreFling(available: Velocity): Velocity {
                                if (pull.value <= 0f) return Velocity.Zero
                                if (pull.value > openWeekAt || available.y > 2200f) {
                                    state.week = true
                                    pull.snapTo(0f)
                                } else pull.animateTo(0f, Motion.fastSpatial())
                                return available
                            }
                        }
                    }
                    HorizontalPager(pager, Modifier.fillMaxSize().nestedScroll(pullConnection), userScrollEnabled = state.dragging == null, key = { it }) { page ->
                        val d = dayOf(page)
                        DayTimeline(d, today, byDay[d].orEmpty(), shown, look, feed, state)
                    }
                    // A task lifted off the line can also simply lose its hour.
                    androidx.compose.animation.AnimatedVisibility(
                        state.dragging != null && !state.fromStack, Modifier.align(Alignment.TopCenter).zIndex(2f),
                        enter = slideInVertically(Motion.spatial()) { -it } + fadeIn(), exit = slideOutVertically(tween(180)) { -it } + fadeOut(tween(140)),
                    ) { HourlessTarget(state.overStack) }
                    // Grab handle; dragging it also opens the week.
                    Box(
                        // The day scrolls away under a soft edge, not through the handle.
                        Modifier.align(Alignment.TopCenter).fillMaxWidth().height(24.dp).background(Brush.verticalGradient(0.55f to Tok.sheet, 1f to Tok.sheet.copy(alpha = 0f)))
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = { if (pull.value > openWeekAt) { state.week = true; scope.launch { pull.snapTo(0f) } } else scope.launch { pull.animateTo(0f, Motion.fastSpatial()) } },
                                ) { _, dy -> scope.launch { pull.snapTo((pull.value + dy).coerceAtLeast(0f)) } }
                            },
                        contentAlignment = Alignment.TopCenter,
                    ) { Box(Modifier.padding(top = 10.dp).size(36.dp, 4.dp).clip(CircleShape).background(Tok.text3.copy(alpha = 0.5f))) }
                }
                // In week view the day shrinks into a floating card over the dock.
                androidx.compose.animation.AnimatedVisibility(
                    state.week, Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(tween(200, 150)) + slideInVertically(Motion.spatial()) { it / 2 },
                    exit = fadeOut(tween(120)) + slideOutVertically(tween(200)) { it / 2 },
                ) {
                    // Its own day: the week on screen may be months away.
                    WeekCard(rememberShown(today, today).byDay()[today].orEmpty(), look, onOpen = ui.openTask) { setWeek(false) }
                }
            }
        }
        if (state.fromStack) state.dragging?.let { e -> LiftedTask(e, look, state) }
    }
}

/** Where a task from the line loses its hour; opens up when the finger is over it. */
@Composable
private fun HourlessTarget(hot: Boolean) {
    val grow by animateFloatAsState(if (hot) 1.06f else 1f, Motion.fastSpatial(), label = "grow")
    val bg by animateColorAsState(if (hot) Tok.accent else Tok.accentContainer, Motion.effect(), label = "bg")
    val ink = if (hot) Tok.onAccent else Tok.onAccentContainer
    DisposableEffect(Unit) { onDispose { Origins.rects.remove("stack") } }
    Row(
        Modifier.padding(top = 26.dp, start = 16.dp, end = 16.dp).graphicsLayer { scaleX = grow; scaleY = grow }.fillMaxWidth().height(60.dp)
            .onGloballyPositioned { Origins.rects["stack"] = it.boundsInRoot() }.clip(RoundedCornerShape(24.dp)).background(bg),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph("checklist", size = 22.dp, tint = ink)
        Text(if (hot) "Puść, zostanie bez godziny" else "Tu upuść, żeby zdjąć godzinę", style = Ty.chip, color = ink, modifier = Modifier.padding(start = 10.dp))
    }
}

/** The task between the stack and the line: it snaps to the line and says the hour it would get. */
@Composable
private fun LiftedTask(e: Entry<Task>, look: TaskLookup, state: TasksState) {
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    val at = state.minuteAt(state.day, state.finger.y).takeIf { !state.overTrash }
    LaunchedEffect(at) { if (at != null) { if (at % 60 == 0) haptics.strongTick() else haptics.tick() } }
    val magnet by animateFloatAsState(if (at != null) 1f else 0f, Motion.fastSpatial(), label = "magnet")
    val pop = remember { Animatable(0.7f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, Motion.fastSpatial()) }
    val c = taskColor(look, e.value)
    var screen by remember { mutableIntStateOf(0) }
    var wide by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().onSizeChanged { screen = it.width }) {
        Row(
            Modifier.onSizeChanged { wide = it.width }.offset {
                with(density) {
                    val free = (state.finger.x - 90.dp.toPx()).coerceAtMost(screen - wide - 12.dp.toPx())
                    IntOffset(androidx.compose.ui.util.lerp(free, 0f, magnet).roundToInt(), (state.finger.y - 26.dp.toPx()).roundToInt())
                }
            }.graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = if (state.overTrash) 0.5f else 1f },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(PillLeft), contentAlignment = Alignment.Center) {
                if (at != null) Text(Dates.hhmm(at), style = Ty.hour.copy(fontWeight = FontWeight(900)), color = Tok.accent, modifier = Modifier.clip(CircleShape).background(Tok.sheet).padding(vertical = 2.dp))
            }
            Box(Modifier.size(PillWidth).shadow(10.dp, CircleShape).clip(CircleShape).background(c), contentAlignment = Alignment.Center) { TaskGlyph(e.value, look.glyph(e.value), 26.dp, c.onTone) }
            Column(Modifier.padding(start = 10.dp).shadow(8.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)).background(Tok.control).padding(horizontal = 14.dp, vertical = 8.dp).widthIn(max = 220.dp)) {
                Text(e.value.title, style = Ty.chip, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(at?.let { "${Dates.hhmm(it)}–${Dates.hhmm(it + (e.value.durationMin?.takeIf { m -> m > 0 } ?: 30))}" } ?: "Przeciągnij na oś", style = Ty.footnote, color = Tok.text2)
            }
        }
    }
}

// ------------------------------------------------------------------ header

@Composable
private fun PlanHeader(
    day: LocalDate, today: LocalDate, week: Boolean, byDay: Map<LocalDate?, List<Entry<Task>>>, look: TaskLookup,
    onPick: (LocalDate) -> Unit, onToday: () -> Unit,
) {
    val haptics = rememberHaptics()
    var month by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                day to week,
                transitionSpec = {
                    val forward = targetState.first > initialState.first
                    (slideInVertically(Motion.spatial()) { if (forward) it / 2 else -it / 2 } + fadeIn(tween(160))) togetherWith
                        (slideOutVertically(tween(160)) { if (forward) -it / 2 else it / 2 } + fadeOut(tween(100)))
                },
                label = "date",
                modifier = Modifier.weight(1f).offset(x = (-8).dp).clip(RoundedCornerShape(16.dp)).clickable { month = true },
            ) { (d, w) ->
                Column(Modifier.padding(horizontal = 8.dp)) {
                    Text(
                        if (d == today) "Dziś · ${Dates.weekday(d)}" else if (d == today.plusDays(1)) "Jutro · ${Dates.weekday(d)}" else Dates.weekday(d).replaceFirstChar { it.uppercase() },
                        style = Ty.chip, color = if (d == today) Tok.accent else Tok.text2,
                    )
                    Text(
                        buildAnnotatedString {
                            append(if (w) Dates.month(d.monthValue).replaceFirstChar { it.uppercase() } else "${d.dayOfMonth} ${monthsGen[d.monthValue - 1]}")
                            if (d.year != today.year || w) withStyle(SpanStyle(color = Tok.text3)) { append(" ${d.year}") }
                        },
                        style = Ty.headerDate, color = Tok.text, maxLines = 1,
                    )
                }
            }
            androidx.compose.animation.AnimatedVisibility(day != today, enter = scaleIn(Motion.fastSpatial()) + fadeIn(), exit = scaleOut() + fadeOut()) {
                Box(
                    Modifier.size(52.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(Tok.accentContainer).clickable { haptics.tick(); onToday() },
                    contentAlignment = Alignment.Center,
                ) { Glyph("today", size = 24.dp, tint = Tok.onAccentContainer, contentDescription = "Wróć do dziś") }
            }
        }
        Spacer(Modifier.height(16.dp))
        WeekStrip(day, today, week, byDay, look) { haptics.tick(); onPick(it) }
        Spacer(Modifier.height(if (week) 12.dp else 16.dp))
    }
    if (month) MonthSheet(day, look, onDismiss = { month = false }) { onPick(it); month = false }
}

/** A swipe sideways turns to the same day of the next or the previous week. */
private fun Modifier.turnsWeek(day: LocalDate, onPick: (LocalDate) -> Unit) = pointerInput(day) {
    var drag = 0f
    detectHorizontalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (abs(drag) > 60f) onPick(day.plusWeeks(if (drag < 0) 1 else -1)) }) { _, dx -> drag += dx }
}

@Composable
private fun WeekStrip(day: LocalDate, today: LocalDate, week: Boolean, byDay: Map<LocalDate?, List<Entry<Task>>>, look: TaskLookup, onPick: (LocalDate) -> Unit) {
    val start = day.minusDays((day.dayOfWeek.value - 1).toLong())
    AnimatedContent(
        start,
        transitionSpec = {
            val forward = targetState > initialState
            (slideInHorizontally(Motion.spatial()) { if (forward) it / 2 else -it / 2 } + fadeIn(tween(160))) togetherWith
                (slideOutHorizontally(tween(180)) { if (forward) -it / 2 else it / 2 } + fadeOut(tween(120)))
        },
        label = "week",
        modifier = Modifier.turnsWeek(day, onPick),
    ) { s ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            for (i in 0 until 7) {
                val d = s.plusDays(i.toLong())
                DayCell(d, i, d == day, d == today, week, byDay[d].orEmpty(), look, Modifier.weight(1f)) { onPick(d) }
            }
        }
    }
}

/** One day of the strip: the selected day blooms into a cookie, today wears a ring. */
@Composable
private fun DayCell(d: LocalDate, i: Int, selected: Boolean, isToday: Boolean, week: Boolean, list: List<Entry<Task>>, look: TaskLookup, modifier: Modifier, onClick: () -> Unit) {
    val p by animateFloatAsState(if (selected) 1f else 0f, Motion.fastSpatial(), label = "day")
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    val accent = Tok.accent
    val ring = Tok.accent.copy(alpha = 0.6f)
    Column(modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(weekdayNames[i], style = Ty.weekday, color = if (isToday) Tok.accent else Tok.text3)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.size(42.dp).drawBehind {
                if (isToday && p < 1f) drawCircle(ring, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()), alpha = 1f - p)
                if (p > 0.01f) {
                    val path = morph.toPath(p.coerceIn(0f, 1f))
                    val m = Matrix(); m.translate(size.width / 2, size.height / 2); m.rotateZ(60f * p); m.scale(size.width * p, size.height * p); m.translate(-0.5f, -0.5f)
                    path.transform(m)
                    drawPath(path, accent)
                }
            },
            contentAlignment = Alignment.Center,
        ) {
            val c by animateColorAsState(if (selected) Tok.onAccent else if (isToday) Tok.accent else Tok.text, Motion.effect(), label = "num")
            Text("${d.dayOfMonth}", style = Ty.dayNumber, color = c)
        }
        AnimatedVisibility(!week, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            DayDots(list.filter { it.value.plannedTime != null }.sortedBy { it.value.plannedTime }, look)
        }
    }
}

/** A row of tiny dots in task colours under each day. */
@Composable
private fun DayDots(list: List<Entry<Task>>, look: TaskLookup) {
    Row(Modifier.padding(top = 6.dp).height(6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        list.take(4).forEach { e ->
            Box(Modifier.size(5.dp).clip(CircleShape).background(if (e.value.completedAt != null) taskColor(look, e.value).copy(alpha = 0.45f) else taskColor(look, e.value)))
        }
    }
}

// ------------------------------------------------------------------ timeline

@Composable
private fun DayTimeline(d: LocalDate, today: LocalDate, listed: List<Entry<Task>>, all: List<Entry<Task>>, look: TaskLookup, feed: DayFeed?, lift: TasksState) {
    val ui = LocalUi.current
    val now = rememberNow()
    val prefs by ui.repo.prefs.collectAsStateWithLifecycle()
    val device by ui.app.settings.ui.collectAsStateWithLifecycle()
    val wakes by ui.app.alarm.wakes.collectAsStateWithLifecycle()
    val dayList = if (device.showDoneInPlan) listed else listed.filter { it.value.completedAt == null }
    var trashing by remember { mutableStateOf<Entry<Task>?>(null) }
    var replanning by remember { mutableStateOf(false) }
    var bounding by remember { mutableStateOf<String?>(null) }
    var notNow by rememberSaveable { mutableStateOf<String?>(null) }

    fun onAdd(startMin: Int?) = ui.add(draft(d, startMin))
    fun moveTo(e: Entry<Task>, startMin: Int) {
        val at = Dates.hhmm(startMin.coerceIn(0, 24 * 60 - 5))
        // A task from the stack may have no length yet; half an hour is easy to stretch later.
        ui.edit(e, e.value.copy(plannedDate = d.toString(), plannedTime = at, durationMin = e.value.durationMin ?: if (e.value.plannedTime == null) 30 else null))
        ui.undoable("${e.value.title}: $at") { ui.repo.saveEdit(e.id, e.value, e.value) }
    }
    fun dropHour(e: Entry<Task>) {
        ui.edit(e, e.value.copy(plannedTime = null))
        ui.undoable("Bez godziny: ${e.value.title}") { ui.repo.saveEdit(e.id, e.value, e.value) }
    }
    fun trash(e: Entry<Task>) {
        if (e.value.seriesId != null) { trashing = e; return }
        ui.launch { ui.repo.deleteTask(e) }
        ui.undoable("Usunięte: ${e.value.title}") { ui.repo.restoreTask(e) }
    }
    trashing?.let { e ->
        ScopeSheet("Usunąć to zadanie?", destructive = true, onDismiss = { trashing = null }) { scope ->
            ui.launch { ui.repo.deleteScoped(e, scope) }
            ui.toast("Usunięte: ${e.value.title}")
            trashing = null
        }
    }
    val slots = remember(dayList, now, d) {
        val s = dayList.filter { it.value.plannedTime != null }.sortedBy { it.value.plannedTime }.map { e ->
            val start = Dates.minutesOf(e.value.plannedTime!!)
            val len = e.value.durationMin?.takeIf { it > 0 }
            val phase = when {
                d < today -> Phase.PAST
                d > today -> Phase.FUTURE
                start + (len ?: 0) <= now && !(len == null && start == now) -> if (start <= now) Phase.PAST else Phase.FUTURE
                start <= now -> Phase.RUNNING
                else -> Phase.FUTURE
            }
            Slot(e, start, len, phase, taskColor(look, e.value))
        }
        // Tasks that share time: the later one names the earlier, both get marked.
        s.forEachIndexed { i, a ->
            if (a.moment || a.school) return@forEachIndexed
            s.subList(0, i).lastOrNull { b -> !b.moment && !b.school && b.end > a.start }?.let { b -> a.clash = minOf(b.end, a.end) - a.start; b.clashed = true }
        }
        s
    }
    val due = all.filter { e ->
        e.value.completedAt == null && e.value.parentId == null && e.value.seriesId == null && e.value.plannedDate != d.toString() &&
            Dates.parse(e.value.deadline)?.let { it == d || d == today && it < d } == true && Dates.parse(e.value.plannedDate)?.let { it < today } != true
    }
    val anytime = dayList.filter { it.value.plannedTime == null } + due
    val bounds = if (prefs.day.on) Day.bounds(prefs.day, d.toKotlinLocalDate(), wakes) else null
    val nodes = buildList<Node> {
        bounds?.let { add(Node.Wake(it.wakeMin, it.wakeFrom)) }
        slots.forEach { add(Node.Task(it)) }
        bounds?.let { add(Node.Bed(it.bedMin, it.bedMoved, Day.wake(prefs.day, d.plusDays(1).toKotlinLocalDate(), wakes).first)) }
    }.sortedWith(compareBy<Node> { it.start }.thenBy { if (it is Node.Wake) 0 else if (it is Node.Bed) 2 else 1 })
    // Repeating tasks never carry over: a missed one is simply missed.
    val missed = if (d == today) slots.filter { !it.done && !it.school && it.phase == Phase.PAST && !School.isManual(it.e.value) }.map { it.e } else emptyList()
    val overdue = if (d == today) all.filter { e -> e.value.completedAt == null && e.value.parentId == null && e.value.seriesId == null && Dates.parse(e.value.plannedDate)?.isBefore(today) == true && !School.isManual(e.value) } else emptyList()
    val waiting = missed + overdue
    val state = rememberLazyListState()
    LaunchedEffect(waiting.isNotEmpty()) { if (state.firstVisibleItemIndex <= 1) state.scrollToItem(0) }
    // Near the edges a dragged task pulls the day along.
    var bounds0 by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val dragged = lift.dragging != null && lift.day == d
    val edge = with(LocalDensity.current) { 110.dp.toPx() }
    LaunchedEffect(dragged) {
        while (dragged) {
            withFrameNanos { }
            val y = lift.finger.y
            if (lift.overTrash || lift.overStack || y == 0f) continue
            val speed = when { y > bounds0.bottom - edge * 1.4f -> (y - bounds0.bottom + edge * 1.4f) / edge; y < bounds0.top + edge * 0.6f -> (y - bounds0.top - edge * 0.6f) / edge; else -> 0f }
            if (speed != 0f) lift.scrolled += state.scrollBy(speed.coerceIn(-1f, 1f) * 16f)
        }
    }
    val spare = if (d == today) all.any { it.value.completedAt == null && it.value.plannedTime == null && it.value.parentId == null && it.value.seriesId == null && it.value.repeat == null } else false
    val series = if (slots.any { it.school } && !device.keepManualSchool) all.firstOrNull { it.value.seriesId != null && School.isManual(it.value) && (Dates.parse(it.value.plannedDate) ?: today) >= today } else null
    val showReplan = waiting.isNotEmpty() && notNow != "$d/${waiting.size}"
    // Lifting a task out of the stack brings the line to the finger; a change of mind puts the day back.
    val lifted = dragged && lift.fromStack
    var landed by remember { mutableStateOf(false) }
    LaunchedEffect(lifted) {
        if (!lifted || nodes.isEmpty()) return@LaunchedEffect
        landed = false
        val before = state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset
        val above = listOf(showReplan, series != null, true, d == today, slots.isEmpty() && bounds == null).count { it }
        val here = if (d == today) nodes.indexOfLast { it.start <= now }.coerceAtLeast(0) else 0
        try {
            state.animateScrollToItem(above + here * 2, -(edge * 0.8f).toInt())
            awaitCancellation()
        } finally {
            if (!landed) withContext(NonCancellable) { state.animateScrollToItem(before.first, before.second) }
        }
    }
    LazyColumn(Modifier.fillMaxSize().onGloballyPositioned { bounds0 = it.boundsInRoot() }, state = state, contentPadding = PaddingValues(top = 30.dp, bottom = 160.dp)) {
        if (showReplan) item(key = "replan") {
            ReplanCard(waiting, look, Modifier.animateItem(), onOpen = { replanning = true }, onLater = { notNow = "$d/${waiting.size}" })
        }
        series?.let { s ->
            item(key = "manual") {
                ManualSchoolCard(Modifier.animateItem(), onEnd = { ui.launch { ui.repo.deleteScoped(s, Scope.FUTURE) }; ui.toast("Od teraz szkoła jest tylko z Librusa") }, onKeep = { ui.app.settings.update { it.copy(keepManualSchool = true) } })
            }
        }
        item(key = "stack") { DayStack(d, anytime, look, today, lift, Modifier.animateItem(), onDrop = { e, m -> landed = true; moveTo(e, m) }, onTrash = { trash(it) }) }
        if (d == today) item(key = "radar") { Radar(Modifier.animateItem()) }
        if (slots.isEmpty() && bounds == null) item(key = "empty") {
            Hint(
                if (d < today) "bedtime" else "auto_awesome",
                AnnotatedString(if (d < today) "Ten dzień jest już za tobą." else if (anytime.isEmpty()) "Pusty dzień. Co chcesz w nim zrobić?" else "Nic o konkretnej godzinie."),
                Modifier.animateItem(),
            ) { if (d >= today) AddChip("Dodaj zadanie", "add") { onAdd(null) } }
        }
        var reach = 0
        nodes.forEachIndexed { i, n ->
            // Something short inside a longer block must not hide how far that block reaches.
            reach = maxOf(reach, n.end)
            val free = reach
            val prev = nodes.getOrNull(i - 1)
            val next = nodes.getOrNull(i + 1)
            val above = prev?.let { lineFor(it, n, d, today, now) }
            val below = next?.let { lineFor(n, it, d, today, now) }
            when (n) {
                is Node.Wake -> item(key = "wake") {
                    BoundRow(
                        wake = true, min = n.start, label = "Pobudka",
                        meta = when (n.from) { Day.Source.ALARM -> "z budzika"; Day.Source.MOVED -> "przesunięta na ten dzień"; Day.Source.PLAN -> "z planu tygodnia" },
                        past = d < today || d == today && n.start <= now, lineBelow = below, modifier = Modifier.animateItem().onLine(lift, "$d|wake", n.start, n.start),
                    ) { bounding = "wake/$d" }
                }
                is Node.Bed -> item(key = "bed") {
                    val sleep = n.nextWake + 24 * 60 - n.start
                    BoundRow(
                        wake = false, min = n.start, label = "Dobranoc",
                        meta = if (n.moved) "przesunięta · ${Pl2.left(sleep)} snu" else "${Pl2.left(sleep)} snu do pobudki o ${Day.label(n.nextWake)}",
                        past = d < today || d == today && n.start <= now, lineAbove = above, modifier = Modifier.animateItem().onLine(lift, "$d|bed", n.start, n.start),
                    ) { bounding = "bed/$d" }
                }
                is Node.Task -> item(key = n.s.e.id) {
                    val s = n.s
                    val place = Modifier.animateItem().onLine(lift, "$d|${s.e.id}", s.start, s.end)
                    val school = if (s.school) feed?.day(d.toKotlinLocalDate()) else null
                    if (school != null) SchoolRow(
                        school, feed?.exams.orEmpty().filter { it.date == d.toString() }, now.takeIf { d == today }, d < today, above, below,
                        showStart = prev !is Node.Task || prev.end != s.start, showEnd = next is Node.Task || next == null || next.start != s.end, place,
                    ) { ui.openTask(s.e) }
                    else SlotRow(
                        s, look, now.takeIf { d == today }, lineAbove = above, lineBelow = below,
                        showStart = prev !is Node.Task || prev.end != s.start,
                        // Wake-up and bedtime print their own time; a task ending there leaves it to them.
                        showEnd = next is Node.Task || next == null || next.start != s.end,
                        modifier = place, onOpen = { ui.openTask(s.e) }, onFocus = { ui.focus(s.e) },
                        drag = lift, onMove = { moveTo(s.e, it) }, onTrash = { trash(s.e) }, onHourless = { dropHour(s.e) },
                        // Nothing lands before the wake-up, unless it already stood there.
                        earliest = minOf(bounds?.wakeMin ?: 0, s.start),
                    )
                }
            }
            if (next != null) {
                val gapLine = lineFor(n, next, d, today, now)
                val nowIn = d == today && now >= free && now < next.start
                val whole = (next.start - free).coerceAtLeast(0)
                item(key = "gap/" + when (n) { is Node.Wake -> "wake"; is Node.Bed -> "bed"; is Node.Task -> n.s.e.id }) {
                    Gap(
                        if (nowIn) next.start - now else whole, gapLine, if (nowIn) (now - free).toFloat() / whole else null,
                        future = d > today || d == today && next.start > now, freeFrom = free,
                        hintable = n !is Node.Bed && next !is Node.Wake, Modifier.animateItem().onLine(lift, "$d|gap/$free", if (nowIn) now else free, next.start),
                        // With a task in the air the free time opens up, so the finger can hit a quarter.
                        open = if (lift.fromStack && lift.dragging != null && whole >= 15) (whole * 1.15f).coerceIn(44f, 420f).dp else null,
                        onNow = if (nowIn && spare && next.start - now >= 15) ui.whatNow else null,
                    ) { onAdd(if (nowIn) (now + 4) / 5 * 5 else free) }
                }
            }
        }
        if (d >= today && nodes.lastOrNull() !is Node.Bed) item(key = "end") {
            val last = slots.lastOrNull()
            Hint("add_circle", AnnotatedString(if (d == today) "Coś jeszcze dziś?" else "Coś jeszcze tego dnia?"), Modifier.animateItem().padding(top = 8.dp)) {
                AddChip("Dodaj zadanie", "add") { onAdd(last?.end?.takeIf { it < 24 * 60 }) }
            }
        }
    }
    if (replanning) ReplanSheet(today, now, missed, overdue, slots.filter { !it.done && it.e !in missed }.map { it.start to (it.len ?: 0) }, look) { replanning = false }
    bounding?.let { key ->
        val (kind, date) = key.split("/")
        DayBoundSheet(kind == "wake", LocalDate.parse(date), wakes) { bounding = null }
    }
}

/** How the line between two neighbours looks. */
internal data class Line(val color: Color, val dashed: Boolean, val was: Line? = null, val sweep: Float = 1f)

/**
 * A line that changes (a task done, time passing) is not swapped: the new colour runs down it
 * from the top over the old one.
 */
@Composable
internal fun swept(line: Line?): Line? {
    var shown by remember { mutableStateOf(line) }
    var was by remember { mutableStateOf<Line?>(null) }
    val sweep = remember { Animatable(1f) }
    LaunchedEffect(line) {
        if (line != shown) {
            was = shown; shown = line
            if (was != null && line != null && !reducedMotionFlag) { sweep.snapTo(0f); sweep.animateTo(1f, tween(520, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
        }
    }
    val l = shown ?: return line
    return if (sweep.value < 1f && was != null) l.copy(was = was, sweep = sweep.value) else l
}

private fun lineFor(a: Node, b: Node, d: LocalDate, today: LocalDate, now: Int): Line {
    val behind = d < today || d == today && b.start <= now
    val color = when (a) {
        is Node.Task -> if (a.s.phase == Phase.FUTURE && !a.s.done) Tok.pillIdle else a.s.color
        is Node.Wake -> if (behind || d == today && a.start <= now) Tok.tertiary else Tok.pillIdle
        is Node.Bed -> Tok.pillIdle
    }
    return Line(if (behind || a is Node.Task && a.s.phase != Phase.FUTURE) color else Tok.pillIdle, dashed = !behind)
}

internal fun DrawScope.spine(line: Line?, from: Float, to: Float, phase: Float = 0f) {
    line ?: return
    val old = line.was
    if (old != null && line.sweep < 1f) {
        val cut = from + (to - from) * line.sweep
        spine(old.copy(was = null), cut, to, phase)
        if (cut > from) spine(line.copy(was = null, sweep = 1f), from, cut, phase)
        return
    }
    val x = LineX.toPx()
    drawLine(
        line.color, Offset(x, from), Offset(x, to), LineWidth.toPx(), cap = StrokeCap.Round,
        pathEffect = if (line.dashed) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()), phase) else null,
    )
}

/** Wake-up and bedtime: not tasks, just the edges of the day. Tap to move them for this day. */
@Composable
private fun BoundRow(wake: Boolean, min: Int, label: String, meta: String, past: Boolean, modifier: Modifier, lineAbove: Line? = null, lineBelow: Line? = null, onClick: () -> Unit) {
    @Suppress("NAME_SHADOWING") val lineAbove = swept(lineAbove)
    @Suppress("NAME_SHADOWING") val lineBelow = swept(lineBelow)
    val container = if (wake) Tok.tertiaryContainer else Tok.secondaryContainer
    val content = if (wake) Tok.onTertiaryContainer else Tok.onSecondaryContainer
    val spin = rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing)), label = "deg")
    Box(
        modifier.fillMaxWidth().height(64.dp)
            .drawBehind {
                spine(lineAbove, 0f, size.height / 2)
                spine(lineBelow, size.height / 2, size.height)
            }
            .clickable(onClick = onClick),
    ) {
        Text(Day.label(min), Modifier.align(Alignment.CenterStart).padding(start = 10.dp), style = Ty.hour, color = Tok.text3)
        Box(Modifier.align(Alignment.CenterStart).offset(x = PillLeft).size(PillWidth), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(PillWidth).graphicsLayer { rotationZ = if (past) 0f else spin.value }
                    .clip((if (wake) MaterialShapes.Sunny else MaterialShapes.Cookie6Sided).toShape()).background(container),
            )
            Glyph(if (wake) "wb_twilight" else "bedtime", size = 24.dp, tint = content)
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = TextLeft, end = 16.dp)) {
            Text(label, style = Ty.taskTitle, color = if (past) Tok.text2 else Tok.text)
            Text(meta, style = Ty.meta, color = Tok.text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SlotRow(
    s: Slot, look: TaskLookup, now: Int?, lineAbove: Line?, lineBelow: Line?, showStart: Boolean, modifier: Modifier, showEnd: Boolean = true,
    onOpen: () -> Unit, onFocus: () -> Unit, drag: TasksState, onMove: (Int) -> Unit, onTrash: () -> Unit, onHourless: () -> Unit, earliest: Int = 0,
) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    @Suppress("NAME_SHADOWING") val lineAbove = swept(lineAbove)
    @Suppress("NAME_SHADOWING") val lineBelow = swept(lineBelow)
    val t = s.e.value
    val h by animateDpAsState(if (s.moment) 44.dp else pillHeight(s.len), Motion.spatial(), label = "h")
    val density = LocalDensity.current
    // Long-press lifts the task; vertical travel moves it in 5-minute steps, the + becomes a trash.
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var rowTop by remember { mutableStateOf(Offset.Zero) }
    var grabbed by remember { mutableStateOf(Offset.Zero) }
    val lifted = drag.dragging?.id == s.e.id
    val stepPx = with(density) { 7.5.dp.toPx() }
    val delta = if (lifted) ((dragY + drag.scrolled) / stepPx).roundToInt() * 5 else 0
    LaunchedEffect(delta) { if (lifted && delta != 0) haptics.tick() }
    DisposableEffect(s.e.id) { onDispose { Origins.rects.remove(s.e.id) } }
    LaunchedEffect(drag.overTrash, drag.overStack) { if (lifted && (drag.overTrash || drag.overStack)) haptics.press() }
    val pin = LocalPinnableContainer.current
    val scope = rememberCoroutineScope()
    val lift by animateFloatAsState(if (lifted) 1f else 0f, Motion.fastSpatial(), label = "lift")
    // Dropped beyond midnight it lands on the edge of the day, so that is what it says.
    val start = if (lifted) (s.start + delta).coerceIn(earliest, 24 * 60 - 5) else s.start
    val end = start + (s.len ?: 0)
    // The gesture outlives recompositions; read the latest callbacks, not the first ones.
    val move by rememberUpdatedState(onMove)
    val drop by rememberUpdatedState(onTrash)
    val hourless by rememberUpdatedState(onHourless)
    val from by rememberUpdatedState(s.start)
    val floor by rememberUpdatedState(earliest)
    val clash = s.clash != null || s.clashed
    Box(
        modifier.fillMaxWidth().heightIn(min = h + 8.dp)
            .zIndex(if (lifted || dragY != 0f) 1f else 0f)
            .onGloballyPositioned { if (!lifted) rowTop = it.positionInRoot() }
            .graphicsLayer {
                translationY = dragY + if (lifted) drag.scrolled else 0f
                translationX = dragX * 0.25f
                scaleX = 1f + 0.04f * lift; scaleY = 1f + 0.04f * lift
                shadowElevation = 12.dp.toPx() * lift
                alpha = if (lifted && (drag.overTrash || drag.overStack)) 0.5f else 1f
            }
            .pointerInput(s.e.id) {
                var held: androidx.compose.ui.layout.PinnableContainer.PinnedHandle? = null
                /** Lands where it was dropped: the offset melts away while the list moves the row to its new place. */
                fun release(changed: Boolean) {
                    val at = from
                    dragY += drag.scrolled
                    drag.dragging = null; drag.overTrash = false; drag.overStack = false; drag.scrolled = 0f; drag.finger = Offset.Zero
                    held?.release(); held = null
                    scope.launch {
                        if (changed) withTimeoutOrNull(300) { snapshotFlow { from }.first { it != at } }
                        launch { animate(dragX, 0f, animationSpec = Motion.spatial()) { v, _ -> dragX = v } }
                        animate(dragY, 0f, animationSpec = Motion.spatial()) { v, _ -> dragY = v }
                    }
                }
                detectDragGesturesAfterLongPress(
                    onDragStart = { p -> grabbed = p; dragX = 0f; dragY = 0f; drag.scrolled = 0f; drag.fromStack = false; drag.dragging = s.e; held = pin?.pin(); haptics.press() },
                    onDrag = { change, amount ->
                        change.consume()
                        dragX += amount.x; dragY += amount.y
                        val finger = rowTop + grabbed + Offset(dragX, dragY)
                        drag.finger = finger
                        drag.overTrash = Origins.rects["+"]?.inflate(28f)?.contains(finger) == true
                        drag.overStack = Origins.rects["stack"]?.contains(finger) == true
                    },
                    onDragEnd = {
                        val to = maxOf(from + ((dragY + drag.scrolled) / stepPx).roundToInt() * 5, floor)
                        val moved = !drag.overTrash && !drag.overStack && to != from
                        if (drag.overTrash) drop() else if (drag.overStack) hourless() else if (moved) move(to)
                        release(moved)
                    },
                    onDragCancel = { release(false) },
                )
            }
            .drawBehind {
                if (!lifted) {
                    spine(lineAbove, 0f, size.height / 2)
                    spine(lineBelow, size.height / 2, size.height)
                }
            }
            .pressable(onClick = onOpen),
    ) {
        // Hour labels straddle the pill's edges; the running task prints the current time bold.
        Box(Modifier.align(Alignment.CenterStart).width(PillLeft).height(h)) {
            val label = Modifier.padding(start = 10.dp)
            val hourColor = if (lifted) Tok.accent else if (clash) Tok.danger else Tok.text3
            if (s.moment) Text(Dates.hhmm(start), label.align(Alignment.CenterStart), style = Ty.hour, color = hourColor)
            else {
                if (showStart || lifted) Text(Dates.hhmm(start), label.align(Alignment.TopStart).offset(y = (-7).dp), style = Ty.hour, color = hourColor)
                // A task overlapped by the next one leaves its end to that one's start label.
                if (((s.len ?: 0) >= 20 && !s.clashed && showEnd) || lifted) Text(Dates.hhmm(end), label.align(Alignment.BottomStart).offset(y = 7.dp), style = Ty.hour, color = hourColor)
                if (s.phase == Phase.RUNNING && now != null && s.len != null) {
                    val f = ((now - s.start).toFloat() / s.len).coerceIn(0f, 1f)
                    Text(Dates.hhmm(now), label.align(Alignment.TopStart).offset(y = h * f - 7.dp), style = Ty.hour.copy(fontWeight = FontWeight(900)), color = Tok.accent)
                }
            }
        }
        Pill(s, look, now, Modifier.align(Alignment.CenterStart).offset(x = PillLeft + (PillWidth - if (s.moment) 44.dp else PillWidth) / 2).onGloballyPositioned { Origins.rects[s.e.id] = it.boundsInRoot() }, h)
        Row(
            Modifier.align(Alignment.CenterStart).padding(start = TextLeft, end = 6.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val meta = when {
                        lifted -> if (!s.moment) "${Dates.hhmm(start)}–${Dates.hhmm(end)}" else Dates.hhmm(start)
                        s.phase == Phase.RUNNING && now != null && s.len != null -> "zostało ${Pl2.left(s.end - now)}"
                        !s.moment -> "${Dates.hhmm(s.start)}–${Dates.hhmm(s.end)} · ${durationLabel(s.len!!)}"
                        else -> "${Dates.hhmm(s.start)} · chwila"
                    }
                    AnimatedContent(meta, transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) }, label = "meta") {
                        Text(it, style = Ty.meta, color = if (s.phase == Phase.RUNNING) Tok.accent else Tok.text3, maxLines = 1)
                    }
                    if (t.priority < 4 && !s.done) Glyph("flag", Modifier.padding(start = 6.dp), size = 15.dp, tint = priorityColor(t.priority), contentDescription = "Priorytet ${t.priority}")
                    if (t.seriesId != null) Glyph("repeat", Modifier.padding(start = 6.dp), size = 15.dp, tint = Tok.text3)
                }
                StrikeText(t.title, s.done, Ty.taskTitle)
                val checks = t.checklist
                if (checks.isNotEmpty() || t.notes.isNotBlank() || s.phase == Phase.RUNNING || s.clash != null) {
                    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.clash?.let { MiniChip("event_busy", "Nakłada się · ${Pl2.left(it)}", tone = Tok.dangerContainer, ink = androidx.compose.material3.MaterialTheme.colorScheme.onErrorContainer) {} }
                        if (s.phase == Phase.RUNNING && !s.done) MiniChip("adjust", "Fokus", tone = Tok.accent, ink = Tok.onAccent, onClick = onFocus)
                        if (checks.isNotEmpty()) MiniChip("check_box", "${checks.count { it.done }}/${checks.size}", onClick = onOpen)
                        if (t.notes.isNotBlank()) Glyph("sticky_note_2", size = 18.dp, tint = Tok.text3)
                    }
                }
            }
            CheckRing(s.color, s.done) { now2 ->
                if (now2) { haptics.complete(); ui.finish(s.e) } else { haptics.tick(); ui.launch { ui.repo.setDone(s.e, false) } }
            }
        }
    }
}

/** Past and done pills are filled in the task's tone; ahead they are quiet with a coloured icon; a running one fills to now. */
@Composable
private fun Pill(s: Slot, look: TaskLookup, now: Int?, modifier: Modifier, h: Dp) {
    val filled = s.done || s.phase == Phase.PAST
    val progress = if (s.phase == Phase.RUNNING && now != null && s.len != null && s.len > 0) ((now - s.start).toFloat() / s.len).coerceIn(0f, 1f) else 0f
    val fill by animateFloatAsState(if (filled) 1f else progress, Motion.slowSpatial(), label = "fill")
    val w = if (s.moment) 44.dp else PillWidth
    val clash = s.clash != null || s.clashed
    val breathe = if (s.phase == Phase.RUNNING) rememberInfiniteTransition(label = "run").animateFloat(0.55f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "glow").value else 1f
    Box(
        modifier.width(w).height(h).clip(CircleShape).background(Tok.pillIdle)
            .then(if (clash) Modifier.border(2.dp, Tok.danger, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (fill > 0f) Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(h * fill)
                .background(s.color.copy(alpha = if (fill >= 1f) 1f else breathe)),
        )
        val tint by animateColorAsState(if (fill >= 0.55f) s.color.onTone else s.color, Motion.effect(), label = "ink")
        TaskGlyph(s.e.value, look.glyph(s.e.value), if (s.moment) 22.dp else 26.dp, tint)
    }
}

@Composable
internal fun MiniChip(glyph: String, text: String, tone: Color = Tok.control, ink: Color = Tok.text2, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 28.dp).clip(RoundedCornerShape(14.dp)).background(tone).clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(glyph, size = 16.dp, tint = ink)
        Spacer(Modifier.width(5.dp))
        Text(text, style = Ty.chip.copy(fontSize = 13.sp), color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 232.dp))
    }
}

/**
 * The line between two things. Time not yet lived is dashed and drifts slowly downwards; the
 * gap you are in now is solid down to a pulsing dot that marks this minute.
 */
@Composable
private fun Gap(minutes: Int, line: Line, nowAt: Float?, future: Boolean, freeFrom: Int, hintable: Boolean, modifier: Modifier, open: Dp? = null, onNow: (() -> Unit)? = null, onAdd: () -> Unit) {
    @Suppress("NAME_SHADOWING") val line = swept(line)!!
    val flow = if (line.dashed) rememberInfiniteTransition(label = "flow").animateFloat(0f, -24f, infiniteRepeatable(tween(1800, easing = LinearEasing)), label = "phase") else null
    val pulse = if (nowAt != null) rememberInfiniteTransition(label = "pulse").animateFloat(0f, 1f, infiniteRepeatable(tween(1600), RepeatMode.Restart), label = "halo") else null
    val accent = Tok.accent
    val tall = minutes >= 30 && hintable
    val h by animateDpAsState(open ?: if (tall && onNow != null) 96.dp else if (tall) 76.dp else (minutes * 0.7f).coerceIn(10f, 22f).dp, Motion.spatial(), label = "gap")
    // Hour labels of the rows above and below reach 14 dp into a gap.
    val lo = if (tall) 0.3f else 0.5f
    val hi = if (tall) 0.7f else 0.5f
    Box(
        modifier.fillMaxWidth().height(h.coerceAtLeast(0.dp)).drawBehind {
            if (nowAt != null) {
                val y = size.height * nowAt.coerceIn(lo, hi)
                spine(line.copy(dashed = false, color = accent), 0f, y)
                spine(line, y, size.height, flow?.value ?: 0f)
                val x = LineX.toPx()
                val p = pulse?.value ?: 0f
                drawCircle(accent.copy(alpha = 0.35f * (1f - p)), radius = 6.dp.toPx() + 12.dp.toPx() * p, center = Offset(x, y))
                drawCircle(accent, radius = 6.dp.toPx(), center = Offset(x, y))
            } else spine(line, 0f, size.height, flow?.value ?: 0f)
        },
    ) {
        if (nowAt != null && tall) Text(
            Dates.hhmm(LocalTime.now().let { it.hour * 60 + it.minute }), Modifier.align(Alignment.TopStart).offset(x = 10.dp, y = h * nowAt.coerceIn(lo, hi) - 7.dp),
            style = Ty.hour.copy(fontWeight = FontWeight(900)), color = Tok.accent,
        )
        if (tall) {
            val text = buildAnnotatedString {
                if (future) { withStyle(SpanStyle(color = Tok.accent, fontWeight = FontWeight(700))) { append(Pl2.left(minutes)) }; append(" wolnego") }
                else append(listOf("Przerwa za tobą.", "Chwila oddechu za tobą.", "Odpoczynek zaliczony.")[(freeFrom / 15) % 3])
            }
            if (onNow != null) Column(Modifier.align(Alignment.CenterStart).padding(start = TextLeft, end = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text, style = Ty.meta, color = Tok.text3)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { AddChip("Co teraz?", "wand_stars", onNow); AddChip("Dodaj", "add", onAdd) }
            } else Row(Modifier.align(Alignment.CenterStart).padding(start = TextLeft, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text, style = Ty.meta, color = Tok.text3, modifier = Modifier.weight(1f, fill = false))
                if (future && minutes >= 45) { Spacer(Modifier.width(10.dp)); AddChip("Dodaj", "add", onAdd) }
            }
        }
    }
}

@Composable
private fun Hint(glyph: String, text: AnnotatedString, modifier: Modifier, extra: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(start = TextLeft - 8.dp, end = 20.dp, top = 6.dp, bottom = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph(glyph, size = 18.dp, tint = Tok.text3)
            Spacer(Modifier.width(10.dp))
            Text(text, style = Ty.meta, color = Tok.text3)
        }
        if (extra != null) Box(Modifier.padding(start = 28.dp, top = 10.dp)) { extra() }
    }
}

@Composable
private fun AddChip(label: String, glyph: String, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Row(
        Modifier.height(32.dp).clip(CircleShape).background(Tok.secondaryContainer).clickable { haptics.tick(); onClick() }.padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(glyph, size = 18.dp, tint = Tok.onSecondaryContainer)
        Spacer(Modifier.width(6.dp))
        Text(label, style = Ty.chip, color = Tok.onSecondaryContainer, maxLines = 1, softWrap = false)
    }
}

private const val STACK_ROWS = 3

/**
 * "Bez godziny": what this day should bring without saying when, most pressing first, and what is
 * due that day. A long press lifts a task onto the line; the arrow puts it into the first gap.
 */
@Composable
private fun DayStack(d: LocalDate, list: List<Entry<Task>>, look: TaskLookup, today: LocalDate, drag: TasksState, modifier: Modifier, onDrop: (Entry<Task>, Int) -> Unit, onTrash: (Entry<Task>) -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var all by rememberSaveable(d) { mutableStateOf(false) }
    val order = remember(today) { TaskOrder.by(today.toKotlinLocalDate()) }
    val (finished, open) = list.sortedWith { a, b -> order.compare(a.value, b.value) }.partition { it.value.completedAt != null }
    val rest = open.size - STACK_ROWS + finished.size
    val shown = if (all) open + finished else open.take(STACK_ROWS)
    AnimatedVisibility(list.isNotEmpty(), modifier, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 20.dp)) {
            Row(Modifier.padding(start = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Bez godziny", style = Ty.section, color = Tok.accent)
                if (open.isNotEmpty()) Rolling(open.size, Ty.section, Tok.text3, Modifier.padding(start = 8.dp))
            }
            Column(Modifier.animateContentSize(Motion.spatial()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                shown.forEachIndexed { i, e -> key(e.id) { StackRow(e, look, segmentShape(i, shown.size), d >= today, drag, onDrop, onTrash) } }
                if (open.isEmpty() && !all) Text("Wszystko zrobione.", style = Ty.meta, color = Tok.text3, modifier = Modifier.padding(start = 10.dp, bottom = 4.dp))
            }
            if (rest > 0 && (open.size > STACK_ROWS || finished.isNotEmpty())) {
                val label = when {
                    all -> "Zwiń"
                    open.size > STACK_ROWS -> "Jeszcze ${open.size - STACK_ROWS}" + if (finished.isNotEmpty()) " i ${finished.size} zrobione" else ""
                    else -> "${finished.size} ${Pl.plural(finished.size.toLong(), "zrobione", "zrobione", "zrobionych")}"
                }
                Text(label, style = Ty.chip, color = Tok.text2, modifier = Modifier.padding(top = 6.dp).clip(CircleShape).clickable { haptics.tick(); all = !all }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
    }
}

@Composable
private fun StackRow(e: Entry<Task>, look: TaskLookup, shape: androidx.compose.ui.graphics.Shape, fits: Boolean, drag: TasksState, onDrop: (Entry<Task>, Int) -> Unit, onTrash: (Entry<Task>) -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val completion = rememberCompletion(e)
    val t = e.value
    val c = taskColor(look, t)
    val pin = LocalPinnableContainer.current
    val drop by rememberUpdatedState(onDrop)
    val trash by rememberUpdatedState(onTrash)
    val task by rememberUpdatedState(e)
    var origin by remember { mutableStateOf(Offset.Zero) }
    val away by animateFloatAsState(if (drag.fromStack && drag.dragging?.id == e.id) 0.3f else 1f, Motion.effect(), label = "away")
    TaskBody(
        e, look, shape, completion,
        Modifier.graphicsLayer { alpha = away }.onGloballyPositioned { origin = it.positionInRoot() }.pointerInput(e.id) {
            var held: androidx.compose.ui.layout.PinnableContainer.PinnedHandle? = null
            fun end() { held?.release(); held = null; drag.dragging = null; drag.fromStack = false; drag.overTrash = false; drag.finger = Offset.Zero }
            detectDragGesturesAfterLongPress(
                onDragStart = { p -> if (!completion.done) { held = pin?.pin(); drag.finger = origin + p; drag.fromStack = true; drag.dragging = task; haptics.long() } },
                onDrag = { change, amount ->
                    change.consume()
                    if (drag.dragging == null) return@detectDragGesturesAfterLongPress
                    drag.finger += amount
                    drag.overTrash = Origins.rects["+"]?.inflate(28f)?.contains(drag.finger) == true
                },
                onDragEnd = {
                    val at = drag.minuteAt(drag.day, drag.finger.y)
                    if (drag.dragging != null) { if (drag.overTrash) trash(task) else if (at != null) { haptics.lowTick(); drop(task, at) } }
                    end()
                },
                onDragCancel = { end() },
            )
        }.clickable { ui.openTask(e) },
        showDate = false,
    ) {
        if (fits && !completion.done) Box(
            Modifier.size(40.dp).clip(CircleShape).clickable { haptics.click(); ui.fitIn(e) }, contentAlignment = Alignment.Center,
        ) { Glyph("vertical_align_bottom", size = 21.dp, tint = Tok.text2, contentDescription = "Wstaw w wolną lukę") }
        Box(
            Modifier.padding(start = 4.dp).size(40.dp).onGloballyPositioned { Origins.rects[e.id] = it.boundsInRoot() }.clip(CircleShape).background(Tones.container(c)),
            contentAlignment = Alignment.Center,
        ) { TaskGlyph(t, look.glyph(t), 22.dp, Tones.onContainer(c)) }
    }
}

/** Tend's radar: rhythms past their usual interval and wishes you can now afford, as outlined chips. */
@Composable
private fun Radar(modifier: Modifier) {
    val ui = LocalUi.current
    val prefs by ui.app.settings.ui.collectAsStateWithLifecycle()
    val rhythms by ui.repo.rhythms.collectAsStateWithLifecycle()
    val events by ui.repo.events.collectAsStateWithLifecycle()
    val wishes by ui.repo.wishes.collectAsStateWithLifecycle()
    val balance by ui.app.sync.balance.collectAsStateWithLifecycle()
    data class Blip(val key: String, val glyph: String, val color: Color, val label: String, val action: () -> Unit)
    val blips = buildList {
        if (prefs.rhythmsOnToday) {
            val byRhythm = events.groupBy { it.value.rhythmId }
            rhythms.filter { !it.value.archived }.forEach { r ->
                val s = Rhythms.summarize(byRhythm[r.id].orEmpty().map { it.value.at })
                val last = s.last ?: return@forEach
                val since = Rhythms.daysSince(last, System.currentTimeMillis(), ZoneId.systemDefault().toKotlinTimeZone())
                val limit = r.value.reminderDays ?: s.typicalDays?.last ?: return@forEach
                if (since > limit) add(Blip("r-" + r.id, "autorenew", Hue.of(r.value.hue).let { if (it == Hue.neutral) Tok.accent else it.color }, r.value.name) { ui.open(Route.Rhythm(r.id)) })
            }
        }
        if (prefs.wishesOnToday) wishes.filter { coverage(it.value.priceMinor, balance?.balanceMinor)?.affordable == true && (balance?.currency == null || balance?.currency == it.value.currency) }.forEach { w ->
            add(Blip("w-" + w.id, "shopping_bag", Hue.of(w.value.hue).let { if (it == Hue.neutral) Tok.palette("leaf") else it.color }, w.value.title) { ui.selectTab(Tab.MORE); ui.open(Route.Wishes) })
        }
    }
    AnimatedVisibility(blips.isNotEmpty(), modifier, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
        FlowRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 22.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            blips.forEach { b ->
                Row(
                    Modifier.heightIn(min = 44.dp).clip(CircleShape).border(1.5.dp, b.color.copy(alpha = 0.7f), CircleShape).pressable(onClick = b.action).padding(start = 4.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(b.color), contentAlignment = Alignment.Center) { Glyph(b.glyph, size = 20.dp, tint = b.color.onTone) }
                    Text(b.label, style = Ty.chip, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp))
                }
            }
        }
    }
}

// ------------------------------------------------------------------ replan

/** A calm card when things slipped: how many wait, their icons, and one way to sort them out. */
@Composable
private fun ReplanCard(waiting: List<Entry<Task>>, look: TaskLookup, modifier: Modifier, onOpen: () -> Unit, onLater: () -> Unit) {
    Column(
        modifier.padding(horizontal = 16.dp).padding(bottom = 18.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Tok.secondaryContainer).clickable(onClick = onOpen).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                waiting.take(4).forEach { e ->
                    val c = taskColor(look, e.value)
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Tok.secondaryContainer).padding(2.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                        TaskGlyph(e.value, look.glyph(e.value), 18.dp, c.onTone)
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Pl.plural(waiting.size.toLong(), "zadanie czeka", "zadania czekają", "zadań czeka").let { "${waiting.size} $it" }, style = Ty.rowStrong, color = Tok.onSecondaryContainer)
                Text("Bez stresu: ułożę je na nowo.", style = Ty.footnote, color = Tok.onSecondaryContainer.copy(alpha = 0.75f))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.height(40.dp).clip(CircleShape).background(Tok.accent).clickable(onClick = onOpen).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph("event_repeat", size = 18.dp, tint = Tok.onAccent)
                Spacer(Modifier.width(8.dp))
                Text("Przeplanuj", style = Ty.chip, color = Tok.onAccent)
            }
            Box(Modifier.height(40.dp).clip(CircleShape).clickable(onClick = onLater).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text("Nie teraz", style = Ty.chip, color = Tok.onSecondaryContainer)
            }
        }
    }
}

private enum class Target(val label: String, val glyph: String) { NOW("Od teraz", "schedule"), TOMORROW("Jutro", "today"), INBOX("Do Inboxu", "inbox") }

/**
 * Replan as one decision: pick where the slipped tasks go, see each new time before you agree.
 * Repeating tasks only move within today; tomorrow brings their own next time anyway.
 */
@Composable
private fun ReplanSheet(today: LocalDate, now: Int, missed: List<Entry<Task>>, overdue: List<Entry<Task>>, busy: List<Pair<Int, Int>>, look: TaskLookup, onDone: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    var target by remember { mutableStateOf(Target.NOW) }
    val all = missed + overdue
    var picked by remember { mutableStateOf(all.map { it.id }.toSet()) }
    fun movable(e: Entry<Task>) = target == Target.NOW || e.value.seriesId == null
    val chosen = all.filter { it.id in picked && movable(it) }
    val placed = remember(target, chosen.map { it.id }) {
        if (target != Target.NOW) emptyMap() else tend.core.Replan.place(
            chosen.map { Triple(it.id, it.value.plannedTime?.let(Dates::minutesOf) ?: 0, it.value.durationMin ?: 15) }, busy, maxOf(now, ui.dayEdges(today).first),
        ).toMap()
    }
    FloatingSheet(onDone) {
        SheetTitle("Przeplanuj") { }
        // A connected button group: one choice, the chosen segment rounds out.
        Row(Modifier.fillMaxWidth().height(52.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Target.entries.forEachIndexed { i, t ->
                val on = t == target
                val bg by animateColorAsState(if (on) Tok.accent else Tok.control, Motion.effect(), label = "seg")
                val ink by animateColorAsState(if (on) Tok.onAccent else Tok.text, Motion.effect(), label = "ink")
                val r by androidx.compose.animation.core.animateDpAsState(if (on) 26.dp else 10.dp, Motion.fastSpatial(), label = "r")
                val outer = 26.dp
                Row(
                    Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(
                        topStart = if (i == 0) outer else r, bottomStart = if (i == 0) outer else r,
                        topEnd = if (i == Target.entries.lastIndex) outer else r, bottomEnd = if (i == Target.entries.lastIndex) outer else r,
                    )).background(bg).clickable { haptics.tick(); target = t },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    AnimatedVisibility(on) { Glyph("check", Modifier.padding(end = 6.dp), size = 18.dp, tint = ink) }
                    Text(t.label, style = Ty.chip, color = ink, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        CardGroup {
            all.forEach { e ->
                val ok = movable(e)
                val on = e.id in picked && ok
                val c = taskColor(look, e.value)
                val was = e.value.plannedTime ?: Dates.parse(e.value.plannedDate)?.let { Dates.short(it, today) } ?: ""
                val becomes = when {
                    !ok -> "powtarza się, zostaje"
                    !on -> "zostaje"
                    target == Target.NOW -> placed[e.id]?.let { "$was → ${Dates.hhmm(it)}" } ?: "$was → jutro"
                    target == Target.TOMORROW -> "$was → jutro"
                    else -> "$was → Inbox"
                }
                CardRow(null, e.value.title, onClick = if (ok) ({ haptics.tick(); picked = if (e.id in picked) picked - e.id else picked + e.id }) else null, chevron = false, sub = null, trailing = {
                    AnimatedContent(becomes, transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut()) }, label = "to") {
                        Text(it, style = Ty.footnote, color = if (on) Tok.accent else Tok.text3, modifier = Modifier.padding(start = 8.dp))
                    }
                    Box(Modifier.padding(start = 10.dp).size(28.dp).clip(CircleShape).background(if (on) c else Tok.control), contentAlignment = Alignment.Center) {
                        if (on) Glyph("check", size = 18.dp, tint = c.onTone, weight = 700)
                    }
                })
            }
        }
        Spacer(Modifier.height(18.dp))
        PrimaryButton(if (chosen.isEmpty()) "Nic nie zaznaczone" else "Przeplanuj: ${chosen.size}", enabled = chosen.isNotEmpty(), glyph = "event_repeat") {
            val before = chosen.toList()
            val tomorrow = today.plusDays(1)
            val wake = Dates.hhmm(ui.dayEdges(tomorrow).first)
            fun later(t: Task) = t.copy(plannedDate = tomorrow.toString(), plannedTime = t.plannedTime?.let { maxOf(it, wake) })
            ui.launch {
                before.forEach { e ->
                    val moved = when (target) {
                        Target.NOW -> placed[e.id]?.let { e.value.copy(plannedDate = today.toString(), plannedTime = Dates.hhmm(it)) } ?: later(e.value)
                        Target.TOMORROW -> later(e.value)
                        Target.INBOX -> e.value.copy(plannedDate = null, plannedTime = null)
                    }
                    if (e.value.seriesId != null) ui.repo.saveEdit(e.id, e.value, moved, Scope.THIS) else ui.repo.saveTask(e.id, moved)
                }
            }
            haptics.complete()
            ui.undoable("Przeplanowane: ${before.size}") {
                before.forEach { e -> if (e.value.seriesId != null) ui.repo.saveEdit(e.id, e.value, e.value, Scope.THIS) else ui.repo.saveTask(e.id, e.value) }
            }
            onDone()
        }
    }
}

// ------------------------------------------------------------------ day bounds

/** Moves this day's wake-up or bedtime; the weekly plan lives in Ustawienia. */
@Composable
private fun DayBoundSheet(wake: Boolean, date: LocalDate, wakes: Map<kotlinx.datetime.LocalDate, kotlinx.datetime.LocalTime>, onDone: () -> Unit) {
    val ui = LocalUi.current
    val prefs by ui.repo.prefs.collectAsStateWithLifecycle()
    val b = prefs.day
    val kd = date.toKotlinLocalDate()
    val bounds = Day.bounds(b, kd, wakes)
    var pick by remember { mutableIntStateOf((if (wake) bounds.wakeMin else bounds.bedMin) % (24 * 60)) }
    val moved = if (wake) date.toString() in b.wakeOn else bounds.bedMoved
    FloatingSheet(onDone, scroll = false) {
        SheetTitle(if (wake) "Pobudka · ${Dates.short(date)}" else "Dobranoc · ${Dates.short(date)}") { }
        Text(
            if (wake) when (bounds.wakeFrom) {
                Day.Source.ALARM -> "Godzina prawdziwego budzika (telefon albo plan Daybreaka). Zmiana tutaj dotyczy tylko tego dnia."
                Day.Source.MOVED -> "Przesunięta na ten dzień."
                Day.Source.PLAN -> "Z planu tygodnia. Zmiana tutaj dotyczy tylko tego dnia."
            } else "Domyślnie ${Pl2.left(b.sleepMin)} snu przed następną pobudką. Zmiana tutaj dotyczy tylko tego dnia.",
            style = Ty.meta, color = Tok.text2,
        )
        Spacer(Modifier.height(10.dp))
        TimeWheel(pick, 0) { pick = it }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Ustaw na ten dzień", glyph = if (wake) "wb_twilight" else "bedtime") {
            val next = if (wake) b.copy(wakeOn = b.wakeOn + (date.toString() to Dates.hhmm(pick)))
            else b.copy(bedOn = b.bedOn + (date.toString() to (if (pick < bounds.wakeMin) pick + 24 * 60 else pick)))
            ui.launch { ui.repo.savePrefs(prefs.copy(day = next)) }
            onDone()
        }
        if (moved) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).clickable {
                val next = if (wake) b.copy(wakeOn = b.wakeOn - date.toString()) else b.copy(bedOn = b.bedOn - date.toString())
                ui.launch { ui.repo.savePrefs(prefs.copy(day = next)) }
                onDone()
            }, contentAlignment = Alignment.Center) { Text("Przywróć z planu", style = Ty.button, color = Tok.accent) }
        }
    }
}

// ------------------------------------------------------------------ week

private const val WeekFrom = 6 * 60
private val HourHeight = 62.dp

/** Seven columns of capsules on the background, aligned with the strip's days. */
@Composable
private fun WeekGrid(start: LocalDate, today: LocalDate, byDay: Map<LocalDate?, List<Entry<Task>>>, look: TaskLookup, modifier: Modifier, onOpen: (Entry<Task>) -> Unit) {
    val now = rememberNow()
    val days = (0 until 7).map { start.plusDays(it.toLong()) }
    val timed = days.map { d -> byDay[d].orEmpty().filter { it.value.plannedTime != null }.sortedBy { it.value.plannedTime } }
    val first = timed.flatten().minOfOrNull { Dates.minutesOf(it.value.plannedTime!!) }?.let { minOf(it - 30, WeekFrom) }?.coerceAtLeast(0) ?: WeekFrom
    val from = first / 60 * 60
    val to = 24 * 60
    fun y(min: Int) = HourHeight * ((min - from) / 60f)
    Box(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(y(to) + 160.dp)) {
            for (hr in from / 60 until 24) {
                Box(Modifier.offset(y = y(hr * 60)).fillMaxWidth().padding(start = 30.dp, end = 12.dp).height(1.dp).background(Tok.divider.copy(alpha = 0.35f)))
                Text("%02d".format(hr), Modifier.offset(x = 6.dp, y = y(hr * 60) - 7.dp), style = Ty.hour.copy(fontSize = 10.sp), color = Tok.text3)
            }
            Row(Modifier.fillMaxSize().padding(start = 30.dp, end = 12.dp)) {
                days.forEachIndexed { i, d ->
                    val list = timed[i]
                    val future = d > today
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        list.zipWithNext().forEach { (a, b) ->
                            val aEnd = Dates.minutesOf(a.value.plannedTime!!) + (a.value.durationMin ?: 0)
                            val bStart = Dates.minutesOf(b.value.plannedTime!!)
                            val c = if (future || (d == today && bStart > now)) Tok.pillIdle else taskColor(look, a.value)
                            Box(Modifier.align(Alignment.TopCenter).offset(y = y(aEnd)).width(2.dp).height((y(bStart) - y(aEnd)).coerceAtLeast(0.dp)).background(c))
                        }
                        list.forEach { e ->
                            val s = Dates.minutesOf(e.value.plannedTime!!)
                            val len = e.value.durationMin ?: 0
                            val c = taskColor(look, e.value)
                            val past = d < today || (d == today && s + len <= now) || e.value.completedAt != null
                            val h = maxOf(HourHeight * (len / 60f), 34.dp)
                            Box(
                                Modifier.align(Alignment.TopCenter).offset(y = y(s)).width(34.dp).height(h).clip(CircleShape)
                                    .background(if (past) c else Tok.pillIdle).clickable { onOpen(e) },
                                contentAlignment = Alignment.BottomCenter,
                            ) { TaskGlyph(e.value, look.glyph(e.value), 18.dp, if (past) c.onTone else c, Modifier.padding(bottom = 8.dp)) }
                        }
                    }
                }
            }
        }
    }
}

/** The day, shrunk to the current or next task, floating over the dock in week view. */
@Composable
private fun WeekCard(list: List<Entry<Task>>, look: TaskLookup, onOpen: (Entry<Task>) -> Unit, onExpand: () -> Unit) {
    val now = rememberNow()
    val timed = list.filter { it.value.plannedTime != null && it.value.completedAt == null }.sortedBy { it.value.plannedTime }
    val current = timed.firstOrNull { Dates.minutesOf(it.value.plannedTime!!) + (it.value.durationMin ?: 0) > now }
    var drag by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 100.dp).fillMaxWidth()
            .clip(RoundedCornerShape(28.dp)).background(Tok.control)
            .pointerInput(Unit) { detectVerticalDragGestures(onDragEnd = { if (drag < -40f) onExpand(); drag = 0f }) { _, dy -> drag += dy } }
            .clickable(onClick = onExpand)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-4).dp).size(32.dp, 4.dp).clip(CircleShape).background(Tok.text3.copy(alpha = 0.5f)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (current == null) {
                Text("Dziś nic więcej w planie", style = Ty.rowStrong, color = Tok.text2, modifier = Modifier.padding(vertical = 10.dp))
            } else {
                val c = taskColor(look, current.value)
                val s = Dates.minutesOf(current.value.plannedTime!!)
                Box(Modifier.size(46.dp).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                    TaskGlyph(current.value, look.glyph(current.value), 24.dp, c.onTone)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).clickable { onOpen(current) }) {
                    val len = current.value.durationMin ?: 0
                    Text(if (s <= now) "zostało ${Pl2.left(s + len - now)}" else "o ${current.value.plannedTime}", style = Ty.meta, color = Tok.text3)
                    Text(current.value.title, style = Ty.taskTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Glyph("expand_less", size = 24.dp, tint = Tok.text2)
            }
        }
    }
}

// ------------------------------------------------------------------ month

@Composable
private fun MonthSheet(day: LocalDate, look: TaskLookup, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    var month by remember { mutableStateOf(day.withDayOfMonth(1)) }
    val today = Dates.today()
    val byDay = rememberShown(month, month.plusMonths(1).minusDays(1)).byDay()
    FloatingSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(month, transitionSpec = {
                val f = targetState > initialState
                (slideInHorizontally(Motion.spatial()) { if (f) it / 3 else -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { if (f) -it / 3 else it / 3 } + fadeOut())
            }, label = "month", modifier = Modifier.weight(1f)) { m ->
                Text(
                    buildAnnotatedString {
                        append(Dates.month(m.monthValue).replaceFirstChar { it.uppercase() })
                        withStyle(SpanStyle(color = Tok.text3)) { append(" ${m.year}") }
                    },
                    style = Ty.navTitle.copy(fontSize = 26.sp),
                )
            }
            RoundButton("chevron_left", label = "Poprzedni miesiąc") { month = month.minusMonths(1) }
            Spacer(Modifier.width(6.dp))
            RoundButton("chevron_right", label = "Następny miesiąc") { month = month.plusMonths(1) }
            Spacer(Modifier.width(6.dp))
            Text(
                "Dziś", style = Ty.chip, color = Tok.onAccentContainer,
                modifier = Modifier.clip(CircleShape).background(Tok.accentContainer).clickable { onPick(today) }.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Row { weekdayNames.forEach { Text(it, Modifier.weight(1f), style = Ty.weekday, color = Tok.text3, textAlign = TextAlign.Center) } }
        val lead = month.dayOfWeek.value - 1
        val count = month.lengthOfMonth()
        for (week in 0 until (lead + count + 6) / 7) {
            Row(Modifier.padding(vertical = 4.dp)) {
                for (i in 0 until 7) {
                    val n = week * 7 + i - lead + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (n in 1..count) {
                            val d = month.withDayOfMonth(n)
                            val sel = d == day
                            Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable { onPick(d) }.padding(vertical = 3.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(38.dp).clip(if (sel) MaterialShapes.Cookie9Sided.toShape() else CircleShape)
                                        .background(if (sel) Tok.accent else Color.Transparent)
                                        .then(if (d == today && !sel) Modifier.border(2.dp, Tok.accent.copy(alpha = 0.6f), CircleShape) else Modifier),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("$n", style = Ty.dayNumber.copy(fontSize = 16.sp), color = if (sel) Tok.onAccent else if (d == today) Tok.accent else Tok.text)
                                }
                                DayDots(byDay[d].orEmpty().filter { it.value.plannedTime != null }.sortedBy { it.value.plannedTime }, look)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "1 godz. 24 min" style, short. */
object Pl2 {
    fun left(min: Int): String {
        val m = min.coerceAtLeast(0)
        return when {
            m < 60 -> "$m min"
            m % 60 == 0 -> "${m / 60} godz."
            else -> "${m / 60} godz. ${m % 60} min"
        }
    }
}
