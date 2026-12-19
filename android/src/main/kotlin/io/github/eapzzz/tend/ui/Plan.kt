package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import tend.core.Scope
import tend.core.Replan
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinTimeZone
import tend.core.Rhythms
import tend.core.Task
import tend.core.coverage

// Geometry measured on the recording (dp ≈ pt).
private val PillLeft = 44.dp
private val PillWidth = 53.dp
private val TextLeft = 110.dp
private val LineWidth = 3.dp

/** Pill height for a length: 30 min 77, 45 min 100, 90 min 169, capped at 210; no length is a circle. */
fun pillHeight(min: Int?): Dp = if (min == null || min <= 0) PillWidth else (31f + 1.53f * min).coerceIn(PillWidth.value, 210f).dp

private enum class Phase { PAST, RUNNING, FUTURE }

private class Slot(val e: Entry<Task>, val start: Int, val len: Int?, val phase: Phase, val color: Color) {
    val end get() = start + (len ?: 0)
    val done get() = e.value.completedAt != null
}

fun taskColor(look: TaskLookup, t: Task): Color = look.hue(t).let { if (it == Hue.neutral) Tok.accent else it.color }

private val weekdayNames = listOf("Pon", "Wt", "Śr", "Czw", "Pt", "Sob", "Nd")
private val monthsGen = listOf("stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia", "września", "października", "listopada", "grudnia")

/** Minutes since midnight, ticking every 20 s so the running pill and the now label move. */
@Composable
fun rememberNow(): Int {
    val v by produceState(LocalTime.now().let { it.hour * 60 + it.minute }) {
        while (true) { delay(20_000); value = LocalTime.now().let { it.hour * 60 + it.minute } }
    }
    return v
}

/**
 * Structured's day: the date and week strip on black, and the timeline on a rounded sheet
 * that can be pulled down to reveal the week.
 */
@Composable
fun PlanScreen(state: TasksState, onOpen: (Entry<Task>) -> Unit, onAdd: (LocalDate, Int?) -> Unit, onFocus: (Entry<Task>) -> Unit) {
    val ui = LocalUi.current
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val stored by ui.repo.stored.collectAsStateWithLifecycle()
    val today = Dates.today()
    val day = state.day
    val weekStart = day.minusDays((day.dayOfWeek.value - 1).toLong())
    val shown = remember(tasks, done, stored, weekStart) {
        ui.repo.expand(tasks, stored, weekStart.minusDays(7), weekStart.plusDays(13)) + done.filter { it.value.parentId == null }
    }
    val look = remember(shown, projects) { TaskLookup(shown, emptyList(), projects) }
    val byDay = remember(shown) { shown.filter { it.value.parentId == null }.groupBy { Dates.parse(it.value.plannedDate) } }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val pull = remember { Animatable(0f) }
    val openWeekAt = with(density) { 140.dp.toPx() }

    fun setWeek(on: Boolean) {
        state.week = on
        scope.launch { pull.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) }
    }

    Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            PlanHeader(day, today, state.week, byDay, look, onPick = { state.day = it }, onToday = { state.day = today })
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val full = constraints.maxHeight.toFloat()
                // Week grid sits behind the sheet and is revealed as the sheet slides down.
                val reveal = if (state.week) 1f else (pull.value / full).coerceIn(0f, 1f)
                if (reveal > 0f) WeekGrid(weekStart, today, byDay, look, Modifier.graphicsLayer { alpha = (reveal * 3f).coerceAtMost(1f) }) { e ->
                    state.day = Dates.parse(e.value.plannedDate) ?: day
                    onOpen(e)
                }
                val sheetY by animateFloatAsState(if (state.week) full else 0f, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow), label = "sheet")
                Box(
                    Modifier.fillMaxSize()
                        .offset { IntOffset(0, (sheetY + pull.value).roundToInt()) }
                        .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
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
                                    scope.launch { pull.snapTo(pull.value + available.y * 0.7f) }
                                    return Offset(0f, available.y)
                                }
                                return Offset.Zero
                            }

                            override suspend fun onPreFling(available: Velocity): Velocity {
                                if (pull.value <= 0f) return Velocity.Zero
                                if (pull.value > openWeekAt || available.y > 2200f) {
                                    state.week = true
                                    pull.snapTo(0f)
                                } else pull.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium))
                                return available
                            }
                        }
                    }
                    DayTimeline(
                        day, today, byDay[day].orEmpty(), shown, look,
                        Modifier.fillMaxSize().nestedScroll(pullConnection),
                        onDay = { state.day = it }, onOpen = onOpen, onAdd = onAdd, onFocus = onFocus, lift = state,
                    )
                    // Grab handle; dragging it also opens the week.
                    Box(
                        Modifier.align(Alignment.TopCenter).fillMaxWidth().height(22.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = { if (pull.value > openWeekAt) { state.week = true; scope.launch { pull.snapTo(0f) } } else scope.launch { pull.animateTo(0f, spring(0.8f, Spring.StiffnessMedium)) } },
                                ) { _, dy -> scope.launch { pull.snapTo((pull.value + dy).coerceAtLeast(0f)) } }
                            },
                        contentAlignment = Alignment.TopCenter,
                    ) { Box(Modifier.padding(top = 8.dp).size(46.dp, 5.dp).clip(CircleShape).background(Tok.control)) }
                }
                // In week view the day shrinks into a floating card over the tab bar.
                androidx.compose.animation.AnimatedVisibility(
                    state.week, Modifier.align(Alignment.BottomCenter),
                    enter = fadeIn(tween(200, 150)) + slideInVertically(spring(0.8f, Spring.StiffnessMediumLow)) { it / 2 },
                    exit = fadeOut(tween(120)) + slideOutVertically(tween(200)) { it / 2 },
                ) {
                    WeekCard(byDay[today].orEmpty(), today, look, onOpen = onOpen) { setWeek(false) }
                }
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
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 26.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildAnnotatedString {
                    append(if (week) Dates.month(day.monthValue).replaceFirstChar { it.uppercase() } else "${day.dayOfMonth} ${monthsGen[day.monthValue - 1]}")
                    withStyle(SpanStyle(color = Tok.accent)) { append(" ${day.year} ›") }
                },
                style = Ty.headerDate, color = Tok.text, maxLines = 1,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable { month = true },
            )
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF262626)).clickable { haptics.tick(); onToday() },
                contentAlignment = Alignment.Center,
            ) { Glyph(if (day == today) "today" else "event_upcoming", size = 22.dp, tint = Tok.text) }
        }
        Spacer(Modifier.height(14.dp))
        WeekStrip(day, today, week, byDay, look) { haptics.tick(); onPick(it) }
        Spacer(Modifier.height(if (week) 10.dp else 14.dp))
    }
    if (month) MonthSheet(day, byDay, look, onDismiss = { month = false }) { onPick(it); month = false }
}

