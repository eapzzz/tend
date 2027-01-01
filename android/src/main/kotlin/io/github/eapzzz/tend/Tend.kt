package io.github.eapzzz.tend

import android.app.Application
import io.github.eapzzz.tend.cash.Cash
import io.github.eapzzz.tend.school.SchoolBook
import io.github.eapzzz.tend.school.SchoolPoll
import io.github.eapzzz.tend.data.Copies
import io.github.eapzzz.tend.data.NextAlarm
import io.github.eapzzz.tend.data.Repo
import io.github.eapzzz.tend.data.Settings
import io.github.eapzzz.tend.data.Shown
import io.github.eapzzz.tend.data.TendDatabase
import io.github.eapzzz.tend.home.HomeHub
import io.github.eapzzz.tend.sync.SyncClient
import io.github.eapzzz.tend.sync.SyncWorker
import io.github.eapzzz.tend.wake.Wake
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import io.github.eapzzz.tend.notify.Reminders
import io.github.eapzzz.tend.widget.Shortcuts
import io.github.eapzzz.tend.widget.Widgets
import tend.core.DayFeed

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
    val copies by lazy { Copies(this) }
    /** The owner's Home Assistant; connected only while something of it is on screen. */
    val home by lazy { HomeHub(this) }
    /** The alarm clock. The only part that also works before the phone is first unlocked. */
    val wake by lazy { Wake(this) }
    /** The owner's Librus; until someone signs in it is only a look into preferences. */
    lateinit var school: SchoolBook
    /** School and wake-ups for the plan: from Librus on this phone when it is connected, else as the server reports them. */
    lateinit var feed: StateFlow<DayFeed?>
    /** The owner's data, whatever is on the screens. */
    lateinit var own: Shown
    /** What the screens show; null for the moment it takes to make up the demo when the app starts in it. */
    val shown: StateFlow<Shown?> get() = _shown
    private val _shown = MutableStateFlow<Shown?>(null)

    private var opened = false

    override fun onCreate() {
        super.onCreate()
        if (wake.unlocked) return open()
        // After a restart at night only the alarm may run; everything else waits for the owner.
        registerReceiver(object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { open(); unregisterReceiver(this) } }, IntentFilter(Intent.ACTION_USER_UNLOCKED))
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityPreCreated(activity: Activity, state: Bundle?) { if (wake.unlocked) open() }
            override fun onActivityCreated(activity: Activity, state: Bundle?) {}
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    /** Everything that needs the owner's storage. */
    fun open() {
        if (opened) return
        opened = true
        settings = Settings(this)
        alarm = NextAlarm(this, settings, wake, scope)
        repo = Repo(TendDatabase.open(this).records(), scope) {
            if (settings.server.value != null) SyncWorker.soon(this)
        }
        sync = SyncClient(repo, settings)
        if (settings.server.value != null) SyncWorker.schedulePeriodic(this)
        school = SchoolBook(this)
        feed = combine(settings.feed, school.feed, settings.ui.map { it.shows("school") }.distinctUntilChanged()) { server, librus, on -> daily(server, librus.takeIf { on }) }
            .stateIn(scope, SharingStarted.Eagerly, daily(settings.feed.value, school.feed.value.takeIf { settings.ui.value.shows("school") }))
        own = Shown(repo, feed, sync.balance, alarm.wakes, school, lazy { home }, wake)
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
        scope.launch(Dispatchers.Default) { Widgets.offerPreviews(this@Tend) }
        scope.launch(Dispatchers.Default) { settings.ui.map { it.hidden }.distinctUntilChanged().collect { Shortcuts.publish(this@Tend) } }
        // Put away, Szkoła stops asking Librus; back on the shelf, it starts again.
        scope.launch { settings.ui.map { it.shows("school") }.distinctUntilChanged().drop(1).collect { SchoolPoll.plan(this@Tend, school.minutes()) } }
        scope.launch { settings.ui.map { it.shows("wake") }.distinctUntilChanged().collect { wake.shown = it } }
        // Any change to tasks, preferences, school or the wake-up re-plans alerts and the Live Update.
        scope.launch {
            combine(listOf(repo.tasks, repo.stored, repo.prefs, settings.ui, feed, alarm.wakes)) { }
                .debounce(400)
                .collect { Reminders.refresh(this@Tend) }
        }
    }

    private fun daily(server: DayFeed?, librus: DayFeed?): DayFeed? =
        if (librus == null) server else librus.copy(wakes = server?.wakes.orEmpty())
}
