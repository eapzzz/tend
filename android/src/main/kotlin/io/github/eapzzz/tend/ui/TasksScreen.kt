package io.github.eapzzz.tend.ui

import kotlinx.datetime.toKotlinTimeZone
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch
import tend.core.Pl
import tend.core.Rhythms
import tend.core.Task
import tend.core.coverage

enum class TaskView(val label: String) { PLAN("Plan"), INBOX("Inbox"), PROJECTS("Projekty") }

/** What the tasks tab is showing; hoisted so capture knows which day you are looking at. */
class TasksState {
    var view by mutableStateOf(TaskView.PLAN)
    var day by mutableStateOf(Dates.today())
}

@Composable
fun TasksScreen(state: TasksState) {
    val ui = LocalUi.current
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val look = remember(tasks, done, projects) { TaskLookup(tasks, done, projects) }
    var open by remember { mutableStateOf<String?>(null) }
    var reschedule by remember { mutableStateOf<Entry<Task>?>(null) }
    val busy = remember(tasks) { tasks.mapNotNull { Dates.parse(it.value.plannedDate) }.groupingBy { it }.eachCount() }

    Column(Modifier.fillMaxSize()) {
        AnimatedContent(
            state.view,
            transitionSpec = { fadeIn(tween(180, delayMillis = 40)) togetherWith fadeOut(tween(80)) },
            label = "view",
        ) { v ->
            when (v) {
                TaskView.PLAN -> PlanView(state, tasks, done, look, busy, onOpen = { open = it }, onReschedule = { reschedule = it })
                TaskView.INBOX -> InboxView(state, tasks, look, onOpen = { open = it }, onReschedule = { reschedule = it })
                TaskView.PROJECTS -> ProjectsView(state, tasks, done, look)
            }
        }
    }

    open?.let { id ->
        val entry = look.byId[id]
        if (entry == null) open = null else TaskSheet(entry, look, busy) { open = null }
    }
    reschedule?.let { e ->
        DateSheet("Przełóż: ${e.value.title}", Dates.parse(e.value.plannedDate), busy, onDismiss = { reschedule = null }) { d ->
            ui.launch { ui.repo.saveTask(e.id, e.value.copy(plannedDate = d?.toString(), plannedTime = if (d == null) null else e.value.plannedTime)) }
            ui.toast(d?.let { "Przełożone na ${Dates.short(it)}" } ?: "Przeniesione do Inboxu")
        }
    }
}

/** Plan / Inbox / Projekty switch with a sliding marigold pill. */
@Composable
fun Segments(state: TasksState, inboxCount: Int) {
    val haptics = rememberHaptics()
    BoxWithConstraints(
        Modifier.padding(horizontal = 18.dp, vertical = 6.dp).fillMaxWidth().height(44.dp).clip(CircleShape).background(Ink.surface1).padding(4.dp),
    ) {
        val w = maxWidth / TaskView.entries.size
        val x by animateDpAsState(w * state.view.ordinal, spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow), label = "seg")
        Box(Modifier.offset(x = x).width(w).fillMaxHeight().clip(CircleShape).background(Ink.surface3))
        Row(Modifier.fillMaxSize()) {
            TaskView.entries.forEach { v ->
                Row(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { if (state.view != v) haptics.tick(); state.view = v },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(v.label, style = MaterialTheme.typography.labelLarge, color = if (state.view == v) Ink.text else Ink.muted)
                    if (v == TaskView.INBOX && inboxCount > 0) {
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.clip(CircleShape).background(Ink.marigold).padding(horizontal = 6.dp, vertical = 1.dp)) {
                            Text("$inboxCount", style = MaterialTheme.typography.labelSmall, color = Ink.onMarigold)
                        }
                    }
                }
            }
        }
    }
}

private fun inboxOf(tasks: List<Entry<Task>>) = tasks.filter { it.value.parentId == null && it.value.projectId == null && it.value.plannedDate == null }

@Composable
private fun HeaderActions() {
    val ui = LocalUi.current
    RoundIcon(Icons.Rounded.Insights, "Podsumowanie") { ui.open(Route.Stats) }
    RoundIcon(Icons.Rounded.Settings, "Ustawienia") { ui.open(Route.Settings) }
}

