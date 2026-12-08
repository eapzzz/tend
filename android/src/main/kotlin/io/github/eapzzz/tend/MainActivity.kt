package io.github.eapzzz.tend

import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import io.github.eapzzz.tend.ui.Shell
import io.github.eapzzz.tend.ui.TendTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val app = application as Tend
        setContent { TendTheme { Shell(app) } }
    }

    override fun onResume() {
        super.onResume()
        val app = application as Tend
        if (app.settings.server.value != null) lifecycleScope.launch { app.sync.sync() }
    }
}