@Composable
private fun WeekStrip(day: LocalDate, today: LocalDate, week: Boolean, byDay: Map<LocalDate?, List<Entry<Task>>>, look: TaskLookup, onPick: (LocalDate) -> Unit) {
    val start = day.minusDays((day.dayOfWeek.value - 1).toLong())
    var drag by remember { mutableStateOf(0f) }
    AnimatedContent(
        start,
        transitionSpec = {
            val forward = targetState > initialState
            (slideInHorizontally(spring(0.9f, Spring.StiffnessMediumLow)) { if (forward) it / 2 else -it / 2 } + fadeIn(tween(160))) togetherWith
                (slideOutHorizontally(tween(180)) { if (forward) -it / 2 else it / 2 } + fadeOut(tween(120)))
        },
        label = "week",
        modifier = Modifier.pointerInput(day) {
            detectHorizontalDragGestures(onDragEnd = {
                if (abs(drag) > 60f) onPick(day.plusWeeks(if (drag < 0) 1 else -1))
                drag = 0f
            }) { _, dx -> drag += dx }
        },
    ) { s ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 19.dp)) {
            for (i in 0 until 7) {
                val d = s.plusDays(i.toLong())
                val selected = d == day
                val bg by animateColorAsState(if (selected) Tok.accent else Color.Transparent, tween(180), label = "day")
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onPick(d) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(weekdayNames[i], style = Ty.weekday, color = Color(0xFF8C8C8C))
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.size(32.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                        Text(
                            "${d.dayOfMonth}", style = Ty.dayNumber,
                            color = if (selected) Tok.onAccent else if (d == today) Tok.accent else Tok.text,
                        )
                    }
                    if (!week) {
                        Spacer(Modifier.height(8.dp))
                        DayDots(byDay[d].orEmpty().filter { it.value.plannedTime != null }.sortedBy { it.value.plannedTime }, look)
                    }
                }
            }
        }
    }
}

/** The cluster of tiny overlapping task glyphs under each day. */
@Composable
private fun DayDots(list: List<Entry<Task>>, look: TaskLookup) {
    Box(Modifier.height(15.dp), contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
            list.take(4).forEach { e ->
                Box(
                    Modifier.size(15.dp).clip(CircleShape).background(Tok.bgTop).padding(1.2.dp).clip(CircleShape).background(taskColor(look, e.value)),
                    contentAlignment = Alignment.Center,
                ) { look.glyph(e.value)?.let { Glyph(it, size = 9.dp, tint = Color.White) } }
            }
        }
    }
}

