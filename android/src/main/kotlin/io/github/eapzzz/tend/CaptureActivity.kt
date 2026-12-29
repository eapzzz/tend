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
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.eapzzz.tend.ui.CaptureScreen
import io.github.eapzzz.tend.ui.Dates
import io.github.eapzzz.tend.ui.TendTheme
import io.github.eapzzz.tend.ui.draft
import tend.core.Task

/**
 * Quick add over whatever is on screen, without opening the app: from the Quick Settings tile,
 * the widgets, the launcher shortcut, and text shared or selected in another app.
 */
class CaptureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        val app = application as Tend
        val start = start(intent)
        setContent {
            val prefs by app.repo.prefs.collectAsStateWithLifecycle()
            val local by app.settings.ui.collectAsStateWithLifecycle()
            TendTheme(wallpaper = local.wallpaperColors, accentKey = prefs.accent) {
                CaptureScreen(app, start) {
                    finish()
                    // The panel has already slid away by itself.
                    if (Build.VERSION.SDK_INT >= 34) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
                }
            }
        }
    }

    /** Something new was shared while the panel still lay open underneath. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        recreate()
    }

    /** A share's first line is the thought; the rest and links are its notes. */
    private fun start(i: Intent): Task {
        val text = (i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) ?: i.getCharSequenceExtra(Intent.EXTRA_TEXT))?.toString()?.trim().orEmpty().take(MAX_TEXT)
        val subject = i.getStringExtra(Intent.EXTRA_SUBJECT)?.trim().orEmpty()
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val title = subject.ifEmpty { lines.firstOrNull().orEmpty() }.take(MAX_TITLE)
        val notes = if (subject.isNotEmpty() || lines.size > 1 || lines.firstOrNull().orEmpty().length > MAX_TITLE) text else ""
        return draft(day = if (i.getBooleanExtra(TODAY, false)) Dates.today() else null, title = title).copy(notes = notes)
    }

    companion object {
        private const val TODAY = "today"
        private const val MAX_TITLE = 200
        private const val MAX_TEXT = 20_000

        /** [today]: the task starts on today's list instead of the Inbox. */
        fun intent(context: Context, today: Boolean = false): Intent = Intent(context, CaptureActivity::class.java)
            .setAction(Intent.ACTION_INSERT).putExtra(TODAY, today)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
