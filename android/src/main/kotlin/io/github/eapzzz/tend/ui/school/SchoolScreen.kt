@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package io.github.eapzzz.tend.ui.school

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.school.SchoolPoll
import io.github.eapzzz.tend.ui.Dock
import io.github.eapzzz.tend.ui.DockPlace
import io.github.eapzzz.tend.ui.EmptyState
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.Motion
import io.github.eapzzz.tend.ui.Pitch
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.mini.MiniApp
import io.github.eapzzz.tend.ui.mini.MiniNav
import io.github.eapzzz.tend.ui.reducedMotion
import java.time.LocalDate
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch
import tend.core.school.Diary
import tend.core.school.NewsKind
import io.github.eapzzz.tend.ui.mini.StatusShade
import io.github.eapzzz.tend.ui.mini.card
import io.github.eapzzz.tend.ui.mini.MiniHeader

val SchoolApp = MiniApp(
    id = "school", title = "Szkoła", glyph = "school", base = Color(0xFF1B5AA6), shape = MaterialShapes.Cookie12Sided,
    words = listOf("szkola", "librus", "oceny", "srednia", "lekcje", "plan lekcji", "sprawdzian", "nieobecnosci", "frekwencja", "wiadomosci", "zastepstwa"),
    line = { app ->
        val unseen = app.school.news.value.count { !it.seen }
        when {
            app.school.account.value == null -> "Zaloguj się do Librusa"
            unseen > 0 -> "Nowe: $unseen"
            else -> "Oceny, lekcje, wiadomości"
        }
    },
    shortcut = "Szkoła",
    pitch = Pitch(
        "Librus, tylko wygodny",
        listOf(
            "workspace_premium" to "Oceny, średnie i co trzeba dostać, żeby wyszła wyższa",
            "how_to_reg" to "Frekwencja i ile godzin możesz jeszcze opuścić",
            "notifications_active" to "Powiadomienia o ocenach, zastępstwach i wiadomościach",
            "view_agenda" to "Lekcje na osi dnia w Planie",
        ),
        "Potrzebne konto Librus Synergia. Hasło zostaje na tym telefonie.",
    ),
    screen = { SchoolScreen(it) },
)

/** What can lie over the four places. */
sealed interface Level {
    /** The card it grows out of, when that is on screen. */
    val card: String? get() = null

    data class Subject(val id: String) : Level { override val card get() = "subject/$id" }
    /** [via] tells which of its two cards it was opened from: the note on the lesson or its line in "Przed tobą". */
    data class Test(val id: String, val via: String = "test") : Level { override val card get() = "$via/$id" }
    data class LetterAt(val id: String, val box: String) : Level { override val card get() = "letter/$id" }
    data class NoticeAt(val id: String) : Level { override val card get() = "notice/$id" }
    data class Write(val to: String? = null) : Level
    data object Options : Level
}

@Stable
class SchoolState {
    var place by mutableIntStateOf(0)
    var day by mutableStateOf<LocalDate?>(null)
    /** The timetable of the whole week instead of one day. */
    var week by mutableStateOf(false)
    /** The lesson unfolded in the timetable, by its first minute. */
    var lesson by mutableStateOf<Int?>(null)
    /** The news are unrolled. */
    var news by mutableStateOf(false)
    var inbox by mutableIntStateOf(0)
    /** 1, 2 or null for the whole year; unset until the diary says which one it is now. */
    var semester by mutableStateOf<Int?>(null)
    var semesterSet by mutableStateOf(false)
    /** The same for attendance: a new semester gets its first absence long before its first mark. */
    var term by mutableStateOf<Int?>(null)
    var termSet by mutableStateOf(false)
    val levels = mutableStateListOf<Level>()
    fun open(l: Level) { if (levels.lastOrNull() != l) levels.add(l) }
    fun back() { levels.removeLastOrNull() }
}

@Composable
fun SchoolScreen(nav: MiniNav) {
    val source = LocalUi.current.data.school
    val account by source.account.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
        AnimatedContent(
            account != null,
            transitionSpec = { (fadeIn(tween(260, 90)) + scaleIn(tween(300, 90), initialScale = 0.96f)) togetherWith (fadeOut(tween(120)) + scaleOut(tween(160), targetScale = 1.03f)) }, label = "door",
        ) { inside -> if (inside) Inside(nav) else SignIn(nav) }
    }
}

