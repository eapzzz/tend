package io.github.eapzzz.tend

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.LocalUi
import io.github.eapzzz.tend.ui.TendTheme
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.Ui
import io.github.eapzzz.tend.ui.home.At
import io.github.eapzzz.tend.ui.home.HomeSheet
import io.github.eapzzz.tend.ui.reducedMotionFlag

/** Dom over whatever is on screen, from the Quick Settings tile and the widget. Always the owner's own house, also during a demo. */
class PanelActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val app = application as Tend
        // Nothing to show yet: the way in is the app itself.
        if (app.home.house.value == null) { whole(); leave(); return }
        setContent {
            val prefs by app.repo.prefs.collectAsStateWithLifecycle()
            val local by app.settings.ui.collectAsStateWithLifecycle()
            TendTheme(wallpaper = local.wallpaperColors, accentKey = prefs.accent) {
                reducedMotionFlag = local.reducedMotion
                val ui = remember { Ui(app, app.own, null) }
                CompositionLocalProvider(LocalUi provides ui, androidx.compose.material3.LocalContentColor provides Tok.text) { HomeSheet(At.All, onWhole = ::whole) { leave() } }
            }
        }
    }

    private fun whole() = startActivity(MainActivity.intent(this, "mini/home"))

    private fun leave() {
        if (Build.VERSION.SDK_INT >= 34) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        finish()
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, PanelActivity::class.java).setAction(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
