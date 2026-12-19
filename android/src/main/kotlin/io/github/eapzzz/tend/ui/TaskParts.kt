package io.github.eapzzz.tend.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.data.Entry
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tend.core.Project
import tend.core.IconCatalog
import tend.core.Task

/** Everything a task row needs to know about its neighbours, computed once per list. */
class TaskLookup(tasks: List<Entry<Task>>, done: List<Entry<Task>>, projects: List<Entry<Project>>) {
    val projects = projects.associateBy { it.id }
    private val all = tasks + done
    val byId = all.associateBy { it.id }
    val children = all.filter { it.value.parentId != null }.groupBy { it.value.parentId!! }

    fun project(t: Task) = t.projectId?.let { projects[it] }
    fun hue(t: Task): Hue = t.color?.let(Hue::of)?.takeIf { it != Hue.neutral } ?: project(t)?.let { hueOf(it) } ?: Hue.neutral
    /** Glyph for the pill: the chosen icon, else one guessed from the title (emoji win over a guess). */
    fun glyph(t: Task): String? = t.icon ?: if (t.emoji == null) IconCatalog.guess(t.title) else null
    fun emoji(t: Task): String? = t.emoji ?: project(t)?.value?.emoji
    fun steps(id: String): Pair<Int, Int> = children[id].orEmpty().let { list -> list.count { it.value.completedAt != null } to list.size }
}

fun hueOf(p: Entry<Project>): Hue = p.value.hue?.let { Hue.of(it) } ?: Hue.auto(p.id)

/** Task order inside a day: timed first by time, then priority, then age. */
val taskOrder = compareBy<Entry<Task>>({ it.value.plannedTime ?: "99" }, { it.value.priority }, { it.value.createdAt })

/**
 * The round check. It fills with the project's colour (or marigold), throws a tiny burst, and only
 * reports after the animation has been seen, so the row does not vanish under the finger.
 */
@Composable
fun CheckCircle(checked: Boolean, priority: Int, hue: Hue, size: Int = 26, onChange: (Boolean) -> Unit) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    var pending by remember(checked) { mutableStateOf(checked) }
    var burst by remember { mutableIntStateOf(0) }
    val fillColor = if (hue == Hue.neutral) Ink.marigold else hue.color
    val fill by animateFloatAsState(if (pending) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium), label = "fill")
    val bg by animateColorAsState(if (pending) fillColor else Color.Transparent, label = "bg")
    val ring = if (priority < 4) priorityColor(priority) else Ink.faint
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size((size + 18).dp)) {
        Burst(burst, fillColor, Modifier.size((size + 18).dp))
        Box(
            Modifier.size(size.dp).clip(CircleShape).background(bg)
                .then(if (priority < 4 && !pending) Modifier.background(ring.copy(alpha = 0.12f)) else Modifier)
                .border(2.dp, if (pending) fillColor else ring, CircleShape)
                .clickable {
                    pending = !pending
                    if (pending) { haptics.confirm(); burst++ } else haptics.tick()
                    val target = pending
                    scope.launch { delay(if (target) 380 else 0); onChange(target) }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Check, if (checked) "Odznacz" else "Zrobione", Modifier.size((size * 0.7f).dp).scale(fill), tint = Ink.night)
        }
    }
}

/**
 * Swipe right to finish, left to reschedule. Hand-rolled so the row springs back after the action
 * and the gesture stays the same across Material versions.
 */