@Composable
private fun Inside(nav: MiniNav) {
    val ui = LocalUi.current
    val source = ui.data.school
    val diary by source.diary.collectAsStateWithLifecycle()
    val st = remember { SchoolState() }
    // Opening the app is the moment somebody wants to know: anything older than two minutes is asked for again.
    LifecycleResumeEffect(Unit) { source.wake(2 * 60_000); onPauseOrDispose { } }
    LaunchedEffect(nav.path, diary != null) {
        val p = nav.path ?: return@LaunchedEffect
        if (diary == null) return@LaunchedEffect
        nav.path = null
        // Somebody who came through a notification has seen what it says.
        if (p.startsWith("news/")) source.seen(listOf(p.removePrefix("news/")))
        if (follow(p, st, diary!!, source.news.value)) Unit else ui.toast("Tego już nie ma w Librusie")
    }

    val top = st.levels.lastOrNull()
    val stage = remember { SeekableTransitionState<Level?>(null) }
    val transition = rememberTransition(stage, "level")
    val scope = rememberCoroutineScope()
    LaunchedEffect(top) { if (stage.targetState != top || stage.currentState != top) stage.animateTo(top) }
    PredictiveBackHandler(st.levels.isNotEmpty()) { held ->
        val under = st.levels.getOrNull(st.levels.lastIndex - 1)
        try { held.collect { stage.seekTo(it.progress * 0.35f, under) }; st.back() } catch (e: CancellationException) { scope.launch { stage.animateTo(st.levels.lastOrNull()) }; throw e }
    }
    val calm = reducedMotion()
    val kept = rememberSaveableStateHolder()
    val cards = setOfNotNull(transition.currentState?.card, transition.targetState?.card)
    val seeds = remember { HashMap<String, Pair<RoundedCornerShape, Color>>() }

    SharedTransitionLayout(Modifier.fillMaxSize()) {
        transition.AnimatedContent(
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                else if (targetState is Level.Write || targetState == Level.Options) (slideInVertically(Motion.spatial()) { it / 7 } + fadeIn(tween(200, 70))) togetherWith fadeOut(tween(140))
                else if (initialState is Level.Write || initialState == Level.Options) fadeIn(tween(200, 60)) togetherWith (slideOutVertically(Motion.spatial()) { it / 7 } + fadeOut(tween(130)))
                else fadeIn(tween(220, 60)) togetherWith fadeOut(tween(160))
            },
        ) { level ->
            CompositionLocalProvider(LocalFlight provides Flight(this@SharedTransitionLayout, this, seeds, cards)) {
                val d = diary
                // What was left scrolled is found scrolled, so the screen can shrink back into its card.
                val key = level?.toString() ?: "places"
                DisposableEffect(level) { onDispose { if (level != null && level !in st.levels) kept.removeState(key) } }
                kept.SaveableStateProvider(key) { Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
                    when {
                        d == null -> if (level == Level.Options) SchoolOptions(Diary(), st) else Waiting(nav, st)
                        level == null -> Places(nav, st, d)
                        level is Level.Subject -> SubjectScreen(level.id, d, st)
                        level is Level.Test -> TestScreen(level, d, st)
                        level is Level.LetterAt -> LetterScreen(level, d, st)
                        level is Level.NoticeAt -> NoticeScreen(level.id, d, st)
                        level is Level.Write -> WriteScreen(level, d, st)
                        else -> SchoolOptions(d, st)
                    }
                } }
            }
        }
    }
    // Scrolled content never runs under the clock.
    StatusShade(top !is Level.Subject && top !is Level.Test)
}

/** Goes where a notification or a task pointed. */
private fun follow(path: String, st: SchoolState, d: Diary, news: List<tend.core.school.News>): Boolean {
    st.levels.clear()
    val (kind, id) = path.split("/", limit = 2).let { it[0] to it.getOrNull(1).orEmpty() }
    return when (kind) {
        "" -> true
        "test" -> (d.homeworks.any { it.id == id }).also { if (it) st.open(Level.Test(id)) }
        "subject" -> (id in d.subjects).also { if (it) st.open(Level.Subject(id)) }
        "news" -> news.firstOrNull { it.id == id }?.let { show(it, st, d) } ?: false
        else -> false
    }
}

/** The place a piece of news is about. */
fun show(n: tend.core.school.News, st: SchoolState, d: Diary): Boolean {
    when (n.kind) {
        NewsKind.MARK, NewsKind.PROPOSAL -> { st.place = 1; n.subjectId?.let { st.open(Level.Subject(it)) } }
        NewsKind.TEST -> if (d.homeworks.any { it.id == n.about }) st.open(Level.Test(n.about!!)) else return false
        NewsKind.LESSON, NewsKind.AGENDA -> { st.place = 0; st.week = false; st.lesson = null; st.day = day(if (n.kind == NewsKind.LESSON) n.about else d.homeworks.firstOrNull { it.id == n.about }?.date) }
        NewsKind.LETTER -> { st.place = 3; st.inbox = 0; if (d.messages.any { it.id == n.about }) st.open(Level.LetterAt(n.about!!, "inbox")) }
        NewsKind.NOTICE -> { st.place = 3; st.inbox = 1; if (d.schoolNotices.any { it.id == n.about }) st.open(Level.NoticeAt(n.about!!)) }
        NewsKind.HOMEWORK -> { st.place = 3; st.inbox = 2 }
        NewsKind.REMARK -> { st.place = 3; st.inbox = 3 }
        NewsKind.ABSENCE -> st.place = 2
    }
    return true
}

