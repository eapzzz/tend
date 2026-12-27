package io.github.eapzzz.tend.ui.cash

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.eapzzz.tend.cash.Fix
import io.github.eapzzz.tend.ui.PrimaryButton
import io.github.eapzzz.tend.ui.RoundButton
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ty
import tend.core.cash.Offer
import tend.core.cash.sign

/**
 * The owner puts a machine where it really stands: the pin waits in the middle and the map moves
 * under it, close enough to read house numbers. For places every public list has wrong.
 */
@Composable
internal fun Placing(o: Offer, control: MapControl, fix: Fix?, bar: Dp, foot: Dp, onClose: () -> Unit, onSave: (Pair<Double, Double>) -> Unit) {
    val density = LocalDensity.current
    var tall by remember { mutableIntStateOf(0) }
    val look = Look.of(o.fee)
    LaunchedEffect(tall) {
        if (tall == 0) return@LaunchedEffect
        control.top = with(density) { bar.roundToPx() }; control.bottom = tall
        control.show(o.point.lat, o.point.lon, 18.0)
    }
    val context = LocalContext.current
    val pin = remember(look) { MapArt(context).draw(MapArt.pinName(look, o.point.sign))!!.asImageBitmap() }
    var room by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize().onSizeChanged { room = it.height }) {
        // Its tip is the place that gets saved, see MapControl.middle.
        if (tall > 0) Image(pin, "Tu stanie znacznik", Modifier.align(Alignment.TopCenter).offset { IntOffset(0, control.top + (room - control.top - control.bottom) / 2 - pin.height + MapArt.PIN_FOOT.dp.roundToPx()) })
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { tall = it.height }.clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Tok.sheet)
                .clickable(interactionSource = null, indication = null) {}.padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = foot + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Gdzie naprawdę stoi?", style = Ty.navTitle)
                    Text("Przesuń mapę tak, żeby czubek pinezki był dokładnie tam, gdzie maszyna. Zapamiętam to tylko w tym telefonie.", style = Ty.meta, color = Tok.text2, modifier = Modifier.padding(top = 4.dp))
                }
                RoundButton("close", size = 44.dp, label = "Anuluj", onClick = onClose)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Zapisz", Modifier.weight(1f), color = look.color, glyph = "check") { control.middle()?.let(onSave) }
                PrimaryButton("Stoję przy nim", Modifier.weight(1.3f), enabled = fix != null, color = Tok.secondaryContainer, glyph = "my_location") { fix?.let { control.show(it.lat, it.lon, 19.0) } }
            }
        }
    }
}
