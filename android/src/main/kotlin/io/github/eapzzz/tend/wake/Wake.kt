package io.github.eapzzz.tend.wake

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.os.UserManager
import android.util.Log
import io.github.eapzzz.tend.MainActivity
import io.github.eapzzz.tend.Tend
import java.security.MessageDigest
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import tend.core.TendJson
import tend.core.wake.Dark
import tend.core.wake.Nap
import tend.core.wake.Off
import tend.core.wake.Past
import tend.core.wake.Ring
import tend.core.wake.WakePlan
import tend.core.wake.Why
import tend.core.wake.dark

/** The alarm as the screens see it: the real one, or the made-up one of the demo. */
interface WakeSource {
    val plan: StateFlow<WakePlan>
    val nap: StateFlow<Nap?>
    /** The last alarms, newest first. */
    val past: StateFlow<List<Past>>
    /** The alarm going on now, ringing or watching. */
    val ring: StateFlow<Ring?>
    /** False while an alarm goes on and [next] would make it easier. */
    fun keep(next: WakePlan): Boolean
    fun nap(nap: Nap?)
    /** The next thing to ring for, and why. */
    fun next(): Pair<Long, Why>?
}

/**
 * The owner's alarm clock. Kept in the storage Android opens before the first unlock, so a phone
 * that restarted at night still rings: nothing here may need the rest of Tend.
 */
class Wake(private val app: Tend) : WakeSource {
    val context: Context get() = app
    private val store = app.createDeviceProtectedStorageContext().getSharedPreferences("wake", Context.MODE_PRIVATE)
    private val alarms = app.getSystemService(AlarmManager::class.java)
    private fun <T> stored(key: String, s: KSerializer<T>): T? = store.getString(key, null)?.let { runCatching { TendJson.decodeFromString(s, it) }.getOrNull() }

    private val _plan = MutableStateFlow(stored("plan", WakePlan.serializer()) ?: WakePlan())
    override val plan: StateFlow<WakePlan> = _plan
    private val _nap = MutableStateFlow(store.getLong("nap", 0).takeIf { it > 0 }?.let { Nap(it, store.getBoolean("pair", false)) })
    override val nap: StateFlow<Nap?> = _nap
    private val _past = MutableStateFlow(stored("past", ListSerializer(Past.serializer())).orEmpty())
    override val past: StateFlow<List<Past>> = _past
    private val _ring = MutableStateFlow(stored("ring", Ring.serializer()))
    override val ring: StateFlow<Ring?> = _ring
    /** An alarm goes on, and it is no trial: nobody may talk their way out of it. */
    val held: Boolean get() = _ring.value.let { it != null && it.why != Why.TEST }

    /** The alarm's own screen is in front, so no banner has to lead to it. */
    @Volatile var seen = false

    /** The module may be put away; then nothing rings any more, but what goes on goes on to its end. */
    var shown: Boolean
        get() = store.getBoolean("shown", false)
        set(v) { if (v != shown) { store.edit().putBoolean("shown", v).commit(); if (!v && !held) solve(); arm() } }

    var sound: Uri?
        get() = store.getString("sound", null)?.let(Uri::parse)
        set(v) { store.edit().putString("sound", v?.toString()).apply() }

    /** What a nap begins with. */
    var gentle: Uri?
        get() = store.getString("gentle", null)?.let(Uri::parse)
        set(v) { store.edit().putString("gentle", v?.toString()).apply() }

    /** The alarm volume as it was before the ringing; also after the process has died in the middle. */
    var volume: Int?
        get() = store.getInt("volume", -1).takeIf { it >= 0 }
        set(v) { store.edit().apply { if (v == null) remove("volume") else putInt("volume", v) }.commit() }

