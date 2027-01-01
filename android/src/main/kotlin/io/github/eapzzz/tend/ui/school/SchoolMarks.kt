@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package io.github.eapzzz.tend.ui.school

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.EmptyState
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Pill
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.bottomClearance
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.onTone
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.ui.rise
import io.github.eapzzz.tend.ui.segment
import java.time.LocalDate
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Pl
import tend.core.school.Attendance
import tend.core.school.Diary
import tend.core.school.DiaryNews
import tend.core.school.Mark
import tend.core.school.Marks
import tend.core.school.SubjectMarks
import tend.core.school.Sums
import tend.core.school.Tests

@Composable
fun MarksPlace(nav: MiniNav, st: SchoolState, d: Diary) {
    val prefs by LocalUi.current.data.school.prefs.collectAsStateWithLifecycle()
    val today = Dates.today().toKotlinLocalDate()
    if (!st.semesterSet) { st.semester = Marks.semester(d, today); st.semesterSet = true }
    val subjects = remember(d, st.semester, prefs.thresholds, today) { Marks.subjects(d, today, st.semester, prefs.thresholds) }
    val card = Marks.reportCard(subjects)
    val opened = rememberSaveable { System.currentTimeMillis() }
    val sorts = listOf("Alfabetycznie", "Od najniższej", "Ostatnie")
    var sort by remember { mutableStateOf(0) }
    val order = when (sort) { 1 -> subjects.sortedBy { it.average ?: 9.0 }; 2 -> subjects.sortedByDescending { it.marks.firstOrNull()?.addDate ?: "" }; else -> subjects }
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "head") { SchoolHeader(nav, "Oceny", null) { RoundButton("sort", 44.dp, label = "Kolejność: ${sorts[sort]}") { sort = (sort + 1) % sorts.size } } }
        item(key = "term") { Choice(listOf("1. półrocze", "2. półrocze", "Cały rok"), when (st.semester) { 1 -> 0; 2 -> 1; else -> 2 }, Modifier.padding(horizontal = 16.dp)) { st.semester = listOf(1, 2, null)[it] } }
        if (subjects.isEmpty()) item(key = "none") { EmptyState("workspace_premium", "Jeszcze nic", "Pierwsze oceny z tego okresu pojawią się tutaj same.") }
        else {
            item(key = "card") { ReportCard(card, subjects, Modifier.rise(0, opened)) }
            item(key = "label") {
                SectionLabel("Przedmioty", Modifier.padding(horizontal = 18.dp)) { AnimatedContent(sorts[sort], transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) }, label = "sort") { Text(it, style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(end = 8.dp)) } }
            }
            itemsIndexed(order, key = { _, s -> s.id }) { i, s -> SubjectRow(s, d, segment(i, order.size), Modifier.animateItem(placementSpec = Motion.spatial()).rise(i + 1, opened)) { st.open(Level.Subject(s.id)) } }
            val text = d.behaviourGrades.filter { st.semester == null || it.semester == null || it.semester == st.semester }.maxByOrNull { it.addDate ?: "" }
            if (text != null && text.display.isNotBlank()) item(key = "behaviour") {
                Row(Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Tok.card).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph("sentiment_satisfied", size = 26.dp, tint = Tok.accent)
                    Text("Zachowanie", style = Ty.rowStrong, modifier = Modifier.weight(1f).padding(start = 14.dp)); Text(text.name ?: text.display, style = Ty.rowStrong, color = Tok.text2)
                }
            }
        }
        bottomClearance()
    }
}

