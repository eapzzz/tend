package io.github.eapzzz.tend.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.eapzzz.tend.data.Entry
import io.github.eapzzz.tend.data.Web
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay
import tend.core.Game
import tend.core.GameStatus
import tend.core.Pl
import tend.core.Steam
import tend.core.SteamApp

val GameStatus.label get() = when (this) {
    GameStatus.QUEUED -> "W kolejce"
    GameStatus.PLAYING -> "Gram"
    GameStatus.PAUSED -> "Pauza"
    GameStatus.COMPLETED -> "Ukończona"
    GameStatus.DROPPED -> "Odłożona"
}

private enum class Shelf(val label: String, val glyph: String, val statuses: Set<GameStatus>) {
    PLAYING("Gram", "sports_esports", setOf(GameStatus.PLAYING, GameStatus.PAUSED)),
    QUEUE("Kolejka", "pending", setOf(GameStatus.QUEUED)),
    DONE("Ukończone", "emoji_events", setOf(GameStatus.COMPLETED)),
    SHELVED("Odłożone", "bedtime", setOf(GameStatus.DROPPED)),
}

private fun dateOf(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

/** Moving into a status stamps the matching date once; moving out never erases history. */
private fun Game.withStatus(s: GameStatus, now: Long = System.currentTimeMillis()) = copy(
    status = s,
    startedAt = if (s == GameStatus.PLAYING) startedAt ?: now else startedAt,
    finishedAt = if (s == GameStatus.COMPLETED) finishedAt ?: now else finishedAt,
)

@Composable
fun GamesScreen() {
    val ui = LocalUi.current
    val games by ui.repo.games.collectAsStateWithLifecycle()
    val byShelf = remember(games) { Shelf.entries.associateWith { s -> games.filter { it.value.status in s.statuses } } }
    var shelf by rememberSaveable { mutableStateOf(if (games.none { it.value.status in Shelf.PLAYING.statuses }) Shelf.QUEUE else Shelf.PLAYING) }
    var adding by remember { mutableStateOf(false) }
    var rolling by remember { mutableStateOf(false) }
    val haptics = rememberHaptics()
    val playing = byShelf.getValue(Shelf.PLAYING)
    val queue = byShelf.getValue(Shelf.QUEUE)

    LazyColumn(Modifier.fillMaxSize()) {
        full("header") {
            TabHeader("Gry", when {
                games.isEmpty() -> "Co chcesz ograć?"
                playing.isNotEmpty() -> "W trakcie: " + playing.joinToString(", ") { it.value.title }
                queue.isNotEmpty() -> "${queue.size} ${Pl.plural(queue.size.toLong(), "gra czeka", "gry czekają", "gier czeka")} w kolejce"
                else -> "Wszystko ograne"
            }) {
                if (queue.size > 1) RoundIcon(Icons.Rounded.Casino, "Wylosuj grę") { haptics.tick(); rolling = true }
                RoundIcon(Icons.Rounded.Add, "Dodaj grę") { adding = true }
            }
        }
        if (games.isNotEmpty()) full("shelves") {
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(Shelf.entries) { s ->
                    val n = byShelf.getValue(s).size
                    Pill(if (n > 0) "${s.label} $n" else s.label, selected = shelf == s, glyph = s.glyph) { haptics.tick(); shelf = s }
                }
            }
        }
        val list = byShelf.getValue(shelf)
        if (games.isEmpty()) full("empty") {
            EmptyState("sports_esports", "Półka czeka", "Wyszukaj grę w Steamie: okładkę i grafiki pobiorę sam. Gry spoza Steama też możesz dodać.") {
                BigButton("Dodaj grę", icon = Icons.Rounded.Add) { adding = true }
            }
        } else if (list.isEmpty()) full("shelf-empty") {
            EmptyState(shelf.glyph, when (shelf) {
                Shelf.PLAYING -> "Teraz nic nie grasz"
                Shelf.QUEUE -> "Kolejka pusta"
                Shelf.DONE -> "Jeszcze nic ukończonego"
                Shelf.SHELVED -> "Nic odłożonego"
            }, when (shelf) {
                Shelf.PLAYING -> if (queue.isNotEmpty()) "Wylosuj coś z kolejki kostką u góry albo wybierz sam." else "Dodaj grę, w którą chcesz zagrać."
                Shelf.QUEUE -> "Dodaj gry, na które masz ochotę."
                Shelf.DONE -> "Ukończone gry trafią tutaj razem z oceną."
                Shelf.SHELVED -> "Odłożenie gry to też decyzja. Bez wyrzutów."
            })
        } else if (shelf == Shelf.PLAYING) {
            list.sortedBy { it.value.status.ordinal }.forEach { g -> full("p-" + g.id) { NowPlayingCard(g, Modifier.animateItem()) { ui.open(Route.Game(g.id)) } } }
        } else {
            val sorted = when (shelf) {
                Shelf.DONE -> list.sortedByDescending { it.value.finishedAt ?: it.value.createdAt }
                else -> list.sortedByDescending { it.value.createdAt }
            }
            items(sorted.chunked(3), key = { row -> row.joinToString { it.id } }) { row ->
                Row(Modifier.animateItem().padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { g ->
                        Column(Modifier.weight(1f).pressable { ui.open(Route.Game(g.id)) }) {
                            GameCover(g, Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Text(g.value.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            g.value.rating?.let { Text("★".repeat(it), style = MaterialTheme.typography.labelSmall, color = Ink.marigold) }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        bottomClearance()
    }

    if (adding) AddGameSheet(games) { adding = false }
    if (rolling && queue.isNotEmpty()) DiceSheet(queue) { rolling = false }
}

private fun LazyListScope.full(key: String, content: @Composable androidx.compose.foundation.lazy.LazyItemScope.() -> Unit) = item(key = key, content = content)

/** Portrait cover: own URL, then Steam's library capsule, then its wide header, then a coloured card. */
@Composable
fun GameCover(g: Entry<Game>, modifier: Modifier) {
    val id = g.value.steamAppId
    val urls = remember(g.value.coverUrl, id) { listOfNotNull(g.value.coverUrl, id?.let(Steam::cover), id?.let(Steam::header)) }
    var idx by remember(urls) { mutableIntStateOf(0) }
    val hue = Hue.auto(g.id)
    Box(
        modifier.aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium)
            .background(Brush.verticalGradient(listOf(hue.color.copy(alpha = 0.5f), Ink.surface2))),
    ) {
        if (idx < urls.size) {
            val wide = id != null && urls[idx] == Steam.header(id)
            AsyncImage(
                urls[idx], g.value.title, onError = { idx++ },
                contentScale = if (wide) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (wide) Text(g.value.title, style = MaterialTheme.typography.labelLarge, maxLines = 2, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
        } else Text(g.value.title, style = MaterialTheme.typography.titleMedium, maxLines = 4, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
    }
}

@Composable
private fun GameHero(g: Entry<Game>, modifier: Modifier) {
    val id = g.value.steamAppId
    val urls = remember(id) { listOfNotNull(id?.let(Steam::hero), id?.let(Steam::header)) }
    var idx by remember(urls) { mutableIntStateOf(0) }
    val hue = Hue.auto(g.id)
    Box(modifier.background(Brush.linearGradient(listOf(hue.color.copy(alpha = 0.55f), Ink.surface1)))) {
        if (idx < urls.size) AsyncImage(urls[idx], null, onError = { idx++ }, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun NowPlayingCard(g: Entry<Game>, modifier: Modifier, onOpen: () -> Unit) {
    val v = g.value
    Column(modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(Ink.surface1).pressable(onClick = onOpen)) {
        Box(Modifier.fillMaxWidth().height(150.dp)) {
            GameHero(g, Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Ink.surface1), startY = 120f)))
            if (v.status == GameStatus.PAUSED) Pill("Pauza", Modifier.align(Alignment.TopEnd).padding(12.dp), emoji = "⏸️")
            Text(v.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 18.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 16.dp)) {
            if (v.leftOff.isNullOrBlank()) Text("Dotknij, by zapisać, gdzie skończyłeś", style = MaterialTheme.typography.bodyMedium, color = Ink.faint)
            else {
                Text("Skończyłem na", style = MaterialTheme.typography.labelMedium, color = Ink.muted)
                Text(v.leftOff!!, style = MaterialTheme.typography.bodyLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            v.startedAt?.let { Spacer(Modifier.height(6.dp)); Meta("od ${Dates.dayMonth(dateOf(it))}", emoji = "🕹️") }
        }
    }
}

@Composable
private fun AddGameSheet(existing: List<Entry<Game>>, onDismiss: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    var term by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SteamApp>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var offline by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(GameStatus.QUEUED) }
    LaunchedEffect(term) {
        searching = false
        offline = false
        if (term.trim().length < 2) { results = emptyList(); return@LaunchedEffect }
        delay(350) // wait for typing to pause
        searching = true
        val found = Web.steam(term)
        results = found.orEmpty()
        offline = found == null
        searching = false
    }
    fun add(title: String, steamId: Long?) {
        haptics.confirm()
        ui.launch { ui.repo.saveGame(null, Game(title.trim(), System.currentTimeMillis(), steamAppId = steamId).withStatus(status)) }
        ui.toast(if (status == GameStatus.PLAYING) "Miłej gry: $title" else "W kolejce: $title")
        onDismiss()
    }
    TendSheet(onDismiss) {
        Text("Dodaj grę", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(14.dp))
        SoftField(
            term, { term = it }, "Szukaj w Steamie albo wpisz tytuł", icon = Icons.Rounded.Search,
            trailing = { if (searching) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Ink.marigold) },
        )
        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Do kolejki", selected = status == GameStatus.QUEUED, glyph = "pending") { status = GameStatus.QUEUED }
            Pill("Gram teraz", selected = status == GameStatus.PLAYING, glyph = "sports_esports") { status = GameStatus.PLAYING }
        }
        results.take(6).forEach { app ->
            val have = existing.any { it.value.steamAppId == app.id }
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(enabled = !have) { add(app.name, app.id) }.padding(vertical = 6.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(Steam.header(app.id), null, contentScale = ContentScale.Crop, modifier = Modifier.width(96.dp).height(45.dp).clip(RoundedCornerShape(8.dp)).background(Ink.surface2))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (have) Text("już jest na liście", style = MaterialTheme.typography.bodySmall, color = Ink.muted)
                }
                Icon(if (have) Icons.Rounded.Check else Icons.Rounded.Add, if (have) null else "Dodaj", tint = Ink.muted)
            }
        }
        if (offline) Text("Steam nie odpowiada. Możesz dodać grę bez niego.", style = MaterialTheme.typography.bodySmall, color = Ink.muted, modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
        if (term.isNotBlank()) GroupRow("Dodaj „${term.trim()}” bez Steama", emoji = "✍️", chevron = false, onClick = { add(term, null) })
        else Text(
            "Okładkę, grafikę i link do sklepu pobiorę ze Steama.",
            style = MaterialTheme.typography.bodySmall, color = Ink.faint,
        )
    }
}

@Composable
private fun DiceSheet(queue: List<Entry<Game>>, onDismiss: () -> Unit) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    var pick by remember { mutableStateOf(queue.random()) }
    TendSheet(onDismiss) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Może dziś…", style = MaterialTheme.typography.titleMedium, color = Ink.muted)
            Spacer(Modifier.height(14.dp))
            AnimatedContent(pick, transitionSpec = { (scaleIn(initialScale = 0.85f) + fadeIn()) togetherWith fadeOut() }, label = "dice") { g ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GameCover(g, Modifier.width(160.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(g.value.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill("Jeszcze raz", emoji = "🎲") { haptics.tick(); pick = (queue - pick).randomOrNull() ?: pick }
                BigButton("Zaczynam") {
                    val g = pick
                    ui.launch { ui.repo.saveGame(g.id, g.value.withStatus(GameStatus.PLAYING)) }
                    ui.toast("Miłej gry: ${g.value.title}")
                    onDismiss()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameScreen(id: String) {
    val ui = LocalUi.current
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val games by ui.repo.games.collectAsStateWithLifecycle()
    val e = games.firstOrNull { it.id == id } ?: return Gone(Route.Game(id))
    val latest by rememberUpdatedState(e)
    val g = e.value
    val hue = Hue.auto(e.id)
    var leftOff by remember(id) { mutableStateOf(g.leftOff.orEmpty()) }
    var note by remember(id) { mutableStateOf(g.note.orEmpty()) }
    var burst by remember { mutableIntStateOf(0) }
    var gone by remember { mutableStateOf(false) }
    fun keepNotes() {
        val cur = latest.value
        if (!gone && (leftOff.trim() != cur.leftOff.orEmpty() || note.trim() != cur.note.orEmpty()))
            ui.launch { ui.repo.saveGame(id, cur.copy(leftOff = leftOff.trim().ifBlank { null }, note = note.trim().ifBlank { null })) }
    }
    // Typing saves itself shortly after you pause, and at once when you leave.
    LaunchedEffect(leftOff, note) { delay(700); keepNotes() }
    DisposableEffect(id) { onDispose { keepNotes() } }
    fun save(change: (Game) -> Game) = ui.launch { ui.repo.saveGame(id, change(latest.value)) }

    LazyColumn(Modifier.fillMaxSize().background(Ink.night)) {
        item(key = "hero") {
            Box(Modifier.fillMaxWidth().height(330.dp)) {
                GameHero(e, Modifier.fillMaxWidth().height(250.dp))
                Box(Modifier.fillMaxWidth().height(250.dp).background(Brush.verticalGradient(listOf(Ink.night.copy(alpha = 0.35f), Color.Transparent, Ink.night))))
                DetailHeader {
                    g.steamAppId?.let { sid ->
                        RoundIcon(Icons.Rounded.OpenInNew, "Otwórz w Steamie", bg = Ink.surface2.copy(alpha = 0.7f)) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://store.steampowered.com/app/$sid"))) }
                        }
                    }
                }
                Row(Modifier.align(Alignment.BottomStart).padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
                    Box(contentAlignment = Alignment.Center) {
                        GameCover(e, Modifier.width(100.dp))
                        Burst(burst, Ink.marigold, Modifier.size(160.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.padding(bottom = 6.dp)) {
                        Text(g.title, style = MaterialTheme.typography.headlineMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(g.status.label, g.platform).joinToString(", "),
                            style = MaterialTheme.typography.bodyMedium, color = Ink.muted,
                        )
                    }
                }
            }
        }
        item(key = "body") {
            Column(Modifier.padding(horizontal = 20.dp)) {
                SectionTitle("Status")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GameStatus.entries.forEach { s ->
                        Pill(s.label, selected = g.status == s, hue = hue) {
                            if (s == g.status) return@Pill
                            haptics.tick()
                            if (s == GameStatus.COMPLETED) { burst++; haptics.confirm() }
                            save { it.withStatus(s) }
                        }
                    }
                }
                if (g.status == GameStatus.COMPLETED || g.rating != null) {
                    SectionTitle("Ocena")
                    Row {
                        (1..5).forEach { n ->
                            Icon(
                                if ((g.rating ?: 0) >= n) Icons.Rounded.Star else Icons.Rounded.StarBorder, "$n z 5",
                                Modifier.size(40.dp).clip(CircleShape).clickable { haptics.tick(); save { it.copy(rating = if (it.rating == n) null else n) } }.padding(4.dp),
                                tint = Ink.marigold,
                            )
                        }
                    }
                }
                SectionTitle("Gdzie skończyłem")
                SoftField(leftOff, { leftOff = it }, "Np. przed bossem w kanałach, mam 3 mikstury", singleLine = false, accent = hue.color)
                SectionTitle("Platforma")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PC", "Steam Deck", "PlayStation", "Switch", "Xbox", "Telefon").forEach { p ->
                        Pill(p, selected = g.platform == p, hue = hue) { haptics.tick(); save { it.copy(platform = if (it.platform == p) null else p) } }
                    }
                }
                SectionTitle("Historia")
                Group {
                    GroupRow("Dodana", emoji = "📥", value = Dates.dayMonth(dateOf(g.createdAt)))
                    g.startedAt?.let { GroupDivider(); GroupRow("Zaczęta", emoji = "🕹️", value = Dates.dayMonth(dateOf(it))) }
                    g.finishedAt?.let { GroupDivider(); GroupRow("Ukończona", emoji = "🏆", value = Dates.dayMonth(dateOf(it))) }
                }
                SectionTitle("Notatka")
                SoftField(note, { note = it }, "Z kim grać, jakie mody, co sprawdzić…", singleLine = false, accent = hue.color)
                Spacer(Modifier.height(18.dp))
                Pill("Usuń z listy", icon = Icons.Rounded.DeleteOutline) {
                    gone = true
                    ui.launch {
                        ui.repo.deleteGame(e)
                        ui.undoable("Usunięto: ${g.title}") { ui.repo.saveGame(id, g) }
                    }
                    ui.back()
                }
                Spacer(Modifier.height(40.dp))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}
