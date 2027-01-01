package io.github.eapzzz.tend.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.eapzzz.tend.Tend
import io.github.eapzzz.tend.data.Repo
import io.github.eapzzz.tend.data.ServerConfig
import io.github.eapzzz.tend.data.Settings
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import tend.core.BalanceSnapshot
import tend.core.DayFeed
import tend.core.PullResponse
import tend.core.PushRequest
import tend.core.SyncRecord
import tend.core.TendJson
import tend.core.home.Address

/** Push dirty records, then pull everything newer than our cursor. See docs/engineering/data-and-sync.md. */
class SyncClient(private val repo: Repo, private val settings: Settings) {
    private val http = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build()
    private val lock = Mutex()
    val balance = MutableStateFlow(settings.lastBalance)

    suspend fun sync(): Result<Unit> = lock.withLock {
        val server = settings.server.value ?: return Result.failure(IllegalStateException("Brak serwera w ustawieniach"))
        settings.status.value = settings.status.value.copy(running = true)
        try {
            val result = withContext(Dispatchers.IO) { runCatching { push(server); pull(server); fetchBalance(server); fetchDay(server) } }
            val now = System.currentTimeMillis()
            if (result.isSuccess) settings.markSynced(now)
            settings.status.value = settings.status.value.copy(
                lastSuccess = if (result.isSuccess) now else settings.status.value.lastSuccess,
                error = result.exceptionOrNull()?.let(::words),
            )
            result
        } finally {
            // Also when Android stops the sync halfway.
            settings.status.value = settings.status.value.copy(running = false)
        }
    }

    /** What went wrong, for the owner; the network's own messages are in English. */
    private fun words(e: Throwable): String = when (e) {
        is UnknownHostException, is ConnectException -> "Nie widzę serwera. Sprawdź internet i adres."
        is InterruptedIOException -> "Serwer nie odpowiada."
        else -> e.message ?: e::class.simpleName.orEmpty()
    }

    private suspend fun push(server: ServerConfig) {
        while (true) {
            val dirty = repo.dirty()
            if (dirty.isEmpty()) return
            val body = PushRequest(dirty.map { SyncRecord(it.kind, it.id, it.updatedAt, it.deleted, data = TendJson.parseToJsonElement(it.data) as JsonObject) })
            call(server, "/api/sync/push", TendJson.encodeToString(PushRequest.serializer(), body))
            // Only clears records not edited again while the request was in flight.
            dirty.forEach { repo.markClean(it) }
            if (dirty.size < 500) return
        }
    }

    private suspend fun pull(server: ServerConfig) {
        var since = settings.cursor
        var restarted = false
        while (true) {
            val page = TendJson.decodeFromString(PullResponse.serializer(), call(server, "/api/sync/pull?since=$since"))
            if (page.records.isEmpty() && page.maxSeq < since && !restarted) {
                since = 0 // server was restored from a backup: take everything again
                restarted = true
                continue
            }
            repo.applyRemote(page.records)
            since = if (page.records.isEmpty()) maxOf(since, page.maxSeq) else page.maxSeq
            settings.cursor = since
            if (!page.hasMore) return
        }
    }

    private fun fetchBalance(server: ServerConfig) {
        balance.value = runCatching { TendJson.decodeFromString(BalanceSnapshot.serializer(), call(server, "/api/balance")) }
            .getOrElse { balance.value?.copy(status = "stale") ?: BalanceSnapshot("error") }
        balance.value?.takeIf { it.status == "ok" }?.let { settings.lastBalance = it }
    }

    /** School and wake-ups. A server without this endpoint, or an error, leaves the last copy in place. */
    private fun fetchDay(server: ServerConfig) {
        val feed = runCatching { TendJson.decodeFromString(DayFeed.serializer(), call(server, "/api/day")) }.getOrNull() ?: return
        if (feed.status == "unconfigured") settings.saveFeed(null)
        else if (feed.fetchedAt != null) settings.saveFeed(feed)
    }

    /** One question to the owner's server for a mini-app; blocks, so call it off the main thread. */
    fun ask(path: String, json: String? = null): String = call(settings.server.value ?: throw IOException("Brak serwera w ustawieniach"), path, json)

    private fun call(server: ServerConfig, path: String, json: String? = null): String {
        // The key to the server goes with every question.
        if (!Address.safe(server.url)) throw IOException("Adres musi zaczynać się od https://")
        val req = Request.Builder().url(server.url + path).apply {
            if (server.clientId.isNotBlank()) {
                header("CF-Access-Client-Id", server.clientId)
                header("CF-Access-Client-Secret", server.clientSecret)
            }
            if (json != null) post(json.toRequestBody("application/json".toMediaType()))
        }.build()
        http.newCall(req).execute().use { res ->
            if (res.code == 401 || res.code == 403) throw IOException("Brak dostępu (${res.code}). Sprawdź token Cloudflare Access.")
            if (!res.isSuccessful) throw IOException("Serwer odpowiedział ${res.code}")
            val type = res.header("Content-Type").orEmpty()
            // Cloudflare's login page instead of JSON means the service token was not accepted.
            if (!type.contains("json")) throw IOException("Nieoczekiwana odpowiedź. Czy token Access jest poprawny?")
            return res.body.string()
        }
    }
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val sync = (applicationContext as Tend).sync
        return if (sync.sync().isSuccess) Result.success() else Result.retry()
    }

    companion object {
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedulePeriodic(context: Context) = WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "sync-periodic", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(online).build(),
        )

        /** Debounced: rapid edits collapse into one sync a few seconds after the last one. */
        fun soon(context: Context, delaySeconds: Long = 3) = WorkManager.getInstance(context).enqueueUniqueWork(
            "sync-soon", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online).setInitialDelay(delaySeconds, TimeUnit.SECONDS).build(),
        )
    }
}
