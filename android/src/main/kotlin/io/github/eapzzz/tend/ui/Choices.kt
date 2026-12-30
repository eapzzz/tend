package io.github.eapzzz.tend.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.LocalDate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tend.core.Replan
import tend.core.Task

// One-tap choices for a task's properties, shared by quick add, the quick changes and the editor.

/** A choice that rounds out and fills when picked. */
@Composable
fun Choice(label: String, selected: Boolean, glyph: String? = null, color: Color? = null, idle: Color = Tok.control, lead: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val bg by animateColorAsState(if (selected) color ?: Tok.accent else idle, Motion.effect(), label = "bg")
    val ink by animateColorAsState(if (selected) color?.onTone ?: Tok.onAccent else Tok.text, Motion.effect(), label = "ink")
    val r by animateDpAsState(if (selected) 22.dp else 12.dp, Motion.fastSpatial(), label = "r")
    Row(
        Modifier.height(44.dp).clip(RoundedCornerShape(r)).background(bg).clickable { haptics.tick(); onClick() }.semantics { this.selected = selected }.padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) { Glyph(glyph, size = 18.dp, tint = if (selected) ink else color ?: Tok.text2); Spacer(Modifier.width(7.dp)) }
        if (lead != null) { lead(); Spacer(Modifier.width(7.dp)) }
        Text(label, style = Ty.chip, color = ink, maxLines = 1, softWrap = false)
    }
}

private val rowGap = Arrangement.spacedBy(6.dp)

/**
 * The next week as single taps, then the calendar. A date further away shows as its own choice.
 * [none] is the label for "no date"; null hides it.
 */
@Composable
fun DayChoices(selected: LocalDate?, none: String?, pad: Dp, color: Color? = null, onCalendar: () -> Unit, onPick: (LocalDate?) -> Unit) {
    val today = Dates.today()
    val week = (0L..7L).map { today.plusDays(it) }
    LazyRow(horizontalArrangement = rowGap, contentPadding = PaddingValues(horizontal = pad)) {
        if (selected != null && selected !in week) item { Choice(Dates.short(selected, today), true, color = color) { onPick(selected) } }
        items(week) { d ->
            Choice(if (d == today) "Dziś" else if (d == today.plusDays(1)) "Jutro" else Dates.dayShort(d).replaceFirstChar { it.uppercase() }, d == selected, color = color.takeIf { d == selected }) { onPick(d) }
        }
        item { Choice("Kalendarz", false, "calendar_month") { onCalendar() } }
        if (none != null) item { Choice(none, selected == null) { onPick(null) } }
    }
}

