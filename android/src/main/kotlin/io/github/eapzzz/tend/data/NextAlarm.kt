package io.github.eapzzz.tend.data

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import io.github.eapzzz.tend.wake.Wake
import tend.core.Wakes

/**
 * When the owner really gets up. Daybreak keeps a silent system alarm at the next wake-up, so the
 * phone's next alarm clock is the freshest source; each day's time is remembered (see [Wakes]),
 * and the days ahead come from Pobudka, or else from Daybreak's plan in the [Settings.feed].
 */
class NextAlarm(private val context: Context, private val settings: Settings, private val wake: Wake, scope: CoroutineScope) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val _at = MutableStateFlow<LocalDateTime?>(null)
    val at: StateFlow<LocalDateTime?> = _at
    private val _wakes = MutableStateFlow<Map<LocalDate, LocalTime>>(emptyMap())
    val wakes: StateFlow<Map<LocalDate, LocalTime>> = _wakes

    init {
        refresh()
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { refresh() }
        }, IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        scope.launch { settings.feed.collect { refresh() } }
        scope.launch { wake.plan.collect { refresh() } }
    }

    fun refresh() {
        val zone = TimeZone.currentSystemDefault()
        val next = alarms?.nextAlarmClock?.triggerTime?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(zone) }
        val now = Clock.System.now().toLocalDateTime(zone)
        val seen = Wakes.remember(settings.seenWakes, next, now)
        if (seen != settings.seenWakes) settings.seenWakes = seen
        val plan = (if (wake.shown) wake.plan.value.days(now.date) else emptyMap()).ifEmpty { settings.feed.value?.wakes.orEmpty().entries.associate { LocalDate.parse(it.key) to LocalTime.parse(it.value) } }
        _at.value = next
        _wakes.value = Wakes.merge(seen, plan, next, now)
    }
}