// ------------------------------------------------------------------ plan

@Composable
private fun PlanView(
    state: TasksState,
    tasks: List<Entry<Task>>,
    done: List<Entry<Task>>,
    look: TaskLookup,
    busy: Map<LocalDate, Int>,
    onOpen: (String) -> Unit,
    onReschedule: (Entry<Task>) -> Unit,
) {
    val ui = LocalUi.current
    val prefs by ui.app.settings.ui.collectAsStateWithLifecycle()
    val today = Dates.today()
    val day = state.day
    val isToday = day == today
    var showOverdue by rememberSaveable { mutableStateOf(false) }
    var showDone by rememberSaveable { mutableStateOf(false) }

    val dayTasks = tasks.filter { Dates.parse(it.value.plannedDate) == day }.sortedWith(taskOrder)
    val timed = dayTasks.filter { it.value.plannedTime != null }
    val anytime = dayTasks.filter { it.value.plannedTime == null }
    val overdue = if (isToday) tasks.filter { Dates.parse(it.value.plannedDate)?.isBefore(today) == true }.sortedWith(taskOrder) else emptyList()
    val zone = ZoneId.systemDefault()
    val doneOnDay = done.filter { e -> e.value.completedAt?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } == day && e.value.parentId == null }
    val timedDone = doneOnDay.filter { Dates.parse(it.value.plannedDate) == day && it.value.plannedTime != null }

    val title = when (day) {
        today -> "Dziś"
        today.plusDays(1) -> "Jutro"
        today.minusDays(1) -> "Wczoraj"
        else -> Dates.weekday(day).replaceFirstChar { it.uppercase() }
    }
    val summary = buildString {
        append(if (day == today || day == today.plusDays(1) || day == today.minusDays(1)) Dates.long(day) else Dates.dayMonth(day))
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            TabHeader(title, summary) { HeaderActions() }
            Segments(state, inboxOf(tasks).size)
            WeekStrip(day, busy) { state.day = it }
            DaySummary(dayTasks.size, timed.size, doneOnDay.size, timed.firstOrNull()?.value?.plannedTime)
        }

        if (overdue.isNotEmpty()) {
            item(key = "overdue") {
                OverdueCard(overdue.size, showOverdue, Modifier.animateItem(), onToggle = { showOverdue = !showOverdue }) {
                    ui.launch { overdue.forEach { ui.repo.saveTask(it.id, it.value.copy(plannedDate = today.toString())) } }
                    ui.toast("Przeniesione na dziś: ${overdue.size}")
                }
            }
            if (showOverdue) items(overdue, key = { "o-" + it.id }) { e ->
                TaskRow(e, look, Modifier.animateItem(), onReschedule = onReschedule) { onOpen(e.id) }
            }
        }

        if (isToday) item(key = "radar") { Radar(tasks, look, prefs.rhythmsOnToday, prefs.wishesOnToday, onOpen) }

        if (timed.isNotEmpty() || timedDone.isNotEmpty()) {
            item(key = "tl-title") { SectionTitle("Plan dnia", Modifier.padding(horizontal = 22.dp).animateItem()) }
            timeline(timed + timedDone.filter { prefs.showDoneInPlan }, look, isToday, onOpen)
        }

        if (anytime.isNotEmpty()) {
            item(key = "any-title") { SectionTitle(if (timed.isEmpty()) "Do zrobienia" else "Kiedykolwiek dziś".takeIf { isToday } ?: "Bez godziny", Modifier.padding(horizontal = 22.dp).animateItem()) }
            items(anytime, key = { it.id }) { e -> TaskRow(e, look, Modifier.animateItem(), showDate = false, onReschedule = onReschedule) { onOpen(e.id) } }
        }

        if (dayTasks.isEmpty() && overdue.isEmpty()) item(key = "empty") {
            val inbox = inboxOf(tasks).size
            if (doneOnDay.isNotEmpty() && prefs.celebrate) DayDoneCard(doneOnDay.size, Modifier.animateItem())
            else EmptyState(
                if (isToday) "🌤️" else if (day.isBefore(today)) "🗓️" else "🌱",
                if (isToday) "Pusty dzień" else if (day.isBefore(today)) "Nic tu nie zostało" else "Nic zaplanowanego",
                when {
                    inbox > 0 -> "W Inboxie czeka $inbox ${Pl.plural(inbox.toLong(), "rzecz", "rzeczy", "rzeczy")}. Weź coś na ${if (isToday) "dziś" else "ten dzień"} albo dodaj przyciskiem +."
                    else -> "Dodaj coś przyciskiem +. Wszystko, co zapiszesz teraz, trafi na ${if (isToday) "dziś" else Dates.short(day)}."
                },
                Modifier.animateItem(),
            ) { if (inbox > 0) Pill("Otwórz Inbox", emoji = "📥") { state.view = TaskView.INBOX } }
        } else if (dayTasks.isEmpty() && doneOnDay.isNotEmpty() && prefs.celebrate) item(key = "daydone") { DayDoneCard(doneOnDay.size, Modifier.animateItem()) }

        val doneUntimed = doneOnDay.filter { it.value.plannedTime == null || Dates.parse(it.value.plannedDate) != day }
        if (doneUntimed.isNotEmpty() && prefs.showDoneInPlan) {
            item(key = "done-toggle") {
                Row(
                    Modifier.animateItem().padding(horizontal = 14.dp, vertical = 8.dp).clip(CircleShape).clickable { showDone = !showDone }.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Zrobione ${if (isToday) "dziś" else "tego dnia"} · ${doneUntimed.size}", style = MaterialTheme.typography.labelLarge, color = Ink.muted)
                    Icon(if (showDone) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = Ink.muted)
                }
            }
            if (showDone) items(doneUntimed, key = { "d-" + it.id }) { e -> TaskRow(e, look, Modifier.animateItem(), showDate = false) { onOpen(e.id) } }
        }
        bottomClearance()
    }
}

