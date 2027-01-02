@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.school

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.MoreToggle
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.bottomClearance
import io.github.eapzzz.tend.ui.draft
import io.github.eapzzz.tend.ui.mini.MiniHeader
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.mini.StatusShade
import io.github.eapzzz.tend.ui.mini.card
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rise
import io.github.eapzzz.tend.ui.segment
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Pl
import tend.core.School
import tend.core.school.Diary
import tend.core.school.TestAhead
import tend.core.school.Tests
import tend.core.school.Timetable
import tend.core.school.Twist
import tend.core.school.hhmm

@Composable
fun TodayPlace(nav: MiniNav, st: SchoolState, d: Diary) {
    val source = LocalUi.current.data.school
    val state by source.state.collectAsStateWithLifecycle()
    val news by source.news.collectAsStateWithLifecycle()
    val today = Dates.today()
    val now by clock()
    // After the last lesson, and on a free day, the next school day is what matters.
    val first = remember(d, today) {
        val left = d.held(today.toKotlinLocalDate()).any { School.minutes(hhmm(it.hourTo)!!) > java.time.LocalTime.now().let { t -> t.hour * 60 + t.minute } }
        if (left) today else (1L..10L).map(today::plusDays).firstOrNull { d.held(it.toKotlinLocalDate()).isNotEmpty() } ?: today
    }
    val opened = rememberSaveable { System.currentTimeMillis() }
    val ahead = remember(d, today) { ahead(d, today) }
    var all by rememberSaveable { mutableStateOf(false) }
    var line by remember { mutableStateOf<Rect?>(null) }
    val list = rememberLazyListState()
    // A lesson somebody was sent to is not left above the edge.
    LaunchedEffect(st.day) { if (st.day != null && list.firstVisibleItemIndex > 2) list.animateScrollToItem(2) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), list) {
            item(key = "head") {
                MiniHeader(nav, "Szkoła", null, first = true) {
                    SyncButton(state.running) { source.refresh() }
                    RoundButton("settings", 44.dp, label = "Ustawienia szkoły") { st.open(Level.Options) }
                }
            }
            item(key = "pulse") {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Pulse(news, state.running, state.at, Modifier.padding(top = 4.dp).onGloballyPositioned { if (!st.news) line = it.boundsInRoot() }.graphicsLayer { alpha = if (st.news) 0f else 1f }) { st.news = true }
                    Trouble(state.error.takeIf { !state.running })
                }
            }
            item(key = "plan") { Box(Modifier.rise(1, opened)) { Timetables(d, st.day ?: first, today, now, st) } }
            if (ahead.isNotEmpty()) {
                item(key = "ahead") { SectionLabel("Przed tobą", Modifier.padding(horizontal = 18.dp).padding(top = 8.dp)) }
                val shown = if (all) ahead else ahead.take(4)
                itemsIndexed(shown, key = { _, x -> "a${x.first}" }) { i, (day, things) -> Ahead(day, things, today, segment(i, shown.size), Modifier.animateItem(placementSpec = Motion.spatial()).rise(2 + i, opened), st) }
                if (ahead.size > 4) item(key = "more") { MoreToggle(if (all) "Mniej" else "Jeszcze ${Pl.days((ahead.size - 4).toLong())}", all, null, Modifier.animateItem().padding(horizontal = 16.dp)) { all = !all } }
            }
            bottomClearance()
        }
        Changelog(line, news, d, st, state.running, state.at)
    }
}

@Composable
private fun Trouble(error: String?) = AnimatedVisibility(error != null, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
    val last = remember { mutableStateOf(error) }
    if (error != null) last.value = error
    val orange = Tok.palette("orange")
    Row(Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tones.container(orange)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(if (last.value == "offline") "cloud_off" else "sync_problem", size = 24.dp, tint = Tones.onContainer(orange))
        Text(trouble(last.value.orEmpty()), style = Ty.footnote, color = Tones.onContainer(orange), modifier = Modifier.padding(start = 14.dp))
    }
}

// ---------------------------------------------------------------- what waits

/** One thing that waits. [key] is the card it opens from, [go] where a tap leads. */
private class Waits(val title: String, val text: String, val color: Color, val test: TestAhead? = null, val go: (SchoolState) -> Unit)

