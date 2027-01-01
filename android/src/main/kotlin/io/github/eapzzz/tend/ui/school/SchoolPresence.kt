@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.eapzzz.tend.ui.school

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.EmptyState
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.MoreToggle
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.ProgressRing
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.bottomClearance
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.ui.rise
import io.github.eapzzz.tend.ui.segment
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Pl
import tend.core.school.Attendance
import tend.core.school.Budget
import tend.core.school.Came
import tend.core.school.CameTo
import tend.core.school.Diary
import tend.core.school.Marks

private fun color(c: Came) = when (c) { Came.ABSENT -> Tok.palette("red"); Came.EXCUSED -> Tok.palette("yellow"); Came.LATE -> Tok.palette("night"); Came.AWAY -> Tok.text3; Came.PRESENT -> Tok.palette("leaf") }
private fun word(c: Came) = when (c) { Came.ABSENT -> "Nieusprawiedliwiona"; Came.EXCUSED -> "Usprawiedliwiona"; Came.LATE -> "Spóźnienie"; Came.AWAY -> "Zwolnienie"; Came.PRESENT -> "Obecność" }

@Composable
fun PresencePlace(nav: MiniNav, st: SchoolState, d: Diary) {
    val today = Dates.today()
    val k = today.toKotlinLocalDate()
    if (!st.semesterSet) { st.semester = Marks.semester(d, k); st.semesterSet = true }
    val records = remember(d, st.semester) { Attendance.records(d, st.semester) }
    val t = remember(records) { Attendance.tally(records) }
    val budget = remember(d, k) { Attendance.budget(d, k) }
    val days = remember(records) { records.filter { it.came != Came.PRESENT }.groupBy { it.date }.toList() }
    val opened = rememberSaveable { System.currentTimeMillis() }
    var all by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "head") { SchoolHeader(nav, "Obecność", null) }
        item(key = "term") { Choice(listOf("1. półrocze", "2. półrocze", "Cały rok"), when (st.semester) { 1 -> 0; 2 -> 1; else -> 2 }, Modifier.padding(horizontal = 16.dp)) { st.semester = listOf(1, 2, null)[it] } }
        if (records.isEmpty()) item(key = "none") { EmptyState("how_to_reg", "Jeszcze nic", "Obecność z tego okresu pojawi się tu sama.") }
        else {
            item(key = "ring") {
                Row(Modifier.rise(0, opened).padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    val share = t.share ?: 0f
                    ProgressRing(share, if (share >= 0.9f) Tok.palette("leaf") else if (share >= 0.75f) Tok.palette("yellow") else Tok.palette("red"), Modifier.size(118.dp), stroke = 13.dp, track = Tok.control) { Text("${(share * 100).toInt()}%", style = Ty.number) }
                    Column(Modifier.padding(start = 20.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Count(t.unexcused, "nieusprawiedliwione", color(Came.ABSENT)); Count(t.excused, "usprawiedliwione", color(Came.EXCUSED)); Count(t.late, Pl.plural(t.late.toLong(), "spóźnienie", "spóźnienia", "spóźnień"), color(Came.LATE))
                    }
                }
            }
            item(key = "map") { HeatMap(records, d, Modifier.rise(1, opened)) }
            if (!budget.isNullOrEmpty()) {
                item(key = "left") {
                    SectionLabel("Ile jeszcze możesz opuścić", Modifier.padding(horizontal = 18.dp))
                    Text("Do końca półrocza, żeby nie przekroczyć połowy lekcji. To szacunek z planu i obecności.", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(start = 26.dp, end = 26.dp, bottom = 10.dp))
                }
                val shown = if (all) budget else budget.take(5)
                itemsIndexed(shown, key = { _, b -> "b/${b.subjectId}" }) { i, b -> BudgetRow(b, segment(i, shown.size), Modifier.animateItem().rise(i + 2, opened)) { st.open(Level.Subject(b.subjectId)) } }
                if (budget.size > 5) item(key = "more") { MoreToggle(if (all) "Mniej" else "Wszystkie przedmioty", all, budget.size, Modifier.animateItem().padding(horizontal = 16.dp)) { all = !all } }
            }
            if (days.isNotEmpty()) {
                item(key = "list") { SectionLabel("Dzień po dniu", Modifier.padding(horizontal = 18.dp)) }
                itemsIndexed(days, key = { _, x -> "d/${x.first}" }) { i, (day, these) -> DayRow(LocalDate.parse(day.toString()), these, d, segment(i, days.size)) }
            }
        }
        bottomClearance()
    }
}

@Composable
private fun Count(n: Int, label: String, c: Color) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(10.dp).clip(CircleShape).background(c)); Text("$n", style = Ty.rowStrong, modifier = Modifier.padding(start = 10.dp)); Text(label, style = Ty.footnote, color = Tok.text2, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
}