@Composable
fun SwipeRow(onRight: () -> Unit, onLeft: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val haptics = rememberHaptics()
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var width by remember { mutableIntStateOf(1) }
    var armed by remember { mutableStateOf(false) }
    val threshold = width * 0.28f
    Box(modifier.onSizeChanged { width = it.width }) {
        val x = offset.value
        if (x != 0f) {
            val right = x > 0
            val color = if (right) Color(0xFF7EDDB4) else Ink.marigold
            Row(
                Modifier.matchParentSize().padding(horizontal = 8.dp, vertical = 2.dp).clip(MaterialTheme.shapes.medium)
                    .background(color.copy(alpha = if (abs(x) > threshold) 0.9f else 0.25f)).padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (right) Arrangement.Start else Arrangement.End,
            ) {
                val on = abs(x) > threshold
                Icon(if (right) Icons.Rounded.Check else Icons.Rounded.CalendarMonth, null, tint = if (on) Ink.night else color)
                Spacer(Modifier.width(8.dp))
                Text(if (right) "Zrobione" else "Przełóż", style = MaterialTheme.typography.labelLarge, color = if (on) Ink.night else color)
            }
        }
        Box(
            Modifier.offset { IntOffset(x.roundToInt(), 0) }.pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val v = offset.value
                        scope.launch { offset.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) }
                        if (v > threshold) onRight() else if (v < -threshold) onLeft()
                        armed = false
                    },
                    onDragCancel = { scope.launch { offset.animateTo(0f) }; armed = false },
                ) { change, drag ->
                    change.consume()
                    scope.launch { offset.snapTo((offset.value + drag).coerceIn(-width * 0.6f, width * 0.6f)) }
                    val now = abs(offset.value) > threshold
                    if (now != armed) { armed = now; haptics.tick() }
                }
            },
        ) { content() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskRow(
    e: Entry<Task>,
    look: TaskLookup,
    modifier: Modifier = Modifier,
    showDate: Boolean = true,
    showProject: Boolean = true,
    onReschedule: (Entry<Task>) -> Unit = {},
    onOpen: () -> Unit,
) {
    val ui = LocalUi.current
    val t = e.value
    val today = Dates.today()
    val isDone = t.completedAt != null
    val hue = look.hue(t)
    fun complete(now: Boolean) {
        ui.launch { ui.repo.setDone(e, now) }
        if (now) ui.undoable("Zrobione: ${t.title}") { ui.repo.setDone(e, false) }
    }
    SwipeRow(onRight = { if (!isDone) complete(true) }, onLeft = { onReschedule(e) }, modifier = modifier) {
        Row(
            Modifier.fillMaxWidth().background(Ink.night).clickable(onClick = onOpen).padding(start = 10.dp, end = 18.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            CheckCircle(isDone, t.priority, hue) { complete(it) }
            Column(Modifier.weight(1f).padding(top = 9.dp, bottom = 6.dp)) {
                t.parentId?.let { look.byId[it] }?.let { Meta(it.value.title, Icons.Rounded.SubdirectoryArrowRight) }
                Text(
                    t.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (isDone) TextDecoration.LineThrough else null,
                    color = if (isDone) Ink.faint else Ink.text,
                )
                TaskMeta(e, look, showDate, showProject, today)
            }
            look.emoji(t)?.takeIf { t.emoji != null }?.let { EmojiTile(it, hue, 34.dp, Modifier.padding(top = 6.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskMeta(e: Entry<Task>, look: TaskLookup, showDate: Boolean, showProject: Boolean, today: LocalDate, showTime: Boolean = true) {
    val t = e.value
    val planned = Dates.parse(t.plannedDate)
    val deadline = Dates.parse(t.deadline)
    val (doneSteps, steps) = look.steps(e.id)
    val project = look.project(t)
    val items = buildList<@Composable () -> Unit> {
        if (showDate && planned != null) add { Meta(Dates.short(planned, today), Icons.Rounded.CalendarMonth, if (planned.isBefore(today)) Ink.danger else Ink.muted) }
        t.plannedTime?.takeIf { showTime }?.let { time -> add { Meta(t.durationMin?.let { "$time–${Dates.hhmm(Dates.minutesOf(time) + it)}" } ?: time, Icons.Rounded.Schedule) } }
        deadline?.let { d ->
            val days = java.time.temporal.ChronoUnit.DAYS.between(today, d)
            val c = when { days < 0 -> Ink.danger; days <= 2 -> Color(0xFFFFB27D); else -> Ink.muted }
            add { Meta("do ${Dates.short(d, today)}", Icons.Rounded.Flag, c) }
        }
        if (t.priority < 4) add { Meta("p${t.priority}", color = priorityColor(t.priority)) }
        if (showProject && project != null) add { Meta(project.value.name, color = hueOf(project).color, emoji = project.value.emoji) }
        t.tags.forEach { tag -> add { Meta("@$tag", color = Ink.muted) } }
        if (steps > 0) add { Meta("$doneSteps/$steps", Icons.Rounded.CheckBox, if (doneSteps == steps) Color(0xFF7EDDB4) else Ink.muted) }
        if (t.rhythmId != null) add { Meta("rytm", Icons.Rounded.Autorenew) }
        if (t.notes.isNotBlank()) add { Meta("", Icons.AutoMirrored.Rounded.Notes) }
    }
    if (items.isNotEmpty()) FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEach { it() }
    }
}

/**
 * A timed task on the day timeline: a coloured capsule whose height follows its length, the way
 * Structured draws a day. The time column and spine are drawn by the caller.
 */
@Composable
fun TimelineItem(e: Entry<Task>, look: TaskLookup, past: Boolean, onOpen: () -> Unit) {
    val ui = LocalUi.current
    val t = e.value
    val hue = look.hue(t).let { if (it == Hue.neutral) Hue("accent", "", Tok.accent) else it }
    val time = t.plannedTime!!
    val start = Dates.minutesOf(time)
    val len = t.durationMin
    val isDone = t.completedAt != null
    val capsuleH = (56 + ((len ?: 0) - 30).coerceIn(0, 150) * 0.6f).dp
    Row(Modifier.fillMaxWidth().padding(end = 18.dp).heightIn(min = capsuleH + 8.dp), verticalAlignment = Alignment.Top) {
        Text(
            time,
            style = MaterialTheme.typography.labelLarge,
            color = if (past) Ink.faint else Ink.muted,
            modifier = Modifier.width(62.dp).padding(start = 18.dp, top = 6.dp),
        )
        // Structured: past and done pills are filled with the task colour and a white glyph; ahead
        // they are idle grey with the glyph in the task colour.
        val filled = isDone || past
        Box(
            Modifier.width(52.dp).height(capsuleH).clip(RoundedCornerShape(26.dp)).background(if (filled) hue.color else Tok.pillIdle),
            contentAlignment = Alignment.TopCenter,
        ) {
            val glyph = look.glyph(t)
            if (glyph != null) Glyph(glyph, Modifier.padding(top = 14.dp), size = 24.dp, tint = if (filled) Tok.onAccent else hue.color)
            else Text(look.emoji(t) ?: "•", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp), color = if (filled) Tok.onAccent else hue.color)
        }
        Column(Modifier.weight(1f).padding(start = 14.dp, top = 4.dp).clickable(onClick = onOpen)) {
            // Start time is already in the left column; here only how long and until when.
            len?.let { Text("${durationLabel(it)}, do ${Dates.hhmm(start + it)}", style = MaterialTheme.typography.labelMedium, color = Ink.muted) }
            Text(
                t.title,
                style = MaterialTheme.typography.titleMedium,
                textDecoration = if (isDone) TextDecoration.LineThrough else null,
                color = if (isDone) Ink.faint else Ink.text,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            TaskMeta(e, look, showDate = false, showProject = true, today = Dates.today(), showTime = false)
        }
        CheckCircle(isDone, t.priority, hue) { now ->
            ui.launch { ui.repo.setDone(e, now) }
            if (now) ui.undoable("Zrobione: ${t.title}") { ui.repo.setDone(e, false) }
        }
    }
}

fun durationLabel(min: Int): String = when {
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60} godz."
    else -> "${min / 60} godz. ${min % 60} min"
}

/** The marigold "now" line across the timeline. */
@Composable
fun NowLine(time: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(time, style = MaterialTheme.typography.labelLarge, color = Ink.marigold, modifier = Modifier.width(62.dp).padding(start = 18.dp))
        Box(Modifier.size(10.dp).offset(x = 18.dp).clip(CircleShape).background(Ink.marigold))
        Box(Modifier.weight(1f).height(2.dp).padding(end = 18.dp).background(Ink.marigold.copy(alpha = 0.6f)))
    }
}

/** A quiet note between timed items when there is real room in the day. */
@Composable
fun GapNote(minutes: Int) {
    Row(Modifier.fillMaxWidth().padding(start = 62.dp, top = 2.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(46.dp).height(22.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.width(2.dp).fillMaxHeight().background(Ink.line))
        }
        Text("${durationLabel(minutes)} luzu", style = MaterialTheme.typography.labelMedium, color = Ink.faint, modifier = Modifier.padding(start = 14.dp).graphicsLayer { alpha = 0.9f })
    }
}
