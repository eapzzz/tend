@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui.school

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.ProgressRing
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.SectionLabel
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.bottomClearance
import io.github.eapzzz.tend.ui.draft
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.onTone
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.rememberHaptics
import io.github.eapzzz.tend.ui.rise
import io.github.eapzzz.tend.ui.segment
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Pl
import tend.core.School
import tend.core.school.Diary
import tend.core.school.DiaryLesson
import tend.core.school.News
import tend.core.school.NewsKind
import tend.core.school.TestAhead
import tend.core.school.Tests
import tend.core.school.hhmm
import io.github.eapzzz.tend.ui.mini.StatusShade
import io.github.eapzzz.tend.ui.mini.card
import io.github.eapzzz.tend.ui.mini.MiniHeader

private fun LocalDate.monday() = minusDays((dayOfWeek.value - 1).toLong())
private val DiaryLesson.from get() = School.minutes(hhmm(hourFrom) ?: "00:00")
private val DiaryLesson.to get() = School.minutes(hhmm(hourTo) ?: "00:00")

@Composable
fun TodayPlace(nav: MiniNav, st: SchoolState, d: Diary) {
    val ui = LocalUi.current
    val source = ui.data.school
    val state by source.state.collectAsStateWithLifecycle()
    val news by source.news.collectAsStateWithLifecycle()
    val today = Dates.today()
    val now by clock()
    // After the last lesson, and on a free day, the next school day is what matters.
    val first = remember(d, today) {
        val left = d.held(today.toKotlinLocalDate()).any { it.to > java.time.LocalTime.now().let { t -> t.hour * 60 + t.minute } }
        if (left) today else (1L..10L).map(today::plusDays).firstOrNull { d.held(it.toKotlinLocalDate()).isNotEmpty() } ?: today
    }
    val day = st.day ?: first
    val opened = rememberSaveable { System.currentTimeMillis() }
    val tests = remember(d, today) { Tests.ahead(d, today.toKotlinLocalDate()) }

    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "head") {
            val who = listOfNotNull(d.me.displayName.takeIf { it.isNotBlank() }, d.schoolClass?.displayName?.takeIf { it.isNotBlank() }).joinToString(" · ")
            MiniHeader(nav, "Szkoła", who.ifBlank { null }, first = true) {
                SyncButton(state.running) { source.refresh() }
                RoundButton("settings", 44.dp, label = "Ustawienia szkoły") { st.open(Level.Options) }
            }
        }
        item(key = "state") { StateLine(state.running, state.at, state.error) }
        item(key = "week") { WeekStrip(d, day, today) { st.day = it } }
        item(key = "now") {
            AnimatedVisibility(day == today && d.held(today.toKotlinLocalDate()).isNotEmpty(), enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
                NowCard(d, today, now, Modifier.rise(1, opened)) { id -> st.open(Level.Subject(id)) }
            }
        }
        item(key = "day") {
            AnimatedContent(
                day, Modifier.rise(2, opened),
                transitionSpec = {
                    val side = if (targetState > initialState) 1 else -1
                    if (reducedMotionFlag) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                    else (slideInHorizontally(Motion.spatial()) { side * it / 5 } + fadeIn(tween(200, 60))) togetherWith (slideOutHorizontally(Motion.spatial()) { -side * it / 5 } + fadeOut(tween(110)))
                }, label = "day",
            ) { shown -> DayLessons(d, shown, today, now, st) }
        }
        if (tests.isNotEmpty()) {
            item(key = "tests") { SectionLabel("Sprawdziany i kartkówki", Modifier.padding(horizontal = 18.dp)) }
            item(key = "testRow") {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(tests.take(12), key = { it.id }) { t -> TestCard(t, d, today) { st.open(Level.Test(t.id)) } }
                }
            }
        }
        if (news.isNotEmpty()) {
            item(key = "news") {
                SectionLabel("Co nowego", Modifier.padding(horizontal = 18.dp)) {
                    if (news.size > 5) Text("Wszystko", style = Ty.chip, color = Tok.accent, modifier = Modifier.clip(CircleShape).clickable { st.open(Level.AllNews) }.padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            val some = news.take(5)
            itemsIndexed(some, key = { _, n -> n.id }) { i, n -> NewsRow(n, d, segment(i, some.size), Modifier.animateItem().rise(4 + i, opened)) { if (!show(n, st, d)) st.open(Level.AllNews) } }
        }
        bottomClearance()
    }
    // What was in front of the eyes for a moment counts as seen; the dot fades on the next visit.
    LaunchedEffect(news) { delay(2500); news.take(5).filter { !it.seen }.map { it.id }.let { source.seen(it); clearNotes(ui, it) } }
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

@Composable
private fun StateLine(running: Boolean, at: Long?, error: String?) {
    var text by remember { mutableStateOf("") }
    LaunchedEffect(running, at, error) { while (true) { text = if (running) "Sprawdzam…" else at?.let { "Sprawdzone ${Dates.relativeTime(it)}" } ?: ""; delay(20_000) } }
    Column {
        AnimatedContent(text, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "state") { Text(it, style = Ty.footnote, color = Tok.text3, modifier = Modifier.padding(start = 22.dp, bottom = 10.dp)) }
        AnimatedVisibility(error != null && !running, enter = expandVertically(Motion.spatial()) + fadeIn(), exit = shrinkVertically(Motion.spatial()) + fadeOut()) {
            val last = remember { mutableStateOf(error) }
            if (error != null) last.value = error
            Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tones.container(Tok.palette("orange"))).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(if (last.value == "offline") "cloud_off" else "sync_problem", size = 24.dp, tint = Tones.onContainer(Tok.palette("orange")))
                Text(trouble(last.value.orEmpty()), style = Ty.footnote, color = Tones.onContainer(Tok.palette("orange")), modifier = Modifier.padding(start = 14.dp))
            }
        }
    }
}

