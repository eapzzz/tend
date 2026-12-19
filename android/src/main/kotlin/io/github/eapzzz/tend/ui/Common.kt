package io.github.eapzzz.tend.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.Tend
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Screens that open on top of the tabs. */
sealed interface Route {
    data object Stats : Route
    data object Wishes : Route
    data object Games : Route
    data object Projects : Route
    data class Project(val id: String) : Route
    data class Rhythm(val id: String) : Route
    data class Game(val id: String) : Route
}

/** What every screen needs: data, a scope that outlives the screen, navigation and undo. */
class Ui(val app: Tend, val snackbar: SnackbarHostState) {
    val repo get() = app.repo
    val stack = mutableStateListOf<Route>()
    var selectTab: (Tab) -> Unit = {}

    fun open(r: Route) { stack.add(r) }
    fun back() { stack.removeLastOrNull() }

    fun launch(block: suspend () -> Unit) {
        app.scope.launch { block() }
    }

    fun toast(message: String) {
        app.scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message, duration = SnackbarDuration.Short)
        }
    }

    fun undoable(message: String, undo: suspend () -> Unit) {
        app.scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(message, actionLabel = "Cofnij", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) undo()
        }
    }
}

val LocalUi = staticCompositionLocalOf<Ui> { error("Ui not provided") }

/** Space under lists so the last row clears the floating capsule. */
val CapsuleClearance = 116.dp

fun LazyListScope.bottomClearance() = item(key = "clearance") {
    Spacer(Modifier.height(CapsuleClearance))
    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}

/** Big tab title with a quiet line under it and round actions on the right. */
@Composable
fun TabHeader(title: String, subtitle: String?, actions: @Composable () -> Unit = {}) {
    // Więcej's screens open as routes; they get a way back above the title.
    val ui = LocalUi.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 16.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            if (ui.stack.isNotEmpty()) Box(Modifier.padding(bottom = 12.dp).offset(x = (-4).dp)) { RoundButton("chevron_left", size = 40.dp, bg = Color(0xFF262626), tint = Tok.text) { ui.back() } }
            Text(title, style = Ty.largeTitle)
            if (subtitle != null) Text(subtitle, style = Ty.meta, color = Tok.text3, modifier = Modifier.padding(top = 2.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) { actions() }
    }
}

/** Header for screens opened on top of tabs. */
@Composable
fun DetailHeader(title: String? = null, actions: @Composable () -> Unit = {}) {
    val ui = LocalUi.current
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton("chevron_left", size = 40.dp, bg = Color(0xFF262626), tint = Tok.text) { ui.back() }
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

    fun today(): LocalDate = LocalDate.now()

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
    fun weekdayShort(d: LocalDate) = days[d.dayOfWeek.value - 1]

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
