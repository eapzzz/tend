package io.github.eapzzz.tend.ui.school

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.EmptyState
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.MoreToggle
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.bottomClearance
import io.github.eapzzz.tend.ui.mini.MiniHeader
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.onTone
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.ui.rise
import io.github.eapzzz.tend.ui.segment
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Pl
import tend.core.school.Attendance
import tend.core.school.Came
import tend.core.school.CameTo
import tend.core.school.Diary
import tend.core.school.Tally

/*
 * Attendance as an abacus: a rod for every subject, a bead for every lesson. Those somebody was at
 * are pushed to the left, missed ones to the right, and the bare rod between them is what is still
 * to come. Beads from the right that pass the middle are more than half.
 */

private fun color(c: Came) = when (c) { Came.ABSENT -> Tok.palette("red"); Came.EXCUSED -> Tok.palette("yellow"); Came.LATE -> Tok.palette("night"); Came.AWAY -> Tok.tertiary; Came.PRESENT -> Tok.palette("leaf") }
private fun word(c: Came, n: Int) = when (c) {
    Came.ABSENT -> Pl.plural(n.toLong(), "nieusprawiedliwiona", "nieusprawiedliwione", "nieusprawiedliwionych"); Came.EXCUSED -> Pl.plural(n.toLong(), "usprawiedliwiona", "usprawiedliwione", "usprawiedliwionych")
    Came.LATE -> Pl.plural(n.toLong(), "spóźnienie", "spóźnienia", "spóźnień"); Came.AWAY -> Pl.plural(n.toLong(), "zwolnienie", "zwolnienia", "zwolnień"); Came.PRESENT -> "obecność"
}
private val odd = listOf(Came.ABSENT, Came.EXCUSED, Came.LATE, Came.AWAY)

/** One subject on the abacus. [left] is how many more lessons can go before it is more than half; null when nobody can tell. */
internal class Rod(val id: String, val name: String, val held: Int, val absent: Int, val unexcused: Int, val remaining: Int, val left: Int?) {
    val total get() = held + remaining
    val over get() = absent * 2 > total
}

internal fun rods(d: Diary, today: kotlinx.datetime.LocalDate, semester: Int?): List<Rod> {
    val own = Attendance.records(d, semester).filter { it.subjectId != null }.groupBy { it.subjectId!! }.mapValues { Attendance.tally(it.value) }
    val budget = Attendance.budget(d, today, semester)
    return (budget?.map { b -> Rod(b.subjectId, b.name, b.held, b.absent, (own[b.subjectId]?.unexcused ?: 0).coerceAtMost(b.absent), b.remaining, b.left.takeIf { b.remaining > 0 }) }
        ?: own.map { (id, t) -> Rod(id, d.subject(id), t.held, t.absent, t.unexcused, 0, null) })
        .sortedWith(compareByDescending<Rod> { it.absent / it.total.coerceAtLeast(1).toFloat() }.thenBy { it.name })
}