/** Weeks to swipe through. The chosen day blooms into a cookie; dots say how many tests wait there. */
@Composable
private fun WeekStrip(d: Diary, day: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    val ui = LocalUi.current
    val origin = remember(today) { today.monday().minusWeeks(BACK.toLong()) }
    val pager = rememberPagerState(initialPage = ChronoUnit.WEEKS.between(origin, day.monday()).toInt().coerceIn(0, WEEKS - 1)) { WEEKS }
    val haptics = rememberHaptics()
    LaunchedEffect(day) { val p = ChronoUnit.WEEKS.between(origin, day.monday()).toInt(); if (p in 0 until WEEKS && p != pager.currentPage) pager.animateScrollToPage(p) }
    // A week nobody has looked at yet is fetched when it comes to rest.
    val asked = remember { HashSet<LocalDate>() }
    LaunchedEffect(pager.settledPage) {
        val monday = origin.plusWeeks(pager.settledPage.toLong())
        if ((0L..4L).none { monday.plusDays(it).toString() in d.timetable } && asked.add(monday)) ui.launch { runCatching { ui.data.school.week(monday.toKotlinLocalDate()) } }
    }
    val tests = remember(d) { Tests.all(d).groupingBy { it.date.toString() }.eachCount() }
    HorizontalPager(pager, Modifier.fillMaxWidth().padding(bottom = 14.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { page ->
        val monday = origin.plusWeeks(page.toLong())
        val days = (0L..6L).map(monday::plusDays).filter { it.dayOfWeek < DayOfWeek.SATURDAY || d.lessons(it.toKotlinLocalDate()).isNotEmpty() }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEach { x ->
                val on = x == day
                val free = d.freeDay(x.toKotlinLocalDate()) != null || d.timetable[x.toString()]?.isEmpty() == true
                DayDot(x, on, x == today, free, tests[x.toString()] ?: 0, Modifier.weight(1f)) { if (!on) haptics.tick(); onPick(x) }
            }
        }
    }
}
private const val BACK = 5
private const val WEEKS = 11

@Composable
private fun DayDot(x: LocalDate, on: Boolean, today: Boolean, free: Boolean, tests: Int, modifier: Modifier, onClick: () -> Unit) {
    val bloom by animateFloatAsState(if (on) 1f else 0f, Motion.fastSpatial(), label = "bloom")
    val bg by animateColorAsState(if (on) Tok.accent else if (today) Tok.accentContainer else Tok.control.copy(alpha = if (free) 0.35f else 1f), Motion.effect(), label = "bg")
    val fg by animateColorAsState(if (on) Tok.onAccent else if (free) Tok.text3 else Tok.text, Motion.effect(), label = "fg")
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick).semantics { selected = on; contentDescription = Dates.long(x) + if (tests > 0) ", sprawdziany: $tests" else "" }.padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(Dates.dayShort(x).substringBefore(' '), style = Ty.weekday, color = if (on || today) Tok.accent else Tok.text3)
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier.size(48.dp).graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else 40f * bloom; val s = 0.92f + 0.08f * bloom; scaleX = s; scaleY = s }.drawBehind {
                val path = morph.toPath(bloom.coerceIn(0f, 1f))
                path.transform(Matrix().apply { scale(size.width, size.height) })
                drawPath(path, bg)
            },
            contentAlignment = Alignment.Center,
        ) { Text("${x.dayOfMonth}", style = Ty.dayNumber, color = fg, modifier = Modifier.graphicsLayer { rotationZ = if (reducedMotionFlag) 0f else -40f * bloom }) }
        Row(Modifier.height(12.dp).padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(tests.coerceAtMost(3)) { Box(Modifier.size(5.dp).clip(CircleShape).background(Tok.palette("coral"))) } }
    }
}