// ------------------------------------------------------------------ timeline

@Composable
private fun DayTimeline(
    day: LocalDate, today: LocalDate, list: List<Entry<Task>>, all: List<Entry<Task>>, look: TaskLookup, modifier: Modifier,
    onDay: (LocalDate) -> Unit, onOpen: (Entry<Task>) -> Unit, onAdd: (LocalDate, Int?) -> Unit, onFocus: (Entry<Task>) -> Unit,
    lift: TasksState,
) {
    val ui = LocalUi.current
    val now = rememberNow()
    var trashing by remember { mutableStateOf<Entry<Task>?>(null) }
    fun moveTo(e: Entry<Task>, startMin: Int) {
        val at = Dates.hhmm(startMin.coerceIn(0, 24 * 60 - 5))
        ui.launch {
            if (e.value.seriesId != null) ui.repo.saveEdit(e.id, e.value, e.value.copy(plannedTime = at), Scope.THIS)
            else ui.repo.saveTask(e.id, e.value.copy(plannedTime = at))
        }
        ui.toast("Przeniesione na $at")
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
    var drag by remember { mutableStateOf(0f) }
    AnimatedContent(
        day,
        transitionSpec = {
            val forward = targetState > initialState
            (slideInHorizontally(spring(0.9f, Spring.StiffnessMediumLow)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(200))) togetherWith
                (slideOutHorizontally(tween(200)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(140)))
        },
        label = "day",
        modifier = modifier.pointerInput(day) {
            detectHorizontalDragGestures(onDragEnd = {
                if (abs(drag) > 80f) onDay(day.plusDays(if (drag < 0) 1 else -1))
                drag = 0f
            }) { _, dx -> drag += dx }
        },
    ) { d ->
        val dayList = if (d == day) list else all.filter { Dates.parse(it.value.plannedDate) == d && it.value.parentId == null }
        val slots = remember(dayList, now, d) {
            dayList.filter { it.value.plannedTime != null }.sortedBy { it.value.plannedTime }.map { e ->
                val start = Dates.minutesOf(e.value.plannedTime!!)
                val len = e.value.durationMin
                val phase = when {
                    d < today -> Phase.PAST
                    d > today -> Phase.FUTURE
                    start + (len ?: 0) <= now && !(len == null && start == now) -> if (start <= now) Phase.PAST else Phase.FUTURE
                    start <= now -> Phase.RUNNING
                    else -> Phase.FUTURE
                }
                Slot(e, start, len, phase, taskColor(look, e.value))
            }
        }
        val anytime = dayList.filter { it.value.plannedTime == null }
        val overdue = if (d == today) all.filter { e -> e.value.completedAt == null && e.value.parentId == null && Dates.parse(e.value.plannedDate)?.isBefore(today) == true } else emptyList()
        val state = rememberLazyListState()
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(top = 26.dp, bottom = 150.dp)) {
            if (overdue.isNotEmpty()) item(key = "overdue") {
                Hint("history", buildAnnotatedString {
                    append("Zaległe z poprzednich dni: ")
                    withStyle(SpanStyle(color = Tok.accent)) { append("${overdue.size}") }
                }, Modifier.animateItem()) {
                    AddChip("Przenieś na dziś", "arrow_forward_ios") {
                        ui.launch { overdue.forEach { ui.repo.saveTask(it.id, it.value.copy(plannedDate = today.toString())) } }
                        ui.toast("Przeniesione na dziś: ${overdue.size}")
                    }
                }
            }
            val missed = if (d == today) slots.filter { !it.done && it.phase == Phase.PAST } else emptyList()
            if (missed.isNotEmpty()) item(key = "replan") {
                Hint("history", buildAnnotatedString {
                    append("Nie wszystko poszło wg planu: ")
                    withStyle(SpanStyle(color = Tok.accent)) { append("${missed.size}") }
                    append(" czeka.")
                }, Modifier.animateItem()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AddChip("Przeplanuj od teraz", "schedule") {
                            val busy = slots.filter { it !in missed && !it.done && it.end > now }.map { it.start to (it.len ?: 0) }
                            val placed = Replan.place(missed.map { Triple(it.e.id, it.start, it.len ?: 0) }, busy, now)
                            ui.launch {
                                placed.forEach { (id, at) ->
                                    val e = missed.first { it.e.id == id }.e
                                    val moved = if (at == null) e.value.copy(plannedDate = today.plusDays(1).toString()) else e.value.copy(plannedTime = Dates.hhmm(at))
                                    if (e.value.seriesId != null) ui.repo.saveEdit(e.id, e.value, moved, Scope.THIS) else ui.repo.saveTask(e.id, moved)
                                }
                            }
                            ui.toast("Przeplanowane: ${placed.count { it.second != null }}" + placed.count { it.second == null }.let { if (it > 0) ", na jutro: $it" else "" })
                        }
                        AddChip("Na jutro", "arrow_forward_ios") {
                            ui.launch {
                                missed.forEach { s ->
                                    val moved = s.e.value.copy(plannedDate = today.plusDays(1).toString())
                                    if (s.e.value.seriesId != null) ui.repo.saveEdit(s.e.id, s.e.value, moved, Scope.THIS) else ui.repo.saveTask(s.e.id, moved)
                                }
                            }
                            ui.toast("Na jutro: ${missed.size}")
                        }
                    }
                }
            }
            if (anytime.isNotEmpty() || d == today) item(key = "allday") { AllDayRow(anytime, look, d == today, Modifier.animateItem(), onOpen) }
            if (slots.isEmpty()) item(key = "empty") {
                Hint(
                    if (d < today) "bedtime" else "timer",
                    buildAnnotatedString { append(if (d < today) "Ten dzień jest już za tobą." else if (anytime.isEmpty()) "Pusty dzień. Co chcesz w nim zrobić?" else "Nic o konkretnej godzinie.") },
                    Modifier.animateItem(),
                ) { if (d >= today) AddChip("Dodaj zadanie", "add") { onAdd(d, null) } }
            }
            slots.forEachIndexed { i, s ->
                val prev = slots.getOrNull(i - 1)
                val next = slots.getOrNull(i + 1)
                item(key = s.e.id) {
                    SlotRow(
                        s, look, now.takeIf { d == today },
                        lineAbove = prev?.let { lineColor(it) }, lineBelow = next?.let { lineColor(s) },
                        // Back-to-back tasks share one label at the seam.
                        showStart = prev == null || prev.end < s.start,
                        modifier = Modifier.animateItem(),
                        onOpen = { onOpen(s.e) }, onFocus = { onFocus(s.e) },
                        drag = lift, onMove = { moveTo(s.e, it) }, onTrash = { trash(s.e) },
                    )
                }
                if (next != null) {
                    val gap = next.start - s.end
                    item(key = "gap-" + s.e.id) {
                        Gap(gap, past = next.start <= now && d == today || d < today, color = lineColor(s), dashed = s.phase != Phase.FUTURE, startMin = s.end, Modifier.animateItem()) { onAdd(d, s.end) }
                    }
                }
            }
            if (slots.isNotEmpty() && d >= today) {
                val last = slots.last()
                item(key = "end") {
                    Hint("add_circle", buildAnnotatedString { append("Coś jeszcze dziś wieczorem?".takeIf { d == today } ?: "Coś jeszcze tego dnia?") }, Modifier.animateItem().padding(top = 6.dp)) {
                        AddChip("Dodaj zadanie", "add") { onAdd(d, last.end) }
                    }
                }
            }
        }
    }
}