@Composable
fun PresencePlace(nav: MiniNav, st: SchoolState, d: Diary) {
    val today = Dates.today().toKotlinLocalDate()
    if (!st.termSet) { st.term = Attendance.latest(d, today); st.termSet = true }
    val records = remember(d, st.term) { Attendance.records(d, st.term) }
    val t = remember(records) { Attendance.tally(records) }
    val rods = remember(d, st.term, today) { rods(d, today, st.term) }
    val before = remember(d, st.term) { if (st.term == 2) Attendance.tally(Attendance.records(d, 1)).share else null }
    val opened = rememberSaveable { System.currentTimeMillis() }
    var only by remember(st.term) { mutableStateOf<Came?>(null) }
    val days = remember(records, only) { records.groupBy { it.date }.mapNotNull { (day, all) -> all.filter { if (only == null) it.came != Came.PRESENT else it.came == only }.takeIf { it.isNotEmpty() }?.let { Triple(day, it, all.size) } } }
    var allRods by remember { mutableStateOf(false) }
    var allDays by remember(st.term) { mutableStateOf(false) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val missed = rods.filter { it.absent > 0 }
    val clean = rods.filter { it.absent == 0 && it.held > 0 }
    LazyColumn(Modifier.fillMaxSize(), list) {
        item(key = "head") { MiniHeader(nav, "Obecność", null) }
        item(key = "term") { Choice(listOf("1. półrocze", "2. półrocze", "Cały rok"), when (st.term) { 1 -> 0; 2 -> 1; else -> 2 }, Modifier.padding(horizontal = 16.dp)) { st.term = listOf(1, 2, null)[it] } }
        if (records.isEmpty()) item(key = "none") { EmptyState("how_to_reg", "Jeszcze nic", "Obecność z tego okresu pojawi się tu sama.") }
        else {
            item(key = "sum") {
                Summary(t, records, before, only, Modifier.rise(0, opened)) { c ->
                    only = if (only == c) null else c
                    // The days are far below, so the tap goes there; the last but one section is what they start with.
                    if (only != null) scope.launch { list.animateScrollToItem(list.layoutInfo.totalItemsCount.coerceAtMost(4)) }
                }
            }
            if (missed.isNotEmpty()) item(key = "abacus") {
                val shown = if (allRods) missed else missed.take(6)
                Column(Modifier.rise(1, opened)) {
                    SectionLabel("Przedmioty", Modifier.padding(horizontal = 18.dp))
                    Abacus(shown, clean.takeIf { allRods || missed.size <= 6 }.orEmpty()) { st.open(Level.Subject(it)) }
                    if (missed.size > 6) MoreToggle(if (allRods) "Mniej" else "Jeszcze ${missed.size - 6}", allRods, null, Modifier.padding(horizontal = 16.dp)) { allRods = !allRods }
                }
            }
            if (t.absent > 0) item(key = "when") { Habits(records, Modifier.rise(2, opened)) }
            if (days.isNotEmpty()) {
                item(key = "list") {
                    SectionLabel("Dzień po dniu", Modifier.padding(horizontal = 18.dp)) {
                        only?.let { c -> Row(Modifier.clip(CircleShape).background(color(c)).clickable(onClickLabel = "Pokaż wszystkie") { only = null }.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) { Text(word(c, 2), style = Ty.hour, color = color(c).onTone); Glyph("close", Modifier.padding(start = 4.dp), size = 16.dp, tint = color(c).onTone) } }
                    }
                }
                val shown = if (allDays) days else days.take(6)
                itemsIndexed(shown, key = { _, x -> "d/${x.first}" }) { i, (day, these, of) -> DayRow(LocalDate.parse(day.toString()), these, of, d, segment(i, shown.size), Modifier.animateItem(placementSpec = Motion.spatial())) }
                if (days.size > 6) item(key = "more") { MoreToggle(if (allDays) "Mniej" else "Jeszcze ${Pl.days((days.size - 6).toLong())}", allDays, null, Modifier.animateItem().padding(horizontal = 16.dp)) { allDays = !allDays } }
            }
        }
        bottomClearance()
    }
}

/** The whole of it in one number and one bar. The parts of the bar are the buttons under it. */
@Composable
private fun Summary(t: Tally, records: List<CameTo>, before: Float?, only: Came?, modifier: Modifier, onPick: (Came) -> Unit) {
    val n = remember(records) { records.groupingBy { it.came }.eachCount() }
    val grow = drawnOnce(900, 160)
    val streak = remember(records) { Attendance.streak(records) }
    val share = ((t.share ?: 0f) * 100).roundToInt()
    Column(modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).padding(20.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("$share%", style = Ty.number.copy(fontSize = 64.sp, lineHeight = 68.sp, letterSpacing = (-2.5).sp))
            Column(Modifier.padding(start = 14.dp, bottom = 11.dp)) {
                Text("obecność na ${t.held - t.absent} z ${t.held} lekcji", style = Ty.rowStrong)
                val more = when { before != null && t.held >= 20 -> "w 1. półroczu było ${(before * 100).roundToInt()}%"; streak >= 3 -> "od ${Pl.plural(streak.toLong(), "$streak dnia", "$streak dni", "$streak dni")} bez opuszczonej lekcji"; else -> null }
                if (more != null) Text(more, style = Ty.footnote, color = Tok.text2)
            }
        }
        Canvas(Modifier.padding(top = 14.dp).fillMaxWidth().height(26.dp)) {
            // Being late or let go is being there.
            val parts = listOf(Came.PRESENT to t.held - t.absent, Came.EXCUSED to t.excused, Came.ABSENT to t.unexcused).filter { it.second > 0 }
            val gap = 4.dp.toPx()
            val least = 8.dp.toPx()
            val room = size.width - gap * (parts.size - 1) - least * parts.size
            var x = 0f
            parts.forEachIndexed { i, (c, k) ->
                val w = (least + room * k / t.held) * (if (i == 0) 1f else grow)
                val left = if (i == 0) 0f else x + (least + room * k / t.held) * (1 - grow)
                drawRoundRect(if (c == Came.PRESENT) Tones.container(color(c)) else color(c), Offset(left, 0f), Size(w, size.height), CornerRadius(minOf(w, size.height) / 2.4f))
                x += least + room * k / t.held + gap
            }
        }
        // Two and two, so that the long words of it stand in order.
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            odd.filter { (n[it] ?: 0) > 0 }.chunked(2).forEach { two -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { two.forEach { c -> Count(c, n.getValue(c), only == c, Modifier.weight(1f)) { onPick(c) } }; if (two.size == 1) Spacer(Modifier.weight(1f)) } }
        }
    }
}

