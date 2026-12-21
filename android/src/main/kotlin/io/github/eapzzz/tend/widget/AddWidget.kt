package io.github.eapzzz.tend.widget

import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.compose.runtime.Composable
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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.Text
import io.github.eapzzz.tend.CaptureActivity
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.notify.Badges
import io.github.eapzzz.tend.ui.Tok

/** "Dodaj": the app's + on the home screen; stretched, it looks like the field it opens. */
class AddWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(48.dp, 48.dp), DpSize(170.dp, 48.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as Tend
        // The process may be cold; colours come with the day.
        val day = Widgets.day.value ?: Widgets.read(app)
        provideContent { Look(day) { Content() } }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { Look(Widgets.sample()) { Content() } }
    }

    @Composable
    private fun Content() {
        val context = LocalContext.current
        val open = actionStartActivity(CaptureActivity.intent(context))
        if (LocalSize.current.width < 170.dp) Box(GlanceModifier.fillMaxSize().appWidgetBackground().clickable(open), contentAlignment = Alignment.Center) {
            Image(ImageProvider(Badges.symbol(context, "add", px(64.dp), Tok.accent.toArgb(), Tok.onAccent.toArgb())), "Dodaj zadanie", GlanceModifier.fillMaxSize())
        } else Row(
            GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp).background(Tok.accentContainer.p).padding(start = 20.dp, end = 8.dp).clickable(open),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Co masz w głowie?", style = style(16.sp, Tok.onAccentContainer), maxLines = 1, modifier = GlanceModifier.defaultWeight())
            Image(ImageProvider(Badges.symbol(context, "add", px(44.dp), Tok.accent.toArgb(), Tok.onAccent.toArgb())), "Dodaj zadanie", GlanceModifier.size(44.dp))
        }
    }
}

class AddWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = AddWidget()
}

/** The Quick Settings tile: pull down, tap, type. */
class AddTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    override fun onClick() {
        if (isLocked) unlockAndRun(::openCapture) else openCapture()
    }

    private fun openCapture() {
        val intent = CaptureActivity.intent(this)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        else @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated") startActivityAndCollapse(intent)
    }
}