private fun lineColor(s: Slot): Color = if (s.phase == Phase.FUTURE && !s.done) Tok.pillIdle else s.color

@Composable
private fun SlotRow(
    s: Slot, look: TaskLookup, now: Int?, lineAbove: Color?, lineBelow: Color?, showStart: Boolean, modifier: Modifier,
    onOpen: () -> Unit, onFocus: () -> Unit, drag: TasksState, onMove: (Int) -> Unit, onTrash: () -> Unit,
) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val t = s.e.value
    val h = pillHeight(s.len)
    val density = LocalDensity.current
    // Long-press lifts the task; vertical travel moves it in 5-minute steps, the + becomes a trash.
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var rowTop by remember { mutableStateOf(Offset.Zero) }
    var grabbed by remember { mutableStateOf(Offset.Zero) }
    val lifted = drag.dragging?.id == s.e.id
    val stepPx = with(density) { 7.5.dp.toPx() }
    val delta = if (lifted) (dragY / stepPx).roundToInt() * 5 else 0
    LaunchedEffect(delta) { if (lifted && delta != 0) haptics.tick() }
    DisposableEffect(s.e.id) { onDispose { Origins.rects.remove(s.e.id) } }
    LaunchedEffect(drag.overTrash) { if (lifted && drag.overTrash) haptics.press() }
    val lift by animateFloatAsState(if (lifted) 1f else 0f, spring(0.6f, Spring.StiffnessMedium), label = "lift")
    val start = s.start + delta
    val end = s.end + delta
    // The gesture outlives recompositions; read the latest callbacks, not the first ones.
    val move by rememberUpdatedState(onMove)
    val drop by rememberUpdatedState(onTrash)
    val from by rememberUpdatedState(s.start)
    Box(
        modifier.fillMaxWidth().heightIn(min = h)
            .zIndex(if (lifted) 1f else 0f)
            .onGloballyPositioned { if (!lifted) rowTop = it.positionInRoot() }
            .graphicsLayer {
                translationY = if (lifted) dragY else 0f
                translationX = if (lifted) dragX * 0.25f else 0f
                scaleX = 1f + 0.03f * lift; scaleY = 1f + 0.03f * lift
                alpha = if (lifted && drag.overTrash) 0.55f else 1f
            }
            .pointerInput(s.e.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { p -> grabbed = p; dragX = 0f; dragY = 0f; drag.dragging = s.e; haptics.press() },
                    onDrag = { change, amount ->
                        change.consume()
                        dragX += amount.x; dragY += amount.y
                        val finger = rowTop + grabbed + Offset(dragX, dragY)
                        drag.overTrash = Origins.rects["+"]?.inflate(24f)?.contains(finger) == true
                    },
                    onDragEnd = {
                        val steps = (dragY / stepPx).roundToInt() * 5
                        if (drag.overTrash) drop() else if (steps != 0) move(from + steps)
                        drag.dragging = null; drag.overTrash = false; dragX = 0f; dragY = 0f
                    },
                    onDragCancel = { drag.dragging = null; drag.overTrash = false; dragX = 0f; dragY = 0f },
                )
            }
            .drawBehind {
                val x = (PillLeft + PillWidth / 2).toPx()
                val w = LineWidth.toPx()
                lineAbove?.let { drawLine(it, Offset(x, 0f), Offset(x, size.height / 2), w) }
                lineBelow?.let { drawLine(it, Offset(x, size.height / 2), Offset(x, size.height), w) }
            }
            .pressable(onClick = onOpen),
    ) {
        // Hour labels straddle the pill's edges; the running task prints the current time bold.
        Box(Modifier.align(Alignment.CenterStart).width(PillLeft).height(h)) {
            val label = Modifier.padding(start = 9.dp)
            val hourColor = if (lifted) Tok.accent else Tok.text3
            if (s.len == null || s.len <= 0) Text(Dates.hhmm(start), label.align(Alignment.CenterStart), style = Ty.hour, color = hourColor)
            else {
                if (showStart || lifted) Text(Dates.hhmm(start), label.align(Alignment.TopStart).offset(y = (-7).dp), style = Ty.hour, color = hourColor)
                Text(Dates.hhmm(end), label.align(Alignment.BottomStart).offset(y = 7.dp), style = Ty.hour, color = hourColor)
                if (s.phase == Phase.RUNNING && now != null) {
                    val f = ((now - s.start).toFloat() / s.len).coerceIn(0f, 1f)
                    Text(Dates.hhmm(now), label.align(Alignment.TopStart).offset(y = h * f - 7.dp), style = Ty.hour.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = Tok.text)
                }
            }
        }
        Pill(s, look, now, Modifier.align(Alignment.CenterStart).offset(x = PillLeft).onGloballyPositioned { Origins.rects[s.e.id] = it.boundsInRoot() }, h)
        Row(
            Modifier.align(Alignment.CenterStart).padding(start = TextLeft, end = 8.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val meta = when {
                        lifted -> if (s.len != null && s.len > 0) "${Dates.hhmm(start)}–${Dates.hhmm(end)}" else Dates.hhmm(start)
                        s.phase == Phase.RUNNING && now != null && s.len != null -> "${Pl2.left(s.end - now)} pozostało"
                        s.len != null && s.len > 0 -> "${Dates.hhmm(s.start)}–${Dates.hhmm(s.end)} (${durationLabel(s.len)})"
                        else -> Dates.hhmm(s.start)
                    }
                    Text(meta, style = Ty.meta, color = Tok.text3, maxLines = 1)
                    if (t.seriesId != null) Glyph("repeat", Modifier.padding(start = 5.dp), size = 14.dp, tint = Tok.text3)
                }
                Text(
                    t.title, style = Ty.taskTitle, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = if (s.done) Tok.text3 else Tok.text,
                    textDecoration = if (s.done) TextDecoration.LineThrough else null,
                )
                val checks = t.checklist
                if (checks.isNotEmpty() || t.notes.isNotBlank() || s.phase == Phase.RUNNING) {
                    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (s.phase == Phase.RUNNING && !s.done) MiniChip("adjust", "Fokus", filled = true, onClick = onFocus)
                        if (checks.isNotEmpty()) MiniChip("check_box", "${checks.count { it.done }}/${checks.size}", filled = false, trailing = true, onClick = onOpen)
                        if (t.notes.isNotBlank()) Glyph("sticky_note_2", size = 17.dp, tint = Tok.text3)
                    }
                }
            }
            CheckRing(s.color, s.done) { now2 ->
                ui.launch { ui.repo.setDone(s.e, now2) }
                if (now2) { haptics.complete(); ui.undoable("Zrobione: ${t.title}") { ui.repo.setDone(s.e.copy(value = s.e.value.copy(completedAt = 1)), false) } } else haptics.tick()
            }
        }
    }
}

