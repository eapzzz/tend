package io.github.eapzzz.tend

import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.Shell
import io.github.eapzzz.tend.ui.Tok
import io.github.eapzzz.tend.ui.TendTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val app = application as Tend
        setContent {
            val prefs by app.repo.prefs.collectAsStateWithLifecycle()
            SideEffect { Tok.accent = Tok.palette(prefs.accent) }
            TendTheme { Shell(app) }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as Tend
        if (app.settings.server.value != null) lifecycleScope.launch { app.sync.sync() }
    }
}