/** What is going on right now: a lesson, a break, the time before or after. */
private sealed interface Moment {
    data class Before(val next: DiaryLesson) : Moment
    data class During(val l: DiaryLesson, val next: DiaryLesson?) : Moment
    data class Break(val from: Int, val next: DiaryLesson) : Moment
    data object After : Moment
}

private fun moment(held: List<DiaryLesson>, now: Int): Moment {
    val on = held.firstOrNull { now >= it.from && now < it.to }
    val next = held.firstOrNull { it.from > now }
    return when {
        on != null -> Moment.During(on, next)
        next == null -> Moment.After
        now < held.first().from -> Moment.Before(next)
        else -> Moment.Break(held.last { it.to <= now }.to, next)
    }
}

@Composable
private fun NowCard(d: Diary, today: LocalDate, now: Int, modifier: Modifier, onSubject: (String) -> Unit) {
    val held = d.held(today.toKotlinLocalDate())
    val m = moment(held, now)
    val look = when (m) { is Moment.During -> Looks.of(d.subject(m.l.subjectId)); is Moment.Before -> Looks.of(d.subject(m.next.subjectId)); is Moment.Break -> Looks.of(d.subject(m.next.subjectId)); Moment.After -> null }
    val color by animateColorAsState(look?.container ?: Tok.card, Motion.slowEffect(), label = "now")
    val ink = look?.ink ?: Tok.text
    val subject = when (m) { is Moment.During -> m.l.subjectId; is Moment.Before -> m.next.subjectId; is Moment.Break -> m.next.subjectId; Moment.After -> null }
    AnimatedContent(
        m, modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp).card(color, RoundedCornerShape(28.dp), subject?.let { { onSubject(it) } }),
        contentKey = { when (it) { is Moment.During -> "d${it.l.from}"; is Moment.Before -> "b"; is Moment.Break -> "p${it.from}"; Moment.After -> "a" } },
        transitionSpec = { fadeIn(tween(260, 80)) togetherWith fadeOut(tween(120)) }, label = "moment",
    ) { x ->
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            when (x) {
                is Moment.During -> {
                    Ring((now - x.l.from) / (x.l.to - x.l.from).toFloat(), x.l.to - now, look!!)
                    Words(x.l, d, "Teraz", ink, x.next?.let { "Potem ${d.subject(it.subjectId)}" + (d.room(it.classroomId)?.let { r -> ", ${School.room(r)}" } ?: "") } ?: "Ostatnia lekcja")
                }
                is Moment.Break -> {
                    Ring((now - x.from) / (x.next.from - x.from).coerceAtLeast(1).toFloat(), x.next.from - now, look!!)
                    Words(x.next, d, "Przerwa, zaraz", ink, "Zaczyna się o ${hhmm(x.next.hourFrom)}")
                }
                is Moment.Before -> {
                    SubjectBadge(look!!, 72.dp, strong = true)
                    val wait = x.next.from - now
                    Words(x.next, d, "Zaczynasz o ${hhmm(x.next.hourFrom)}", ink, (if (wait <= 180) "Za ${Pl.minutes(wait)}, " else "") + "koniec o ${hhmm(held.last().hourTo)}")
                }
                Moment.After -> {
                    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.fillMaxSize().clip(MaterialShapes.Sunny.toShape()).background(Tok.tertiaryContainer)); Glyph("celebration", size = 30.dp, tint = Tok.onTertiaryContainer)
                    }
                    Column(Modifier.padding(start = 16.dp)) { Text("Koniec na dziś", style = Ty.navTitle); Text("${lessonsWord(held.size)} za tobą", style = Ty.meta, color = Tok.text2) }
                }
            }
        }
    }
}

