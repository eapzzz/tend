package io.github.eapzzz.tend.widget

import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import io.github.eapzzz.tend.MainActivity
import io.github.eapzzz.tend.PanelActivity
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.notify.Badges
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.home.colour
import io.github.eapzzz.tend.ui.home.isScene
import io.github.eapzzz.tend.ui.onTone
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import tend.core.home.Kind
import tend.core.home.Pick
import tend.core.home.Room
import tend.core.home.Thing
import tend.core.home.glyph

/** One button of the widget. [on] is the last thing the house said, which may be a while ago. */
private class Knob(val id: String, val name: String, val glyph: String, val thing: Thing?)

/** "Dom": the first scenes and things at hand, as many as there is room for. */
class HomeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as Tend
        val day = Widgets.day.value ?: Widgets.read(app)
        provideContent {
            val house by app.home.house.collectAsState()
            val picks by app.home.picks.collectAsState()
            val things by app.home.things.collectAsState()
            Look(day) { if (house == null) Empty() else Knobs(picks.filter { Thing(it.id, "").kind !in setOf(Kind.CLIMATE, Kind.SENSOR) }.map { p -> knob(p, things[p.id]) }) }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) = provideContent {
        Look(Widgets.sample()) {
            Knobs(listOf(Triple("Film", "movie", ""), Triple("Wieczór", "wb_twilight", ""), Triple("Poranek", "sunny", ""), Triple("Dobranoc", "bedtime", ""), Triple("Biurko", "table_lamp", "light"), Triple("Sofa", "light", ""), Triple("Telewizor", "tv", ""), Triple("Ekspres", "coffee", ""))
                .mapIndexed { i, (n, g, on) -> Knob(if (i < 4) "scene.$i" else "light.$i", n, g, Thing("light.$i", if (on.isEmpty()) "off" else "on")) })
        }
    }

    private fun knob(p: Pick, t: Thing?) = Knob(p.id, p.name ?: (t ?: Room.routine(p.id) ?: Thing(p.id, "")).name, p.glyph ?: (t ?: Thing(p.id, "")).glyph, t)

    @Composable
    private fun Empty() = Row(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp).background(Tok.card.p).padding(16.dp).clickable(actionStartActivity(MainActivity.intent(LocalContext.current, "mini/home"))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(ImageProvider(Badges.symbol(LocalContext.current, "home", px(48.dp), Tok.accent.toArgb(), Tok.onAccent.toArgb())), null, GlanceModifier.size(48.dp))
        Text("Połącz z Home Assistantem", style = style(15.sp, Tok.text), maxLines = 2, modifier = GlanceModifier.padding(start = 12.dp))
    }

    @Composable
    private fun Knobs(all: List<Knob>) {
        val size = LocalSize.current
        val across = ((size.width.value - 16) / 76).toInt().coerceIn(1, 6)
        val down = ((size.height.value - 12) / 82).toInt().coerceIn(1, 4)
        val room = across * down
        // Things keep up to half of the room, or a long list of scenes would push the lamps out.
        val (scenes, things) = all.partition { isScene(it.id) }
        val shown = scenes.take(room - things.size.coerceAtMost(room / 2)).let { it + things.take(room - it.size) }
        val lines = if ((size.height.value - 16) / down >= 96) 2 else 1
        Column(
            GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp).background(Tok.card.p).padding(8.dp).clickable(actionStartActivity(PanelActivity.intent(LocalContext.current))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            shown.chunked(across).forEach { some ->
                Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    some.forEach { Button(it, lines, GlanceModifier.defaultWeight()) }
                    repeat(across - some.size) { Box(GlanceModifier.defaultWeight()) {} }
                }
            }
        }
    }

    @Composable
    private fun Button(k: Knob, lines: Int, modifier: GlanceModifier) {
        val tap by TapAction.last.collectAsState()
        val mine = tap?.takeIf { it.first == k.id }
        val scene = isScene(k.id)
        val lit = mine?.second == TapAction.GOING || !scene && k.thing?.on == true
        val disc = if (lit) k.thing?.takeIf { !scene }?.colour() ?: Tok.accent else if (scene) Tok.secondaryContainer else Tok.control
        val ink = if (lit) disc.onTone else if (scene) Tok.onSecondaryContainer else Tok.text
        Column(modifier.cornerRadius(20.dp).clickable(actionRunCallback<TapAction>(actionParametersOf(TapAction.ID to k.id))), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(ImageProvider(Badges.symbol(LocalContext.current, k.glyph, px(50.dp), disc.toArgb(), ink.toArgb())), k.name, GlanceModifier.size(50.dp))
            val failed = mine?.second == TapAction.FAILED
            Text(if (failed) "Nie wyszło" else k.name, style = style(12.sp, if (failed) Tok.danger else Tok.text, false).copy(textAlign = TextAlign.Center), maxLines = lines, modifier = GlanceModifier.padding(top = 3.dp, start = 2.dp, end = 2.dp))
        }
    }
}

class HomeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HomeWidget()
}

/** One tap on the widget: lights up at once, then asks the house and shows what came of it. */
class TapAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ID] ?: return
        val app = context.applicationContext as Tend
        last.value = id to GOING
        HomeWidget().updateAll(app)
        val done = app.home.tap(id)
        last.value = if (done) null else id to FAILED
        HomeWidget().updateAll(app)
        if (!done) { delay(2_000); last.compareAndSet(id to FAILED, null); HomeWidget().updateAll(app) }
    }

    companion object {
        val ID = ActionParameters.Key<String>("id")
        const val GOING = 1
        const val FAILED = 2
        val last = MutableStateFlow<Pair<String, Int>?>(null)
    }
}

/** The Quick Settings tile: pull down, tap, and the house lies over whatever was there. */
class HomeTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        if (isLocked) unlockAndRun(::open) else open()
    }

    private fun open() {
        val intent = PanelActivity.intent(this)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 1, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        else @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") startActivityAndCollapse(intent)
    }
}
