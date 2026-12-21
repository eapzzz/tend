package io.github.eapzzz.tend.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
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
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import io.github.eapzzz.tend.CaptureActivity
import io.github.eapzzz.tend.MainActivity
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.data.Entry
import io.github.eapzzz.tend.notify.Badges
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Tones
import io.github.eapzzz.tend.ui.onTone
import io.github.eapzzz.tend.ui.priorityColor
import io.github.eapzzz.tend.ui.tendScheme
import kotlin.math.roundToInt
import tend.core.Palette
import tend.core.School
import tend.core.Task
import tend.core.TaskOrder
import kotlinx.datetime.toKotlinLocalDate

/** "Dziś": the current thing in its colour, then the rest of the day with checks that work here. */
class TodayWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(STRIP, SQUARE, WIDE, LIST, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as Tend
        Widgets.day.value = Widgets.read(app)
        provideContent {
            val day by Widgets.day.collectAsState()
            day?.let { Look(it) { Content(it) } }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { Look(Widgets.sample()) { Content(Widgets.sample()) } }
    }

    companion object {
        private val STRIP = DpSize(110.dp, 48.dp)
        private val SQUARE = DpSize(110.dp, 110.dp)
        private val WIDE = DpSize(230.dp, 48.dp)
        private val LIST = DpSize(230.dp, 150.dp)
        private val TALL = DpSize(230.dp, 260.dp)
    }

    @Composable
    private fun Content(day: HomeDay) {
        val size = LocalSize.current
        when {
            size.height >= LIST.height && size.width >= LIST.width -> DayList(day, tall = size.height >= TALL.height)
            size.height >= SQUARE.height -> Square(day)
            else -> Strip(day, wide = size.width >= WIDE.width)
        }
    }
}

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

/** Ticks a task off from the home screen. */
class CheckAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        parameters[ID]?.let { Widgets.check(context.applicationContext as Tend, it) }
    }

    companion object { val ID = ActionParameters.Key<String>("id") }
}

/** Widgets draw without the app's theme, so they set its colours themselves. */
@Composable
internal fun Look(day: HomeDay, content: @Composable () -> Unit) {
    Tok.follow(tendScheme(LocalContext.current, day.wallpaper, day.accent))
    content()
}

internal val Color.p get() = ColorProvider(this)

internal fun style(size: TextUnit, color: Color, bold: Boolean = true, strike: Boolean = false) =
    TextStyle(color.p, size, if (bold) FontWeight.Bold else FontWeight.Medium, textDecoration = if (strike) TextDecoration.LineThrough else null)

@Composable
internal fun px(dp: Dp) = (dp.value * LocalContext.current.resources.displayMetrics.density).roundToInt()

private fun colorOf(t: Task) = Tok.palette(Palette.key(t.color) ?: Palette.DEFAULT)

private fun hours(t: Task): String? = t.plannedTime?.let { s -> s + (t.durationMin?.takeIf { it > 0 }?.let { "–" + Dates.hhmm((School.minutes(s) + it) % (24 * 60)) } ?: "") }

/** "do 13:30" while it runs, "o 15:00" before. */
private fun whenText(t: Task, running: Boolean) = if (running) t.durationMin?.takeIf { it > 0 }?.let { "do ${Dates.hhmm((School.minutes(t.plannedTime!!) + it) % (24 * 60))}" } ?: "teraz" else "o ${t.plannedTime}"

@Composable
private fun Badge(t: Task, size: Dp, cookie: Boolean) = Image(ImageProvider(Badges.icon(LocalContext.current, t, px(size), cookie = cookie)), null, GlanceModifier.size(size))

@Composable
private fun Check(e: Entry<Task>, ring: Color, ink: Color, done: Boolean) {
    Box(
        GlanceModifier.size(44.dp).cornerRadius(22.dp).clickable(actionRunCallback<CheckAction>(actionParametersOf(CheckAction.ID to e.id))), contentAlignment = Alignment.Center,
    ) { Image(ImageProvider(Badges.check(LocalContext.current, px(24.dp), ring.toArgb(), ink.toArgb(), done)), if (done) "Zrobione" else "Oznacz jako zrobione: ${e.value.title}", GlanceModifier.size(24.dp)) }
}

@Composable
private fun AddButton(size: Dp) {
    val context = LocalContext.current
    Box(GlanceModifier.size(size).cornerRadius(size * 0.34f).background(Tok.accent.p).clickable(actionStartActivity(CaptureActivity.intent(context, today = true))), contentAlignment = Alignment.Center) {
        Image(ImageProvider(Badges.symbol(context, "add", px(size * 0.56f), Color.Transparent.toArgb(), Tok.onAccent.toArgb())), "Dodaj na dziś", GlanceModifier.size(size * 0.9f))
    }
}

/** One line: what now, and a check. */
@Composable
private fun Strip(day: HomeDay, wide: Boolean) {
    val context = LocalContext.current
    val e = day.lead ?: day.rest.firstOrNull()
    val c = e?.let { colorOf(it.value) } ?: Tok.accent
    Row(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp).background(Tones.container(c).p).padding(horizontal = 10.dp)
            .clickable(actionStartActivity(MainActivity.intent(context, e?.id ?: MainActivity.PLAN))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (e != null) Badge(e.value, 36.dp, day.running)
        Column(GlanceModifier.defaultWeight().padding(start = 10.dp)) {
            Text(e?.value?.title ?: "Nic na dziś", style = style(15.sp, Tones.onContainer(c)), maxLines = 1)
            Text(if (e == null) "Reszta dnia jest twoja" else if (e == day.lead) whenText(e.value, day.running) else "bez godziny", style = style(12.sp, Tones.onContainer(c).copy(alpha = 0.8f), false), maxLines = 1)
        }
        if (wide) {
            if (e != null && !School.isBlock(e.id)) Check(e, c, c.onTone, e.id in day.checked)
            AddButton(40.dp)
        }
    }
}

