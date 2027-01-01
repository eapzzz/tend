package io.github.eapzzz.tend.school

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationChannelGroup
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.eapzzz.tend.MainActivity
import io.github.eapzzz.tend.R
import io.github.eapzzz.tend.Tend
import java.util.concurrent.TimeUnit
import tend.core.school.News
import tend.core.school.NewsKind

/**
 * Looks into Librus in the background. WorkManager alone never runs more often than every 15
 * minutes, so during lessons an alarm starts each check; an hourly job is the net below, for when
 * the chain of alarms breaks (a restart, a long time without a network).
 */
object SchoolPoll {
    private const val GROUP = "school"
    private const val MANY = 0x5C00
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Names of the channels double as switches in Android's own settings. */
    private enum class Channel(val id: String, val label: String, val kinds: Set<NewsKind>, val importance: Int) {
        MARKS("school.marks", "Oceny", setOf(NewsKind.MARK, NewsKind.PROPOSAL), NotificationManager.IMPORTANCE_HIGH),
        PLAN("school.plan", "Odwołane lekcje i zastępstwa", setOf(NewsKind.LESSON), NotificationManager.IMPORTANCE_HIGH),
        TESTS("school.tests", "Sprawdziany, zadania i terminarz", setOf(NewsKind.TEST, NewsKind.HOMEWORK, NewsKind.AGENDA), NotificationManager.IMPORTANCE_DEFAULT),
        LETTERS("school.letters", "Wiadomości i ogłoszenia", setOf(NewsKind.LETTER, NewsKind.NOTICE), NotificationManager.IMPORTANCE_DEFAULT),
        REST("school.rest", "Uwagi i nieobecności", setOf(NewsKind.REMARK, NewsKind.ABSENCE), NotificationManager.IMPORTANCE_DEFAULT),
    }

    private fun alarm(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, SchoolAlarm::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** The next look in [minutes]; null means not until the owner does something. */
    fun plan(context: Context, minutes: Int?) {
        if (minutes == null) return stop(context)
        val am = context.getSystemService(AlarmManager::class.java)
        val at = System.currentTimeMillis() + minutes * 60_000L
        if (minutes <= 20 && am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm(context))
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm(context))
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "school-net", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<SchoolWorker>(1, TimeUnit.HOURS).setInitialDelay(1, TimeUnit.HOURS).setConstraints(online).build(),
        )
    }

    fun stop(context: Context) {
        context.getSystemService(AlarmManager::class.java).cancel(alarm(context))
        WorkManager.getInstance(context).cancelUniqueWork("school-net")
    }

    fun now(context: Context) {
        WorkManager.getInstance(context).enqueueUniqueWork(
            "school-check", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<SchoolWorker>().setConstraints(online).setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST).build(),
        )
    }

    fun tell(context: Context, news: List<News>) {
        if (news.isEmpty() || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannelGroup(NotificationChannelGroup(GROUP, "Szkoła"))
        nm.createNotificationChannels(Channel.entries.map { c -> NotificationChannel(c.id, c.label, c.importance).apply { group = GROUP } })
        val shown = NotificationManagerCompat.from(context)
        fun open(path: String, request: Int) = PendingIntent.getActivity(context, request, MainActivity.intent(context, "mini/school/$path"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        fun note(c: Channel, title: String) = NotificationCompat.Builder(context, c.id).setSmallIcon(R.drawable.ic_notify).setContentTitle(title).setGroup(GROUP).setAutoCancel(true)
        // Marks are nobody else's business: a locked screen only says that there is something.
        for (n in news) {
            val c = Channel.entries.first { n.kind in it.kinds }
            shown.notify(
                n.id, MANY,
                note(c, n.title).setContentText(n.body).setStyle(NotificationCompat.BigTextStyle().bigText(n.body)).setWhen(n.at).setShowWhen(true)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(note(c, "Nowość w szkole").build())
                    .setContentIntent(open("news/${n.id}", MANY + (n.id.hashCode() and 0xFFF))).build(),
            )
        }
        shown.notify(
            MANY + 1,
            note(Channel.entries.first { news.first().kind in it.kinds }, "Szkoła").setContentText(news.first().title).setGroupSummary(true)
                .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setContentIntent(open("", MANY)).build(),
        )
    }

    fun clear(context: Context, ids: Collection<String>) = NotificationManagerCompat.from(context).let { nm -> ids.forEach { nm.cancel(it, MANY) } }
}

class SchoolAlarm : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = SchoolPoll.now(context)
}

class SchoolWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as Tend
        val book = app.school
        if (book.account.value == null) return Result.success()
        val fresh = book.check() ?: return Result.success() // the next alarm is set either way
        SchoolPoll.tell(app, fresh.filter { it.kind !in book.prefs.value.quiet })
        return Result.success()
    }
}
