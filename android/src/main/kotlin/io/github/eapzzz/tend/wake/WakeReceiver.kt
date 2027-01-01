package io.github.eapzzz.tend.wake

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.eapzzz.tend.Tend

/** Android's alarms for Pobudka, and every moment at which they have to be set again. */
class WakeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val wake = (context.applicationContext as Tend).wake
        when (val what = intent.action) {
            Wake.RING, Wake.LEAD, Wake.AGAIN -> {
                if (what == Wake.AGAIN && wake.ring.value == null || what != Wake.AGAIN && !wake.shown) return
                wake.awake.acquire(30_000)
                try { context.startForegroundService(WakeService.intent(context, what, intent.getLongExtra("at", 0))) } catch (e: IllegalStateException) { Log.e(Wake.TAG, "Android refused to start the alarm", e) }
            }
            Wake.DUSK -> wake.fall()
            WakeService.STOP -> wake.ring.value?.let { if (it.yields(System.currentTimeMillis())) wake.solve() }
            Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> wake.restore()
            else -> wake.arm()
        }
    }
}