@Composable
private fun Count(c: Came, n: Int, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val bg by animateColorAsState(if (on) color(c) else if (c == Came.ABSENT) Tones.container(color(c)) else Tok.control, Motion.effect(), label = "count")
    val ink = if (on) color(c).onTone else if (c == Came.ABSENT) Tones.onContainer(color(c)) else Tok.text
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(bg).clickable { haptics.tick(); onClick() }.semantics(mergeDescendants = true) { selected = on }.padding(start = 14.dp, end = 8.dp, top = 9.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Text("$n", style = Ty.navTitle, color = ink); Box(Modifier.padding(start = 8.dp).size(9.dp).clip(CircleShape).background(if (on) ink else color(c))) }
        Text(word(c, n), style = Ty.footnote, color = ink, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased(9.sp, Ty.footnote.fontSize, 0.5.sp))
    }
}

// ---------------------------------------------------------------- the abacus

@Composable
private fun Abacus(rods: List<Rod>, clean: List<Rod>, onOpen: (String) -> Unit) {
    val frame = Tok.control
    val running = rods.any { it.remaining > 0 }
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).drawBehind {
            // The two posts the rods are set in.
            val w = 7.dp.toPx(); val x = 12.dp.toPx(); val y = 16.dp.toPx()
            listOf(x, size.width - x).forEach { drawLine(frame, Offset(it, y), Offset(it, size.height - y), w, StrokeCap.Round) }
        }.padding(vertical = 12.dp),
    ) {
        rods.forEach { r -> Box(Modifier.fillMaxWidth().clickable { onOpen(r.id) }.padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 7.dp)) { RodLine(r, r.name.replaceFirstChar(Char::uppercase), 12) } }
        Text(
            "Koralik to lekcja: z prawej te opuszczone, kreska to połowa." + (if (running) " Pusty drut to lekcje, które dopiero będą, liczone z planu." else "") +
                if (clean.isNotEmpty()) " Ani jednej opuszczonej: ${clean.joinToString(", ") { it.name.replaceFirstChar(Char::lowercase) }}." else "",
            style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 4.dp),
        )
    }
}