/** What the report card would look like today, and how far it is to the stripe for honours. */
@Composable
private fun ReportCard(card: Double?, subjects: List<SubjectMarks>, modifier: Modifier) {
    val honours = card != null && card >= Marks.HONOURS
    val fill by animateFloatAsState(((card ?: 1.0).toFloat() - 1f) / 5f, if (reducedMotionFlag) tween(0) else Motion.slowSpatial(), label = "fill")
    val low = subjects.filter { it.predicted == 1 }
    val falling = subjects.filter { it.falling && it.predicted != 1 }
    Column(modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.accentContainer).padding(20.dp)) {
        Text("Średnia na świadectwie", style = Ty.section, color = Tok.onAccentContainer.copy(alpha = 0.85f))
        Row(verticalAlignment = Alignment.Bottom) {
            RollingAverage(card, Ty.number.copy(fontSize = 54.sp, lineHeight = 60.sp, letterSpacing = (-2).sp), Tok.onAccentContainer)
            Text("gdyby dziś był koniec", style = Ty.footnote, color = Tok.onAccentContainer.copy(alpha = 0.75f), modifier = Modifier.padding(start = 12.dp, bottom = 12.dp))
        }
        Canvas(Modifier.padding(top = 10.dp).fillMaxWidth().height(18.dp)) {
            val r = size.height / 2
            val stripe = ((Marks.HONOURS - 1) / 5).toFloat() * size.width
            drawRoundRect(Tok.onAccentContainer.copy(alpha = 0.16f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
            drawRoundRect(Tok.accent, size = size.copy(width = (fill * size.width).coerceIn(size.height, size.width)), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r))
            drawLine(if (honours) Tok.onAccent else Tok.onAccentContainer, Offset(stripe, r * 0.5f), Offset(stripe, r * 1.5f), 3.dp.toPx(), StrokeCap.Round)
        }
        Text(
            when { card == null -> "Jeszcze nie ma z czego liczyć"; honours -> "Czerwony pasek w zasięgu, o ile zachowanie pozwoli"; else -> "Do czerwonego paska brakuje ${avg(Marks.HONOURS - card)}" },
            style = Ty.footnote, color = Tok.onAccentContainer, modifier = Modifier.padding(top = 10.dp),
        )
        if (low.isNotEmpty() || falling.isNotEmpty()) FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            low.forEach { Tag("${it.name}: zagrożenie", Tok.palette("red"), glyph = "warning") }
            falling.forEach { Tag("${it.name}: spada", Tok.palette("orange"), glyph = "trending_down") }
        }
    }
}

@Composable
private fun SubjectRow(s: SubjectMarks, d: Diary, shape: RoundedCornerShape, modifier: Modifier, onClick: () -> Unit) {
    val look = Looks.of(s.name)
    Row(
        modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).seedCard("subject/${s.id}", shape, Tok.card).fillMaxWidth().clickable(onClick = onClick).onCard().heightIn(min = 80.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SubjectBadge(look, 46.dp, Modifier.samePart("subject/${s.id}/icon"))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(s.name, style = Ty.rowStrong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.samePart("subject/${s.id}/name"))
            Row(Modifier.padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                s.marks.take(6).forEach { m -> MarkTile(m.value, Marks.number(m.value, d.gradingSystem), 26.dp, quiet = !Marks.counts(d, m), style = Ty.hour) }
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (s.falling) Glyph("trending_down", Modifier.padding(end = 4.dp), size = 18.dp, tint = Tok.palette("orange"), contentDescription = "spada")
                Text(avg(s.average), style = Ty.navTitle, color = markColor(s.average), modifier = Modifier.samePart("subject/${s.id}/avg"))
            }
            val word = s.given?.let { "ocena $it" } ?: s.proposed?.let { "proponowana $it" } ?: s.predicted?.let { "na $it" }
            if (word != null) Text(word, style = Ty.hour, color = if (s.given != null || s.proposed != null) Tok.accent else Tok.text3)
        }
    }
}

// ---------------------------------------------------------------- one subject

/** The coloured top of a screen that grew out of a card. */
@Composable
fun ColoredHead(look: SubjectLook, key: String, name: String, st: SchoolState, over: String? = null, under: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp)
    Column(Modifier.grownCard(key, shape, look.container).fillMaxWidth().onCard().statusBarsPadding().padding(start = 16.dp, end = 20.dp, top = 8.dp, bottom = 22.dp)) {
        RoundButton("arrow_back", 52.dp, bg = look.ink.copy(alpha = 0.14f), tint = look.ink, label = "Wstecz") { st.back() }
        // The same order as on the card, so nothing crosses anything on the way.
        Row(Modifier.padding(start = 4.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            SubjectBadge(look, 60.dp, Modifier.samePart("$key/icon"), strong = true)
            Column(Modifier.padding(start = 16.dp)) {
                if (over != null) Text(over, style = Ty.section, color = look.ink.copy(alpha = 0.8f))
                Text(name, style = Ty.editorTitle, color = look.ink, modifier = Modifier.samePart("$key/name"))
                if (under != null) Text(under, style = Ty.meta, color = look.ink.copy(alpha = 0.8f))
            }
        }
        Column(Modifier.padding(start = 6.dp), content = content)
    }
}