fun lessonsWord(n: Int) = "$n ${Pl.plural(n.toLong(), "lekcja", "lekcje", "lekcji")}"

@Composable
private fun Ring(part: Float, left: Int, look: SubjectLook) = ProgressRing(part, look.color, Modifier.size(76.dp), stroke = 8.dp, track = look.ink.copy(alpha = 0.16f)) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(left, transitionSpec = { (fadeIn(tween(200)) + androidx.compose.animation.slideInVertically(Motion.spatial()) { -it / 2 }) togetherWith (fadeOut(tween(120)) + androidx.compose.animation.slideOutVertically(Motion.spatial()) { it / 2 }) }, label = "left") { Text("$it", style = Ty.navTitle.copy(lineHeight = Ty.navTitle.fontSize), color = look.ink) }
        Text("min", style = Ty.hour, color = look.ink.copy(alpha = 0.75f))
    }
}

@Composable
private fun Words(l: DiaryLesson, d: Diary, over: String, ink: Color, under: String) = Column(Modifier.padding(start = 18.dp)) {
    Text(over, style = Ty.weekday, color = ink.copy(alpha = 0.8f))
    Text(d.subject(l.subjectId), style = Ty.navTitle, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
    d.room(l.classroomId)?.let { Text(School.room(it).replaceFirstChar(Char::uppercase), style = Ty.rowStrong, color = ink) }
    Text(under, style = Ty.footnote, color = ink.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp), maxLines = 2)
}