/** Four connected segments: P1, P2, P3 and none, each in its own colour. */
@Composable
fun PriorityChoices(selected: Int, modifier: Modifier = Modifier, idle: Color = Tok.control, onPick: (Int) -> Unit) {
    val haptics = rememberHaptics()
    Row(modifier.fillMaxWidth().height(52.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        (1..4).forEach { p ->
            val on = p == selected
            val c = if (p < 4) priorityColor(p) else Tok.secondaryContainer
            val onC = if (p < 4) c.onTone else Tok.onSecondaryContainer
            val bg by animateColorAsState(if (on) c else idle, Motion.effect(), label = "bg")
            val ink by animateColorAsState(if (on) onC else Tok.text, Motion.effect(), label = "ink")
            val r by animateDpAsState(if (on) 26.dp else 8.dp, Motion.fastSpatial(), label = "r")
            Row(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(
                    topStart = if (p == 1) 26.dp else r, bottomStart = if (p == 1) 26.dp else r, topEnd = if (p == 4) 26.dp else r, bottomEnd = if (p == 4) 26.dp else r,
                )).background(bg).clickable { haptics.tick(); onPick(p) }.semantics { this.selected = on },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph("flag", size = 20.dp, tint = if (on) onC else if (p < 4) c else Tok.text3, fill = if (p < 4) 1f else 0f)
                Text(if (p < 4) "P$p" else "Brak", style = Ty.chip, color = ink, modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

/** Half hours from the wake-up (or now) on, the first free one ahead of them; typing "17:20" sets anything finer or earlier. */
@Composable
fun HourChoices(selected: String?, day: LocalDate?, minutes: Int, pad: Dp, onPick: (String?) -> Unit) {
    val ui = LocalUi.current
    val on = day ?: Dates.today()
    val hours = (ui.firstStart(on, 30) until 24 * 60 step 30).map(Dates::hhmm)
    val free = remember(on, minutes) { freeSlot(ui, on, minutes)?.let(Dates::hhmm) }
    LazyRow(horizontalArrangement = rowGap, contentPadding = PaddingValues(horizontal = pad)) {
        item { Choice("Bez godziny", selected == null) { onPick(null) } }
        if (selected != null && selected !in hours && selected != free) item { Choice(selected, true) { } }
        if (free != null) item { Choice("Wolne od $free", free == selected, "event_available") { onPick(free) } }
        items(hours) { h -> Choice(h, h == selected) { onPick(h) } }
    }
}

/** Lengths one tap away; 0 is a moment, a point in time with no length. */
val lengths = listOf(0, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240)

@Composable
fun LengthChoices(selected: Int?, pad: Dp, onPick: (Int?) -> Unit) {
    LazyRow(horizontalArrangement = rowGap, contentPadding = PaddingValues(horizontal = pad)) {
        items(lengths.drop(1)) { m -> Choice(durationLabel(m), m == selected, "timelapse") { onPick(if (m == selected) null else m) } }
    }
}

@Composable
fun ProjectChoices(selected: String?, pad: Dp, onNew: () -> Unit, onPick: (String?) -> Unit) {
    val projects by LocalUi.current.repo.projects.collectAsStateWithLifecycle()
    LazyRow(horizontalArrangement = rowGap, contentPadding = PaddingValues(horizontal = pad)) {
        item { Choice("Bez projektu", selected == null) { onPick(null) } }
        items(projects.filter { !it.value.archived }.sortedBy { it.value.order }, key = { it.id }) { p ->
            Choice(listOfNotNull(p.value.emoji, p.value.name).joinToString(" "), p.id == selected, if (p.value.emoji == null) "folder" else null, hueOf(p).color) { onPick(p.id) }
        }
        item { Choice("Nowy", false, "add") { onNew() } }
    }
}

/** First free start on [day] for [minutes], between now (or the wake-up) and bedtime, not counting the task [except]; null when it is full. */
fun freeSlot(ui: Ui, day: LocalDate, minutes: Int, except: String? = null): Int? {
    val (wake, bed) = ui.dayEdges(day)
    val from = if (day == Dates.today()) ui.firstStart(day, 5) else wake
    val busy = ui.timed(day).filter { it.id != except }.map { Dates.minutesOf(it.value.plannedTime!!) to (it.value.durationMin ?: 0) }
    return Replan.place(listOf(Triple("x", 0, minutes)), busy, from).single().second?.takeIf { it + minutes <= bed }
}

/** Puts a task into the first free slot of its day (or today) and says when that is. */
fun Ui.fitIn(e: Entry<Task>) {
    val today = Dates.today()
    val day = Dates.parse(e.value.plannedDate)?.takeIf { it >= today } ?: today
    val len = e.value.durationMin?.takeIf { it > 0 } ?: 30
    val at = freeSlot(this, day, len) ?: return toast(if (day == today) "Dziś nie ma już ${durationLabel(len)} wolnego" else "Ten dzień jest pełny")
    edit(e, e.value.copy(plannedDate = day.toString(), plannedTime = Dates.hhmm(at), durationMin = len))
    undoable("${Dates.short(day).replaceFirstChar { it.uppercase() }} o ${Dates.hhmm(at)}: ${e.value.title}") { repo.saveEdit(e.id, e.value, e.value) }
}

/** The quick changes behind a swipe or a long press: everything Todoist-like in one place, saved at once. */
@Composable
fun QuickChangeSheet(e: Entry<Task>, onDismiss: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    var t by remember { mutableStateOf(e.value) }
    var picking by remember { mutableStateOf<String?>(null) }
    fun set(next: Task) { val was = t; t = next; ui.launch { ui.repo.saveEdit(e.id, was, next) } }
    val pad = 20.dp
    FloatingSheet(onDismiss, edge = true) {
        val close = LocalSheetClose.current
        Row(Modifier.padding(horizontal = pad), verticalAlignment = Alignment.CenterVertically) {
            Text(t.title, style = Ty.navTitle, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 12.dp))
            RoundButton("edit_note", label = "Otwórz zadanie") { onDismiss(); ui.openTask(e.copy(value = t)) }
        }
        Column(Modifier.padding(horizontal = pad - 8.dp)) { SectionLabel("Kiedy") }
        DayChoices(Dates.parse(t.plannedDate), "Bez dnia".takeIf { t.seriesId == null }, pad, onCalendar = { picking = "day" }) { d ->
            set(t.copy(plannedDate = d?.toString(), plannedTime = if (d == null) null else t.plannedTime))
        }
        Column(Modifier.padding(horizontal = pad - 8.dp)) { SectionLabel("Priorytet") }
        PriorityChoices(t.priority, Modifier.padding(horizontal = pad)) { set(t.copy(priority = it)) }
        Column(Modifier.padding(horizontal = pad - 8.dp)) { SectionLabel("Termin") }
        DayChoices(Dates.parse(t.deadline), "Bez terminu", pad, color = priorityColor(2), onCalendar = { picking = "deadline" }) { set(t.copy(deadline = it?.toString())) }
        Column(Modifier.padding(horizontal = pad - 8.dp)) { SectionLabel("Projekt") }
        ProjectChoices(t.projectId, pad, onNew = { picking = "project" }) { set(t.copy(projectId = it)) }
        Spacer(Modifier.height(20.dp))
        CardGroup(Modifier.padding(horizontal = pad)) {
            if (t.plannedTime == null) CardRow("vertical_align_bottom", "Wstaw w wolną lukę", sub = "Pierwsze wolne ${durationLabel(t.durationMin?.takeIf { it > 0 } ?: 30)} na osi dnia", chevron = false, onClick = { haptics.click(); ui.fitIn(e.copy(value = t)); close() })
            else CardRow("move_down", "Zdejmij z osi, zostaw na ten dzień", chevron = false, onClick = { haptics.click(); set(t.copy(plannedTime = null)); close() })
            if (t.seriesId == null) CardRow("delete", "Usuń", glyphTint = Tok.danger, titleColor = Tok.danger, chevron = false, onClick = {
                haptics.thud(); ui.launch { ui.repo.deleteTask(e.copy(value = t)) }; ui.undoable("Usunięte: ${t.title}") { ui.repo.restoreTask(e.copy(value = t)) }; close()
            })
        }
    }
    when (picking) {
        "day" -> DatePickSheet("Kiedy?", Dates.parse(t.plannedDate), allowNone = false, onDismiss = { picking = null }) { d -> set(t.copy(plannedDate = d.toString())); picking = null }
        "deadline" -> DatePickSheet("Termin", Dates.parse(t.deadline), allowNone = false, onDismiss = { picking = null }) { d -> set(t.copy(deadline = d.toString())); picking = null }
        "project" -> ProjectEditSheet(null, onDismiss = { picking = null }) { set(t.copy(projectId = it)) }
    }
}