/** Past and done pills are filled; ahead they are grey with a coloured glyph; a running one fills to now. */
@Composable
private fun Pill(s: Slot, look: TaskLookup, now: Int?, modifier: Modifier, h: Dp) {
    val glyph = look.glyph(s.e.value) ?: "circle"
    val filled = s.done || s.phase == Phase.PAST
    val progress = if (s.phase == Phase.RUNNING && now != null && s.len != null && s.len > 0) ((now - s.start).toFloat() / s.len).coerceIn(0f, 1f) else 0f
    val fill by animateFloatAsState(if (filled) 1f else progress, tween(500), label = "fill")
    Box(modifier.width(PillWidth).height(h).clip(CircleShape).background(Tok.pillIdle), contentAlignment = Alignment.Center) {
        if (fill > 0f) Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(h * fill)
                .background(if (fill >= 1f) Brush.verticalGradient(listOf(s.color, s.color)) else Brush.verticalGradient(0.75f to s.color, 1f to s.color.copy(alpha = 0.35f))),
        )
        Glyph(glyph, size = 25.dp, tint = if (fill >= 0.55f) Color.White else s.color)
    }
}

/** Hollow ring in the task colour; fills with a white check and a little bounce when done. */
@Composable
fun CheckRing(color: Color, done: Boolean, size: Dp = 23.dp, onToggle: (Boolean) -> Unit) {
    var bounce by remember { mutableIntStateOf(0) }
    val scale = remember { Animatable(1f) }
    LaunchedEffect(bounce) {
        if (bounce > 0) { scale.animateTo(0.78f, tween(90)); scale.animateTo(1f, spring(0.4f, Spring.StiffnessMedium)) }
    }
    val fill by animateFloatAsState(if (done) 1f else 0f, spring(0.7f, Spring.StiffnessMedium), label = "ring")
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable { bounce++; onToggle(!done) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size).scale(scale.value)) {
            val stroke = 2.3.dp.toPx()
            drawCircle(color, radius = size.toPx() / 2 - stroke / 2, style = Stroke(stroke))
            if (fill > 0f) drawCircle(color, radius = (size.toPx() / 2) * fill)
        }
        if (fill > 0.6f) Glyph("check", Modifier.scale(scale.value * fill), size = size * 0.7f, tint = Color.White)
    }
}

