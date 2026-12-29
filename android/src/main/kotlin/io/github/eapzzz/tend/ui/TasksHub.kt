@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch
import kotlinx.datetime.toInstant
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Project
import tend.core.School
import tend.core.Task
import tend.core.TaskOrder

/** The ways to look at everything there is to do; projects follow them in the same row. */
enum class HubView(val label: String, val glyph: String) {
    TODAY("Dziś", "today"), INBOX("Inbox", "inbox"), IMPORTANT("Ważne", "flag"), UPCOMING("Nadchodzące", "event");

    /** What the + starts from here. */
    fun draft(): Task = when (this) {
        TODAY -> draft(day = Dates.today())
        INBOX -> draft(null)
        IMPORTANT -> draft(null).copy(priority = 1)
        UPCOMING -> draft(day = Dates.today().plusDays(1))
    }
}

/**
 * Zadania: one list answering "what is there to do", in one order everywhere ([TaskOrder]).
 * The hour is optional here; the day's line on Plan answers "when".
 */
@Composable
fun TasksHub(state: TasksState, onSearch: () -> Unit) {
    val ui = LocalUi.current
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val stored by ui.repo.stored.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val today = Dates.today()
    val look = remember(tasks, done, projects) { TaskLookup(tasks, done, projects) }
    val order = remember(today) { TaskOrder.by(today.toKotlinLocalDate()) }
    // Series show up as today's occurrence only; the days ahead would drown in daily habits.
    val open = remember(tasks, stored, today) {
        ui.repo.expand(tasks, stored, today, today).filter { it.value.parentId == null && it.value.completedAt == null }.sortedWith { a, b -> order.compare(a.value, b.value) }
    }
    val inbox = open.filter { it.value.projectId == null && it.value.plannedDate == null }
    val forToday = open.filter { e -> isForToday(e.value, today) }
    val important = open.filter { TaskOrder.rank(it.value, today.toKotlinLocalDate()) < 4 && it.value.seriesId == null }
    var quick by remember { mutableStateOf<Entry<Task>?>(null) }
    var newProject by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Tok.bgTop).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                state.hub, Modifier.weight(1f),
                transitionSpec = {
                    val f = targetState > initialState
                    (slideInVertically(Motion.spatial()) { if (f) it / 2 else -it / 2 } + fadeIn(tween(160))) togetherWith (slideOutVertically(tween(160)) { if (f) -it / 2 else it / 2 } + fadeOut(tween(100)))
                },
                label = "title",
            ) { v ->
                Column {
                    Text(v.label, style = Ty.headerDate, color = Tok.text, maxLines = 1)
                    Text(
                        when (v) {
                            HubView.TODAY -> Dates.long(today)
                            HubView.INBOX -> if (inbox.isEmpty()) "Tu trafia wszystko bez dnia i projektu" else "Pomysły i sprawy bez dnia"
                            HubView.IMPORTANT -> "Z priorytetem albo bliskim terminem"
                            HubView.UPCOMING -> "Plany, terminy i sprawdziany"
                        },
                        style = Ty.meta, color = Tok.text2,
                    )
                }
            }
            RoundButton("search", size = 48.dp, label = "Szukaj", onClick = onSearch)
        }
        LazyRow(Modifier.padding(top = 14.dp, bottom = 14.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(HubView.entries, key = { it.name }) { v ->
                val n = when (v) { HubView.TODAY -> forToday.size; HubView.INBOX -> inbox.size; HubView.IMPORTANT -> important.size; HubView.UPCOMING -> null }
                ViewChip(v.label, v.glyph, n, state.hub == v, null) { state.hub = v }
            }
            items(projects.filter { !it.value.archived }.sortedBy { it.value.order }, key = { it.id }) { p ->
                ViewChip(p.value.name, "folder", open.count { it.value.projectId == p.id }, false, hueOf(p).color) { ui.open(Route.Project(p.id)) }
            }
            item(key = "new") { ViewChip("Projekt", "add", null, false, null) { newProject = true } }
        }
        AnimatedContent(
            state.hub, Modifier.weight(1f).clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(Tok.sheet),
            transitionSpec = {
                val f = targetState > initialState
                if (reducedMotionFlag) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                else (slideInHorizontally(Motion.spatial()) { if (f) it / 5 else -it / 5 } + fadeIn(tween(200, 50))) togetherWith (slideOutHorizontally(Motion.spatial()) { if (f) -it / 5 else it / 5 } + fadeOut(tween(100)))
            },
            label = "view",
        ) { v ->
            when (v) {
                HubView.TODAY -> TodayView(forToday, open, done, look, today) { quick = it }
                HubView.INBOX -> InboxView(inbox, done, look) { quick = it }
                HubView.IMPORTANT -> ImportantView(important, look, today) { quick = it }
                HubView.UPCOMING -> UpcomingView(open, look, today) { quick = it }
            }
        }
    }
    quick?.let { e -> QuickChangeSheet(e) { quick = null } }
    if (newProject) ProjectEditSheet(null, onDismiss = { newProject = false }) { ui.open(Route.Project(it)) }
}

