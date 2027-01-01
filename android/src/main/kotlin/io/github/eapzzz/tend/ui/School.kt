package io.github.eapzzz.tend.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.data.Entry
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Exam
import tend.core.LessonChange
import tend.core.Pl
import tend.core.School
import tend.core.SchoolDay
import tend.core.Task

private val SchoolColor get() = Tok.palette("deepblue")

private fun lessonsWord(n: Int) = "$n ${Pl.plural(n.toLong(), "lekcja", "lekcje", "lekcji")}"
private fun cap(s: String) = s.replaceFirstChar { it.uppercase() }

/** The lesson of [minute] in words, or the one after the break; null outside school. */
fun lessonNow(day: SchoolDay, minute: Int): String? = School.at(day, minute)?.let { l ->
    val where = School.label(l)
    if (School.minutes(l.start) <= minute) "$where, do ${l.end}" else "Przerwa, potem $where"
}

/**
 * The school day on the line: a capsule cut into lessons. Those behind are filled, the current
 * one breathes, a cancelled one is hollow. It is read from the e-diary, so there is no check to
 * tick and nothing to drag; a tap opens the lessons.
 */
@Composable
internal fun SchoolRow(day: SchoolDay, exams: List<Exam>, now: Int?, past: Boolean, lineAbove: Line?, lineBelow: Line?, showStart: Boolean, showEnd: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    val held = School.held(day)
    val start = School.minutes(held.first().start)
    val end = held.maxOf { School.minutes(it.end) }
    val h = pillHeight(end - start)
    val above = swept(lineAbove)
    val below = swept(lineBelow)
    val running = now != null && now in start until end
    val c = SchoolColor
    val idle = Tok.pillIdle
    val fill = remember(day.date) { Animatable(if (reducedMotionFlag) 1f else 0f) }
    LaunchedEffect(day.date) { fill.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val breath = if (running) rememberInfiniteTransition(label = "lesson").animateFloat(0.45f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "glow") else null
    // One segment per lesson hour; where a cancelled lesson got a replacement, the held one shows.
    val slots = remember(day) { day.lessons.groupBy { it.start }.values.map { g -> g.firstOrNull { it.change != LessonChange.CANCELLED } ?: g.first() }.filter { School.minutes(it.start) >= start && School.minutes(it.end) <= end }.sortedBy { it.start } }
    Box(
        modifier.fillMaxWidth().heightIn(min = h + 8.dp)
            .drawBehind { spine(above, 0f, size.height / 2); spine(below, size.height / 2, size.height) }
            .pressable(onClick = onOpen),
    ) {
        Box(Modifier.align(Alignment.CenterStart).width(PillLeft).height(h)) {
            if (showStart) Text(Dates.hhmm(start), Modifier.align(Alignment.TopStart).padding(start = 10.dp).offset(y = (-7).dp), style = Ty.hour, color = Tok.text3)
            if (showEnd) Text(Dates.hhmm(end), Modifier.align(Alignment.BottomStart).padding(start = 10.dp).offset(y = 7.dp), style = Ty.hour, color = Tok.text3)
            if (running) Text(Dates.hhmm(now!!), Modifier.align(Alignment.TopStart).padding(start = 10.dp).offset(y = h * ((now - start).toFloat() / (end - start)) - 7.dp), style = Ty.hour.copy(fontWeight = FontWeight(900)), color = Tok.accent)
        }
        Box(Modifier.align(Alignment.CenterStart).offset(x = PillLeft).width(PillWidth).height(h).clip(CircleShape).background(Tok.sheet), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val gap = 2.5.dp.toPx()
                slots.forEachIndexed { i, l ->
                    val a = School.minutes(l.start); val b = School.minutes(l.end)
                    val top = size.height * (a - start) / (end - start)
                    // Breaks close up to a thin cut, so the capsule still reads as one thing.
                    val next = slots.getOrNull(i + 1)?.let { School.minutes(it.start) } ?: b
                    val bottom = size.height * (minOf(next, b + 20) - start) / (end - start) - if (i < slots.lastIndex) gap else 0f
                    val shown = (fill.value * (slots.size + 1) - i).coerceIn(0f, 1f)
                    val r = CornerRadius(5.dp.toPx())
                    val at = Offset(0f, top); val box = Size(size.width, (bottom - top) * shown)
                    when {
                        l.change == LessonChange.CANCELLED -> drawRoundRect(idle, at + Offset(gap, gap), Size(box.width - 2 * gap, (box.height - 2 * gap).coerceAtLeast(0f)), r, style = Stroke(1.5.dp.toPx()))
                        past || now != null && b <= now -> drawRoundRect(c, at, box, r)
                        now != null && a <= now -> {
                            drawRoundRect(idle, at, box, r)
                            clipRect(bottom = top + (bottom - top) * (now - a) / (b - a)) { drawRoundRect(c, at, box, r, alpha = breath?.value ?: 1f) }
                        }
                        else -> drawRoundRect(idle, at, box, r)
                    }
                }
            }
            Box(Modifier.size(38.dp).clip(CircleShape).background(Tones.container(c)), contentAlignment = Alignment.Center) { Glyph("school", size = 24.dp, tint = Tones.onContainer(c)) }
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = TextLeft, end = 20.dp, top = 6.dp, bottom = 6.dp).fillMaxWidth()) {
            Text(if (running) "zostało ${Pl2.left(end - now!!)}" else "${Dates.hhmm(start)}–${Dates.hhmm(end)} · ${lessonsWord(held.size)}", style = Ty.meta, color = if (running) Tok.accent else Tok.text3)
            Text("Szkoła", style = Ty.taskTitle, color = if (past || now != null && now >= end) Tok.text2 else Tok.text)
            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (running) lessonNow(day, now!!)?.let { MiniChip("meeting_room", it, Tones.container(c), Tones.onContainer(c), onOpen) }
                exams.forEach { x -> MiniChip("quiz", "${cap(x.kind)}: ${x.subject}", Tones.container(priorityColor(2)), Tones.onContainer(priorityColor(2)), onOpen) }
                day.lessons.filter { it.change == LessonChange.SUBSTITUTION }.take(3).forEach { MiniChip("autorenew", "Zastępstwo: ${it.subject}", onClick = onOpen) }
                slots.filter { it.change == LessonChange.CANCELLED }.take(3).forEach { MiniChip("event_busy", "Odpada: ${it.subject}", onClick = onOpen) }
            }
        }
    }
}