@Composable
private fun MiniChip(glyph: String, text: String, filled: Boolean, trailing: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.height(24.dp).clip(CircleShape).background(if (filled) Tok.accent else Tok.pillIdle).clickable(onClick = onClick).padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(glyph, size = 15.dp, tint = if (filled) Color.White else Tok.text2)
        Spacer(Modifier.width(5.dp))
        Text(text, style = Ty.meta.copy(fontSize = 13.5.sp), color = if (filled) Color.White else Tok.text2)
        if (trailing) Glyph("chevron_right", size = 15.dp, tint = Tok.text2)
    }
}

/** Gaps: short ones keep the line going; longer ones get a grey line of text, ahead also "+ Dodaj". */
@Composable
private fun Gap(minutes: Int, past: Boolean, color: Color, dashed: Boolean, startMin: Int, modifier: Modifier, onAdd: () -> Unit) {
    val lineMod = Modifier.drawBehind {
        val x = (PillLeft + PillWidth / 2).toPx()
        drawLine(
            if (dashed) color else Tok.pillIdle, Offset(x, 0f), Offset(x, size.height), LineWidth.toPx(),
            pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null,
        )
    }
    if (minutes < 30) {
        Box(modifier.then(lineMod).fillMaxWidth().height((minutes * 0.7f).coerceIn(4f, 16f).dp))
        return
    }
    val seed = startMin / 15
    val pastLines = listOf("Przerwa zaliczona. Lecimy dalej!", "Chwila oddechu za tobą.", "Odpoczynek — naładowane.")
    Column(modifier.then(lineMod).fillMaxWidth().padding(vertical = 20.dp)) {
        if (past) Hint("snooze", buildAnnotatedString { append(pastLines[seed % pastLines.size]) }, Modifier)
        else {
            val d = Pl2.left(minutes)
            val text = buildAnnotatedString {
                when (seed % 3) {
                    0 -> { append("Przekąska za "); withStyle(SpanStyle(color = Tok.accent)) { append(d) }; append("?") }
                    1 -> { withStyle(SpanStyle(color = Tok.accent)) { append(d) }; append(" na coś dużego?") }
                    else -> { withStyle(SpanStyle(color = Tok.accent)) { append(d) }; append(" na pasję.") }
                }
            }
            Hint("timer", text, Modifier) { if (minutes >= 60) AddChip("Dodaj zadanie", "add", onAdd) }
        }
    }
}

