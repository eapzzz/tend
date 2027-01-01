package io.github.eapzzz.tend.widget

import android.content.Context
import android.os.Build
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.data.Entry
import io.github.eapzzz.tend.data.blocks
import io.github.eapzzz.tend.ui.coloured
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.toKotlinLocalDate
import tend.core.NextUp
import tend.core.School
import tend.core.Task

/**
 * What the home screen shows. Two equal days look the same, so a widget is redrawn only when
 * something on it changed.
 */
data class HomeDay(
    val date: LocalDate,
    /** What runs now, or else what comes next. */
    val lead: Entry<Task>?,
    val running: Boolean,
    /** The rest of the line, then what has no hour, most important first. */
    val rest: List<Entry<Task>>,
    val checked: Set<String> = emptySet(),
    val wallpaper: Boolean = false,
    val accent: String = "",
) {
    val open: Int get() = (rest + listOfNotNull(lead)).count { !School.isBlock(it.id) && it.id !in checked }
}

object Widgets {
    val day = MutableStateFlow<HomeDay?>(null)

    suspend fun read(app: Tend): HomeDay {
        val today = LocalDate.now()
        val time = LocalTime.now()
        val (entries, prefs) = app.repo.planNow(today, today)
        val all = entries.coloured(app.repo.projectsNow()) + app.feed.value.blocks(prefs.school)
        val byId = all.associateBy { it.id }
        val glance = NextUp.glance(all.map { it.id to it.value }, today.toKotlinLocalDate(), time.hour * 60 + time.minute)
        val ui = app.settings.ui.value
        return HomeDay(today, glance.lead?.let { byId[it.first] }, glance.running, glance.rest.mapNotNull { byId[it.first] }, wallpaper = ui.wallpaperColors, accent = prefs.accent)
    }

    suspend fun refresh(app: Tend) {
        val fresh = read(app)
        val was = day.value
        if (fresh == was) return
        day.value = fresh
        TodayWidget().updateAll(app)
        if (was == null || was.accent != fresh.accent || was.wallpaper != fresh.wallpaper) { AddWidget().updateAll(app); HomeWidget().updateAll(app) }
    }

    /** The tick shows first and the row leaves a moment later, so the tap is visibly heard. */
    suspend fun check(app: Tend, id: String) {
        day.value = day.value?.let { it.copy(checked = it.checked + id) }
        TodayWidget().updateAll(app)
        val today = LocalDate.now()
        app.repo.planNow(today, today).first.firstOrNull { it.id == id && it.value.completedAt == null }?.let { app.repo.setDone(it, true) }
        delay(600)
        refresh(app)
    }

    /** Pictures for the widget picker, drawn from made-up tasks. Android limits how often, so once per version. */
    suspend fun offerPreviews(app: Tend) {
        if (Build.VERSION.SDK_INT < 35) return
        val seen = app.getSharedPreferences("widgets", Context.MODE_PRIVATE)
        val version = app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode
        if (seen.getLong("previews", 0) == version) return
        runCatching {
            val m = GlanceAppWidgetManager(app)
            m.setWidgetPreviews(TodayWidgetReceiver::class)
            m.setWidgetPreviews(AddWidgetReceiver::class)
            m.setWidgetPreviews(HomeWidgetReceiver::class)
        }.onSuccess { seen.edit().putLong("previews", version).apply() }
    }

    internal fun sample(): HomeDay {
        val d = LocalDate.now()
        fun t(title: String, time: String?, len: Int?, color: String, priority: Int = 4) = Entry(title, 0, Task(title = title, createdAt = 0, plannedDate = d.toString(), plannedTime = time, durationMin = len, color = color, priority = priority))
        return HomeDay(d, t("Spacer z psem", "16:30", 30, "leaf"), true, listOf(t("Oddać książki", null, null, "deepblue", 1), t("Telefon do dentysty", null, 10, "coral", 2), t("Trening", "18:00", 60, "marigold")))
    }
}