/** Planned for today or earlier, or due by today without a later plan. */
private fun isForToday(t: Task, today: LocalDate): Boolean {
    val planned = Dates.parse(t.plannedDate)
    return if (planned != null) planned <= today else Dates.parse(t.deadline)?.let { it <= today } == true
}

@Composable
private fun ViewChip(label: String, glyph: String, count: Int?, selected: Boolean, color: Color?, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val bg by animateColorAsState(if (selected) Tok.accent else color?.let { Tones.container(it) } ?: Tok.control, Motion.effect(), label = "bg")
    val ink by animateColorAsState(if (selected) Tok.onAccent else color?.let { Tones.onContainer(it) } ?: Tok.text, Motion.effect(), label = "ink")
    val r by animateDpAsState(if (selected) 22.dp else 12.dp, Motion.fastSpatial(), label = "r")
    val fill by animateFloatAsState(if (selected || color != null) 1f else 0f, Motion.effect(), label = "fill")
    Row(
        Modifier.height(44.dp).clip(RoundedCornerShape(r)).background(bg).clickable { haptics.tick(); onClick() }.semantics { this.selected = selected }.padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(glyph, size = 19.dp, tint = if (selected) ink else color ?: Tok.text2, fill = fill)
        Text(label, style = Ty.chip, color = ink, maxLines = 1, modifier = Modifier.padding(start = 7.dp))
        if (count != null && count > 0) Rolling(count, Ty.chip, ink.copy(alpha = 0.65f), Modifier.padding(start = 7.dp))
    }
}

// ------------------------------------------------------------------ sections

/** Corners of a segmented row that glide when its neighbours come and go. */
@Composable
fun segmentShape(i: Int, n: Int): Shape {
    val top by animateDpAsState(if (i == 0) 24.dp else 6.dp, Motion.spatial(), label = "top")
    val bottom by animateDpAsState(if (i == n - 1) 24.dp else 6.dp, Motion.spatial(), label = "bottom")
    return RoundedCornerShape(topStart = top.coerceAtLeast(0.dp), topEnd = top.coerceAtLeast(0.dp), bottomStart = bottom.coerceAtLeast(0.dp), bottomEnd = bottom.coerceAtLeast(0.dp))
}

/** A titled group of task rows. [offset] continues the staggered entrance of the groups above. */
fun LazyListScope.taskSection(
    key: String, title: String?, list: List<Entry<Task>>, look: TaskLookup, opened: Long, offset: Int = 0,
    showDate: Boolean = true, showProject: Boolean = true, titleColor: Color? = null, action: (@Composable () -> Unit)? = null, onQuick: (Entry<Task>) -> Unit,
) {
    if (list.isEmpty()) return
    if (title != null) item(key = "title/$key") {
        Row(Modifier.animateItem().rise(offset, opened).fillMaxWidth().padding(start = 26.dp, end = 16.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = Ty.section, color = titleColor ?: Tok.accent, modifier = Modifier.weight(1f))
            action?.invoke()
        }
    }
    itemsIndexed(list, key = { _, e -> e.id }) { i, e ->
        TaskLine(e, look, segmentShape(i, list.size), Modifier.animateItem().rise(offset + i + 1, opened).padding(horizontal = 16.dp).padding(bottom = 2.dp), showDate = showDate, showProject = showProject, onQuick = onQuick)
    }
}

fun LazyListScope.doneSection(list: List<Entry<Task>>, look: TaskLookup, open: Boolean, onToggle: () -> Unit, onQuick: (Entry<Task>) -> Unit) {
    if (list.isEmpty()) return
    item(key = "done") { DoneToggle(list.size, open, Modifier.animateItem().padding(start = 14.dp), onToggle) }
    if (open) itemsIndexed(list, key = { _, e -> "done/" + e.id }) { i, e ->
        TaskLine(e, look, segmentShape(i, list.size), Modifier.animateItem().padding(horizontal = 16.dp).padding(bottom = 2.dp), bg = Tok.card.copy(alpha = 0.5f), onQuick = onQuick)
    }
}