@Composable
private fun Hint(glyph: String, text: androidx.compose.ui.text.AnnotatedString, modifier: Modifier, extra: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(start = TextLeft - 10.dp, end = 20.dp, top = 4.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph(glyph, size = 18.dp, tint = Tok.text3)
            Spacer(Modifier.width(10.dp))
            Text(text, style = Ty.meta, color = Tok.text3)
        }
        if (extra != null) Box(Modifier.padding(start = 28.dp, top = 8.dp)) { extra() }
    }
}

@Composable
private fun AddChip(label: String, glyph: String, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Row(
        Modifier.height(28.dp).clip(CircleShape).background(Tok.accent.copy(alpha = 0.22f)).clickable { haptics.tick(); onClick() }.padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(glyph, size = 15.dp, tint = Tok.accent)
        Spacer(Modifier.width(5.dp))
        Text(label, style = Ty.meta.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Tok.accent, maxLines = 1, softWrap = false)
    }
}

/** All-day tasks and Tend's radar as a row of round icons over the timeline. */
@Composable
private fun AllDayRow(anytime: List<Entry<Task>>, look: TaskLookup, isToday: Boolean, modifier: Modifier, onOpen: (Entry<Task>) -> Unit) {
    val ui = LocalUi.current
    val prefs by ui.app.settings.ui.collectAsStateWithLifecycle()
    val rhythms by ui.repo.rhythms.collectAsStateWithLifecycle()
    val events by ui.repo.events.collectAsStateWithLifecycle()
    val wishes by ui.repo.wishes.collectAsStateWithLifecycle()
    val balance by ui.app.sync.balance.collectAsStateWithLifecycle()
    data class Bubble(val key: String, val glyph: String, val color: Color, val label: String, val filled: Boolean, val ring: Boolean, val action: () -> Unit)
    val bubbles = buildList {
        anytime.forEach { e -> add(Bubble(e.id, look.glyph(e.value) ?: "circle", taskColor(look, e.value), e.value.title, e.value.completedAt != null, false) { onOpen(e) }) }
        if (isToday && prefs.rhythmsOnToday) {
            val byRhythm = events.groupBy { it.value.rhythmId }
            rhythms.filter { !it.value.archived }.forEach { r ->
                val s = Rhythms.summarize(byRhythm[r.id].orEmpty().map { it.value.at })
                val last = s.last ?: return@forEach
                val since = Rhythms.daysSince(last, System.currentTimeMillis(), ZoneId.systemDefault().toKotlinTimeZone())
                val limit = r.value.reminderDays ?: s.typicalDays?.last ?: return@forEach
                if (since > limit) add(Bubble("r-" + r.id, "autorenew", Hue.of(r.value.hue).let { if (it == Hue.neutral) Tok.accent else it.color }, r.value.name, false, true) { ui.open(Route.Rhythm(r.id)) })
            }
        }
        if (isToday && prefs.wishesOnToday) {
            val b = balance?.balanceMinor
            wishes.filter { coverage(it.value.priceMinor, b)?.affordable == true && (balance?.currency == null || balance?.currency == it.value.currency) }.forEach { w ->
                add(Bubble("w-" + w.id, "shopping_bag", Hue.of(w.value.hue).let { if (it == Hue.neutral) Tok.palette("leaf") else it.color }, w.value.title, false, true) { ui.selectTab(Tab.MORE); ui.open(Route.Wishes) })
            }
        }
    }
    if (bubbles.isEmpty()) return
    LazyRow(modifier.fillMaxWidth().padding(bottom = 18.dp), contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(bubbles, key = { it.key }) { b ->
            Column(Modifier.width(62.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = b.action), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(50.dp).clip(CircleShape).background(if (b.filled) b.color else Tok.pillIdle)
                        .then(if (b.ring) Modifier.border(2.dp, b.color, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) { Glyph(b.glyph, size = 24.dp, tint = if (b.filled) Color.White else b.color) }
                Spacer(Modifier.height(6.dp))
                Text(
                    b.label, style = Ty.footnote.copy(fontSize = 12.sp), color = if (b.filled) Tok.text3 else Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (b.filled) TextDecoration.LineThrough else null,
                )
            }
        }
    }
}

// ------------------------------------------------------------------ week

private const val WeekFrom = 6 * 60
private val HourHeight = 62.dp

/** Seven columns of capsules on black, aligned with the strip's days. */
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
                Text(
                    "%02d".format(hr) + "⁰⁰", Modifier.offset(x = 4.dp, y = y(hr * 60) - 6.dp),
                    style = Ty.hour.copy(fontSize = 9.sp), color = Tok.text3,
                )
            }
            Row(Modifier.fillMaxSize().padding(horizontal = 19.dp)) {
                days.forEachIndexed { i, d ->
                    val list = timed[i]
                    val future = d > today
                    Box(Modifier.weight(1f).fillMaxSize()) {
                        // The column's spine, coloured while the day is behind us.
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
                            ) { Glyph(look.glyph(e.value) ?: "circle", Modifier.padding(bottom = 6.dp), size = 20.dp, tint = if (past) Color.White else c) }
                        }
                    }
                }
            }
        }
    }
}