@Composable
private fun DayLessons(d: Diary, day: LocalDate, today: LocalDate, now: Int, st: SchoolState) {
    val k = day.toKotlinLocalDate()
    val lessons = remember(d, day) { d.lessons(k).filter { it.hourFrom != null } }
    val tests = remember(d, day) { Tests.on(d, k) }
    val others = remember(d, day) { d.homeworks.filter { it.date?.take(10) == day.toString() && !Tests.isTest(d, it) } }
    val due = remember(d, day) { d.homeworkAssignments.filter { it.dueDate?.take(10) == day.toString() } }
    val held = lessons.filter { !it.isCanceled }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Dates.long(day).replaceFirstChar(Char::uppercase), style = Ty.section, color = Tok.accent)
                if (held.isNotEmpty()) Text("${hhmm(held.first().hourFrom)}–${hhmm(held.last().hourTo)}, ${lessonsWord(held.size)}", style = Ty.footnote, color = Tok.text2)
            }
            d.luckyNumber?.takeIf { it.day?.take(10) == day.toString() }?.let { Lucky(it.number, it.number == d.studentNumber) }
        }
        val free = d.freeDay(k)
        when {
            free != null -> Free(free.name.ifBlank { "Dzień wolny" }, "Bez szkoły", "sunny")
            lessons.isEmpty() && day.toString() !in d.timetable -> Free("Planu jeszcze nie ma", "Szkoła pokaże go bliżej tego tygodnia", "calendar_clock")
            lessons.isEmpty() -> Free("Wolne", "Żadnych lekcji", "sunny")
            else -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                lessons.forEachIndexed { i, l ->
                    LessonRow(l, d, segment(i, lessons.size), day == today && now >= l.from && now < l.to, day < today || day == today && now >= l.to, tests.firstOrNull { it.subjectId != null && it.subjectId == l.subjectId }, st)
                }
            }
        }
        (others.map { Triple("event", d.homeworkCategories[it.categoryId] ?: "Terminarz", listOfNotNull(time(" ".repeat(11) + it.timeFrom.orEmpty()), it.content.trim()).joinToString(" · ")) } +
            due.map { Triple("assignment", "Do oddania: " + it.topic, it.text.trim()) }).forEach { (glyph, title, text) ->
            Row(Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tok.secondaryContainer).padding(16.dp)) {
                Glyph(glyph, size = 22.dp, tint = Tok.onSecondaryContainer)
                Column(Modifier.padding(start = 14.dp)) { Text(title, style = Ty.rowStrong, color = Tok.onSecondaryContainer); if (text.isNotBlank()) Text(text, style = Ty.footnote, color = Tok.onSecondaryContainer.copy(alpha = 0.85f), maxLines = 4, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

/** The lucky number; when it is the student's own it shines a little. */
@Composable
private fun Lucky(number: Int, mine: Boolean) {
    val turn = if (mine && !reducedMotionFlag) rememberInfiniteTransition(label = "lucky").animateFloat(0f, 360f, infiniteRepeatable(tween(14_000, easing = LinearEasing)), label = "turn") else null
    Row(Modifier.clip(CircleShape).background(if (mine) Tok.tertiaryContainer else Tok.control).padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp).semantics(mergeDescendants = true) { contentDescription = "Szczęśliwy numerek $number" + if (mine) ", to ty" else "" }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn?.value ?: 0f }.clip(MaterialShapes.Clover4Leaf.toShape()).background(if (mine) Tok.tertiary else Tok.palette("leaf")))
            Text("$number", style = Ty.hour, color = if (mine) Tok.tertiary.onTone else Tok.palette("leaf").onTone)
        }
        Text(if (mine) "To ty!" else "numerek", style = Ty.hour, color = if (mine) Tok.onTertiaryContainer else Tok.text2, modifier = Modifier.padding(start = 7.dp))
    }
}

@Composable
private fun Free(title: String, body: String, glyph: String) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) { Box(Modifier.fillMaxSize().clip(MaterialShapes.Cookie12Sided.toShape()).background(Tok.tertiaryContainer)); Glyph(glyph, size = 30.dp, tint = Tok.onTertiaryContainer) }
    Column(Modifier.padding(start = 16.dp)) { Text(title, style = Ty.navTitle); Text(body, style = Ty.meta, color = Tok.text2) }
}

