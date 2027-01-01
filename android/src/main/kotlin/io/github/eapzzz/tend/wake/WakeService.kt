package io.github.eapzzz.tend.wake

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log
import io.github.eapzzz.tend.R
import io.github.eapzzz.tend.RingActivity
import io.github.eapzzz.tend.Tend
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import tend.core.home.Acts
import tend.core.wake.Off
import tend.core.wake.Ring
import tend.core.wake.Why

/** One alarm, from the sunrise before it to the end of the watch after it. Twice a second it asks [Ring] what should be happening. */
class WakeService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as Tend
    private val wake get() = app.wake
    private val notes by lazy { getSystemService(NotificationManager::class.java) }
    private val voice by lazy { Voice(this, wake) }
    private var loop: Job? = null
    private var house = false
    /** The alarm this service is getting ready for. */
    private var start = 0L
    private var near: Boolean? = null
    private var far = 0
    private var dawn = 0
    /** Lamps somebody has touched since; they are theirs again. */
    private val theirs = HashSet<String>()
    private var guarded = 0L
    private var shownBacks = -1
    private var shownYield = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        wake.awake.acquire(LONGEST)
        channels()
        val at = intent?.getLongExtra("at", 0) ?: 0
        // Android wants to see the notification before anything else happens.
        try {
            val house = wake.plan.value.let { it.off == Off.BED || it.lamps.isNotEmpty() }
            startForeground(CALM, calm(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK or if (house) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0)
        } catch (e: Exception) { Log.e(Wake.TAG, "Cannot stay in front", e) }
        when (intent?.action) {
            Wake.LEAD -> if (wake.ring.value == null) start = at
            // A nap may end while somebody is being watched after the morning.
            Wake.RING -> (wake.nap.value?.takeIf { abs(it.at - at) < 1_000 }?.why ?: Why.MORNING).let { why ->
                // One alarm at a time, but a morning does not hide behind the gentle end of a nap.
                if (wake.ring.value?.let { it.loud && (it.why == Why.MORNING || why != Why.MORNING) } == true) { wake.begun(at); wake.arm() } else begin(at, why)
            }
            TEST -> if (wake.ring.value == null) begin(0, Why.TEST)
        }
        if (loop == null) loop = scope.launch { while (tick()) delay(500); stopSelf() }
        return START_NOT_STICKY
    }

    private fun begin(at: Long, why: Why) {
        val plan = wake.plan.value
        // Without the camera there is no code to show: the button, not five minutes of helpless noise.
        val blind = plan.off == Off.CODE && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
        val easy = blind || why == Why.MORNING && plan.once?.let { it.easy && it.date == wake.local(at).date } == true
        wake.ring(Ring.begin(System.currentTimeMillis(), plan, why, easy, bed(), near == true))
        if (why != Why.TEST) { wake.begun(at); wake.arm() }
    }

    /** What the bed says; an empty one counts only when the phone is in the same house. */
    private fun bed(): Boolean? = wake.plan.value.bed?.takeIf { house }?.let { it.says(app.home.now(it.id)) }?.takeIf { it || near == true }

    /** Waits for the first unlock after a restart: before it there is no key to the house. */
    private fun connect() {
        val plan = wake.plan.value
        if (house || !wake.unlocked || plan.off != Off.BED && plan.lamps.isEmpty()) return
        app.open()
        if (app.home.house.value == null) return
        house = true
        app.home.also("wake", setOfNotNull(plan.bed?.id) + plan.lamps)
        scope.launch { app.home.watch() }
        scope.launch {
            while (true) {
                val here = app.home.near()
                far = if (here) 0 else far + 1
                // One lost answer is not a journey.
                if (here || near == null || far >= 2) near = here
                delay(if (here) 60_000 else 15_000)
            }
        }
    }

    /** False when there is nothing left to do. */
    private fun tick(): Boolean {
        connect()
        val now = System.currentTimeMillis()
        val was = wake.ring.value ?: run {
            voice.stop(); notes.cancel(LOUD)
            if (start == 0L || wake.armed != start || now > start + 60_000) return false
            sunrise(now)
            return true
        }
        val r = was.step(now, bed(), wake.plan.value.bed?.takeIf { house && it.over != null }?.let { app.home.now(it.id)?.state }).let {
            // Out of the house with the phone: nobody is left to be watched, and whoever lies down is somebody else.
            if (!it.loud && near == false) it.solved() else it
        }
        if (r != was) { wake.ring(r); if (r.loud != was.loud) notes.notify(CALM, calm()) }
        if (r.over) { voice.stop(); notes.cancel(LOUD); return false }
        if (r.loud) ring(r, now) else { voice.stop(); notes.cancel(LOUD); shownBacks = -1 }
        if (now - guarded > 20_000) { guarded = now; wake.guard(true) }
        return true
    }

    private fun ring(r: Ring, now: Long) {
        val plan = wake.plan.value
        val soft = r.soft(now)
        val loud = if (r.why == Why.TEST) TEST_LOUD else if (soft) (plan.loud * 7 / 10).coerceAtLeast(5) else plan.loud
        if (voice.on && voice.soft != soft) voice.stop()
        if (!voice.on) {
            voice.start(loud, plan.shake, soft)
            if (r.why == Why.MORNING && dawn in 1..99) sunrise(Long.MAX_VALUE)
        } else if (r.off != Off.BUTTON) voice.level(loud)
        voice.gain(r.gain(now, if (r.why == Why.TEST) 5 else plan.fadeSec), now)
        val yields = r.yields(now)
        if (wake.seen) { if (shownBacks >= 0) { shownBacks = -1; notes.cancel(LOUD) } }
        else if (shownBacks != r.backs || shownYield != yields) {
            val first = shownBacks != r.backs
            shownBacks = r.backs; shownYield = yields
            notes.notify(LOUD, loud(r, yields, first))
        }
    }

    private fun sunrise(now: Long) {
        val plan = wake.plan.value
        val v = if (now == Long.MAX_VALUE) 100 else Ring.sunrise(now, start, plan.sunriseMin) ?: return
        if (v == dawn || !house || bed() == false) return
        val last = dawn
        plan.lamps.filter { it !in theirs }.forEach { id ->
            val t = app.home.now(id) ?: return@forEach
            // A glimmer left by the night is no hand on the lamp.
            val night = if (id in plan.night.lamps) plan.night.glow else 0
            if (if (last == 0) t.brightness > night else !t.on || abs(t.brightness - last) > 8) { theirs += id; return@forEach }
            dawn = v
            scope.launch { app.home.set(Acts.glow(t, v)) }
        }
    }

    // --- notifications

    private fun channels() {
        notes.createNotificationChannel(NotificationChannel("wake", "Pobudka", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null); enableVibration(false); setBypassDnd(true); lockscreenVisibility = Notification.VISIBILITY_PUBLIC; description = "Ekran budzika. Bez niego nie widać, jak go wyłączyć." })
        notes.createNotificationChannel(NotificationChannel("wake-calm", "Pobudka: czuwanie", NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null); description = "Wschód słońca przed budzikiem i pilnowanie po wstaniu" })
    }

    private fun builder(channel: String) = Notification.Builder(this, channel).setSmallIcon(R.drawable.ic_wake).setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true)
        .setContentIntent(PendingIntent.getActivity(this, 5, RingActivity.intent(this), PendingIntent.FLAG_IMMUTABLE))

    private fun calm(): Notification {
        val r = wake.ring.value
        return builder("wake-calm").setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentTitle(if (r == null) "Zaraz pobudka" else if (r.loud) "Pobudka" else "Dzień dobry")
            .setContentText(if (r == null) "Lampy powoli się rozjaśniają" .takeIf { wake.plan.value.lamps.isNotEmpty() } ?: "Sprawdzam łóżko" else if (r.loud) "Budzik dzwoni" else "Do ${clock(r.start + r.guard)} zadzwonię, jeśli wrócisz do łóżka")
            .build()
    }

    private fun clock(ms: Long) = wake.local(ms).let { "${it.hour}:${it.minute.toString().padStart(2, '0')}" }

    private fun loud(r: Ring, yields: Boolean, first: Boolean): Notification {
        val screen = PendingIntent.getActivity(this, 6, RingActivity.intent(this), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return builder("wake").setContentTitle(if (r.backs > 0) "Wracasz do łóżka?" else if (r.nap) napTitle(r.why) else if (r.why == Why.TEST) "Próba budzika" else "Pobudka")
            .setContentText(when { yields -> "Stuknij, żeby otworzyć"; r.off == Off.BED -> "Ucichnie, gdy wstaniesz"; r.off == Off.CODE -> "Ucichnie po zeskanowaniu kodu"; else -> "Ucichnie po przyłożeniu do tagu" })
            .setFullScreenIntent(screen, true).setOnlyAlertOnce(!first)
            .apply { if (yields) addAction(Notification.Action.Builder(null, "Wyłącz", PendingIntent.getBroadcast(this@WakeService, 7, Intent(this@WakeService, WakeReceiver::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE)).build()) }
            .build()
    }

    override fun onDestroy() {
        voice.stop(); notes.cancel(LOUD); wake.guard(false); wake.arm(); wake.awake.release()
        if (house) app.home.also("wake", emptySet())
        scope.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    companion object {
        fun napTitle(why: Why) = if (why == Why.PAIR) "Pobudka dla dwojga" else "Koniec drzemki"
        const val TEST = "tend.wake.TEST"
        const val STOP = "tend.wake.STOP"
        private const val CALM = 71
        private const val LOUD = 72
        private const val TEST_LOUD = 25
        /** Sunrise, an hour of ringing and the longest watch. */
        private const val LONGEST = 5 * 3_600_000L

        fun intent(context: Context, what: String, at: Long = 0): Intent = Intent(context, WakeService::class.java).setAction(what).putExtra("at", at)
    }
}
