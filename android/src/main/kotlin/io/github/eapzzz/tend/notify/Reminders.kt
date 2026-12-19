package io.github.eapzzz.tend.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.eapzzz.tend.MainActivity
import io.github.eapzzz.tend.R
import io.github.eapzzz.tend.Tend
import java.time.LocalDate
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.TimeZone
import tend.core.Alerts
import tend.core.Palette

/**
 * Task alerts and the Live Update. Nothing is queued per task: each run reads the plan, posts
 * what came due since the last run, shows or clears the running task, and sets one exact alarm
 * for the next moment that matters. Any change to the tasks simply runs it again.
 */
object Reminders {
    private const val ALERTS = "alerts"
    private const val LIVE = "live"
    private const val LIVE_ID = 1
    private const val ACTION_FIRE = "io.github.eapzzz.tend.FIRE"
    const val ACTION_DONE = "io.github.eapzzz.tend.DONE"
    private val lock = Mutex()

    fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(ALERTS, "Przypomnienia o zadaniach", NotificationManager.IMPORTANCE_HIGH))
        nm.createNotificationChannel(
            NotificationChannel(LIVE, "Trwające zadanie", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null); enableVibration(false); description = "Live Update z odliczaniem do końca zadania"
            },
        )
    }

    suspend fun refresh(app: Tend) = lock.withLock {
        val now = System.currentTimeMillis()
        val zone = TimeZone.currentSystemDefault()
        val today = LocalDate.now()
        val (entries, shared) = app.repo.planNow(today.minusDays(1), today.plusDays(2))
        val plan = entries.map { it.id to it.value }
        val device = app.settings.ui.value
        val sp = app.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        // Catch up on alerts missed while the phone slept or the app was updated, but not old ones.
        val last = sp.getLong("last", now).coerceIn(now - 10 * 60_000L, now)
        val until = now + 5_000L
        if (device.alerts) Alerts.upcoming(plan, shared.defaultAlerts, zone, last, until).filter { !it.boundary }.forEach { post(app, it) }
        sp.edit().putLong("last", until).apply()

        val running = if (device.liveUpdates) Alerts.running(plan, zone, now) else null
        if (running != null) live(app, running, now) else NotificationManagerCompat.from(app).cancel(LIVE_ID)

        val next = Alerts.upcoming(plan, shared.defaultAlerts, zone, until, now + 3 * 86_400_000L).firstOrNull()?.at
        // The progress bar does not move by itself; a running task refreshes it every two minutes.
        val tick = running?.let { minOf(it.end, now + 120_000L) }
        schedule(app, listOfNotNull(next, tick).minOrNull())
    }

    private fun allowed(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun open(context: Context, request: Int) = PendingIntent.getActivity(
        context, request, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun done(context: Context, taskId: String) = PendingIntent.getBroadcast(
        context, taskId.hashCode(), Intent(context, ReminderReceiver::class.java).setAction(ACTION_DONE).putExtra("id", taskId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun post(context: Context, f: Alerts.Fire) {
        if (!allowed(context)) return
        val n = NotificationCompat.Builder(context, ALERTS)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(f.title)
            .setContentText(f.text)
            .setWhen(f.at).setShowWhen(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            // Own groups keep Android from folding the Live Update under an alert.
            .setGroup("tend.alerts")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open(context, f.taskId.hashCode()))
            .addAction(0, "Zrobione", done(context, f.taskId))
            .build()
        // One alert per task: "in 15 min" is replaced by "now".
        NotificationManagerCompat.from(context).notify("alert:${f.taskId}", 0, n)
    }

    private fun live(context: Context, w: Alerts.Window, now: Long) {
        if (!allowed(context)) return
        val total = (w.end - w.start).toInt().coerceAtLeast(1)
        val color = Palette.argb[Palette.key(w.task.color) ?: Palette.DEFAULT]!!.toInt()
        val left = ((w.end - now + 59_999) / 60_000).toInt()
        val n = NotificationCompat.Builder(context, LIVE)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(w.task.title)
            .setContentText("${w.task.plannedTime}–${hhmm(w.task.plannedTime, w.task.durationMin)} · zostało ${left} min")
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setGroup("tend.live")
            // Counts down to the end on its own, between refreshes.
            .setWhen(w.end).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
            .setShortCriticalText("$left min")
            .setRequestPromotedOngoing(true)
            .setStyle(
                NotificationCompat.ProgressStyle()
                    .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(total).setColor(color)))
                    .setProgress((now - w.start).toInt().coerceIn(0, total)),
            )
            .setContentIntent(open(context, LIVE_ID))
            .addAction(0, "Zrobione", done(context, w.taskId))
            .build()
        NotificationManagerCompat.from(context).notify(LIVE_ID, n)
    }

    private fun hhmm(start: String?, len: Int?): String {
        val (h, m) = (start ?: "00:00").split(":").map { it.toInt() }
        val end = h * 60 + m + (len ?: 0)
        return "%02d:%02d".format(end / 60 % 24, end % 60)
    }

    private fun schedule(context: Context, at: Long?) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (at == null) return am.cancel(pi)
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }
}

/** Alarm, boot, clock change and the "Zrobione" button all end in a refresh. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as Tend
        val pending = goAsync()
        app.scope.launch {
            try {
                if (intent.action == Reminders.ACTION_DONE) {
                    val id = intent.getStringExtra("id")
                    val today = LocalDate.now()
                    app.repo.planNow(today.minusDays(1), today.plusDays(1)).first.firstOrNull { it.id == id }?.let { app.repo.setDone(it, true) }
                    id?.let { NotificationManagerCompat.from(context).cancel("alert:$it", 0) }
                }
                Reminders.refresh(app)
            } finally {
                pending.finish()
            }
        }
    }
}