/** A plain top for the levels without a card behind them. */
@Composable
fun LevelHeader(title: String, st: SchoolState, actions: @Composable () -> Unit = {}) = Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 6.dp)) {
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) { RoundButton("arrow_back", 52.dp, label = "Wstecz") { st.back() }; Spacer(Modifier.weight(1f)); actions() }
    Text(title, style = Ty.largeTitle, modifier = Modifier.padding(start = 6.dp, top = 8.dp))
}

/** A mark that is only being tried out. */
private class Guess(val value: Int, val weight: Double) { val id = next++; companion object { private var next = 0 } }

@Composable
fun SubjectScreen(id: String, d: Diary, st: SchoolState) {
    val source = LocalUi.current.data.school
    val prefs by source.prefs.collectAsStateWithLifecycle()
    val today = Dates.today().toKotlinLocalDate()
    val name = d.subject(id)
    val look = Looks.of(name)
    val semester = if (st.semesterSet) st.semester else Marks.semester(d, today)
    val s = remember(d, id, semester, prefs.thresholds, today) { Marks.subjects(d, today, semester, prefs.thresholds).firstOrNull { it.id == id } }
    val guesses = remember(id) { mutableStateListOf<Guess>() }
    val sums = guesses.fold(s?.sums ?: Sums()) { a, g -> a.plus(g.value.toDouble(), g.weight) }
    val predicted = sums.average?.let { Marks.predicted(it, prefs.thresholds) }
    val history = remember(d, s) { s?.let { Marks.history(d, it.marks) }.orEmpty() }
    val records = remember(d, id, semester) { Attendance.records(d, semester).filter { it.subjectId == id } }
    val budget = remember(d, id, today) { Attendance.budget(d, today)?.firstOrNull { it.subjectId == id } }
    val tests = remember(d, id, today) { Tests.ahead(d, today).filter { it.subjectId == id } }
    val topics = remember(d, id) { d.lessonTopics.filter { it.subjectId == id && it.topic.isNotBlank() }.sortedByDescending { it.date ?: "" }.take(8) }
    val teacher = (s?.marks?.firstNotNullOfOrNull { it.teacherId } ?: d.timetable.values.flatten().firstOrNull { it.subjectId == id && !it.isSubstitution }?.teacherId)?.let(d::teacher)
    val opened = rememberSaveable { System.currentTimeMillis() }

    val list = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize(), list) {
        item(key = "head") {
            ColoredHead(look, "subject/$id", name, st, under = teacher) {
                if (s != null) Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    RollingAverage(sums.average, Ty.number.copy(fontSize = 54.sp, lineHeight = 58.sp, letterSpacing = (-2).sp), look.ink, Modifier.samePart("subject/$id/avg"))
                    Column(Modifier.padding(start = 16.dp)) {
                        AnimatedContent(s.given to (s.proposed to predicted), transitionSpec = { (fadeIn(tween(200)) + scaleIn(Motion.fastSpatial(), initialScale = 0.8f)) togetherWith fadeOut(tween(100)) }, label = "grade") { (given, rest) ->
                            val (proposed, p) = rest
                            Text(given?.let { "Ocena: $it" } ?: proposed?.let { "Proponowana: $it" } ?: p?.let { "Wychodzi $it" } ?: "Bez średniej", style = Ty.navTitle, color = look.ink)
                        }
                        Text(if (guesses.isNotEmpty()) "z tym, co na próbę" else if (s.given == null && s.proposed == null) gradeWord(predicted) else "ze średniej wychodzi ${predicted ?: "–"}", style = Ty.footnote, color = look.ink.copy(alpha = 0.8f))
                    }
                }
                if (history.size >= 2) Trend(history.map { it.second.toFloat() }, look, Modifier.padding(top = 16.dp))
            }
        }
        if (s != null) item(key = "try") { Simulator(s, sums, d, look, prefs.thresholds, prefs.goals[id], guesses, Modifier.rise(0, opened)) { g -> source.update { p -> p.copy(goals = if (g == null) p.goals - id else p.goals + (id to g)) } } }
        if (tests.isNotEmpty()) {
            item(key = "tests") { SectionLabel("Przed tobą", Modifier.padding(horizontal = 18.dp)) }
            itemsIndexed(tests, key = { _, t -> "test/${t.id}" }) { i, t ->
                Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(segment(i, tests.size)).background(Tok.card).clickable { st.open(Level.Test(t.id)) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph("quiz", size = 24.dp, tint = Tok.palette("coral"))
                    Column(Modifier.weight(1f).padding(start = 14.dp)) { Text(t.kind + ", " + near(LocalDate.parse(t.date.toString())), style = Ty.rowStrong); if (t.about.isNotBlank()) Text(t.about, style = Ty.footnote, color = Tok.text2, maxLines = 2) }
                    Glyph("chevron_right", size = 22.dp, tint = Tok.text3)
                }
            }
        }
        if (s != null && s.marks.isNotEmpty()) {
            item(key = "marks") { SectionLabel("Oceny", Modifier.padding(horizontal = 18.dp)) { Text("${s.marks.size}", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(end = 8.dp)) } }
            itemsIndexed(s.marks, key = { _, m -> "m/${m.id}" }) { i, m -> MarkRow(m, d, segment(i, s.marks.size), Modifier.rise(i + 2, opened)) }
        }
        val words = d.textGrades.filter { it.subjectId == id }.map { Triple(it.value, it.category, it.addDate ?: it.date) } + d.descriptiveGrades.filter { it.subjectId == id }.map { Triple(it.value, it.skill, it.addDate) } +
            d.pointGrades.filter { it.subjectId == id }.map { Triple(it.value + (it.maxPoints?.let { m -> " / ${DiaryNews.weight(m)}" } ?: ""), it.category, it.addDate) }
        if (words.isNotEmpty()) {
            item(key = "words") { SectionLabel("Oceny opisowe i punkty", Modifier.padding(horizontal = 18.dp)) }
            itemsIndexed(words, key = { i, _ -> "w$i" }) { i, (v, what, at) ->
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(segment(i, words.size)).background(Tok.card).padding(16.dp)) { Text(v, style = Ty.rowStrong); Text(listOfNotNull(what, day(at)?.let { near(it) }).joinToString(" · "), style = Ty.footnote, color = Tok.text2) }
            }
        }
        if (records.isNotEmpty() || budget != null) item(key = "came") {
            SectionLabel("Obecność", Modifier.padding(horizontal = 18.dp))
            val t = Attendance.tally(records)
            Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Tok.card).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t.share?.let { "${(it * 100).toInt()}%" } ?: "–", style = Ty.number, color = look.color)
                Column(Modifier.padding(start = 18.dp)) {
                    if (budget != null) Text(if (budget.left >= 0) "Możesz opuścić jeszcze ${budget.left}" else "Ponad połowa opuszczona", style = Ty.rowStrong, color = if (budget.left <= 3) Tok.palette("orange") else Tok.text)
                    Text("opuszczone ${t.absent} z ${t.held}" + if (t.late > 0) ", spóźnienia: ${t.late}" else "", style = Ty.footnote, color = Tok.text2)
                }
            }
        }
        if (topics.isNotEmpty()) {
            item(key = "topics") { SectionLabel("Ostatnie tematy", Modifier.padding(horizontal = 18.dp)) }
            itemsIndexed(topics, key = { _, t -> "topic/${t.id}" }) { i, t ->
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(segment(i, topics.size)).background(Tok.card).padding(horizontal = 16.dp, vertical = 12.dp)) { Text(t.topic, style = Ty.row); day(t.date)?.let { Text(near(it), style = Ty.footnote, color = Tok.text3) } }
            }
        }
        bottomClearance()
    }
    val gone by remember { derivedStateOf { list.firstVisibleItemIndex > 0 } }
    StatusShade(gone)
}

