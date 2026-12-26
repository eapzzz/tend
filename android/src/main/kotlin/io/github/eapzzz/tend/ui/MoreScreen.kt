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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.mini.MiniApps
import java.time.ZoneId
import tend.core.GameStatus
import tend.core.coverage

/** Więcej: the parts of Tend that are not daily planning, as big tonal cards with a live line each. */
@Composable
fun MoreScreen(onSearch: () -> Unit = {}) {
    val ui = LocalUi.current
    val wishes by ui.repo.wishes.collectAsStateWithLifecycle()
    val games by ui.repo.games.collectAsStateWithLifecycle()
    val projects by ui.repo.projects.collectAsStateWithLifecycle()
    val done by ui.repo.doneTasks.collectAsStateWithLifecycle()
    val balance by ui.app.sync.balance.collectAsStateWithLifecycle()
    val weekStart = remember { Dates.today().minusDays((Dates.today().dayOfWeek.value - 1).toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() }

    val affordable = wishes.count { coverage(it.value.priceMinor, balance?.balanceMinor)?.affordable == true }
    val playing = games.filter { it.value.status == GameStatus.PLAYING }
    val doneThisWeek = done.count { (it.value.completedAt ?: 0) >= weekStart }
    val activeProjects = projects.count { !it.value.archived }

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
            Tile("Gry", "sports_esports", MaterialShapes.Clover4Leaf, Hue.of("deepblue").color, playing.firstOrNull()?.let { "Grasz: ${it.value.title}" } ?: if (games.isEmpty()) "Co grasz i co czeka" else "${games.count { it.value.status == GameStatus.QUEUED }} czeka", Route.Games),
            Tile("Wgląd", "insights", MaterialShapes.Sunny, Hue.of("leaf").color, if (doneThisWeek == 0) "Jak ci idzie" else "$doneThisWeek zrobione w tym tygodniu", Route.Stats),
            Tile("Projekty", "folder", MaterialShapes.Pentagon, Hue.of("marigold").color, if (activeProjects == 0) "Długie plany" else tend.core.Pl.plural(activeProjects.toLong(), "projekt", "projekty", "projektów").let { "$activeProjects $it" }, Route.Projects),
        ) + MiniApps.all.map { Tile(it.title, it.glyph, it.shape, it.hue, it.line(ui.app), Route.Mini(it.id), key = "mini:${it.id}") }
        tiles.chunked(2).forEachIndexed { row, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // A lone last tile takes the whole row and lies down, so it never leaves a hole.
                pair.forEachIndexed { i, t -> TileCard(t, row * 2 + i, wide = pair.size == 1, Modifier.weight(1f)) { ui.open(t.route) } }
            }
            Spacer(Modifier.height(12.dp))
        }
        Group {
            GroupRow("Ustawienia", glyph = "settings", sub = "Dzień, synchronizacja, wygląd, powiadomienia") { ui.open(Route.Settings) }
        }
        Spacer(Modifier.height(CapsuleClearance + 24.dp))
    }
}

/** [key] marks tiles whose screen grows out of them, see [Origins]. */
private class Tile(val title: String, val glyph: String, val shape: RoundedPolygon, val hue: Color, val line: String, val route: Route, val key: String? = null)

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
    if (t.key != null) DisposableEffect(t.key) { onDispose { Origins.rects.remove(t.key) } }
    val card = modifier.then(if (wide) Modifier else Modifier.aspectRatio(0.95f))
        .then(if (t.key != null) Modifier.onGloballyPositioned { Origins.rects[t.key] = it.boundsInRoot() } else Modifier)
        .graphicsLayer { scaleX = squash; scaleY = squash; alpha = rise.value; translationY = (1f - rise.value) * 40.dp.toPx() }
        .clip(RoundedCornerShape(28.dp)).background(Tones.container(t.hue))
        .clickable(source, ripple(color = Tones.onContainer(t.hue))) { haptics.tick(); onClick() }
        .padding(18.dp)
    val icon = @Composable {
        Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn }.clip(t.shape.toShape()).background(t.hue))
            Glyph(t.glyph, size = 30.dp, tint = t.hue.onTone)
        }
    }
    val words = @Composable {
        Text(t.title, style = Ty.navTitle, color = Tones.onContainer(t.hue), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(t.line, style = Ty.footnote, color = Tones.onContainer(t.hue).copy(alpha = 0.75f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    if (wide) Row(card, verticalAlignment = Alignment.CenterVertically) { icon(); Spacer(Modifier.width(16.dp)); Column(Modifier.weight(1f)) { words() } }
    else Column(card) { icon(); Spacer(Modifier.weight(1f)); words() }
}