/** A small text action at the end of a section title. */
@Composable
fun SectionAction(label: String, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    Text(label, style = Ty.chip, color = Tok.onSecondaryContainer, modifier = Modifier.clip(CircleShape).background(Tok.secondaryContainer).clickable { haptics.tick(); onClick() }.padding(horizontal = 12.dp, vertical = 7.dp))
}

/** What was left behind must not bury today, so the rest of it waits behind a button. */
private const val LATE_SHOWN = 3

private val listPadding = PaddingValues(top = 16.dp, bottom = 170.dp)

// ------------------------------------------------------------------ views

@Composable
private fun TodayView(list: List<Entry<Task>>, open: List<Entry<Task>>, done: List<Entry<Task>>, look: TaskLookup, today: LocalDate, onQuick: (Entry<Task>) -> Unit) {
    val ui = LocalUi.current
    val opened = remember { System.currentTimeMillis() }
    var showDone by rememberSaveable { mutableStateOf(false) }
    var allLate by rememberSaveable { mutableStateOf(false) }
    val finished = remember(done, today) { today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli().let { from -> done.filter { (it.value.completedAt ?: 0) >= from && it.value.parentId == null } } }
    val late = list.filter { Dates.parse(it.value.plannedDate)?.let { d -> d < today } == true }
    val rest = list - late.toSet()
    val (timed, loose) = rest.partition { it.value.plannedTime != null }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding) {
        if (open.any { it.value.plannedTime == null }) item(key = "now") { WhatNowCard(Modifier.animateItem().rise(0, opened)) }
        if (list.isEmpty()) item(key = "empty") {
            if (finished.isEmpty()) EmptyState("wb_twilight", "Nic na dziś", "Dodaj coś plusem albo zajrzyj do Inboxu po pomysł.", Modifier.animateItem())
            else EmptyState("celebration", "Wszystko zrobione", "Reszta dnia jest twoja.", Modifier.animateItem())
        }
        taskSection("late", "Z poprzednich dni", if (allLate) late else late.take(LATE_SHOWN), look, opened, offset = 1, titleColor = Tok.text2, action = {
            SectionAction("Na dziś") {
                ui.launch { late.forEach { ui.repo.saveTask(it.id, it.value.copy(plannedDate = today.toString(), plannedTime = null)) } }
                ui.undoable("Przeniesione na dziś: ${late.size}") { late.forEach { ui.repo.saveTask(it.id, it.value) } }
            }
        }, onQuick = onQuick)
        if (late.size > LATE_SHOWN) item(key = "late/more") {
            MoreToggle(if (allLate) "Zwiń" else "Jeszcze ${late.size - LATE_SHOWN}", allLate, null, Modifier.animateItem().padding(start = 14.dp)) { allLate = !allLate }
        }
        taskSection("loose", "Bez godziny", loose, look, opened, offset = LATE_SHOWN + 1, showDate = false, onQuick = onQuick)
        taskSection("timed", "Na osi dnia", timed.sortedBy { it.value.plannedTime }, look, opened, offset = LATE_SHOWN + loose.size + 2, showDate = false, onQuick = onQuick)
        doneSection(finished, look, showDone, { showDone = !showDone }, onQuick)
    }
}

@Composable
private fun InboxView(list: List<Entry<Task>>, done: List<Entry<Task>>, look: TaskLookup, onQuick: (Entry<Task>) -> Unit) {
    val ui = LocalUi.current
    val prefs by ui.app.settings.ui.collectAsStateWithLifecycle()
    val opened = remember { System.currentTimeMillis() }
    var showDone by rememberSaveable { mutableStateOf(false) }
    val finished = done.filter { it.value.parentId == null && it.value.projectId == null && it.value.plannedDate == null }.take(20)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding) {
        if (list.isEmpty()) item(key = "empty") { EmptyState("inbox", "Pusto w Inboxie", "Wpadło ci coś do głowy? Plus, kilka słów, Enter. Resztę ustalisz później.", Modifier.animateItem()) }
        if (list.isNotEmpty() && prefs.swipeHint) item(key = "hint") {
            Row(Modifier.animateItem().padding(horizontal = 16.dp).padding(bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tok.secondaryContainer).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph("swipe", size = 24.dp, tint = Tok.onSecondaryContainer)
                Text("Przesuń w prawo, gdy zrobione. W lewo ustawisz dzień, priorytet, termin i projekt.", style = Ty.meta, color = Tok.onSecondaryContainer, modifier = Modifier.padding(start = 14.dp))
            }
        }
        taskSection("inbox", null, list, look, opened, onQuick = { ui.app.settings.update { p -> p.copy(swipeHint = false) }; onQuick(it) })
        doneSection(finished, look, showDone, { showDone = !showDone }, onQuick)
    }
}