private fun LazyListScope.timeline(list: List<Entry<Task>>, look: TaskLookup, isToday: Boolean, onOpen: (String) -> Unit) {
    val sorted = list.sortedBy { it.value.plannedTime }
    val now = LocalTime.now().let { it.hour * 60 + it.minute }
    var nowShown = !isToday
    sorted.forEachIndexed { i, e ->
        val start = Dates.minutesOf(e.value.plannedTime!!)
        if (!nowShown && start > now) {
            nowShown = true
            item(key = "now") { Box(Modifier.animateItem()) { NowLine(Dates.hhmm(now)) } }
        }
        item(key = "t-" + e.id) {
            Box(Modifier.animateItem()) { TimelineItem(e, look, past = isToday && start + (e.value.durationMin ?: 30) < now) { onOpen(e.id) } }
        }
        val next = sorted.getOrNull(i + 1)
        if (next != null) {
            val end = start + (e.value.durationMin ?: 30)
            val gap = Dates.minutesOf(next.value.plannedTime!!) - end
            if (gap >= 90) item(key = "gap-" + e.id) { Box(Modifier.animateItem()) { GapNote(gap) } }
        }
    }
    if (!nowShown) item(key = "now") { Box(Modifier.animateItem()) { NowLine(Dates.hhmm(now)) } }
}

/** Seven days you can swipe through; dots show how full each day already is. */
@Composable
private fun WeekStrip(selected: LocalDate, busy: Map<LocalDate, Int>, onPick: (LocalDate) -> Unit) {
    val haptics = rememberHaptics()
    val today = Dates.today()
    val thisMonday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val pager = rememberPagerState(initialPage = 500 + (ChronoUnit.WEEKS.between(thisMonday, selected.minusDays((selected.dayOfWeek.value - 1).toLong()))).toInt()) { 1000 }
    val scope = rememberCoroutineScope()
    LaunchedEffect(selected) {
        val target = 500 + ChronoUnit.WEEKS.between(thisMonday, selected.minusDays((selected.dayOfWeek.value - 1).toLong())).toInt()
        if (pager.currentPage != target) pager.animateScrollToPage(target)
    }
    HorizontalPager(pager, Modifier.padding(top = 8.dp), contentPadding = PaddingValues(horizontal = 14.dp)) { page ->
        val monday = thisMonday.plusWeeks((page - 500).toLong())
        Row(Modifier.fillMaxWidth()) {
            for (i in 0 until 7) {
                val d = monday.plusDays(i.toLong())
                val on = d == selected
                val n = busy[d] ?: 0
                Column(
                    Modifier.weight(1f).padding(horizontal = 3.dp).clip(RoundedCornerShape(18.dp))
                        .background(if (on) Ink.marigold else Color.Transparent)
                        .clickable { if (!on) haptics.tick(); onPick(d) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(Dates.weekdayShort(d), style = MaterialTheme.typography.labelSmall, color = if (on) Ink.onMarigold else if (d == today) Ink.marigold else Ink.faint)
                    Text(
                        "${d.dayOfMonth}",
                        style = MaterialTheme.typography.headlineSmall,
                        color = when { on -> Ink.onMarigold; d.isBefore(today) -> Ink.faint; else -> Ink.text },
                    )
                    Row(Modifier.height(6.dp).padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        repeat(minOf(n, 3)) { Box(Modifier.size(4.dp).clip(CircleShape).background(if (on) Ink.onMarigold else Ink.muted)) }
                    }
                }
            }
        }
    }
    if (selected != today) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.Center) {
            Pill("Wróć do dziś", emoji = "☀️") { haptics.tick(); onPick(today); scope.launch { pager.animateScrollToPage(500) } }
        }
    }
}