/** A rod with its words: the name and how much is missed, then the beads. */
@Composable
internal fun RodLine(r: Rod, title: String, inset: Int = 0) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }) {
    val red = Tok.palette("red")
    val near = r.left != null && r.left in 0..3
    Row(Modifier.padding(horizontal = inset.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = Ty.rowStrong, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val word = if (r.over) "ponad połowa" else r.left?.let { if (it == 0) "ani jednej więcej, potem ponad połowa" else "do połowy jeszcze\u00A0$it" }
            if (word != null) Text(word, style = if (r.over || near) Ty.chip else Ty.footnote, color = if (r.over) red else if (near) Tok.palette("orange") else Tok.text2)
        }
        Text("${r.absent}", style = Ty.number.copy(fontSize = 24.sp, lineHeight = 28.sp), color = if (r.over) red else Tok.text)
        Text(" z ${r.held}", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(bottom = 3.dp))
    }
    val p = drawnOnce(1100, 240)
    val here = Tones.container(color(Came.PRESENT)); val excused = color(Came.EXCUSED); val wire = Tok.text3; val mark = Tok.text2
    Canvas(Modifier.padding(top = 6.dp).fillMaxWidth().height(26.dp)) {
        val y = size.height / 2
        val side = 4.dp.toPx()
        val width = size.width - 2 * side
        drawLine(wire, Offset(0f, y), Offset(size.width, y), 2.dp.toPx())
        // Where nothing is to come, the two heaps still need a space between them.
        val step = ((width - if (r.remaining > 0) 0f else 20.dp.toPx()) / r.total.coerceAtLeast(1)).coerceAtMost(28.dp.toPx())
        if (step < 28.dp.toPx()) drawLine(mark, Offset(size.width / 2, 1.dp.toPx()), Offset(size.width / 2, size.height - 1.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
        val w = (step * 0.84f).coerceAtLeast(1.4.dp.toPx())
        val h = 20.dp.toPx()
        fun bead(x: Float, c: Color) = drawRoundRect(c, Offset(x, y - h / 2), Size(w, h), CornerRadius(minOf(w, h) / 2))
        val there = r.held - r.absent
        repeat(there) { bead(side + it * step, here) }
        // Flicked over one after another, the outermost first.
        repeat(r.absent) { j ->
            val q = (p * 1.7f - 0.7f * j / r.absent).coerceIn(0f, 1f)
            val from = side + (there + r.absent - 1 - j) * step; val to = size.width - side - (j + 1) * step + (step - w)
            bead(from + (to - from) * q, if (j < r.unexcused) red else excused)
        }
    }
}

// ---------------------------------------------------------------- when

/** Any date on that day of the week, for its name: 1 January 2024 was a Monday. */
private fun some(weekday: Int) = LocalDate.of(2024, 1, weekday)
private val gone = listOf("", "w poniedziałki", "we wtorki", "w środy", "w czwartki", "w piątki", "w soboty", "w niedziele")

/** The ordinary week with the lessons that get missed: the more often, the bigger the dot. */
@Composable
private fun Habits(records: List<CameTo>, modifier: Modifier) {
    val haptics = rememberHaptics()
    val cells = remember(records) { Attendance.habits(records) }
    if (cells.isEmpty()) return
    val days = remember(cells) { cells.keys.map { it.first }.distinct().sorted() }
    val nos = remember(cells) { cells.keys.minOf { it.second }..cells.keys.maxOf { it.second } }
    var picked by remember(records) { mutableStateOf<Pair<Int, Int>?>(null) }
    val words = remember(records) {
        val byDay = cells.toList().groupBy { it.first.first }.mapValues { (_, l) -> l.sumOf { it.second.absent } }
        val all = byDay.values.sum()
        val (day, n) = byDay.maxBy { it.value }
        "Najczęściej ${gone[day]}: $n z $all"
    }
    val p = drawnOnce(900, 200)
    val measure = rememberTextMeasurer()
    val label = Ty.hour.copy(color = Tok.text2)
    val bg = Tok.control; val many = Tok.palette("yellow"); val ring = Tok.text; val none = Tok.text3
    Column(modifier) {
        SectionLabel("Kiedy cię nie ma", Modifier.padding(horizontal = 18.dp))
        Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).padding(18.dp)) {
            AnimatedContent(picked, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) }, label = "said") { at ->
                val c = at?.let { cells[it] }
                Text(if (c == null) words else "${Dates.weekday(some(at.first)).replaceFirstChar(Char::uppercase)}, ${at.second}. lekcja: ${c.absent} z ${c.held}", style = Ty.navTitle)
            }
            val rail = 34.dp; val top = 24.dp; val row = 34.dp
            Canvas(
                Modifier.padding(top = 10.dp).fillMaxWidth().height(top + row * days.size).semantics { contentDescription = "$words opuszczonych lekcji" }.pointerInput(cells) {
                    detectTapGestures { o ->
                        val no = nos.first + ((o.x - rail.toPx()) / ((size.width - rail.toPx()) / nos.count())).toInt(); val day = days.getOrNull(((o.y - top.toPx()) / row.toPx()).toInt())
                        val at = day?.let { it to no }?.takeIf { it in cells && o.x > rail.toPx() && o.y > top.toPx() }
                        haptics.tick(); picked = if (at == picked) null else at
                    }
                },
            ) {
                val cw = (size.width - rail.toPx()) / nos.count(); val rh = row.toPx()
                nos.forEachIndexed { i, no -> val t = measure.measure("$no", label); drawText(t, topLeft = Offset(rail.toPx() + cw * (i + 0.5f) - t.size.width / 2f, 0f)) }
                days.forEachIndexed { r, day ->
                    val cy = top.toPx() + rh * (r + 0.5f)
                    val t = measure.measure(Dates.dayShort(some(day)).substringBefore(' '), label)
                    drawText(t, topLeft = Offset(0f, cy - t.size.height / 2f))
                    nos.forEachIndexed { i, no ->
                        val c = cells[day to no] ?: return@forEachIndexed
                        val at = Offset(rail.toPx() + cw * (i + 0.5f), cy)
                        val full = minOf(cw, rh) / 2 - 1.5.dp.toPx()
                        val share = c.absent / c.held.toFloat()
                        drawCircle(bg, full, at)
                        if (c.absent == 0) drawCircle(none, 1.5.dp.toPx(), at)
                        else drawCircle(many, full * (0.24f + 0.76f * share) * ((p * 1.5f - 0.5f * i / nos.count()).coerceIn(0f, 1f)), at)
                        if (picked == day to no) drawCircle(ring, full + 1.dp.toPx(), at, style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- day by day

@Composable
private fun DayRow(day: LocalDate, these: List<CameTo>, of: Int, d: Diary, shape: RoundedCornerShape, modifier: Modifier) {
    Row(modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(shape).background(Tok.card).padding(horizontal = 16.dp, vertical = 13.dp)) {
        Column(Modifier.width(78.dp)) { Text("${day.dayOfMonth} ${Dates.monthShort(day.monthValue)}", style = Ty.rowStrong, maxLines = 1); Text(Dates.dayShort(day).substringBefore(' '), style = Ty.footnote, color = Tok.text2) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            these.groupBy { it.came }.toList().sortedBy { odd.indexOf(it.first) }.forEach { (c, l) ->
                Row {
                    Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(color(c)))
                    Column(Modifier.padding(start = 10.dp)) {
                        Text((if (l.size == of && of > 1) "Cały dzień, " else "") + if (c == Came.LATE || c == Came.AWAY) word(c, 1).replaceFirstChar(Char::uppercase) + (if (l.size > 1) " ×${l.size}" else "") else "${lessonsWord(l.size)} ${word(c, l.size)}", style = Ty.rowStrong)
                        Text(l.sortedBy { it.lessonNo }.map { d.subject(it.subjectId) }.distinct().joinToString(", "), style = Ty.footnote, color = Tok.text2)
                    }
                }
            }
        }
    }
}
