package io.github.eapzzz.tend

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.Shell
import io.github.eapzzz.tend.ui.TendTheme
import io.github.eapzzz.tend.ui.Tok
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import tend.core.Palette

class MainActivity : ComponentActivity() {
    /** What a widget, notification or shortcut asked to see; the shell shows it and clears it. */
    private val asked = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val app = application as Tend
        if (savedInstanceState == null) asked.value = intent.getStringExtra(SHOW)
        setContent {
            val local by app.settings.ui.collectAsStateWithLifecycle()
            var data by remember { mutableStateOf(app.shown.value) }
            // Between the owner's data and the demo everything changes at once, so the whole app fades through.
            val seen = remember { Animatable(1f) }
            LaunchedEffect(Unit) {
                app.shown.collect { next ->
                    if (next == null || next === data) return@collect
                    if (data == null) seen.snapTo(0f) else seen.animateTo(0f, tween(140))
                    data = next
                    seen.animateTo(1f, tween(260, delayMillis = 60))
                }
            }
            val shown = data
            val accent = if (shown == null) Palette.DEFAULT else shown.repo.prefs.collectAsStateWithLifecycle().value.accent
            TendTheme(wallpaper = local.wallpaperColors, accentKey = accent) {
                Box(Modifier.fillMaxSize().background(Tok.bgTop)) {
                    if (shown != null) Box(Modifier.fillMaxSize().graphicsLayer { alpha = seen.value }) { key(shown) { Shell(app, shown, asked) } }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(SHOW)?.let { asked.value = it }
    }

    override fun onResume() {
        super.onResume()
        // Whoever opens Tend while the alarm rings is looking for the way to end it.
        if ((application as Tend).wake.ring.value?.loud == true) startActivity(RingActivity.intent(this))
        val app = application as Tend
        if (app.settings.server.value != null) app.scope.launch { app.sync.sync() }
    }

    companion object {
        private const val SHOW = "show"
        const val PLAN = "plan"
        const val TASKS = "tasks"
        const val WHAT_NOW = "now"

        /** Opens the app at [show]: one of the names above, a link such as "mini/cash" or a task's ID. */
        fun intent(context: Context, show: String): Intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW).putExtra(SHOW, show)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