@Composable
private fun DaySummary(open: Int, timed: Int, doneCount: Int, first: String?) {
    val total = open + doneCount
    if (total == 0) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        ProgressRing(doneCount.toFloat() / total, Ink.marigold, Modifier.size(38.dp), stroke = 4.dp) {
            Text("$doneCount", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                if (open == 0) "Wszystko zrobione" else "$doneCount z $total zrobione",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                listOfNotNull(
                    if (open > 0) "zostało $open" else null,
                    if (timed > 0) "$timed o konkretnej godzinie" else null,
                    first?.let { "pierwsze o $it" },
                ).joinToString(", "),
                style = MaterialTheme.typography.bodySmall, color = Ink.muted,
            )
        }
    }
}

@Composable
private fun OverdueCard(count: Int, expanded: Boolean, modifier: Modifier, onToggle: () -> Unit, onMoveAll: () -> Unit) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clip(MaterialTheme.shapes.large).background(Ink.surface1)
            .clickable(onClick = onToggle).padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("🕰️", fontSize = 20.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Z poprzednich dni: $count", style = MaterialTheme.typography.titleSmall)
            Text(if (expanded) "Dotknij, by zwinąć" else "Dotknij, by zobaczyć", style = MaterialTheme.typography.bodySmall, color = Ink.muted)
        }
        Pill("Na dziś", hue = Hue.of("marigold"), onClick = onMoveAll)
    }
}

