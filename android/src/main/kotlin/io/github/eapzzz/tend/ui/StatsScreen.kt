package io.github.eapzzz.tend.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import tend.core.GameStatus
import tend.core.Pl

private val zone: ZoneId get() = ZoneId.systemDefault()
private fun day(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
private fun weekStart(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
private val dayNamesPlural = listOf("poniedziałki", "wtorki", "środy", "czwartki", "piątki", "soboty", "niedziele")

/** A calm look back: what got done, when, and where. No goals, no streaks, no red. */
@Composable
fun StatsScreen() {
    val ui = LocalUi.current
    val tasks by ui.repo.tasks.collectAsStateWithLifecycle()
    // shortcut: done list is the 1000 most recent, enough for 8 weeks of one person; query by date if that ever cuts off.
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val stored by ui.repo.stored.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val rhythms by ui.repo.rhythms.collectAsStateWithLifecycle()
    val events by ui.repo.events.collectAsStateWithLifecycle()
    val wishes by ui.repo.wishes.collectAsStateWithLifecycle()
    val games by ui.repo.games.collectAsStateWithLifecycle()
    val balance by ui.data.balance.collectAsStateWithLifecycle()
    val prefs by ui.app.settings.ui.collectAsStateWithLifecycle()
    val today = Dates.today()
    val thisWeek = weekStart(today)

    val doneDays = remember(done) { done.mapNotNull { it.value.completedAt?.let(::day) } }
    val weeks = remember(doneDays, thisWeek) { (7 downTo 0).map { thisWeek.minusWeeks(it.toLong()) }.map { w -> w to doneDays.count { weekStart(it) == w } } }
    val total = weeks.sumOf { it.second }
    val weekday = remember(doneDays) { IntArray(7).also { a -> doneDays.filter { it >= thisWeek.minusWeeks(8) }.forEach { a[it.dayOfWeek.value - 1]++ } } }
    val rhythmsWeek = events.count { day(it.value.at) >= thisWeek }
    val month = today.minusDays(30)
    val openBy = remember(tasks, stored, today) { ui.repo.expand(tasks, stored, today, today).filter { it.value.parentId == null }.groupingBy { it.value.projectId }.eachCount() }

    LazyColumn(Modifier.fillMaxSize().background(Ink.night)) {
        item(key = "header") {
            TabHeader("Wgląd", "Ostatnie tygodnie w liczbach. Bez celów i ocen.")
        }
        item(key = "week") {
            Card(Modifier.padding(top = 16.dp), androidx.compose.ui.graphics.SolidColor(Tok.sheet)) {
                Text("W tym tygodniu", style = MaterialTheme.typography.titleSmall, color = Ink.muted)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${weeks.last().second}", style = MaterialTheme.typography.displayLarge, color = Ink.marigold)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        Pl.plural(weeks.last().second.toLong(), "zadanie ogarnięte", "zadania ogarnięte", "zadań ogarniętych"),
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                Text(
                    listOfNotNull(
                        // No "usual" comparison: mid-week it reads as being behind.
                        if (total > weeks.last().second) "Razem $total w ostatnich 8 tygodniach." else null,
                        if (rhythmsWeek > 0) "Do tego $rhythmsWeek ${Pl.plural(rhythmsWeek.toLong(), "wpis", "wpisy", "wpisów")} w rytmach." else null,
                    ).joinToString(" ").ifEmpty { "Każde odhaczone zadanie pojawi się tutaj." },
                    style = MaterialTheme.typography.bodyMedium, color = Ink.muted,
                )
                Spacer(Modifier.height(18.dp))
                Bars(weeks.map { it.second }, weeks.mapIndexed { i, w -> "${w.first.dayOfMonth}" + if (i == 0 || weeks[i - 1].first.monthValue != w.first.monthValue) "\n${Dates.monthShort(w.first.monthValue)}" else "" }, highlight = weeks.lastIndex, Modifier.fillMaxWidth().height(150.dp))
            }
        }
        if (weekday.any { it > 0 }) item(key = "weekday") {
            val best = weekday.indices.maxBy { weekday[it] }
            Card(Modifier.padding(top = 10.dp)) {
                Text("Kiedy kończysz najwięcej", style = MaterialTheme.typography.titleSmall, color = Ink.muted)
                Text("Najczęściej ${if (best == 1) "we" else "w"} ${dayNamesPlural[best]}", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(14.dp))
                Bars(weekday.toList(), listOf("pn", "wt", "śr", "cz", "pt", "sb", "nd"), highlight = best, Modifier.fillMaxWidth().height(90.dp), color = Hue.of("periwinkle").color)
            }
        }

        val live = projects.filter { !it.value.archived }
        if (live.isNotEmpty()) item(key = "projects") {
            SectionTitle("Projekty", Modifier.padding(horizontal = 22.dp))
            Column(Modifier.padding(horizontal = 16.dp).clip(MaterialTheme.shapes.large).background(Ink.surface1).padding(vertical = 6.dp)) {
                live.map { p ->
                    val open = openBy[p.id] ?: 0
                    val recent = done.count { it.value.projectId == p.id && (it.value.completedAt?.let(::day) ?: LocalDate.MIN) >= month }
                    Triple(p, open, recent)
                }.sortedByDescending { it.second + it.third }.forEach { (p, open, recent) ->
                    val hue = hueOf(p)
                    Row(
                        Modifier.fillMaxWidth().pressable { ui.open(Route.Project(p.id)) }.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        EmojiTile(p.value.emoji, hue, 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.value.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("$open ${Pl.plural(open.toLong(), "otwarte", "otwarte", "otwartych")}, $recent ${Pl.plural(recent.toLong(), "zrobione", "zrobione", "zrobionych")} w 30 dni", style = MaterialTheme.typography.bodySmall, color = Ink.muted)
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Ink.surface3)) {
                                if (open + recent > 0) Box(Modifier.fillMaxWidth(recent.toFloat() / (open + recent)).fillMaxHeight().clip(CircleShape).background(hue.color))
                            }
                        }
                    }
                }
            }
        }

        val rhythmCounts = rhythms.filter { !it.value.archived }
            .map { r -> r to events.count { it.value.rhythmId == r.id && day(it.value.at) >= month } }
            .filter { it.second > 0 }.sortedByDescending { it.second }
        if (rhythmCounts.isNotEmpty()) item(key = "rhythms") {
            SectionTitle("Rytmy w ostatnich 30 dniach", Modifier.padding(horizontal = 22.dp))
            Column(Modifier.padding(horizontal = 16.dp).clip(MaterialTheme.shapes.large).background(Ink.surface1).padding(vertical = 6.dp)) {
                val max = rhythmCounts.first().second
                rhythmCounts.take(6).forEach { (r, n) ->
                    val hue = rhythmHue(r)
                    Row(Modifier.fillMaxWidth().pressable { ui.open(Route.Rhythm(r.id)) }.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        EmojiTile(r.value.emoji, hue, 34.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.value.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(5.dp))
                            Box(Modifier.fillMaxWidth(n.toFloat() / max).height(6.dp).clip(CircleShape).background(hue.color.copy(alpha = 0.8f)))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("×$n", style = MaterialTheme.typography.titleMedium, color = hue.color)
                    }
                }
            }
        }

        item(key = "tiles") {
            val usable = usableBalance(balance)
            val closest = wishes.mapNotNull { w -> coverageFor(w.value, usable)?.let { w to it } }.filter { !it.second.affordable }.maxByOrNull { it.second.percent }
            val affordable = wishes.count { coverageFor(it.value, usable)?.affordable == true }
            val year = today.year
            val finished = games.count { it.value.status == GameStatus.COMPLETED && it.value.finishedAt?.let { f -> day(f).year == year } == true }
            val playing = games.count { it.value.status == GameStatus.PLAYING }
            val (shop, play) = prefs.shows("wishes") to prefs.shows("games")
            if (shop || play) SectionTitle("Reszta", Modifier.padding(horizontal = 22.dp))
            Row(Modifier.padding(horizontal = 16.dp).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (shop) Tile("🛍️", "Zakupy", Modifier.weight(1f).fillMaxHeight(), Hue.of("mint")) {
                    if (usable == null) Text("Brak salda", style = MaterialTheme.typography.titleMedium, color = Ink.muted)
                    else {
                        Text("$affordable w zasięgu", style = MaterialTheme.typography.titleLarge)
                        closest?.let { (w, c) ->
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProgressRing(c.percent / 100f, wishHue(w).color, Modifier.size(30.dp), stroke = 4.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("${w.value.title}: ${c.percent}%", style = MaterialTheme.typography.bodySmall, color = Ink.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (play) Tile("🎮", "Gry", Modifier.weight(1f).fillMaxHeight(), Hue.of("lilac")) {
                    Text("$finished ${Pl.plural(finished.toLong(), "ukończona", "ukończone", "ukończonych")} w $year", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(if (playing > 0) "W trakcie: $playing" else "Teraz nic nie grasz", style = MaterialTheme.typography.bodySmall, color = Ink.muted)
                }
            }
            Spacer(Modifier.height(CapsuleClearance))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

@Composable
private fun Card(modifier: Modifier = Modifier, brush: Brush? = null, content: @Composable () -> Unit) {
    Column(
        modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge)
            .then(if (brush != null) Modifier.background(brush) else Modifier.background(Ink.surface1))
            .padding(20.dp),
    ) { content() }
}

@Composable
private fun Tile(emoji: String, title: String, modifier: Modifier, hue: Hue, content: @Composable () -> Unit) {
    Column(modifier.clip(MaterialTheme.shapes.large).background(Brush.linearGradient(listOf(hue.color.copy(alpha = 0.16f), Ink.surface1))).padding(16.dp)) {
        Text("$emoji  $title", style = MaterialTheme.typography.titleSmall, color = Ink.muted)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

/** Plain vertical bars with the value above and a label below; one bar can be highlighted. */
@Composable
private fun Bars(values: List<Int>, labels: List<String>, highlight: Int, modifier: Modifier, color: Color = Ink.marigold) {
    val max = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    // Bars grow in from the baseline, one after another.
    val grow = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (reducedMotionFlag) 1f else 0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { grow.animateTo(1f, Motion.slowSpatial()) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { i, v ->
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    val stagger = ((grow.value * values.size - i * 0.5f) / 2f).coerceIn(0f, 1.2f)
                    val barH = (maxHeight - 18.dp) * (v.toFloat() / max) * stagger + 4.dp
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (v > 0) Text("$v", style = MaterialTheme.typography.labelSmall, color = if (i == highlight) Ink.text else Ink.faint)
                        Box(
                            Modifier.fillMaxWidth().height(barH)
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                .background(if (i == highlight) color else color.copy(alpha = 0.28f)),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(labels[i], style = MaterialTheme.typography.labelSmall, color = if (i == highlight) Ink.text else Ink.faint, minLines = if (labels.any { '\n' in it }) 2 else 1, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
