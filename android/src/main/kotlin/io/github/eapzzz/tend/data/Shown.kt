package io.github.eapzzz.tend.data

import io.github.eapzzz.tend.home.DemoHome
import io.github.eapzzz.tend.home.HomeSource
import io.github.eapzzz.tend.school.DemoSchool
import io.github.eapzzz.tend.school.SchoolSource
import android.content.Context
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import io.github.eapzzz.tend.wake.DemoWake
import io.github.eapzzz.tend.wake.WakeSource
import tend.core.BalanceSnapshot
import tend.core.DayFeed
import tend.core.Demo

/**
 * What the screens show: the owner's own data, or made-up data for showing Tend to others. The
 * sync, reminders, widgets and the capture panel over other apps never look here: they stay with
 * the owner's data also while the screens play.
 */
class Shown(
    val repo: Repo,
    val feed: StateFlow<DayFeed?>,
    val balance: StateFlow<BalanceSnapshot?>,
    val wakes: StateFlow<Map<LocalDate, LocalTime>>,
    val school: SchoolSource,
    house: Lazy<HomeSource>,
    val wake: WakeSource,
    val demo: Boolean = false,
) {
    val home by house

    companion object {
        /** Made anew each time, in memory only; it is gone with the process or with the switch. */
        suspend fun demo(context: Context, scope: CoroutineScope): Shown {
            val made = Demo.data(Clock.System.now().toEpochMilliseconds(), TimeZone.currentSystemDefault())
            val repo = Repo(TendDatabase.inMemory(context).records(), scope) {}
            repo.applyRemote(made.records)
            repo.tasks.first { it.isNotEmpty() } // so the first frame is a full day
            return Shown(repo, MutableStateFlow(made.feed), MutableStateFlow(made.balance), MutableStateFlow(emptyMap()), DemoSchool(scope), lazy { DemoHome(scope) }, DemoWake(), demo = true)
        }
    }
}
