package io.github.eapzzz.tend

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.Shell
import io.github.eapzzz.tend.ui.TendTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** What a widget, notification or shortcut asked to see; the shell shows it and clears it. */
    private val asked = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val app = application as Tend
        if (savedInstanceState == null) asked.value = intent.getStringExtra(SHOW)
        setContent {
            val prefs by app.repo.prefs.collectAsStateWithLifecycle()
            val local by app.settings.ui.collectAsStateWithLifecycle()
            TendTheme(wallpaper = local.wallpaperColors, accentKey = prefs.accent) { Shell(app, asked) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(SHOW)?.let { asked.value = it }
    }

    override fun onResume() {
        super.onResume()
        val app = application as Tend
        if (app.settings.server.value != null) lifecycleScope.launch { app.sync.sync() }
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