@Composable
private fun Places(nav: MiniNav, st: SchoolState, d: Diary) {
    val calm = reducedMotion()
    val kept = rememberSaveableStateHolder()
    val unread = d.messages.any { it.readDate == null } || d.schoolNotices.any { !it.wasRead }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            st.place, Modifier.fillMaxSize(),
            transitionSpec = {
                if (calm) fadeIn(tween(120)) togetherWith fadeOut(tween(120))
                else (fadeIn(tween(210, delayMillis = 90)) + scaleIn(tween(210, delayMillis = 90), initialScale = 0.94f)) togetherWith fadeOut(tween(90))
            },
            label = "place",
        ) { p ->
            kept.SaveableStateProvider(p) {
                when (p) {
                    0 -> TodayPlace(nav, st, d)
                    1 -> MarksPlace(nav, st, d)
                    2 -> PresencePlace(nav, st, d)
                    else -> InboxPlace(nav, st, d)
                }
            }
        }
        AnimatedVisibility(!(st.news && st.place == 0), Modifier.align(Alignment.BottomCenter), enter = slideInVertically(Motion.spatial()) { it } + fadeIn(), exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(160))) {
        Row(Modifier.overFlight().fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Dock(listOf(DockPlace("Dziś", "today"), DockPlace("Oceny", "workspace_premium"), DockPlace("Obecność", "how_to_reg"), DockPlace("Poczta", "mail", unread)), st.place) { st.place = it }
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(st.place == 3 && d.messagesAvailable, enter = scaleIn(Motion.fastSpatial(), initialScale = 0.4f) + fadeIn(), exit = scaleOut(targetScale = 0.4f) + fadeOut(tween(100))) {
                Box(Modifier.size(68.dp).card(Tok.accent, RoundedCornerShape(22.dp)) { st.open(Level.Write()) }, contentAlignment = Alignment.Center) { Glyph("edit_square", size = 28.dp, tint = Tok.onAccent, contentDescription = "Napisz wiadomość") }
            }
        }
        }
    }
}

/** The very first read takes a moment; afterwards the stored diary is there at once. */
@Composable
private fun Waiting(nav: MiniNav, st: SchoolState) {
    val source = LocalUi.current.data.school
    val state by source.state.collectAsStateWithLifecycle()
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
        MiniHeader(nav, "Szkoła", null, first = true) { io.github.eapzzz.tend.ui.RoundButton("settings", 44.dp, label = "Ustawienia szkoły") { st.open(Level.Options) } }
        if (state.error != null && !state.running) EmptyState("cloud_off", "Librus nie odpowiada", trouble(state.error!!), action = { PrimaryButton("Spróbuj ponownie") { source.refresh() } })
        else androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().padding(top = 96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            LoadingIndicator(Modifier.size(96.dp), color = Tok.accent)
            androidx.compose.material3.Text("Czytam dziennik", style = io.github.eapzzz.tend.ui.Ty.navTitle, modifier = Modifier.padding(top = 20.dp))
            androidx.compose.material3.Text("Za pierwszym razem to chwilę trwa", style = io.github.eapzzz.tend.ui.Ty.meta, color = Tok.text2, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** What went wrong, in words that say what to do. */
fun trouble(kind: String): String = when (kind) {
    "credentials" -> "Librus nie przyjął loginu lub hasła. Jeśli hasło się zmieniło, wyloguj się tu i zaloguj jeszcze raz."
    "captcha" -> "Librus chce potwierdzenia, że to ty. Zaloguj się raz na jego stronie, potem spróbuj tutaj."
    "maintenance" -> "Librus ma przerwę techniczną. Spróbuję sam później."
    "offline" -> "Nie ma połączenia z Librusem. Spróbuję sam później."
    "session" -> "Librus przerwał sesję. Zwykle pomaga druga próba."
    "not_sent" -> "Librus nie przyjął wiadomości, nic nie wyszło."
    "sent_maybe" -> "Nie wiadomo, czy wiadomość wyszła. Sprawdź „Wysłane”, zanim spróbujesz znowu."
    else -> "Librus odpowiedział inaczej niż zwykle. Jeśli to się powtarza, pewnie coś u siebie zmienił i Tend potrzebuje aktualizacji."
}

fun clearNotes(ui: io.github.eapzzz.tend.ui.Ui, ids: Collection<String>) { if (!ui.data.demo) SchoolPoll.clear(ui.app, ids) }