/** Things worth a glance today that are not tasks for today: near deadlines, overdue rhythms, wishes you can afford. */
@Composable
private fun Radar(tasks: List<Entry<Task>>, look: TaskLookup, showRhythms: Boolean, showWishes: Boolean, onOpen: (String) -> Unit) {
    val ui = LocalUi.current
    val today = Dates.today()
    val rhythms by ui.repo.rhythms.collectAsStateWithLifecycle()
    val events by ui.repo.events.collectAsStateWithLifecycle()
    val wishes by ui.repo.wishes.collectAsStateWithLifecycle()
    val balance by ui.app.sync.balance.collectAsStateWithLifecycle()
    data class Card(val key: String, val emoji: String, val hue: Hue, val title: String, val line: String, val action: () -> Unit)

    val cards = buildList {
        tasks.filter { t ->
            val d = Dates.parse(t.value.deadline) ?: return@filter false
            val planned = Dates.parse(t.value.plannedDate)
            !d.isAfter(today.plusDays(7)) && (planned == null || planned.isAfter(today))
        }.sortedBy { it.value.deadline }.forEach { t ->
            val d = Dates.parse(t.value.deadline)!!
            val days = ChronoUnit.DAYS.between(today, d)
            add(Card("dl-${t.id}", look.emoji(t.value) ?: "🚩", if (days <= 1) Hue.of("coral") else Hue.of("peach"), t.value.title,
                when { days < 0 -> "termin minął ${Pl.ago(-days)}"; days == 0L -> "termin dziś"; days == 1L -> "termin jutro"; else -> "termin za ${Pl.days(days)}" }) { onOpen(t.id) })
        }
        if (showRhythms) {
            val byRhythm = events.groupBy { it.value.rhythmId }
            rhythms.filter { !it.value.archived }.forEach { r ->
                val s = Rhythms.summarize(byRhythm[r.id].orEmpty().map { it.value.at })
                val last = s.last ?: return@forEach
                val since = Rhythms.daysSince(last, System.currentTimeMillis(), ZoneId.systemDefault().toKotlinTimeZone())
                val limit = r.value.reminderDays ?: s.typicalDays?.last ?: return@forEach
                if (since > limit) add(Card("r-${r.id}", r.value.emoji ?: "🔁", r.value.hue?.let(Hue::of) ?: Hue.auto(r.id), r.value.name,
                    "${Pl.ago(since)}, " + (s.typicalDays?.let { Pl.typical(it) } ?: "radar po ${Pl.days(limit.toLong())}")) { ui.open(Route.Rhythm(r.id)) })
            }
        }
        if (showWishes) {
            val b = balance?.balanceMinor
            wishes.filter { coverage(it.value.priceMinor, b)?.affordable == true && (balance?.currency == null || balance?.currency == it.value.currency) }.forEach { w ->
                add(Card("w-${w.id}", w.value.emoji ?: "🛍️", w.value.hue?.let(Hue::of) ?: Hue.of("mint"), w.value.title, "stać cię już teraz") { ui.selectTab(Tab.WISH) })
            }
        }
    }
    if (cards.isEmpty()) return
    SectionTitle("Na radarze", Modifier.padding(horizontal = 22.dp))
    LazyRow(contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(cards, key = { it.key }) { c ->
            Column(
                Modifier.width(168.dp).clip(MaterialTheme.shapes.large)
                    .background(Brush.verticalGradient(listOf(c.hue.color.copy(alpha = 0.16f), Ink.surface1)))
                    .pressable(onClick = c.action).padding(14.dp),
            ) {
                EmojiTile(c.emoji, c.hue, 36.dp)
                Spacer(Modifier.height(10.dp))
                Text(c.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(c.line, style = MaterialTheme.typography.bodySmall, color = c.hue.color, maxLines = 2)
            }
        }
    }
}

@Composable
private fun DayDoneCard(count: Int, modifier: Modifier) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp).clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.verticalGradient(listOf(Ink.marigold.copy(alpha = 0.22f), Ink.surface1))).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🌿", fontSize = 44.sp)
        Spacer(Modifier.height(8.dp))
        Text("Dzień ogarnięty", style = MaterialTheme.typography.headlineMedium)
        Text("$count ${Pl.plural(count.toLong(), "rzecz zrobiona", "rzeczy zrobione", "rzeczy zrobionych")}. Reszta może poczekać.", style = MaterialTheme.typography.bodyMedium, color = Ink.muted, textAlign = TextAlign.Center)
    }
}

// ------------------------------------------------------------------ inbox

@Composable
private fun InboxView(state: TasksState, tasks: List<Entry<Task>>, look: TaskLookup, onOpen: (String) -> Unit, onReschedule: (Entry<Task>) -> Unit) {
    val ui = LocalUi.current
    val inbox = inboxOf(tasks).sortedByDescending { it.value.createdAt }
    val today = Dates.today()
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            TabHeader("Inbox", if (inbox.isEmpty()) "Wszystko ma swoje miejsce" else "${inbox.size} ${Pl.plural(inbox.size.toLong(), "rzecz", "rzeczy", "rzeczy")} do rozplanowania") { HeaderActions() }
            Segments(state, inbox.size)
            if (inbox.isNotEmpty()) Text(
                "Przesuń w prawo, gdy zrobione. W lewo, by wybrać dzień.",
                style = MaterialTheme.typography.bodySmall, color = Ink.faint, modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
            )
        }
        items(inbox, key = { it.id }) { e ->
            Column(Modifier.animateItem()) {
                TaskRow(e, look, onReschedule = onReschedule) { onOpen(e.id) }
                Row(Modifier.padding(start = 54.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("Dziś", emoji = "☀️") { ui.launch { ui.repo.saveTask(e.id, e.value.copy(plannedDate = today.toString())) } }
                    Pill("Jutro", emoji = "🌅") { ui.launch { ui.repo.saveTask(e.id, e.value.copy(plannedDate = today.plusDays(1).toString())) } }
                    Pill("Kiedy…", emoji = "📅") { onReschedule(e) }
                }
            }
        }
        if (inbox.isEmpty()) item(key = "empty") {
            EmptyState("📭", "Inbox pusty", "Wszystko, co zapiszesz bez daty i projektu, czeka tutaj, aż zdecydujesz, co z tym zrobić.", Modifier.animateItem())
        }
        bottomClearance()
    }
}

