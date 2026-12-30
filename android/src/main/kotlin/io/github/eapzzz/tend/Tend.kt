package io.github.eapzzz.tend

import android.app.Application
import io.github.eapzzz.tend.cash.Cash
import io.github.eapzzz.tend.data.NextAlarm
import io.github.eapzzz.tend.data.Repo
import io.github.eapzzz.tend.data.Settings
import io.github.eapzzz.tend.data.Shown
import io.github.eapzzz.tend.data.TendDatabase
import io.github.eapzzz.tend.sync.SyncClient
import io.github.eapzzz.tend.sync.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import io.github.eapzzz.tend.notify.Reminders
import io.github.eapzzz.tend.widget.Shortcuts
import io.github.eapzzz.tend.widget.Widgets

@OptIn(FlowPreview::class)
class Tend : Application() {
    /** Outlives screens, so a write started from the UI always finishes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var settings: Settings
    lateinit var repo: Repo
    lateinit var sync: SyncClient
    lateinit var alarm: NextAlarm
    /** The Wpłatomaty mini-app; nothing of it exists until someone opens it. */
    val cash by lazy { Cash(this) }
    /** The owner's data, whatever is on the screens. */
    lateinit var own: Shown
    /** What the screens show; null for the moment it takes to make up the demo when the app starts in it. */
    val shown: StateFlow<Shown?> get() = _shown
    private val _shown = MutableStateFlow<Shown?>(null)

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        alarm = NextAlarm(this, settings, scope)
        repo = Repo(TendDatabase.open(this).records(), scope) {
            if (settings.server.value != null) SyncWorker.soon(this)
        }
        sync = SyncClient(repo, settings)
        if (settings.server.value != null) SyncWorker.schedulePeriodic(this)
        own = Shown(repo, settings.feed, sync.balance, alarm.wakes)
        if (!settings.ui.value.demo) _shown.value = own
        scope.launch {
            var stage: Job? = null
            settings.ui.map { it.demo }.distinctUntilChanged().collect { on ->
                val last = stage
                stage = if (on) SupervisorJob() else null
                _shown.value = stage?.let { Shown.demo(this@Tend, CoroutineScope(it + Dispatchers.Main.immediate)) } ?: own
                last?.cancel()
            }
        }
        Reminders.channels(this)
        scope.launch(Dispatchers.Default) { Shortcuts.publish(this@Tend); Widgets.offerPreviews(this@Tend) }
        // Any change to tasks, preferences, school or the wake-up re-plans alerts and the Live Update.
        scope.launch {
            combine(listOf(repo.tasks, repo.stored, repo.prefs, settings.ui, settings.feed, alarm.wakes)) { }
                .debounce(400)
                .collect { Reminders.refresh(this@Tend) }
        }
    }
}