@Composable
private fun ImportantView(list: List<Entry<Task>>, look: TaskLookup, today: LocalDate, onQuick: (Entry<Task>) -> Unit) {
    val opened = remember { System.currentTimeMillis() }
    val byRank = list.groupBy { TaskOrder.rank(it.value, today.toKotlinLocalDate()) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding) {
        if (list.isEmpty()) item(key = "empty") { EmptyState("flag", "Nic nie krzyczy", "Priorytet nadasz flagą przy dodawaniu albo wpisując p1, p2 lub p3.", Modifier.animateItem()) }
        var offset = 0
        listOf(1 to "Najpierw", 2 to "Zaraz potem", 3 to "Gdy będzie chwila").forEach { (r, title) ->
            val group = byRank[r].orEmpty()
            taskSection("p$r", title, group, look, opened, offset = offset, titleColor = priorityColor(r), onQuick = onQuick)
            offset += group.size + 1
        }
    }
}

@Composable
private fun UpcomingView(open: List<Entry<Task>>, look: TaskLookup, today: LocalDate, onQuick: (Entry<Task>) -> Unit) {
    val ui = LocalUi.current
    val prefs by ui.repo.prefs.collectAsStateWithLifecycle()
    val feed by ui.app.settings.feed.collectAsStateWithLifecycle()
    val opened = remember { System.currentTimeMillis() }
    val planned = open.filter { Dates.parse(it.value.plannedDate)?.let { d -> d > today } == true }.groupBy { Dates.parse(it.value.plannedDate)!! }
    val due = open.filter { e -> Dates.parse(e.value.deadline)?.let { d -> d > today && e.value.plannedDate != e.value.deadline } == true }.groupBy { Dates.parse(it.value.deadline)!! }
    val exams = feed?.exams.orEmpty().takeIf { prefs.school }.orEmpty().filter { Dates.parse(it.date)?.let { d -> d >= today } == true }.groupBy { LocalDate.parse(it.date) }
    val days = (planned.keys + due.keys + exams.keys).toSortedSet().toList()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding) {
        if (days.isEmpty()) item(key = "empty") { EmptyState("event", "Czysty horyzont", "Tu zobaczysz plany i terminy z najbliższych dni.", Modifier.animateItem()) }
        var offset = 0
        days.forEach { d ->
            val tests = exams[d].orEmpty()
            val plans = planned[d].orEmpty().sortedBy { it.value.plannedTime ?: "" }
            val ends = due[d].orEmpty()
            val n = tests.size + plans.size + ends.size
            val at = offset
            item(key = "day/$d") {
                Row(Modifier.animateItem().rise(at, opened).fillMaxWidth().padding(start = 26.dp, end = 26.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
                    Text(if (d <= today.plusDays(1)) Dates.short(d, today).replaceFirstChar { it.uppercase() } else Dates.weekday(d).replaceFirstChar { it.uppercase() }, style = Ty.navTitle, color = Tok.text)
                    Text(Dates.dayMonth(d), style = Ty.meta, color = Tok.text3, modifier = Modifier.weight(1f).padding(start = 8.dp, bottom = 3.dp))
                    feed?.takeIf { prefs.school }?.day(d.toKotlinLocalDate())?.let { School.block(it) }?.let { (_, t) ->
                        Text("szkoła ${t.plannedTime}–${Dates.hhmm(Dates.minutesOf(t.plannedTime!!) + t.durationMin!!)}", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(bottom = 3.dp))
                    }
                }
            }
            itemsIndexed(tests, key = { i, _ -> "exam/$d/$i" }) { i, x ->
                ExamRow(x, open, segmentShape(i, n), Modifier.animateItem().rise(at + i + 1, opened).padding(horizontal = 16.dp).padding(bottom = 2.dp))
            }
            itemsIndexed(plans, key = { _, e -> e.id }) { i, e ->
                TaskLine(e, look, segmentShape(tests.size + i, n), Modifier.animateItem().rise(at + tests.size + i + 1, opened).padding(horizontal = 16.dp).padding(bottom = 2.dp), showDate = false, onQuick = onQuick)
            }
            itemsIndexed(ends, key = { _, e -> "due/" + e.id }) { i, e ->
                TaskLine(e, look, segmentShape(tests.size + plans.size + i, n), Modifier.animateItem().rise(at + tests.size + plans.size + i + 1, opened).padding(horizontal = 16.dp).padding(bottom = 2.dp), onQuick = onQuick)
            }
            offset += n + 1
        }
    }
}
