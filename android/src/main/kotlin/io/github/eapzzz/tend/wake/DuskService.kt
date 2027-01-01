package io.github.eapzzz.tend.wake

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.IBinder
import android.util.Log
import io.github.eapzzz.tend.MainActivity
import io.github.eapzzz.tend.R
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.home.HomeError
import io.github.eapzzz.tend.home.Line
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import tend.core.home.Acts
import tend.core.wake.Dark
import tend.core.wake.Dusk
import tend.core.wake.Lamp
import tend.core.wake.Off

/**
 * One night. Hears the bed through Home Assistant and lets [Dusk] say what the lamps should do; once an
 * evening it also asks whether the bed's sensor is well. Awake only while something is going on: in
 * between the phone sleeps, and the house's next word wakes it.
 */
class DuskService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as Tend
    private val wake get() = app.wake
    private val notes by lazy { getSystemService(NotificationManager::class.java) }
    private val dusk = Dusk()
    private val nudges = MutableStateFlow(0)
    private var loop: Job? = null
    private var sending: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        wake.late.acquire(20_000)
        notes.createNotificationChannel(NotificationChannel("wake-night", "Pobudka: dobranoc", NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null); setShowBadge(false); description = "Lampy, które gasną, gdy się kładziesz" })
        notes.createNotificationChannel(NotificationChannel("wake-bed", "Pobudka: czujnik łóżka", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Wieczorem, gdy kończy się jego bateria albo nic nie podaje" })
        try { startForeground(NIGHT, calm(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE) } catch (e: Exception) { Log.e(Wake.TAG, "Cannot stay for the night", e) }
        nudges.update { it + 1 }
        if (loop == null) loop = scope.launch { try { app.open(); night() } finally { stopSelf() } }
        return START_NOT_STICKY
    }

    private suspend fun night() {
        var lost = 0
        while (wake.dusk() != null && app.home.house.value != null) {
            // Away from home somebody else's rest is none of this phone's business; the next alarm asks again.
            val heard = app.home.near() && coroutineScope { val line = launch { app.home.watch() }; try { listen() } finally { line.cancel() } }
            lost = if (heard) 0 else lost + 1
            if (lost >= 3) return
            if (!heard) { wake.late.acquire(30_000); delay(15_000) }
        }
    }

    /** Until the night is over or the line breaks; true when there was one. */
    private suspend fun listen(): Boolean {
        val changes = combine(app.home.things, app.home.line, wake.plan, wake.ring, nudges) { things, line, plan, ring, n ->
            listOf((listOfNotNull(plan.bed?.id) + plan.night.lamps).map { things[it] }, line, plan, ring == null, n)
        }
        var live = false
        /** Since when the bed has said nothing. */
        var mute = 0L
        while (true) {
            val seen = changes.first()
            val dark = wake.dusk() ?: return true
            val plan = wake.plan.value
            val bed = plan.bed ?: return true
            app.home.also("dusk", plan.night.lamps.toSet() + bed.id)
            if (app.home.line.value != Line.LIVE) {
                if (live || withTimeoutOrNull(30_000) { app.home.line.first { it == Line.LIVE } } == null) return live
                continue
            }
            live = true
            val now = System.currentTimeMillis()
            val thing = app.home.now(bed.id)
            val says = bed.says(thing)
            mute = if (says != null) 0 else if (mute == 0L) now else mute
            look(dark, says, mute > 0 && now - mute > 2 * 60_000)
            if (wake.dusk() == null) return true
            if (sending?.isActive != true) {
                val lamps = plan.night.lamps.mapNotNull { app.home.now(it)?.takeIf { t -> t.here && t.state != "unknown" } }
                val sets = dusk.step(now, says, plan.night.lamps.isNotEmpty() && wake.ring.value == null, lamps.map { Lamp(it.id, it.brightness, it.dims) }, plan.night.glow)
                if (sets.isNotEmpty()) sending = scope.launch { sets.forEach { (id, v) -> lamps.first { it.id == id }.let { t -> launch { app.home.set(Acts.glow(t, v)) } } } }
            }
            if (dusk.busy) { wake.late.acquire(10_000); delay(1_000) } else {
                // On the charger nothing is saved by sleeping.
                if (getSystemService(BatteryManager::class.java).isCharging) wake.late.acquire(90_000)
                withTimeoutOrNull(60_000) { changes.first { it != seen } }
            }
        }
    }

    /** What the owner should hear in the evening rather than in the morning. */
    private suspend fun look(dark: Dark, says: Boolean?, mute: Boolean) {
        val evening = dark.from.date.toString()
        val bed = wake.plan.value.bed ?: return
        if (says != null && wake.asked != evening) {
            val left = try { app.home.battery(bed.id) } catch (e: HomeError) { return }
            wake.asked = evening
            if (left != null && left <= LOW) tell("Czujnik łóżka: bateria $left%", "Wymień ją, zanim przestanie budzić.")
        }
        if (mute && wake.mute != evening && wake.now().hour.let { it >= 18 || it < 3 }) {
            wake.mute = evening; wake.asked = evening
            tell("Czujnik łóżka milczy", if (wake.plan.value.off == Off.BED) "Rano wystarczy suwak. Sprawdź baterię i zasięg czujnika." else "Lampy same nie zgasną. Sprawdź baterię i zasięg czujnika.")
        }
    }

    private fun builder(channel: String) = Notification.Builder(this, channel).setSmallIcon(R.drawable.ic_wake)
        .setContentIntent(PendingIntent.getActivity(this, 9, MainActivity.intent(this, "mini/wake"), PendingIntent.FLAG_IMMUTABLE))

    private fun tell(title: String, text: String) = notes.notify(BED, builder("wake-bed").setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text)).setAutoCancel(true).build())

    private fun calm() = builder("wake-night").setOngoing(true).setContentTitle("Dobranoc")
        .setContentText(if (wake.plan.value.night.lamps.isEmpty()) "Sprawdzam czujnik łóżka" else "Lampy zgasną, gdy się położysz").build()

    override fun onDestroy() {
        app.home.also("dusk", emptySet())
        scope.cancel(); wake.arm(); wake.late.release()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private companion object { const val NIGHT = 73; const val BED = 74; const val LOW = 20 }
}
