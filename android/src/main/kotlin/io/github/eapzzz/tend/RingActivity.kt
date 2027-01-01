package io.github.eapzzz.tend

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import io.github.eapzzz.tend.data.Prefs
import io.github.eapzzz.tend.ui.LocalLook
import io.github.eapzzz.tend.ui.TendTheme
import io.github.eapzzz.tend.ui.reducedMotionFlag
import io.github.eapzzz.tend.ui.wake.RingScreen
import tend.core.wake.Off

/** The alarm over the lock screen. Works before the first unlock, so it may use nothing of the owner's. */
class RingActivity : ComponentActivity() {
    private val wake get() = (application as Tend).wake

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = AudioManager.STREAM_ALARM
        val app = application as Tend
        val open = wake.unlocked
        if (open) app.open()
        setContent {
            val look = if (open) app.settings.ui.value else Prefs()
            TendTheme(wallpaper = look.wallpaperColors, accentKey = if (open) app.repo.prefs.value.accent else "sky") {
                reducedMotionFlag = look.reducedMotion
                CompositionLocalProvider(LocalLook provides look) { RingScreen(wake, ::unlock) { finish() } }
            }
        }
    }

    override fun onStart() { super.onStart(); wake.seen = true }
    override fun onStop() { wake.seen = false; super.onStop() }

    /** Android reads tags only on an unlocked phone. */
    private fun unlock() = getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this, null)

    /** While something else than a button ends it, the volume keys are no way out. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        if (event.keyCode in KEYS && wake.ring.value?.let { it.loud && it.off != Off.BUTTON } == true) true else super.dispatchKeyEvent(event)

    companion object {
        private val KEYS = setOf(KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_MUTE)
        fun intent(context: Context): Intent = Intent(context, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
    }
}
