@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.eapzzz.tend.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.mini.MiniApps
import java.time.ZoneId
import tend.core.GameStatus
import tend.core.Pl

/** Więcej: the parts of Tend that are not daily planning, as big tonal cards with a live line each. */
@Composable
fun MoreScreen(onSearch: () -> Unit = {}) {
    val ui = LocalUi.current
    val wishes by ui.repo.wishes.collectAsStateWithLifecycle()
    val games by ui.repo.games.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val balance by ui.data.balance.collectAsStateWithLifecycle()
    val today = Dates.today()
    val weekStart = today.minusDays((today.dayOfWeek.value - 1).toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val affordable = usableBalance(balance).let { b -> wishes.count { coverageFor(it.value, b)?.affordable == true } }
    val queued = games.count { it.value.status == GameStatus.QUEUED }
    val playing = games.filter { it.value.status == GameStatus.PLAYING }
    val doneThisWeek = done.count { (it.value.completedAt ?: 0) >= weekStart }
    val activeProjects = projects.count { !it.value.archived }
    // Two tiles tapped at once: only the first one opens.
    fun grow(r: Route) { if (ui.stack.isEmpty()) ui.open(r) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(18.dp))
        Text("Więcej", style = Ty.largeTitle, modifier = Modifier.padding(start = 6.dp))
        Spacer(Modifier.height(18.dp))
        // Material's search bar: one tap opens the full search.
        Row(
            Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(Tok.control).clickable(onClick = onSearch).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Glyph("search", size = 24.dp, tint = Tok.text2)
            Spacer(Modifier.width(14.dp))
            Text("Szukaj w Tend", style = Ty.row, color = Tok.text2)
        }
        Spacer(Modifier.height(18.dp))
        val tiles = listOf(
            Tile("Zakupy", "shopping_bag", MaterialShapes.Cookie9Sided, Hue.of("coral").color, when { wishes.isEmpty() -> "Lista życzeń"; affordable > 0 -> "Stać cię na $affordable z ${wishes.size}"; else -> "${wishes.size} na liście" }, Route.Wishes),
            Tile("Gry", "sports_esports", MaterialShapes.Clover4Leaf, Hue.of("deepblue").color, playing.firstOrNull()?.let { "Grasz: ${it.value.title}" } ?: if (games.isEmpty()) "Co grasz i co czeka" else "$queued ${Pl.plural(queued.toLong(), "czeka", "czekają", "czeka")}", Route.Games),
            Tile("Wgląd", "insights", MaterialShapes.Sunny, Hue.of("leaf").color, if (doneThisWeek == 0) "Jak ci idzie" else "$doneThisWeek ${Pl.plural(doneThisWeek.toLong(), "zrobione", "zrobione", "zrobionych")} w tym tygodniu", Route.Stats),
            Tile("Projekty", "folder", MaterialShapes.Pentagon, Hue.of("marigold").color, if (activeProjects == 0) "Długie plany" else Pl.plural(activeProjects.toLong(), "projekt", "projekty", "projektów").let { "$activeProjects $it" }, Route.Projects),
        ) + MiniApps.all.map { Tile(it.title, it.glyph, it.shape, it.hue, it.line(ui.app), Route.Mini(it.id)) }
        tiles.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // A lone last tile takes the whole row and lies down, so it never leaves a hole.
                pair.forEachIndexed { i, t -> TileCard(t, row * 2 + i, wide = pair.size == 1, Modifier.weight(1f)) { grow(t.route) } }
            }
            Spacer(Modifier.height(12.dp))
        }
        SettingsRow { grow(Route.Settings) }
        Spacer(Modifier.height(CapsuleClearance + 24.dp))
    }
}

private class Tile(val title: String, val glyph: String, val shape: RoundedPolygon, val hue: Color, val line: String, val route: Route)