/** Tests, changes, trips, homework and days off, by day. Ordinary days are not worth a line. */
private fun ahead(d: Diary, today: LocalDate): List<Pair<LocalDate, List<Waits>>> {
    val k = today.toKotlinLocalDate()
    val out = mutableListOf<Pair<LocalDate, Waits>>()
    fun java(x: kotlinx.datetime.LocalDate) = LocalDate.parse(x.toString())
    Tests.ahead(d, k).forEach { t -> out += java(t.date) to Waits("${t.kind}: ${d.subject(t.subjectId)}", t.about, TestColor, t) { it.open(Level.Test(t.id)) } }
    Timetable.changes(d, k, 8).forEach { c ->
        val day = java(c.date)
        c.blocks.forEach { b ->
            val no = b.numbers?.let { "$it. lekcja" } ?: hm(b.from)
            val text = when (b.twist) { Twist.SWAP -> listOfNotNull(no, b.instead?.let { "zamiast: ${d.subject(it)}" } ?: d.teacher(b.first.teacherId)).joinToString(", "); Twist.ROOM -> listOfNotNull(no, d.room(b.first.classroomId)?.let(School::room)).joinToString(", "); else -> no + (c.start?.let { ", zaczynasz o ${hm(it)}" } ?: c.end?.let { ", kończysz o ${hm(it)}" } ?: "") }
            out += day to Waits("${b.twist!!.word}: ${d.subject(b.subjectId)}", text, b.twist!!.color) { it.day = day; it.lesson = b.from; it.week = false }
        }
    }
    val far = today.plusDays(30)
    d.homeworks.forEach { a -> val x = day(a.date); if (x != null && x >= today && x <= far && !Tests.isTest(d, a)) out += x to Waits(d.homeworkCategories[a.categoryId] ?: "Terminarz", a.content.trim(), Tok.tertiary) { it.day = x; it.lesson = null; it.week = false } }
    d.homeworkAssignments.forEach { h -> val x = day(h.dueDate); if (x != null && x >= today && x <= far) out += x to Waits("Do oddania: ${h.topic.trim()}", h.text.trim(), Tok.accent) { it.place = 3; it.inbox = 2 } }
    d.freeDays.forEach { f -> val x = day(f.dateFrom); if (x != null && f.wholeDay && x > today && x <= far) out += x to Waits(f.name.trim().trimEnd('.').ifBlank { "Wolne" }, day(f.dateTo)?.takeIf { it > x }?.let { "wolne do ${Dates.dayMonth(it)}" } ?: "wolne", Tok.palette("leaf")) { it.day = x; it.lesson = null; it.week = false } }
    return out.groupBy({ it.first }, { it.second }).toSortedMap().toList()
}

