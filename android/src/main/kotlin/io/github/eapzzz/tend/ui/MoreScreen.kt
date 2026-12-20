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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(
                "Zakupy", "shopping_bag", MaterialShapes.Cookie9Sided.toShape(), Hue.of("coral").color, 0,
                when { wishes.isEmpty() -> "Lista życzeń"; affordable > 0 -> "Stać cię na $affordable z ${wishes.size}"; else -> "${wishes.size} na liście" },
                Modifier.weight(1f),
            ) { ui.open(Route.Wishes) }
            Tile(
                "Gry", "sports_esports", MaterialShapes.Clover4Leaf.toShape(), Hue.of("deepblue").color, 1,
                playing.firstOrNull()?.let { "Grasz: ${it.value.title}" } ?: if (games.isEmpty()) "Co grasz i co czeka" else "${games.count { it.value.status == GameStatus.QUEUED }} czeka",
                Modifier.weight(1f),
            ) { ui.open(Route.Games) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile(
                "Wgląd", "insights", MaterialShapes.Sunny.toShape(), Hue.of("leaf").color, 2,
                if (doneThisWeek == 0) "Jak ci idzie" else "$doneThisWeek zrobione w tym tygodniu",
                Modifier.weight(1f),
            ) { ui.open(Route.Stats) }
            Tile(
                "Projekty", "folder", MaterialShapes.Pentagon.toShape(), Hue.of("marigold").color, 3,
                if (activeProjects == 0) "Długie plany" else tend.core.Pl.plural(activeProjects.toLong(), "projekt", "projekty", "projektów").let { "$activeProjects $it" },
                Modifier.weight(1f),
            ) { ui.open(Route.Projects) }
        }
        Spacer(Modifier.height(12.dp))
        Group {
            GroupRow("Ustawienia", glyph = "settings", sub = "Dzień, synchronizacja, wygląd, powiadomienia") { ui.open(Route.Settings) }
        }
        Spacer(Modifier.height(CapsuleClearance + 24.dp))
    }
}

/** A big tonal card: a shaped icon that turns a little when pressed, the name, one live line. */
@Composable
private fun Tile(title: String, glyph: String, shape: Shape, hue: Color, index: Int, line: String, modifier: Modifier, onClick: () -> Unit) {
    val haptics = rememberHaptics()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val turn by animateFloatAsState(if (pressed) 30f else 0f, Motion.fastSpatial(), label = "turn")
    val squash by animateFloatAsState(if (pressed) 0.96f else 1f, Motion.fastSpatial(), label = "squash")
    // Cards rise in one after another the first time the screen shows.
    val rise = remember { Animatable(if (reducedMotionFlag) 1f else 0f) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(40L * index); rise.animateTo(1f, Motion.spatial()) }
    Column(
        modifier.aspectRatio(0.95f)
            .graphicsLayer { scaleX = squash; scaleY = squash; alpha = rise.value; translationY = (1f - rise.value) * 40.dp.toPx() }
            .clip(RoundedCornerShape(28.dp)).background(Tones.container(hue))
            .clickable(source, ripple(color = Tones.onContainer(hue))) { haptics.tick(); onClick() }
            .padding(18.dp),
    ) {
        Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = turn }.clip(shape).background(hue))
            Glyph(glyph, size = 30.dp, tint = hue.onTone)
        }
        Spacer(Modifier.weight(1f))
        Text(title, style = Ty.navTitle, color = Tones.onContainer(hue))
        Text(line, style = Ty.footnote, color = Tones.onContainer(hue).copy(alpha = 0.75f), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
