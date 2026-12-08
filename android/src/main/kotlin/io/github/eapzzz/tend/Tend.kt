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

class Tend : Application() {
    /** Outlives screens, so a write started from the UI always finishes. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var settings: Settings
    lateinit var repo: Repo
    lateinit var sync: SyncClient

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        repo = Repo(TendDatabase.open(this).records(), scope) {
            if (settings.server.value != null) SyncWorker.soon(this)
        }
        sync = SyncClient(repo, settings)
        if (settings.server.value != null) SyncWorker.schedulePeriodic(this)
    }
}
