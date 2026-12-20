package io.github.eapzzz.tend.data

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * The phone's next alarm clock. Daybreak keeps a silent system alarm at the next wake-up, so
 * this is how Tend learns when tomorrow starts without talking to any server.
 */
class NextAlarm(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val _at = MutableStateFlow(read())
    val at: StateFlow<LocalDateTime?> = _at

    init {
        ContextCompat.registerReceiver(context, object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { refresh() }
        }, IntentFilter(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun refresh() { _at.value = read() }

    private fun read(): LocalDateTime? = alarms?.nextAlarmClock?.triggerTime
        ?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.currentSystemDefault()) }
}