/** The current thing big, with + in the corner. */
@Composable
private fun Square(day: HomeDay) {
    val context = LocalContext.current
    val e = day.lead ?: day.rest.firstOrNull()
    val c = e?.let { colorOf(it.value) } ?: Tok.accent
    val ink = Tones.onContainer(c)
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp).background(Tones.container(c).p).padding(14.dp)
            .clickable(actionStartActivity(MainActivity.intent(context, e?.id ?: MainActivity.PLAN))),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (e != null) Badge(e.value, 46.dp, cookie = true)
            Spacer(GlanceModifier.defaultWeight())
            AddButton(42.dp)
        }
        Spacer(GlanceModifier.defaultWeight())
        Text(if (e == null) "Dziś" else if (e == day.lead) whenText(e.value, day.running) else "bez godziny", style = style(12.sp, ink.copy(alpha = 0.8f), false), maxLines = 1)
        Text(e?.value?.title ?: "Nic nie czeka", style = style(17.sp, ink), maxLines = 2)
    }
}

@Composable
private fun DayList(day: HomeDay, tall: Boolean) {
    val context = LocalContext.current
    Column(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp).background(Tok.bgTop.p).padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        Row(GlanceModifier.fillMaxWidth().padding(start = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight().clickable(actionStartActivity(MainActivity.intent(context, MainActivity.PLAN)))) {
                Text(Dates.weekday(day.date).replaceFirstChar { it.uppercase() } + ", ${day.date.dayOfMonth}", style = style(20.sp, Tok.text), maxLines = 1)
                if (tall) Text(if (day.open == 0) "Nic nie czeka" else "${day.open} do zrobienia", style = style(12.sp, Tok.text2, false), maxLines = 1)
            }
            Image(
                ImageProvider(Badges.symbol(context, "wand_stars", px(42.dp), Tok.tertiaryContainer.toArgb(), Tok.onTertiaryContainer.toArgb())), "Co teraz?",
                GlanceModifier.size(42.dp).clickable(actionStartActivity(MainActivity.intent(context, MainActivity.WHAT_NOW))),
            )
            Spacer(GlanceModifier.width(8.dp))
            AddButton(42.dp)
        }
        if (day.lead == null && day.rest.isEmpty()) Box(GlanceModifier.fillMaxSize().padding(bottom = 16.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(ImageProvider(Badges.symbol(context, "coffee", px(56.dp), Tok.secondaryContainer.toArgb(), Tok.onSecondaryContainer.toArgb())), null, GlanceModifier.size(56.dp))
                Text("Reszta dnia jest twoja", style = style(14.sp, Tok.text2), modifier = GlanceModifier.padding(top = 8.dp))
            }
        } else LazyColumn(GlanceModifier.fillMaxSize()) {
            day.lead?.let { e -> item(itemId = e.id.hashCode().toLong()) { Column { Lead(e, day.running, e.id in day.checked); Spacer(GlanceModifier.height(4.dp)) } } }
            items(day.rest, itemId = { it.id.hashCode().toLong() }) { e -> Column { Line(e, day, e.id in day.checked); Spacer(GlanceModifier.height(4.dp)) } }
            item(itemId = Long.MAX_VALUE) { Spacer(GlanceModifier.height(12.dp)) }
        }
    }
}

@Composable
private fun Lead(e: Entry<Task>, running: Boolean, done: Boolean) {
    val c = colorOf(e.value)
    val ink = Tones.onContainer(c)
    Row(
        GlanceModifier.fillMaxWidth().cornerRadius(24.dp).background(Tones.container(c).p).padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .clickable(actionStartActivity(MainActivity.intent(LocalContext.current, e.id))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Badge(e.value, 44.dp, cookie = true)
        Column(GlanceModifier.defaultWeight().padding(start = 12.dp)) {
            Text(if (running) "Teraz, ${whenText(e.value, true)}" else "Następne, ${whenText(e.value, false)}", style = style(12.sp, ink.copy(alpha = 0.8f), false), maxLines = 1)
            Text(e.value.title, style = style(16.sp, ink, strike = done), maxLines = 2)
        }
        if (!School.isBlock(e.id)) Check(e, c, c.onTone, done)
    }
}

@Composable
private fun Line(e: Entry<Task>, day: HomeDay, done: Boolean) {
    val t = e.value
    val rank = TaskOrder.rank(t, day.date.toKotlinLocalDate())
    val ring = if (rank < 4) priorityColor(rank) else Tok.text3
    Row(
        GlanceModifier.fillMaxWidth().cornerRadius(18.dp).background(Tok.sheet.p).padding(end = 12.dp).clickable(actionStartActivity(MainActivity.intent(LocalContext.current, e.id))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (School.isBlock(e.id)) Spacer(GlanceModifier.width(16.dp).height(48.dp)) else Check(e, ring, ring.onTone, done)
        Column(GlanceModifier.defaultWeight().padding(vertical = 8.dp)) {
            Text(t.title, style = style(14.sp, if (done) Tok.text3 else Tok.text, strike = done), maxLines = 1)
            listOfNotNull("P${t.priority}".takeIf { t.priority < 4 }, hours(t), "termin dziś".takeIf { t.deadline == day.date.toString() }).takeIf { it.isNotEmpty() }
                ?.let { Text(it.joinToString(" · "), style = style(12.sp, if (rank < 4) ring else Tok.text2, false), maxLines = 1) }
        }
        Badge(t, 30.dp, cookie = false)
    }
}