/** The average after every mark. The line draws itself once, then rests. */
@Composable
private fun Trend(values: List<Float>, look: SubjectLook, modifier: Modifier) {
    val drawn = drawnOnce(900, 220)
    Canvas(modifier.fillMaxWidth().height(84.dp).semantics { contentDescription = "Średnia od ${avg(values.first().toDouble())} do ${avg(values.last().toDouble())}" }) {
        val lo = (values.min() - 0.25f).coerceAtLeast(1f); val hi = (values.max() + 0.25f).coerceAtMost(6.2f)
        val pad = 7.dp.toPx()
        fun at(i: Int) = Offset(pad + (size.width - 2 * pad) * i / (values.size - 1), pad + (size.height - 2 * pad) * (1 - (values[i] - lo) / (hi - lo)))
        val line = Path().apply {
            moveTo(at(0).x, at(0).y)
            for (i in 1 until values.size) { val a = at(i - 1); val b = at(i); val m = (a.x + b.x) / 2; cubicTo(m, a.y, m, b.y, b.x, b.y) }
        }
        clipRect(right = size.width * drawn) {
            val under = Path().apply { addPath(line); lineTo(at(values.size - 1).x, size.height); lineTo(at(0).x, size.height); close() }
            drawPath(under, Brush.verticalGradient(listOf(look.color.copy(alpha = 0.34f), look.color.copy(alpha = 0f))))
            drawPath(line, look.color, style = Stroke(3.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        val end = at(values.size - 1)
        val pop = ((drawn - 0.85f) / 0.15f).coerceIn(0f, 1f)
        drawCircle(look.container, 8.dp.toPx() * pop, end); drawCircle(look.ink, 5.dp.toPx() * pop, end)
    }
}

/** "A gdyby": tap marks to see the average move, and read what is missing to the goal. */
@Composable
private fun Simulator(s: SubjectMarks, sums: Sums, d: Diary, look: SubjectLook, thresholds: List<Double>, goal: Int?, guesses: MutableList<Guess>, modifier: Modifier, onGoal: (Int?) -> Unit) {
    val haptics = rememberHaptics()
    val weights = remember(s, d) { (s.marks.filter { Marks.counts(d, it) }.map { Marks.weight(d, it) } + 1.0).filter { it > 0 }.distinct().sorted() }
    var weight by remember(s.id) { mutableStateOf(weights.last()) }
    Column(modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).animateContentSize(Motion.spatial()).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("A gdyby…", style = Ty.navTitle, modifier = Modifier.weight(1f))
            AnimatedVisibility(guesses.isNotEmpty(), enter = fadeIn() + scaleIn(Motion.fastSpatial()), exit = fadeOut(tween(90))) { Text("Wyczyść", style = Ty.chip, color = Tok.accent, modifier = Modifier.clip(CircleShape).clickable { haptics.click(); guesses.clear() }.padding(horizontal = 12.dp, vertical = 8.dp)) }
        }
        Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MARK_VALUES.forEach { (v, n) ->
                val c = markColor(n)
                Box(Modifier.weight(1f).aspectRatio(0.92f).card(Tones.container(c), RoundedCornerShape(16.dp)) { guesses.add(Guess(v, weight)) }, contentAlignment = Alignment.Center) { Text("$v", style = Ty.navTitle, color = Tones.onContainer(c)) }
            }
        }
        if (weights.size > 1) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("waga", style = Ty.footnote, color = Tok.text2, modifier = Modifier.padding(end = 4.dp))
            weights.takeLast(6).forEach { w -> Pill(DiaryNews.weight(w), selected = w == weight) { haptics.tick(); weight = w } }
        }
        if (guesses.isNotEmpty()) FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            guesses.toList().forEach { g ->
                key(g.id) {
                    val pop = remember { Animatable(0.5f) }
                    LaunchedEffect(Unit) { pop.animateTo(1f, Motion.fastSpatial()) }
                    Row(
                        Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value }.clip(CircleShape).background(Tones.container(markColor(g.value.toDouble()))).clickable(onClickLabel = "Usuń") { haptics.tick(); guesses.remove(g) }.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { val ink = Tones.onContainer(markColor(g.value.toDouble())); Text("${g.value}", style = Ty.chip, color = ink); Text(" ×${DiaryNews.weight(g.weight)}", style = Ty.hour, color = ink.copy(alpha = 0.75f)); Glyph("close", Modifier.padding(start = 4.dp), size = 16.dp, tint = ink) }
                }
            }
        }
        Box(Modifier.padding(vertical = 16.dp).fillMaxWidth().height(2.dp).background(Tok.bgTop))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Mój cel", style = Ty.rowStrong, modifier = Modifier.weight(1f))
            (2..6).forEach { g ->
                val on = g == goal
                val bg by animateColorAsState(if (on) look.color else Tok.control, Motion.effect(), label = "goal")
                val round by animateFloatAsState(if (on) 0.5f else 0.3f, Motion.fastSpatial(), label = "round")
                Box(Modifier.padding(start = 6.dp).size(40.dp).clip(RoundedCornerShape((round * 100).toInt().coerceIn(0, 50))).background(bg).clickable { haptics.tick(); onGoal(if (on) null else g) }, contentAlignment = Alignment.Center) { Text("$g", style = Ty.chip, color = if (on) look.color.onTone else Tok.text) }
            }
        }
        if (goal != null) {
            val target = thresholds[goal - 2]
            val way = Marks.wayTo(sums, target, weight)
            val there = sums.average?.let { it + 1e-9 >= target } == true
            val spare = if (there) Marks.onesTo(sums, target, weight) else null
            AnimatedContent(
                when {
                    there -> "Masz $goal" + (spare?.let { ". Dopiero ${times(it, 1)} z wagą ${DiaryNews.weight(weight)} by ją zabrała".let { t -> if (spare > 1) t.replace("zabrała", "zabrały") else t } } ?: "")
                    way == null -> "Samymi szóstkami z wagą ${DiaryNews.weight(weight)} tam nie dojdziesz"
                    else -> "Na $goal wystarczy ${times(way.count, way.value)} z wagą ${DiaryNews.weight(weight)}".let { if (way.count > 1) it.replace("wystarczy", "potrzeba") else it }
                }, Modifier.padding(top = 12.dp), transitionSpec = { fadeIn(tween(200, 50)) togetherWith fadeOut(tween(100)) }, label = "way",
            ) { Text(it, style = Ty.row, color = Tok.text) }
            Text("Próg na $goal to ${avg(target)}. Zmienisz go w ustawieniach szkoły.", style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

private val once = listOf("", "jedynka", "dwójka", "trójka", "czwórka", "piątka", "szóstka")
private val few = listOf("", "jedynki", "dwójki", "trójki", "czwórki", "piątki", "szóstki")
private val many = listOf("", "jedynek", "dwójek", "trójek", "czwórek", "piątek", "szóstek")
private val counts = listOf("", "jedna", "dwie", "trzy", "cztery")
private fun times(n: Int, v: Int) = (counts.getOrNull(n) ?: "$n") + " " + Pl.plural(n.toLong(), once[v], few[v], many[v])

@Composable
private fun MarkRow(m: Mark, d: Diary, shape: RoundedCornerShape, modifier: Modifier) {
    val kind = d.gradeCategories[m.categoryId]
    val counts = Marks.counts(d, m)
    val better = d.grades.firstOrNull { it.improvesId == m.id }
    val was = m.improvesId?.let { i -> d.grades.firstOrNull { it.id == i } }
    Row(modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(shape).background(Tok.card).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        MarkTile(m.value, Marks.number(m.value, d.gradingSystem), 48.dp, quiet = !counts, style = Ty.navTitle)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(kind?.name ?: "Ocena", style = Ty.rowStrong)
            m.comments.forEach { Text(it.trim(), style = Ty.meta, color = Tok.text2) }
            Text(
                listOfNotNull(day(m.addDate)?.let { near(it) }, if (counts) "waga ${DiaryNews.weight(Marks.weight(d, m))}" else "nie liczy się do średniej", was?.let { "poprawa z ${it.value}" }, better?.let { "poprawiona na ${it.value}" }).joinToString(" · "),
                style = Ty.footnote, color = Tok.text3,
            )
        }
    }
}
