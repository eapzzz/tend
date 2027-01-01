package io.github.eapzzz.tend.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.eapzzz.tend.Tend
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import tend.core.Backup
import tend.core.TendJson
import tend.core.wake.WakePlan

/** The file that is overwritten once a day, and how the last time went. */
data class SteadyCopy(val name: String, val at: Long?, val failed: Boolean)

/**
 * Copies of everything in a file the owner points at. Addresses, passwords and sessions are never
 * in them: a copy may lie on a shared drive.
 */
class Copies(private val app: Tend) {
    private val store = app.getSharedPreferences("copies", Context.MODE_PRIVATE)
    private val _steady = MutableStateFlow(load())
    val steady: StateFlow<SteadyCopy?> = _steady

    private fun load() = store.getString("uri", null)?.let { SteadyCopy(store.getString("name", null) ?: "plik", store.getLong("at", 0).takeIf { it > 0 }, store.getBoolean("failed", false)) }

    private suspend fun phone() = JsonObject(
        buildMap<String, JsonElement> {
            put("prefs", TendJson.encodeToJsonElement(Prefs.serializer(), app.settings.ui.value.copy(demo = false)))
            put("school", app.school.keep())
            put("cash", app.cash.keep())
            put("home", app.home.kept())
            put("wake", TendJson.encodeToJsonElement(WakePlan.serializer(), app.wake.plan.value))
        },
    )

    /** The text comes first and the file is opened only then: opening it empties it. */
    suspend fun save(uri: Uri): Boolean {
        val text = Backup.write(app.repo.everything(), phone(), System.currentTimeMillis())
        return withContext(Dispatchers.IO) { runCatching { app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess }
    }

    /** Null when the file is not a copy of Tend. */
    suspend fun read(uri: Uri): Backup.Copy? = withContext(Dispatchers.IO) {
        runCatching { app.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull()?.let(Backup::read)
    }

    /** Returns the way back. */
    suspend fun restore(copy: Backup.Copy): suspend () -> Unit {
        val before = phone()
        val changed = app.repo.restore(copy.records)
        take(copy.phone)
        return { app.repo.unrestore(changed); take(before) }
    }

    private suspend fun take(phone: JsonObject) {
        phone["prefs"]?.let { e -> runCatching { TendJson.decodeFromJsonElement(Prefs.serializer(), e) }.getOrNull() }?.let { p -> app.settings.update { p.copy(demo = it.demo) } }
        phone["school"]?.let { app.school.take(it) }
        phone["cash"]?.let { app.cash.take(it) }
        phone["home"]?.let { app.home.take(it) }
        phone["wake"]?.let { w -> runCatching { TendJson.decodeFromJsonElement(WakePlan.serializer(), w) }.getOrNull()?.let(app.wake::keep) }
    }

    // --- the same file, every day

    suspend fun keepIn(uri: Uri): Boolean {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        if (runCatching { app.contentResolver.takePersistableUriPermission(uri, flags) }.isFailure || !save(uri)) return false
        store.getString("uri", null)?.takeIf { it != uri.toString() }?.let { release(Uri.parse(it)) }
        val name = withContext(Dispatchers.IO) {
            runCatching { app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull()
        }
        store.edit().putString("uri", uri.toString()).putString("name", name).putLong("at", System.currentTimeMillis()).remove("failed").apply()
        _steady.value = load()
        WorkManager.getInstance(app).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<CopyWorker>(1, TimeUnit.DAYS).setInitialDelay(1, TimeUnit.DAYS).build())
        return true
    }

    fun stop() {
        WorkManager.getInstance(app).cancelUniqueWork(WORK)
        store.getString("uri", null)?.let { release(Uri.parse(it)) }
        store.edit().clear().apply()
        _steady.value = null
    }

    suspend fun again() {
        val uri = Uri.parse(store.getString("uri", null) ?: return)
        if (save(uri)) store.edit().putLong("at", System.currentTimeMillis()).remove("failed").apply() else store.edit().putBoolean("failed", true).apply()
        _steady.value = load()
    }

    private fun release(uri: Uri) = runCatching { app.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }

    private companion object { const val WORK = "copy-daily" }
}

class CopyWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    /** A failure shows in Ustawienia; tomorrow is another try. */
    override suspend fun doWork(): Result { (applicationContext as Tend).copies.again(); return Result.success() }
}