/** What the screen of [route] grows out of; the place stays empty while it is open. */
@Composable
private fun Modifier.grows(route: Route, seed: Seed): Modifier {
    val key = route.seed!!
    DisposableEffect(key) { onDispose { Seeds.all.remove(key) } }
    SideEffect { Seeds.all[key] = seed }
    return seed { seed.whole = it }.graphicsLayer { alpha = if (key in Seeds.away) 0f else 1f }
}

/** A big tonal card: a shaped icon that turns a little when pressed, the name, one live line. */
@Composable
private fun TileCard(t: Tile, index: Int, wide: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val turn by animateFloatAsState(if (pressed) 30f else 0f, Motion.fastSpatial(), label = "turn")
    val squash by animateFloatAsState(if (pressed) 0.96f else 1f, Motion.fastSpatial(), label = "squash")
    // Cards rise in one after another the first time the screen shows.
    val rise = remember { Animatable(if (reducedMotionFlag) 1f else 0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(40L * index); rise.animateTo(1f, Motion.spatial()) }
    val ink = Tones.onContainer(t.hue)
    val seed = remember(t.title, t.line, t.hue) { Seed(t.title, t.line, t.glyph, t.shape, t.hue, t.hue.onTone, Tones.container(t.hue), ink, ink.copy(alpha = 0.75f)).apply { press = { squash } } }
    val card = modifier.then(if (wide) Modifier else Modifier.aspectRatio(0.95f)).grows(t.route, seed)
        .graphicsLayer { scaleX = squash; scaleY = squash; alpha = rise.value; translationY = (1f - rise.value) * 40.dp.toPx() }
        .clip(RoundedCornerShape(seed.corner)).background(seed.card)
        .clickable(source, ripple(color = ink)) { haptics.tick(); onClick() }
        .padding(18.dp)
    val icon = @Composable {
        Box(Modifier.seed { seed.icon = it }.size(60.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn }.clip(t.shape.toShape()).background(t.hue))
            Glyph(t.glyph, size = 30.dp, tint = seed.glyphTint)
        }
    }
    val words = @Composable {
        Text(t.title, style = seed.nameStyle, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.seed { seed.title = it })
        Text(t.line, style = Ty.footnote, color = seed.lineInk, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.seed { seed.sub = it })
    }
    if (wide) Row(card, verticalAlignment = Alignment.CenterVertically) { icon(); Spacer(Modifier.width(16.dp)); Column(Modifier.weight(1f)) { words() } }
    else Column(card) { icon(); Spacer(Modifier.weight(1f)); words() }
}

/** Ustawienia: a quiet row, but it opens the way the tiles do. */
@Composable
private fun SettingsRow(onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val line = if (LocalUi.current.data.demo) "Tryb demo jest włączony, tu go wyłączysz" else "Dzień, synchronizacja, wygląd, powiadomienia"
    val seed = remember(Tok.card) {
        Seed("Ustawienia", line, "settings", MaterialShapes.Circle, Tok.secondaryContainer, Tok.onSecondaryContainer, Tok.card, Tok.text, Tok.text2, corner = 24.dp, nameStyle = Ty.rowStrong, glyphPart = 0.55f)
    }
    Row(
        Modifier.fillMaxWidth().grows(Route.Settings, seed).clip(RoundedCornerShape(seed.corner)).background(seed.card)
            .clickable { haptics.tick(); onClick() }.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.seed { seed.icon = it }.size(40.dp).clip(CircleShape).background(seed.hue), contentAlignment = Alignment.Center) { Glyph(seed.glyph, size = 22.dp, tint = seed.glyphTint) }
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(seed.name, style = seed.nameStyle, modifier = Modifier.seed { seed.title = it })
            Text(seed.line, style = Ty.footnote, color = seed.lineInk, modifier = Modifier.padding(top = 2.dp).seed { seed.sub = it })
        }
        Glyph("chevron_right", Modifier.padding(start = 4.dp), size = 22.dp, tint = Tok.text3)
    }
}
