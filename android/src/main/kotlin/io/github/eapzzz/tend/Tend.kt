package io.github.eapzzz.tend

import android.app.Application
import io.github.eapzzz.tend.data.Repo
import io.github.eapzzz.tend.data.Settings
import io.github.eapzzz.tend.data.TendDatabase
import io.github.eapzzz.tend.sync.SyncClient
import io.github.eapzzz.tend.sync.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import io.github.eapzzz.tend.notify.Reminders

@OptIn(FlowPreview::class)
class Tend : Application() {
    /** Outlives screens, so a write started from the UI always finishes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var settings: Settings
    lateinit var repo: Repo
    lateinit var sync: SyncClient
    lateinit var alarm: io.github.eapzzz.tend.data.NextAlarm

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        alarm = io.github.eapzzz.tend.data.NextAlarm(this)
        repo = Repo(TendDatabase.open(this).records(), scope) {
            if (settings.server.value != null) SyncWorker.soon(this)
        }
        sync = SyncClient(repo, settings)
        if (settings.server.value != null) SyncWorker.schedulePeriodic(this)
        Reminders.channels(this)
        // Any change to tasks, shared or device preferences re-plans alerts and the Live Update.
        scope.launch {
            combine(repo.tasks, repo.stored, repo.prefs, settings.ui) { _, _, _, _ -> }
                .debounce(400)
                .collect { Reminders.refresh(this@Tend) }
        }
    }
}