    /** Keeps the processor up from the alarm to the end of the watch: a sleeping phone hears no bed. */
    val awake: PowerManager.WakeLock by lazy { lock("tend:wake") }
    /** The same for the night, which must not cut the alarm's short. */
    val late: PowerManager.WakeLock by lazy { lock("tend:dusk") }
    private fun lock(name: String) = app.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, name).apply { setReferenceCounted(false) }

    val unlocked get() = app.getSystemService(UserManager::class.java).isUserUnlocked

    fun now(): LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    private fun ms(at: LocalDateTime) = at.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
    fun local(ms: Long): LocalDateTime = Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.currentSystemDefault())

    override fun keep(next: WakePlan): Boolean {
        if (held && !_plan.value.sameAlarm(next)) return false
        // What the phone listens to has changed, so it should listen anew at once.
        if (_plan.value.let { it.night != next.night || it.bed != next.bed || it.off != next.off }) dusked = 0
        write(next); arm(); return true
    }

    private fun write(p: WakePlan) { _plan.value = p; store.edit().putString("plan", TendJson.encodeToString(WakePlan.serializer(), p)).commit() }

    override fun nap(nap: Nap?) { write(nap); arm() }

    private fun write(n: Nap?) {
        _nap.value = n
        store.edit().apply { if (n == null) remove("nap").remove("pair") else putLong("nap", n.at).putBoolean("pair", n.pair) }.commit()
    }

    /** Both the change and its end reach the disk at once: the process may not live to the next second. */
    fun ring(r: Ring?) {
        if (r == _ring.value) return
        r?.past(System.currentTimeMillis())?.let { p -> _past.value = (listOf(p) + _past.value).take(20); store.edit().putString("past", TendJson.encodeToString(ListSerializer(Past.serializer()), _past.value)).apply() }
        _ring.value = r?.takeIf { !it.over }
        store.edit().apply { _ring.value.let { if (it == null) remove("ring") else putString("ring", TendJson.encodeToString(Ring.serializer(), it)) } }.commit()
    }

    // --- Android's alarms

    private fun event(what: String, id: Int, at: Long = 0) =
        PendingIntent.getBroadcast(app, id, Intent(app, WakeReceiver::class.java).setAction(what).putExtra("at", at), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    override fun next(): Pair<Long, Why>? = listOfNotNull(_plan.value.next(now())?.let { ms(it) to Why.MORNING }, _nap.value?.let { it.at to it.why }).minByOrNull { it.first }

    /** Tells Android about the next alarm; called after every change and every restart. */
    fun arm() {
        write(_plan.value.tidy(now().date))
        if ((_nap.value?.at ?: Long.MAX_VALUE) < System.currentTimeMillis() - LATE) write(null as Nap?)
        armDusk()
        val next = if (shown) next() else null
        store.edit().putLong("armed", next?.first ?: 0).commit()
        if (next == null) { alarms.cancel(event(RING, 1)); alarms.cancel(event(LEAD, 2)); return }
        val (at, why) = next
        val show = PendingIntent.getActivity(app, 3, MainActivity.intent(app, "mini/wake"), PendingIntent.FLAG_IMMUTABLE)
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), event(RING, 1, at))
        val p = _plan.value
        val lead = maxOf(if (p.off == Off.BED) 60_000L else 0, if (p.lamps.isNotEmpty() && why == Why.MORNING) p.sunriseMin * 60_000L else 0)
        if (lead > 0 && at - lead > System.currentTimeMillis()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at - lead, event(LEAD, 2, at)) else alarms.cancel(event(LEAD, 2))
    }

    // --- the evening

    /** The night going on, while there is something left to listen for. */
    fun dusk(): Dark? = (if (shown) _plan.value.dark(now()) else null)?.takeIf { it.from <= now() && (_plan.value.night.lamps.isNotEmpty() || asked != it.from.date.toString()) }

    /** The evening on which the bed was last asked how it is, and the one on which its silence was last told. */
    var asked: String?
        get() = store.getString("asked", null)
        set(v) { store.edit().putString("asked", v).apply() }
    var mute: String?
        get() = store.getString("mute", null)
        set(v) { store.edit().putString("mute", v).apply() }

    /** When the night's service was last started. */
    private var dusked = 0L

    /** From its hour on the night asks for its service again every few minutes: Android may have ended it, the phone may have come home, and a sleeping one hears no clock of its own. */
    private fun armDusk() {
        val night = if (shown) _plan.value.dark(now()) else null
        val at = when {
            night == null -> null
            night.from > now() -> ms(night.from)
            dusk() != null -> maxOf(System.currentTimeMillis() + 1_000, dusked + 5 * 60_000)
            else -> _plan.value.dark(night.until)?.let { ms(it.from) }
        }
        if (at == null) alarms.cancel(event(DUSK, 8)) else alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, event(DUSK, 8))
    }

    /** Its hour has come. Before the first unlock there is no key to the house, so it is asked again later. */
    fun fall() {
        dusked = System.currentTimeMillis()
        late.acquire(10_000)
        if (unlocked && dusk() != null) try { app.startForegroundService(Intent(app, DuskService::class.java)) } catch (e: IllegalStateException) { Log.e(TAG, "Android refused to start the night", e) }
        armDusk()
    }

    /** After a restart: one that was going on goes on, and one the phone slept through rings now, late but before school. */
    fun restore() {
        val armed = armed
        val late = System.currentTimeMillis() - armed
        if (_ring.value != null) {
            arm()
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 2_000, null), event(AGAIN, 4))
        } else if (shown && armed > 0 && late in 0..LATE && armed > store.getLong("rung", 0)) {
            Log.i(TAG, "An alarm was missed; ringing now")
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 2_000, null), event(RING, 1, armed))
        } else arm()
    }

    /** While an alarm goes on: should the process die, Android starts it again within a minute. */
    fun guard(on: Boolean) {
        if (on) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 45_000, event(AGAIN, 4)) else alarms.cancel(event(AGAIN, 4))
    }

    /** The alarm of [at] has begun: it will not be rung twice, and the one after it can be set. */
    fun begun(at: Long) {
        store.edit().putLong("rung", at).commit()
        _nap.value?.let { if (it.at <= System.currentTimeMillis() + 1_000) write(null as Nap?) }
    }

    /** The alarm Android knows about, or 0. */
    val armed: Long get() = store.getLong("armed", 0)

    /** The owner did what ends it. The service hears of it within half a second. */
    fun solve() { _ring.value?.let { ring(it.solved()) } }

    fun test() { app.startForegroundService(WakeService.intent(app, WakeService.TEST)) }

    /** What the tile says. */
    fun line(): String {
        val (at, why) = (if (shown) next() else null) ?: return "Nic nie ustawione"
        val t = local(at)
        val h = "${t.hour}:${t.minute.toString().padStart(2, '0')}"
        val days = (t.date.toEpochDays() - now().date.toEpochDays()).toInt()
        return if (why != Why.MORNING) "Drzemka do $h" else when (days) { 0 -> "Dziś $h"; 1 -> "Jutro $h"; else -> DAYS[t.date.dayOfWeek.ordinal] + " $h" }
    }

    companion object {
        const val TAG = "TendWake"
        const val RING = "tend.wake.RING"
        const val LEAD = "tend.wake.LEAD"
        const val AGAIN = "tend.wake.AGAIN"
        const val DUSK = "tend.wake.DUSK"
        private const val LATE = 30 * 60_000L
        private val DAYS = listOf("Poniedziałek", "Wtorek", "Środa", "Czwartek", "Piątek", "Sobota", "Niedziela")

        fun print(text: String): String = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