@Composable
private fun LessonRow(l: DiaryLesson, d: Diary, shape: RoundedCornerShape, live: Boolean, past: Boolean, test: TestAhead?, st: SchoolState) {
    val name = d.subject(l.subjectId)
    val look = Looks.of(name)
    val bg by animateColorAsState(if (live) look.container else Tok.card, Motion.effect(), label = "bg")
    val ink = if (live) look.ink else Tok.text
    val soft = if (live) look.ink.copy(alpha = 0.8f) else Tok.text2
    Row(
        Modifier.fillMaxWidth().clip(shape).background(bg).clickable(enabled = l.subjectId != null) { st.open(Level.Subject(l.subjectId!!)) }.heightIn(min = 68.dp).height(IntrinsicSize.Min).alpha(if (l.isCanceled || past) 0.55f else 1f).padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.widthIn(min = 62.dp).fillMaxHeight().padding(horizontal = 8.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(hhmm(l.hourFrom).orEmpty(), style = Ty.chip, color = ink, softWrap = false)
            Text(hhmm(l.hourTo).orEmpty(), style = Ty.hour, color = soft)
        }
        SubjectBadge(look, 42.dp, strong = live)
        Column(Modifier.weight(1f).padding(start = 14.dp, top = 11.dp, bottom = 11.dp)) {
            Text(name, style = Ty.rowStrong, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textDecoration = if (l.isCanceled) TextDecoration.LineThrough else null)
            val where = listOfNotNull(d.room(l.classroomId)?.let(School::room), d.teacher(l.teacherId)).joinToString(" · ")
            if (where.isNotBlank()) Text(where, style = Ty.footnote, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val was = l.original?.subjectId?.takeIf { it != l.subjectId }?.let { "zamiast: " + d.subject(it) }
            if (l.isCanceled || l.isSubstitution || l.roomChanged || test != null) Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (l.isCanceled) Tag("Odwołane", Tok.palette("red"), glyph = "event_busy")
                else if (l.isSubstitution) Tag("Zastępstwo" + (was?.let { ", $it" } ?: ""), Tok.palette("yellow"), Modifier.weight(1f, fill = false), glyph = "swap_horiz")
                if (!l.isCanceled && l.roomChanged) Tag("Inna sala", Tok.palette("night"), glyph = "door_open")
                if (test != null) Tag(test.kind, Tok.palette("coral"), Modifier.clip(RoundedCornerShape(8.dp)).clickable { st.open(Level.Test(test.id)) }, glyph = "quiz")
            }
        }
        l.lessonNo?.let { Text("$it", style = Ty.dayNumber, color = soft.copy(alpha = 0.5f), textAlign = TextAlign.End) }
    }
}