// ------------------------------------------------------------------ projects

@Composable
private fun ProjectsView(state: TasksState, tasks: List<Entry<Task>>, done: List<Entry<Task>>, look: TaskLookup) {
    val ui = LocalUi.current
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    val active = projects.filter { !it.value.archived }.sortedBy { it.value.order }
    val openBy = tasks.filter { it.value.parentId == null }.groupBy { it.value.projectId }
    val doneBy = done.filter { it.value.parentId == null }.groupBy { it.value.projectId }
    val today = Dates.today()
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "header") {
            TabHeader("Projekty", if (active.isEmpty()) "Grupuj zadania po obszarach życia" else "${active.size} ${Pl.plural(active.size.toLong(), "obszar", "obszary", "obszarów")}") { HeaderActions() }
            Segments(state, inboxOf(tasks).size)
            Spacer(Modifier.height(8.dp))
        }
        items(active.chunked(2), key = { row -> row.joinToString { it.id } }) { row ->
            Row(Modifier.animateItem().padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { p ->
                    val open = openBy[p.id].orEmpty()
                    val finished = doneBy[p.id].orEmpty().size
                    ProjectCard(p, open.size, open.count { Dates.parse(it.value.plannedDate)?.let { d -> !d.isAfter(today) } == true }, finished, Modifier.weight(1f)) { ui.open(Route.Project(p.id)) }
                }
                if (row.size == 1) NewProjectCard(Modifier.weight(1f)) { creating = true }
            }
        }
        if (active.size % 2 == 0) item(key = "new") {
            Row(Modifier.animateItem().padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NewProjectCard(Modifier.weight(1f)) { creating = true }
                Spacer(Modifier.weight(1f))
            }
        }
        if (active.isEmpty()) item(key = "hint") {
            Text(
                "Np. 🏠 Dom, 💼 Praca, 🎓 Studia. Zadanie trafi do projektu, gdy wpiszesz #nazwa przy dodawaniu.",
                style = MaterialTheme.typography.bodyMedium, color = Ink.muted, modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
            )
        }
        bottomClearance()
    }
    if (creating) ProjectEditSheet(null, onDismiss = { creating = false }) { id -> ui.open(Route.Project(id)) }
}

@Composable
private fun ProjectCard(p: Entry<tend.core.Project>, open: Int, due: Int, finished: Int, modifier: Modifier, onClick: () -> Unit) {
    val hue = hueOf(p)
    Column(
        modifier.aspectRatio(1.05f).clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(hue.color.copy(alpha = 0.20f), Ink.surface1)))
            .pressable(onClick = onClick).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            EmojiTile(p.value.emoji, hue, 44.dp)
            Spacer(Modifier.weight(1f))
            val total = open + finished
            if (total > 0) ProgressRing(finished.toFloat() / total, hue.color, Modifier.size(30.dp), stroke = 3.5.dp)
        }
        Spacer(Modifier.weight(1f))
        Text(p.value.name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            when {
                open == 0 && finished > 0 -> "wszystko zrobione"
                open == 0 -> "pusto"
                due > 0 -> "$open otwarte, $due na dziś"
                else -> "$open ${Pl.plural(open.toLong(), "otwarte", "otwarte", "otwartych")}"
            },
            style = MaterialTheme.typography.bodySmall, color = if (due > 0) hue.color else Ink.muted,
        )
    }
}

@Composable
private fun NewProjectCard(modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.aspectRatio(1.05f).clip(MaterialTheme.shapes.large).border(1.5.dp, Ink.line, MaterialTheme.shapes.large).pressable(onClick = onClick).padding(16.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.Add, null, tint = Ink.muted, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(6.dp))
        Text("Nowy projekt", style = MaterialTheme.typography.titleSmall, color = Ink.muted)
    }
}
