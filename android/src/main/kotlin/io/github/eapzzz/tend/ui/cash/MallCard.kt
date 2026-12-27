package io.github.eapzzz.tend.ui.cash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.ui.Glyph
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ty
import io.github.eapzzz.tend.ui.reducedMotion
import io.github.eapzzz.tend.ui.rememberHaptics

/** Where in the mall the machine stands: a small model of it that pulls its floors apart, and the way in a line of words. */
@Composable
internal fun InsideCard(room: CashState.Room, hue: Color, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val haptics = rememberHaptics()
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val calm = reducedMotion()
    val m = room.model
    val scene = remember(m) { MallScene(m, calm, density) }
    val art = remember { MallArt(context) }
    val flags = remember(room) {
        listOfNotNull(
            room.tour?.from?.spot?.let { Flag("door", it.x / 10f, it.y / 10f, m.levels.indexOf(it.level)) },
            room.spot?.let { Flag("to", it.x / 10f, it.y / 10f, m.levels.indexOf(it.level)) },
        ).filter { it.floor >= 0 }
    }
    LaunchedEffect(scene) { scene.overview(); scene.run { false } }
    LaunchedEffect(room.tour) { scene.go(room.tour) }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Tok.card).clickable(onClickLabel = "Otwórz plan galerii") { haptics.tick(); onOpen() }) {
        Canvas(Modifier.fillMaxWidth().height(208.dp).clipToBounds().onSizeChanged { scene.room(it.width.toFloat(), it.height.toFloat(), 0f, 0f) }) {
            scene.frame
            drawRect(Brush.radialGradient(listOf(hue.copy(alpha = 0.16f), Color.Transparent), Offset(size.width / 2, size.height / 2), size.width * 0.6f))
            m.draw(drawContext.canvas.nativeCanvas, scene.look(room.spot?.room, null, hue, flags), art)
        }
        Row(Modifier.padding(start = 18.dp, end = 14.dp, bottom = 16.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(room.spot?.let { levelWords(it.level) + if (it.sure) "" else ", prawdopodobnie" } ?: "Na którym piętrze?", style = Ty.navTitle)
                Text(
                    if (room.spot == null) "Nikt tego nie podaje. Możesz wskazać na planie."
                    else listOfNotNull(room.beside.takeIf { it.isNotEmpty() }?.let { "Obok: " + it.joinToString(", ") }, room.tour?.let { "${insideWords(it.route.seconds)} od wejścia" }).joinToString(" · ").ifEmpty { room.mall.name },
                    style = Ty.meta, color = Tok.text2, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Box(Modifier.padding(start = 10.dp)) { Glyph("chevron_right", size = 24.dp, tint = Tok.text3) }
        }
    }
}