/** A test with the one useful thing to do about it. */
@Composable
fun ExamRow(x: Exam, open: List<Entry<Task>>, shape: Shape, modifier: Modifier = Modifier, showDate: Boolean = false, onPlan: () -> Unit = {}) {
    val ui = LocalUi.current
    val date = LocalDate.parse(x.date)
    val today = Dates.today()
    val planned = open.any { it.value.deadline == x.date && fold(it.value.title).contains(fold(x.subject)) }
    val c = priorityColor(2)
    Row(modifier.fillMaxWidth().clip(shape).background(Tones.container(c)).padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph("quiz", size = 24.dp, tint = c)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(x.subject, style = Ty.rowStrong, color = Tones.onContainer(c))
            Text(listOfNotNull(cap(x.kind), Dates.short(date).takeIf { showDate }, x.time, x.topic.ifBlank { null }).joinToString(" · "), style = Ty.footnote, color = Tones.onContainer(c).copy(alpha = 0.8f), maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (planned) Glyph("event_available", size = 22.dp, tint = c, contentDescription = "Nauka jest w planie")
        else if (date > today) SectionAction("Ucz się") {
            onPlan()
            ui.add(draft(day = maxOf(today, date.minusDays(1)), title = "Nauka: ${x.subject}").copy(deadline = x.date, priority = 2, durationMin = 45, notes = x.topic, icon = "menu_book"))
        }
    }
}

/** The day's lessons with every change, the tests ahead, and how fresh all of it is. */
@Composable
fun SchoolSheet(date: LocalDate, onDismiss: () -> Unit) {
    val ui = LocalUi.current
    val feed by ui.data.feed.collectAsStateWithLifecycle()
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    val today = Dates.today()
    val now = rememberNow().takeIf { date == today }
    val lessons = feed?.day(date.toKotlinLocalDate())?.lessons.orEmpty().sortedBy { it.start }
    val exams = feed?.exams.orEmpty().filter { LocalDate.parse(it.date) >= today }.sortedBy { it.date }.take(8)
    FloatingSheet(onDismiss) {
        SheetTitle("Szkoła, ${Dates.short(date)}") { }
        CardGroup {
            lessons.forEach { l ->
                val off = l.change == LessonChange.CANCELLED
                val current = now != null && !off && now >= School.minutes(l.start) && now < School.minutes(l.end)
                val ink = if (current) Tok.onAccentContainer else if (off) Tok.text3 else Tok.text
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(if (current) Tok.accentContainer else Tok.card).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(58.dp)) {
                        Text(l.start, style = Ty.hour.copy(fontSize = 14.sp), color = if (off) Tok.text3 else ink)
                        Text(l.end, style = Ty.hour.copy(fontSize = 12.sp), color = if (current) ink.copy(alpha = 0.7f) else Tok.text3)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(l.subject, style = Ty.rowStrong, color = ink, textDecoration = if (off) TextDecoration.LineThrough else null)
                        val extra = listOfNotNull(l.room?.takeIf { it.isNotBlank() }?.let(School::room), "zastępstwo".takeIf { l.change == LessonChange.SUBSTITUTION }, "odwołana".takeIf { off }, l.test)
                        if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = Ty.footnote, color = if (l.test != null) priorityColor(2) else if (current) ink.copy(alpha = 0.8f) else Tok.text2)
                    }
                    if (l.change == LessonChange.SUBSTITUTION) Glyph("autorenew", size = 20.dp, tint = Tok.tertiary)
                }
            }
        }
        if (exams.isNotEmpty()) {
            SectionLabel("Najbliższe sprawdziany")
            val close = LocalSheetClose.current
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { exams.forEachIndexed { i, x -> ExamRow(x, tasks, segment(i, exams.size), showDate = true, onPlan = close) } }
        }
        // The phone reads Librus itself when signed in there; otherwise school comes from the server.
        val own = ui.data.school.account.collectAsStateWithLifecycle().value != null
        if (own) {
            val close = LocalSheetClose.current
            SectionLabel("Więcej")
            CardGroup { CardRow("school", "Oceny, obecność, wiadomości", glyphTint = SchoolColor, onClick = { close(); ui.openLink("mini/school") }) }
        }
        feed?.let { f ->
            val age = f.fetchedAt?.let { Dates.relativeTime(it) } ?: "nie wiadomo kiedy"
            Text(if (own) "Z Librusa, sprawdzone $age." else if (f.status == "ok") "Z Librusa przez Home Assistant, sprawdzone $age." else "Serwer nie dosięga teraz Home Assistanta. Ostatni odczyt: $age.", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 14.dp))
        }
    }
}

/** Offered once when the computed block meets a repeating "Szkoła" made by hand. */
@Composable
fun ManualSchoolCard(modifier: Modifier, onEnd: () -> Unit, onKeep: () -> Unit) {
    val c = SchoolColor
    Column(modifier.padding(horizontal = 16.dp).padding(bottom = 18.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tones.container(c)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Glyph("school", size = 28.dp, tint = c)
            Column(Modifier.padding(start = 14.dp)) {
                Text("Szkoła wpisuje się teraz sama", style = Ty.rowStrong, color = Tones.onContainer(c))
                Text("Godziny, zastępstwa i dni wolne biorę z Librusa. Twój powtarzany blok „Szkoła” mogę zakończyć od dziś.", style = Ty.footnote, color = Tones.onContainer(c).copy(alpha = 0.8f))
            }
        }
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.height(40.dp).clip(CircleShape).background(c).clickable(onClick = onEnd).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { Text("Zakończ mój blok", style = Ty.chip, color = c.onTone) }
            Box(Modifier.height(40.dp).clip(CircleShape).clickable(onClick = onKeep).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { Text("Zostaw oba", style = Ty.chip, color = Tones.onContainer(c)) }
        }
    }
}
