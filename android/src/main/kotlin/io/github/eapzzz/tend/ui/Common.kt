package io.github.eapzzz.tend.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.data.Entry
import io.github.eapzzz.tend.data.Shown
import io.github.eapzzz.tend.data.blocks
import io.github.eapzzz.tend.ui.mini.MiniApps
import java.time.LocalDate
import kotlinx.coroutines.launch
import kotlinx.datetime.toKotlinLocalDate
import tend.core.Day
import tend.core.Game
import tend.core.Project
import tend.core.Rhythm
import tend.core.Task

/** Screens that open on top of the tabs. */
sealed interface Route {
    data object Stats : Route
    data object Wishes : Route
    data object Games : Route
    data object Projects : Route
    data class Project(val id: String) : Route
    data class Rhythm(val id: String) : Route
    data class Game(val id: String) : Route
    data object Settings : Route
    data object Modules : Route
    /** A tool with a screen of its own, see [MiniApps]; [path] is a place inside it. */
    data class Mini(val id: String, val path: String? = null) : Route

    /** Key of the tile in Więcej this screen grows out of, see [Seed]; null for screens opened from inside others. */
    val seed: String? get() = when (this) {
        Stats, Wishes, Games, Projects, Settings, Modules -> toString()
        is Mini -> "mini:$id"
        else -> null
    }
}

/** What every screen needs: data, a scope that outlives the screen, navigation, task actions and undo. */
class Ui(val app: Tend, val data: Shown, private val snackbar: SnackbarHostState?) {
    val repo get() = data.repo
    val stack = mutableStateListOf<Route>()

    // Set by the shell: things that open over whatever is on screen.
    var selectTab: (Tab) -> Unit = {}
    /** Quick add, starting from a draft (a day, a project, a suggested title). */
    var add: (Task) -> Unit = {}
    var openTask: (Entry<Task>) -> Unit = {}
    var focus: (Entry<Task>) -> Unit = {}
    var whatNow: () -> Unit = {}

    fun open(r: Route) { stack.add(r) }
    fun back() { stack.removeLastOrNull() }

    /** Follows a link such as "mini/cash/<machine>"; false when nothing here knows it. */
    fun openLink(link: String): Boolean {
        val (kind, id, path) = link.split("/", limit = 3).let { Triple(it[0], it.getOrNull(1), it.getOrNull(2)) }
        if (kind != "mini" || id == null || MiniApps.of(id) == null) return false
        if ((stack.lastOrNull() as? Route.Mini)?.id == id) stack.removeAt(stack.lastIndex)
        open(Route.Mini(id, path))
        return true
    }

    fun launch(block: suspend () -> Unit) {
        app.scope.launch { block() }
    }

    /** Marks a task done and offers to take it back. */
    fun finish(shown: Entry<Task>) {
        val e = repo.occurrence(shown)
        launch { repo.setDone(e, true) }
        undoable("Zrobione: ${e.value.title}") { repo.setDone(e.copy(value = e.value.copy(completedAt = 1)), false) }
    }

    /** Saves a changed task; an occurrence of a series changes only itself. */
    fun edit(e: Entry<Task>, after: Task) = launch { repo.saveEdit(e.id, e.value, after) }

    /** Wake-up and bedtime of [day] in minutes. */
    fun dayEdges(day: LocalDate): Pair<Int, Int> {
        val b = repo.prefs.value.day
        if (!b.on) return 6 * 60 to 24 * 60
        return Day.bounds(b, day.toKotlinLocalDate(), data.wakes.value).let { it.wakeMin to it.bedMin }
    }

    /** The first hour worth offering on [day]: after the wake-up and, today, not in the past. */
    fun firstStart(day: LocalDate, step: Int = 15): Int =
        Day.firstStart(dayEdges(day).first, if (day == Dates.today()) java.time.LocalTime.now().let { it.hour * 60 + it.minute } else null, step)

    /** What stands on the line of [day] and is not done, school included. */
    fun timed(day: LocalDate): List<Entry<Task>> =
        (repo.expand(repo.tasks.value, repo.stored.value, day, day) + data.feed.value.blocks(repo.prefs.value.school))
            .filter { it.value.plannedDate == day.toString() && it.value.plannedTime != null && it.value.completedAt == null && it.value.parentId == null }
            .sortedBy { it.value.plannedTime }

    /** Swaps everything on the screens for made-up data, or back; see [Shown]. */
    fun showDemo(on: Boolean) = app.settings.update { it.copy(demo = on) }

    fun toast(message: String) {
        val snackbar = snackbar ?: return
        app.scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    fun undoable(message: String, action: String = "Cofnij", undo: suspend () -> Unit) {
        val snackbar = snackbar ?: return
        app.scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(message, actionLabel = action, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) undo()
        }
    }
}