/** Every school day as a tile, a week to a column. It fills from left to right once; a tap names the day. */
@Composable
private fun HeatMap(records: List<CameTo>, d: Diary, modifier: Modifier) {
    val haptics = rememberHaptics()
    val byDay = remember(records) { records.groupBy { LocalDate.parse(it.date.toString()) } }
    val first = remember(byDay) { byDay.keys.min().let { it.minusDays((it.dayOfWeek.value - 1).toLong()) } }
    val weeks = remember(byDay) { (ChronoUnit.WEEKS.between(first, byDay.keys.max()) + 1).toInt() }
    var picked by remember(records) { mutableStateOf<LocalDate?>(null) }
    val drawn = drawnOnce(900, 120)
    val empty = Tok.control; val ring = Tok.text
    fun at(x: Float, y: Float, w: Float, h: Float): LocalDate? { val c = (x / (w / maxOf(weeks, 12))).toInt(); val r = (y / (h / 5)).toInt(); return first.plusDays(c * 7L + r).takeIf { r in 0..4 && it in byDay } }
    Column(modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).animateContentSize(Motion.spatial()).padding(18.dp)) {
        Canvas(
            Modifier.fillMaxWidth().height(112.dp).semantics { contentDescription = "Mapa obecności, ${byDay.size} dni" }
                .pointerInput(byDay) { detectTapGestures { o -> at(o.x, o.y, size.width.toFloat(), size.height.toFloat())?.let { haptics.tick(); picked = if (picked == it) null else it } } },
        ) {
            val cols = maxOf(weeks, 12)
            val cw = size.width / cols; val ch = size.height / 5
            val side = minOf(cw, ch) - 4.dp.toPx()
            byDay.forEach { (day, these) ->
                val c = ChronoUnit.WEEKS.between(first, day).toInt(); val r = day.dayOfWeek.value - 1
                if (r > 4) return@forEach
                val p = ((drawn * (cols + 6) - c) / 6f).coerceIn(0f, 1f)
                val worst = when { these.any { it.came == Came.ABSENT } -> Came.ABSENT; these.any { it.came == Came.EXCUSED } -> Came.EXCUSED; these.any { it.came == Came.LATE } -> Came.LATE; these.any { it.came == Came.AWAY } -> Came.AWAY; else -> Came.PRESENT }
                val part = these.count { it.came == worst } / these.size.toFloat()
                val tone = if (worst == Came.PRESENT) Tones.container(color(worst)) else lerp(Tones.container(color(worst)), color(worst), if (worst == Came.LATE || worst == Came.AWAY) 0.7f else 0.45f + 0.55f * part)
                val s = side * (0.5f + 0.5f * p)
                val o = Offset(c * cw + (cw - s) / 2, r * ch + (ch - s) / 2)
                drawRoundRect(empty, o, Size(s, s), CornerRadius(s * 0.3f), alpha = p)
                drawRoundRect(tone, o, Size(s, s), CornerRadius(s * 0.3f), alpha = p)
                if (day == picked) drawRoundRect(ring, o - Offset(2.5.dp.toPx(), 2.5.dp.toPx()), Size(s + 5.dp.toPx(), s + 5.dp.toPx()), CornerRadius(s * 0.36f), style = Stroke(2.dp.toPx()))
            }
        }
        AnimatedContent(picked, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(100)) }, label = "picked") { p ->
            val these = p?.let { byDay[it] }
            if (these == null) Text("Stuknij dzień, żeby zobaczyć lekcje", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(top = 12.dp))
            else Column(Modifier.padding(top = 12.dp)) {
                Text(Dates.long(p).replaceFirstChar(Char::uppercase), style = Ty.rowStrong)
                val odd = these.filter { it.came != Came.PRESENT }
                Text(if (odd.isEmpty()) "${lessonsWord(these.size)}, wszędzie obecność" else odd.sortedBy { it.lessonNo }.joinToString(", ") { "${d.subject(it.subjectId)}: ${it.name.lowercase()}" }, style = Ty.footnote, color = Tok.text2)
            }
        }
    }
}

/** What is used up and what is left, on one bar. */
@Composable
private fun BudgetRow(b: Budget, shape: RoundedCornerShape, modifier: Modifier, onClick: () -> Unit) {
    val look = Looks.of(b.name)
    val grow = drawnOnce(700, 200)
    val used = if (b.allowed > 0) (b.absent / b.allowed.toFloat()).coerceIn(0f, 1f) else if (b.absent > 0) 1f else 0f
    val tone = if (used >= 0.8f) Tok.palette("red") else if (used >= 0.5f) Tok.palette("orange") else look.color
    Row(modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(shape).background(Tok.card).clickable(onClick = onClick).heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        SubjectBadge(look, 42.dp)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(b.name, style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Canvas(Modifier.padding(top = 8.dp, bottom = 5.dp).fillMaxWidth().height(8.dp)) {
                val r = CornerRadius(size.height / 2)
                drawRoundRect(Tok.control, cornerRadius = r)
                if (used > 0f) drawRoundRect(tone, size = size.copy(width = (size.width * used * grow).coerceAtLeast(size.height)), cornerRadius = r)
            }
            Text("opuszczone ${b.absent}, limit ok. ${b.allowed}", style = Ty.footnote, color = Tok.text3)
        }
        Column(horizontalAlignment = Alignment.End) { Text("${b.left.coerceAtLeast(0)}", style = Ty.number, color = if (used >= 0.5f) tone else Tok.text); Text("zostało", style = Ty.hour, color = Tok.text3) }
    }
}

@Composable
private fun DayRow(day: LocalDate, these: List<CameTo>, d: Diary, shape: RoundedCornerShape) {
    Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(shape).background(Tok.card).padding(horizontal = 16.dp, vertical = 13.dp)) {
        Column(Modifier.width(56.dp)) { Text("${day.dayOfMonth}", style = Ty.navTitle); Text(Dates.monthShort(day.monthValue), style = Ty.hour, color = Tok.text3) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            these.groupBy { it.came }.toSortedMap(compareBy { listOf(Came.ABSENT, Came.EXCUSED, Came.LATE, Came.AWAY, Came.PRESENT).indexOf(it) }).forEach { (c, l) ->
                Row {
                    Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(color(c)))
                    Column(Modifier.padding(start = 10.dp)) { Text(word(c) + if (l.size > 1) " ×${l.size}" else "", style = Ty.rowStrong); Text(l.sortedBy { it.lessonNo }.joinToString(", ") { d.subject(it.subjectId) }, style = Ty.footnote, color = Tok.text2) }
                }
            }
        }
    }
}