/** The day, shrunk to the current or next task, floating over the tab bar in week view. */
@Composable
private fun WeekCard(list: List<Entry<Task>>, today: LocalDate, look: TaskLookup, onOpen: (Entry<Task>) -> Unit, onExpand: () -> Unit) {
    val now = rememberNow()
    val timed = list.filter { it.value.plannedTime != null && it.value.completedAt == null }.sortedBy { it.value.plannedTime }
    val current = timed.firstOrNull { Dates.minutesOf(it.value.plannedTime!!) + (it.value.durationMin ?: 0) > now }
    var drag by remember { mutableStateOf(0f) }
    Box(
        Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 96.dp).fillMaxWidth()
            .clip(RoundedCornerShape(26.dp)).background(Color(0xF22C2B2F))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(26.dp))
            .pointerInput(Unit) { detectVerticalDragGestures(onDragEnd = { if (drag < -40f) onExpand(); drag = 0f }) { _, dy -> drag += dy } }
            .clickable(onClick = onExpand)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Box(Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).size(36.dp, 4.dp).clip(CircleShape).background(Tok.text3))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (current == null) {
                Text("Dziś nic więcej w planie", style = Ty.rowStrong, color = Tok.text2, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                val c = taskColor(look, current.value)
                val s = Dates.minutesOf(current.value.plannedTime!!)
                Box(Modifier.size(46.dp).clip(CircleShape).background(Tok.pillIdle), contentAlignment = Alignment.Center) {
                    Glyph(look.glyph(current.value) ?: "circle", size = 24.dp, tint = c)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).clickable { onOpen(current) }) {
                    val len = current.value.durationMin ?: 0
                    Text(if (s <= now) "${Pl2.left(s + len - now)} pozostało" else "o ${current.value.plannedTime}", style = Ty.meta, color = Tok.text3)
                    Text(current.value.title, style = Ty.taskTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                CheckRing(c, false) { }
            }
        }
    }
}

// ------------------------------------------------------------------ month

@Composable
private fun MonthSheet(day: LocalDate, byDay: Map<LocalDate?, List<Entry<Task>>>, look: TaskLookup, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    var month by remember { mutableStateOf(day.withDayOfMonth(1)) }
    val today = Dates.today()
    FloatingSheet(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                buildAnnotatedString {
                    append(Dates.month(month.monthValue).replaceFirstChar { it.uppercase() })
                    withStyle(SpanStyle(color = Tok.accent)) { append(" ${month.year}") }
                },
                style = Ty.headerDate.copy(fontSize = 22.sp), modifier = Modifier.weight(1f),
            )
            RoundButton("chevron_left") { month = month.minusMonths(1) }
            Spacer(Modifier.width(6.dp))
            RoundButton("chevron_right") { month = month.plusMonths(1) }
            Spacer(Modifier.width(6.dp))
            Text(
                "Dziś", style = Ty.chip, color = Tok.text,
                modifier = Modifier.clip(CircleShape).background(Tok.control).clickable { onPick(today) }.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Row { weekdayNames.forEach { Text(it, Modifier.weight(1f), style = Ty.footnote.copy(fontSize = 11.sp), color = Tok.text3, textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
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
                            Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { onPick(d) }.padding(vertical = 3.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(32.dp).clip(CircleShape).background(if (sel) Tok.accent else Color.Transparent), contentAlignment = Alignment.Center) {
                                    Text("$n", style = Ty.row.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = if (sel) Color.White else if (d == today) Tok.accent else Tok.text)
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

@Suppress("unused")
private fun daysBetween(a: LocalDate, b: LocalDate) = ChronoUnit.DAYS.between(a, b)
