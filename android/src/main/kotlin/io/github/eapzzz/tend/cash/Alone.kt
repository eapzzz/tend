package io.github.eapzzz.tend.cash

import android.os.SystemClock
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.encodeToString
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import tend.core.TendJson
import tend.core.cash.CashStore
import tend.core.cash.Overpass
import tend.core.cash.Web

/** The notes of a [tend.core.cash.Collector] on a phone without a server, a packed file each. Losing them costs one more load. */
internal class Notes(private val dir: File) : CashStore {
    private val houses by lazy { get(HOUSES)?.let { TendJson.decodeFromString<Map<String, List<List<Double>>>>(it) }.orEmpty().toMutableMap() }
    private fun file(key: String) = File(dir, key.replace(':', '-') + ".gz")

    @Synchronized override fun get(key: String): String? = file(key).takeIf { it.exists() }?.let { f -> runCatching { GZIPInputStream(f.inputStream()).use { it.readBytes().decodeToString() } }.getOrNull() }

    @Synchronized override fun set(key: String, value: String) {
        dir.mkdirs()
        // Whole or not at all: a list cut in half would read as a list without machines.
        val tmp = File(dir, "new.tmp")
        GZIPOutputStream(tmp.outputStream()).use { it.write(value.encodeToByteArray()) }
        if (!tmp.renameTo(file(key))) throw IOException("no room for $key")
    }

    @Synchronized override fun addresses(): Map<String, List<List<Double>>> = houses.toMap()
    @Synchronized override fun setAddress(key: String, at: List<List<Double>>) { houses[key] = at; set(HOUSES, TendJson.encodeToString(houses.toMap())) }

    private companion object { const val HOUSES = "addresses" }
}

private class Refused(code: Int) : IOException("HTTP $code")

/** The outside world asked by the phone itself. */
internal class PhoneWeb : Web {
    private val http = OkHttpClient.Builder().readTimeout(90, TimeUnit.SECONDS).callTimeout(3, TimeUnit.MINUTES).build()

    private fun ask(url: String, form: FormBody? = null): Response {
        val res = http.newCall(Request.Builder().url(url).header("User-Agent", Web.AGENT).apply { if (form != null) post(form) }.build()).execute()
        if (!res.isSuccessful) { res.close(); throw Refused(res.code) }
        return res
    }

    override suspend fun page(url: String): String = runInterruptible(Dispatchers.IO) { ask(url).use { it.body.string() } }

    /** OpenStreetMap's service is free for everyone and shuts out whoever keeps knocking, so a refusal is respected for a while. */
    @Volatile private var quietUntil = 0L

    override suspend fun <T> overpass(query: String, read: (InputStream) -> T): T = runInterruptible(Dispatchers.IO) {
        if (SystemClock.elapsedRealtime() < quietUntil) throw IOException("not yet")
        val form = FormBody.Builder().add("data", query).build()
        // The one that packs its answers may be busy; then whichever is free.
        val res = try { ask(Overpass.PACKED, form) } catch (_: IOException) {
            try { ask(Overpass.URL, form) } catch (e: IOException) {
                if (e is Refused || e is ConnectException) quietUntil = SystemClock.elapsedRealtime() + 5 * 60_000
                throw e
            }
        }
        res.use { read(it.body.byteStream()) }
    }
}