@Composable
private fun TestCard(t: TestAhead, d: Diary, today: LocalDate, onClick: () -> Unit) {
    val look = Looks.of(d.subject(t.subjectId))
    val day = LocalDate.parse(t.date.toString())
    val left = ChronoUnit.DAYS.between(today, day)
    val shape = RoundedCornerShape(26.dp)
    Column(Modifier.seedCard("test/${t.id}", shape, look.container).width(196.dp).height(168.dp).card(Color.Transparent, shape, onClick).onCard().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SubjectBadge(look, 44.dp, Modifier.samePart("test/${t.id}/icon"), strong = true)
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(if (left == 0L) "dziś" else if (left == 1L) "jutro" else "$left", style = if (left < 2) Ty.navTitle else Ty.number, color = look.ink)
                if (left >= 2) Text("dni", style = Ty.hour, color = look.ink.copy(alpha = 0.75f))
            }
        }
        Spacer(Modifier.weight(1f))
        Text(t.kind, style = Ty.weekday, color = look.ink.copy(alpha = 0.8f))
        Text(d.subject(t.subjectId), style = Ty.rowStrong, color = look.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.samePart("test/${t.id}/name"))
        Text(t.about.ifBlank { Dates.long(day) }, style = Ty.footnote, color = look.ink.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---------------------------------------------------------------- news

private fun newsGlyph(k: NewsKind) = when (k) {
    NewsKind.MARK -> "workspace_premium"; NewsKind.PROPOSAL -> "verified"; NewsKind.TEST -> "quiz"; NewsKind.LESSON -> "swap_horiz"; NewsKind.LETTER -> "mail"
    NewsKind.NOTICE -> "campaign"; NewsKind.HOMEWORK -> "assignment"; NewsKind.REMARK -> "sticky_note_2"; NewsKind.ABSENCE -> "event_busy"; NewsKind.AGENDA -> "event"
}

private fun newsColor(k: NewsKind) = Tok.palette(when (k) {
    NewsKind.MARK, NewsKind.PROPOSAL -> "yellow"; NewsKind.TEST, NewsKind.HOMEWORK -> "coral"; NewsKind.LESSON -> "orange"; NewsKind.LETTER, NewsKind.NOTICE -> "night"; NewsKind.REMARK, NewsKind.ABSENCE -> "red"; NewsKind.AGENDA -> "leaf"
})

/** "20 min", "5 godz.", "pt 11 gru": how long something has been waiting, in the corner of a row. */
private fun ago(at: Long): String = Dates.relativeTime(at).let { t -> if ("min" in t || "godz" in t) t.removeSuffix(" temu") else if (t == "przed chwilą") "teraz" else near(java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()) }

@Composable
fun NewsRow(n: News, d: Diary, shape: RoundedCornerShape, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val dot by animateFloatAsState(if (n.seen) 0f else 1f, Motion.fastSpatial(), label = "dot")
    val mark = if (n.kind == NewsKind.MARK) d.grades.firstOrNull { it.id == n.about } else null
    Row(
        modifier.padding(start = 16.dp, end = 16.dp, bottom = 2.dp).fillMaxWidth().clip(shape).background(Tok.card).clickable(onClick = onClick).heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark != null) MarkTile(mark.value, tend.core.school.Marks.number(mark.value, d.gradingSystem), 42.dp, style = Ty.rowStrong)
        else Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Tones.container(newsColor(n.kind))), contentAlignment = Alignment.Center) { Glyph(newsGlyph(n.kind), size = 22.dp, tint = Tones.onContainer(newsColor(n.kind))) }
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 10.dp)) {
            Text(if (mark != null) d.subject(mark.subjectId) else n.title, style = Ty.rowStrong, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (n.body.isNotBlank()) Text(n.body, style = Ty.footnote, color = Tok.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Text(ago(n.at), style = Ty.hour, color = Tok.text3)
        Box(Modifier.padding(start = 8.dp).size(9.dp).graphicsLayer { scaleX = dot; scaleY = dot }.clip(CircleShape).background(Tok.accent))
    }
}

@Composable
fun NewsScreen(news: List<News>, st: SchoolState, d: Diary) {
    val ui = LocalUi.current
    val opened = rememberSaveable { System.currentTimeMillis() }
    LaunchedEffect(news) { delay(1500); news.filter { !it.seen }.map { it.id }.let { ui.data.school.seen(it); clearNotes(ui, it) } }
    LazyColumn(Modifier.fillMaxSize()) {
        item(key = "head") { LevelHeader("Co nowego", st) }
        val byDay = news.groupBy { java.time.Instant.ofEpochMilli(it.at).atZone(java.time.ZoneId.systemDefault()).toLocalDate() }
        var at = 0
        byDay.forEach { (day, these) ->
            item(key = "d$day") { SectionLabel(near(day).replaceFirstChar(Char::uppercase), Modifier.padding(horizontal = 18.dp)) }
            val base = at
            itemsIndexed(these, key = { _, n -> n.id }) { i, n -> NewsRow(n, d, segment(i, these.size), Modifier.rise(base + i, opened)) { st.back(); show(n, st, d) } }
            at += these.size
        }
        bottomClearance()
    }
}

// ---------------------------------------------------------------- a test

@Composable
fun TestScreen(id: String, d: Diary, st: SchoolState) {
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
            ColoredHead(look, "test/$id", d.subject(t.subjectId), st, over = t.kind) {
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