/** A day that is not like the others, and how many days away it is. */
@Composable
private fun Ahead(day: LocalDate, things: List<Waits>, today: LocalDate, shape: RoundedCornerShape, modifier: Modifier, st: SchoolState) {
    val left = ChronoUnit.DAYS.between(today, day)
    Row(modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(shape).background(Tok.card).padding(vertical = 6.dp)) {
        Column(Modifier.width(78.dp).padding(top = 7.dp, bottom = 7.dp).semantics(mergeDescendants = true) { contentDescription = "${until(day, today)}, ${Dates.long(day)}" }, horizontalAlignment = Alignment.CenterHorizontally) {
            if (left < 2) Text(if (left == 0L) "dziś" else "jutro", style = Ty.navTitle.copy(fontSize = 20.sp), color = Tok.accent)
            else { Text("$left", style = Ty.number.copy(lineHeight = 34.sp), color = Tok.text); Text("dni", style = Ty.hour, color = Tok.text2) }
            Text(Dates.dayShort(day).substringBefore(' ') + " ${day.dayOfMonth}.${day.monthValue.toString().padStart(2, '0')}", style = Ty.hour, color = Tok.text3, modifier = Modifier.padding(top = 3.dp))
        }
        Column(Modifier.weight(1f)) {
            things.forEach { x ->
                Row((if (x.test != null) Modifier.seedCard("test/${x.test.id}", RoundedCornerShape(14.dp), Tok.card) else Modifier.clip(RoundedCornerShape(14.dp))).fillMaxWidth().clickable { x.go(st) }.then(if (x.test != null) Modifier.onCard() else Modifier).heightIn(min = 52.dp).padding(start = 2.dp, end = 12.dp, top = 7.dp, bottom = 7.dp)) {
                    Box(Modifier.padding(top = 3.dp, end = 11.dp).size(width = 5.dp, height = 30.dp).clip(CircleShape).background(x.color))
                    Column(Modifier.weight(1f)) { Text(x.title, style = Ty.rowStrong, maxLines = 2, overflow = TextOverflow.Ellipsis); if (x.text.isNotBlank()) Text(x.text, style = Ty.footnote, color = Tok.text2, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

/** Turns while Librus is being asked, and always finishes its circle. */
@Composable
private fun SyncButton(running: Boolean, onClick: () -> Unit) {
    val turn = remember { Animatable(0f) }
    LaunchedEffect(running) {
        while (running && !reducedMotionFlag) { turn.animateTo(360f, tween(850, easing = LinearEasing)); turn.snapTo(0f) }
        if (turn.value > 0f) { turn.animateTo(360f, tween(((360f - turn.value) * 2.3f).toInt(), easing = LinearEasing)); turn.snapTo(0f) }
    }
    Box(Modifier.graphicsLayer { rotationZ = turn.value }) { RoundButton("sync", 44.dp, label = if (running) "Sprawdzam Librusa" else "Sprawdź Librusa") { if (!running) onClick() } }
}

// ---------------------------------------------------------------- a test

@Composable
fun TestScreen(level: Level.Test, d: Diary, st: SchoolState) {
    val id = level.id
    val ui = LocalUi.current
    val t = remember(d, id) { Tests.all(d).firstOrNull { it.id == id } } ?: return LaunchedEffect(id) { st.back() }
    val today = Dates.today()
    val day = LocalDate.parse(t.date.toString())
    val look = Looks.of(d.subject(t.subjectId))
    val material = remember(d, t) { Tests.material(d, t) }
    val lessons = remember(d, t, today) { t.subjectId?.let { tend.core.school.Attendance.lessonsBefore(d, it, today.toKotlinLocalDate(), t.date) } ?: 0 }
    val opened = rememberSaveable { System.currentTimeMillis() }
    val list = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize(), list) {
        item(key = "head") {
            ColoredHead(look, level.card, d.subject(t.subjectId), st, over = t.kind) {
                Text((Dates.long(day) + (t.time?.let { ", $it" } ?: "")).replaceFirstChar(Char::uppercase), style = Ty.rowStrong, color = look.ink, modifier = Modifier.padding(top = 16.dp))
                val left = ChronoUnit.DAYS.between(today, day)
                Text(
                    when { left < 0 -> "Już za tobą"; left == 0L -> "To dzisiaj"; left == 1L -> "To jutro"; else -> "Za ${Pl.days(left)}" } + if (left > 0 && lessons > 0) ", po drodze ${lessonsWord(lessons)}" else "",
                    style = Ty.meta, color = look.ink.copy(alpha = 0.8f),
                )
                if (t.about.isNotBlank()) Text(t.about, style = Ty.row, color = look.ink, modifier = Modifier.padding(top = 14.dp))
            }
        }
        if (day > today) item(key = "plan") {
            io.github.eapzzz.tend.ui.PrimaryButton("Zaplanuj naukę", Modifier.padding(horizontal = 16.dp, vertical = 14.dp).rise(0, opened), glyph = "edit_calendar") {
                ui.add(draft(title = "Nauka: ${d.subject(t.subjectId)}").copy(
                    deadline = day.minusDays(1).toString(), link = "mini/school/test/$id",
                    notes = (listOf("${t.kind} ${Dates.dayMonth(day)}" + if (t.about.isBlank()) "" else ": ${t.about}") + material.topics.map { "• ${it.topic}" }).joinToString("\n"),
                ))
            }
        }
        item(key = "label") {
            SectionLabel("Co powtórzyć", Modifier.padding(horizontal = 18.dp))
            Text(
                when {
                    material.topics.isEmpty() -> "Nauczyciel nie wpisał jeszcze tematów od ostatniego sprawdzianu."
                    material.since != null -> "Tematy od poprzedniego sprawdzianu, ${Dates.dayMonth(LocalDate.parse(material.since.toString()))}"
                    else -> "Tematy z tego roku, bo to pierwszy sprawdzian z tego przedmiotu"
                }, style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(start = 26.dp, end = 26.dp, bottom = 10.dp),
            )
        }
        itemsIndexed(material.topics, key = { i, _ -> "t$i" }) { i, x ->
            Row(Modifier.rise(1 + i, opened).padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(segment(i, material.topics.size)).background(Tok.card).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(x.topic, style = Ty.row)
                    Text(x.dates.joinToString(", ") { Dates.dayShort(LocalDate.parse(it.toString())) + "." + it.toString().substring(5, 7) }, style = Ty.footnote, color = Tok.text3)
                }
                if (x.missed) Tag("Nie było cię", Tok.palette("orange"), Modifier.padding(start = 10.dp))
            }
        }
        if (material.more > 0) item(key = "more") { Text("i jeszcze ${material.more} wcześniejszych", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(start = 26.dp, top = 8.dp)) }
        bottomClearance()
    }
    val gone by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    StatusShade(gone)
}