val LocalUi = staticCompositionLocalOf<Ui> { error("Ui not provided") }

/** Shown by a detail screen whose record is gone: it leaves by itself, once, and takes no other screen with it. */
@Composable
fun Gone(route: Route) {
    val ui = LocalUi.current
    LaunchedEffect(route) { ui.stack.remove(route) }
}

/** Space under lists so the last row clears the floating capsule. */
val CapsuleClearance = 112.dp

fun LazyListScope.bottomClearance() = item(key = "clearance") {
    Spacer(Modifier.height(CapsuleClearance))
    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}

/** A large expressive title with a quiet line under it and tonal actions on the right. */
@Composable
fun TabHeader(title: String, subtitle: String?, actions: @Composable () -> Unit = {}) {
    // Więcej's screens open as routes; they get a way back above the title.
    val ui = LocalUi.current
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            if (ui.stack.isNotEmpty() || isGrown()) Box(Modifier.offset(x = (-4).dp).grownIcon()) { RoundButton("arrow_back", size = 44.dp, label = "Wstecz") { ui.back() } }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
        }
        Text(title, style = Ty.largeTitle, modifier = Modifier.padding(top = 10.dp).grownTitle(Ty.largeTitle))
        if (subtitle != null) Text(subtitle, style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Header for screens opened on top of tabs. */
@Composable
fun DetailHeader(title: String? = null, actions: @Composable () -> Unit = {}) {
    val ui = LocalUi.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton("arrow_back", size = 44.dp, label = "Wstecz") { ui.back() }
        if (title != null) Text(title, style = Ty.navTitle, modifier = Modifier.weight(1f).padding(start = 14.dp))
        else Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { actions() }
    }
}

object Dates {
    private val days = listOf("pon", "wt", "śr", "czw", "pt", "sob", "nd")
    private val daysLong = listOf("poniedziałek", "wtorek", "środa", "czwartek", "piątek", "sobota", "niedziela")
    private val months = listOf("sty", "lut", "mar", "kwi", "maj", "cze", "lip", "sie", "wrz", "paź", "lis", "gru")
    private val monthsGen = listOf("stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca", "lipca", "sierpnia", "września", "października", "listopada", "grudnia")
    private val monthsNom = listOf("styczeń", "luty", "marzec", "kwiecień", "maj", "czerwiec", "lipiec", "sierpień", "wrzesień", "październik", "listopad", "grudzień")

    private val turn = mutableStateOf(LocalDate.now())

    /** Today; read while composing, it also redraws the screen when a new day begins. */
    fun today(): LocalDate { turn.value; return LocalDate.now() }

    /** Tells the screens that the day may have changed; returns the day they were showing. */
    fun turnPage(): LocalDate = turn.value.also { turn.value = LocalDate.now() }

    /** "dziś", "jutro", "pt 11 gru", "12 mar 2027". */
    fun short(d: LocalDate, today: LocalDate = today()): String = when (d) {
        today -> "dziś"
        today.plusDays(1) -> "jutro"
        today.minusDays(1) -> "wczoraj"
        else -> buildString {
            if (d.isAfter(today) && d.isBefore(today.plusDays(7))) append(days[d.dayOfWeek.value - 1]).append(' ')
            append(d.dayOfMonth).append(' ').append(months[d.monthValue - 1])
            if (d.year != today.year) append(' ').append(d.year)
        }
    }

    /** "sob 12". */
    fun dayShort(d: LocalDate) = "${days[d.dayOfWeek.value - 1]} ${d.dayOfMonth}"

    fun weekday(d: LocalDate) = daysLong[d.dayOfWeek.value - 1]

    /** "8 grudnia". */
    fun dayMonth(d: LocalDate) = "${d.dayOfMonth} ${monthsGen[d.monthValue - 1]}"

    /** "wtorek, 8 grudnia". */
    fun long(d: LocalDate): String = "${weekday(d)}, ${dayMonth(d)}"

    fun month(m: Int) = monthsNom[m - 1]
    fun monthShort(m: Int) = months[m - 1]

    fun parse(s: String?): LocalDate? = s?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun relativeTime(ms: Long, now: Long = System.currentTimeMillis()): String {
        val min = (now - ms) / 60_000
        return when {
            min < 1 -> "przed chwilą"
            min < 60 -> "$min min temu"
            min < 24 * 60 -> "${min / 60} godz. temu"
            else -> tend.core.Pl.ago(min / (24 * 60))
        }
    }

    fun minutesOf(time: String): Int = time.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
    fun hhmm(minutes: Int) = "%02d:%02d".format((minutes / 60) % 24, minutes % 60)
}
